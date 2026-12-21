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
  assert.equal(CLAUDE_COMPANION_MANIFEST_HASH, "f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3");
  assert.equal(CLAUDE_COMPANION_OPERATIONS.size, 9);
  for (const operation of CLAUDE_COMPANION_OPERATIONS) {
    const args = operation === "claude.obsidian.read" ? { path: "Notes/test.md" } :
      operation === "claude.skills.read" ? { skill_id: "0123456789abcdef01234567" } :
      operation === "claude.skills.import" ? { repository_url: "https://github.com/owner/repo" } :
      operation === "claude.obsidian.search" ? { query: "Friday" } :
      operation === "claude.obsidian.create" || operation === "claude.obsidian.update"
        ? { path: "Notes/test.md", content: "hello" } : {};
    assert.equal(command(operation, args).manifest_hash, CLAUDE_COMPANION_MANIFEST_HASH);
  }
  for (const operation of ["claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
    "claude.obsidian.read", "claude.skills.list", "claude.skills.read"]) {
    assert.ok(CLAUDE_COMPANION_READ_ONLY_OPERATIONS.has(operation));
  }
  for (const operation of ["claude.obsidian.create", "claude.obsidian.update", "claude.skills.import"]) {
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
  assert.equal(CLAUDE_MCP_MANIFEST_HASH, "1236ce6699a3ced122ea1e3fcd400359a63602dde105abc3aa3b6956a4b8baca");
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.inventory"));
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.inventory"));
  assert.ok(CLAUDE_GITHUB_OPERATIONS.has("claude.github.actions.artifact_read"));
  assert.ok(CLAUDE_MCP_READ_ONLY_OPERATIONS.has("claude.github.actions.artifact_read"));
  assert.equal(claudeCommand("claude.github.actions.artifact_read", {
    artifact_id: 900, page: 1, per_page: 20
  }).manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.equal(claudeCommand("claude.github.actions.artifact_read", {
    artifact_id: 900, path: "summary.txt", start_line: 1, end_line: 200
  }).manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.throws(() => claudeCommand("claude.github.actions.artifact_read", {
    artifact_id: 900, path: "../secrets.txt"
  }), /arguments_invalid/);
  const args = { resource: "branches", page: 2, per_page: 20 };
  const result = claudeCommand("claude.github.inventory", args);
  assert.equal(result.manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  for (const resource of [
    "branches", "issues", "pulls", "issue_comments", "pull_reviews",
    "pull_review_comments", "releases", "workflows", "workflow_runs",
    "artifacts", "run_artifacts", "pull_files", "pull_commits", "commit_comments", "commits",
    "run_jobs", "job_steps"
  ]) {
    const resourceArgs = resource === "issue_comments" || resource === "pull_reviews" ||
      resource === "pull_review_comments" || resource === "pull_files" || resource === "pull_commits"
      ? { resource, number: 1 }
      : resource === "run_artifacts" || resource === "run_jobs" ? { resource, run_id: 1 }
      : resource === "job_steps" ? { resource, job_id: 1 }
      : resource === "commit_comments" ? { resource, sha: "1".repeat(40) }
      : { resource };
    assert.equal(claudeCommand("claude.github.inventory", resourceArgs).manifest_hash,
      CLAUDE_MCP_MANIFEST_HASH, resource);
  }
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "../branches" }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "issue_comments" }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "branches", page: 0 }), /arguments_invalid/);
  assert.throws(() => claudeCommand("claude.github.inventory", { resource: "branches", per_page: 21 }), /arguments_invalid/);
  assert.equal(claudeCommand("claude.github.actions.logs", {
    job_id: 1, start_line: 1, end_line: 500
  }).manifest_hash, CLAUDE_MCP_MANIFEST_HASH);
  assert.throws(() => claudeCommand("claude.github.actions.logs", {
    job_id: 1, start_line: 500, end_line: 1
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
