#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PIN="2c81c44dcd4ad2577bd79664e56a875bb5fe3c27"
WORK="${RUNNER_TEMP:-${TMPDIR:-/tmp}}/friday-llm-asm-${PIN}"
DEST_DIR="$ROOT/mobile/app/src/main/jniLibs/arm64-v8a"
PORTABLE_DEST="$DEST_DIR/libfriday_asm_worker.so"
FAST_DEST="$DEST_DIR/libfriday_asm_worker_fast.so"

REQUIRED_TOOLS=(git make python3 aarch64-linux-gnu-as aarch64-linux-gnu-ld readelf file)
if [[ "${FRIDAY_SKIP_WORKER_RUNTIME_TESTS:-false}" != "true" ]]; then
  REQUIRED_TOOLS+=(qemu-aarch64)
fi
for tool in "${REQUIRED_TOOLS[@]}"; do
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
# The worker source tree is cached between CI runs. checkout to the same
# detached commit does not discard a prior run's patched loader.s; reset all
# tracked files before applying the exact-context patch again. Ignored build
# directories remain available as incremental caches.
git -C "$WORK" reset --hard "$PIN"
git -C "$WORK" diff --quiet -- aarch64/loader.s || {
  echo "Pinned llm.asm loader.s is dirty after reset; refusing to patch" >&2
  exit 2
}
ACTUAL="$(git -C "$WORK" rev-parse HEAD)"
[[ "$ACTUAL" == "$PIN" ]] || {
  echo "llm.asm source pin mismatch: expected $PIN, got $ACTUAL" >&2
  exit 2
}

validate_worker() {
  local binary="$1"
  [[ -s "$binary" ]] || { echo "AArch64 worker build produced no binary: $binary" >&2; exit 1; }
  file "$binary" | grep -q "ARM aarch64" || {
    file "$binary" >&2
    echo "Worker is not an AArch64 ELF: $binary" >&2
    exit 1
  }
  readelf -h "$binary" | grep -q "Machine:.*AArch64" || {
    echo "Worker ELF machine check failed: $binary" >&2
    exit 1
  }
}

# Differential diagnosis: build the pinned upstream worker before applying
# Friday's patch. This isolates fixture/reference failures from mmap regressions.
BASELINE_FAST_BIN="$WORK/build-upstream-baseline/a64/asm-llm"
if [[ "${FRIDAY_COMPARE_UPSTREAM_BASELINE:-false}" == "true" ]]; then
  make -C "$WORK" BUILD=build-upstream-baseline inference-a64 \
    A64_PREFIX=aarch64-linux-gnu- A64_PORTABLE=0 A64_EXACT=0 Q8_VARIANT=rt
  validate_worker "$BASELINE_FAST_BIN"
fi

# Friday-only patch rejects raw GGUF matrix mapping. Native .asmbin rows may
# use read-only mmap after the app verifies the converted artifact; gg_q8_rows
# converts each GGUF block sequence (scale, 32 values) into engine rows.
PATCH_FILE="$ROOT/scripts/patches/llm.asm/0001-demand-page-direct-matrices.patch"
test -s "$PATCH_FILE"
python3 "$ROOT/scripts/apply_friday_asm_patch.py" "$WORK" "$PATCH_FILE"
python3 "$ROOT/scripts/tests/test_apply_friday_asm_patch.py"

# Keep a portable ARMv8.0 worker for devices without dotprod/LSE. It supports
# models whose matrix formats can be converted to Q8_0; it deliberately rejects
# Q4_K matrices, which require the optimized SDOT worker.
make -C "$WORK" BUILD=build-portable inference-a64 \
  A64_PREFIX=aarch64-linux-gnu- A64_PORTABLE=1 A64_EXACT=0 Q8_VARIANT=15
PORTABLE_BIN="$WORK/build-portable/a64/asm-llm"

# Also build the ARMv8.2 fast worker. Its runtime selector chooses among the
# dotprod/i8mm kernels using the actual CPU feature set; the Android selector
# below only launches it when dotprod + LSE are common to all online CPUs.
make -C "$WORK" BUILD=build-fast inference-a64 \
  A64_PREFIX=aarch64-linux-gnu- A64_PORTABLE=0 A64_EXACT=0 Q8_VARIANT=rt
FAST_BIN="$WORK/build-fast/a64/asm-llm"

