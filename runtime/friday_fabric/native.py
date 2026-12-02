"""ctypes bridge from the Friday host fabric to its own native kernels."""
import ctypes
from pathlib import Path

class NativeKernels:
    def __init__(self, library_path):
        self.library = ctypes.CDLL(str(Path(library_path).resolve()))
        f32p = ctypes.POINTER(ctypes.c_float)
        i8p = ctypes.POINTER(ctypes.c_int8)
        u8p = ctypes.POINTER(ctypes.c_uint8)
        self.library.friday_has_avx2.restype = ctypes.c_int
        self.library.friday_gemv_q8.argtypes = [i8p, f32p, f32p, ctypes.c_size_t, ctypes.c_size_t, f32p]
        self.library.friday_gemv_q8.restype = ctypes.c_int
        self.library.friday_gemv_ternary2.argtypes = [u8p, f32p, f32p, ctypes.c_size_t, ctypes.c_size_t, f32p]
        self.library.friday_gemv_ternary2.restype = ctypes.c_int

    @property
    def avx2_enabled(self):
        return bool(self.library.friday_has_avx2())

    def _arrays(self, scales, inputs, rows, columns):
        if rows <= 0 or columns <= 0 or len(scales) != rows or len(inputs) != columns:
            raise ValueError("invalid GEMV dimensions")
        s = (ctypes.c_float * rows)(*scales)
        x = (ctypes.c_float * columns)(*inputs)
        out = (ctypes.c_float * rows)()
        return s, x, out

    def gemv_q8(self, weights: bytes, scales, inputs, rows: int, columns: int):
        if len(weights) != rows * columns: raise ValueError("Q8 weight byte count mismatch")
        s, x, out = self._arrays(scales, inputs, rows, columns)
        w = (ctypes.c_int8 * len(weights)).from_buffer_copy(weights)
        if not self.library.friday_gemv_q8(w,s,x,rows,columns,out):
            raise ValueError("native Q8 GEMV rejected input")
        return list(out)

    def gemv_ternary2(self, packed_weights: bytes, scales, inputs, rows: int, columns: int):
        expected = rows * ((columns + 3) // 4)
        if len(packed_weights) != expected: raise ValueError("ternary weight byte count mismatch")
        s, x, out = self._arrays(scales, inputs, rows, columns)
        w = (ctypes.c_uint8 * len(packed_weights)).from_buffer_copy(packed_weights)
        if not self.library.friday_gemv_ternary2(w,s,x,rows,columns,out):
            raise ValueError("native ternary GEMV rejected input")
        return list(out)
