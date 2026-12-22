import test from "node:test";
import assert from "node:assert/strict";
import {
  CLAUDE_COMPANION_MANIFEST_HASH,
  CLAUDE_COMPANION_OPERATIONS,
  CLAUDE_COMPANION_READ_ONLY_OPERATIONS,
  CLAUDE_BUSINESS_OPERATIONS,
  CLAUDE_GITHUB_OPERATIONS,
  CLAUDE_MCP_MANIFEST_HASH,
  CLAUDE_MCP_READ_ONLY_OPERATIONS,
  buildEngineeringCommand
} from "../src/engineering-command.js";

const revision = "166b3ecfb4609005446e7476cee5062d3adf7dac";
let counter = 0;
const command = (operation, args = {}) => buildEngineeringCommand(
  operation, args, "claude-mcp-test-" + (++counter).toString().padStart(4, "0"),
  revision, 1_800_000_000_000
);
const claudeCommand = (operation, args = {}) => buildEngineeringCommand(
  operation, args, "claude-mcp-test-" + (++counter).toString().padStart(4, "0"),
  revision, 1_800_000_000_000, "CLAUDE"
);

test("Claude companion operations use the independently versioned v4 manifest", () => {
  assert.equal(CLAUDE_COMPANION_MANIFEST_HASH, "663441ad0c7635523dadcc41ec64404e8ee0c9fc3e73c3ea21f19e5c3ecef1c0");
  assert.equal(CLAUDE_COMPANION_OPERATIONS.size, 13);
  for (const operation of CLAUDE_COMPANION_OPERATIONS) {
    const args = operation === "claude.obsidian.read" ? { path: "Notes/test.md" } :
      operation === "claude.skills.read" ? { skill_id: "0123456789abcdef01234567" } :
      operation === "claude.skills.import" || operation === "claude.skills.bundle.import"
        ? { repository_url: "https://github.com/owner/repo" } :
      operation === "claude.skills.bundle.list_files" ? { bundle_id: "0123456789abcdef01234567" } :
      operation === "claude.skills.bundle.read_file"
        ? { bundle_id: "0123456789abcdef01234567", path: "scripts/check.py" } :
      operation === "claude.skills.bundle.export"
        ? { bundle_id: "0123456789abcdef01234567", cursor: 0 } :
      operation === "claude.obsidian.search" ? { query: "Friday" } :
      operation === "claude.obsidian.create" || operation === "claude.obsidian.update"
        ? { path: "Notes/test.md", content: "hello" } : {};
    assert.equal(command(operation, args).manifest_hash, CLAUDE_COMPANION_MANIFEST_HASH);
  }
  for (const operation of ["claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
    "claude.obsidian.read", "claude.skills.list", "claude.skills.read",
    "claude.skills.bundle.list_files", "claude.skills.bundle.read_file",
    "claude.skills.bundle.export"]) {
    assert.ok(CLAUDE_COMPANION_READ_ONLY_OPERATIONS.has(operation));
  }
  for (const operation of ["claude.obsidian.create", "claude.obsidian.update", "claude.skills.import",
    "claude.skills.bundle.import"]) {
    assert.ok(!CLAUDE_COMPANION_READ_ONLY_OPERATIONS.has(operation));
  }
});

test("rejects vault traversal, hidden metadata, wrong file types and unexpected arguments", () => {
  assert.throws(() => command("claude.obsidian.read", { path: "../secret.md" }), /arguments_invalid/);
  assert.throws(() => command("claude.obsidian.read", { path: ".obsidian/workspace.md" }), /arguments_invalid/);
  assert.throws(() => command("claude.obsidian.read", { path: "Notes/image.png" }), /arguments_invalid/);
  assert.throws(() => command("claude.obsidian.list", { path: "Notes", shell: true }), /arguments_invalid/);
  assert.throws(() => command("claude.obsidian.search", { query: "" }), /arguments_invalid/);
  assert.throws(() => command("claude.obsidian.list", { limit: 99 }), /arguments_invalid/);
});

