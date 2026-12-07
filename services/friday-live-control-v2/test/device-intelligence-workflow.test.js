import test from "node:test";
import assert from "node:assert/strict";
import { collectDeviceIntelligence, legacyDevicePackageRequest } from "../src/device-intelligence-workflow.js";

const digest = "c".repeat(64);

function fixture(rows) {
  const pages = [];
  for (let offset = 0; offset < rows.length; offset += 30) {
    const packages = rows.slice(offset, offset + 30);
    pages.push({
      schema: "friday-device-package-inventory-v1",
      inventory_sha256: digest,
      total_count: rows.length,
      offset,
      returned_count: packages.length,
      next_offset: offset + packages.length < rows.length ? offset + packages.length : null,
      truncated: false,
      packages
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

test("uses dedicated package scan and page operations and returns a complete report", async () => {
  const rows = [
    { package_name: "com.android.systemui", system_app: true, enabled: true },
    { package_name: "com.google.android.gms", system_app: true, enabled: true },
    { package_name: "com.samsung.android.telephonyui", system_app: true, enabled: true },
    { package_name: "com.example.notes", system_app: false, enabled: true }
  ];
  const data = fixture(rows);
  const calls = [];
  const report = await collectDeviceIntelligence(async (operation, args) => {
    calls.push({ operation, args });
    if (operation === "models.status") return { active_provider: "HEURISTIC" };
    if (operation === "diagnostics.status") return { shizuku_telemetry_available: true };
    if (operation === "runtime.status") return { active_connection: { connected: true } };
    if (operation === "device.packages.scan") return data.scan;
    if (operation === "device.packages.page") return data.pages.find(page => page.offset === args.offset);
    throw new Error("unexpected_operation:" + operation);
  });

  assert.deepEqual(calls.map(call => call.operation), [
    "models.status", "diagnostics.status", "runtime.status",
    "device.packages.scan", "device.packages.page"
  ]);
  assert.deepEqual(calls.at(-1).args, { offset: 0, limit: 30 });
  assert.equal(report.complete, true);
  assert.equal(report.summary.total, 4);
  assert.equal(report.summary.protected_platform, 2);
  assert.equal(report.resource_evidence.model_runtime.active_provider, "HEURISTIC");
  assert.equal(report.safety.removal_candidates, 0);
  assert.equal(report.resource_evidence.resource_attribution.per_package_cpu_ram_verified, false);
});

test("retrieves every bounded page for an inventory larger than one page", async () => {
  const rows = Array.from({ length: 31 }, (_, index) => ({
    package_name: `com.example.app${index}`,
    system_app: index % 2 === 0,
    enabled: true
  }));
  const data = fixture(rows);
  const requested = [];
  const report = await collectDeviceIntelligence(async (operation, args) => {
    if (operation === "device.packages.scan") return data.scan;
    if (operation === "device.packages.page") {
      requested.push(args);
      return data.pages.find(page => page.offset === args.offset);
    }
    return {};
  });
  assert.deepEqual(requested, [{ offset: 0, limit: 30 }, { offset: 30, limit: 30 }]);
  assert.equal(report.summary.total, 31);
  assert.equal(report.complete, true);
});

test("fails closed when the Android scan or any requested page is missing", async () => {
  await assert.rejects(
    collectDeviceIntelligence(async operation => {
      if (operation === "device.packages.scan") return { count: 0 };
      return {};
    }),
    /device_package_scan_contract_invalid/
  );

  const data = fixture([{ package_name: "com.example.app", system_app: false }]);
  await assert.rejects(
    collectDeviceIntelligence(async operation => {
      if (operation === "device.packages.scan") return data.scan;
      if (operation === "device.packages.page") return null;
      return {};
    }),
    /device_package_page_missing:0/
  );
});

test("continues when optional telemetry fails but records unavailable sources", async () => {
  const data = fixture([{ package_name: "com.example.app", system_app: false }]);
  const report = await collectDeviceIntelligence(async operation => {
    if (operation === "models.status") throw new Error("unavailable");
    if (operation === "device.packages.scan") return data.scan;
    if (operation === "device.packages.page") return data.pages[0];
    return {};
  });
  assert.deepEqual(report.telemetry_unavailable_operations, ["models.status"]);
  assert.equal(report.complete, true);
});

test("maps the legacy published inventory command to the dedicated scan workflow", () => {
  assert.deepEqual(
    legacyDevicePackageRequest("runtime.refresh_inventory", { device_packages_action: "scan" }),
    { action: "scan" }
  );
  assert.deepEqual(
    legacyDevicePackageRequest("runtime.refresh_inventory", {
      device_packages_action: "page", offset: 30, limit: 30
    }),
    { action: "page", offset: 30, limit: 30 }
  );
  assert.equal(legacyDevicePackageRequest("runtime.refresh_inventory", {}), null);
  assert.equal(legacyDevicePackageRequest("models.status", { device_packages_action: "scan" }), null);
  assert.equal(legacyDevicePackageRequest("runtime.refresh_inventory", {
    device_packages_action: "scan", arbitrary: true
  }), null);
  assert.equal(legacyDevicePackageRequest("runtime.refresh_inventory", {
    device_packages_action: "page", offset: -1, limit: 30
  }), null);
  assert.equal(legacyDevicePackageRequest("runtime.refresh_inventory", {
    device_packages_action: "page", offset: 0, limit: 31
  }), null);
});
