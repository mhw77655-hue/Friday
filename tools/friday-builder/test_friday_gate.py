import os
import subprocess
import tempfile
import unittest
from pathlib import Path

GATE = Path(__file__).resolve().parents[2] / "scripts" / "friday-gate.sh"


class FridayGateFixtureTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.repo = Path(self.temp.name)
        self._git("init", "-q")
        self._git("config", "user.email", "fixture@example.invalid")
        self._git("config", "user.name", "Friday gate fixture")
        self._write("mobile/app/src/main/java/Feature.kt", "class Feature { fun value() = 1 }\n")
        self._write("mobile/app/src/test/java/FeatureTest.kt", "class FeatureTest { fun testValue() { assertEquals(1, 1) } }\n")
        self._git("add", ".")
        self._git("commit", "-qm", "baseline")
        self._git("branch", "base")
        self._git("checkout", "-qb", "candidate")

    def tearDown(self):
        self.temp.cleanup()

    def _git(self, *args):
        return subprocess.run(["git", *args], cwd=self.repo, check=True, text=True, capture_output=True)

    def _write(self, relative, content):
        path = self.repo / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def _commit(self, message="candidate change"):
        self._git("add", "-A")
        self._git("commit", "-qm", message)

    def _run_gate(self, max_lines=None):
        env = os.environ.copy()
        if max_lines is not None:
            env["MAX_LINES"] = str(max_lines)
        return subprocess.run(
            ["bash", str(GATE), "base", "HEAD"],
            cwd=self.repo, env=env, text=True, capture_output=True,
        )

    def _assert_blocked(self, expected):
        result = self._run_gate()
        self.assertNotEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn(expected, result.stdout + result.stderr)

    def _add_acceptance(self):
        self._write(
            "mobile/app/src/test/java/acceptance/FeatureAcceptanceTest.kt",
            "class FeatureAcceptanceTest { fun testFeature() { assertEquals(2, 2) } }\n",
        )

    def test_clean_change_with_new_acceptance_file_passes(self):
        self._add_acceptance()
        self._write("mobile/app/src/main/java/Feature.kt", "class Feature { fun value() = 2 }\n")
        self._commit()
        result = self._run_gate()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_production_change_without_acceptance_is_blocked(self):
        self._write("mobile/app/src/main/java/Feature.kt", "class Feature { fun value() = 2 }\n")
        self._commit()
        self._assert_blocked("without a newly added acceptance test")

    def test_deleted_test_is_blocked(self):
        (self.repo / "mobile/app/src/test/java/FeatureTest.kt").unlink()
        self._commit()
        self._assert_blocked("test deleted or moved")

    def test_tab_in_test_filename_is_parsed_and_deletion_blocked(self):
        relative = "mobile/app/src/test/java/Feature\\tTest.kt"
        self._git("checkout", "base")
        self._write(relative, "class FeatureTabTest\\n")
        self._commit("add tab filename to baseline")
        self._git("checkout", "candidate")
        self._git("merge", "--ff-only", "base")
        (self.repo / relative).unlink()
        self._commit("delete tab filename in candidate")
        self._assert_blocked("test deleted or moved")

    def test_new_skip_annotation_is_blocked(self):
        path = self.repo / "mobile/app/src/test/java/FeatureTest.kt"
        path.write_text(path.read_text(encoding="utf-8") + "@Disabled\n", encoding="utf-8")
        self._commit()
        self._assert_blocked("a test is being skipped")

    def test_assertion_count_reduction_is_blocked(self):
        path = self.repo / "mobile/app/src/test/java/FeatureTest.kt"
        path.write_text("class FeatureTest { fun testValue() {} }\n", encoding="utf-8")
        self._commit()
        self._assert_blocked("assertions removed")

    def test_protected_workflow_change_is_blocked(self):
        self._write(".github/workflows/build.yml", "name: changed\n")
        self._commit()
        self._assert_blocked("protected file touched")

    def test_android_permission_manifest_is_protected(self):
        self._write("mobile/app/src/main/AndroidManifest.xml", "<manifest />\\n")
        self._commit()
        self._assert_blocked("protected file touched")

    def test_production_deletion_also_requires_acceptance_coverage(self):
        path = self.repo / "mobile/app/src/main/java/Feature.kt"
        path.write_text("class Feature { fun value() = 1 }\\n", encoding="utf-8")
        self._commit("remove production implementation")
        self._assert_blocked("without a newly added acceptance test")

    def test_fake_production_placeholder_is_blocked(self):
        self._add_acceptance()
        self._write("mobile/app/src/main/java/Feature.kt", "class FakeFeatureRepository\n")
        self._commit()
        self._assert_blocked("possible fake or unfinished code")

    def test_acceptance_file_changed_after_introduction_is_blocked(self):
        self._add_acceptance()
        self._commit("write acceptance test first")
        self._write(
            "mobile/app/src/test/java/acceptance/FeatureAcceptanceTest.kt",
            "class FeatureAcceptanceTest { fun testFeature() { assertEquals(3, 3) } }\n",
        )
        self._commit("modify acceptance test")
        self._assert_blocked("acceptance test edited after it was written")

    def test_scope_budget_is_enforced(self):
        self._add_acceptance()
        self._write("mobile/app/src/main/java/Feature.kt", "class Feature {\n" + "  // change\n" * 12 + "}\n")
        self._commit()
        result = self._run_gate(max_lines=5)
        self.assertNotEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("split the task", result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
