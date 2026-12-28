from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[2]


class DependencyRepositoryRoutingTest(unittest.TestCase):
    def test_spake2_jitpack_coordinate_is_exclusive_to_its_host_repository(self):
        settings = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
        self.assertIn("exclusiveContent {", settings)
        self.assertIn('url = uri("https://jitpack.io")', settings)
        self.assertIn('includeGroup("com.github.Flyfish233")', settings)

    def test_jitpack_is_not_a_global_fallback_repository(self):
        settings = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
        self.assertNotIn('maven {\n            url = uri("https://jitpack.io")\n        }', settings)


if __name__ == "__main__":
    unittest.main()
