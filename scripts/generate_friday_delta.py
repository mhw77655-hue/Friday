#!/usr/bin/env python3
"""Generate a BSDIFF40 delta between two exact production APK releases."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def generate_delta(base_apk: Path, base_metadata: Path, target_apk: Path,
                   target_metadata: Path, output_patch: Path,
                   bsdiff_binary: str = "bsdiff") -> dict:
    base = json.loads(base_metadata.read_text(encoding="utf-8"))
    target = json.loads(target_metadata.read_text(encoding="utf-8"))
    if base.get("application_id") != target.get("application_id"):
        raise ValueError("delta_package_identity_mismatch")
    normalize_cert = lambda value: str(value).replace(":", "").replace(" ", "").upper()
    if normalize_cert(base.get("certificate_sha256")) != normalize_cert(target.get("certificate_sha256")):
        raise ValueError("delta_signing_identity_mismatch")
    if int(target.get("version_code", 0)) <= int(base.get("version_code", 0)):
        raise ValueError("delta_version_not_monotonic")
    base_hash = sha256(base_apk)
    target_hash = sha256(target_apk)
    if base_hash != str(base.get("apk_sha256", "")).lower():
        raise ValueError("delta_base_apk_hash_mismatch")
    if target_hash != str(target.get("apk_sha256", "")).lower():
        raise ValueError("delta_target_apk_hash_mismatch")

    output_patch.parent.mkdir(parents=True, exist_ok=True)
    output_patch.unlink(missing_ok=True)
    subprocess.run([bsdiff_binary, str(base_apk), str(target_apk), str(output_patch)], check=True)
    if not output_patch.is_file() or output_patch.stat().st_size < 32:
        output_patch.unlink(missing_ok=True)
        raise ValueError("delta_generator_output_invalid")
    with output_patch.open("rb") as stream:
        if stream.read(8) != b"BSDIFF40":
            output_patch.unlink(missing_ok=True)
            raise ValueError("delta_generator_format_invalid")

    patch_size = output_patch.stat().st_size
    target_size = target_apk.stat().st_size
    if patch_size >= target_size:
        output_patch.unlink(missing_ok=True)
        target.pop("delta", None)
        target_metadata.write_text(json.dumps(target, separators=(",", ":"), sort_keys=True) + "\n",
                                   encoding="utf-8")
        return {"available": False, "reason": "patch_not_smaller", "patch_size": patch_size,
                "target_size": target_size}

    target["delta"] = {
        "algorithm": "BSDIFF40",
        "asset_name": output_patch.name,
        "base_version_code": int(base["version_code"]),
        "base_apk_sha256": base_hash,
        "patch_sha256": sha256(output_patch),
        "patch_size_bytes": patch_size,
        "target_apk_size_bytes": target_size,
        "target_apk_sha256": target_hash,
    }
    target_metadata.write_text(json.dumps(target, separators=(",", ":"), sort_keys=True) + "\n",
                               encoding="utf-8")
    return {"available": True, "patch_size": patch_size, "target_size": target_size,
            "base_version_code": int(base["version_code"]), "target_version_code": int(target["version_code"])}


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-apk", type=Path, required=True)
    parser.add_argument("--base-metadata", type=Path, required=True)
    parser.add_argument("--target-apk", type=Path, required=True)
    parser.add_argument("--target-metadata", type=Path, required=True)
    parser.add_argument("--output-patch", type=Path, required=True)
    parser.add_argument("--bsdiff", default="bsdiff")
    args = parser.parse_args()
    result = generate_delta(args.base_apk, args.base_metadata, args.target_apk,
                            args.target_metadata, args.output_patch, args.bsdiff)
    print(json.dumps(result, sort_keys=True))
    with open(os.environ.get("GITHUB_OUTPUT", "/dev/null"), "a", encoding="utf-8") as output:
        output.write(f"available={'true' if result['available'] else 'false'}\n")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        print(f"delta generation failed: {error}", file=sys.stderr)
        raise SystemExit(1)
