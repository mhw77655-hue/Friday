import test from "node:test";
import assert from "node:assert/strict";
import {
  buildEngineeringCommand,
  buildTabletControlArguments
} from "../src/engineering-command.js";

const revision = "a".repeat(40);
const now = 1_800_000_000_000;

test("tablet status builds the same typed ui.act command for ChatGPT and Claude", () => {
  const args = buildTabletControlArguments("status");
  assert.deepEqual(args, { action: "remote_tablet_status" });

  const chatgpt = buildEngineeringCommand("ui.act", args, "tablet-status-0001", revision, now);
  const claude = buildEngineeringCommand(
    "claude.friday.ui.act", args, "claude-tablet-status-01", revision, now, "CLAUDE"
  );
  assert.equal(chatgpt.operation, "ui.act");
  assert.equal(claude.operation, "claude.friday.ui.act");
  assert.equal(claude.actor, "CLAUDE");
});

test("tablet execute preserves typed steps and passes the existing command validator", () => {
  const steps = [{ kind: "snapshot" }];
  const args = buildTabletControlArguments("execute", steps);
  assert.deepEqual(args, { action: "remote_tablet_batch", steps });

  const chatgpt = buildEngineeringCommand("ui.act", args, "tablet-execute-01", revision, now);
  const claude = buildEngineeringCommand(
    "claude.friday.ui.act", args, "claude-tablet-execute", revision, now, "CLAUDE"
  );
  assert.deepEqual(chatgpt.arguments.steps, steps);
  assert.deepEqual(claude.arguments.steps, steps);
});

test("tablet execute accepts owner-scoped app launch but rejects package injection", () => {
  const steps = [
    { kind: "launch_app", package_name: "com.example.notes" },
    { kind: "tap_node", index: 7, expected_tree_sha256: "a".repeat(64), expected_visible_text_after: "Ready" }
  ];
  const args = buildTabletControlArguments("execute", steps);
  assert.deepEqual(args.steps, steps);
  assert.throws(() => buildTabletControlArguments("execute", [
    { kind: "launch_app", package_name: "com.example.notes;id" }
  ]));
  assert.throws(() => buildTabletControlArguments("execute", [
    { kind: "launch_app", package_name: "com.android.systemui" }
  ]));
  assert.throws(() => buildTabletControlArguments("execute", [
    { kind: "tap_node", index: 80, expected_tree_sha256: "a".repeat(64), expected_visible_text_after: "Ready" }
  ]));
});

test("tablet execute supports voice-friendly semantic tap, type, scroll, swipe and back", () => {
  const steps = [
    { kind: "tap_label", label: "Continue" },
    { kind: "type_focused", text: "hello" },
    { kind: "scroll_auto", direction: "down" },
    { kind: "swipe_auto", direction: "left" },
    { kind: "back" }
  ];
  assert.deepEqual(buildTabletControlArguments("execute", steps).steps, steps);
  assert.throws(() => buildTabletControlArguments("execute", [
    { kind: "scroll_auto", direction: "diagonal" }
  ]));
  assert.throws(() => buildTabletControlArguments("execute", [
    { kind: "swipe_auto", direction: "diagonal" }
  ]));
});

test("tablet tool rejects unknown actions, missing steps, extra status data, and unsafe batches", () => {
  assert.throws(() => buildTabletControlArguments("shell"));
  assert.throws(() => buildTabletControlArguments("execute"));
  assert.throws(() => buildTabletControlArguments("status", [{ kind: "snapshot" }]));
  assert.throws(() => buildTabletControlArguments("execute", [{ kind: "shell", command: "id" }]));
  assert.throws(() => buildTabletControlArguments(
    "execute", Array.from({ length: 13 }, () => ({ kind: "snapshot" }))
  ));
  assert.throws(() => buildTabletControlArguments(
    "execute", [{ kind: "snapshot", bypass: true }]
  ));
});
