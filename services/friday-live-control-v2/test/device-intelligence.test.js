import test from "node:test";
import assert from "node:assert/strict";
import { analyzePackageInventory } from "../src/device-intelligence.js";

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
    { package_name: "com.android.systemui", system_app: true, enabled: true },
    { package_name: "com.google.android.gms", system_app: true, enabled: true },
    { package_name: "com.samsung.android.app.telephonyui", system_app: true, enabled: true },
    { package_name: "com.example.notes", system_app: false, enabled: true }
  ]);
  const report = analyzePackageInventory(scan, pages);
  assert.equal(report.complete, true);
  assert.equal(report.summary.total, 4);
  assert.equal(report.summary.protected_platform, 2);
  assert.equal(report.summary.manufacturer_or_platform, 1);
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
