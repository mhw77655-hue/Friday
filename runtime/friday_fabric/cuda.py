"""Persistent CUDA expert residency and quantized GEMV adapter.

Expert weights/scales remain device-resident across tokens until LRU pressure
requires eviction. Per-call activations use pinned staging and an async stream.
"""
from collections import OrderedDict
import ctypes
import hashlib
import math
import threading


class CudaKernels:
    def __init__(self, library_path, device=0, cache_fraction=0.65, max_cache_bytes=None):
        if not 0.0 <= cache_fraction <= 0.9:
            raise ValueError("cache_fraction must be between 0 and 0.9")
        self.lib = ctypes.CDLL(str(library_path))
        p, n = ctypes.c_void_p, ctypes.c_size_t
        f = ctypes.POINTER(ctypes.c_float)
        self.lib.friday_cuda_device_count.argtypes = [ctypes.POINTER(ctypes.c_int)]
        self.lib.friday_cuda_set_device.argtypes = [ctypes.c_int]
        self.lib.friday_cuda_memory_info.argtypes = [ctypes.c_int, ctypes.POINTER(n), ctypes.POINTER(n)]
        self.lib.friday_cuda_stream_create.argtypes = [ctypes.POINTER(p)]
        self.lib.friday_cuda_stream_sync.argtypes = [p]
        self.lib.friday_cuda_stream_destroy.argtypes = [p]
        self.lib.friday_cuda_pinned_alloc.argtypes = [n, ctypes.POINTER(p)]
        self.lib.friday_cuda_pinned_free.argtypes = [p]
        self.lib.friday_cuda_device_alloc.argtypes = [n, ctypes.POINTER(p)]
        self.lib.friday_cuda_device_free.argtypes = [p]
        self.lib.friday_cuda_copy_h2d_async.argtypes = [p, p, n, p]
        self.lib.friday_cuda_copy_d2h_async.argtypes = [p, p, n, p]
        self.lib.friday_cuda_gemv_q8_device.argtypes = [p, p, p, p, n, n, p]
        self.lib.friday_cuda_gemv_ternary2_device.argtypes = [p, p, p, p, n, n, p]

        count = ctypes.c_int()
        self._check(self.lib.friday_cuda_device_count(ctypes.byref(count)), "enumerate CUDA devices")
        if device < 0 or device >= count.value:
            raise RuntimeError("requested CUDA device is unavailable")
        self.device = device
        self._check(self.lib.friday_cuda_set_device(device), "select CUDA device")
        self.free_bytes, self.total_bytes = n(), n()
        self._check(self.lib.friday_cuda_memory_info(device, ctypes.byref(self.free_bytes),
                                                      ctypes.byref(self.total_bytes)), "read CUDA memory")
        if max_cache_bytes is not None and max_cache_bytes < 0:
            raise ValueError("max_cache_bytes cannot be negative")
        self.cache_fraction = float(cache_fraction)
        self.max_cache_bytes = max_cache_bytes
        budget = int(self.free_bytes.value * self.cache_fraction)
        self.cache_capacity_bytes = min(budget, max_cache_bytes) if max_cache_bytes is not None else budget
        self._cache = OrderedDict()
        self._cache_bytes = 0
        self._lock = threading.RLock()
        self._stream = p()
        self._closed = False
        self._check(self.lib.friday_cuda_stream_create(ctypes.byref(self._stream)), "create persistent CUDA stream")

    @staticmethod
    def _check(code, operation):
        if code != 0:
            raise RuntimeError(f"{operation} failed with CUDA error {code}")

    def _select(self):
        if self._closed:
            raise RuntimeError("CUDA adapter is closed")
        self._check(self.lib.friday_cuda_set_device(self.device), "select CUDA device")

    def _device_alloc(self, size):
        pointer = ctypes.c_void_p()
        self._check(self.lib.friday_cuda_device_alloc(size, ctypes.byref(pointer)), "allocate device buffer")
        return pointer

    def _pinned_alloc(self, size):
        pointer = ctypes.c_void_p()
        self._check(self.lib.friday_cuda_pinned_alloc(size, ctypes.byref(pointer)), "allocate pinned host buffer")
        return pointer

    def _free_device(self, pointer):
        if pointer and pointer.value:
            self._check(self.lib.friday_cuda_device_free(pointer), "free device buffer")

    def _free_pinned(self, pointer):
        if pointer and pointer.value:
            self._check(self.lib.friday_cuda_pinned_free(pointer), "free pinned host buffer")

    def _upload_device(self, payload):
        host = self._pinned_alloc(len(payload))
        device = None
        try:
            ctypes.memmove(host, payload, len(payload))
            device = self._device_alloc(len(payload))
            self._check(self.lib.friday_cuda_copy_h2d_async(device, host, len(payload), self._stream),
                        "upload persistent expert tensor")
            return device, host
        except Exception:
            self._free_device(device)
            self._free_pinned(host)
            raise

    def _refresh_cache_budget(self):
        """Recompute the cache ceiling from live VRAM, excluding Friday's own residency.

        CUDA free-memory readings already subtract Friday's cached tensors. Add
        those bytes back before applying cache_fraction so the cache does not
        shrink itself recursively. Other processes' allocations remain deducted.
        """
        free_bytes, total_bytes = ctypes.c_size_t(), ctypes.c_size_t()
        self._check(
            self.lib.friday_cuda_memory_info(
                self.device, ctypes.byref(free_bytes), ctypes.byref(total_bytes)
            ),
            "refresh CUDA memory budget",
        )
        self.free_bytes, self.total_bytes = free_bytes, total_bytes
        available_before_friday_cache = free_bytes.value + self._cache_bytes
        budget = int(available_before_friday_cache * self.cache_fraction)
        if self.max_cache_bytes is not None:
            budget = min(budget, self.max_cache_bytes)
        self.cache_capacity_bytes = max(0, budget)

        # External workloads may have consumed VRAM since the last token. Shrink
        # immediately using LRU eviction before attempting another device upload.
        while self._cache and self._cache_bytes > self.cache_capacity_bytes:
            _, (old_weights, old_scales, old_size) = self._cache.popitem(last=False)
            self._free_device(old_weights)
            self._free_device(old_scales)
            self._cache_bytes -= old_size

    def _expert_device_buffers(self, weights, scale_bytes, rows, columns, ternary):
        self._refresh_cache_budget()
        digest = hashlib.sha256()
        digest.update(b"ternary2" if ternary else b"q8")
        digest.update(rows.to_bytes(8, "little"))
        digest.update(columns.to_bytes(8, "little"))
        digest.update(weights)
        digest.update(scale_bytes)
        key = digest.digest()
        size = len(weights) + len(scale_bytes)
        cached = self._cache.get(key)
        if cached is not None:
            self._cache.move_to_end(key)
            return cached[0], cached[1], False

        weight_device, weight_host = self._upload_device(weights)
        scale_device = scale_host = None
        try:
            scale_device, scale_host = self._upload_device(scale_bytes)
            self._check(self.lib.friday_cuda_stream_sync(self._stream), "finish expert upload")
        except Exception:
            self._free_device(weight_device)
            self._free_device(scale_device)
            raise
        finally:
            self._free_pinned(weight_host)
            self._free_pinned(scale_host)

        if size > self.cache_capacity_bytes or self.cache_capacity_bytes == 0:
            return weight_device, scale_device, True

        try:
            while self._cache and self._cache_bytes + size > self.cache_capacity_bytes:
                _, (old_weights, old_scales, old_size) = self._cache.popitem(last=False)
                self._free_device(old_weights)
                self._free_device(old_scales)
                self._cache_bytes -= old_size
            self._cache[key] = (weight_device, scale_device, size)
            self._cache_bytes += size
            return weight_device, scale_device, False
        except Exception:
            self._free_device(weight_device)
            self._free_device(scale_device)
            raise

    def _gemv(self, weights, scales, inputs, rows, columns, ternary):
        if rows <= 0 or columns <= 0 or len(scales) != rows or len(inputs) != columns:
            raise ValueError("invalid GEMV dimensions")
        expected = rows * ((columns + 3) // 4) if ternary else rows * columns
        if len(weights) != expected:
            raise ValueError("weight byte count mismatch")
        if any(not math.isfinite(float(x)) or float(x) <= 0 for x in scales):
            raise ValueError("scales must be finite and positive")
        if any(not math.isfinite(float(x)) for x in inputs):
            raise ValueError("inputs must be finite")
        if ternary:
            stride = (columns + 3) // 4
            for row in range(rows):
                for col in range(columns):
                    if ((weights[row * stride + col // 4] >> ((col % 4) * 2)) & 3) == 3:
                        raise ValueError("reserved ternary code 3 in expert weights")

        scale_array = (ctypes.c_float * rows)(*scales)
        input_array = (ctypes.c_float * columns)(*inputs)
        output_bytes = rows * ctypes.sizeof(ctypes.c_float)
        scale_bytes = ctypes.string_at(ctypes.addressof(scale_array), ctypes.sizeof(scale_array))
        input_bytes = ctypes.string_at(ctypes.addressof(input_array), ctypes.sizeof(input_array))

        with self._lock:
            self._select()
            temporary_devices, temporary_hosts = [], []
            expert_weights = expert_scales = None
            temporary_expert = False
            try:
                expert_weights, expert_scales, temporary_expert = self._expert_device_buffers(
                    bytes(weights), scale_bytes, rows, columns, ternary
                )
                input_host = self._pinned_alloc(len(input_bytes))
                temporary_hosts.append(input_host)
                ctypes.memmove(input_host, input_bytes, len(input_bytes))
                input_device = self._device_alloc(len(input_bytes))
                temporary_devices.append(input_device)
                output_device = self._device_alloc(output_bytes)
                temporary_devices.append(output_device)
                output_host = self._pinned_alloc(output_bytes)
                temporary_hosts.append(output_host)

                self._check(self.lib.friday_cuda_copy_h2d_async(input_device, input_host,
                          len(input_bytes), self._stream), "upload activation")
                if ternary:
                    code = self.lib.friday_cuda_gemv_ternary2_device(
                        expert_weights, expert_scales, input_device, output_device,
                        rows, columns, self._stream
                    )
                else:
                    code = self.lib.friday_cuda_gemv_q8_device(
                        expert_weights, expert_scales, input_device, output_device,
                        rows, columns, self._stream
                    )
                self._check(code, "launch CUDA GEMV")
                self._check(self.lib.friday_cuda_copy_d2h_async(output_host, output_device,
                          output_bytes, self._stream), "download GEMV output")
                self._check(self.lib.friday_cuda_stream_sync(self._stream), "synchronize CUDA stream")
                result = list(ctypes.cast(output_host, ctypes.POINTER(ctypes.c_float))[:rows])
                if any(not math.isfinite(value) for value in result):
                    raise ValueError("CUDA kernel produced non-finite output")
                return result
            finally:
                try:
                    self.lib.friday_cuda_stream_sync(self._stream)
                finally:
                    for pointer in temporary_devices:
                        self._free_device(pointer)
                    for pointer in temporary_hosts:
                        self._free_pinned(pointer)
                    if temporary_expert:
                        self._free_device(expert_weights)
                        self._free_device(expert_scales)

    def gemv_q8(self, weights, scales, inputs, rows, columns):
        return self._gemv(weights, scales, inputs, rows, columns, False)

    def gemv_ternary2(self, weights, scales, inputs, rows, columns):
        return self._gemv(weights, scales, inputs, rows, columns, True)

    @property
    def resident_expert_bytes(self):
        with self._lock:
            return self._cache_bytes

    @property
    def resident_expert_count(self):
        with self._lock:
            return len(self._cache)

    def close(self):
        with self._lock:
            if self._closed:
                return
            self._select()
            self._check(self.lib.friday_cuda_stream_sync(self._stream), "synchronize before CUDA cleanup")
            for weights, scales, _ in self._cache.values():
                self._free_device(weights)
                self._free_device(scales)
            self._cache.clear()
            self._cache_bytes = 0
            self._check(self.lib.friday_cuda_stream_destroy(self._stream), "destroy CUDA stream")
            self._stream = ctypes.c_void_p()
            self._closed = True

    def __enter__(self):
        return self

    def __exit__(self, *_):
        self.close()
