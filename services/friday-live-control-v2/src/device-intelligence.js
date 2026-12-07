const INVENTORY_SCHEMA = "friday-device-package-inventory-v1";
const PACKAGE_NAME = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/;
const MAX_PACKAGES = 1_000;
const PAGE_SIZE = 30;

const PROTECTED_PATTERNS = [
  /^android$/,
  /^com\.android\.(systemui|settings|providers\.|permissioncontroller|phone$|server\.telecom|networkstack|shell$|packageinstaller|launcher)/,
  /^com\.google\.(android\.(gms|gsf|permissioncontroller|setupwizard)|android\.ext\.services)/,
  /\.(telephony|permissioncontroller|packageinstaller|networkstack|systemui|framework|providers)(\.|$)/i
];

const VENDOR_PREFIXES = [
  ["google", ["com.google."]],
  ["samsung", ["com.samsung.", "com.sec."]],
  ["xiaomi", ["com.miui.", "com.xiaomi.", "com.mi.", "com.qti."]],
  ["oppo_realme_oneplus", ["com.oppo.", "com.coloros.", "com.realme.", "com.oneplus.", "com.heytap."]],
  ["vivo_iqoo", ["com.vivo.", "com.iqoo."]],
  ["huawei_honor", ["com.huawei.", "com.hihonor."]],
  ["motorola_lenovo", ["com.motorola.", "com.lenovo."]],
  ["sony", ["com.sony."]],
  ["asus", ["com.asus."]],
  ["transsion", ["com.transsion.", "com.itel.", "com.infinix.", "com.tecno."]],
  ["nokia_hmd", ["com.hmd.", "com.nokia."]]
];

function vendorFor(packageName) {
  for (const [vendor, prefixes] of VENDOR_PREFIXES) {
    if (prefixes.some(prefix => packageName.startsWith(prefix))) return vendor;
  }
  if (packageName.startsWith("com.android.") || packageName === "android") return "android";
  return "unknown";
}

function safeNonnegativeInteger(value) {
  return Number.isSafeInteger(value) && value >= 0 ? value : null;
}

function classifyPackage(row) {
  const packageName = row.package_name;
  const systemApp = row.system_app;
  const updatedSystemApp = typeof row.updated_system_app === "boolean" ? row.updated_system_app : null;
  const protectedPackage = PROTECTED_PATTERNS.some(pattern => pattern.test(packageName));
  const vendor = vendorFor(packageName);
  const common = {
    package_name: packageName,
    vendor,
    enabled: typeof row.enabled === "boolean" ? row.enabled : null,
    classification: !systemApp ? "user" : updatedSystemApp === true ? "updated_system" : "system",
    updated_system_app: updatedSystemApp,
    app_uid: safeNonnegativeInteger(row.uid),
    version_code: safeNonnegativeInteger(row.version_code),
    version_name: typeof row.version_name === "string" ? row.version_name.slice(0, 128) : null,
    target_sdk: safeNonnegativeInteger(row.target_sdk),
    first_install_time_ms: safeNonnegativeInteger(row.first_install_time),
    last_update_time_ms: safeNonnegativeInteger(row.last_update_time),
    requested_permission_count: safeNonnegativeInteger(row.requested_permission_count),
    granted_permission_count: safeNonnegativeInteger(row.granted_permission_count),
    activities_count: safeNonnegativeInteger(row.activities_count),
    services_count: safeNonnegativeInteger(row.services_count),
    receivers_count: safeNonnegativeInteger(row.receivers_count),
    providers_count: safeNonnegativeInteger(row.providers_count)
  };
  if (!systemApp) {
    return {
      ...common,
      class: "user_installed",
      dependency_risk: "not_assessed",
      recommendation: "not_a_system_cleanup_candidate",
      removal_candidate: false
    };
  }
  if (protectedPackage) {
    return {
      ...common,
      class: "protected_platform_component",
      dependency_risk: "critical",
      recommendation: "retain_protected",
      removal_candidate: false
    };
  }
  return {
    ...common,
    class: vendor === "unknown" ? "unclassified_system_component" : "manufacturer_or_platform_component",
    dependency_risk: "unknown_until_dependency_audit",
    recommendation: "manual_dependency_review_only",
    removal_candidate: false
  };
}

/**
 * Validates and analyses the bounded, locally collected PackageManager inventory.
 * It deliberately never marks an app safe to disable or remove: package metadata
 * alone cannot prove usage, runtime cost, or absence of dependencies.
 */
