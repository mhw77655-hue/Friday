import test from "node:test";
import assert from "node:assert/strict";
import {
  CLAUDE_COMPANION_MANIFEST_HASH,
  CLAUDE_COMPANION_OPERATIONS,
  CLAUDE_COMPANION_READ_ONLY_OPERATIONS,
  buildEngineeringCommand
} from "../src/engineering-command.js";

const revision = "166b3ecfb4609005446e7476cee5062d3adf7dac";
let counter = 0;
const command = (operation, args = {}) => buildEngineeringCommand(
  operation, args, "claude-mcp-test-" + (++counter).toString().padStart(4, "0"),
  revision, 1_800_000_000_000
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
  assert.throws(() => command("claude.skills.import", {
    repository_url: "https://github.com/owner/repo/tree/main"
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
