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

    def test_demand_page_patch_never_maps_q4k_without_conversion(self):
        patch = (
            Path(__file__).resolve().parents[1]
            / "patches/llm.asm/0001-demand-page-direct-matrices.patch"
        ).read_text(encoding="utf-8")
        start = patch.index("+        ldr     x3, [x9, #ME_SEG + SEG_FMT]")
        end = patch.index("+        ldr     x4, [x9, #ME_SEG + SEG_SRS]", start)
        eligibility = patch[start:end]
        self.assertIn("cmp     x17, #0", eligibility)
        self.assertIn("b.ne    .Lml_plan_anon", eligibility)
        self.assertIn("cmp     x3, #MF_ASMBIN", eligibility)
        self.assertNotIn("MF_GG_Q4_K", eligibility)
        self.assertIn("gg_q4k_rows: it permutes packed codes and scale metadata", patch)
        self.assertIn("HDR_LAYER_STRIDE", patch)
        self.assertIn("cbz     x16, .Lml_plan_anon", patch)

    def test_gguf_direct_mapping_is_disabled_until_native_layout_conversion(self):
        patch = (
            Path(__file__).resolve().parents[1]
            / "patches/llm.asm/0001-demand-page-direct-matrices.patch"
        ).read_text(encoding="utf-8")
        self.assertIn("SAFETY HOLD: raw GGUF Q8_0 bytes are not the engine's gg_q8_rows layout", patch)
        self.assertIn("+        cmp     x16, #1", patch)
        self.assertIn("+        b.eq    .Lml_plan_anon", patch)
        self.assertIn("+        cmp     x16, #0", patch)
        self.assertIn("MF_ASMBIN", patch)
        self.assertIn("gg_q8_rows", patch)

    def test_file_backed_matrix_uses_common_completion_with_mapped_pointer(self):
        patch = (
            Path(__file__).resolve().parents[1]
            / "patches/llm.asm/0001-demand-page-direct-matrices.patch"
        ).read_text(encoding="utf-8")
        start = patch.index("+.Lml_matrix_file_backed:")
        end = patch.index("\n 15:", start)
        file_backed = patch[start:end]
        self.assertIn("+        blr     x9", file_backed)
        self.assertIn("+        mov     x27, x0", file_backed)
        self.assertIn("+        mov     x2, #PROT_READ", patch)
        self.assertIn("+        mov     x3, #MAP_PRIVATE", patch)
        self.assertIn("+        b       18f", file_backed)
        self.assertNotIn("+        str     x0, [x9]", file_backed)
        # x5 is the loader's accumulated huge-page policy flag; segment
        # validation must use scratch registers instead of clobbering it.
        plan = patch[patch.index("+        ldr     x16, [x9, #ME_NSEG]"):patch.index("+.Lml_map_direct:")]
        self.assertIn("+        mov     x17, #0", plan)
        self.assertIn("+        cmp     x17, x16", plan)
        self.assertNotIn("+        mov     x5, #0", plan)

    def test_worker_build_resets_cached_upstream_before_exact_patch(self):
        script = (
            Path(__file__).resolve().parents[1]
            / "build_friday_asm_worker.sh"
        ).read_text(encoding="utf-8")
        reset = script.index('git -C "$WORK" reset --hard "$PIN"')
        apply = script.index('apply_friday_asm_patch.py')
        self.assertLess(reset, apply)
        self.assertIn('git -C "$WORK" diff --quiet -- aarch64/loader.s', script)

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