export function analyzePackageInventory(scan, pages) {
  if (!scan || typeof scan !== "object" || scan.schema !== INVENTORY_SCHEMA ||
      scan.backend !== "ipackage_manager_binder" || scan.stored_locally !== true ||
      !Number.isSafeInteger(scan.count) || scan.count < 1 || scan.count > MAX_PACKAGES ||
      !Number.isSafeInteger(scan.pages) || scan.pages !== Math.ceil(scan.count / PAGE_SIZE) ||
      !Number.isSafeInteger(scan.captured_at_epoch_ms) ||
      ![0, 2000].includes(scan.uid) ||
      typeof scan.truncated !== "boolean" ||
      !Number.isSafeInteger(scan.system_count) || !Number.isSafeInteger(scan.user_count) ||
      scan.system_count + scan.user_count !== scan.count ||
      !/^[0-9a-f]{64}$/.test(String(scan.inventory_sha256 || "")) ||
      !Array.isArray(pages) || pages.length !== scan.pages) {
    throw new Error("package_inventory_scan_contract_invalid");
  }

  const rows = [];
  let expectedOffset = 0;
  for (const page of pages) {
    if (!page || typeof page !== "object" || page.schema !== INVENTORY_SCHEMA ||
        page.inventory_sha256 !== scan.inventory_sha256 ||
        page.total_count !== scan.count || page.offset !== expectedOffset ||
        !Array.isArray(page.packages) || page.returned_count !== page.packages.length ||
        page.returned_count < 1 || page.returned_count > PAGE_SIZE ||
        page.truncated !== scan.truncated) {
      throw new Error("package_inventory_page_contract_invalid");
    }
    const expectedNext = expectedOffset + page.returned_count;
    const expectedNextOffset = expectedNext < scan.count ? expectedNext : null;
    if (page.next_offset !== expectedNextOffset) {
      throw new Error("package_inventory_pagination_invalid");
    }
    for (const row of page.packages) {
      if (!row || typeof row !== "object" || !PACKAGE_NAME.test(String(row.package_name || "")) ||
          typeof row.system_app !== "boolean") {
        throw new Error("package_inventory_row_invalid");
      }
      rows.push(row);
    }
    expectedOffset = expectedNext;
  }
  if (rows.length !== scan.count || expectedOffset !== scan.count) {
    throw new Error("package_inventory_incomplete");
  }

  const seen = new Set();
  for (const row of rows) {
    if (seen.has(row.package_name)) throw new Error("package_inventory_duplicate");
    seen.add(row.package_name);
  }

  const observedSystemCount = rows.filter(row => row.system_app).length;
  if (observedSystemCount !== scan.system_count || rows.length - observedSystemCount !== scan.user_count) {
    throw new Error("package_inventory_counts_mismatch");
  }
  const packages = rows.map(classifyPackage).sort((a, b) => a.package_name.localeCompare(b.package_name));
  const summary = {
    total: packages.length,
    system: packages.filter(item => item.class !== "user_installed").length,
    user_installed: packages.filter(item => item.class === "user_installed").length,
    protected_platform: packages.filter(item => item.class === "protected_platform_component").length,
    manufacturer_or_platform: packages.filter(item => item.class === "manufacturer_or_platform_component").length,
    unclassified_system: packages.filter(item => item.class === "unclassified_system_component").length,
    disabled: packages.filter(item => item.enabled === false).length,
    enabled: packages.filter(item => item.enabled === true).length,
    enabled_state_unknown: packages.filter(item => item.enabled === null).length
  };
  const byVendor = {};
  const packagesByUid = new Map();
  for (const item of packages) {
    if (item.class !== "user_installed") {
      byVendor[item.vendor] = (byVendor[item.vendor] || 0) + 1;
    }
    if (item.app_uid !== null) {
      const group = packagesByUid.get(item.app_uid) || [];
      group.push(item.package_name);
      packagesByUid.set(item.app_uid, group);
    }
  }
  const sharedUidGroups = [...packagesByUid.entries()]
    .filter(([, names]) => names.length > 1)
    .sort((a, b) => a[0] - b[0])
    .map(([appUid, names]) => ({ app_uid: appUid, package_names: names.sort() }));

  return {
    schema: "friday-device-intelligence-report-v1",
    evidence_scope: "verified_installed_package_metadata",
    inventory_sha256: scan.inventory_sha256,
    captured_at_epoch_ms: scan.captured_at_epoch_ms,
    backend: scan.backend,
    uid: scan.uid,
    truncated: scan.truncated === true,
    complete: scan.truncated !== true && packages.length === scan.count,
    summary,
    system_packages_by_vendor: byVendor,
    shared_uid_groups: sharedUidGroups,
    safety: {
      automatic_disable_or_uninstall_recommendations: 0,
      removal_candidates: 0,
      reason: "Installed-package metadata does not prove app usage, process cost, or dependency safety."
    },
    missing_evidence: [
      "per-package CPU and memory attribution",
      "foreground and background usage history",
      "PackageManager dependency relationships and service-binding edges",
      "AppOps and special-permission audit for each package",
      "owner-confirmed keep/remove preferences"
    ],
    packages
  };
}


