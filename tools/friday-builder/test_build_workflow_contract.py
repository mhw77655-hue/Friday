import re
import unittest
from pathlib import Path

ROOT = Path(__file__).parents[2]
WORKFLOW = ROOT / ".github" / "workflows" / "build.yml"


class BuildWorkflowContractTests(unittest.TestCase):
    def setUp(self):
        self.workflow = WORKFLOW.read_text(encoding="utf-8")

    def job_ids(self):
        jobs = self.workflow.split("\njobs:\n", 1)[1]
        return re.findall(r"^  ([a-z][a-z0-9_-]*):\s*$", jobs, flags=re.MULTILINE)

    def test_required_job_ids_are_unique_and_canonical(self):
        ids = self.job_ids()
        self.assertEqual(
            ids,
            ["cancel-stale-runs", "prepare-omniroute-android", "debug-apk", "jvm-unit-tests", "jvm-test-results", "android-emulator", "full-source-audit", "mainline-release-gate", "report-failure", "verified-debug-apk"],
        )
        self.assertEqual(len(ids), len(set(ids)))

    def test_embedded_node_runtime_packages_android_shared_cxx_for_each_abi(self):
        prepare = (ROOT / "scripts" / "prepare_omniroute_android.sh").read_text(encoding="utf-8")
        self.assertIn('SDKMANAGER="$(find "$SDK_ROOT/cmdline-tools" -type f -name sdkmanager', self.workflow)
        self.assertIn('"$SDKMANAGER" --install "ndk;27.3.13750724"', self.workflow)
        self.assertIn('NDK_ROOT="${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/27.3.13750724}"', prepare)
        self.assertIn('NDK_TRIPLE="aarch64-linux-android"', prepare)
        self.assertIn('NDK_TRIPLE="x86_64-linux-android"', prepare)
        self.assertIn('libc++_shared.so', prepare)
        self.assertIn('test -s "$ROOT/mobile/app/src/main/jniLibs/$ABI/libc++_shared.so"', prepare)

    def test_jvm_unit_tests_are_sharded_and_each_shard_must_execute_tests(self):
        self.assertIn("shard: [0, 1, 2, 3, 4, 5]", self.workflow)
        self.assertIn("run_jvm_test_shard.py", self.workflow)
        self.assertIn("timeout-minutes: 20", self.workflow)
        app_gradle = (ROOT / "mobile" / "app" / "build.gradle.kts").read_text(encoding="utf-8")
        shard_script = (ROOT / "tools" / "friday-builder" / "run_jvm_test_shard.py").read_text(encoding="utf-8")
        self.assertIn("forkEvery = 1", app_gradle)
        self.assertIn("class_patterns_for_sources", shard_script)
        self.assertNotIn('f"{source.package}.*"', shard_script)
        self.assertIn("Verify this shard executed tests and retained JUnit evidence", self.workflow)
        self.assertIn("This JVM shard matched zero tests.", self.workflow)
        self.assertIn("Aggregate JVM test evidence", self.workflow)
        evidence_job = self.workflow.split("  jvm-test-results:", 1)[1].split("\n  android-emulator:", 1)[0]
        self.assertIn("!cancelled() && always()", evidence_job)
        gate = self.workflow.split("  verified-debug-apk:", 1)[1]
        self.assertIn("- jvm-unit-tests", gate)
        self.assertIn("- jvm-test-results", gate)

    def test_stale_runs_are_cancelled_and_latest_ref_is_prioritized(self):
        concurrency = self.workflow.split("concurrency:", 1)[1].split("permissions:", 1)[0]
        self.assertIn("group: friday-android-ci-${{ github.ref }}-${{ github.run_id }}", concurrency)
        self.assertIn("cancel-in-progress: false", concurrency)
        self.assertNotIn("queue: max", concurrency)
        self.assertIn("cancel-stale-runs:", self.workflow)
        self.assertIn("github.rest.actions.cancelWorkflowRun", self.workflow)
        self.assertIn("per_page: 100", self.workflow)
        self.assertNotIn("github.paginate(", self.workflow)
        self.assertIn("run.run_number < context.runNumber", self.workflow)
        self.assertIn("pr.number === context.issue.number", self.workflow)
        self.assertIn('run.head_branch === "main"', self.workflow)
        self.assertIn("workflow_dispatch:", self.workflow)

    def test_apk_bundled_delivery_plan_matches_canonical_source(self):
        canonical = ROOT / ".ralph" / "FRIDAY_DELIVERY_PLAN.md"
        bundled = ROOT / "mobile" / "app" / "src" / "main" / "assets" / "friday" / "FRIDAY_DELIVERY_PLAN.md"
        self.assertEqual(canonical.read_bytes(), bundled.read_bytes())
        self.assertIn("Verify APK-bundled delivery plan matches canonical source", self.workflow)

    def test_debug_test_apk_is_promoted_only_after_all_required_gates(self):
        self.assertIn("name: unverified-debug-apk-candidate", self.workflow)
        gate = self.workflow.split("  verified-debug-apk:", 1)[1]
        for job in ("debug-apk", "android-emulator", "full-source-audit", "jvm-unit-tests", "jvm-test-results"):
            self.assertIn(f"- {job}", gate)
        self.assertIn("name: friday-verified-debug-test-apk", gate)
        self.assertIn("candidate/INSTALLABILITY.txt", gate)
        self.assertIn("This artifact is debug-signed and is for development/test validation only.", gate)
        self.assertIn("same permanent signing certificate", gate)
        self.assertIn("friday-signed-release-* artifact", gate)
        self.assertIn("unzip -t", gate)
        self.assertIn("sha256sum", gate)

    def test_release_signing_smoke_is_available_for_explicit_deep_validation(self):
        debug = self.workflow.split("  debug-apk:", 1)[1].split("  android-emulator:", 1)[0]
        self.assertEqual(debug.count("Build and verify release variant with a disposable CI key"), 1)
        smoke = debug.split("      - name: Build and verify release variant with a disposable CI key", 1)[1]
        # Inspect only this step. Later workflow steps legitimately have their
        # own "if:" conditions and must not make the signing smoke look gated.
        smoke = smoke.split("\n      - name:", 1)[0]
        self.assertIn("friday-ci-smoke.p12", smoke)
        self.assertIn("keytool -genkeypair", smoke)
        self.assertIn("apksigner\" verify --verbose", smoke)
        self.assertIn("if: ${{ github.event_name == 'workflow_dispatch' && !cancelled() }}", smoke)
        self.assertNotIn("Detect release-signing changes", debug)

    def test_compiled_apk_must_contain_a_launcher_icon(self):
        debug = self.workflow.split("  debug-apk:", 1)[1].split("  android-emulator:", 1)[0]
        self.assertEqual(debug.count("Verify Friday launcher icon is packaged"), 1)
        self.assertIn('"$ANDROID_HOME/build-tools/35.0.0/aapt" dump badging mobile/app/build/outputs/apk/debug/app-debug.apk', debug)
        self.assertIn("application: label='Friday' icon='[^']+'", debug)
        manifest = (ROOT / "mobile" / "app" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn('android:icon="@mipmap/ic_launcher"', manifest)

    def test_emulator_and_source_audit_are_required_failure_report_dependencies(self):
        reporter = self.workflow.split("  report-failure:", 1)[1]
        for job in ("debug-apk", "android-emulator", "full-source-audit", "jvm-unit-tests", "jvm-test-results"):
            self.assertIn(f"- {job}", reporter)
            self.assertIn(f"needs.{job}.result != 'success'", reporter)

    def test_emulator_requires_usable_kvm_instead_of_silently_running_tcg(self):
        self.assertIn("Enable KVM acceleration for the disposable phone", self.workflow)
        self.assertIn("sudo chmod 666 /dev/kvm", self.workflow)
        self.assertIn("ANDROID_KVM_READY", self.workflow)
        self.assertIn("udevadm control --reload-rules", self.workflow)
        self.assertIn("udevadm trigger --name-match=kvm", self.workflow)
        self.assertIn("Android-virtualization udev rule", self.workflow)
        self.assertIn("-memory 3072 -cores 2", self.workflow)

    def test_harness_failure_does_not_short_circuit_apk_validation_or_release(self):
        self.assertIn("id: harness-contracts", self.workflow)
        harness = self.workflow.split("      - name: Test Android harness and build contracts", 1)[1]
        harness = harness.split("      - name: Measure Python line and branch coverage", 1)[0]
        self.assertIn("continue-on-error: true", harness)
        coverage = self.workflow.split("      - name: Measure Python line and branch coverage", 1)[1]
        coverage = coverage.split("      - name: Upload Python coverage", 1)[0]
        self.assertIn("id: python-coverage", coverage)
        self.assertIn("continue-on-error: true", coverage)
        enforcement = self.workflow.split("      - name: Enforce Android harness and build contract results", 1)[1]
        enforcement = enforcement.split("      - name: Summarize test results", 1)[0]
        self.assertIn("steps.harness-contracts.outcome", enforcement)
        self.assertIn("steps.python-coverage.outcome", enforcement)
        self.assertIn("exit 1", enforcement)

    def test_gradle_structure_reports_are_retained_for_incremental_repository_migration(self):
        debug = self.workflow.split("  debug-apk:", 1)[1].split("  android-emulator:", 1)[0]
        self.assertIn("Capture Gradle project and dependency structure", debug)
        self.assertIn(":mobile:app:dependencies --configuration debugCompileClasspath", debug)
        self.assertIn(":mobile:app:dependencies --configuration debugRuntimeClasspath", debug)
        self.assertIn(":mobile:app:dependencies --configuration releaseRuntimeClasspath", debug)
        self.assertIn("name: friday-gradle-structure", debug)
        self.assertIn("Upload Gradle structure evidence", debug)

    def test_manual_main_dispatch_cannot_bypass_full_signing_gates(self):
        gate = self.workflow.split("  mainline-release-gate:", 1)[1].split("\n  report-failure:", 1)[0]
        self.assertIn("github.event_name == 'workflow_dispatch'", gate)
        self.assertIn("github.ref == 'refs/heads/main'", gate)
        for job in ("cancel-stale-runs", "debug-apk", "android-emulator", "full-source-audit", "jvm-unit-tests", "jvm-test-results"):
            self.assertIn(f"- {job}", gate)
            self.assertIn(f"needs.{job}.result", gate)
        reporter = self.workflow.split("  report-failure:", 1)[1]
        self.assertIn("needs.mainline-release-gate.result != 'success'", reporter)

    def test_mainline_release_trigger_runs_full_verification(self):
        # release.yml signs successful main builds, so main must execute the
        # same source audit, JVM suite and emulator gates as a pull request.
        self.assertIn("github.event_name == 'push'", self.workflow)
        reporter = self.workflow.split("  report-failure:", 1)[1]
        for job in ("android-emulator", "full-source-audit", "jvm-unit-tests", "jvm-test-results"):
            self.assertIn(f"needs.{job}.result != 'success'", reporter)
        gate = self.workflow.split("  verified-debug-apk:", 1)[1]
        for job in ("debug-apk", "android-emulator", "full-source-audit", "jvm-unit-tests", "jvm-test-results"):
            self.assertIn(f"- {job}", gate)

    def test_manual_workflow_dispatch_is_available_for_recovery(self):
        self.assertIn("workflow_dispatch:", self.workflow)


    def test_new_commit_keeps_other_pr_validation_independent(self):
        self.assertIn("branches: [ main ]", self.workflow)
        self.assertIn("pull_request:", self.workflow)
        concurrency = self.workflow.split("concurrency:", 1)[1].split("permissions:", 1)[0]
        # GitHub assigns a distinct github.ref to main and to each PR number.
        # Same-ref retries may supersede one another; unrelated PRs cannot.
        self.assertIn("group: friday-android-ci-${{ github.ref }}-${{ github.run_id }}", concurrency)
        self.assertNotIn("group: friday-android-ci-${{ github.workflow }}", concurrency)
        self.assertIn("cancelWorkflowRun", self.workflow)
        self.assertIn("workflow_dispatch:", self.workflow)

    def test_application_supplies_context_for_background_shizuku_rebinding(self):
        application = (ROOT / "mobile" / "app" / "src" / "main" / "java" / "ai" / "friday" / "assistant" / "FridayApplication.kt").read_text(encoding="utf-8")
        bridge = (ROOT / "mobile" / "app" / "src" / "main" / "java" / "ai" / "friday" / "assistant" / "FridayShizuku.kt").read_text(encoding="utf-8")
        self.assertIn("ShizukuBridge.init(this@FridayApplication)", application)
        self.assertIn("applicationContext = context.applicationContext", bridge)
        self.assertIn("val context = applicationContext ?: return", bridge)
        self.assertIn("if (!_isAvailable.value || !_isGranted.value || ScreenBridge.isVerifiedBound) return", bridge)


if __name__ == "__main__":
    unittest.main()