test("rejects oversized note writes and unsafe GitHub import URLs", () => {
  assert.throws(() => command("claude.obsidian.create", {
    path: "Notes/large.md", content: "x".repeat(16 * 1024 + 1)
  }), /arguments_invalid/);
  assert.throws(() => command("claude.skills.import", {
    repository_url: "https://github.com.evil.test/owner/repo"
  }), /arguments_invalid/);
});

test("accepts repository, folder and single-file GitHub skill URLs", () => {
  for (const repository_url of [
    "https://github.com/owner/repo",
    "https://github.com/owner/repo/",
    "https://github.com/owner/repo/tree/main",
    "https://github.com/anthropics/skills/tree/main/skills/pdf",
    "https://github.com/anthropics/skills/tree/main/skills/pdf/",
    "https://github.com/anthropics/skills/blob/main/skills/pdf/SKILL.md",
    "https://github.com/owner/repo/blob/main/SKILL.md"
  ]) {
    assert.equal(command("claude.skills.import", { repository_url }).manifest_hash,
      CLAUDE_COMPANION_MANIFEST_HASH, repository_url);
  }
});

test("Claude full skill bundles expose bounded typed list/read/export operations", () => {
  const id = "0123456789abcdef01234567";
  assert.equal(command("claude.skills.bundle.import", {
    repository_url: "https://github.com/anthropics/skills/tree/main/skills/pdf"
  }).manifest_hash, CLAUDE_COMPANION_MANIFEST_HASH);
  assert.equal(command("claude.skills.bundle.list_files", { bundle_id: id }).manifest_hash,
    CLAUDE_COMPANION_MANIFEST_HASH);
  assert.equal(command("claude.skills.bundle.read_file", {
    bundle_id: id, path: "references/guide.md"
  }).manifest_hash, CLAUDE_COMPANION_MANIFEST_HASH);
  assert.equal(command("claude.skills.bundle.export", { bundle_id: id, cursor: 0 }).manifest_hash,
    CLAUDE_COMPANION_MANIFEST_HASH);
  for (const invalid of [
    ["claude.skills.bundle.import", { repository_url: "https://github.com/owner/repo/blob/main/SKILL.md" }],
    ["claude.skills.bundle.list_files", { bundle_id: "../bad" }],
    ["claude.skills.bundle.read_file", { bundle_id: id, path: "../outside.md" }],
    ["claude.skills.bundle.read_file", { bundle_id: id, path: ".env" }],
    ["claude.skills.bundle.read_file", { bundle_id: id, path: "references/client-secret.txt" }],
    ["claude.skills.bundle.export", { bundle_id: id, cursor: -1 }],
    ["claude.skills.bundle.export", { bundle_id: id, cursor: 65 }]
  ]) {
    assert.throws(() => command(invalid[0], invalid[1]), /arguments_invalid/);
  }
});

test("rejects unsupported or unsafe GitHub skill URLs", () => {
  for (const repository_url of [
    "http://github.com/owner/repo",
    "https://raw.githubusercontent.com/owner/repo/main/SKILL.md",
    "https://github.com:8443/owner/repo",
    "https://user@github.com/owner/repo",
    "https://github.com/owner/repo?token=secret",
    "https://github.com/owner/repo/tree",
    "https://github.com/owner/repo/issues/1",
    "https://github.com/owner/repo/pull/2",
    "https://github.com/owner/repo/blob/main",
    "https://github.com/owner/repo/blob/main/README.md",
    "https://github.com/owner/repo/tree/main/%2e%2e/x",
    "https://github.com/owner/repo/tree/main/.github/skills",
    "https://github.com/owner/repo/tree/main/a%20b"
  ]) {
    assert.throws(() => command("claude.skills.import", { repository_url }),
      /arguments_invalid/, repository_url);
  }
});


