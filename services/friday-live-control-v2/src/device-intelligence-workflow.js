import { analyzePackageInventory, projectDeviceResourceEvidence } from "./device-intelligence.js";

const PAGE_SIZE = 30;
const MAX_PACKAGES = 1_000;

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
