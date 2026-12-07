import { analyzePackageInventory, projectDeviceResourceEvidence } from "./device-intelligence.js";

const PAGE_SIZE = 30;
const MAX_PACKAGES = 1_000;

/**
 * Translate the old, already-published runtime.refresh_inventory argument
 * shape into the dedicated package workflow. This is a cloud-side compatibility
 * bridge: it does not send the legacy operation to older Android executors.
 */
export function legacyDevicePackageRequest(operation, args) {
  if (operation !== "runtime.refresh_inventory" || !args ||
      typeof args !== "object" || Array.isArray(args)) return null;
  const keys = Object.keys(args).sort();
  if (args.device_packages_action === "scan" &&
      keys.length === 1 && keys[0] === "device_packages_action") {
    return { action: "scan" };
  }
  if (args.device_packages_action === "page" &&
      keys.length === 3 &&
      keys[0] === "device_packages_action" &&
      keys[1] === "limit" &&
      keys[2] === "offset" &&
      Number.isSafeInteger(args.offset) && args.offset >= 0 &&
      Number.isSafeInteger(args.limit) && args.limit >= 1 && args.limit <= PAGE_SIZE) {
    return { action: "page", offset: args.offset, limit: args.limit };
  }
  return null;
}

/**
 * Collect a complete, bounded package inventory through the Android executor's
 * dedicated device.packages.scan/page operations. Telemetry is best-effort;
 * package evidence is mandatory and must pass the analyzer's full contract.
 */
export async function collectDeviceIntelligence(executeCommand) {
  if (typeof executeCommand !== "function") {
    throw new TypeError("device_intelligence_executor_required");
  }

  const optionalEvidence = {};
  const telemetryUnavailable = [];
  for (const [operation, key] of [
    ["models.status", "models"],
    ["diagnostics.status", "diagnostics"],
    ["runtime.status", "runtime"]
  ]) {
    try {
      optionalEvidence[key] = await executeCommand(operation, {});
    } catch {
      telemetryUnavailable.push(operation);
    }
  }

  const scan = await executeCommand("device.packages.scan", {});
  if (!scan || !Number.isSafeInteger(scan.count) || scan.count < 1 || scan.count > MAX_PACKAGES) {
    throw new Error("device_package_scan_contract_invalid");
  }

  const expectedPages = Math.ceil(scan.count / PAGE_SIZE);
  if (!Number.isSafeInteger(scan.pages) || scan.pages !== expectedPages) {
    throw new Error("device_package_scan_page_count_invalid");
  }

  const pages = [];
  for (let offset = 0; offset < scan.count; offset += PAGE_SIZE) {
    const page = await executeCommand("device.packages.page", { offset, limit: PAGE_SIZE });
    if (!page) throw new Error("device_package_page_missing:" + offset);
    pages.push(page);
  }

  const report = analyzePackageInventory(scan, pages);
  report.resource_evidence = projectDeviceResourceEvidence(
    optionalEvidence.models,
    optionalEvidence.diagnostics,
    optionalEvidence.runtime
  );
  report.telemetry_unavailable_operations = telemetryUnavailable;
  return report;
}