validate_worker "$PORTABLE_BIN"
validate_worker "$FAST_BIN"
mkdir -p "$DEST_DIR"
install -m 0755 "$PORTABLE_BIN" "$PORTABLE_DEST"
install -m 0755 "$FAST_BIN" "$FAST_DEST"

if [[ "${FRIDAY_SKIP_WORKER_RUNTIME_TESTS:-false}" == "true" ]]; then
  echo "Compiled and ELF-validated both AArch64 workers. Runtime/QEMU checks are intentionally skipped; physical-phone inference is the acceptance gate."
  sha256sum "$PORTABLE_DEST" "$FAST_DEST"
  exit 0
fi

# Exercise the portable binary on an ARMv8.0 CPU model and the optimized
# binary on QEMU's feature-rich AArch64 model. --help intentionally exits 1.
set +e
qemu-aarch64 -cpu cortex-a72 "$PORTABLE_DEST" --help > "$WORK/portable-help.txt" 2>&1
PORTABLE_STATUS=$?
qemu-aarch64 -cpu max "$FAST_DEST" --help > "$WORK/fast-help.txt" 2>&1
FAST_STATUS=$?
set -e

[[ "$PORTABLE_STATUS" -eq 1 ]] || {
  cat "$WORK/portable-help.txt" >&2
  echo "Portable AArch64 worker smoke test returned $PORTABLE_STATUS, expected 1." >&2
  exit 1
}
[[ "$FAST_STATUS" -eq 1 ]] || {
  cat "$WORK/fast-help.txt" >&2
  echo "Optimized AArch64 worker smoke test returned $FAST_STATUS, expected 1." >&2
  exit 1
}
grep -q "asm-llm" "$WORK/portable-help.txt"
grep -q "asm-llm" "$WORK/fast-help.txt"

# Go beyond --help: exercise the optimized worker's actual Qwen3.5 GGUF
# loader, mixed Q4_K/Q5_K/Q6_K conversion path and forward pass under QEMU.
# The upstream reference uses NumPy; isolate and pin that build-only dependency.
python3 -m venv "$WORK/test-venv"
"$WORK/test-venv/bin/python" -m pip install --disable-pip-version-check "numpy==2.2.3"
PYTHON="$WORK/test-venv/bin/python"
GGUF_FIXTURES="$WORK/build-friday-gguf-fixtures"
"$PYTHON" "$WORK/aarch64/tests/gen_gguf.py" --out "$GGUF_FIXTURES"
python3 "$ROOT/scripts/tests/test_worker_script_continuations.py"
"$PYTHON" "$ROOT/scripts/tests/test_q8_layout.py" \
  --source "$WORK/aarch64/gguf.s" \
  --assembler aarch64-linux-gnu-as \
  --linker aarch64-linux-gnu-ld \
  --qemu qemu-aarch64

if [[ "${FRIDAY_LLAMA_CPP_GOLDEN:-false}" == "true" ]]; then
  # Independent first-token golden: pinned llama.cpp, mmap enabled, CPU-only.
  # This is deliberately separate from the NumPy reference used by gguf_ref.py.
  LLAMA_CPP_PIN="e922afc6eaafefa3aafe1ef5a806643171b46841"
  LLAMA_CPP_SOURCE="$WORK/llama.cpp"
  mkdir -p "$LLAMA_CPP_SOURCE"
  if [[ ! -d "$LLAMA_CPP_SOURCE/.git" ]]; then
    git -C "$LLAMA_CPP_SOURCE" init
    git -C "$LLAMA_CPP_SOURCE" remote add origin https://github.com/ggml-org/llama.cpp.git
  fi
  git -C "$LLAMA_CPP_SOURCE" fetch --depth=1 origin "$LLAMA_CPP_PIN"
  git -C "$LLAMA_CPP_SOURCE" checkout --detach FETCH_HEAD
[[ "$(git -C "$LLAMA_CPP_SOURCE" rev-parse HEAD)" == "$LLAMA_CPP_PIN" ]] || {
  echo "llama.cpp reference pin mismatch" >&2
  exit 2
}
cmake -S "$ROOT/scripts/tests/llama_cpp_golden" -B "$WORK/llama-golden-build" \
  -DLLAMA_CPP_SOURCE="$LLAMA_CPP_SOURCE"
cmake --build "$WORK/llama-golden-build" --target friday_llama_golden --parallel 2
"$PYTHON" "$ROOT/scripts/tests/test_llama_cpp_golden.py" \
  --gguf "$GGUF_FIXTURES/synth-g1.gguf" \
  --worker "$FAST_DEST" \
  --llama-reference "$WORK/llama-golden-build/friday_llama_golden" \
  --eval-quant "$WORK/scripts/eval_quant.py" \
  --label synthetic-qwen3

