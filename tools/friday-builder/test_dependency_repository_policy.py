from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[2]
SETTINGS = ROOT / "settings.gradle.kts"


class DependencyRepositoryPolicyTest(unittest.TestCase):
    def test_spake2_jitpack_route_is_filtered_and_precedes_maven_central(self):
        settings = SETTINGS.read_text(encoding="utf-8")
        dependency_repositories = settings.split("dependencyResolutionManagement", 1)[1]

        match = re.search(
            r'maven\s*\{\s*'
            r'url\s*=\s*uri\("https://jitpack\.io"\)\s*'
            r'content\s*\{\s*includeGroup\("com\.github\.Flyfish233"\)\s*\}\s*'
            r'\}',
            dependency_repositories,
            re.DOTALL,
        )
        self.assertIsNotNone(
            match,
            "The ADB SPAKE2 artifact must have a narrowly filtered JitPack repository.",
        )
        maven_central = dependency_repositories.index("mavenCentral()")
        self.assertLess(
            match.start(),
            maven_central,
            "The filtered JitPack route must be checked before Maven Central can return a 429.",
        )
        self.assertEqual(
            1,
            dependency_repositories.count('url = uri("https://jitpack.io")'),
            "Do not keep a second unfiltered JitPack repository for unrelated dependencies.",
        )


if __name__ == "__main__":
    unittest.main()
