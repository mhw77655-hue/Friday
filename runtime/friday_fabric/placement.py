"""Evidence-driven expert residency planning.

This is an advisory resource planner, not a model router. It can recommend
which already-known expert tensors should stay resident; the model's exact
router output remains authoritative for every inference step.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Iterable

from .expert_fabric import ExpertKey


@dataclass(frozen=True)
class PlacementCandidate:
    key: ExpertKey
    size_bytes: int
    accesses_per_second: float
    miss_latency_ms: float
    prefetch_overlap_ms: float = 0.0
    confidence: float = 1.0
    mandatory: bool = False

    def __post_init__(self) -> None:
        if self.size_bytes <= 0:
            raise ValueError("expert size must be positive")
        values = (self.accesses_per_second, self.miss_latency_ms,
                  self.prefetch_overlap_ms, self.confidence)
        if any(not isinstance(value, (int, float)) for value in values):
            raise ValueError("placement measurements must be numeric")
        if any(value != value or value in (float("inf"), float("-inf")) for value in values):
            raise ValueError("placement measurements must be finite")
        if self.accesses_per_second < 0 or self.miss_latency_ms < 0 or self.prefetch_overlap_ms < 0:
            raise ValueError("access rate and latency values cannot be negative")
        if not 0.0 <= self.confidence <= 1.0:
            raise ValueError("confidence must be between zero and one")


@dataclass(frozen=True)
class PlacementPlan:
    resident: tuple[ExpertKey, ...]
    bytes_reserved: int
    capacity_bytes: int
    estimated_ms_saved_per_second: float
    rejected: tuple[tuple[ExpertKey, str], ...]


def plan_residency(
    candidates: Iterable[PlacementCandidate],
    capacity_bytes: int,
) -> PlacementPlan:
    """Choose a bounded resident set by estimated latency saved per byte.

    The greedy score is an explicit heuristic, not an optimal knapsack claim.
    Mandatory/shared tensors are reserved first. For other tensors, benefit is
    access_rate * max(0, miss_latency - useful_prefetch_overlap) * confidence.
    Predictions affect placement advice only; they never change routed IDs.
    """
    if capacity_bytes < 0:
        raise ValueError("capacity cannot be negative")
    items = tuple(candidates)
    keys = [item.key for item in items]
    if len(set(keys)) != len(keys):
        raise ValueError("duplicate expert placement candidate")

    mandatory = sorted((item for item in items if item.mandatory), key=lambda x: x.key)
    mandatory_bytes = sum(item.size_bytes for item in mandatory)
    if mandatory_bytes > capacity_bytes:
        raise ValueError("mandatory experts exceed residency capacity")

    resident = list(mandatory)
    used = mandatory_bytes
    rejected: list[tuple[ExpertKey, str]] = []

    optional = []
    for item in items:
        if item.mandatory:
            continue
        effective_latency = max(0.0, item.miss_latency_ms - item.prefetch_overlap_ms)
        benefit = item.accesses_per_second * effective_latency * item.confidence
        if benefit <= 0:
            rejected.append((item.key, "no_measurable_latency_benefit"))
            continue
        optional.append((benefit / item.size_bytes, benefit, item))

    # Stable tie-breaking makes plans reproducible for identical evidence.
    optional.sort(key=lambda row: (-row[0], -row[1], row[2].key))
    saved = sum(
        item.accesses_per_second
        * max(0.0, item.miss_latency_ms - item.prefetch_overlap_ms)
        * item.confidence
        for item in mandatory
    )
    for _, benefit, item in optional:
        if used + item.size_bytes <= capacity_bytes:
            resident.append(item)
            used += item.size_bytes
            saved += benefit
        else:
            rejected.append((item.key, "capacity"))
    resident.sort(key=lambda item: item.key)
    rejected.sort(key=lambda item: item[0])
    return PlacementPlan(
        resident=tuple(item.key for item in resident),
        bytes_reserved=used,
        capacity_bytes=capacity_bytes,
        estimated_ms_saved_per_second=saved,
        rejected=tuple(rejected),
    )
