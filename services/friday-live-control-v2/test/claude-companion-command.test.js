import test from "node:test";
import assert from "node:assert/strict";
import {
  CLAUDE_COMPANION_MANIFEST_HASH,
  CLAUDE_COMPANION_OPERATIONS,
  CLAUDE_COMPANION_READ_ONLY_OPERATIONS,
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
  assert.equal(CLAUDE_COMPANION_MANIFEST_HASH, "938f2651a48bd70032783108f31581aac83b62e732a87a138766d47143906c57");
  assert.equal(CLAUDE_COMPANION_OPERATIONS.size, 20);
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
        ? { path: "Notes/test.md", content: "hello" } :
      operation === "claude.business.lead.create" ? { name: "Example lead" } :
      operation === "claude.business.site.create" ? { lead_id: 1, title: "Preview", url: "https://example.test" } :
      operation === "claude.business.message.create_draft" ? { channel: "WHATSAPP", recipient: "+201001234567", body: "Draft" } :
      operation === "claude.business.followup.schedule" ? { lead_id: 1, due_at_epoch_ms: 1 } :
      operation === "claude.business.payment.record_pending" ? { amount_minor: 100 } :
      operation === "claude.business.site_content.create_draft" ? { site_id: 1, inbox_item_id: 1 } : {};
    assert.equal(command(operation, args).manifest_hash, CLAUDE_COMPANION_MANIFEST_HASH);
  }
  for (const operation of ["claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
    "claude.obsidian.read", "claude.skills.list", "claude.skills.read",
    "claude.skills.bundle.list_files", "claude.skills.bundle.read_file",
    "claude.skills.bundle.export", "claude.business.snapshot"]) {
    assert.ok(CLAUDE_COMPANION_READ_ONLY_OPERATIONS.has(operation));
  }
  for (const operation of ["claude.obsidian.create", "claude.obsidian.update", "claude.skills.import",
    "claude.skills.bundle.import", "claude.business.lead.create", "claude.business.site.create",
    "claude.business.message.create_draft", "claude.business.followup.schedule",
    "claude.business.payment.record_pending", "claude.business.site_content.create_draft"]) {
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


test("Claude v5 GitHub inventory is paginated, read-only and covers all audit resources", () => {
  assert.match(CLAUDE_MCP_MANIFEST_HASH, /^[a-f0-9]{64}$/);
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.inventory"));
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.inventory"));
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.share.list"));
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.share.commit"));
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.share.list"));
  assert.equal(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.share.commit"), false);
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

test("Claude owner-reviewed patch dispatch mode is bounded and never read-only", () => {
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.candidate.create"));
  assert.ok(!CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.candidate.create"));
  const patch = Buffer.from("diff --git a/docs/a.md b/docs/a.md\\n").toString("base64");
  const args = {
    task_id: "patch-task-01", title: "Apply reviewed patch", body: "Owner-approved test patch",
    base_ref: "feature/work", target_branch: "claude-patch/test-patch",
    patch_base64: patch
  };
  assert.equal(claudeCommand("claude.github.candidate.create", args).manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(claudeCommand("claude.github.candidate.create", { ...args, base_ref: "main" }).manifest_hash,
    CLAUDE_MCP_MANIFEST_HASH);
  for (const invalid of [
    { ...args, base_ref: "../main" },
    { ...args, base_ref: "../main" },
    { ...args, target_branch: "feature/not-prefixed" },
    { ...args, patch_base64: "not-base64!" },
    { ...args, patch_base64: Buffer.alloc(32 * 1024 + 1, 1).toString("base64") },
    { ...args, allow_workflow_files: true },
    { ...args, extra: true },
    { ...args, changes: { "docs/a.md": "x" } }
  ]) {
    assert.throws(() => claudeCommand("claude.github.candidate.create", invalid), /arguments_invalid|too_large/);
  }
  assert.throws(() => claudeCommand("claude.github.candidate.create", {
    task_id: "patch-task-01", title: "x", body: "y", changes: {}
  }), /arguments_invalid/);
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

test("Claude generic GitHub API is repository-scoped, bounded and permission-aware", () => {
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.api"));
  assert.equal(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.api"), false);
  const read = { method: "GET", endpoint: "contents", query: { ref: "main", per_page: 20 } };
  assert.equal(claudeCommand("claude.github.api", read).operation, "claude.github.api");
  const write = { method: "POST", endpoint: "issues", body: { title: "test", body: "body" } };
  assert.equal(claudeCommand("claude.github.api", write).operation, "claude.github.api");
  for (const invalid of [
    { method: "GET", endpoint: "../user" },
    { method: "GET", endpoint: "/repos/other/repo/issues" },
    { method: "GET", endpoint: "issues?state=all" },
    { method: "GET", endpoint: "issues", query: { ["bad key"]: "x" } },
    { method: "GET", endpoint: "issues", body: { x: 1 } },
    { method: "POST", endpoint: "issues" },
    { method: "POST", endpoint: "issues", body: [], extra: true },
    { method: "TRACE", endpoint: "issues" },
    { method: "GET", endpoint: "%2e%2e/user" },
    { method: "GET", endpoint: "bad\\u0000path" }
  ]) {
    assert.throws(() => claudeCommand("claude.github.api", invalid), /arguments_invalid/);
  }
});
