from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CPP = ROOT / "mobile/app/src/main/cpp"
MODEL_MANAGER = ROOT / "mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt"
STRATA_BACKEND = ROOT / "mobile/app/src/main/java/ai/friday/assistant/model/StrataModelBackend.kt"
CMAKE = CPP / "CMakeLists.txt"
GRADLE = ROOT / "mobile/app/build.gradle.kts"


class NativeLifecycleContractTests(unittest.TestCase):
    """Friday's production inference is remote-hosted; handset llama runtimes are forbidden."""

    def test_legacy_native_inference_sources_are_absent(self):
        for name in ("local_inference_engine.cpp", "llama_jni.cpp", "llama_jni.h"):
            self.assertFalse((CPP / name).exists(), f"forbidden native inference source remains: {name}")

    def test_production_provider_registry_has_no_llama_or_ollama(self):
        source = MODEL_MANAGER.read_text(encoding="utf-8")
        registry_start = source.find("private val providersByType")
        self.assertGreaterEqual(registry_start, 0, "the production provider registry must remain explicit")
        map_start = source.find("mapOf(", registry_start)
        self.assertGreaterEqual(map_start, 0, "the production provider registry must use an explicit map")
        map_end = source.find(") + (cloudAdapter", map_start)
        self.assertGreater(map_end, map_start, "the cloud provider must remain an optional registry extension")
        registry = source[map_start:map_end]
        self.assertNotIn("ModelProviderType.LLAMA_CPP to", registry)
        self.assertNotIn("ModelProviderType.OLLAMA to", registry)
        self.assertIn("ModelProviderType.CLOUD", source)

    def test_remote_backend_is_strata_and_does_not_embed_native_runtime(self):
        source = STRATA_BACKEND.read_text(encoding="utf-8")
        self.assertIn("StrataCloudProvider", source)
        self.assertNotIn("LocalInferenceEngine", source)
        self.assertNotIn("llama", source.lower())

    def test_native_build_does_not_link_legacy_llama_runtime(self):
        cmake = CMAKE.read_text(encoding="utf-8")
        gradle = GRADLE.read_text(encoding="utf-8")
        self.assertNotIn("llama", cmake.lower())
        self.assertNotIn("llama", gradle.lower())
        self.assertIn("friday_silero_vad", cmake)
        self.assertNotIn("local_inference_engine.cpp", cmake)


if __name__ == "__main__":
    unittest.main()
