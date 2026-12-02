import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "runtime"))
from friday_fabric.transformer import (
    FridayTransformerBlock, FridayTransformerDecoder, KVCache,
    QuantizedProjection, RoutedMoeFeedForward, SwiGLUFeedForward, TransformerConfig,
    apply_rope, grouped_query_attention, rms_norm,
)


class ReferenceKernels:
    def gemv_q8(self, payload, scales, values, rows, columns):
        signed = [value if value < 128 else value - 256 for value in payload]
        return [
            sum(signed[row * columns + col] * values[col] for col in range(columns)) * scales[row]
            for row in range(rows)
        ]

    def gemv_ternary2(self, payload, scales, values, rows, columns):
        stride = (columns + 3) // 4
        result = []
        for row in range(rows):
            total = 0.0
            for col in range(columns):
                code = (payload[row * stride + col // 4] >> ((col % 4) * 2)) & 3
                if code == 3:
                    raise ValueError("reserved ternary code")
                total += (code - 1) * values[col]
            result.append(total * scales[row])
        return result


def q8_projection(matrix, rows, columns):
    return QuantizedProjection(bytes(value & 0xff for row in matrix for value in row),
                               tuple(1.0 for _ in range(rows)), rows, columns, "q8")


class FridayTransformerCoreTest(unittest.TestCase):
    def test_rms_norm_matches_reference(self):
        result = rms_norm([3.0, 4.0], [1.0, 1.0], 1e-6)
        self.assertAlmostEqual(result[0], 3.0 / math.sqrt(12.5), places=5)
        self.assertAlmostEqual(result[1], 4.0 / math.sqrt(12.5), places=5)

    def test_rope_position_zero_is_identity_and_rotation_preserves_norm(self):
        source = [[3.0, 4.0, 2.0, 1.0]]
        self.assertEqual(apply_rope(source, 0), source)
        rotated = apply_rope(source, 7, rotary_dim=2)[0]
        self.assertAlmostEqual(sum(x*x for x in rotated[:2]), 25.0, places=6)
        self.assertEqual(rotated[2:], source[0][2:])

    def test_kv_cache_enforces_sliding_context(self):
        cache = KVCache(1, 2, 2)
        cache.append(0, [[1, 2]], [[3, 4]])
        cache.append(1, [[5, 6]], [[7, 8]])
        cache.append(2, [[9, 10]], [[11, 12]])
        self.assertEqual(cache.positions, [1, 2])
        self.assertEqual(cache.keys, [[[5.0, 6.0]], [[9.0, 10.0]]])
        with self.assertRaises(ValueError):
            cache.append(2, [[1, 2]], [[3, 4]])

    def test_grouped_query_attention_maps_heads_to_shared_kv_heads(self):
        queries = [[1, 0], [1, 0], [0, 1], [0, 1]]
        keys = [[[1, 0], [0, 1]]]
        values = [[[10, 0], [0, 20]]]
        output = grouped_query_attention(queries, keys, values, 2)
        self.assertEqual(output, [[10.0, 0.0], [10.0, 0.0], [0.0, 20.0], [0.0, 20.0]])

    def test_quantized_projection_uses_supplied_kernel_backend(self):
        projection = q8_projection([[1, 2], [3, 4]], 2, 2)
        self.assertEqual(projection.apply(ReferenceKernels(), [2, 1]), [4.0, 10.0])

    def test_decoder_block_runs_gqa_rope_and_kv_cache(self):
        kernels = ReferenceKernels()
        config = TransformerConfig(
            hidden_size=4, num_attention_heads=2, num_kv_heads=1,
            head_dim=2, context_window=2
        )
        identity4 = [[1, 0, 0, 0], [0, 1, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
        first_two = [[1, 0, 0, 0], [0, 1, 0, 0]]
        block = FridayTransformerBlock(
            config, kernels,
            q8_projection(identity4, 4, 4),
            q8_projection(first_two, 2, 4),
            q8_projection(first_two, 2, 4),
            q8_projection(identity4, 4, 4),
            [1, 1, 1, 1], [1, 1, 1, 1],
            lambda values: [0.0, 0.0, 0.0, 0.0],
        )
        first = block.forward_token([1, 2, 3, 4], 0)
        second = block.forward_token([2, 3, 4, 5], 1)
        third = block.forward_token([3, 4, 5, 6], 2)
        self.assertEqual(len(first), 4)
        self.assertEqual(len(second), 4)
        self.assertEqual(len(third), 4)
        self.assertEqual(block.cache.positions, [1, 2])

    def test_decoder_stack_uses_independent_layer_caches(self):
        kernels = ReferenceKernels()
        config = TransformerConfig(4, 2, 1, 2, 4)
        identity4 = [[1, 0, 0, 0], [0, 1, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
        first_two = [[1, 0, 0, 0], [0, 1, 0, 0]]
        def block():
            return FridayTransformerBlock(
                config, kernels, q8_projection(identity4, 4, 4),
                q8_projection(first_two, 2, 4), q8_projection(first_two, 2, 4),
                q8_projection(identity4, 4, 4), [1]*4, [1]*4, lambda x: [0]*4
            )
        decoder = FridayTransformerDecoder([block(), block()])
        result = decoder.forward_token([1, 2, 3, 4], 0)
        self.assertEqual(len(result), 4)
        self.assertEqual([len(layer.cache.positions) for layer in decoder.blocks], [1, 1])

    def test_routed_moe_feed_forward_preserves_router_selection(self):
        calls = []
        class Moe:
            def execute(self, layer, routed, values):
                calls.append((layer, list(routed), list(values)))
                return [1.0, 2.0]
        router = lambda values: [(7, 0.75), (2, 0.25)]
        feed_forward = RoutedMoeFeedForward(router, Moe(), 3)
        self.assertEqual(feed_forward([0.2, 0.8]), [1.0, 2.0])
        self.assertEqual(calls, [(3, [(7, 0.75), (2, 0.25)], [0.2, 0.8])])


    def test_failed_decoder_step_rolls_back_all_layer_kv_caches(self):
        kernels = ReferenceKernels()
        config = TransformerConfig(4, 2, 1, 2, 2)
        identity4 = [[1, 0, 0, 0], [0, 1, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
        first_two = [[1, 0, 0, 0], [0, 1, 0, 0]]
        def make_block(feed_forward):
            return FridayTransformerBlock(
                config, kernels, q8_projection(identity4, 4, 4),
                q8_projection(first_two, 2, 4), q8_projection(first_two, 2, 4),
                q8_projection(identity4, 4, 4), [1]*4, [1]*4, feed_forward
            )
        first = make_block(lambda values: [0.0] * 4)
        second = make_block(lambda values: (_ for _ in ()).throw(RuntimeError("simulated FFN failure")))
        decoder = FridayTransformerDecoder([first, second])
        with self.assertRaises(RuntimeError):
            decoder.forward_token([1, 2, 3, 4], 0)
        self.assertEqual(first.cache.positions, [])
        self.assertEqual(second.cache.positions, [])


    def test_swiglu_uses_quantized_gate_up_and_down_projections(self):
        kernels = ReferenceKernels()
        identity = q8_projection([[1, 0], [0, 1]], 2, 2)
        mlp = SwiGLUFeedForward(kernels, identity, identity, identity)
        result = mlp([1.0, 2.0])
        self.assertAlmostEqual(result[0], 1.0 / (1.0 + math.exp(-1.0)), places=6)
        self.assertAlmostEqual(result[1], 2.0 * 2.0 / (1.0 + math.exp(-2.0)), places=6)

    def test_config_rejects_incompatible_grouped_query_heads(self):
        with self.assertRaises(ValueError):
            TransformerConfig(8, 4, 3, 2, 16)


if __name__ == "__main__":
    unittest.main()
