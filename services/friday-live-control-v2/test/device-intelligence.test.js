import test from "node:test";
import assert from "node:assert/strict";
import { analyzePackageInventory, projectDeviceResourceEvidence } from "../src/device-intelligence.js";

const digest = "a".repeat(64);
function fixture(rows) {
  const pages = [];
  for (let offset = 0; offset < rows.length; offset += 30) {
    const batch = rows.slice(offset, offset + 30);
    pages.push({
      schema: "friday-device-package-inventory-v1",
      inventory_sha256: digest,
      total_count: rows.length,
      offset,
      returned_count: batch.length,
      next_offset: offset + batch.length < rows.length ? offset + batch.length : null,
      truncated: false,
      packages: batch
    });
  }
  return {
    scan: {
      schema: "friday-device-package-inventory-v1",
      captured_at_epoch_ms: 1_800_000_000_000,
      backend: "ipackage_manager_binder",
      uid: 2000,
      count: rows.length,
      system_count: rows.filter(row => row.system_app).length,
      user_count: rows.filter(row => !row.system_app).length,
      truncated: false,
      inventory_sha256: digest,
      pages: pages.length,
      stored_locally: true
    },
    pages
  };
}

test("classifies protected Android and Google packages without proposing removal", () => {
  const { scan, pages } = fixture([
    { package_name: "com.android.systemui", system_app: true, enabled: true, uid: 1000 },
    { package_name: "com.android.settings", system_app: true, enabled: true, uid: 1000 },
    { package_name: "com.google.android.gms", system_app: true, enabled: true, uid: 10123 },
    { package_name: "com.samsung.android.app.telephonyui", system_app: true, enabled: true, uid: 10124, updated_system_app: true },
    {
      package_name: "com.example.notes", system_app: false, enabled: true, uid: 10190,
      version_code: 12, version_name: "2.4.1", target_sdk: 34,
      first_install_time: 1_700_000_000_000, last_update_time: 1_750_000_000_000,
      requested_permission_count: 8, granted_permission_count: 3,
      activities_count: 2, services_count: 1, receivers_count: 0, providers_count: 1
    }
  ]);
  const report = analyzePackageInventory(scan, pages);
  assert.equal(report.complete, true);
  assert.equal(report.summary.total, 5);
  assert.equal(report.summary.protected_platform, 3);
  assert.equal(report.summary.manufacturer_or_platform, 1);
  const notes = report.packages.find(item => item.package_name === "com.example.notes");
  assert.equal(notes.version_name, "2.4.1");
  assert.equal(notes.requested_permission_count, 8);
  assert.equal(notes.granted_permission_count, 3);
  assert.equal(notes.activities_count, 2);
  assert.equal(notes.target_sdk, 34);
  assert.equal(report.packages.find(item => item.package_name === "com.samsung.android.app.telephonyui").classification, "updated_system");
  assert.deepEqual(report.shared_uid_groups, [{
    app_uid: 1000,
    package_names: ["com.android.settings", "com.android.systemui"]
  }]);
  assert.equal(report.summary.user_installed, 1);
  assert.equal(report.safety.removal_candidates, 0);
  assert.ok(report.packages.every(item => item.removal_candidate === false));
  assert.equal(report.packages.find(item => item.package_name === "com.samsung.android.app.telephonyui").recommendation,
    "manual_dependency_review_only");
});

test("supports inventories larger than one page and preserves exact pagination", () => {
  const rows = Array.from({ length: 31 }, (_, index) => ({
    package_name: `com.example.app${index}`,
    system_app: index % 2 === 0,
    enabled: index % 3 !== 0
  }));
  const { scan, pages } = fixture(rows);
  const report = analyzePackageInventory(scan, pages);
  assert.equal(report.summary.total, 31);
  assert.equal(report.summary.system, 16);
  assert.equal(report.summary.user_installed, 15);
  assert.equal(report.summary.disabled, 11);
});

