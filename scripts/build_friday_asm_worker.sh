#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PIN="2c81c44dcd4ad2577bd79664e56a875bb5fe3c27"
WORK="${RUNNER_TEMP:-${TMPDIR:-/tmp}}/friday-llm-asm-${PIN}"
DEST="$ROOT/mobile/app/src/main/jniLibs/arm64-v8a/libfriday_asm_worker.so"

for tool in git make aarch64-linux-gnu-as aarch64-linux-gnu-ld readelf file qemu-aarch64; do
  command -v "$tool" >/dev/null || {
    echo "Missing required AArch64 worker build tool: $tool" >&2
    exit 2
  }
done

if [[ ! -d "$WORK/.git" ]]; then
  rm -rf "$WORK"
  git clone --no-checkout https://github.com/jpr5/llm.asm.git "$WORK"
fi
git -C "$WORK" checkout --detach "$PIN"
ACTUAL="$(git -C "$WORK" rev-parse HEAD)"
[[ "$ACTUAL" == "$PIN" ]] || {
  echo "llm.asm source pin mismatch: expected $PIN, got $ACTUAL" >&2
  exit 2
}

# The selected downstream AArch64 port is pure A64 Linux assembly. Build the
# ARMv8.0 portable fast engine so the APK does not require dotprod/LSE CPU
# features. Q8 variant 15 is the portable kernel; its fast build supports Q4_K.
make -C "$WORK" inference-a64 A64_PREFIX=aarch64-linux-gnu- A64_PORTABLE=1 A64_EXACT=0 Q8_VARIANT=15
BIN="$WORK/build/a64/asm-llm"
[[ -s "$BIN" ]] || { echo "AArch64 worker build produced no binary." >&2; exit 1; }
file "$BIN" | grep -q "ARM aarch64" || {
  file "$BIN" >&2
  echo "Worker is not an AArch64 ELF." >&2
  exit 1
}
readelf -h "$BIN" | grep -q "Machine:.*AArch64" || {
  echo "Worker ELF machine check failed." >&2
  exit 1
}

mkdir -p "$(dirname "$DEST")"
install -m 0755 "$BIN" "$DEST"

# Exercise the real static AArch64 executable under an ARMv8.0 CPU model.
# --help intentionally exits 1 after printing the usage banner.
set +e
qemu-aarch64 -cpu cortex-a72 "$DEST" --help > "$WORK/worker-help.txt" 2>&1
HELP_STATUS=$?
set -e
[[ "$HELP_STATUS" -eq 1 ]] || {
  cat "$WORK/worker-help.txt" >&2
  echo "AArch64 worker QEMU smoke test returned $HELP_STATUS, expected 1." >&2
  exit 1
}
grep -q "asm-llm" "$WORK/worker-help.txt" || {
  cat "$WORK/worker-help.txt" >&2
  echo "AArch64 worker did not print its usage banner." >&2
  exit 1
}

echo "Built and smoke-tested $DEST from jpr5/llm.asm@$PIN"
sha256sum "$DEST"
