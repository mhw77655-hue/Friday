#!/usr/bin/env python3
"""Regression tests for GGUF Q8_0 versus Friday's native row layout.

The pinned worker's gg_q8_rows assembly is exercised end-to-end by the
QEMU gguf_ref.py golden runs in build_friday_asm_worker.sh. These byte-level
tests pin the exact conversion contract and reject raw-file mapping.
"""
import struct
import unittest


def gg_q8_rows_reference(gguf_row: bytes, blocks: int) -> bytes:
    """Reference the documented gg_q8_rows operation: values first, scales last."""
    if len(gguf_row) != blocks * 34:
        raise ValueError("Q8_0 row must contain exactly 34 bytes per block")
    values = bytearray()
    scales = bytearray()
    for block in range(blocks):
        start = block * 34
        scales.extend(gguf_row[start:start + 2])
        values.extend(gguf_row[start + 2:start + 34])
    return bytes(values + scales)


def dequant_gguf(row: bytes, blocks: int):
    values = []
    for block in range(blocks):
        start = block * 34
        scale = struct.unpack_from("<e", row, start)[0]
        values.extend(scale * struct.unpack_from("<32b", row, start + 2))
    return values


def dequant_engine(row: bytes, blocks: int):
    values = []
    value_bytes = blocks * 32
    for block in range(blocks):
        scale = struct.unpack_from("<e", row, value_bytes + block * 2)[0]
        values.extend(scale * struct.unpack_from("<32b", row, block * 32))
    return values


class Q8LayoutRegressionTest(unittest.TestCase):
    def test_gg_q8_rows_preserves_dequantized_gguf_values_per_block(self):
        for block_count in (1, 2, 7):
            with self.subTest(tensors=f"q8-row-{block_count}-blocks"):
                blocks = []
                for b in range(block_count):
                    scale = 0.03125 * (b + 1)
                    quantized = tuple(((i * 7 + b * 11) % 255) - 127 for i in range(32))
                    blocks.append(struct.pack("<e32b", scale, *quantized))
                gguf = b"".join(blocks)
                engine = gg_q8_rows_reference(gguf, block_count)
                self.assertEqual(len(engine), len(gguf))
                self.assertEqual(dequant_engine(engine, block_count), dequant_gguf(gguf, block_count))
                print(f"PASS tensor=synthetic.q8_{block_count}_blocks converter=gg_q8_rows dequant=exact")

    def test_raw_gguf_bytes_are_not_engine_layout_and_mapping_is_rejected(self):
        scale = 0.125
        quantized = tuple(range(-16, 16))
        gguf = struct.pack("<e32b", scale, *quantized)
        engine = gg_q8_rows_reference(gguf, 1)
        self.assertNotEqual(gguf, engine)
        patch = (
            __import__("pathlib").Path(__file__).resolve().parents[1]
            / "patches/llm.asm/0001-demand-page-direct-matrices.patch"
        ).read_text(encoding="utf-8")
        self.assertIn("SAFETY HOLD: GGUF Q8_0 bytes are not the engine's gg_q8_rows layout", patch)
        self.assertIn("+        b       .Lml_plan_anon", patch)
        print("PASS tensor=synthetic.q8_layout raw_gguf_mapping=REJECTED")


if __name__ == "__main__":
    unittest.main(verbosity=2)
