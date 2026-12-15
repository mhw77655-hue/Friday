#!/usr/bin/env bash
set -euo pipefail

EVIDENCE_DIR="${RUNNER_TEMP}/friday-emulator"
mkdir -p "$EVIDENCE_DIR"
timeout 20s adb logcat -c

run_bounded_diagnostic() {
  local seconds="$1"
  shift
  if ! timeout --signal=TERM --kill-after=3s "${seconds}s" "$@"; then
    printf 'DIAGNOSTIC_COMMAND_INCOMPLETE: %s\n' "$*"
  fi
}

capture_boot_diagnostics() {
  {
    echo "=== sys.boot_completed ==="
    run_bounded_diagnostic 15 adb shell getprop sys.boot_completed
    echo "=== package service ==="
    run_bounded_diagnostic 15 adb shell service check package
    echo "=== PackageManager package enumeration ==="
    run_bounded_diagnostic 20 adb shell pm list packages
    echo "=== Settings provider probe ==="
    run_bounded_diagnostic 15 adb shell settings get global device_provisioned
    echo "=== Storage volume state ==="
    run_bounded_diagnostic 15 adb shell sm list-volumes all
    echo "=== Mount service diagnostics ==="
    run_bounded_diagnostic 20 adb shell dumpsys mount
    echo "=== Settings provider registration ==="
    run_bounded_diagnostic 20 adb shell dumpsys activity providers
    echo "=== PackageInstaller service ==="
    run_bounded_diagnostic 25 adb shell dumpsys package
    echo "=== system_server and provider boot log ==="
    run_bounded_diagnostic 30 adb logcat -b all -d -t 16000
  } > "$EVIDENCE_DIR/boot-readiness-diagnostics.txt"
}

trap 'run_bounded_diagnostic 20 adb logcat -d -t 16000 > "$EVIDENCE_DIR/logcat.txt"; run_bounded_diagnostic 20 adb shell dumpsys activity services > "$EVIDENCE_DIR/services.txt"; run_bounded_diagnostic 20 adb shell dumpsys package ai.friday.assistant > "$EVIDENCE_DIR/package.txt"' EXIT

# Package enumeration may succeed before SettingsProvider is registered.
# PackageInstaller queries Settings during session creation, so the helper polls
# the actual provider and has unit tests for the early-boot false-positive state.
if ! python3 tools/friday-builder/wait_for_android_system.py \
  --timeout-seconds 600 \
  --interval-seconds 5 \
  --evidence-file "$EVIDENCE_DIR/boot-readiness-diagnostics.txt"; then
  capture_boot_diagnostics
  cat "$EVIDENCE_DIR/boot-readiness-diagnostics.txt" >&2
  exit 20
fi

# Keep install failure distinct from boot-readiness failure and retain the exact
# provider/system evidence needed to diagnose a PackageInstaller regression.
if ! python3 tools/friday-builder/install_apk_with_retry.py \
  mobile/app/build/outputs/apk/debug/app-debug.apk \
  --max-attempts 24 \
  --retry-interval-seconds 5; then
  echo "ANDROID_INSTALL_FAILED: PackageInstaller rejected the APK after bounded transient-race retries." >&2
  capture_boot_diagnostics
  cat "$EVIDENCE_DIR/boot-readiness-diagnostics.txt" >&2
  exit 21
fi

python3 tools/friday-builder/apply_device_state_capsule.py .github/android-emulator/default-state-capsule.json
# Gradle is a new process here; the version properties used to assemble
# app-debug.apk in the workflow are not retained. Re-supply the exact same
# release identity or Gradle silently rebuilds versionCode=1 and Android
# rejects it as a downgrade from the already-installed 1.0.1463 candidate.
./gradlew --no-configuration-cache \
  -PfridayVersionCode=2463 \
  -PfridayVersionName=1.0.1463 \
  -PfridaySourceRevision="${GITHUB_SHA:-unknown}" \
  :mobile:app:createDebugAndroidTestCoverageReport
COVERAGE_REPORT="mobile/app/build/reports/coverage/androidTest/debug/connected/index.html"
if [[ ! -s "$COVERAGE_REPORT" ]]; then
  echo "ANDROID_COVERAGE_MISSING: instrumentation completed without a non-empty JaCoCo report." >&2
  exit 27
fi

# The instrumentation runner may clean up the target package after its test
# session. Restore the exact APK under test before attempting a real launch;
# otherwise a missing package is silently mistaken for a successful phone run.
if ! python3 tools/friday-builder/install_apk_with_retry.py \
  mobile/app/build/outputs/apk/debug/app-debug.apk \
  --max-attempts 6 \
  --retry-interval-seconds 5; then
  echo "ANDROID_REINSTALL_FAILED: target APK could not be restored after instrumentation." >&2
  exit 22
fi

# Reapply the sanitized baseline because a runner cleanup may have removed
# app data and runtime grants along with the package.
python3 tools/friday-builder/apply_device_state_capsule.py .github/android-emulator/default-state-capsule.json

if ! timeout 20s adb shell pm path ai.friday.assistant | grep -q '^package:'; then
  echo "ANDROID_PACKAGE_MISSING: ai.friday.assistant is not installed after restoration." >&2
  exit 23
fi
if ! timeout 30s adb shell am start -W -n ai.friday.assistant/.MainActivity; then
  echo "ANDROID_LAUNCH_FAILED: Friday's launcher activity did not start." >&2
  exit 24
fi
sleep 8
timeout 20s adb shell dumpsys activity activities > "$EVIDENCE_DIR/activity-stack.txt"
timeout 20s adb shell dumpsys activity top > "$EVIDENCE_DIR/activity-top.txt"
if ! grep -Fq 'ai.friday.assistant/.MainActivity' "$EVIDENCE_DIR/activity-stack.txt" && \
   ! grep -Fq 'ai.friday.assistant/ai.friday.assistant.MainActivity' "$EVIDENCE_DIR/activity-stack.txt"; then
  echo "ANDROID_LAUNCH_COMPONENT_MISSING: Friday's MainActivity is not present in the live task stack." >&2
  cat "$EVIDENCE_DIR/activity-stack.txt" >&2
  exit 25
fi
if ! timeout 15s adb shell pidof ai.friday.assistant >/dev/null 2>&1; then
  echo "ANDROID_APP_PROCESS_MISSING: Friday's application process is not running after launch." >&2
  exit 26
fi
timeout 30s adb exec-out screencap -p > "$EVIDENCE_DIR/screen.png"