test("rejects missing, reordered, duplicate, or cross-snapshot pages", () => {
  const { scan, pages } = fixture([
    { package_name: "com.android.settings", system_app: true }
  ]);
  assert.throws(() => analyzePackageInventory(scan, []), /scan_contract_invalid/);
  assert.throws(() => analyzePackageInventory(scan, [{ ...pages[0], inventory_sha256: "b".repeat(64) }]),
    /page_contract_invalid/);
  assert.throws(() => analyzePackageInventory(scan, [{ ...pages[0], offset: 1 }]),
    /page_contract_invalid/);
  const duplicate = fixture([
    { package_name: "com.example.duplicate", system_app: true },
    { package_name: "com.example.duplicate", system_app: true }
  ]);
  assert.throws(() => analyzePackageInventory(duplicate.scan, duplicate.pages), /duplicate/);
});

test("refuses incomplete, malformed, or unverified inventories", () => {
  const { scan, pages } = fixture([{ package_name: "com.example.app", system_app: false }]);
  assert.throws(() => analyzePackageInventory({ ...scan, backend: "pm_shell" }, pages), /scan_contract_invalid/);
  const truncatedScan = { ...scan, truncated: true };
  const truncatedPages = pages.map(page => ({ ...page, truncated: true }));
  assert.equal(analyzePackageInventory(truncatedScan, truncatedPages).complete, false);
  assert.throws(() => analyzePackageInventory(scan, [{
    ...pages[0],
    packages: [{ package_name: "bad", system_app: true }],
    returned_count: 1
  }]), /row_invalid/);
});


test("projects only bounded resource evidence and never invents per-app attribution", () => {
  const evidence = projectDeviceResourceEvidence(
    {
      active_provider: "LOCAL_GGUF",
      in_app_tiers: { resident_loaded: true, reasoning_loaded: false, voice_loaded: true, vision_loaded: false },
      resource_admission: {
        available_memory_mb: 622,
        total_memory_mb: 7397,
        cpu_load_percent: 84,
        thermal_level: 0,
        battery_percent: 52,
        is_charging: true,
        recent_oom_kills_15m: 0,
        psi_available: true,
        psi_some_avg10: 0.12,
        psi_full_avg10: 0.01
      }
    },
    {
      shizuku_telemetry_available: true,
      shizuku_available_memory_mb: 1902,
      shizuku_pressure_level: 1,
      shizuku_helper_process_count: 3,
      shizuku_helper_stale_candidate_count: 1,
      shizuku_helper_stale_candidate_rss_mb: 24,
      shizuku_helper_stale_candidate_pids: "1234"
    },
    {
      active_connection: {
        connected: true,
        connection_type: "LOCAL",
        health: "healthy",
        capabilities: ["text", "tools"],
        endpoint: "https://private.example/path?token=secret"
      }
    }
  );
  assert.equal(evidence.resource_admission.admission_headroom_after_reserves_mb, 622);
  assert.match(evidence.resource_admission.memory_semantics, /after NanoSymbiotic/);
  assert.equal(evidence.shizuku.raw_mem_available_mb, 1902);
  assert.equal(evidence.shizuku.stale_candidate_rss_mb, 24);
  assert.equal(evidence.shizuku.stale_candidate_pids, "1234");
  assert.deepEqual(evidence.runtime.capabilities, ["text", "tools"]);
  assert.equal(JSON.stringify(evidence).includes("private.example"), false);
  assert.equal(evidence.resource_attribution.per_package_cpu_ram_verified, false);
  assert.equal(evidence.resource_attribution.scope, "device_level_only");
});

test("drops malformed telemetry values rather than trusting them", () => {
  const evidence = projectDeviceResourceEvidence(
    { resource_admission: { available_memory_mb: "622", cpu_load_percent: Infinity } },
    { shizuku_helper_stale_candidate_pids: "1234; rm -rf" },
    { active_connection: { connected: "yes", capabilities: ["ok", 1, "tools"] } }
  );
  assert.equal(evidence.resource_admission.admission_headroom_after_reserves_mb, null);
  assert.equal(evidence.resource_admission.cpu_load_percent, null);
  assert.equal(evidence.shizuku.stale_candidate_pids, null);
  assert.equal(evidence.runtime.connected, null);
  assert.deepEqual(evidence.runtime.capabilities, ["ok", "tools"]);
});
