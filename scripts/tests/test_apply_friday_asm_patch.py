import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from apply_friday_asm_patch import apply_exact


class ExactPatchApplicationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        (self.root / "aarch64").mkdir()
        (self.root / "aarch64/loader.s").write_text("alpha\nbeta\ngamma\n", encoding="utf-8")
        self.patch = self.root / "change.patch"

    def tearDown(self):
        self.temp.cleanup()

    def test_applies_one_exact_hunk(self):
        self.patch.write_text(
            "diff --git a/aarch64/loader.s b/aarch64/loader.s\n"
            "--- a/aarch64/loader.s\n+++ b/aarch64/loader.s\n"
            "@@ -1,3 +1,3 @@\n alpha\n-beta\n+BETA\n gamma\n",
            encoding="utf-8",
        )
        apply_exact(self.root, self.patch)
        self.assertEqual(
            (self.root / "aarch64/loader.s").read_text(encoding="utf-8"),
            "alpha\nBETA\ngamma\n",
        )

    def test_refuses_missing_context(self):
        self.patch.write_text(
            "--- a/aarch64/loader.s\n+++ b/aarch64/loader.s\n"
            "@@ -1,1 +1,1 @@\n-absent\n+replacement\n",
            encoding="utf-8",
        )
        with self.assertRaisesRegex(RuntimeError, "found 0"):
            apply_exact(self.root, self.patch)

    def test_refuses_ambiguous_context(self):
        (self.root / "aarch64/loader.s").write_text("same\nsame\n", encoding="utf-8")
        self.patch.write_text(
            "--- a/aarch64/loader.s\n+++ b/aarch64/loader.s\n"
            "@@ -1,1 +1,1 @@\n-same\n+changed\n",
            encoding="utf-8",
        )
        with self.assertRaisesRegex(RuntimeError, "found 2"):
            apply_exact(self.root, self.patch)

    def test_rejects_incorrect_hunk_counts(self):
        self.patch.write_text(
            "--- a/aarch64/loader.s\n+++ b/aarch64/loader.s\n"
            "@@ -1,2 +1,1 @@\n alpha\n",
            encoding="utf-8",
        )
        with self.assertRaisesRegex(ValueError, "line count mismatch"):
            apply_exact(self.root, self.patch)


if __name__ == "__main__":
    unittest.main()
