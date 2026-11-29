#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to the pinned Android NDK}"
: "${ANDROID_API_LEVEL:=26}"
: "${OUT_DIR:=build/jniLibs}"

HOST_TAG=linux-x86_64
TOOLCHAIN="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/${HOST_TAG}/bin"

go mod tidy

build_abi() {
  local abi="$1"
  local goarch="$2"
  local compiler="$3"
  local output="${OUT_DIR}/${abi}"
  local cc="${TOOLCHAIN}/${compiler}${ANDROID_API_LEVEL}-clang"

  if [[ ! -x "${cc}" ]]; then
    echo "Android NDK clang not found: ${cc}" >&2
    exit 2
  fi

  mkdir -p "${output}"
  export CGO_ENABLED=1
  export GOOS=android
  export GOARCH="${goarch}"
  export CC="${cc}"
  export GOFLAGS="-mod=mod"

  go build \
    -trimpath \
    -buildmode=c-shared \
    -ldflags="-s -w" \
    -o "${output}/libfridaytunnel.so" \
    .

  file "${output}/libfridaytunnel.so"
  readelf -h "${output}/libfridaytunnel.so" | grep -E "Class:|Machine:"
  du -h "${output}/libfridaytunnel.so"

  for symbol in \
    Java_ai_friday_assistant_tunnel_TunnelNative_nativeStart \
    Java_ai_friday_assistant_tunnel_TunnelNative_nativeStatus \
    Java_ai_friday_assistant_tunnel_TunnelNative_nativeLastError \
    Java_ai_friday_assistant_tunnel_TunnelNative_nativeStop; do
    readelf -Ws "${output}/libfridaytunnel.so" | grep -q "${symbol}" || {
      echo "Missing JNI entry point: ${symbol}" >&2
      exit 3
    }
  done
}

build_abi arm64-v8a arm64 aarch64-linux-android
build_abi x86_64 amd64 x86_64-linux-android
