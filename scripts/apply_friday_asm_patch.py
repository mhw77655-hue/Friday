#!/usr/bin/env python3
"""Apply Friday's pinned llm.asm patch with fail-closed exact-context matching.

This deliberately avoids fuzzy offsets: every old hunk must occur exactly once
in the pinned upstream file, and declared unified-diff line counts are checked.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path


def parse_patch(patch_path: Path):
    lines = patch_path.read_text(encoding="utf-8").splitlines(keepends=True)
    target = None
    hunks = []
    current = None
    for line in lines:
        if line.startswith("+++ b/"):
            target = line[6:].strip()
        elif line.startswith("@@ "):
            match = re.match(r"@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@", line)
            if not match:
                raise ValueError(f"Unsupported hunk header: {line.rstrip()}")
            if current is not None:
                hunks.append(current)
            current = {
                "old_expected": int(match.group(2) or "1"),
                "new_expected": int(match.group(4) or "1"),
                "old": [],
                "new": [],
            }
        elif current is not None:
            if line.startswith("\\ No newline"):
                continue
            if not line or line[0] not in " +-":
                raise ValueError(f"Unexpected patch line: {line!r}")
            payload = line[1:]
            if line[0] in " -":
                current["old"].append(payload)
            if line[0] in " +":
                current["new"].append(payload)
    if current is not None:
        hunks.append(current)
    if not target or not hunks:
        raise ValueError("Patch must contain one target file and at least one hunk")
    for index, hunk in enumerate(hunks, 1):
        if len(hunk["old"]) != hunk["old_expected"]:
            raise ValueError(f"Hunk {index}: old line count mismatch")
        if len(hunk["new"]) != hunk["new_expected"]:
            raise ValueError(f"Hunk {index}: new line count mismatch")
    return target, hunks


def apply_exact(root: Path, patch_path: Path) -> Path:
    target, hunks = parse_patch(patch_path)
    path = root / target
    original = path.read_text(encoding="utf-8")
    source_lines = original.splitlines(keepends=True)

    for index, hunk in enumerate(hunks, 1):
        old = hunk["old"]
        matches = [
            start for start in range(0, len(source_lines) - len(old) + 1)
            if source_lines[start:start + len(old)] == old
        ]
        if len(matches) != 1:
            raise RuntimeError(
                f"Hunk {index}: expected exactly one exact context match in "
                f"{target}, found {len(matches)}; refusing fuzzy application"
            )
        start = matches[0]
        source_lines[start:start + len(old)] = hunk["new"]

    result = "".join(source_lines)
    temp = path.with_suffix(path.suffix + ".friday-patch-tmp")
    temp.write_text(result, encoding="utf-8", newline="")
    temp.replace(path)
    return path


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: apply_friday_asm_patch.py UPSTREAM_ROOT PATCH_FILE", file=sys.stderr)
        return 2
    root, patch = Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve()
    try:
        target = apply_exact(root, patch)
    except Exception as exc:
        print(f"Friday exact patch application failed: {exc}", file=sys.stderr)
        return 1
    print(f"Applied Friday patch with exact unique contexts: {target}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
