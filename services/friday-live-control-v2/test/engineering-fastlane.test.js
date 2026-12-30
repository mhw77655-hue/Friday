import test from "node:test";
import assert from "node:assert/strict";
import {
  searchEngineeringTools,
  validateEngineeringBatch,
  compactEngineeringResult,
  compactEngineeringBatchResults
} from "../src/engineering-fastlane.js";

const operations = new Set([
  "device.status", "ui.snapshot", "ui.act", "claude.github.read_file",
  "claude.github.create_pull_request"
]);
const readOnly = new Set(["device.status", "ui.snapshot", "claude.github.read_file"]);

test("tool search progressively reveals only relevant capabilities and contracts", () => {
  const result = searchEngineeringTools({
    query: "tablet",
    operations,
    readOnlyOperations: readOnly,
    argumentContracts: { "ui.act": { required: ["action"] } },
    authorization: id => id === "ui.act" ? "tablet_owner_grant" : "live_session",
    operationMetadata: { "ui.act": { keywords: ["tablet", "remote control", "tap", "scroll"] } },
    specializedTools: [{
      id: "friday_tablet_control",
      description: "Operate paired Android tablet",
      keywords: ["tablet", "android", "tap", "scroll"],
      authorization: "tablet_owner_grant",
      actions: ["status", "execute"],
      step_schema: { launch_app: ["kind", "package_name"], tap_label: ["kind", "label"] }
    }]
  });
  assert.equal(result[0].id, "friday_tablet_control");
  assert.deepEqual(result[0].step_schema.launch_app, ["kind", "package_name"]);
  assert.equal(result[1].id, "ui.act");
  assert.equal(result[1].arguments_contract.required[0], "action");
});

test("Superpowers-style project skill is discoverable as a stored resource", () => {
  const result = searchEngineeringTools({
    query: "superpowers TDD",
    operations,
    readOnlyOperations: readOnly,
    specializedTools: [{
      id: "skill:friday-project-fastlane",
      kind: "skill",
      description: "Test-first engineering and verification workflow",
      source: "skills/friday-project-fastlane/SKILL.md",
      keywords: ["superpowers", "TDD", "debugging"]
    }]
  });
  assert.equal(result[0].kind, "skill");
  assert.equal(result[0].source, "skills/friday-project-fastlane/SKILL.md");
});

test("engineering batch accepts bounded read-only operations only", () => {
  const batch = validateEngineeringBatch([
    { operation: "device.status", arguments: {} },
    { operation: "ui.snapshot", arguments: { include_tree: true } }
  ], operations, readOnly);
  assert.equal(batch.length, 2);
  assert.throws(() => validateEngineeringBatch([
    { operation: "ui.act", arguments: { action: "tap" } }
  ], operations, readOnly), /not_read_only/);
  assert.throws(() => validateEngineeringBatch(
    Array.from({ length: 9 }, () => ({ operation: "device.status", arguments: {} })),
    operations, readOnly
  ), /size_invalid/);
  assert.throws(() => validateEngineeringBatch([
    { operation: "device.status", arguments: { payload: "x".repeat(17_000) } }
  ], operations, readOnly), /arguments_invalid/);
  assert.throws(() => validateEngineeringBatch([
    { operation: "device.status", arguments: JSON.parse('{"__proto__":{"polluted":true}}') }
  ], operations, readOnly), /arguments_invalid/);
});

test("result compaction strips screenshots and bounds long arrays and strings", () => {
  const compact = compactEngineeringResult({
    status: "completed",
    screenshot_base64: "private-image",
    items: Array.from({ length: 20 }, (_, index) => ({ index })),
    message: "x".repeat(2_000)
  });
  assert.equal(compact.screenshot_base64, undefined);
  assert.equal(compact.items.length, 12);
  assert.equal(compact.items.at(-1).__omitted_items, 9);
  assert.ok(compact.message.length < 1_700);
});

test("batch result compaction enforces one aggregate response budget", () => {
  const oversized = Array.from({ length: 8 }, (_, index) => ({
    operation: "claude.github.read_file",
    status: "completed",
    result: Object.fromEntries(Array.from({ length: 40 }, (_, key) => [
      `field_${key}`, "x".repeat(1_600)
    ]))
  }));
  const compact = compactEngineeringBatchResults(oversized);
  const encoded = JSON.stringify(compact);
  assert.ok(Buffer.byteLength(encoded, "utf8") <= 16 * 1024);
  assert.equal(compact.results.length, 8);
  assert.equal(compact.response_truncated, true);
  assert.ok(compact.results.some(item => item.output_truncated === true));
  assert.ok(compact.results.every(item => typeof item.operation === "string" && typeof item.status === "string"));
});

test("batch result compaction preserves small results without truncation", () => {
  const compact = compactEngineeringBatchResults([
    { operation: "device.status", status: "completed", result: { connected: true } },
    { operation: "ui.snapshot", status: "failed", error: "snapshot_unavailable" }
  ]);
  assert.equal(compact.response_truncated, false);
  assert.deepEqual(compact.results[0].result, { connected: true });
  assert.equal(compact.results[1].error, "snapshot_unavailable");
});


test("Claude-facing MCP tool descriptions stay within a compact discovery budget", async () => {
  const { readFile } = await import("node:fs/promises");
  const source = await readFile(new URL("../src/server.js", import.meta.url), "utf8");
  for (const toolName of [
    "friday_engineering_command",
    "friday_engineering_batch",
    "friday_device_intelligence_scan",
    "friday_tablet_control",
    "friday_connection_diagnostics"
  ]) {
    const start = source.indexOf(`mcp.registerTool("${toolName}"`);
    assert.notEqual(start, -1, `missing MCP tool ${toolName}`);
    const descriptionStart = source.indexOf("    description:", start);
    const schemaStart = source.indexOf("    inputSchema:", descriptionStart);
    assert.ok(descriptionStart >= 0 && schemaStart > descriptionStart);
    const expression = source.slice(descriptionStart, schemaStart);
    assert.ok(expression.length <= 500, `${toolName} description is ${expression.length} chars`);
  }
});