test("Claude v6 MCP manifest includes the bounded business workspace tools", () => {
  assert.equal(CLAUDE_MCP_MANIFEST_HASH, "4cb026e06abff8907a8518feea0a25bb6d94a16437cc2b0f8fc22b17b1a5340d");
  assert.equal(CLAUDE_BUSINESS_OPERATIONS.size, 7);
  const valid = [
    ["claude.business.dashboard", { limit: 20 }],
    ["claude.business.leads.create", { name: "Customer", phone: "+201000000000" }],
    ["claude.business.leads.update", { lead_id: 1, name: "Customer", stage: "CONTACTED" }],
    ["claude.business.inbox.add_text", { text: "Customer asked for a quote" }],
    ["claude.business.messages.draft", { channel: "WHATSAPP", recipient: "+201000000000", body: "Hello" }],
    ["claude.business.followups.schedule", { lead_id: 1, due_at_epoch_ms: 1800000000000 }],
    ["claude.business.sites.content_draft", { site_id: 1, inbox_item_id: 2, caption: "New update" }]
  ];
  for (const [operation, args] of valid) {
    assert.equal(claudeCommand(operation, args).manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  }
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.business.dashboard"));
  for (const operation of CLAUDE_BUSINESS_OPERATIONS) {
    if (operation !== "claude.business.dashboard") assert.ok(!CLAUDE_MCP_READ_ONLY_OPERATIONS.has(operation));
  }
  for (const [operation, args] of [
    ["claude.business.leads.update", { lead_id: 0, name: "Customer", stage: "CONTACTED" }],
    ["claude.business.leads.update", { lead_id: 1, name: "Customer", stage: "INVENTED" }],
    ["claude.business.inbox.add_text", { text: "ok", unexpected: true }],
    ["claude.business.messages.draft", { channel: "WHATSAPP", recipient: "x", body: "" }],
    ["claude.business.followups.schedule", { lead_id: 1, due_at_epoch_ms: 0 }],
    ["claude.business.sites.content_draft", { site_id: 1 }],
    ["claude.business.dashboard", { limit: 100 }]
  ]) assert.throws(() => claudeCommand(operation, args), /arguments_invalid/);
});

test("Claude v6 GitHub inventory is paginated, read-only and covers all audit resources", () => {
  assert.equal(CLAUDE_MCP_MANIFEST_HASH, "4cb026e06abff8907a8518feea0a25bb6d94a16437cc2b0f8fc22b17b1a5340d");
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.inventory"));
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.inventory"));
  const args = { resource: "branches", page: 2, per_page: 20 };
  const result = claudeCommand("claude.github.inventory", args);
  assert.equal(result.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  for (const resource of [
    "branches", "issues", "pulls", "issue_comments", "pull_reviews",
    "pull_review_comments", "releases", "workflows", "workflow_runs",
    "artifacts", "run_artifacts", "pull_files", "pull_commits", "commit_comments", "commits"
  ]) {
    const resourceArgs = resource === "issue_comments" || resource === "pull_reviews" ||
      resource === "pull_review_comments" || resource === "pull_files" || resource === "pull_commits"
      ? { resource, number: 1 }
      : resource === "run_artifacts" ? { resource, run_id: 1 }
      : resource === "commit_comments" ? { resource, sha: "1".repeat(40) }
      : { resource };
    assert.equal(claudeCommand("claude.github.inventory", resourceArgs).manifest_hash,
      CLAUDE_MCP_MANIFEST_HASH, resource);
  }
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "../branches" }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "issue_comments" }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "branches", page: 0 }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "branches", per_page: 21 }), /arguments_invalid/);
});

test("Claude GitHub tree and file reads support bounded pagination and line ranges", () => {
  assert.equal(claudeCommand("claude.github.tree", { page: 2, limit: 80 }).manifest_hash,
    CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(claudeCommand("claude.github.read_file", {
    path: ".ralph/FRIDAY_DELIVERY_PLAN.md", start_line: 501, end_line: 900
  }).manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.throws(() => claudeCommand("claude.github.read_file", {
    path: ".ralph/FRIDAY_DELIVERY_PLAN.md", start_line: 501
  }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.read_file", {
    path: ".ralph/FRIDAY_DELIVERY_PLAN.md", start_line: 1, end_line: 501
  }), /arguments_invalid/);
});
