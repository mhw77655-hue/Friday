"""Reference decoder execution core for Friday's quantized tensor backends.

This is a correctness-oriented single-token decoder path, not a model loader,
tokenizer, batch scheduler or high-throughput serving runtime.
"""
from dataclasses import dataclass
import math
from typing import Callable, Sequence


def rms_norm(values: Sequence[float], weights: Sequence[float], epsilon: float = 1e-6) -> list[float]:
    if not values or len(values) != len(weights) or epsilon <= 0:
        raise ValueError("invalid RMSNorm dimensions or epsilon")
    if any(not math.isfinite(float(x)) for x in values) or any(
        not math.isfinite(float(x)) for x in weights
    ):
        raise ValueError("RMSNorm inputs must be finite")
    mean_square = sum(float(x) * float(x) for x in values) / len(values)
    scale = 1.0 / math.sqrt(mean_square + epsilon)
    return [float(x) * scale * float(w) for x, w in zip(values, weights)]


def apply_rope(heads: Sequence[Sequence[float]], position: int,
               theta: float = 10000.0, rotary_dim: int | None = None) -> list[list[float]]:
    if position < 0 or theta <= 0 or not math.isfinite(theta):
        raise ValueError("invalid RoPE position or theta")
    if not heads:
        raise ValueError("RoPE requires at least one head")
    head_dim = len(heads[0])
    rotary_dim = head_dim if rotary_dim is None else rotary_dim
    if rotary_dim <= 0 or rotary_dim > head_dim or rotary_dim % 2:
        raise ValueError("rotary_dim must be positive, even and no larger than head_dim")
    result = []
    for head in heads:
        if len(head) != head_dim:
            raise ValueError("head dimensions do not agree")
        rotated = [float(x) for x in head]
        for index in range(0, rotary_dim, 2):
            frequency = theta ** (-index / rotary_dim)
            angle = position * frequency
            cosine, sine = math.cos(angle), math.sin(angle)
            left, right = rotated[index], rotated[index + 1]
            rotated[index] = left * cosine - right * sine
            rotated[index + 1] = left * sine + right * cosine
        result.append(rotated)
    return result


class KVCache:
    """Per-layer append-only decode cache with bounded sliding-window retention."""
    def __init__(self, num_kv_heads: int, head_dim: int, max_context: int):
        if min(num_kv_heads, head_dim, max_context) <= 0:
            raise ValueError("KV cache dimensions must be positive")
        self.num_kv_heads = num_kv_heads
        self.head_dim = head_dim
        self.max_context = max_context
        self.positions: list[int] = []
        self.keys: list[list[list[float]]] = []
        self.values: list[list[list[float]]] = []

    def snapshot(self):
        # Nested token tensors are immutable after insertion; shallow list copies
        # are sufficient to restore a failed decode step, including evicted KV.
        return self.positions.copy(), self.keys.copy(), self.values.copy()

    def restore(self, snapshot) -> None:
        positions, keys, values = snapshot
        self.positions, self.keys, self.values = positions, keys, values

    def append(self, position: int, keys: Sequence[Sequence[float]],
               values: Sequence[Sequence[float]]) -> None:
        if position < 0 or (self.positions and position <= self.positions[-1]):
            raise ValueError("KV positions must be strictly increasing")
        if len(keys) != self.num_kv_heads or len(values) != self.num_kv_heads:
            raise ValueError("KV head count mismatch")
        if any(len(head) != self.head_dim for head in keys) or any(
            len(head) != self.head_dim for head in values
        ):
            raise ValueError("KV head dimension mismatch")
        if any(not math.isfinite(float(x)) for group in (keys, values) for head in group for x in head):
            raise ValueError("KV values must be finite")
        self.positions.append(position)
        self.keys.append([[float(x) for x in head] for head in keys])
        self.values.append([[float(x) for x in head] for head in values])
        overflow = len(self.positions) - self.max_context
        if overflow > 0:
            del self.positions[:overflow]
            del self.keys[:overflow]
            del self.values[:overflow]


