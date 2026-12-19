#!/usr/bin/env python3
"""Guard every Q8 harness command continuation against shell escaping regressions."""
from pathlib import Path
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "build_friday_asm_worker.sh"


class WorkerScriptContinuationTest(unittest.TestCase):
    def test_every_q8_layout_invocation_and_option_uses_one_continuation(self):
        lines = SCRIPT.read_text(encoding="utf-8").splitlines()
        matches = [i for i, line in enumerate(lines) if "scripts/tests/test_q8_layout.py" in line]
        self.assertGreaterEqual(matches.__len__(), 1, "expected at least one Q8 layout harness invocation")
        for start in matches:
            with self.subTest(line=start + 1):
                command = lines[start:start + 4]
                self.assertEqual(len(command), 4, "expected Q8 harness plus three option lines")
                self.assertIn("scripts/tests/test_q8_layout.py", command[0])
                self.assertTrue(command[1].lstrip().startswith("--source"))
                self.assertTrue(command[2].lstrip().startswith("--assembler"))
                self.assertTrue(command[3].lstrip().startswith("--linker"))
                for offset, line in enumerate(command):
                    trailing_backslashes = len(line) - len(line.rstrip("\\\\"))
                    self.assertEqual(
                        trailing_backslashes,
                        1,
                        f"Q8 harness command line {start + offset + 1} must end in exactly one shell continuation backslash",
                    )


if __name__ == "__main__":
    unittest.main(verbosity=2)
