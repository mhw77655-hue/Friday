import test from "node:test";
import assert from "node:assert/strict";
import { validateCapabilityManifest, validateCapabilityManifestEnvelope } from "../src/capability-manifest.js";

const valid = () => ({
  schema_version: 2,
  stage: 1,
  updated: "2026-11-21",
  evidence_semantics: "A true capability means a source-level production path is wired in this repository.",
  capabilities: {
    android_application_identity: true,
    cloud_reasoning_provider_configured: false
  },
  known_limitations: {
    physical_device: "Source declaration does not prove physical-device acceptance."
  }
});

test("accepts and deterministically normalizes the bounded capability manifest", () => {
  const manifest = valid();
  manifest.capabilities = {
    cloud_reasoning_provider_configured: false,
    android_application_identity: true
  };
  const result = validateCapabilityManifest(manifest);
  assert.deepEqual(Object.keys(result.capabilities), [
    "android_application_identity",
    "cloud_reasoning_provider_configured"
  ]);
  assert.equal(result.capabilities.android_application_identity, true);
  assert.equal(result.known_limitations.physical_device,
    "Source declaration does not prove physical-device acceptance.");
});

test("rejects unexpected top-level fields rather than forwarding arbitrary app data", () => {
  assert.throws(
    () => validateCapabilityManifest({ ...valid(), conversation: "private transcript" }),
    /fields_invalid/
  );
});

test("rejects malformed capability keys and non-boolean values", () => {
  assert.throws(
    () => validateCapabilityManifest({ ...valid(), capabilities: { "arbitrary/path": true } }),
    /capabilities_invalid/
  );
  assert.throws(
    () => validateCapabilityManifest({ ...valid(), capabilities: { microphone: "granted" } }),
    /capabilities_invalid/
  );
});

test("rejects oversized and non-string limitation content", () => {
  assert.throws(
    () => validateCapabilityManifest({
      ...valid(), known_limitations: { physical_device: "x".repeat(3_001) }
    }),
    /limitations_invalid/
  );
  assert.throws(
    () => validateCapabilityManifest({
      ...valid(), known_limitations: { physical_device: { private: true } }
    }),
    /limitations_invalid/
  );
});

test("rejects unsupported manifest versions and oversized payloads", () => {
  assert.throws(
    () => validateCapabilityManifest({ ...valid(), schema_version: 3 }),
    /metadata_invalid/
  );
  const many = Object.fromEntries(
    Array.from({ length: 256 }, (_, i) => ["capability_" + i, true])
  );
  assert.throws(
    () => validateCapabilityManifest({
      ...valid(), capabilities: many,
      known_limitations: { physical_device: "x".repeat(3_000), inference_path: "y".repeat(3_000),
        memory: "z".repeat(3_000), voice: "a".repeat(3_000), cloud: "b".repeat(3_000) }
    }),
    /too_large|limitations_invalid/
  );
});

test("binds a capability manifest to an exact Android source revision", () => {
  const envelope = validateCapabilityManifestEnvelope({
    type: "capability_manifest",
    source_revision: "a".repeat(40),
    manifest: valid()
  });
  assert.equal(envelope.source_revision, "a".repeat(40));
  assert.equal(envelope.manifest.schema_version, 2);
});

test("rejects capability manifests without exact source provenance", () => {
  assert.throws(() => validateCapabilityManifestEnvelope({
    type: "capability_manifest",
    source_revision: "main",
    manifest: valid()
  }), /provenance_invalid/);
});
