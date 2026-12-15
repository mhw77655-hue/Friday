from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[2]


class VirtualPhoneVersionContractTests(unittest.TestCase):
    def test_coverage_task_reuses_the_candidate_version_identity(self):
        runner = (ROOT / "tools/friday-builder/run_virtual_phone_tests.sh").read_text()
        workflow = (ROOT / ".github/workflows/build.yml").read_text()

        expected = (
            "-PfridayVersionCode=2463",
            "-PfridayVersionName=1.0.1463",
        )
        self.assertIn(":mobile:app:createDebugAndroidTestCoverageReport", runner)
        self.assertIn('GITHUB_SHA:-unknown', runner)
        for argument in expected:
            with self.subTest(argument=argument):
                self.assertIn(argument, runner)
                self.assertIn(argument, workflow)

    def test_coverage_build_does_not_fall_back_to_seed_version(self):
        runner = (ROOT / "tools/friday-builder/run_virtual_phone_tests.sh").read_text()
        command = runner.split(":mobile:app:createDebugAndroidTestCoverageReport", 1)[0]
        command = command.rsplit("./gradlew", 1)[-1]
        self.assertNotIn("versionCode=1", command)
        self.assertIn("-PfridayVersionCode=2463", command)
        self.assertIn("-PfridayVersionName=1.0.1463", command)


if __name__ == "__main__":
    unittest.main()
