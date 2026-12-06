import test from "node:test";
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import {
  ENGINEERING_MANIFEST_HASH,
  buildEngineeringCommand,
  canonicalEngineeringJson,
  validateEngineeringCommandResult
} from "../src/engineering-command.js";

const revision = "166b3ecfb4609005446e7476cee5062d3adf7dac";

test("builds the exact Android-compatible command identity and stable command id", () => {
  const command = buildEngineeringCommand(
    "models.status",
    { z: 2, a: { y: true, x: "Friday" } },
    "live-control-test-0001",
    revision,
    1_800_000_000_000
  );
  const identityPayload = '{"operation":"models.status","arguments":{"a":{"x":"Friday","y":true},"z":2},"manifest_hash":' +
    JSON.stringify(ENGINEERING_MANIFEST_HASH) +
    ',"source_revision":' + JSON.stringify(revision) +
    ',"idempotency_key":"live-control-test-0001"}';
  assert.equal(command.identity_sha256, createHash("sha256").update(identityPayload).digest("hex"));
  assert.equal(command.command_id, "cmd-" + createHash("sha256").update("live-control-test-0001").digest("hex").slice(0, 32));
  assert.equal(command.created_at_epoch_ms, 1_800_000_000_000);
  assert.equal(command.expires_at_epoch_ms, 1_800_000_120_000);
  assert.equal(command.schema, "friday-engineering-command-v2");
});

test("canonicalizes nested objects and preserves array order", () => {
  assert.equal(
    canonicalEngineeringJson({ b: [2, 1], a: { z: 1, c: 2 } }),
    '{"a":{"c":2,"z":1},"b":[2,1]}'
  );
  assert.equal(canonicalEngineeringJson("line\u2028separator"), '"line\\u2028separator"');
  assert.throws(() => canonicalEngineeringJson(1.5), /number_invalid/);
});

test("rejects unapproved operations, malformed keys, revisions and oversized arguments", () => {
  assert.throws(() => buildEngineeringCommand("shell.exec", {}, "live-control-test-0001", revision), /not_allowlisted/);
  assert.throws(() => buildEngineeringCommand("models.status", {}, "short", revision), /idempotency_invalid/);
  assert.throws(() => buildEngineeringCommand("models.status", {}, "live-control-test-0001", "main"), /revision_unavailable/);
  assert.throws(() => buildEngineeringCommand("models.status", { text: "x".repeat(9000) }, "live-control-test-0001", revision), /too_large/);
  assert.throws(() => canonicalEngineeringJson({ "é": "value" }), /key_invalid/);
});

test("validates correlated completed results and rejects mismatched identities", () => {
  const command = buildEngineeringCommand("models.status", {}, "live-control-test-0002", revision, 1_800_000_000_000);
  const result = {
    schema: "friday-engineering-command-result-v1",
    command_id: command.command_id,
    status: "completed",
    identity_sha256: command.identity_sha256,
    completed_at_epoch_ms: 1_800_000_000_100,
    result: { provider: "HEURISTIC" }
  };
  assert.equal(validateEngineeringCommandResult(result, {
    commandId: command.command_id,
    identitySha256: command.identity_sha256
  }), result);
  assert.throws(() => validateEngineeringCommandResult({
    ...result, identity_sha256: "0".repeat(64)
  }, { commandId: command.command_id, identitySha256: command.identity_sha256 }), /invalid engineering command evidence/);
});
