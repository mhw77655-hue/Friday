#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to the pinned Android NDK}"
: "${ANDROID_API_LEVEL:=26}"
: "${OUT_DIR:=build/android-arm64}"

HOST_TAG=linux-x86_64
TOOLCHAIN="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/${HOST_TAG}/bin"
CC="${TOOLCHAIN}/aarch64-linux-android${ANDROID_API_LEVEL}-clang"
if [[ ! -x "${CC}" ]]; then
  echo "Android NDK clang not found: ${CC}" >&2
  exit 2
fi

mkdir -p "${OUT_DIR}"
go mod tidy
export CGO_ENABLED=1
export GOOS=android
export GOARCH=arm64
export CC
export GOFLAGS="-mod=mod"

go build \
  -trimpath \
  -buildmode=c-shared \
  -ldflags="-s -w" \
  -o "${OUT_DIR}/libfridaytunnel.so" \
  .

file "${OUT_DIR}/libfridaytunnel.so"
readelf -h "${OUT_DIR}/libfridaytunnel.so" | grep -E "Class:|Machine:"
du -h "${OUT_DIR}/libfridaytunnel.so"

for symbol in \
  Java_ai_friday_assistant_tunnel_TunnelNative_nativeStart \
  Java_ai_friday_assistant_tunnel_TunnelNative_nativeStatus \
  Java_ai_friday_assistant_tunnel_TunnelNative_nativeLastError \
  Java_ai_friday_assistant_tunnel_TunnelNative_nativeStop; do
  readelf -Ws "${OUT_DIR}/libfridaytunnel.so" | grep -q "${symbol}" || {
    echo "Missing JNI entry point: ${symbol}" >&2
    exit 3
  }
done
