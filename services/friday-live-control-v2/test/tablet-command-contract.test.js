import test from "node:test";
import assert from "node:assert/strict";
import {
  buildEngineeringCommand,
  ENGINEERING_OPERATIONS,
  ENGINEERING_READ_ONLY_OPERATIONS,
  CLAUDE_FRIDAY_OPERATION_MAP,
  CLAUDE_MCP_READ_ONLY_OPERATIONS
} from "../src/engineering-command.js";

const revision = "a".repeat(40);
const now = 1_800_000_000_000;

test("ChatGPT gets provider-neutral tablet status and execute operations", () => {
  assert.ok(ENGINEERING_OPERATIONS.has("tablet.status"));
  assert.ok(ENGINEERING_OPERATIONS.has("tablet.execute"));
  assert.ok(ENGINEERING_READ_ONLY_OPERATIONS.has("tablet.status"));
  assert.ok(!ENGINEERING_READ_ONLY_OPERATIONS.has("tablet.execute"));

  const status = buildEngineeringCommand(
    "tablet.status", {}, "tablet-status-0001", revision, now
  );
  assert.equal(status.operation, "tablet.status");

  const execute = buildEngineeringCommand(
    "tablet.execute", { steps: [{ kind: "snapshot" }] },
    "tablet-execute-01", revision, now
  );
  assert.equal(execute.operation, "tablet.execute");
  assert.deepEqual(execute.arguments.steps, [{ kind: "snapshot" }]);
});

test("Claude tablet operations map to the same provider-neutral Android operations", () => {
  assert.equal(CLAUDE_FRIDAY_OPERATION_MAP["claude.friday.tablet.status"], "tablet.status");
  assert.equal(CLAUDE_FRIDAY_OPERATION_MAP["claude.friday.tablet.execute"], "tablet.execute");
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.friday.tablet.status"));
  assert.ok(!CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.friday.tablet.execute"));

  const status = buildEngineeringCommand(
    "claude.friday.tablet.status", {}, "claude-tablet-status-01", revision, now, "CLAUDE"
  );
  assert.equal(status.operation, "claude.friday.tablet.status");
  assert.equal(status.actor, "CLAUDE");

  const execute = buildEngineeringCommand(
    "claude.friday.tablet.execute", { steps: [{ kind: "snapshot" }] },
    "claude-tablet-execute-01", revision, now, "CLAUDE"
  );
  assert.equal(execute.operation, "claude.friday.tablet.execute");
  assert.equal(execute.actor, "CLAUDE");
});

test("tablet execute rejects malformed, unbounded, and shell-like actions", () => {
  const invalid = [
    { steps: [{ kind: "shell", command: "input tap 1 2" }] },
    { steps: [{ kind: "snapshot", unexpected: true }] },
    { steps: Array.from({ length: 13 }, () => ({ kind: "snapshot" })) },
    { steps: [{ kind: "screenshot" }, { kind: "screenshot" }] },
    { steps: [{ kind: "type", text: "secret", expected_tree_sha256: "a".repeat(64), expected_focused_input_length_after: 6 }] },
    { steps: [{ kind: "open_url", url: "https://example.com", expected_visible_text_after: "Ready" }] },
    { steps: [{ kind: "snapshot" }], bypass: true }
  ];
  for (const args of invalid) {
    assert.throws(() => buildEngineeringCommand(
      "tablet.execute", args, "tablet-invalid-01", revision, now
    ));
    assert.throws(() => buildEngineeringCommand(
      "claude.friday.tablet.execute", args, "claude-tablet-invalid", revision, now, "CLAUDE"
    ));
  }
});

test("tablet status rejects mutation arguments", () => {
  assert.throws(() => buildEngineeringCommand(
    "tablet.status", { steps: [{ kind: "tap" }] }, "tablet-status-invalid", revision, now
  ));
  assert.throws(() => buildEngineeringCommand(
    "claude.friday.tablet.status", { steps: [{ kind: "tap" }] },
    "claude-status-invalid", revision, now, "CLAUDE"
  ));
});