def grouped_query_attention(query_heads: Sequence[Sequence[float]],
                            key_cache: Sequence[Sequence[Sequence[float]]],
                            value_cache: Sequence[Sequence[Sequence[float]]],
                            num_kv_heads: int) -> list[list[float]]:
    """Causal decode attention over cached tokens using grouped-query head sharing."""
    if not query_heads or not key_cache or len(key_cache) != len(value_cache):
        raise ValueError("attention requires query heads and a non-empty aligned KV cache")
    if num_kv_heads <= 0 or len(key_cache[0]) != num_kv_heads:
        raise ValueError("invalid KV head count")
    query_heads_count = len(query_heads)
    if query_heads_count % num_kv_heads:
        raise ValueError("query head count must be divisible by KV head count")
    head_dim = len(query_heads[0])
    if head_dim <= 0 or any(len(q) != head_dim for q in query_heads):
        raise ValueError("query head dimensions do not agree")
    all_kv_tokens = list(key_cache) + list(value_cache)
    if any(len(token) != num_kv_heads for token in all_kv_tokens):
        raise ValueError("KV cache head count mismatch")
    if any(len(head) != head_dim for token in all_kv_tokens for head in token):
        raise ValueError("KV cache head dimension mismatch")

    group_size = query_heads_count // num_kv_heads
    scale = 1.0 / math.sqrt(head_dim)
    output = []
    for query_index, query in enumerate(query_heads):
        kv_head = query_index // group_size
        scores = [
            sum(float(q) * float(k) for q, k in zip(query, token[kv_head])) * scale
            for token in key_cache
        ]
        maximum = max(scores)
        exponentials = [math.exp(score - maximum) for score in scores]
        denominator = sum(exponentials)
        probabilities = [weight / denominator for weight in exponentials]
        output.append([
            sum(probabilities[token_index] * float(value_cache[token_index][kv_head][dimension])
                for token_index in range(len(value_cache)))
            for dimension in range(head_dim)
        ])
    return output


