from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CPP = ROOT / "mobile/app/src/main/cpp"
MODEL_MANAGER = ROOT / "mobile/app/src/main/java/ai/friday/assistant/model/ModelManager.kt"
FRIDAY_ENGINE = ROOT / "mobile/app/src/main/java/ai/friday/assistant/FridayEngine.kt"
TURN_PATH = ROOT / "mobile/app/src/main/java/ai/friday/assistant/onefriday/TurnPathAssembly.kt"
STRATA_BACKEND = ROOT / "mobile/app/src/main/java/ai/friday/assistant/model/StrataModelBackend.kt"
CMAKE = CPP / "CMakeLists.txt"
GRADLE = ROOT / "mobile/app/build.gradle.kts"


class NativeLifecycleContractTests(unittest.TestCase):
    """Human runtime is offline-only; Strata is a separate machine-side resource."""

    def test_legacy_native_inference_sources_are_absent(self):
        for name in ("local_inference_engine.cpp", "llama_jni.cpp", "llama_jni.h"):
            self.assertFalse((CPP / name).exists(), f"forbidden native inference source remains: {name}")

    def test_human_provider_registry_is_offline_only(self):
        source = MODEL_MANAGER.read_text(encoding="utf-8")
        registry_start = source.find("private val providersByType")
        self.assertGreaterEqual(registry_start, 0, "the production provider registry must remain explicit")
        map_start = source.find("mapOf(", registry_start)
        self.assertGreaterEqual(map_start, 0, "the human provider registry must use an explicit map")
        map_end = source.find(")", map_start)
        self.assertGreater(map_end, map_start, "the human provider registry map must be closed")
        registry = source[map_start:map_end]
        for forbidden in ("ModelProviderType.LLAMA_CPP", "ModelProviderType.OLLAMA",
                          "ModelProviderType.CLOUD", "ModelProviderType.REMOTE_FRIDAY"):
            self.assertNotIn(forbidden, registry)
        self.assertNotIn("cloudAdapter", source)
        self.assertNotIn("remoteFridayAdapter", source)
        self.assertIn("ModelProviderType.HEURISTIC", registry)

    def test_machine_strata_backend_never_enters_human_turn_path(self):
        engine = FRIDAY_ENGINE.read_text(encoding="utf-8")
        turn_path = TURN_PATH.read_text(encoding="utf-8")
        self.assertIn("val strataModelBackend =", engine)
        self.assertIn("val offlineHumanModelBackend =", engine)
        self.assertIn("modelBackend = offlineHumanModelBackend", engine)
        self.assertNotIn("modelBackend = strataModelBackend", engine)
        self.assertNotIn("ModelProviderType.LLAMA_CPP", engine)
        self.assertNotIn("ModelProviderType.OLLAMA", engine)
        self.assertNotIn("cloudAdapter =", turn_path)
        self.assertNotIn("CloudRouterModelProvider", turn_path)
        self.assertIn("val cloudModelRouter = CloudModelRouter", turn_path)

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
