const TOP_LEVEL_KEYS = new Set([
  "schema_version",
  "stage",
  "updated",
  "evidence_semantics",
  "capabilities",
  "known_limitations"
]);

const KEY_PATTERN = /^[a-z][a-z0-9_]{1,79}$/;

/**
 * Validate the Android app's packaged, source-level capability declaration.
 * This is deliberately not a runtime health check: a declared path does not
 * prove host support, permissions, provider configuration or physical-device
 * acceptance.
 */
export function validateCapabilityManifest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input)) {
    throw new Error("capability_manifest_invalid");
  }
  const keys = Object.keys(input);
  if (keys.some(key => !TOP_LEVEL_KEYS.has(key)) ||
      [...TOP_LEVEL_KEYS].some(key => !Object.hasOwn(input, key))) {
    throw new Error("capability_manifest_fields_invalid");
  }
  if (input.schema_version !== 2 ||
      !Number.isInteger(input.stage) || input.stage < 0 || input.stage > 20 ||
      typeof input.updated !== "string" || !/^20\d{2}-\d{2}-\d{2}$/.test(input.updated) ||
      typeof input.evidence_semantics !== "string" ||
      input.evidence_semantics.length < 20 || input.evidence_semantics.length > 700) {
    throw new Error("capability_manifest_metadata_invalid");
  }
  if (!input.capabilities || typeof input.capabilities !== "object" ||
      Array.isArray(input.capabilities)) {
    throw new Error("capability_manifest_capabilities_invalid");
  }
  const capabilityEntries = Object.entries(input.capabilities);
  if (capabilityEntries.length < 1 || capabilityEntries.length > 256 ||
      capabilityEntries.some(([key, value]) => !KEY_PATTERN.test(key) || typeof value !== "boolean")) {
    throw new Error("capability_manifest_capabilities_invalid");
  }
  if (!input.known_limitations || typeof input.known_limitations !== "object" ||
      Array.isArray(input.known_limitations)) {
    throw new Error("capability_manifest_limitations_invalid");
  }
  const limitationEntries = Object.entries(input.known_limitations);
  if (limitationEntries.length > 64 ||
      limitationEntries.some(([key, value]) =>
        !KEY_PATTERN.test(key) || typeof value !== "string" || value.length > 3_000
      )) {
    throw new Error("capability_manifest_limitations_invalid");
  }
  const normalized = {
    schema_version: input.schema_version,
    stage: input.stage,
    updated: input.updated,
    evidence_semantics: input.evidence_semantics,
    capabilities: Object.fromEntries(capabilityEntries.sort(([a], [b]) => a.localeCompare(b))),
    known_limitations: Object.fromEntries(limitationEntries.sort(([a], [b]) => a.localeCompare(b)))
  };
  if (Buffer.byteLength(JSON.stringify(normalized), "utf8") > 12 * 1024) {
    throw new Error("capability_manifest_too_large");
  }
  return normalized;
}

/** Bind the manifest to the exact Android source revision that packaged it. */
export function validateCapabilityManifestEnvelope(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      input.type !== "capability_manifest" ||
      !/^[0-9a-f]{40}$/.test(String(input.source_revision || ""))) {
    throw new Error("capability_manifest_provenance_invalid");
  }
  return {
    manifest: validateCapabilityManifest(input.manifest),
    source_revision: input.source_revision
  };
}
