#!/usr/bin/env python3
"""Guard every continuation in the Q8 harness command against shell escaping regressions."""
from pathlib import Path
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "build_friday_asm_worker.sh"


class WorkerScriptContinuationTest(unittest.TestCase):
    def test_q8_layout_invocation_and_all_options_use_one_continuation(self):
        lines = SCRIPT.read_text(encoding="utf-8").splitlines()
        matches = [i for i, line in enumerate(lines) if "scripts/tests/test_q8_layout.py" in line]
        self.assertEqual(len(matches), 1, "expected exactly one Q8 layout harness invocation")
        start = matches[0]
        command = lines[start:start + 4]
        self.assertEqual(len(command), 4, "expected Q8 harness plus three option lines")
        self.assertIn("scripts/tests/test_q8_layout.py", command[0])
        self.assertTrue(command[1].lstrip().startswith("--source"))
        self.assertTrue(command[2].lstrip().startswith("--assembler"))
        self.assertTrue(command[3].lstrip().startswith("--linker"))
        for offset, line in enumerate(command):
            trailing_backslashes = len(line) - len(line.rstrip("\\"))
            self.assertEqual(
                trailing_backslashes,
                1,
                f"Q8 harness command line {start + offset + 1} must end in exactly one shell continuation backslash",
            )


if __name__ == "__main__":
    unittest.main(verbosity=2)
