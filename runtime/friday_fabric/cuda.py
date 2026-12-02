"""Optional CUDA kernel adapter; requires the CUDA library built by CMake and a GPU."""
import ctypes, math

class CudaKernels:
    def __init__(self, library_path, device=0):
        self.lib = ctypes.CDLL(str(library_path))
        p = ctypes.c_void_p
        n = ctypes.c_size_t
        f = ctypes.POINTER(ctypes.c_float)
        self.lib.friday_cuda_device_count.argtypes = [ctypes.POINTER(ctypes.c_int)]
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
        if device < 0 or device >= count.value: raise RuntimeError("requested CUDA device is unavailable")
        self.device = device
        self.free_bytes, self.total_bytes = ctypes.c_size_t(), ctypes.c_size_t()
        self._check(self.lib.friday_cuda_memory_info(device,ctypes.byref(self.free_bytes),ctypes.byref(self.total_bytes)),"read CUDA memory")

    @staticmethod
    def _check(code, operation):
        if code != 0: raise RuntimeError(f"{operation} failed with CUDA error {code}")

    def _gemv(self, weights, scales, inputs, rows, columns, ternary):
        if rows <= 0 or columns <= 0 or len(scales) != rows or len(inputs) != columns:
            raise ValueError("invalid GEMV dimensions")
        expected = rows * ((columns + 3) // 4) if ternary else rows * columns
        if len(weights) != expected: raise ValueError("weight byte count mismatch")
        if ternary:
            stride = (columns + 3) // 4
            for row in range(rows):
                for col in range(columns):
                    if ((weights[row*stride+col//4] >> ((col%4)*2)) & 3) == 3:
                        raise ValueError("reserved ternary code 3 in expert weights")
        scale_array = (ctypes.c_float * rows)(*scales)
        input_array = (ctypes.c_float * columns)(*inputs)
        output_array = (ctypes.c_float * rows)()
        scale_bytes = ctypes.string_at(ctypes.addressof(scale_array),ctypes.sizeof(scale_array))
        input_bytes = ctypes.string_at(ctypes.addressof(input_array),ctypes.sizeof(input_array))
        output_bytes = ctypes.sizeof(output_array)
        stream = ctypes.c_void_p()
        hosts, devices = [], []
        def alloc_pair(data):
            host, device = ctypes.c_void_p(), ctypes.c_void_p()
            self._check(self.lib.friday_cuda_pinned_alloc(len(data),ctypes.byref(host)),"allocate pinned host buffer")
            hosts.append(host)
            ctypes.memmove(host,data,len(data))
            self._check(self.lib.friday_cuda_device_alloc(len(data),ctypes.byref(device)),"allocate device buffer")
            devices.append(device)
            self._check(self.lib.friday_cuda_copy_h2d_async(device,host,len(data),stream),"upload input")
            return device
        try:
            self._check(self.lib.friday_cuda_stream_create(ctypes.byref(stream)),"create CUDA stream")
            device_weights = alloc_pair(weights)
            device_scales = alloc_pair(scale_bytes)
            device_input = alloc_pair(input_bytes)
            device_output = ctypes.c_void_p()
            self._check(self.lib.friday_cuda_device_alloc(output_bytes,ctypes.byref(device_output)),"allocate output")
            devices.append(device_output)
            host_output = ctypes.c_void_p()
            self._check(self.lib.friday_cuda_pinned_alloc(output_bytes,ctypes.byref(host_output)),"allocate output staging")
            hosts.append(host_output)
            if ternary:
                code = self.lib.friday_cuda_gemv_ternary2_device(device_weights,device_scales,device_input,device_output,rows,columns,stream)
            else:
                code = self.lib.friday_cuda_gemv_q8_device(device_weights,device_scales,device_input,device_output,rows,columns,stream)
            self._check(code,"launch CUDA GEMV")
            self._check(self.lib.friday_cuda_copy_d2h_async(host_output,device_output,output_bytes,stream),"download GEMV output")
            self._check(self.lib.friday_cuda_stream_sync(stream),"synchronize CUDA stream")
            result = list(ctypes.cast(host_output,ctypes.POINTER(ctypes.c_float))[:rows])
            if any(not math.isfinite(value) for value in result): raise ValueError("CUDA kernel rejected invalid data or non-finite inputs")
            return result
        finally:
            if stream.value:
                self.lib.friday_cuda_stream_sync(stream)
            for pointer in devices:
                if pointer.value: self.lib.friday_cuda_device_free(pointer)
            for pointer in hosts:
                if pointer.value: self.lib.friday_cuda_pinned_free(pointer)
            if stream.value: self.lib.friday_cuda_stream_destroy(stream)

    def gemv_q8(self, weights, scales, inputs, rows, columns):
        return self._gemv(weights,scales,inputs,rows,columns,False)

    def gemv_ternary2(self, weights, scales, inputs, rows, columns):
        return self._gemv(weights,scales,inputs,rows,columns,True)
