"""Friday-native demand-paged MoE expert storage and cache engine."""
from __future__ import annotations
from collections import Counter, defaultdict
from concurrent.futures import Future, ThreadPoolExecutor
from dataclasses import dataclass
import hashlib, json, math, mmap, os, threading, time
from pathlib import Path
from typing import Iterable, Mapping

@dataclass(frozen=True, order=True)
class ExpertKey:
    layer: int
    expert: int
    def __post_init__(self):
        if self.layer < 0 or self.expert < 0: raise ValueError("negative expert key")

@dataclass(frozen=True)
class ExpertSpec:
    key: ExpertKey
    path: str
    size_bytes: int
    offset: int = 0
    sha256: str | None = None
    shared: bool = False
    encoding: str | None = None
    rows: int | None = None
    columns: int | None = None
    scales: tuple[float, ...] = ()
    def __post_init__(self):
        p = Path(self.path)
        if not self.path or p.is_absolute() or ".." in p.parts: raise ValueError("unsafe expert path")
        if self.size_bytes <= 0 or self.offset < 0: raise ValueError("invalid expert byte range")
        if self.sha256 and len(self.sha256) != 64: raise ValueError("invalid sha256")
        if self.encoding is not None:
            if self.encoding not in ("q8", "ternary2") or not self.rows or not self.columns:
                raise ValueError("invalid quantized expert metadata")
            if len(self.scales) != self.rows or any(not math.isfinite(x) or x <= 0 for x in self.scales):
                raise ValueError("invalid expert row scales")
            expected = self.rows * self.columns if self.encoding == "q8" else self.rows * ((self.columns + 3) // 4)
            if expected != self.size_bytes: raise ValueError("expert byte size does not match tensor encoding")

@dataclass(frozen=True)
class FabricMetrics:
    cache_hits: int
    cache_misses: int
    prefetch_requests: int
    prefetch_useful: int
    bytes_read: int
    io_time_ms: float
    cache_bytes: int
    cache_capacity_bytes: int
    resident_experts: int
    hit_rate: float
    prefetch_precision: float

@dataclass
class _Entry:
    payload: bytes
    last_ns: int
    hits: int = 0

class RoutePredictor:
    """Adjacent-layer co-occurrence predictor. Predictions are hints, never routing decisions."""
    def __init__(self):
        self.transitions = defaultdict(Counter)
        self.previous = None
        self.lock = threading.Lock()
    def observe(self, layer: int, expert_ids: Iterable[int]):
        ids = tuple(sorted(set(int(x) for x in expert_ids)))
        if layer < 0 or any(x < 0 for x in ids): raise ValueError("invalid route")
        with self.lock:
            if self.previous is not None:
                old_layer, old_ids = self.previous
                if old_layer + 1 == layer:
                    for old in old_ids: self.transitions[(old_layer, old)].update(ids)
            self.previous = (layer, ids)
    def predict(self, layer: int, expert_ids: Iterable[int], limit: int):
        if limit <= 0: return []
        counts = Counter()
        with self.lock:
            for expert in set(expert_ids): counts.update(self.transitions.get((layer, expert), {}))
        total = sum(counts.values())
        return [(expert, count / total) for expert, count in counts.most_common(limit)] if total else []

class FridayExpertFabric:
    """Owns mmap paging, bounded host cache, async prefetch and measurable I/O."""
    def __init__(self, model_root, experts: Iterable[ExpertSpec], cache_capacity_bytes: int, workers: int = 4):
        if cache_capacity_bytes < 0 or workers < 1: raise ValueError("invalid fabric capacity or worker count")
        self.root = Path(model_root).resolve()
        self.specs = {s.key: s for s in experts}
        if not self.specs: raise ValueError("empty expert manifest")
        if sum(s.size_bytes for s in self.specs.values() if s.shared) > cache_capacity_bytes:
            raise ValueError("shared experts exceed cache capacity")
        self.capacity = cache_capacity_bytes
        self.pinned = {k for k, s in self.specs.items() if s.shared}
        self.predictor = RoutePredictor()
        self.cache, self.maps, self.fds, self.inflight, self.predicted = {}, {}, {}, {}, {}
        self.prefetched = set()
        self.prefetched_ready = set()
        self.lock = threading.RLock()
        self.pool = ThreadPoolExecutor(max_workers=workers, thread_name_prefix="friday-expert-io")
        self.closed = False
        self.hits = self.misses = self.prefetch_requests = self.prefetch_useful = self.bytes_read = 0
        self.io_time_ms = 0.0

    @classmethod
    def from_manifest(cls, root, manifest_path, cache_capacity_bytes, workers=4):
        data = json.loads(Path(manifest_path).read_text(encoding="utf-8"))
        if data.get("format") != "friday-expert-manifest-v1": raise ValueError("unsupported manifest")
        specs = [ExpertSpec(ExpertKey(int(x["layer"]), int(x["expert"])), str(x["path"]),
                 int(x["size_bytes"]), int(x.get("offset", 0)), x.get("sha256"), bool(x.get("shared", False)),
                 x.get("encoding"), int(x["rows"]) if x.get("rows") is not None else None,
                 int(x["columns"]) if x.get("columns") is not None else None, tuple(float(v) for v in x.get("scales", [])))
                 for x in data.get("experts", [])]
        return cls(root, specs, cache_capacity_bytes, workers)

    def _mapping(self, relative):
        path = (self.root / relative).resolve()
        if self.root not in path.parents: raise ValueError("expert path escapes model root")
        with self.lock:
            if path not in self.maps:
                fd = os.open(path, os.O_RDONLY)
                if os.fstat(fd).st_size <= 0:
                    os.close(fd); raise ValueError("empty expert backing file")
                self.maps[path] = mmap.mmap(fd, 0, access=mmap.ACCESS_READ)
                self.fds[path] = fd
            return self.maps[path]

    def _read(self, key):
        spec = self.specs[key]
        started = time.perf_counter_ns()
        mapping = self._mapping(spec.path)
        end = spec.offset + spec.size_bytes
        if end > len(mapping): raise IOError("expert range exceeds backing file")
        payload = mapping[spec.offset:end]
        if spec.sha256 and hashlib.sha256(payload).hexdigest().lower() != spec.sha256.lower():
            raise IOError("expert checksum mismatch")
        with self.lock:
            self.bytes_read += len(payload)
            self.io_time_ms += (time.perf_counter_ns() - started) / 1_000_000
        return payload

    def _score(self, key, entry, now):
        age_ms = max(0, now - entry.last_ns) / 1_000_000
        recency = math.exp(-age_ms / 60_000)
        frequency = entry.hits / (entry.hits + 3)
        prediction = self.predicted.get(key, 0.0)
        reload_cost = min(1.0, self.specs[key].size_bytes / max(1, self.capacity))
        return .38 * frequency + .32 * recency + .22 * prediction + .08 * reload_cost

    def _cache_insert(self, key, payload):
        if not self.capacity or len(payload) > self.capacity: return
        now = time.monotonic_ns()
        with self.lock:
            if key in self.cache:
                self.cache[key].last_ns = now
                self.cache[key].hits += 1
                return
            used = sum(len(x.payload) for x in self.cache.values())
            while used + len(payload) > self.capacity:
                candidates = [(self._score(k, v, now), k) for k, v in self.cache.items() if k not in self.pinned]
                if not candidates: return
                _, victim = min(candidates, key=lambda x: (x[0], x[1]))
                used -= len(self.cache.pop(victim).payload)
            self.cache[key] = _Entry(payload, now)

    def _load(self, key):
        try:
            payload = self._read(key)
            self._cache_insert(key, payload)
            with self.lock:
                if key in self.prefetched and key in self.cache:
                    self.prefetched_ready.add(key)
            return payload
        except Exception:
            with self.lock:
                self.prefetched.discard(key)
                self.prefetched_ready.discard(key)
            raise
        finally:
            with self.lock:
                self.inflight.pop(key, None)

    def _schedule(self, key):
        with self.lock:
            if self.closed: raise RuntimeError("fabric closed")
            if key not in self.specs: raise KeyError(key)
            entry = self.cache.get(key)
            if entry:
                entry.last_ns = time.monotonic_ns(); entry.hits += 1; self.hits += 1
                done = Future(); done.set_result(entry.payload); return done
            if key in self.inflight: return self.inflight[key]
            self.misses += 1
            future = self.pool.submit(self._load, key)
            self.inflight[key] = future
            return future

    def get_expert(self, key: ExpertKey) -> bytes:
        payload = self._schedule(key).result()
        with self.lock:
            if key in self.prefetched_ready:
                self.prefetched_ready.remove(key)
                self.prefetched.discard(key)
                self.prefetch_useful += 1
        return payload

    def prefetch(self, keys: Iterable[ExpertKey], probabilities: Mapping[ExpertKey, float] | None = None):
        probabilities = probabilities or {}
        futures = {}
        for key in dict.fromkeys(keys):
            if key not in self.specs: continue
            with self.lock:
                self.prefetch_requests += 1
                self.predicted[key] = min(1.0, max(0.0, float(probabilities.get(key, 0.0))))
                # Do not credit an already-running demand load as a prefetch.
                if key not in self.cache and key not in self.inflight:
                    self.prefetched.add(key)
            futures[key] = self._schedule(key)
        return futures

    def predict_and_prefetch(self, layer, selected_experts, limit=4):
        predictions = self.predictor.predict(layer, selected_experts, limit)
        keys = [ExpertKey(layer + 1, expert) for expert, _ in predictions]
        self.prefetch(keys, {ExpertKey(layer + 1, e): p for e, p in predictions})
        return keys

    def load_routed_experts(self, layer, selected_experts, prefetch_limit=4):
        selected = tuple(dict.fromkeys(int(x) for x in selected_experts))
        if any(x < 0 for x in selected): raise ValueError("negative routed expert")
        self.predict_and_prefetch(layer, selected, prefetch_limit)
        result = {e: self.get_expert(ExpertKey(layer, e)) for e in selected}
        self.predictor.observe(layer, selected)
        return result

    def metrics(self):
        with self.lock:
            total = self.hits + self.misses
            return FabricMetrics(self.hits, self.misses, self.prefetch_requests, self.prefetch_useful,
                self.bytes_read, self.io_time_ms, sum(len(x.payload) for x in self.cache.values()),
                self.capacity, len(self.cache), self.hits / total if total else 0.0,
                self.prefetch_useful / self.prefetch_requests if self.prefetch_requests else 0.0)

    def close(self):
        with self.lock:
            if self.closed: return
            self.closed = True
        self.pool.shutdown(wait=True)
        with self.lock:
            for mapping in self.maps.values(): mapping.close()
            self.maps.clear()
            for fd in self.fds.values(): os.close(fd)
            self.fds.clear(); self.cache.clear()

    def __enter__(self): return self
    def __exit__(self, *_): self.close()