function finiteOrNull(value) {
  return typeof value === "number" && Number.isFinite(value) ? value : null;
}

function booleanOrNull(value) {
  return typeof value === "boolean" ? value : null;
}

function stringOrNull(value, maxLength = 120) {
  return typeof value === "string" && value.length <= maxLength ? value : null;
}

/** Project only privacy-safe, bounded resource evidence from existing status commands. */
export function projectDeviceResourceEvidence(modelStatus, diagnosticsStatus, runtimeStatus) {
  const admission = modelStatus?.resource_admission && typeof modelStatus.resource_admission === "object"
    ? modelStatus.resource_admission : {};
  const tiers = modelStatus?.in_app_tiers && typeof modelStatus.in_app_tiers === "object"
    ? modelStatus.in_app_tiers : {};
  const active = runtimeStatus?.active_connection && typeof runtimeStatus.active_connection === "object"
    ? runtimeStatus.active_connection : {};
  const capabilities = Array.isArray(active.capabilities)
    ? active.capabilities.filter(value => typeof value === "string").slice(0, 32)
    : [];
  const stalePids = diagnosticsStatus?.shizuku_helper_stale_candidate_pids;
  return {
    model_runtime: {
      active_provider: stringOrNull(modelStatus?.active_provider, 48),
      resident_loaded: booleanOrNull(tiers.resident_loaded),
      reasoning_loaded: booleanOrNull(tiers.reasoning_loaded),
      voice_loaded: booleanOrNull(tiers.voice_loaded),
      vision_loaded: booleanOrNull(tiers.vision_loaded)
    },
    resource_admission: {
      admission_headroom_after_reserves_mb: finiteOrNull(admission.available_memory_mb),
      memory_semantics: "Remaining model-admission headroom after NanoSymbiotic and host-study reserves; not raw OS free RAM.",
      total_memory_mb: finiteOrNull(admission.total_memory_mb),
      memory_threshold_mb: finiteOrNull(admission.memory_threshold_mb),
      cpu_load_percent: finiteOrNull(admission.cpu_load_percent),
      thermal_level: finiteOrNull(admission.thermal_level),
      battery_percent: finiteOrNull(admission.battery_percent),
      is_charging: booleanOrNull(admission.is_charging),
      recent_oom_kills_15m: finiteOrNull(admission.recent_oom_kills_15m),
      shizuku_memory_pressure_level: finiteOrNull(admission.shizuku_memory_pressure_level),
      psi_available: booleanOrNull(admission.psi_available),
      psi_some_avg10: finiteOrNull(admission.psi_some_avg10),
      psi_full_avg10: finiteOrNull(admission.psi_full_avg10)
    },
    shizuku: {
      telemetry_available: booleanOrNull(diagnosticsStatus?.shizuku_telemetry_available),
      telemetry_age_ms: finiteOrNull(diagnosticsStatus?.shizuku_telemetry_age_ms),
      raw_mem_available_mb: finiteOrNull(diagnosticsStatus?.shizuku_available_memory_mb),
      pressure_level: finiteOrNull(diagnosticsStatus?.shizuku_pressure_level),
      psi_some_avg10: finiteOrNull(diagnosticsStatus?.shizuku_psi_some_avg10),
      psi_full_avg10: finiteOrNull(diagnosticsStatus?.shizuku_psi_full_avg10),
      recent_oom_kills: finiteOrNull(diagnosticsStatus?.shizuku_recent_oom_kills),
      helper_scan: stringOrNull(diagnosticsStatus?.shizuku_helper_scan, 48),
      helper_process_count: finiteOrNull(diagnosticsStatus?.shizuku_helper_process_count),
      stale_candidate_count: finiteOrNull(diagnosticsStatus?.shizuku_helper_stale_candidate_count),
      stale_candidate_rss_mb: finiteOrNull(diagnosticsStatus?.shizuku_helper_stale_candidate_rss_mb),
      stale_candidate_pids: typeof stalePids === "string" && /^[0-9, ]{1,1000}$/.test(stalePids)
        ? stalePids : null
    },
    runtime: {
      connected: booleanOrNull(active.connected),
      connection_type: stringOrNull(active.connection_type, 48),
      health: stringOrNull(active.health, 48),
      capabilities
    },
    resource_attribution: {
      scope: "device_level_only",
      per_package_cpu_ram_verified: false,
      note: "These readings describe device-level pressure and Shizuku helper candidates, not per-application CPU or RAM usage."
    }
  };
}
