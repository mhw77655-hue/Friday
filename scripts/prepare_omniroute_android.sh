#!/usr/bin/env bash
set -euo pipefail

CURRENT_STAGE="initialization"
friday_on_error() {
  local status="$1"
  local line="$2"
  local command="$3"
  trap - ERR
  echo "::error::Friday OmniRoute runtime preparation failed: stage=$CURRENT_STAGE line=$line exit=$status command=$command"
  echo "[Friday OmniRoute] Disk and inode diagnostics at failure:"
  df -h "$ROOT" 2>&1 || true
  df -i "$ROOT" 2>&1 || true
  echo "[Friday OmniRoute] Runtime output diagnostics:"
  ls -lh "$OUT" "$ROOT/mobile/app/src/main/assets/omniroute-runtime.zip" 2>&1 || true
  exit "$status"
}
trap 'friday_on_error "$?" "$LINENO" "$BASH_COMMAND"' ERR

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK="${RUNNER_TEMP:-$ROOT/.build}/friday-omniroute-android"
SDK_ARCHIVE="$WORK/nodejs-mobile-android.zip"
SDK_DIR="$WORK/node-sdk"
OMNIROUTE_DIR="$WORK/OmniRoute"
STAGING="$WORK/standalone"
OUT="$ROOT/friday-omniroute-android-runtime.zip"

NODE_TAG="v24.22.1-0"
NODE_URL="https://github.com/fogtape/nodejs-mobile/releases/download/$NODE_TAG/nodejs-mobile-android-24.22.1-0.zip"
NODE_SHA256="d6fd9f610fe5d81fede8f0d400c5a62723247725a19831835f15abf4f0604250"
OMNIROUTE_REF="release/v3.8.56"
OMNIROUTE_COMMIT="1644dcc888f310047d4938f003ea535579475485"
WREQ_VERSION="3.2.0"

command -v curl >/dev/null
command -v unzip >/dev/null
command -v zip >/dev/null
command -v git >/dev/null
command -v python3 >/dev/null
command -v npm >/dev/null
command -v sha256sum >/dev/null
command -v file >/dev/null
python3 -m py_compile "$ROOT/scripts/patch_omniroute_android.py"

rm -rf "$WORK" "$ROOT/mobile/app/src/main/cpp/node-include"
mkdir -p "$SDK_DIR" "$STAGING" \
  "$ROOT/mobile/app/src/main/jniLibs/arm64-v8a" \
  "$ROOT/mobile/app/src/main/jniLibs/x86_64" \
  "$ROOT/mobile/app/src/main/assets"

CURRENT_STAGE="download-and-verify-node-sdk"
echo "[Friday OmniRoute] Downloading pinned Android Node.js $NODE_TAG SDK"
curl --fail --location --retry 3 --retry-all-errors "$NODE_URL" --output "$SDK_ARCHIVE"
echo "$NODE_SHA256  $SDK_ARCHIVE" | sha256sum --check
unzip -q "$SDK_ARCHIVE" -d "$SDK_DIR"

HEADER_FILE="$(find "$SDK_DIR" -type f -path '*/include/node/node.h' -print -quit)"
if [[ -z "$HEADER_FILE" ]]; then
  echo "::error::Pinned Node Android SDK does not contain include/node/node.h"
  exit 1
fi
cp -a "$(dirname "$HEADER_FILE")/." "$ROOT/mobile/app/src/main/cpp/node-include/"

# Node Mobile's libnode.so is linked against the Android NDK's shared
# libc++ runtime. Package that runtime beside libnode for every shipped ABI;
# Android's linker does not provide libc++_shared.so as a system library.
NDK_ROOT="${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/27.3.13750724}"
if [[ ! -s "$NDK_ROOT/source.properties" ]]; then
  echo "::error::Pinned Android NDK 27.3.13750724 is required to package libc++_shared.so"
  exit 1