# Pin and verify the actual resident model too; the synthetic fixture alone
# cannot establish correctness for the production tokenizer/weight tensors.
QWEN3_Q8_REVISION="23749fefcc72300e3a2ad315e1317431b06b590a"
QWEN3_Q8_SHA256="9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031"
QWEN3_Q8_MODEL="$WORK/Qwen3-0.6B-Q8_0.gguf"
curl --fail --location --retry 3 --retry-all-errors \
  "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/$QWEN3_Q8_REVISION/Qwen3-0.6B-Q8_0.gguf" \
  --output "$QWEN3_Q8_MODEL"
printf '%s  %s\n' "$QWEN3_Q8_SHA256" "$QWEN3_Q8_MODEL" | sha256sum --check --status
# Run the pinned assembly gg_q8_rows routine over first/last rows from every
# Q8_0 tensor in the real model. Report a PASS/FAIL line per tensor, compare
# every output byte to the upstream native converter, then compare dequantized
# engine values with the original GGUF dequantization.
"$PYTHON" "$ROOT/scripts/tests/test_q8_layout.py" \
  --source "$WORK/aarch64/gguf.s" \
  --assembler aarch64-linux-gnu-as \
  --linker aarch64-linux-gnu-ld \
  --qemu qemu-aarch64 \
  --model "$QWEN3_Q8_MODEL" \
  --converter "$WORK/scripts/gguf_to_asmbin.py"
"$PYTHON" "$ROOT/scripts/tests/test_llama_cpp_golden.py" \
  --gguf "$QWEN3_Q8_MODEL" \
  --worker "$FAST_DEST" \
  --llama-reference "$WORK/llama-golden-build/friday_llama_golden" \
  --eval-quant "$WORK/scripts/eval_quant.py" \
  --label qwen3-0.6b-q8_0

# Exercise the engine's native .asmbin path as well. This upstream converter
# is the format oracle; the Android install-time streaming converter must
# later produce the same layout before this path is enabled on-device.
QWEN3_Q8_ASMBIN="$WORK/Qwen3-0.6B-Q8_0.asmbin"
"$PYTHON" "$WORK/scripts/gguf_to_asmbin.py" "$QWEN3_Q8_MODEL" "$QWEN3_Q8_ASMBIN"
test -s "$QWEN3_Q8_ASMBIN"
sha256sum "$QWEN3_Q8_ASMBIN"
# Compare the Android production Kotlin converter byte-for-byte with the
# independently verified Python format oracle on the same pinned real model.
FRIDAY_QWEN3_GGUF="$QWEN3_Q8_MODEL" \
FRIDAY_QWEN3_ASMBIN_REFERENCE="$QWEN3_Q8_ASMBIN" \
FRIDAY_REQUIRE_QWEN3_KOTLIN_GOLDEN=true \
  ./gradlew --no-configuration-cache :mobile:app:testDebugUnitTest \
    --tests "ai.friday.assistant.model.storage.GgufToAsmbinConverterGoldenTest"
"$PYTHON" "$ROOT/scripts/tests/test_llama_cpp_golden.py" \
  --gguf "$QWEN3_Q8_MODEL" \
  --worker-model "$QWEN3_Q8_ASMBIN" \
  --worker "$FAST_DEST" \
  --llama-reference "$WORK/llama-golden-build/friday_llama_golden" \
  --eval-quant "$WORK/scripts/eval_quant.py" \
  --label qwen3-0.6b-q8_0-asmbin
fi

