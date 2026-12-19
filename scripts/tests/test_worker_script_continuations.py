#!/usr/bin/env python3
"""Guard every Q8 harness command continuation against shell escaping regressions."""
from pathlib import Path
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "build_friday_asm_worker.sh"


class WorkerScriptContinuationTest(unittest.TestCase):
    def test_every_q8_layout_invocation_continues_all_arguments_safely(self):
        lines = SCRIPT.read_text(encoding="utf-8").splitlines()
        starts = [
            index
            for index, line in enumerate(lines)
            if "scripts/tests/test_q8_layout.py" in line
        ]
        self.assertGreaterEqual(len(starts), 1, "expected at least one Q8 layout harness invocation")

        for start in starts:
            with self.subTest(line=start + 1):
                command = [lines[start]]
                while command[-1].rstrip().endswith("\\"):
                    next_line = start + len(command)
                    self.assertLess(next_line, len(lines), "continued Q8 command is truncated")
                    command.append(lines[next_line])

                joined = "\n".join(command)
                for option in ("--source", "--assembler", "--linker", "--qemu"):
                    self.assertIn(option, joined, f"Q8 invocation at line {start + 1} omits {option}")

                for offset, line in enumerate(command):
                    trailing = len(line) - len(line.rstrip("\\"))
                    expected = 0 if offset == len(command) - 1 else 1
                    self.assertEqual(
                        trailing,
                        expected,
                        f"Q8 command line {start + offset + 1} must have "
                        f"{expected} trailing continuation backslash(es)",
                    )


if __name__ == "__main__":
    unittest.main(verbosity=2)
