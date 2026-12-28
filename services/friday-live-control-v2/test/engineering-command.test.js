import test from "node:test";
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import {
  ENGINEERING_MANIFEST_HASH,
  LEGACY_ENGINEERING_MANIFEST_HASH,
  ENGINEERING_READ_ONLY_OPERATIONS,
  CHATGPT_ENGINEERING_OPERATIONS,
  CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS,
  ANTIGRAVITY_MCP_OPERATIONS,
  GEMINI_MCP_OPERATIONS,
  ENGINEERING_ARGUMENT_CONTRACTS,
  SHARED_VAULT_ARGUMENT_CONTRACTS,
  CLAUDE_MCP_OPERATIONS,
  CLAUDE_MCP_MANIFEST_HASH,
  CLAUDE_MCP_READ_ONLY_OPERATIONS,
  CLAUDE_MCP_ARGUMENT_CONTRACTS,
  buildEngineeringCommand,
  canonicalEngineeringJson,
  validateEngineeringCommandResult
} from "../src/engineering-command.js";

const revision = "166b3ecfb4609005446e7476cee5062d3adf7dac";

test("ChatGPT and Claude companion operation surfaces are isolated while the shared vault is provider-neutral", () => {
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("memory.query"));
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("vault.status"));
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("vault.list"));
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("vault.search"));
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("vault.read"));
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("vault.create"));
  assert.ok(CHATGPT_ENGINEERING_OPERATIONS.has("vault.update"));
  assert.ok(CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.read"));
  assert.ok(CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.search"));
  assert.ok(!CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.create"));
  assert.ok(!CHATGPT_ENGINEERING_OPERATIONS.has("claude.obsidian.read"));
  assert.ok(!CHATGPT_ENGINEERING_OPERATIONS.has("claude.business.snapshot"));
  assert.ok(!CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("claude.obsidian.read"));

  assert.throws(() => buildEngineeringCommand(
    "claude.obsidian.read", { path: "Friday Council/README.md" },
    "chatgpt-cannot-claude-01", revision, 1_800_000_000_000
  ), /not_allowlisted/);

  const claudeRead = buildEngineeringCommand(
    "claude.obsidian.read", { path: "Friday Council/README.md" },
    "claude-can-obsidian-001", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(claudeRead.actor, "CLAUDE");
  assert.ok(CLAUDE_MCP_OPERATIONS.has(claudeRead.operation));

  const sharedRead = buildEngineeringCommand(
    "vault.read", { path: "Friday Council/README.md" },
    "chatgpt-shared-vault-read-01", revision, 1_800_000_000_000
  );
  assert.equal(sharedRead.actor, undefined);
  assert.equal(sharedRead.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.ok(CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has(sharedRead.operation));

  const sharedWrite = buildEngineeringCommand(
    "vault.create", { path: "Friday Council/Handoffs/ChatGPT.md", content: "Verified handoff" },
    "chatgpt-shared-vault-write-01", revision, 1_800_000_000_000
  );
  assert.equal(sharedWrite.actor, undefined);
  assert.ok(!CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has(sharedWrite.operation));
  assert.deepEqual(SHARED_VAULT_ARGUMENT_CONTRACTS["vault.create"].required, ["path", "content"]);
  assert.deepEqual(SHARED_VAULT_ARGUMENT_CONTRACTS["vault.read"].required, ["path"]);
});

test("ChatGPT shared Obsidian gateway is bounded and does not change existing provider manifest hashes", () => {
  assert.equal(ENGINEERING_MANIFEST_HASH, "391a33664e45e65ba6112412c8df60a2ccd513ce72c51b03ab0d87b2aee9322d");
  assert.equal(CLAUDE_MCP_MANIFEST_HASH, "5d24f0097ae34cf8ac68e9d9ae5cf4d6feb55bf0e8694a343accd3235c1abe25");
  const status = buildEngineeringCommand(
    "vault.status", {}, "chatgpt-vault-status-0001", revision, 1_800_000_000_000
  );
  const read = buildEngineeringCommand(
    "vault.read", { path: "Friday Council/Handoffs/README.md" },
    "chatgpt-vault-read-00001", revision, 1_800_000_000_000
  );
  const write = buildEngineeringCommand(
    "vault.create", { path: "Friday Council/Handoffs/ChatGPT.md", content: "Verified handoff" },
    "chatgpt-vault-write-001", revision, 1_800_000_000_000
  );
  assert.equal(status.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.equal(read.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.equal(write.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.ok(CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.status"));
  assert.ok(CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.read"));
  assert.ok(!CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.create"));
  assert.deepEqual(SHARED_VAULT_ARGUMENT_CONTRACTS["vault.search"].required, ["query"]);
  assert.deepEqual(SHARED_VAULT_ARGUMENT_CONTRACTS["vault.update"].required, ["path", "content"]);

  assert.throws(() => buildEngineeringCommand(
    "vault.read", { path: "../secrets.txt" }, "chatgpt-vault-traversal-01", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "vault.create", { path: "note.md", content: "x".repeat(16_385) },
    "chatgpt-vault-oversize-01", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "vault.read", { path: "note.md", include_hidden: true },
    "chatgpt-vault-extra-key-01", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "vault.list", { path: ".obsidian" }, "chatgpt-vault-hidden-0001", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "vault.read", { path: "notes\\\\private.md" }, "chatgpt-vault-backslash-01", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "vault.search", { query: "Friday", limit: 21 }, "chatgpt-vault-limit-0001", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "vault.create", { path: "note.txt", content: "x" }, "chatgpt-vault-extension-01", revision
  ), /arguments_invalid/);
});

test("Gemini CLI is an isolated shared-vault actor with its own signed command identity", () => {
  assert.deepEqual([...GEMINI_MCP_OPERATIONS].sort(),
    ["vault.create", "vault.list", "vault.read", "vault.search", "vault.status", "vault.update"]);
  const read = buildEngineeringCommand(
    "vault.read", { path: "Friday Council/Current State.md" },
    "gemini-vault-read-001", revision, 1_800_000_000_000, "GEMINI"
  );
  assert.equal(read.actor, "GEMINI");
  assert.equal(read.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.ok(GEMINI_MCP_OPERATIONS.has(read.operation));
  assert.throws(() => buildEngineeringCommand(
    "models.load_model", { provider_type: "LOCAL_GGUF", model_id: "qwen3-0.6b" },
    "gemini-cannot-load-01", revision, 1_800_000_000_000, "GEMINI"
  ), /not_allowlisted/);
  const expectedIdentity = '{"operation":"vault.read","actor":"GEMINI","arguments":{"path":"Friday Council/Current State.md"},"manifest_hash":' +
    JSON.stringify(LEGACY_ENGINEERING_MANIFEST_HASH) +
    ',"source_revision":' + JSON.stringify(revision) +
    ',"idempotency_key":"gemini-vault-read-001"}';
  assert.equal(read.identity_sha256, createHash("sha256").update(expectedIdentity).digest("hex"));
  assert.equal(read.command_id, "cmd-" + createHash("sha256").update("GEMINI:gemini-vault-read-001").digest("hex").slice(0, 32));
});

test("Antigravity is an isolated shared-vault actor with its own signed command identity", () => {
  assert.deepEqual([...ANTIGRAVITY_MCP_OPERATIONS].sort(),
    ["vault.create", "vault.list", "vault.read", "vault.search", "vault.status", "vault.update"]);
  const read = buildEngineeringCommand(
    "vault.read", { path: "Friday Council/Current State.md" },
    "antigravity-vault-read-001", revision, 1_800_000_000_000, "ANTIGRAVITY"
  );
  assert.equal(read.actor, "ANTIGRAVITY");
  assert.equal(read.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.ok(ANTIGRAVITY_MCP_OPERATIONS.has(read.operation));
  assert.ok(!CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS.has("vault.create"));
  assert.throws(() => buildEngineeringCommand(
    "models.load_model", { provider_type: "LOCAL_GGUF", model_id: "qwen3-0.6b" },
    "antigravity-cannot-load-01", revision, 1_800_000_000_000, "ANTIGRAVITY"
  ), /not_allowlisted/);
  const expectedIdentity = '{"operation":"vault.read","actor":"ANTIGRAVITY","arguments":{"path":"Friday Council/Current State.md"},"manifest_hash":' +
    JSON.stringify(LEGACY_ENGINEERING_MANIFEST_HASH) +
    ',"source_revision":' + JSON.stringify(revision) +
    ',"idempotency_key":"antigravity-vault-read-001"}';
  assert.equal(read.identity_sha256, createHash("sha256").update(expectedIdentity).digest("hex"));
  assert.equal(read.command_id, "cmd-" + createHash("sha256").update("ANTIGRAVITY:antigravity-vault-read-001").digest("hex").slice(0, 32));
});

test("Antigravity MCP surface is restricted to the shared vault and signs its actor identity", () => {
  assert.deepEqual([...ANTIGRAVITY_MCP_OPERATIONS].sort(),
    ["vault.create", "vault.list", "vault.read", "vault.search", "vault.status", "vault.update"]);
  const read = buildEngineeringCommand(
    "vault.read", { path: "Friday Council/Current State.md" },
    "antigravity-vault-read-001", revision, 1_800_000_000_000, "ANTIGRAVITY"
  );
  assert.equal(read.actor, "ANTIGRAVITY");
  assert.equal(read.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  const expectedIdentity = '{"operation":"vault.read","actor":"ANTIGRAVITY","arguments":{"path":"Friday Council/Current State.md"},"manifest_hash":' +
    JSON.stringify(LEGACY_ENGINEERING_MANIFEST_HASH) +
    ',"source_revision":' + JSON.stringify(revision) +
    ',"idempotency_key":"antigravity-vault-read-001"}';
  assert.equal(read.identity_sha256, createHash("sha256").update(expectedIdentity).digest("hex"));
  assert.equal(read.command_id, "cmd-" + createHash("sha256").update("ANTIGRAVITY:antigravity-vault-read-001").digest("hex").slice(0, 32));
  assert.throws(() => buildEngineeringCommand(
    "memory.query", {}, "antigravity-memory-not-allowed", revision,
    1_800_000_000_000, "ANTIGRAVITY"
  ), /not_allowlisted/);
  assert.throws(() => buildEngineeringCommand(
    "claude.obsidian.read", { path: "Friday Council/Current State.md" },
    "antigravity-claude-not-allowed", revision, 1_800_000_000_000, "ANTIGRAVITY"
  ), /not_allowlisted/);
});

test("builds the exact Android-compatible command identity and stable command id", () => {
  const command = buildEngineeringCommand(
    "memory.query",
    { z: 2, a: { y: true, x: "Friday" } },
    "live-control-test-0001",
    revision,
    1_800_000_000_000
  );
  const identityPayload = '{"operation":"memory.query","arguments":{"a":{"x":"Friday","y":true},"z":2},"manifest_hash":' +
    JSON.stringify(LEGACY_ENGINEERING_MANIFEST_HASH) +
    ',"source_revision":' + JSON.stringify(revision) +
    ',"idempotency_key":"live-control-test-0001"}';
  assert.equal(command.identity_sha256, createHash("sha256").update(identityPayload).digest("hex"));
  assert.equal(command.command_id, "cmd-" + createHash("sha256").update("live-control-test-0001").digest("hex").slice(0, 32));
  assert.equal(command.created_at_epoch_ms, 1_800_000_000_000);
  assert.equal(command.expires_at_epoch_ms, 1_800_000_120_000);
  assert.equal(command.schema, "friday-engineering-command-v2");
});

test("uses v3 manifest only for LOCAL_GGUF load and fixed health self-test variants", () => {
  const importedId = "123e4567-e89b-42d3-a456-426614174000";
  const localLoad = buildEngineeringCommand(
    "models.load_model",
    { provider_type: "LOCAL_GGUF", model_id: importedId },
    "live-control-local-model-load-01", revision, 1_800_000_000_000
  );
  const selfTest = buildEngineeringCommand(
    "models.refresh_health",
    { self_test: true },
    "live-control-local-model-test-01", revision, 1_800_000_000_000
  );
  const catalogLoad = buildEngineeringCommand(
    "models.load_model",
    { provider_type: "LOCAL_GGUF", model_id: "qwen3.5-2b-uncensored" },
    "live-control-catalog-model-load", revision, 1_800_000_000_000
  );
  const legacyLoad = buildEngineeringCommand(
    "models.load_model",
    { provider_type: "HEURISTIC", model_id: "heuristic" },
    "live-control-legacy-model-load", revision, 1_800_000_000_000
  );
  const legacyStatus = buildEngineeringCommand(
    "models.status", {}, "live-control-legacy-status-01", revision, 1_800_000_000_000
  );
  const legacyRefresh = buildEngineeringCommand(
    "models.refresh_health", {}, "live-control-legacy-refresh", revision, 1_800_000_000_000
  );

  assert.equal(localLoad.manifest_hash, ENGINEERING_MANIFEST_HASH);
  assert.equal(selfTest.manifest_hash, ENGINEERING_MANIFEST_HASH);
  assert.equal(catalogLoad.manifest_hash, ENGINEERING_MANIFEST_HASH);
  assert.deepEqual(
    ENGINEERING_ARGUMENT_CONTRACTS["models.load_model"].local_gguf_model_id.catalog_ids,
    ["qwen3-0.6b", "qwen3.5-2b-uncensored"]
  );
  assert.equal(legacyLoad.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.equal(legacyStatus.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.equal(legacyRefresh.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.ok(ENGINEERING_READ_ONLY_OPERATIONS.has("models.status"));
  assert.ok(!ENGINEERING_READ_ONLY_OPERATIONS.has("models.load_model"));
  assert.ok(!ENGINEERING_READ_ONLY_OPERATIONS.has("models.refresh_health"));
  assert.deepEqual(ENGINEERING_ARGUMENT_CONTRACTS["models.load_model"].required, ["provider_type", "model_id"]);
  assert.deepEqual(ENGINEERING_ARGUMENT_CONTRACTS["models.refresh_health"].optional, ["self_test"]);

  assert.throws(() => buildEngineeringCommand(
    "models.load_model",
    { provider_type: "LOCAL_GGUF", model_id: importedId, model_path: "/data/private.gguf" },
    "live-control-local-model-load-02", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "models.load_model",
    { provider_type: "LOCAL_GGUF", model_id: "not-a-uuid" },
    "live-control-local-model-load-03", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "models.refresh_health", { self_test: "yes" },
    "live-control-local-model-test-02", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "models.status", { include_imported: true },
    "live-control-status-args-01", revision
  ), /arguments_invalid/);
});

test("allows bounded background package inventory scan and pagination", () => {
  const scan = buildEngineeringCommand(
    "device.packages.scan", {}, "device-packages-scan-0001", revision, 1_800_000_000_000
  );
  const page = buildEngineeringCommand(
    "device.packages.page", { offset: 30, limit: 30 }, "device-packages-page-0001", revision, 1_800_000_000_000
  );
  assert.equal(scan.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.equal(page.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.ok(!ENGINEERING_READ_ONLY_OPERATIONS.has("device.packages.scan"));
  assert.ok(!ENGINEERING_READ_ONLY_OPERATIONS.has("device.packages.page"));
  assert.throws(() => buildEngineeringCommand(
    "device.packages.scan", { include_system: false }, "device-packages-scan-0002", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "device.packages.page", { offset: -1, limit: 30 }, "device-packages-page-0002", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "device.packages.page", { offset: 0, limit: 31 }, "device-packages-page-0003", revision
  ), /arguments_invalid/);
});

test("bridges stale package tool schemas through the existing inventory refresh operation", () => {
  const legacy = buildEngineeringCommand(
    "runtime.refresh_inventory", {}, "package-compat-legacy-01", revision, 1_800_000_000_000
  );
  const scan = buildEngineeringCommand(
    "runtime.refresh_inventory", { device_packages_action: "scan" },
    "package-compat-scan-0001", revision, 1_800_000_000_000
  );
  const page = buildEngineeringCommand(
    "runtime.refresh_inventory",
    { device_packages_action: "page", offset: 30, limit: 20 },
    "package-compat-page-001", revision, 1_800_000_000_000
  );
  assert.equal(legacy.operation, "runtime.refresh_inventory");
  assert.equal(scan.arguments.device_packages_action, "scan");
  assert.deepEqual(page.arguments, { device_packages_action: "page", offset: 30, limit: 20 });
  assert.equal(scan.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
  assert.throws(() => buildEngineeringCommand(
    "runtime.refresh_inventory", { device_packages_action: "scan", offset: 0 },
    "package-compat-scan-0002", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "runtime.refresh_inventory",
    { device_packages_action: "page", offset: -1, limit: 20 },
    "package-compat-page-002", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "runtime.refresh_inventory",
    { device_packages_action: "page", offset: 0, limit: 31 },
    "package-compat-page-003", revision
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "runtime.refresh_inventory", { device_packages_action: "shell" },
    "package-compat-invalid-01", revision
  ), /arguments_invalid/);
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
  assert.throws(() => buildEngineeringCommand("memory.query", { text: "x".repeat(9000) }, "live-control-test-0001", revision), /too_large/);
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


test("routes Shizuku accessibility and isolated second-screen controls through the published ui.act operation", () => {
  const expected_package = "ai.friday.assistant";
  const commands = [
    buildEngineeringCommand("ui.act", {
      action: "enable_accessibility", expected_package, allow_existing_services: false
    }, "accessibility-enable-0001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_start", expected_package
    }, "virtual-screen-start-0001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_status", expected_package
    }, "virtual-screen-status-0001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_screenshot", expected_package
    }, "virtual-screen-shot-0001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_tap", expected_package, display_id: 3, x: 120, y: 240
    }, "virtual-screen-tap-0001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_type", expected_package, display_id: 3, text: "Friday test"
    }, "virtual-screen-type-0001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_swipe", expected_package, display_id: 3,
      x1: 100, y1: 200, x2: 100, y2: 800, duration_ms: 400
    }, "virtual-screen-swipe-01", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_key", expected_package, display_id: 3, key_code: 4
    }, "virtual-screen-key-001", revision, 1_800_000_000_000),
    buildEngineeringCommand("ui.act", {
      action: "second_screen_stop", expected_package
    }, "virtual-screen-stop-0001", revision, 1_800_000_000_000)
  ];

  for (const command of commands) {
    assert.equal(command.operation, "ui.act");
    assert.equal(command.manifest_hash, LEGACY_ENGINEERING_MANIFEST_HASH);
    assert.ok(!ENGINEERING_READ_ONLY_OPERATIONS.has(command.operation));
  }

  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "enable_accessibility", expected_package, allow_existing_services: "yes"
  }, "accessibility-enable-invalid", revision), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "second_screen_tap", expected_package, display_id: 3, x: -1, y: 0
  }, "virtual-screen-tap-invalid", revision), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "second_screen_tap", expected_package, display_id: 3, x: 0, y: 1200
  }, "virtual-screen-tap-invalid2", revision), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "second_screen_type", expected_package, display_id: 3, text: "unsafe\ntext"
  }, "virtual-screen-type-invalid", revision), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "second_screen_swipe", expected_package, display_id: 3,
    x1: 100, y1: 200, x2: 100, y2: 800, duration_ms: 20
  }, "virtual-screen-swipe-invalid", revision), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "second_screen_key", expected_package, display_id: 3, key_code: 3
  }, "virtual-screen-key-invalid", revision), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand("ui.act", {
    action: "second_screen_start", expected_package: "com.example.other"
  }, "virtual-screen-scope-invalid", revision), /arguments_invalid/);
});


