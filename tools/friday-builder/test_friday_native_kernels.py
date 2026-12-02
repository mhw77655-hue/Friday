import shutil, subprocess, tempfile, unittest
from pathlib import Path

class FridayNativeKernelTest(unittest.TestCase):
    def test_scalar_and_runtime_dispatched_simd_kernels(self):
        compiler = shutil.which("g++") or shutil.which("clang++")
        if not compiler: self.skipTest("no C++ compiler available")
        root = Path(__file__).resolve().parents[2]
        with tempfile.TemporaryDirectory() as temp:
            binary = Path(temp) / "friday-kernel-test"
            subprocess.run([compiler, "-std=c++20", "-O3", "-Wall", "-Wextra", "-Werror",
                "-I", str(root / "runtime/native"), str(root / "runtime/native/friday_kernels.cpp"),
                str(root / "runtime/native/friday_kernels_test.cpp"), "-o", str(binary)],
                check=True, capture_output=True, text=True, timeout=60)
            result = subprocess.run([str(binary)], check=True, capture_output=True, text=True, timeout=10)
            self.assertIn("Friday native kernels OK", result.stdout)

if __name__ == "__main__": unittest.main()