if [[ "${FRIDAY_COMPARE_UPSTREAM_BASELINE:-false}" == "true" ]]; then
  echo "Running pinned unpatched upstream worker against the Q4_K_M GGUF reference fixture."
  set +e
  "$PYTHON" "$WORK/scripts/gguf_ref.py" \
    --gguf "$GGUF_FIXTURES/synth-q3-q4km.gguf" \
    --bin "$BASELINE_FAST_BIN" \
    --run "qemu-aarch64 -cpu max" \
    --threads 2 --act-quant --tol 0.05 --tight 1e-5 --min-tight 1 \
    --tokens 17 --tokens 42,7 --tokens 900,33,5 \
    > "$WORK/gguf-ref-upstream-baseline-q4.log" 2>&1
  BASELINE_Q4_STATUS=$?
  set -e
  cat "$WORK/gguf-ref-upstream-baseline-q4.log"
  echo "UPSTREAM_Q4_BASELINE_STATUS=$BASELINE_Q4_STATUS"

  echo "Running the same all-Q8_0 synth-g1 fixture on the pinned unpatched upstream worker."
  set +e
  "$PYTHON" "$WORK/scripts/gguf_ref.py" \
    --gguf "$GGUF_FIXTURES/synth-g1.gguf" \
    --bin "$BASELINE_FAST_BIN" \
    --run "qemu-aarch64 -cpu max" \
    --threads 2 --act-quant --tol 0.05 --tight 1e-5 --min-tight 1 \
    --tokens 17 --tokens 42,7 --tokens 900,33,5 \
    > "$WORK/gguf-ref-upstream-baseline-q8.log" 2>&1
  BASELINE_Q8_STATUS=$?
  set -e
  cat "$WORK/gguf-ref-upstream-baseline-q8.log"
  echo "UPSTREAM_Q8_BASELINE_STATUS=$BASELINE_Q8_STATUS"

  if [[ "$BASELINE_Q4_STATUS" -ne 0 || "$BASELINE_Q8_STATUS" -ne 0 ]]; then
    echo "Pinned unpatched baseline failed Q4 or all-Q8_0 fixture; Friday's mmap patch is not yet isolated." >&2
    exit 1
  fi
fi

# The all-Q8_0 synth-g1 fixture exercises the real gg_q8_rows conversion path
# under QEMU and compares first-token/subsequent logits against the independent
# NumPy reference. Keep mixed-quant and Q7-tokenizer fixtures as regression gates.
for model in synth-g1.gguf synth-q3-q4km.gguf synth-q7-pieces.gguf; do
  "$PYTHON" "$WORK/scripts/gguf_ref.py" \
    --gguf "$GGUF_FIXTURES/$model" \
    --bin "$FAST_DEST" \
    --run "qemu-aarch64 -cpu max" \
    --threads 2 --act-quant --tol 0.05 --tight 1e-5 --min-tight 1 \
    --tokens 17 --tokens 42,7 --tokens 900,33,5
done

# Also exercise GGUF Q8_0 conversion with the portable ARMv8.0 worker.
"$PYTHON" "$WORK/scripts/gguf_ref.py" \
  --gguf "$GGUF_FIXTURES/synth-g1.gguf" \
  --bin "$PORTABLE_DEST" \
  --run "qemu-aarch64 -cpu cortex-a72" \
  --threads 2 --act-quant --tol 0.05 --tight 1e-5 --min-tight 1 \
  --tokens 17 --tokens 42,7 --tokens 900,33,5

# Also force the interleaved Q4 kernel once; this catches regressions hidden by
# the default scalar Q4 path while keeping the reference and token set fixed.
"$PYTHON" "$WORK/scripts/gguf_ref.py" \
  --gguf "$GGUF_FIXTURES/synth-q3-q4km.gguf" \
  --bin "$FAST_DEST" \
  --run "qemu-aarch64 -cpu max" \
  --threads 2 --act-quant --tol 0.05 --tight 1e-5 --min-tight 1 \
  --tokens 17 --tokens 42,7 --tokens 900,33,5 \
  -- --kernel il16sdot --q4-kernel q4il

# Friday's native semantic-memory path depends on the same worker's POINT/HIDDEN
# protocol. Exercise the actual pinned AArch64 binary (not a Kotlin mock) under
# QEMU using Qwen3.5-shaped .asmbin fixtures. The upstream worker test verifies
# HIDDEN frame order, final-normalised vectors against reference LM-head logits,
# independent groups, repeatability, malformed-frame rejection and cancellation.
POINT_FIXTURES="$WORK/build-friday-point-fixtures"
"$PYTHON" "$WORK/aarch64/tests/gen_synth_model.py" --out "$POINT_FIXTURES" --arch qwen35 --shapes q1,q2,q3
for worker in "$PORTABLE_DEST" "$FAST_DEST"; do
  "$PYTHON" "$WORK/aarch64/tests/worker_test.py" \
    --bin "$worker" \
    --models "$POINT_FIXTURES" \
    --run "qemu-aarch64 -cpu max" \
    --arch qwen35 --group point --threads 2 --timeout 300
done

echo "Built and exercised portable + optimized workers from jpr5/llm.asm@$PIN"
sha256sum "$PORTABLE_DEST" "$FAST_DEST"