test("Claude remote tablet actions are bounded typed ui.act commands with no shell vocabulary", () => {
  const status = buildEngineeringCommand(
    "claude.friday.ui.act", { action: "remote_tablet_status" },
    "claude-tablet-status-001", revision, 1_800_000_000_000, "CLAUDE"
  );
  const batch = buildEngineeringCommand(
    "claude.friday.ui.act",
    { action: "remote_tablet_batch", steps: [
      { kind: "snapshot" },
      { kind: "tap", x: 120, y: 240, expected_tree_sha256: "a".repeat(64),
        expected_visible_text_after: "Prompt" },
      { kind: "tap_label", label: "Continue", expected_visible_text_after: "Form" },
      { kind: "type_focused", text: "hello", expected_focused_input_length_after: 5 },
      { kind: "scroll", index: 7, direction: "down", duration_ms: 350,
        expected_tree_sha256: "b".repeat(64), expected_visible_text_after: "Next section" }
    ] },
    "claude-tablet-batch-001", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(status.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(batch.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.ok(CLAUDE_MCP_OPERATIONS.has("claude.friday.ui.act"));
  assert.ok(!CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.friday.ui.act"));
  assert.equal(CLAUDE_MCP_ARGUMENT_CONTRACTS["claude.friday.ui.act"].required.length, 0);

  const invalidBatches = [
    [{ kind: "shell", command: "input tap 1 2" }],
    [{ kind: "open_url", url: "http://example.com", expected_visible_text_after: "Ready" }],
    [{ kind: "open_url", url: "https://aistudio.google.com/", expected_visible_text_after: "Ready" }],
    [{ kind: "tap", x: -1, y: 2, expected_tree_sha256: "a".repeat(64),
      expected_visible_text_after: "Ready" }],
    [{ kind: "tap", x: 1, y: 2, expected_tree_sha256: "bad",
      expected_visible_text_after: "Ready" }],
    [{ kind: "type", text: "secret", expected_tree_sha256: "a".repeat(64),
      expected_focused_input_length_after: 6, unexpected: true }],
    [{ kind: "tap_label", label: "", expected_visible_text_after: "Form" }],
    [{ kind: "type_focused", text: "hello", expected_focused_input_length_after: -1 }],
    [{ kind: "scroll", index: 7, direction: "diagonal", duration_ms: 350,
      expected_tree_sha256: "a".repeat(64), expected_visible_text_after: "Next section" }],
    [{ kind: "scroll", index: 80, direction: "down", duration_ms: 350,
      expected_tree_sha256: "a".repeat(64), expected_visible_text_after: "Next section" }],
    Array.from({ length: 13 }, () => ({ kind: "snapshot" })),
    [{ kind: "screenshot" }, { kind: "screenshot" }]
  ];
  for (const steps of invalidBatches) {
    assert.throws(() => buildEngineeringCommand(
      "claude.friday.ui.act", { action: "remote_tablet_batch", steps },
      "claude-tablet-invalid-01", revision, 1_800_000_000_000, "CLAUDE"
    ), /arguments_invalid/);
  }
  assert.throws(() => buildEngineeringCommand(
    "claude.friday.ui.act", { action: "remote_tablet_status", expected_package: "ai.friday.assistant" },
    "claude-tablet-status-invalid", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude repository REST gateway exposes reads and only allowlisted POST mutations", () => {
  const read = buildEngineeringCommand(
    "claude.github.api",
    { method: "GET", endpoint: "contents/README.md", query: { ref: "main" }, repository: "mhw77655-hue/Friday" },
    "claude-github-rest-read-0001", revision, 1_800_000_000_000, "CLAUDE"
  );
  const issue = buildEngineeringCommand(
    "claude.github.api",
    { method: "POST", endpoint: "issues", body: { title: "Audit", body: "Inspect a regression." } },
    "claude-github-rest-issue-0001", revision, 1_800_000_000_000, "CLAUDE"
  );
  const workflow = buildEngineeringCommand(
    "claude.github.api",
    { method: "POST", endpoint: "actions/workflows/build.yml/dispatches", body: { ref: "main" } },
    "claude-github-rest-workflow-0001", revision, 1_800_000_000_000, "CLAUDE"
  );

  assert.equal(read.actor, "CLAUDE");
  assert.equal(read.arguments.endpoint, "contents/README.md");
  assert.equal(issue.arguments.endpoint, "issues");
  assert.equal(workflow.arguments.endpoint, "actions/workflows/build.yml/dispatches");
  assert.ok(CLAUDE_MCP_OPERATIONS.has("claude.github.api"));
  assert.ok(!CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.api"));

  assert.throws(() => buildEngineeringCommand(
    "claude.github.api", { method: "POST", endpoint: "dispatches", body: { event_type: "x" } },
    "claude-github-rest-dispatch-denied", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.api", { method: "POST", endpoint: "pulls/42/merge", body: {} },
    "claude-github-rest-merge-denied", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.api", { method: "PUT", endpoint: "contents/README.md", body: {} },
    "claude-github-rest-put-denied", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.api", { method: "GET", endpoint: "contents/../README.md" },
    "claude-github-rest-traversal-denied", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude endpoint emits an actor-bound v6 command identity without changing the ChatGPT command contract", () => {
  const command = buildEngineeringCommand(
    "claude.github.read_file",
    { path: "CLAUDE.md", ref: "main" },
    "claude-github-read-0001",
    revision,
    1_800_000_000_000,
    "CLAUDE"
  );
  const identityPayload = '{"operation":"claude.github.read_file","actor":"CLAUDE","arguments":{"path":"CLAUDE.md","ref":"main"},"manifest_hash":' +
    JSON.stringify(CLAUDE_MCP_MANIFEST_HASH) +
    ',"source_revision":' + JSON.stringify(revision) +
    ',"idempotency_key":"claude-github-read-0001"}';
  const chatgptCommand = buildEngineeringCommand(
    "models.status", {}, "claude-github-read-0001", revision, 1_800_000_000_000
  );
  assert.equal(command.actor, "CLAUDE");
  assert.notEqual(command.command_id, chatgptCommand.command_id);
  assert.equal(command.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(command.identity_sha256, createHash("sha256").update(identityPayload).digest("hex"));
  assert.equal(CLAUDE_MCP_MANIFEST_HASH, "5d24f0097ae34cf8ac68e9d9ae5cf4d6feb55bf0e8694a343accd3235c1abe25");
  assert.ok(CLAUDE_MCP_OPERATIONS.has("claude.friday.ui.act"));
  assert.ok(CLAUDE_MCP_OPERATIONS.has("claude.github.candidate.create"));
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.read_file"));
  assert.ok(Object.keys(CLAUDE_MCP_ARGUMENT_CONTRACTS).every(operation => CLAUDE_MCP_OPERATIONS.has(operation)));
  assert.throws(() => buildEngineeringCommand(
    "claude.github.read_file", { path: "CLAUDE.md" }, "claude-github-read-0002", revision
  ), /not_allowlisted/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.read_file", { path: "CLAUDE.md" }, "claude-github-read-0003", revision,
    1_800_000_000_000, "OTHER"
  ), /actor_invalid/);
});

test("Claude can request a merge but the phone must collect the owner approval", () => {
  const request = buildEngineeringCommand(
    "claude.github.pulls.merge.request", { number: 237, repository: "owner/sites" },
    "claude-github-merge-request-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(request.arguments.number, 237);
  assert.equal(request.arguments.repository, "owner/sites");
});

test("Claude cleanup tools accept only Claude-owned branch namespaces and PR numbers", () => {
  const branchDelete = buildEngineeringCommand(
    "claude.github.branches.delete", { branch: "friday/candidate/task-0001" },
    "claude-github-branch-delete-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const prClose = buildEngineeringCommand(
    "claude.github.pulls.close", { number: 237 },
    "claude-github-pr-close-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(branchDelete.arguments.branch, "friday/candidate/task-0001");
  assert.equal(prClose.arguments.number, 237);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.branches.delete", { branch: "main" },
    "claude-github-branch-delete-main-01", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude can copy approved repository files and save public HTTPS URLs by reference", () => {
  const copy = buildEngineeringCommand(
    "claude.github.candidate.copy_file",
    { source_repository: "owner/source", source_ref: "main", source_path: "assets/logo.png",
      path: "sites/demo/logo.png", task_id: "copy-task-01", title: "Copy logo",
      body: "Copy from approved source.", repository: "owner/sites" },
    "claude-github-copy-file-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const save = buildEngineeringCommand(
    "claude.github.candidate.save_url",
    { url: "https://cdn.example.com/logo.png", path: "sites/demo/logo.png",
      task_id: "url-task-01", title: "Save logo", body: "Fetch directly on phone." },
    "claude-github-save-url-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(copy.arguments.source_repository, "owner/source");
  assert.equal(copy.arguments.path, "sites/demo/logo.png");
  assert.equal(save.arguments.url, "https://cdn.example.com/logo.png");
  assert.throws(() => buildEngineeringCommand(
    "claude.github.candidate.save_url",
    { url: "https://cdn.example.com/logo.png?token=secret", path: "sites/demo/logo.png",
      task_id: "url-task-02", title: "Save logo", body: "Unsafe signed URL." },
    "claude-github-save-url-02", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.candidate.copy_file",
    { source_repository: "owner/source", source_ref: "main", source_path: ".env",
      path: "sites/demo/.env", task_id: "copy-task-02", title: "Copy secret",
      body: "Must reject secret paths." },
    "claude-github-copy-file-02", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude GitHub write operations allow safe branches issues PRs and candidate builds", () => {
  const branch = buildEngineeringCommand(
    "claude.github.branches.create", { branch: "claude/site-redesign", base_ref: "main" },
    "claude-github-branch-create-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const issue = buildEngineeringCommand(
    "claude.github.issues.create", { title: "Website audit", body: "Find and fix missing metadata." },
    "claude-github-issue-create-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const issueComment = buildEngineeringCommand(
    "claude.github.issues.comment", { number: 42, body: "Audit completed." },
    "claude-github-issue-comment-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const pr = buildEngineeringCommand(
    "claude.github.pulls.create",
    { title: "Site update", body: "Review this candidate.", head: "claude/site-redesign", base: "main" },
    "claude-github-pr-create-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const dispatch = buildEngineeringCommand(
    "claude.github.actions.dispatch_build", { ref: "claude/site-redesign" },
    "claude-github-build-dispatch-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const rerun = buildEngineeringCommand(
    "claude.github.actions.rerun", { run_id: 123456789 },
    "claude-github-rerun-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(branch.arguments.branch, "claude/site-redesign");
  assert.equal(issue.arguments.title, "Website audit");
  assert.equal(issueComment.arguments.number, 42);
  assert.equal(pr.arguments.head, "claude/site-redesign");
  assert.equal(dispatch.arguments.ref, "claude/site-redesign");
  assert.equal(rerun.arguments.run_id, 123456789);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.branches.create", { branch: "main", base_ref: "main" },
    "claude-github-branch-main-01", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude can launch only syntactically valid package targets through the phone-side approval gate", () => {
  const launch = buildEngineeringCommand(
    "claude.friday.ui.act",
    { action: "launch_app", expected_package: "com.android.chrome" },
    "claude-ui-launch-chrome-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(launch.arguments.expected_package, "com.android.chrome");
  assert.throws(() => buildEngineeringCommand(
    "claude.friday.ui.act",
    { action: "launch_app", expected_package: "../chrome" },
    "claude-ui-launch-invalid-01", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude Friday wrappers retain the existing typed operation argument validation", () => {
  const status = buildEngineeringCommand(
    "claude.friday.models.status", {},
    "claude-model-status-0001", revision, 1_800_000_000_000, "CLAUDE"
  );
  const localLoad = buildEngineeringCommand(
    "claude.friday.models.load_model",
    { provider_type: "LOCAL_GGUF", model_id: "123e4567-e89b-42d3-a456-426614174000" },
    "claude-model-load-0001", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(status.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(localLoad.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.throws(() => buildEngineeringCommand(
    "claude.friday.models.status", { include_imported: true },
    "claude-model-status-0002", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.friday.models.load_model",
    { provider_type: "LOCAL_GGUF", model_id: "/data/private.gguf" },
    "claude-model-load-0002", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});

test("Claude GitHub reads reject traversal and candidate writes remain bounded to safe paths", () => {
  const read = buildEngineeringCommand(
    "claude.github.read_file", { path: "docs/CLAUDE_COMPANION.md" },
    "claude-github-read-0004", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(read.actor, "CLAUDE");
  assert.throws(() => buildEngineeringCommand(
    "claude.github.read_file", { path: "../secrets.txt" },
    "claude-github-read-0005", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.read_file", { path: "mobile\\\\..\\\\secret.txt" },
    "claude-github-read-0006", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.candidate.create",
    {
      task_id: "claude-task-0001", title: "Candidate", body: "Review this.",
      changes: { ".github/workflows/build.yml": "name: unsafe" }
    },
    "claude-github-write-0001", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  const workflowCandidate = buildEngineeringCommand(
    "claude.github.candidate.create",
    {
      task_id: "claude-task-0002", title: "Candidate", body: "Review this.",
      allow_workflow_changes: true,
      changes: { ".github/workflows/build.yml": "name: workflow change" }
    },
    "claude-github-write-0002", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(workflowCandidate.actor, "CLAUDE");
  const rootCandidate = buildEngineeringCommand(
    "claude.github.candidate.create",
    {
      task_id: "claude-task-root-01", title: "Update root README", body: "Review this.",
      changes: { "README.md": "updated root documentation" }
    },
    "claude-github-write-root-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(rootCandidate.arguments.changes["README.md"], "updated root documentation");
  assert.throws(() => buildEngineeringCommand(
    "claude.github.candidate.create",
    {
      task_id: "claude-task-secret-01", title: "No secrets", body: "Review this.",
      changes: { ".env.production": "PRIVATE_KEY=" }
    },
    "claude-github-write-secret-01", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  const shareList = buildEngineeringCommand(
    "claude.github.share.list", { limit: 20, repository: "owner/sites" },
    "claude-github-share-list-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const shareCommit = buildEngineeringCommand(
    "claude.github.share.commit",
    { inbox_id: 7, path: "sites/demo/logo.png", task_id: "share-task-01",
      title: "Add owner-shared logo", body: "Owner shared this file.", repository: "owner/sites" },
    "claude-github-share-commit-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(shareList.arguments.limit, 20);
  assert.equal(shareCommit.arguments.inbox_id, 7);
  assert.equal(shareCommit.arguments.path, "sites/demo/logo.png");
  assert.throws(() => buildEngineeringCommand(
    "claude.github.share.commit",
    { inbox_id: 7, path: "../logo.png", task_id: "share-task-01",
      title: "Add logo", body: "Owner shared this file." },
    "claude-github-share-commit-02", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.github.candidate.create",
    {
      task_id: "claude-task-0003", title: "Candidate", body: "Review this.",
      changes: { "services/friday-live-control-v2/src/server.js": "x".repeat(40 * 1024) }
    },
    "claude-github-write-0003", revision, 1_800_000_000_000, "CLAUDE"
  ), /too_large|arguments_invalid/);
});

test("Claude can operate the local business ledger only through bounded, typed operations", () => {
  const snapshot = buildEngineeringCommand(
    "claude.business.snapshot", {}, "claude-business-snapshot-01",
    revision, 1_800_000_000_000, "CLAUDE"
  );
  const lead = buildEngineeringCommand(
    "claude.business.lead.create",
    { name: "Example workshop", phone: "+201001234567", notes: "Website prospect" },
    "claude-business-lead-create-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  const draft = buildEngineeringCommand(
    "claude.business.message.create_draft",
    { channel: "WHATSAPP", recipient: "+201001234567", body: "A reviewed draft only." },
    "claude-business-draft-create-01", revision, 1_800_000_000_000, "CLAUDE"
  );
  assert.equal(snapshot.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(lead.arguments.name, "Example workshop");
  assert.equal(draft.arguments.body, "A reviewed draft only.");
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.business.snapshot"));
  assert.ok(!CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.business.lead.create"));
  assert.ok(!CLAUDE_MCP_OPERATIONS.has("claude.business.payment.confirm"));
  assert.throws(() => buildEngineeringCommand(
    "claude.business.lead.create", { name: "x", admin: true },
    "claude-business-invalid-01", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.business.followup.schedule", { lead_id: -1, due_at_epoch_ms: 1 },
    "claude-business-invalid-02", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    "claude.business.site.create", { lead_id: 1, title: "x", url: "javascript:alert(1)" },
    "claude-business-invalid-03", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});


test("Claude can create a local business website draft without inventing a public URL", () => {
  const operation = "claude.business.site.create_draft";
  assert.ok(CLAUDE_MCP_OPERATIONS.has(operation));
  assert.equal(CLAUDE_MCP_MANIFEST_HASH, "5d24f0097ae34cf8ac68e9d9ae5cf4d6feb55bf0e8694a343accd3235c1abe25");
  assert.deepEqual(CLAUDE_MCP_ARGUMENT_CONTRACTS[operation].required, ["lead_id", "title"]);
  assert.deepEqual(CLAUDE_MCP_ARGUMENT_CONTRACTS[operation].optional, []);

  const command = buildEngineeringCommand(
    operation,
    { lead_id: 7, title: "Arabic-first workshop site" },
    "claude-business-draft-01",
    revision,
    1_800_000_000_000,
    "CLAUDE"
  );
  assert.equal(command.actor, "CLAUDE");
  assert.equal(command.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.deepEqual(command.arguments, { lead_id: 7, title: "Arabic-first workshop site" });

  assert.throws(() => buildEngineeringCommand(
    operation, { lead_id: 7 }, "claude-business-draft-02", revision,
    1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    operation, { lead_id: "7", title: "Draft" }, "claude-business-draft-03", revision,
    1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
  assert.throws(() => buildEngineeringCommand(
    operation, { lead_id: 7, title: "Draft", public_url: "https://fake.example" },
    "claude-business-draft-04", revision, 1_800_000_000_000, "CLAUDE"
  ), /arguments_invalid/);
});
