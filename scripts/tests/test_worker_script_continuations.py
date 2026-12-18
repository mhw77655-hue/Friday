#!/usr/bin/env python3
"""Guard the worker build's Python Q8 harness command against shell escaping regressions."""
from pathlib import Path
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "build_friday_asm_worker.sh"


class WorkerScriptContinuationTest(unittest.TestCase):
    def test_q8_layout_invocation_uses_one_line_continuation(self):
        lines = SCRIPT.read_text(encoding="utf-8").splitlines()
        matches = [line for line in lines if "scripts/tests/test_q8_layout.py" in line]
        self.assertEqual(len(matches), 1, "expected exactly one Q8 layout harness invocation")
        line = matches[0].rstrip()
        trailing_backslashes = len(line) - len(line.rstrip("\\"))
        self.assertEqual(
            trailing_backslashes,
            1,
            "Q8 harness command must end in exactly one shell continuation backslash",
        )


if __name__ == "__main__":
    unittest.main(verbosity=2)
