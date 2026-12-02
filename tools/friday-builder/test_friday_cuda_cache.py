import ctypes
import sys
import threading
import unittest
from collections import OrderedDict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "runtime"))
from friday_fabric.cuda import CudaKernels


class FakeFunction:
    def __init__(self, callback):
        self.callback = callback
        self.argtypes = None
    def __call__(self, *args):
        return self.callback(*args)


class FakeCudaLibrary:
    def __init__(self):
        self.buffers = []
        self.freed_devices = 0
        self.free_bytes = 1024
        self.total_bytes = 2048
        self.friday_cuda_memory_info = FakeFunction(self._memory_info)
        self.friday_cuda_stream_sync = FakeFunction(lambda stream: 0)
        self.friday_cuda_pinned_alloc = FakeFunction(self._alloc)
        self.friday_cuda_device_alloc = FakeFunction(self._alloc)
        self.friday_cuda_pinned_free = FakeFunction(lambda pointer: 0)
        self.friday_cuda_device_free = FakeFunction(self._free_device)
        self.friday_cuda_copy_h2d_async = FakeFunction(self._copy)

    def _memory_info(self, device, free_output, total_output):
        free_output._obj.value = self.free_bytes
        total_output._obj.value = self.total_bytes
        return 0

    def _alloc(self, size, output):
        buffer = ctypes.create_string_buffer(size)
        self.buffers.append(buffer)
        output._obj.value = ctypes.addressof(buffer)
        return 0

    def _copy(self, destination, source, size, stream):
        ctypes.memmove(destination, source, size)
        return 0

    def _free_device(self, pointer):
        self.freed_devices += 1
        return 0


def adapter_with_fake_cuda(capacity):
    adapter = CudaKernels.__new__(CudaKernels)
    adapter.lib = FakeCudaLibrary()
    adapter.device = 0
    adapter.cache_capacity_bytes = capacity
    adapter.cache_fraction = 1.0
    adapter.max_cache_bytes = capacity
    adapter.free_bytes = ctypes.c_size_t(1024)
    adapter.total_bytes = ctypes.c_size_t(2048)
    adapter._cache = OrderedDict()
    adapter._cache_bytes = 0
    adapter._lock = threading.RLock()
    adapter._stream = ctypes.c_void_p(1)
    adapter._closed = False
    return adapter


class FridayCudaExpertCacheTest(unittest.TestCase):
    def test_repeated_expert_upload_reuses_device_residency(self):
        adapter = adapter_with_fake_cuda(128)
        scales = bytes(16)
        first = adapter._expert_device_buffers(b"weights", scales, 4, 4, False)
        allocation_count = len(adapter.lib.buffers)
        second = adapter._expert_device_buffers(b"weights", scales, 4, 4, False)
        self.assertFalse(first[2])
        self.assertFalse(second[2])
        self.assertEqual(first[:2], second[:2])
        self.assertEqual(len(adapter.lib.buffers), allocation_count)
        self.assertEqual(adapter.resident_expert_count, 1)

    def test_lru_evicts_old_device_experts_to_respect_budget(self):
        adapter = adapter_with_fake_cuda(24)
        adapter._expert_device_buffers(b"expert-a", bytes(8), 2, 4, False)
        adapter._expert_device_buffers(b"expert-b", bytes(8), 2, 4, False)
        self.assertEqual(adapter.resident_expert_count, 1)
        self.assertLessEqual(adapter.resident_expert_bytes, 24)
        self.assertEqual(adapter.lib.freed_devices, 2)

    def test_live_vram_pressure_shrinks_cache_and_recovers_when_memory_returns(self):
        adapter = adapter_with_fake_cuda(128)
        adapter.cache_fraction = 0.5
        adapter.max_cache_bytes = 128

        first = adapter._expert_device_buffers(b"expert-a", bytes(8), 2, 4, False)
        self.assertFalse(first[2])
        self.assertEqual(adapter.resident_expert_count, 1)
        self.assertEqual(adapter.resident_expert_bytes, 16)

        # Another process consumes nearly all free VRAM. The next admission
        # must evict Friday's stale residency instead of trusting startup budget.
        adapter.lib.free_bytes = 0
        pressured = adapter._expert_device_buffers(b"expert-b", bytes(8), 2, 4, False)
        self.assertTrue(pressured[2])
        self.assertEqual(adapter.cache_capacity_bytes, 8)
        self.assertEqual(adapter.resident_expert_count, 0)
        self.assertEqual(adapter.lib.freed_devices, 2)

        # When external pressure clears, the bounded cache can grow again.
        adapter.lib.free_bytes = 1024
        recovered = adapter._expert_device_buffers(b"expert-c", bytes(8), 2, 4, False)
        self.assertFalse(recovered[2])
        self.assertEqual(adapter.cache_capacity_bytes, 128)
        self.assertEqual(adapter.resident_expert_count, 1)

    def test_oversized_expert_is_temporary_not_cached(self):
        adapter = adapter_with_fake_cuda(4)
        weights, scales, temporary = adapter._expert_device_buffers(b"large-weights", bytes(8), 2, 4, False)
        self.assertTrue(temporary)
        self.assertEqual(adapter.resident_expert_count, 0)
        self.assertEqual(adapter.resident_expert_bytes, 0)
        self.assertTrue(weights.value)
        self.assertTrue(scales.value)


if __name__ == "__main__":
    unittest.main()
