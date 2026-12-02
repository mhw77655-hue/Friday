import shutil, subprocess, tempfile, unittest, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "runtime"))
from friday_fabric.native import NativeKernels
from friday_fabric.expert_fabric import ExpertKey, ExpertSpec, FridayExpertFabric
from friday_fabric.moe import ExpertComputeSpec, FridayMoeLayer

class FridayNativeKernelTest(unittest.TestCase):
    def test_native_kernels_and_python_bridge(self):
        compiler = shutil.which("g++") or shutil.which("clang++")
        if not compiler: self.skipTest("no C++ compiler available")
        root = Path(__file__).resolve().parents[2]
        with tempfile.TemporaryDirectory() as temp:
            binary = Path(temp) / "friday-kernel-test"
            library = Path(temp) / "libfridaykernels.so"
            source = str(root / "runtime/native/friday_kernels.cpp")
            test = str(root / "runtime/native/friday_kernels_test.cpp")
            include = str(root / "runtime/native")
            subprocess.run([compiler,"-std=c++20","-O3","-Wall","-Wextra","-Werror","-I",include,source,test,"-o",str(binary)],
                           check=True,capture_output=True,text=True,timeout=60)
            result = subprocess.run([str(binary)],check=True,capture_output=True,text=True,timeout=10)
            self.assertIn("Friday native kernels OK",result.stdout)
            subprocess.run([compiler,"-std=c++20","-O3","-shared","-fPIC","-Wall","-Wextra","-Werror","-I",include,source,"-o",str(library)],
                           check=True,capture_output=True,text=True,timeout=60)
            kernels = NativeKernels(library)
            q8 = bytes([1,2,3,4])
            self.assertEqual(kernels.gemv_q8(q8,[0.5],[1.0,1.0,1.0,1.0],1,4),[5.0])
            # Codes 00, 01, 10, 00 encode -1, 0, +1, -1; packed little 2-bit.
            self.assertEqual(kernels.gemv_ternary2(bytes([0b00100100]),[1.0],[2.0,3.0,4.0,5.0],1,4),[ -3.0 ])
            self.assertIsInstance(kernels.avx2_enabled,bool)
            model_root = Path(temp) / "model"; model_root.mkdir()
            expert_path = model_root / "expert-0.bin"; expert_path.write_bytes(q8)
            key = ExpertKey(0,0)
            fabric = FridayExpertFabric(model_root,[ExpertSpec(key,"expert-0.bin",4,encoding="q8",rows=1,columns=4,scales=(0.5,))],4)
            try:
                layer = FridayMoeLayer.from_fabric(fabric,kernels)
                self.assertEqual(layer.execute(0,[(0,0.75)],[1.0,1.0,1.0,1.0]),[3.75])
            finally:
                fabric.close()


if __name__ == "__main__": unittest.main()