fi
NDK_HOST_TAG="linux-x86_64"
CURRENT_STAGE="package-node-runtime-libraries"
for ABI in arm64-v8a x86_64; do
  NODE_LIB="$(find "$SDK_DIR" -type f -path "*/$ABI/libnode.so" -print -quit)"
  if [[ -z "$NODE_LIB" ]]; then
    echo "::error::Pinned Node Android SDK has no libnode.so for $ABI"
    exit 1
  fi
  ABI_DIR="$(dirname "$NODE_LIB")"
  cp -a "$ABI_DIR"/*.so "$ROOT/mobile/app/src/main/jniLibs/$ABI/"
  case "$ABI" in
    arm64-v8a) NDK_TRIPLE="aarch64-linux-android" ;;
    x86_64) NDK_TRIPLE="x86_64-linux-android" ;;
  esac
  CXX_RUNTIME="$NDK_ROOT/toolchains/llvm/prebuilt/$NDK_HOST_TAG/sysroot/usr/lib/$NDK_TRIPLE/libc++_shared.so"
  if [[ ! -s "$CXX_RUNTIME" ]]; then
    echo "::error::Android NDK libc++_shared.so is missing for $ABI ($CXX_RUNTIME)"
    exit 1
  fi
  install -m 0644 "$CXX_RUNTIME" "$ROOT/mobile/app/src/main/jniLibs/$ABI/libc++_shared.so"
  test -s "$ROOT/mobile/app/src/main/jniLibs/$ABI/libnode.so"
  test -s "$ROOT/mobile/app/src/main/jniLibs/$ABI/libc++_shared.so"
done

echo "[Friday OmniRoute] Checking out pinned OmniRoute $OMNIROUTE_REF"
# A release branch can advance after its release commit is tagged. Fetch the
# reviewed immutable commit directly instead of cloning the moving branch head.
git init "$OMNIROUTE_DIR"
git -C "$OMNIROUTE_DIR" remote add origin https://github.com/cheaper-inference/OmniRoute.git
git -C "$OMNIROUTE_DIR" fetch --depth 1 origin "$OMNIROUTE_COMMIT"
git -C "$OMNIROUTE_DIR" checkout --detach FETCH_HEAD
ACTUAL_OMNIROUTE_COMMIT="$(git -C "$OMNIROUTE_DIR" rev-parse HEAD)"
test "$ACTUAL_OMNIROUTE_COMMIT" = "$OMNIROUTE_COMMIT" || {
  echo "::error::OmniRoute source revision differs from the reviewed immutable commit."
  exit 1
}
python3 "$ROOT/scripts/patch_omniroute_android.py" --root "$OMNIROUTE_DIR"

cd "$OMNIROUTE_DIR"
echo "[Friday OmniRoute] Installing the pinned upstream dependency graph"
npm ci --ignore-scripts --no-audit --no-fund

# npm 11 may omit optional packages whose install scripts it refuses to run.
# Next still needs their package manifests to resolve serverExternalPackages.
# Pack only the JS package payloads; no desktop native binary is executed here.
pack_package() {
  local spec="$1"
  local package_path="$2"
  local package_tar
  local extract_dir
  package_tar="$(npm pack "$spec" --silent --pack-destination "$WORK")"
  extract_dir="$WORK/pack-$(echo "$package_path" | tr '/@' '__')"
  rm -rf "$extract_dir"
  mkdir -p "$extract_dir" "$OMNIROUTE_DIR/node_modules/$(dirname "$package_path")"
  tar -xzf "$WORK/$package_tar" -C "$extract_dir"
  mkdir -p "$OMNIROUTE_DIR/node_modules/$package_path"
  cp -a "$extract_dir/package/." "$OMNIROUTE_DIR/node_modules/$package_path/"
}

pack_package "better-sqlite3@13.0.3" "better-sqlite3"
pack_package "@huggingface/transformers@4.2.0" "@huggingface/transformers"
pack_package "sqlite-vec@0.1.9" "sqlite-vec"
pack_package "onnxruntime-node@1.30.0" "onnxruntime-node"
pack_package "wreq-js@$WREQ_VERSION" "wreq-js"
# Exact offline token counting is part of Friday's token-saving path. Keep the
# pure-JS tokenizer and its small decoder dependency even though upstream marks
# it optional; the Android runtime otherwise silently falls back to estimates.
pack_package "js-tiktoken@1.0.21" "js-tiktoken"
pack_package "base64-js@1.5.1" "base64-js"

# Keep optional compression packages out of the mobile build. The normal
# compression worker remains fail-open; Friday's inference path does not need
# a local ONNX/LLMLingua runtime.
rm -rf "$OMNIROUTE_DIR/node_modules/@atjsh/llmlingua-2"

# esbuild's optional platform binary is already in the npm tree. Its installer
# only verifies and links that binary; it does not compile or execute project code.
if [[ -f node_modules/esbuild/install.js ]]; then
  node node_modules/esbuild/install.js
fi

echo "[Friday OmniRoute] Building the standalone Next.js server with Android-safe profile"
FRIDAY_ANDROID_EMBEDDED=1 \
OMNIROUTE_DISABLE_BACKGROUND_SERVICES=true \
OMNIROUTE_BUILD_PROFILE=minimal \
OMNIROUTE_MITM_STUB=1 \
OMNIROUTE_BETTER_SQLITE3_STUB=1 \
OMNIROUTE_SKIP_NATIVE_DEP_CHECK=1 \
OMNIROUTE_USE_TURBOPACK=0 \
NEXT_TELEMETRY_DISABLED=1 \
npm run build

UPSTREAM_STANDALONE="$OMNIROUTE_DIR/.build/next/standalone"
if [[ ! -s "$UPSTREAM_STANDALONE/server.js" ]]; then
  echo "::error::OmniRoute standalone build did not produce server.js"
  exit 1
fi

# Dereference build-host symlinks so the APK asset archive contains ordinary,
# self-contained files that Android can safely extract into Friday's sandbox.
cp -aL "$UPSTREAM_STANDALONE/." "$STAGING/"

# createRequire() is intentionally dynamic in upstream's tokenizer module, so
# Next standalone output tracing may omit this optional pure-JS dependency.
# Copy the lockfile-pinned packages explicitly to preserve exact token counting.
mkdir -p "$STAGING/node_modules/js-tiktoken" "$STAGING/node_modules/base64-js"
cp -a "$OMNIROUTE_DIR/node_modules/js-tiktoken/." "$STAGING/node_modules/js-tiktoken/"
cp -a "$OMNIROUTE_DIR/node_modules/base64-js/." "$STAGING/node_modules/base64-js/"

# The upstream standalone trace pulls the large docs/i18n tree into the runtime.
# These documentation files are not imported by server.js or runtime routes;
# never ship them in the Android application.
rm -rf "$STAGING/docs"

# Keep the Android ARM64 wreq-js N-API binding. Other host-native addons are
# excluded; core routing uses node:sqlite and Node's built-in fetch on all ABIs.
mkdir -p "$WORK/wreq-package" "$STAGING/node_modules/@wreq-js"
WREQ_TARBALL="$(npm pack "@wreq-js/binding-android-arm64@$WREQ_VERSION" --silent --pack-destination "$WORK")"
tar -xzf "$WORK/$WREQ_TARBALL" -C "$WORK/wreq-package"
rm -rf "$STAGING/node_modules/@wreq-js/binding-android-arm64"
mv "$WORK/wreq-package/package" "$STAGING/node_modules/@wreq-js/binding-android-arm64"

rm -rf \
  "$STAGING/node_modules/@img" \
  "$STAGING/node_modules/sharp" \
  "$STAGING/node_modules/onnxruntime-node" \
  "$STAGING/node_modules/sqlite-vec" \
  "$STAGING/node_modules/@huggingface/transformers" \
  "$STAGING/node_modules/keytar" \
  "$STAGING/node_modules/@sqlite.org" \
  "$STAGING/node_modules/esbuild" \
  "$STAGING/node_modules/@esbuild" \
  "$STAGING/node_modules/better-sqlite3/build/Release" \
  "$STAGING/node_modules/better-sqlite3/build/Debug"
find "$STAGING/node_modules" -type d \
  \( -name 'binding-linux-*' -o -name 'binding-darwin-*' -o -name 'binding-win32-*' \) \
  -prune -exec rm -rf {} +
# Native addons can be copied by upstream's standalone assembler outside
# node_modules (for example src/mitm/tproxy/native/build/Release). Sweep the
# entire staged tree, not only node_modules, and preserve only the Android
# ARM64 wreq-js binding Friday explicitly packages.
find "$STAGING" -type f -name '*.node' \
  ! -path "$STAGING/node_modules/@wreq-js/binding-android-arm64/*" -delete
find "$STAGING" -type f -name '*.so' \
  ! -path "$STAGING/node_modules/@wreq-js/binding-android-arm64/*" -delete
find "$STAGING" -type f -name '*.map' -delete

# No desktop ELF/N-API payload may leak into the Android JavaScript bundle.
UNEXPECTED_NATIVE="$(find "$STAGING" -type f \( -name '*.node' -o -name '*.so' \) \
  ! -path "$STAGING/node_modules/@wreq-js/binding-android-arm64/*" -print)"
if [[ -n "$UNEXPECTED_NATIVE" ]]; then
  echo "::error::Unexpected desktop native binaries remain in OmniRoute bundle:"
  printf '%s\n' "$UNEXPECTED_NATIVE"
  exit 1
fi
# Build-only host executables (for example @esbuild/linux-x64/bin/esbuild)
# must not be shipped inside Friday's Android runtime asset.
# Match the file(1) format signature, not the substring "ELF" anywhere
# in its human-readable description: docs such as SELF_HOST_GUIDE.md contain
# those letters but are plain UTF-8 text, not native executables.
HOST_ELF_FILES="$(find "$STAGING" -type f -exec file {} + | grep -E ': ELF (32|64)-bit' | grep -vF "$STAGING/node_modules/@wreq-js/binding-android-arm64/" || true)"
if [[ -n "$HOST_ELF_FILES" ]]; then
  echo "::error::Host ELF executable or addon leaked into the Android runtime bundle:"
  printf '%s\n' "$HOST_ELF_FILES"
  exit 1
fi
test -s "$STAGING/server.js"

# Android restricts execution of arbitrary ELF files from writable app-data
# directories. Package the Node CLI as a PIE native library so PackageManager
# extracts it beside libnode.so in nativeLibraryDir, then Friday symlinks it into
# its private terminal PATH.
for ABI in arm64-v8a x86_64; do
  CURRENT_STAGE="build-node-cli-$ABI"
  case "$ABI" in
    arm64-v8a)
      NDK_TRIPLE="aarch64-linux-android"
      EXPECTED_MACHINE="AArch64"
      ;;
    x86_64)
      NDK_TRIPLE="x86_64-linux-android"
      EXPECTED_MACHINE="X86-64"
      ;;
  esac
  NODE_LAUNCHER="$ROOT/mobile/app/src/main/jniLibs/$ABI/libfridaynode.so"
  NODE_CXX="$NDK_ROOT/toolchains/llvm/prebuilt/$NDK_HOST_TAG/bin/${NDK_TRIPLE}24-clang++"
  if [[ ! -x "$NODE_CXX" ]]; then
    echo "::error::Pinned Android NDK clang++ is unavailable for $ABI Node launcher."
    exit 1
  fi
  "$NODE_CXX" -fPIE -pie -O2 -std=c++20 \
    -I "$ROOT/mobile/app/src/main/cpp/node-include" \
    "$ROOT/mobile/app/src/main/cpp/node_cli.cpp" \
    -Wl,--no-undefined -Wl,-z,max-page-size=16384 -Wl,--build-id=sha1 -Wl,-rpath,'$ORIGIN' \
    -L "$ROOT/mobile/app/src/main/jniLibs/$ABI" -lnode \
    -o "$NODE_LAUNCHER"
  chmod 0755 "$NODE_LAUNCHER"
  test -x "$NODE_LAUNCHER"
  LLVM_READelf="$NDK_ROOT/toolchains/llvm/prebuilt/$NDK_HOST_TAG/bin/llvm-readelf"
  # Capture tool output before matching. With set -o pipefail, grep -q can
  # close a producer pipe early and turn a successful match into SIGPIPE.
  ELF_HEADER="$WORK/$ABI-node-cli-header.txt"
  ELF_PROGRAM_HEADERS="$WORK/$ABI-node-cli-program-headers.txt"
  ELF_DYNAMIC="$WORK/$ABI-node-cli-dynamic.txt"
  ELF_UNDEFINED="$WORK/$ABI-node-cli-undefined.txt"
  "$LLVM_READelf" -h "$NODE_LAUNCHER" > "$ELF_HEADER"
  "$LLVM_READelf" -l "$NODE_LAUNCHER" > "$ELF_PROGRAM_HEADERS"
  "$LLVM_READelf" -d "$NODE_LAUNCHER" > "$ELF_DYNAMIC"
  "$NDK_ROOT/toolchains/llvm/prebuilt/$NDK_HOST_TAG/bin/llvm-nm" -D --undefined-only "$NODE_LAUNCHER" > "$ELF_UNDEFINED"
  if ! grep -q "$EXPECTED_MACHINE" "$ELF_HEADER"; then
    cat "$ELF_HEADER"
    echo "::error::Node CLI ELF machine does not match $ABI."
    exit 1
  fi
  if ! grep -q 'Type:.*DYN' "$ELF_HEADER"; then
    cat "$ELF_HEADER"
    echo "::error::Node CLI is not a position-independent executable."
    exit 1
  fi
  echo "[Friday OmniRoute] ELF program headers for $ABI Node CLI:"
  cat "$ELF_PROGRAM_HEADERS"
  if ! grep -Fq '/system/bin/linker64' "$ELF_PROGRAM_HEADERS"; then
    echo "::error::Node CLI PT_INTERP did not contain the expected Android 64-bit dynamic linker path."
    echo "[Friday OmniRoute] ELF header:"
    cat "$ELF_HEADER"
    echo "[Friday OmniRoute] ELF program headers:"
    cat "$ELF_PROGRAM_HEADERS"
    exit 1
  fi
  if ! grep -q 'RUNPATH.*\[$ORIGIN\]' "$ELF_DYNAMIC"; then
    cat "$ELF_DYNAMIC"
    echo "::error::Node CLI RUNPATH is not restricted to its packaged native libraries."
    exit 1
  fi
  grep -q 'libnode.so' "$ELF_DYNAMIC"
  grep -q 'libc++_shared.so' "$ELF_DYNAMIC"
  grep -q '_ZN4node5StartEiPPc' "$ELF_UNDEFINED"
done

# Verify both exact tokenizer encodings resolve from the staged Android runtime.
# The source uses createRequire(import.meta.url), so a missing optional package
# silently degrades token accounting to a linear estimate; fail the build instead.
(
  cd "$STAGING"
  node <<'NODE'
const { createRequire } = require("node:module");
const requireFromRuntime = createRequire(process.cwd() + "/package.json");
const { getEncoding } = requireFromRuntime("js-tiktoken");
for (const encoding of ["cl100k_base", "o200k_base"]) {
  const count = getEncoding(encoding).encode("Friday exact token-count smoke test").length;
  if (!Number.isInteger(count) || count <= 0) {
    throw new Error("js-tiktoken returned an invalid count for " + encoding);
  }
  process.stdout.write(encoding + "=" + count + "\n");
}
NODE
)

cat > "$STAGING/friday-runtime-manifest.json" <<EOF
{
  "owner": "Friday",
  "omniroute_ref": "$OMNIROUTE_REF",
  "omniroute_commit": "$OMNIROUTE_COMMIT",
  "node_android_sdk": "$NODE_TAG",
  "node_android_sdk_sha256": "$NODE_SHA256",
  "wreq_android_arm64": "$WREQ_VERSION",
  "tokenizer": "js-tiktoken@1.0.21",
  "data_dir": "Friday noBackupFilesDir",
  "bind": "127.0.0.1:20128",
  "node_launcher": "nativeLibraryDir/libfridaynode.so",
  "runtime_mode": "embedded-jni+native-library-cli"
}
EOF

CURRENT_STAGE="audit-omniroute-runtime-size"
echo "[Friday OmniRoute] Staged runtime size breakdown (largest top-level directories):"
python3 - "$STAGING" <<'PY'
import os, sys
from collections import defaultdict
root = os.path.abspath(sys.argv[1])
totals = defaultdict(int)
largest = []
for current, dirs, files in os.walk(root):
    for name in files:
        path = os.path.join(current, name)
        try:
            size = os.path.getsize(path)
        except OSError:
            continue
        rel = os.path.relpath(path, root)
        first = rel.split(os.sep, 1)[0]
        totals[first] += size
        largest.append((size, rel))
for name, size in sorted(totals.items(), key=lambda item: item[1], reverse=True)[:30]:
    print(f"RUNTIME_DIR_BYTES {size:>14} {name}")
print("[Friday OmniRoute] Largest individual runtime files:")
for size, rel in sorted(largest, reverse=True)[:40]:
    print(f"RUNTIME_FILE_BYTES {size:>14} {rel}")
print(f"RUNTIME_TOTAL_BYTES {sum(totals.values())}")
PY
rm -f "$ROOT/mobile/app/src/main/assets/omniroute-runtime.zip"
(
  cd "$STAGING"
  echo "[Friday OmniRoute] Compressing the self-contained runtime bundle"
  zip -q -6 -r "$ROOT/mobile/app/src/main/assets/omniroute-runtime.zip" .
)

cd "$ROOT"
CURRENT_STAGE="package-runtime-artifact"
rm -f "$OUT"
zip -q -0 -r "$OUT" \
  mobile/app/src/main/jniLibs/arm64-v8a \
  mobile/app/src/main/jniLibs/x86_64 \
  mobile/app/src/main/cpp/node-include \
  mobile/app/src/main/assets/omniroute-runtime.zip

echo "[Friday OmniRoute] Runtime artifact ready:"
ls -lh "$OUT" mobile/app/src/main/assets/omniroute-runtime.zip
sha256sum "$OUT"
