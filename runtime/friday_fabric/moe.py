"""Model-router-preserving MoE layer execution using Friday's native kernels."""
from dataclasses import dataclass
import math
from typing import Mapping, Sequence
from .expert_fabric import ExpertKey, FridayExpertFabric

@dataclass(frozen=True)
class ExpertComputeSpec:
    encoding: str
    rows: int
    columns: int
    scales: tuple[float, ...]
    def __post_init__(self):
        if self.encoding not in ("q8", "ternary2"): raise ValueError("unsupported expert encoding")
        if self.rows <= 0 or self.columns <= 0 or len(self.scales) != self.rows:
            raise ValueError("expert tensor dimensions/scales do not agree")
        if any(not math.isfinite(x) or x <= 0 for x in self.scales):
            raise ValueError("expert scales must be finite and positive")
        expected = self.rows * self.columns if self.encoding == "q8" else self.rows * ((self.columns + 3) // 4)
        if expected <= 0: raise ValueError("invalid packed expert size")

class FridayMoeLayer:
    """Executes selected experts exactly as routed, then combines gate-weighted outputs.

    The router remains owned by the model. This component receives its exact
    selected IDs and gate weights; it never redirects a token to a cached expert.
    """
    def __init__(self, fabric: FridayExpertFabric, kernels, expert_specs: Mapping[ExpertKey, ExpertComputeSpec]):
        self.fabric = fabric
        self.kernels = kernels
        self.expert_specs = dict(expert_specs)

    @classmethod
    def from_fabric(cls, fabric: FridayExpertFabric, kernels):
        specs = {}
        for key, item in fabric.specs.items():
            if item.encoding is not None:
                specs[key] = ExpertComputeSpec(item.encoding, item.rows, item.columns, item.scales)
        return cls(fabric, kernels, specs)

    def execute(self, layer: int, routed: Sequence[tuple[int, float]], inputs: Sequence[float]) -> list[float]:
        if not routed: raise ValueError("router selected no experts")
        ids = [int(expert_id) for expert_id, _ in routed]
        weights = [float(gate) for _, gate in routed]
        if len(set(ids)) != len(ids): raise ValueError("duplicate expert in router output")
        if any(not math.isfinite(w) or w < 0 for w in weights) or sum(weights) <= 0:
            raise ValueError("invalid router gate weights")
        keys = [ExpertKey(layer, expert_id) for expert_id in ids]
        if any(key not in self.expert_specs for key in keys):
            raise KeyError("router selected an expert without compute metadata")
        metadata = [self.expert_specs[key] for key in keys]
        rows = metadata[0].rows
        columns = metadata[0].columns
        if len(inputs) != columns or any(m.rows != rows or m.columns != columns for m in metadata):
            raise ValueError("selected experts have incompatible tensor dimensions")
        payloads = self.fabric.load_routed_experts(layer, ids)
        combined = [0.0] * rows
        for expert_id, gate, spec in zip(ids, weights, metadata):
            payload = payloads[expert_id]
            if spec.encoding == "q8":
                output = self.kernels.gemv_q8(payload, spec.scales, inputs, rows, columns)
            else:
                output = self.kernels.gemv_ternary2(payload, spec.scales, inputs, rows, columns)
            for index, value in enumerate(output):
                combined[index] += gate * value
        return combined