@dataclass(frozen=True)
class QuantizedProjection:
    payload: bytes
    scales: tuple[float, ...]
    rows: int
    columns: int
    encoding: str

    def __post_init__(self):
        if self.encoding not in ("q8", "ternary2") or self.rows <= 0 or self.columns <= 0:
            raise ValueError("invalid quantized projection metadata")
        expected = self.rows * self.columns if self.encoding == "q8" else self.rows * ((self.columns + 3) // 4)
        if len(self.payload) != expected or len(self.scales) != self.rows:
            raise ValueError("quantized projection payload/scale dimensions mismatch")
        if any(not math.isfinite(x) or x <= 0 for x in self.scales):
            raise ValueError("projection scales must be finite and positive")

    def apply(self, kernels, values: Sequence[float]) -> list[float]:
        if len(values) != self.columns:
            raise ValueError("projection input dimension mismatch")
        if self.encoding == "q8":
            return kernels.gemv_q8(self.payload, self.scales, values, self.rows, self.columns)
        return kernels.gemv_ternary2(self.payload, self.scales, values, self.rows, self.columns)


class SwiGLUFeedForward:
    """Quantized SwiGLU MLP: down(SiLU(gate(x)) * up(x))."""
    def __init__(self, kernels, gate: QuantizedProjection, up: QuantizedProjection,
                 down: QuantizedProjection):
        if gate.columns != up.columns or gate.rows != up.rows:
            raise ValueError("SwiGLU gate/up projection dimensions mismatch")
        if down.columns != gate.rows:
            raise ValueError("SwiGLU down projection dimension mismatch")
        self.kernels, self.gate, self.up, self.down = kernels, gate, up, down

    def __call__(self, values: Sequence[float]) -> list[float]:
        gate_values = self.gate.apply(self.kernels, values)
        up_values = self.up.apply(self.kernels, values)
        activated = []
        for value, up in zip(gate_values, up_values):
            # Stable SiLU avoids overflow for large negative activations.
            sigmoid = 1.0 / (1.0 + math.exp(-value)) if value >= 0 else math.exp(value) / (1.0 + math.exp(value))
            activated.append(value * sigmoid * up)
        return self.down.apply(self.kernels, activated)


class RoutedMoeFeedForward:
    """Preserves the model router as the authority for expert selection."""
    def __init__(self, router: Callable[[Sequence[float]], Sequence[tuple[int, float]]],
                 moe_layer, layer_index: int):
        if layer_index < 0:
            raise ValueError("layer index cannot be negative")
        self.router, self.moe_layer, self.layer_index = router, moe_layer, layer_index

    def __call__(self, values: Sequence[float]) -> list[float]:
        routed = list(self.router(values))
        if not routed:
            raise ValueError("model router selected no experts")
        return self.moe_layer.execute(self.layer_index, routed, values)


@dataclass(frozen=True)
class TransformerConfig:
    hidden_size: int
    num_attention_heads: int
    num_kv_heads: int
    head_dim: int
    context_window: int
    rope_theta: float = 10000.0
    rotary_dim: int | None = None
    rms_norm_epsilon: float = 1e-6

    def __post_init__(self):
        if min(self.hidden_size, self.num_attention_heads, self.num_kv_heads,
               self.head_dim, self.context_window) <= 0:
            raise ValueError("transformer dimensions must be positive")
        if self.hidden_size != self.num_attention_heads * self.head_dim:
            raise ValueError("hidden_size must equal query_heads * head_dim")
        if self.num_attention_heads % self.num_kv_heads:
            raise ValueError("query heads must be divisible by KV heads")
        rotary = self.head_dim if self.rotary_dim is None else self.rotary_dim
        if rotary <= 0 or rotary > self.head_dim or rotary % 2:
            raise ValueError("invalid rotary dimension")
        if (not math.isfinite(self.rope_theta) or not math.isfinite(self.rms_norm_epsilon)
                or self.rope_theta <= 0 or self.rms_norm_epsilon <= 0):
            raise ValueError("invalid transformer numerical parameters")


class FridayTransformerBlock:
    """Single-token pre-norm decoder block with GQA, RoPE, KV cache and pluggable FFN."""
    def __init__(self, config: TransformerConfig, kernels,
                 q_projection: QuantizedProjection, k_projection: QuantizedProjection,
                 v_projection: QuantizedProjection, o_projection: QuantizedProjection,
                 attention_norm: Sequence[float], ffn_norm: Sequence[float],
                 feed_forward: Callable[[Sequence[float]], Sequence[float]]):
        self.config, self.kernels = config, kernels
        self.q_projection, self.k_projection = q_projection, k_projection
        self.v_projection, self.o_projection = v_projection, o_projection
        self.attention_norm, self.ffn_norm = tuple(attention_norm), tuple(ffn_norm)
        self.feed_forward = feed_forward
        kv_width = config.num_kv_heads * config.head_dim
        expected = ((config.hidden_size, config.hidden_size),
                    (kv_width, config.hidden_size), (kv_width, config.hidden_size),
                    (config.hidden_size, config.hidden_size))
        actual = tuple((p.rows, p.columns) for p in (
            q_projection, k_projection, v_projection, o_projection
        ))
        if actual != expected:
            raise ValueError("attention projection dimensions do not match transformer config")
        if len(self.attention_norm) != config.hidden_size or len(self.ffn_norm) != config.hidden_size:
            raise ValueError("decoder norm dimensions do not match hidden size")
        self.cache = KVCache(config.num_kv_heads, config.head_dim, config.context_window)

    @staticmethod
    def _split_heads(values: Sequence[float], count: int, head_dim: int) -> list[list[float]]:
        if len(values) != count * head_dim:
            raise ValueError("projected attention width mismatch")
        return [list(values[i * head_dim:(i + 1) * head_dim]) for i in range(count)]

    def forward_token(self, hidden: Sequence[float], position: int) -> list[float]:
        if len(hidden) != self.config.hidden_size:
            raise ValueError("decoder hidden state dimension mismatch")
        config = self.config
        normalized = rms_norm(hidden, self.attention_norm, config.rms_norm_epsilon)
        query = self.q_projection.apply(self.kernels, normalized)
        key = self.k_projection.apply(self.kernels, normalized)
        value = self.v_projection.apply(self.kernels, normalized)
        query_heads = self._split_heads(query, config.num_attention_heads, config.head_dim)
        key_heads = self._split_heads(key, config.num_kv_heads, config.head_dim)
        value_heads = self._split_heads(value, config.num_kv_heads, config.head_dim)
        query_heads = apply_rope(query_heads, position, config.rope_theta, config.rotary_dim)
        key_heads = apply_rope(key_heads, position, config.rope_theta, config.rotary_dim)
        cache_snapshot = self.cache.snapshot()
        try:
            self.cache.append(position, key_heads, value_heads)
            attended = grouped_query_attention(
                query_heads, self.cache.keys, self.cache.values, config.num_kv_heads
            )
            flattened = [value for head in attended for value in head]
            attention_output = self.o_projection.apply(self.kernels, flattened)
            residual = [float(a) + float(b) for a, b in zip(hidden, attention_output)]
            normalized_ffn = rms_norm(residual, self.ffn_norm, config.rms_norm_epsilon)
            feed_forward_output = list(self.feed_forward(normalized_ffn))
            if len(feed_forward_output) != config.hidden_size:
                raise ValueError("feed-forward output dimension mismatch")
            return [value + float(update) for value, update in zip(residual, feed_forward_output)]
        except Exception:
            self.cache.restore(cache_snapshot)
            raise


class FridayTransformerDecoder:
    """Stack of decoder blocks sharing one token position and independent per-layer KV caches."""
    def __init__(self, blocks: Sequence[FridayTransformerBlock]):
        if not blocks:
            raise ValueError("decoder requires at least one block")
        hidden_size = blocks[0].config.hidden_size
        if any(block.config.hidden_size != hidden_size for block in blocks):
            raise ValueError("decoder blocks must share hidden size")
        self.blocks = tuple(blocks)
        self.hidden_size = hidden_size

    def forward_token(self, embeddings: Sequence[float], position: int) -> list[float]:
        if len(embeddings) != self.hidden_size:
            raise ValueError("decoder input dimension mismatch")
        hidden = list(embeddings)
        snapshots = [block.cache.snapshot() for block in self.blocks]
        try:
            for block in self.blocks:
                hidden = block.forward_token(hidden, position)
            return hidden
        except Exception:
            # A token is committed across all layers or none of them.
            for block, snapshot in zip(self.blocks, snapshots):
                block.cache.restore(snapshot)
            raise
