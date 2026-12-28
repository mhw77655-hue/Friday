import { createHash } from "node:crypto";

export const LEGACY_ENGINEERING_MANIFEST_HASH = "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5";

const ENGINEERING_V3_OPERATIONS = new Set([
  "memory.query", "memory.history", "memory.add_fact", "tasks.list", "models.status",
  "models.set_active_provider", "models.load_model", "models.unload_model", "models.refresh_health",
  "runtime.status", "diagnostics.status", "diagnostics.process_exits", "diagnostics.failures",
  "events.observe", "ui.snapshot", "ui.act", "system.graph", "runtime.refresh_inventory",
  "objectives.status", "builder.status", "builder.kick", "device.packages.scan", "device.packages.page"
]);
const ENGINEERING_V3_READ_ONLY_OPERATIONS = new Set([
  "tasks.list", "models.status", "runtime.status", "diagnostics.status",
  "diagnostics.failures", "diagnostics.process_exits", "events.observe",
  "objectives.status", "builder.status", "system.graph"
]);
const SHARED_VAULT_OPERATIONS = new Set([
  "vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update"
]);
const SHARED_VAULT_READ_ONLY_OPERATIONS = new Set([
  "vault.status", "vault.list", "vault.search", "vault.read"
]);
export const SHARED_VAULT_ARGUMENT_CONTRACTS = Object.freeze({
  "vault.status": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "vault.list": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["path", "limit"]),
    limits: Object.freeze({ path: 500, limit: Object.freeze([1, 50]) })
  }),
  "vault.search": Object.freeze({
    required: Object.freeze(["query"]), optional: Object.freeze(["path", "limit"]),
    limits: Object.freeze({ query: 120, path: 500, limit: Object.freeze([1, 20]) })
  }),
  "vault.read": Object.freeze({
    required: Object.freeze(["path"]), optional: Object.freeze([]),
    limits: Object.freeze({ path: 500 })
  }),
  "vault.create": Object.freeze({
    required: Object.freeze(["path", "content"]), optional: Object.freeze([]),
    limits: Object.freeze({ path: 500, content: 16384 })
  }),
  "vault.update": Object.freeze({
    required: Object.freeze(["path", "content"]), optional: Object.freeze([]),
    limits: Object.freeze({ path: 500, content: 16384 })
  })
});

export const CLAUDE_COMPANION_OPERATIONS = new Set([
  "claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
  "claude.obsidian.read", "claude.obsidian.create", "claude.obsidian.update",
  "claude.skills.list", "claude.skills.read", "claude.skills.import",
  "claude.skills.bundle.import", "claude.skills.bundle.list_files",
  "claude.skills.bundle.read_file", "claude.skills.bundle.export",
  "claude.business.snapshot", "claude.business.lead.create", "claude.business.site.create",
  "claude.business.message.create_draft", "claude.business.followup.schedule",
  "claude.business.payment.record_pending", "claude.business.site_content.create_draft"
]);
export const CLAUDE_COMPANION_READ_ONLY_OPERATIONS = new Set([
  "claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
  "claude.obsidian.read", "claude.skills.list", "claude.skills.read",
  "claude.skills.bundle.list_files", "claude.skills.bundle.read_file",
  "claude.skills.bundle.export", "claude.business.snapshot"
]);
const CLAUDE_MCP_BUSINESS_OPERATIONS = new Set([
  "claude.business.site.create_draft",
  "claude.business.site_file.write", "claude.business.site_file.list",
  "claude.business.site_file.read", "claude.business.site_file.attach_inbox_media",
  "claude.business.site_file.delete", "claude.business.site.preview",
  "claude.business.site.export"
]);
export const ENGINEERING_OPERATIONS = new Set([
  ...ENGINEERING_V3_OPERATIONS, ...CLAUDE_COMPANION_OPERATIONS
]);
// ChatGPT receives only the provider-neutral engineering surface. Claude's
// companion operations remain isolated behind the Claude MCP actor and its
// separate owner-grant store.
export const ANTIGRAVITY_MCP_OPERATIONS = new Set(SHARED_VAULT_OPERATIONS);
export const GEMINI_MCP_OPERATIONS = new Set(SHARED_VAULT_OPERATIONS);

export const CHATGPT_ENGINEERING_OPERATIONS = new Set([
  ...ENGINEERING_V3_OPERATIONS, ...SHARED_VAULT_OPERATIONS
]);
export const CHATGPT_ENGINEERING_READ_ONLY_OPERATIONS = new Set([
  ...ENGINEERING_V3_READ_ONLY_OPERATIONS, ...SHARED_VAULT_READ_ONLY_OPERATIONS
]);

export const ENGINEERING_READ_ONLY_OPERATIONS = new Set([
  ...ENGINEERING_V3_READ_ONLY_OPERATIONS, ...CLAUDE_COMPANION_READ_ONLY_OPERATIONS
]);

export const ENGINEERING_ARGUMENT_CONTRACTS = Object.freeze({
  "models.status": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "models.load_model": Object.freeze({
    required: Object.freeze(["provider_type", "model_id"]),
    optional: Object.freeze([]),
    local_gguf_model_id: Object.freeze({
      catalog_ids: Object.freeze(["qwen3-0.6b", "qwen3.5-2b-uncensored"]),
      imported_id_format: "uuid"
    })
  }),
  "models.refresh_health": Object.freeze({
    required: Object.freeze([]),
    optional: Object.freeze(["self_test"])
  }),
  "device.packages.scan": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "device.packages.page": Object.freeze({ required: Object.freeze(["offset", "limit"]), optional: Object.freeze([]) })
});

export const CLAUDE_COMPANION_ARGUMENT_CONTRACTS = Object.freeze({
  "claude.obsidian.status": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "claude.obsidian.list": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["path", "limit"]),
    limits: Object.freeze({ path: 500, limit: Object.freeze([1, 50]) })
  }),
  "claude.obsidian.search": Object.freeze({
    required: Object.freeze(["query"]), optional: Object.freeze(["path", "limit"]),
    limits: Object.freeze({ query: 120, path: 500, limit: Object.freeze([1, 20]) })
  }),
  "claude.obsidian.read": Object.freeze({
    required: Object.freeze(["path"]), optional: Object.freeze([]),
    limits: Object.freeze({ path: 500 })
  }),
  "claude.obsidian.create": Object.freeze({
    required: Object.freeze(["path", "content"]), optional: Object.freeze([]),
    limits: Object.freeze({ path: 500, content: 16384 })
  }),
  "claude.obsidian.update": Object.freeze({
    required: Object.freeze(["path", "content"]), optional: Object.freeze([]),
    limits: Object.freeze({ path: 500, content: 16384 })
  }),
  "claude.skills.list": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "claude.skills.read": Object.freeze({
    required: Object.freeze(["skill_id"]), optional: Object.freeze([]),
    limits: Object.freeze({ skill_id: 24 })
  }),
  "claude.skills.import": Object.freeze({
    required: Object.freeze(["repository_url"]), optional: Object.freeze([]),
    limits: Object.freeze({ repository_url: 500 })
  }),
  "claude.skills.bundle.import": Object.freeze({
    required: Object.freeze(["repository_url"]), optional: Object.freeze([]),
    limits: Object.freeze({ repository_url: 500 })
  }),
  "claude.skills.bundle.list_files": Object.freeze({
    required: Object.freeze(["bundle_id"]), optional: Object.freeze([]),
    limits: Object.freeze({ bundle_id: 24 })
  }),
  "claude.skills.bundle.read_file": Object.freeze({
    required: Object.freeze(["bundle_id", "path"]), optional: Object.freeze([]),
    limits: Object.freeze({ bundle_id: 24, path: 400 })
  }),
  "claude.skills.bundle.export": Object.freeze({
    required: Object.freeze(["bundle_id"]), optional: Object.freeze(["cursor"]),
    limits: Object.freeze({ bundle_id: 24, cursor: Object.freeze([0, 64]) })
  }),
  "claude.business.snapshot": Object.freeze({ required: Object.freeze([]), optional: Object.freeze([]) }),
  "claude.business.lead.create": Object.freeze({
    required: Object.freeze(["name"]), optional: Object.freeze(["phone", "email", "notes"]),
    limits: Object.freeze({ name: 160, phone: 64, email: 254, notes: 8000 })
  }),
  "claude.business.site.create": Object.freeze({
    required: Object.freeze(["lead_id", "title", "url"]), optional: Object.freeze(["platform"]),
    limits: Object.freeze({ lead_id: Number.MAX_SAFE_INTEGER, title: 120, url: 2048, platform: 20 })
  }),
  "claude.business.message.create_draft": Object.freeze({
    required: Object.freeze(["channel", "recipient", "body"]), optional: Object.freeze(["lead_id"]),
    limits: Object.freeze({ channel: 24, recipient: 254, body: 16384, lead_id: Number.MAX_SAFE_INTEGER })
  }),
  "claude.business.followup.schedule": Object.freeze({
    required: Object.freeze(["lead_id", "due_at_epoch_ms"]), optional: Object.freeze(["note"]),
    limits: Object.freeze({ lead_id: Number.MAX_SAFE_INTEGER, due_at_epoch_ms: Number.MAX_SAFE_INTEGER, note: 1000 })
  }),
  "claude.business.payment.record_pending": Object.freeze({
    required: Object.freeze(["amount_minor"]), optional: Object.freeze(["lead_id", "currency", "provider", "reference", "source_inbox_id", "notes"]),
    limits: Object.freeze({ amount_minor: Number.MAX_SAFE_INTEGER, lead_id: Number.MAX_SAFE_INTEGER, currency: 3, provider: 100, reference: 160, source_inbox_id: Number.MAX_SAFE_INTEGER, notes: 2000 })
  }),
  "claude.business.site_content.create_draft": Object.freeze({
    required: Object.freeze(["site_id", "inbox_item_id"]), optional: Object.freeze(["caption"]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER, inbox_item_id: Number.MAX_SAFE_INTEGER, caption: 2000 })
  })
});
export const ENGINEERING_ARGUMENT_CONTRACTS_V4 = Object.freeze({
  ...ENGINEERING_ARGUMENT_CONTRACTS, ...CLAUDE_COMPANION_ARGUMENT_CONTRACTS
});

export const CLAUDE_FRIDAY_OPERATION_MAP = Object.freeze({
  "claude.friday.tasks.list": "tasks.list",
  "claude.friday.models.status": "models.status",
  "claude.friday.models.set_active_provider": "models.set_active_provider",
  "claude.friday.models.load_model": "models.load_model",
  "claude.friday.models.unload_model": "models.unload_model",
  "claude.friday.models.refresh_health": "models.refresh_health",
  "claude.friday.runtime.status": "runtime.status",
  "claude.friday.diagnostics.status": "diagnostics.status",
  "claude.friday.diagnostics.failures": "diagnostics.failures",
  "claude.friday.diagnostics.process_exits": "diagnostics.process_exits",
  "claude.friday.events.observe": "events.observe",
  "claude.friday.memory.query": "memory.query",
  "claude.friday.memory.history": "memory.history",
  "claude.friday.memory.add_fact": "memory.add_fact",
  "claude.friday.ui.snapshot": "ui.snapshot",
  "claude.friday.ui.act": "ui.act",
  "claude.friday.device.packages.scan": "device.packages.scan",
  "claude.friday.device.packages.page": "device.packages.page",
  "claude.friday.system.graph": "system.graph",
  "claude.friday.objectives.status": "objectives.status",
  "claude.friday.builder.status": "builder.status",
  "claude.friday.builder.kick": "builder.kick",
  "claude.friday.runtime.refresh_inventory": "runtime.refresh_inventory"
});
export const CLAUDE_FRIDAY_OPERATIONS = new Set(Object.keys(CLAUDE_FRIDAY_OPERATION_MAP));

export const CLAUDE_GITHUB_OPERATIONS = new Set([
  "claude.github.status", "claude.github.tree", "claude.github.read_file",
  "claude.github.read_commit", "claude.github.inventory", "claude.github.api",
  "claude.github.issues.list", "claude.github.issues.read",
  "claude.github.issues.create", "claude.github.issues.comment",
  "claude.github.pulls.list", "claude.github.pulls.read", "claude.github.pulls.create",
  "claude.github.pulls.comment", "claude.github.pulls.close", "claude.github.pulls.merge.request",
  "claude.github.actions.runs", "claude.github.actions.rerun",
  "claude.github.actions.dispatch_build", "claude.github.actions.jobs", "claude.github.actions.logs",
  "claude.github.branches.create", "claude.github.branches.delete", "claude.github.share.list", "claude.github.share.commit",
  "claude.github.candidate.copy_file", "claude.github.candidate.save_url",
  "claude.github.candidate.create"
]);

export const CLAUDE_MCP_OPERATIONS = new Set([
  ...CLAUDE_COMPANION_OPERATIONS, ...CLAUDE_MCP_BUSINESS_OPERATIONS,
  ...CLAUDE_FRIDAY_OPERATIONS, ...CLAUDE_GITHUB_OPERATIONS
]);
export const CLAUDE_MCP_READ_ONLY_OPERATIONS = new Set([
  ...CLAUDE_COMPANION_READ_ONLY_OPERATIONS,
  "claude.business.site_file.list", "claude.business.site_file.read",
  "claude.business.site.preview", "claude.business.site.export",
  "claude.friday.tasks.list", "claude.friday.models.status", "claude.friday.runtime.status",
  "claude.friday.diagnostics.status", "claude.friday.diagnostics.failures",
  "claude.friday.diagnostics.process_exits",
  "claude.friday.events.observe", "claude.friday.memory.query", "claude.friday.memory.history",
  "claude.friday.ui.snapshot", "claude.friday.device.packages.scan",
  "claude.friday.device.packages.page", "claude.friday.system.graph",
  "claude.friday.objectives.status", "claude.friday.builder.status",
  "claude.github.status", "claude.github.tree", "claude.github.read_file",
  "claude.github.read_commit", "claude.github.inventory",
  "claude.github.issues.list", "claude.github.issues.read",
  "claude.github.pulls.list", "claude.github.pulls.read", "claude.github.actions.runs",
  "claude.github.actions.jobs", "claude.github.actions.logs", "claude.github.share.list"
]);

const CLAUDE_FRIDAY_ARGUMENT_CONTRACTS = Object.freeze(Object.fromEntries(
  Object.entries(CLAUDE_FRIDAY_OPERATION_MAP).map(([operation, mapped]) => [
    operation,
    operation === "claude.friday.remote_tablet.batch"
      ? Object.freeze({ required: Object.freeze(["steps"]), optional: Object.freeze([]),
          limits: Object.freeze({ steps: Object.freeze([1, 12]), text_chars: 24_000 }) })
      : ENGINEERING_ARGUMENT_CONTRACTS[mapped] || Object.freeze({
          required: Object.freeze([]), optional: Object.freeze([])
        })
  ])
));
const CLAUDE_GITHUB_ARGUMENT_CONTRACTS = Object.freeze({
  "claude.github.api": Object.freeze({
    required: Object.freeze(["method", "endpoint"]),
    optional: Object.freeze(["repository", "query", "body"]),
    limits: Object.freeze({ repository: 202, method: 4, endpoint: 512, query: 20, body_bytes: 128 * 1024 })
  }),
  "claude.github.status": Object.freeze({ required: Object.freeze([]), optional: Object.freeze(["repository", ]) }),
  "claude.github.tree": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["repository", "ref", "path", "limit", "page"]),
    limits: Object.freeze({ ref: 120, path: 500, limit: Object.freeze([1, 80]), page: Object.freeze([1, 10000]) })
  }),
  "claude.github.read_file": Object.freeze({
    required: Object.freeze(["path"]), optional: Object.freeze(["repository", "ref", "start_line", "end_line"]),
    limits: Object.freeze({ path: 500, ref: 120, start_line: Object.freeze([1, 1000000]), end_line: Object.freeze([1, 1000000]), line_range: 120, max_response_chars: 12288 })
  }),
  "claude.github.inventory": Object.freeze({
    required: Object.freeze(["resource"]),
    optional: Object.freeze(["repository", "page", "per_page", "number", "run_id", "state", "head_sha", "status", "sha"]),
    limits: Object.freeze({
      resource: 32, page: Object.freeze([1, 10000]), per_page: Object.freeze([1, 20]),
      number: 2000000, run_id: Number.MAX_SAFE_INTEGER, state: 10,
      head_sha: 40, status: 20, sha: 40
    })
  }),
  "claude.github.read_commit": Object.freeze({
    required: Object.freeze(["sha"]), optional: Object.freeze(["repository", ]), limits: Object.freeze({ sha: 40 })
  }),
  "claude.github.issues.list": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["repository", "state", "limit"]),
    limits: Object.freeze({ state: 10, limit: Object.freeze([1, 20]) })
  }),
  "claude.github.issues.read": Object.freeze({
    required: Object.freeze(["number"]), optional: Object.freeze(["repository", ]), limits: Object.freeze({ number: 2000000 })
  }),
  "claude.github.pulls.list": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["repository", "state", "limit"]),
    limits: Object.freeze({ state: 10, limit: Object.freeze([1, 30]) })
  }),
  "claude.github.pulls.read": Object.freeze({
    required: Object.freeze(["number"]), optional: Object.freeze(["repository", ]), limits: Object.freeze({ number: 2000000 })
  }),
  "claude.github.actions.runs": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["repository", "head_sha", "status", "limit"]),
    limits: Object.freeze({ head_sha: 40, status: 20, limit: Object.freeze([1, 20]) })
  }),
  "claude.github.actions.jobs": Object.freeze({
    required: Object.freeze(["run_id"]), optional: Object.freeze(["repository", ]), limits: Object.freeze({ run_id: 9007199254740991 })
  }),
  "claude.github.actions.logs": Object.freeze({
    required: Object.freeze(["job_id"]), optional: Object.freeze(["repository", ]), limits: Object.freeze({ job_id: 9007199254740991 })
  }),
  "claude.github.branches.delete": Object.freeze({
    required: Object.freeze(["branch"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, branch: 120 })
  }),
  "claude.github.pulls.merge.request": Object.freeze({
    required: Object.freeze(["number"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, number: 2000000 })
  }),
  "claude.github.pulls.close": Object.freeze({
    required: Object.freeze(["number"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, number: 2000000 })
  }),
  "claude.github.candidate.copy_file": Object.freeze({
    required: Object.freeze(["source_repository", "source_path", "path", "task_id", "title", "body"]),
    optional: Object.freeze(["repository", "source_ref", "base_branch", "allow_workflow_changes"]),
    limits: Object.freeze({ repository: 202, source_repository: 202, source_ref: 120,
      source_path: 500, path: 500, task_id: 80, title: 180, body: 8000, base_branch: 120 })
  }),
  "claude.github.candidate.save_url": Object.freeze({
    required: Object.freeze(["url", "path", "task_id", "title", "body"]),
    optional: Object.freeze(["repository", "base_branch", "allow_workflow_changes"]),
    limits: Object.freeze({ repository: 202, url: 2048, path: 500, task_id: 80,
      title: 180, body: 8000, base_branch: 120 })
  }),
  "claude.github.branches.create": Object.freeze({
    required: Object.freeze(["branch"]), optional: Object.freeze(["repository", "base_ref"]),
    limits: Object.freeze({ repository: 202, branch: 120, base_ref: 120 })
  }),
  "claude.github.issues.create": Object.freeze({
    required: Object.freeze(["title", "body"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, title: 180, body: 20000 })
  }),
  "claude.github.issues.comment": Object.freeze({
    required: Object.freeze(["number", "body"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, number: 2000000, body: 8000 })
  }),
  "claude.github.pulls.create": Object.freeze({
    required: Object.freeze(["title", "body", "head"]), optional: Object.freeze(["repository", "base"]),
    limits: Object.freeze({ repository: 202, title: 180, body: 20000, head: 120, base: 120 })
  }),
  "claude.github.pulls.comment": Object.freeze({
    required: Object.freeze(["number", "body"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, number: 2000000, body: 8000 })
  }),
  "claude.github.actions.rerun": Object.freeze({
    required: Object.freeze(["run_id"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, run_id: Number.MAX_SAFE_INTEGER })
  }),
  "claude.github.actions.dispatch_build": Object.freeze({
    required: Object.freeze(["ref"]), optional: Object.freeze(["repository"]),
    limits: Object.freeze({ repository: 202, ref: 120 })
  }),
  "claude.github.share.list": Object.freeze({
    required: Object.freeze([]), optional: Object.freeze(["repository", "limit"]),
    limits: Object.freeze({ repository: 202, limit: Object.freeze([1, 100]) })
  }),
  "claude.github.share.commit": Object.freeze({
    required: Object.freeze(["inbox_id", "path", "task_id", "title", "body"]),
    optional: Object.freeze(["repository", "base_branch", "allow_workflow_changes"]),
    limits: Object.freeze({ repository: 202, inbox_id: Number.MAX_SAFE_INTEGER,
      path: 500, task_id: 80, title: 180, body: 8000, base_branch: 120 })
  }),
  "claude.github.candidate.create": Object.freeze({
    required: Object.freeze(["task_id", "title", "body"]),
    optional: Object.freeze(["repository", "base_branch", "allow_workflow_changes", "changes", "edits",
      "base_ref", "target_branch", "patch_base64"]),
    limits: Object.freeze({
      task_id: 80, title: 160, body: 8000, base_branch: 120, base_ref: 120,
      target_branch: 64, patch_base64: 44 * 1024,
      files: 100, file_content: 1024 * 1024, total_bytes: 5 * 1024 * 1024,
      edit_instruction_bytes: 24 * 1024
    })
  })
});
const CLAUDE_MCP_BUSINESS_ARGUMENT_CONTRACTS = Object.freeze({
  "claude.business.site.create_draft": Object.freeze({
    required: Object.freeze(["lead_id", "title"]), optional: Object.freeze([]),
    limits: Object.freeze({ lead_id: Number.MAX_SAFE_INTEGER, title: 120 })
  }),
  "claude.business.site_file.write": Object.freeze({
    required: Object.freeze(["site_id", "path", "mime_type", "content"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER, path: 180, mime_type: 64, content: 16384 })
  }),
  "claude.business.site_file.list": Object.freeze({
    required: Object.freeze(["site_id"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER })
  }),
  "claude.business.site_file.read": Object.freeze({
    required: Object.freeze(["site_id", "path"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER, path: 180 })
  }),
  "claude.business.site_file.attach_inbox_media": Object.freeze({
    required: Object.freeze(["site_id", "inbox_item_id", "path"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER, inbox_item_id: Number.MAX_SAFE_INTEGER, path: 180 })
  }),
  "claude.business.site_file.delete": Object.freeze({
    required: Object.freeze(["site_id", "path"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER, path: 180 })
  }),
  "claude.business.site.preview": Object.freeze({
    required: Object.freeze(["site_id"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER })
  }),
  "claude.business.site.export": Object.freeze({
    required: Object.freeze(["site_id"]), optional: Object.freeze([]),
    limits: Object.freeze({ site_id: Number.MAX_SAFE_INTEGER })
  })
});
export const CLAUDE_MCP_ARGUMENT_CONTRACTS = Object.freeze({
  ...CLAUDE_COMPANION_ARGUMENT_CONTRACTS,
  ...CLAUDE_MCP_BUSINESS_ARGUMENT_CONTRACTS,
  ...CLAUDE_FRIDAY_ARGUMENT_CONTRACTS,
  ...CLAUDE_GITHUB_ARGUMENT_CONTRACTS
});


const engineeringManifestPayload = JSON.stringify({
  manifest_version: 3,
  command_schema: "friday-engineering-command-v2",
  operations: [...ENGINEERING_V3_OPERATIONS].sort(),
  read_only: [...ENGINEERING_V3_READ_ONLY_OPERATIONS].sort(),
  argument_contracts: ENGINEERING_ARGUMENT_CONTRACTS
});
export const ENGINEERING_MANIFEST_HASH = createHash("sha256")
  .update(engineeringManifestPayload)
  .digest("hex");

const claudeCompanionManifestPayload = JSON.stringify({
  manifest_version: 4,
  command_schema: "friday-engineering-command-v2",
  operations: [...ENGINEERING_OPERATIONS].sort(),
  read_only: [...ENGINEERING_READ_ONLY_OPERATIONS].sort(),
  argument_contracts: ENGINEERING_ARGUMENT_CONTRACTS_V4
});
export const CLAUDE_COMPANION_MANIFEST_HASH = createHash("sha256")
  .update(claudeCompanionManifestPayload)
  .digest("hex");

const claudeMcpManifestPayload = JSON.stringify({
  manifest_version: 6,
  command_schema: "friday-engineering-command-v2",
  parent_manifest_hash: CLAUDE_COMPANION_MANIFEST_HASH,
  operations: [...CLAUDE_MCP_OPERATIONS].sort(),
  read_only: [...CLAUDE_MCP_READ_ONLY_OPERATIONS].sort(),
  argument_contract_version: "claude_mcp_arguments_v4"
});
export const CLAUDE_MCP_MANIFEST_HASH = createHash("sha256")
  .update(claudeMcpManifestPayload)
  .digest("hex");

function usesV3Manifest(operation, args) {
  return (operation === "models.load_model" && args.provider_type === "LOCAL_GGUF") ||
    (operation === "models.refresh_health" && args.self_test === true);
}

function usesV4Manifest(operation) {
  return CLAUDE_COMPANION_OPERATIONS.has(operation);
}

// Accepts https://github.com/owner/repo, .../tree/<branch>[/<folder>] and
// .../blob/<branch>/<folder>/SKILL.md. The phone applies the same rules again before fetching.
function isGithubSkillUrl(value) {
  let url;
  try { url = new URL(value); } catch { return false; }
  // new URL() silently resolves "..", so check the text the caller actually sent.
  if (/[%\\]/.test(value) || /\/\.\.?(\/|$)/.test(value)) return false;
  if (url.protocol !== "https:" || url.hostname !== "github.com" || url.port ||
      url.username || url.password || url.search || url.hash) return false;
  const parts = url.pathname.replace(/^\/+|\/+$/g, "").split("/");
  if (parts.length < 2 || parts.some(part => part.length === 0 || part === "." || part === "..") ||
      !/^[A-Za-z0-9_.-]{1,39}$/.test(parts[0])) return false;
  if (parts.length === 2) return /^[A-Za-z0-9_.-]{1,100}$/.test(parts[1].replace(/\.git$/, ""));
  if (parts.length < 4 || !/^[A-Za-z0-9_.-]{1,100}$/.test(parts[1]) ||
      (parts[2] !== "tree" && parts[2] !== "blob") ||
      !/^[A-Za-z0-9._-]{1,80}$/.test(parts[3])) return false;
  const rest = parts.slice(4);
  if (rest.length > 11 || rest.join("/").length > 400 ||
      !rest.every(part => /^[A-Za-z0-9_][A-Za-z0-9_.-]{0,119}$/.test(part))) return false;
  return parts[2] === "tree" || (rest.length > 0 && rest[rest.length - 1] === "SKILL.md");
}

function validateClaudeMcpBusinessArguments(operation, args, argumentKeys) {
  const contract = CLAUDE_MCP_BUSINESS_ARGUMENT_CONTRACTS[operation];
  if (!contract) throw new Error("engineering_command_arguments_invalid");
  const allowed = [...contract.required, ...contract.optional];
  if (contract.required.some(key => !Object.hasOwn(args, key)) ||
      argumentKeys.some(key => !allowed.includes(key))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  for (const key of allowed) {
    if (!Object.hasOwn(args, key)) continue;
    const maximum = contract.limits[key];
    if (maximum === Number.MAX_SAFE_INTEGER) {
      if (!Number.isSafeInteger(args[key]) || args[key] <= 0) {
        throw new Error("engineering_command_arguments_invalid");
      }
    } else if (typeof args[key] !== "string" || args[key].length > maximum ||
        (contract.required.includes(key) && args[key].trim().length === 0)) {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
}

function validateClaudeCompanionArguments(operation, args, argumentKeys) {
  const contract = CLAUDE_COMPANION_ARGUMENT_CONTRACTS[operation];
  const allowed = [...contract.required, ...contract.optional];
  if (contract.required.some(key => !Object.hasOwn(args, key)) ||
      argumentKeys.some(key => !allowed.includes(key))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  const text = (key, maximum, required = false) => {
    if (!Object.hasOwn(args, key)) return;
    if (typeof args[key] !== "string" || args[key].length > maximum ||
        (required && args[key].trim().length === 0)) {
      throw new Error("engineering_command_arguments_invalid");
    }
  };
  const safeVaultPath = (value, markdown = false) => {
    if (typeof value !== "string" || value.length > 500 || value.startsWith("/") ||
        value.endsWith("/") || value.includes(String.fromCharCode(92))) return false;
    const parts = value.split("/");
    return parts.length >= 1 && parts.length <= 12 && parts.every(part =>
      part.length > 0 && part.length <= 120 && part !== "." && part !== ".." &&
      !part.startsWith(".") && !part.includes(":")
    ) && (!markdown || parts[parts.length - 1].toLowerCase().endsWith(".md"));
  };
  switch (operation) {
    case "claude.obsidian.status":
    case "claude.skills.list":
      break;
    case "claude.obsidian.list":
      text("path", 500);
      if (Object.hasOwn(args, "path") && args.path !== "" && !safeVaultPath(args.path)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "limit") &&
          (!Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 50)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.obsidian.search":
      text("query", 120, true);
      text("path", 500);
      if (Object.hasOwn(args, "path") && args.path !== "" && !safeVaultPath(args.path)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "limit") &&
          (!Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 20)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.obsidian.read":
      text("path", 500, true);
      if (!safeVaultPath(args.path, true)) throw new Error("engineering_command_arguments_invalid");
      break;
    case "claude.obsidian.create":
    case "claude.obsidian.update":
      text("path", 500, true);
      text("content", 16384, true);
      if (!safeVaultPath(args.path, true) || Buffer.byteLength(args.content, "utf8") > 16 * 1024) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.skills.read":
      text("skill_id", 24, true);
      if (!/^[0-9a-f]{24}$/.test(args.skill_id)) throw new Error("engineering_command_arguments_invalid");
      break;
    case "claude.skills.import": {
      text("repository_url", 500, true);
      if (!isGithubSkillUrl(args.repository_url)) throw new Error("engineering_command_arguments_invalid");
      break;
    }
    case "claude.skills.bundle.import": {
      text("repository_url", 500, true);
      if (!isGithubSkillUrl(args.repository_url) || args.repository_url.includes("/blob/")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    }
    case "claude.skills.bundle.list_files":
      text("bundle_id", 24, true);
      if (!/^[a-f0-9]{24}$/.test(args.bundle_id)) throw new Error("engineering_command_arguments_invalid");
      break;
    case "claude.skills.bundle.read_file":
      text("bundle_id", 24, true);
      text("path", 400, true);
      if (!/^[a-f0-9]{24}$/.test(args.bundle_id) || !safeSkillBundlePath(args.path)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.skills.bundle.export":
      text("bundle_id", 24, true);
      if (!/^[a-f0-9]{24}$/.test(args.bundle_id) ||
          (Object.hasOwn(args, "cursor") &&
           (!Number.isSafeInteger(args.cursor) || args.cursor < 0 || args.cursor > 64))) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.business.snapshot":
      break;
    case "claude.business.lead.create":
      text("name", 160, true); text("phone", 64); text("email", 254); text("notes", 8000);
      break;
    case "claude.business.site.create":
      if (!Number.isSafeInteger(args.lead_id) || args.lead_id <= 0) throw new Error("engineering_command_arguments_invalid");
      text("title", 120, true); text("url", 2048, true); text("platform", 20);
      try {
        const parsed = new URL(args.url);
        if (!["https:", "http:"].includes(parsed.protocol) || !parsed.hostname ||
            parsed.username || parsed.password) throw new Error("unsafe_url");
      } catch {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.business.message.create_draft":
      if (Object.hasOwn(args, "lead_id") && (!Number.isSafeInteger(args.lead_id) || args.lead_id <= 0)) throw new Error("engineering_command_arguments_invalid");
      text("channel", 24, true); text("recipient", 254, true); text("body", 16384, true);
      break;
    case "claude.business.followup.schedule":
      if (!Number.isSafeInteger(args.lead_id) || args.lead_id <= 0 ||
          !Number.isSafeInteger(args.due_at_epoch_ms) || args.due_at_epoch_ms <= 0) throw new Error("engineering_command_arguments_invalid");
      text("note", 1000);
      break;
    case "claude.business.payment.record_pending":
      if (!Number.isSafeInteger(args.amount_minor) || args.amount_minor <= 0) throw new Error("engineering_command_arguments_invalid");
      for (const key of ["lead_id", "source_inbox_id"]) {
        if (Object.hasOwn(args, key) && (!Number.isSafeInteger(args[key]) || args[key] <= 0)) throw new Error("engineering_command_arguments_invalid");
      }
      for (const [key, max] of [["currency", 3], ["provider", 100], ["reference", 160], ["notes", 2000]]) text(key, max);
      break;
    case "claude.business.site_content.create_draft":
      if (!Number.isSafeInteger(args.site_id) || args.site_id <= 0 ||
          !Number.isSafeInteger(args.inbox_item_id) || args.inbox_item_id <= 0) throw new Error("engineering_command_arguments_invalid");
      text("caption", 2000);
      break;
    case "claude.business.site_file.write":
      if (!Number.isSafeInteger(args.site_id) || args.site_id <= 0) throw new Error("engineering_command_arguments_invalid");
      text("path", 180, true); text("mime_type", 64, true); text("content", 16384, true);
      break;
    case "claude.business.site_file.list":
    case "claude.business.site.preview":
    case "claude.business.site.export":
      if (!Number.isSafeInteger(args.site_id) || args.site_id <= 0) throw new Error("engineering_command_arguments_invalid");
      break;
    case "claude.business.site_file.read":
    case "claude.business.site_file.delete":
      if (!Number.isSafeInteger(args.site_id) || args.site_id <= 0) throw new Error("engineering_command_arguments_invalid");
      text("path", 180, true);
      break;
    case "claude.business.site_file.attach_inbox_media":
      if (!Number.isSafeInteger(args.site_id) || args.site_id <= 0 ||
          !Number.isSafeInteger(args.inbox_item_id) || args.inbox_item_id <= 0) throw new Error("engineering_command_arguments_invalid");
      text("path", 180, true);
      break;
    default:
      throw new Error("engineering_operation_not_allowlisted");
  }
}

function safeSkillBundlePath(value) {
  if (typeof value !== "string" || value.length < 1 || value.length > 400 ||
      value.startsWith("/") || value.includes("\\") || value.includes("%")) return false;
  const parts = value.split("/");
  return parts.length <= 16 && parts.every(part =>
    /^[A-Za-z0-9_][A-Za-z0-9_.-]{0,119}$/.test(part) && !part.startsWith(".") &&
    !part.toLowerCase().startsWith(".env") && !/secret|credential|token/i.test(part) &&
    !/\.(?:pem|jks|keystore|p12)$/i.test(part)
  );
}

function safeRepositoryPath(value) {
  if (typeof value !== "string" || value.length < 1 || value.length > 500 ||
      value.startsWith("/") || value.includes("\\") || value.includes("%")) return false;
  const parts = value.split("/");
  return parts.length <= 12 && parts.every(part =>
    part.length > 0 && part.length <= 120 && part !== "." && part !== ".." &&
    [...part].every(character => character.charCodeAt(0) >= 0x20 && character !== ":")
  );
}

function validateClaudeGitHubArguments(operation, args, argumentKeys) {
  const contract = CLAUDE_GITHUB_ARGUMENT_CONTRACTS[operation];
  if (!contract) throw new Error("engineering_operation_not_allowlisted");
  const allowed = [...contract.required, ...contract.optional];
  if (contract.required.some(key => !Object.hasOwn(args, key)) ||
      argumentKeys.some(key => !allowed.includes(key))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  const text = (key, maximum, required = false) => {
    if (!Object.hasOwn(args, key)) return;
    if (typeof args[key] !== "string" || args[key].length > maximum ||
        (required && args[key].trim().length === 0)) {
      throw new Error("engineering_command_arguments_invalid");
    }
  };
  const number = (key, maximum) => {
    if (!Number.isSafeInteger(args[key]) || args[key] < 1 || args[key] > maximum) {
      throw new Error("engineering_command_arguments_invalid");
    }
  };
  text("repository", 202);
  if (Object.hasOwn(args, "repository") &&
      !/^[A-Za-z0-9_.-]{1,100}\/[A-Za-z0-9_.-]{1,100}$/.test(args.repository)) {
    throw new Error("engineering_command_arguments_invalid");
  }
  switch (operation) {
    case "claude.github.api": {
      text("method", 4, true);
      text("endpoint", 512, true);
      if (!["GET", "POST"].includes(args.method) ||
          args.endpoint.startsWith("/") || args.endpoint.includes("?") ||
          args.endpoint.includes("#") || args.endpoint.includes("\\\\") ||
          args.endpoint.includes("%") ||
          !/^[A-Za-z0-9._~/-]*$/.test(args.endpoint) ||
          args.endpoint.split("/").some(part => !part || part === "." || part === "..")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      const endpoint = args.endpoint.toLowerCase();
      if (args.method === "POST" && !(
        endpoint === "issues" ||
        /^issues\/[0-9]+\/comments$/.test(endpoint) ||
        /^pulls\/[0-9]+\/comments$/.test(endpoint) ||
        /^actions\/workflows\/[a-z0-9_.-]+\/dispatches$/.test(endpoint) ||
        /^actions\/runs\/[0-9]+\/(rerun|cancel)$/.test(endpoint)
      )) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (args.method === "POST" && !Object.hasOwn(args, "body")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (args.method === "GET" && Object.hasOwn(args, "body")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "query")) {
        if (!args.query || typeof args.query !== "object" || Array.isArray(args.query) ||
            Object.keys(args.query).length > 20 ||
            Object.entries(args.query).some(([key, value]) =>
              !/^[A-Za-z][A-Za-z0-9_-]{0,63}$/.test(key) ||
              !(typeof value === "string" || typeof value === "number" || typeof value === "boolean") ||
              String(value).length > 500)) {
          throw new Error("engineering_command_arguments_invalid");
        }
      }
      if (Object.hasOwn(args, "body")) {
        if (!args.body || typeof args.body !== "object" || Array.isArray(args.body) ||
            Buffer.byteLength(JSON.stringify(args.body), "utf8") > 128 * 1024) {
          throw new Error("engineering_command_arguments_invalid");
        }
      }
      break;
    }
    case "claude.github.status":
      break;
    case "claude.github.tree":
      text("ref", 120);
      text("path", 500);
      if (Object.hasOwn(args, "ref") &&
          (!/^[A-Za-z0-9._/-]{1,120}$/.test(args.ref) ||
           args.ref.split("/").some(part => !part || part === "." || part === ".."))) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "path") && args.path !== "" && !safeRepositoryPath(args.path)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "limit") &&
          (!Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 80)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "page")) number("page", 10_000);
      break;
    case "claude.github.read_file":
      text("path", 500, true);
      text("ref", 120);
      if (!safeRepositoryPath(args.path) ||
          (Object.hasOwn(args, "ref") &&
           (!/^[A-Za-z0-9._/-]{1,120}$/.test(args.ref) ||
            args.ref.split("/").some(part => !part || part === "." || part === "..")))) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "start_line") !== Object.hasOwn(args, "end_line")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "start_line")) {
        number("start_line", 1_000_000);
        number("end_line", 1_000_000);
        if (args.end_line < args.start_line || args.end_line - args.start_line >= 500) {
          throw new Error("engineering_command_arguments_invalid");
        }
      }
      break;
    case "claude.github.inventory": {
      text("resource", 32, true);
      const resources = [
        "branches", "issues", "pulls", "issue_comments", "pull_reviews",
        "pull_review_comments", "releases", "workflows", "workflow_runs",
        "artifacts", "run_artifacts", "pull_files", "pull_commits", "commit_comments", "commits"
      ];
      if (!resources.includes(args.resource)) throw new Error("engineering_command_arguments_invalid");
      if (Object.hasOwn(args, "page")) number("page", 10_000);
      if (Object.hasOwn(args, "per_page") &&
          (!Number.isSafeInteger(args.per_page) || args.per_page < 1 || args.per_page > 20)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "number")) number("number", 2_000_000);
      if (Object.hasOwn(args, "run_id")) number("run_id", Number.MAX_SAFE_INTEGER);
      if (Object.hasOwn(args, "state") && !["open", "closed", "all"].includes(args.state)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      text("head_sha", 40);
      if (Object.hasOwn(args, "head_sha") && !/^[0-9a-f]{40}$/.test(args.head_sha)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "status") &&
          !["queued", "in_progress", "completed"].includes(args.status)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      text("sha", 40);
      if (Object.hasOwn(args, "sha") && !/^[0-9a-f]{40}$/.test(args.sha)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (["issue_comments", "pull_reviews", "pull_review_comments", "pull_files", "pull_commits"].includes(args.resource) &&
          !Object.hasOwn(args, "number")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (args.resource === "run_artifacts" && !Object.hasOwn(args, "run_id")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (args.resource === "commit_comments" && !Object.hasOwn(args, "sha")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    }
    case "claude.github.read_commit":
      text("sha", 40, true);
      if (!/^[0-9a-f]{40}$/.test(args.sha)) throw new Error("engineering_command_arguments_invalid");
      break;
    case "claude.github.issues.list":
    case "claude.github.pulls.list":
      text("state", 10);
      if (Object.hasOwn(args, "state") && !["open", "closed", "all"].includes(args.state)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "limit") &&
          (!Number.isSafeInteger(args.limit) || args.limit < 1 ||
           args.limit > (operation === "claude.github.issues.list" ? 20 : 30))) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.issues.read":
    case "claude.github.pulls.read":
      number("number", 2_000_000);
      break;
    case "claude.github.actions.runs":
      text("head_sha", 40);
      text("status", 20);
      if (Object.hasOwn(args, "head_sha") && !/^[0-9a-f]{40}$/.test(args.head_sha)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "status") &&
          !["queued", "in_progress", "completed"].includes(args.status)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (Object.hasOwn(args, "limit") &&
          (!Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 20)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.actions.jobs":
      number("run_id", Number.MAX_SAFE_INTEGER);
      break;
    case "claude.github.actions.logs":
      number("job_id", Number.MAX_SAFE_INTEGER);
      break;
    case "claude.github.branches.delete":
      text("branch", 120, true);
      if (!/^(?:claude|friday\/candidate)\/[A-Za-z0-9._/-]{1,100}$/.test(args.branch) ||
          args.branch.split("/").some(part => !part || part === "." || part === "..")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.pulls.merge.request":
      number("number", 2000000);
      break;
    case "claude.github.pulls.close":
      number("number", 2000000);
      break;
    case "claude.github.candidate.copy_file":
      text("source_repository", 202, true);
      text("source_ref", 120);
      text("source_path", 500, true);
      text("path", 500, true);
      text("task_id", 80, true);
      text("title", 180, true);
      text("body", 8000, true);
      text("base_branch", 120);
      if (!/^[A-Za-z0-9_.-]{1,100}\/[A-Za-z0-9_.-]{1,100}$/.test(args.source_repository) ||
          !safeRepositoryPath(args.source_path) || !safeRepositoryPath(args.path) ||
          isSensitiveGitHubPath(args.source_path) || isSensitiveGitHubPath(args.path) ||
          !/^[A-Za-z0-9._-]{8,80}$/.test(args.task_id) ||
          (args.path.startsWith(".github/workflows/") && args.allow_workflow_changes !== true)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.candidate.save_url":
      text("url", 2048, true);
      text("path", 500, true);
      text("task_id", 80, true);
      text("title", 180, true);
      text("body", 8000, true);
      text("base_branch", 120);
      try {
        const parsed = new URL(args.url);
        if (parsed.protocol !== "https:" || !parsed.hostname || parsed.username || parsed.password ||
            parsed.search || parsed.hash || (parsed.port && parsed.port !== "443")) {
          throw new Error("unsafe_url");
        }
      } catch {
        throw new Error("engineering_command_arguments_invalid");
      }
      if (!safeRepositoryPath(args.path) || isSensitiveGitHubPath(args.path) ||
          !/^[A-Za-z0-9._-]{8,80}$/.test(args.task_id) ||
          (args.path.startsWith(".github/workflows/") && args.allow_workflow_changes !== true)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.branches.create":
      text("branch", 120, true);
      text("base_ref", 120);
      if (!/^(?:claude|friday\/candidate)\/[A-Za-z0-9._/-]{1,100}$/.test(args.branch) ||
          args.branch.split("/").some(part => !part || part === "." || part === "..") ||
          (Object.hasOwn(args, "base_ref") &&
           (!/^[A-Za-z0-9._/-]{1,120}$/.test(args.base_ref) ||
            args.base_ref.split("/").some(part => !part || part === "." || part === "..")))) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.issues.create":
      text("title", 180, true); text("body", 20000, true);
      break;
    case "claude.github.issues.comment":
    case "claude.github.pulls.comment":
      number("number", 2000000); text("body", 8000, true);
      break;
    case "claude.github.pulls.create":
      text("title", 180, true); text("body", 20000, true); text("head", 120, true); text("base", 120);
      if (!/^(?:claude|friday\/candidate)\/[A-Za-z0-9._/-]{1,100}$/.test(args.head) ||
          args.head.split("/").some(part => !part || part === "." || part === "..") ||
          (Object.hasOwn(args, "base") &&
           (!/^[A-Za-z0-9._/-]{1,120}$/.test(args.base) ||
            args.base.split("/").some(part => !part || part === "." || part === "..")))) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.actions.rerun":
      number("run_id", Number.MAX_SAFE_INTEGER);
      break;
    case "claude.github.actions.dispatch_build":
      text("ref", 120, true);
      if (!/^(?:claude|friday\/candidate)\/[A-Za-z0-9._/-]{1,100}$/.test(args.ref) ||
          args.ref.split("/").some(part => !part || part === "." || part === "..")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.share.list":
      if (Object.hasOwn(args, "limit") &&
          (!Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 100)) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.share.commit":
      number("inbox_id", Number.MAX_SAFE_INTEGER);
      text("path", 500, true);
      text("task_id", 80, true);
      text("title", 180, true);
      text("body", 8000, true);
      text("base_branch", 120);
      if (!safeRepositoryPath(args.path) ||
          !/^[A-Za-z0-9._-]{8,80}$/.test(args.task_id) ||
          (Object.hasOwn(args, "base_branch") &&
           (!/^[A-Za-z0-9._/-]{1,120}$/.test(args.base_branch) ||
            args.base_branch.split("/").some(part => !part || part === "." || part === ".."))) ||
          (Object.hasOwn(args, "allow_workflow_changes") && typeof args.allow_workflow_changes !== "boolean")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      break;
    case "claude.github.candidate.create": {
      text("task_id", 80, true);
      text("title", 160, true);
      text("body", 8000, true);
      text("base_branch", 120);
      text("base_ref", 120);
      text("target_branch", 64);
      text("patch_base64", 44 * 1024);
      if (!/^[A-Za-z0-9._-]{8,80}$/.test(args.task_id) ||
          (Object.hasOwn(args, "base_branch") &&
           (!/^[A-Za-z0-9._/-]{1,120}$/.test(args.base_branch) ||
            args.base_branch.split("/").some(part => !part || part === "." || part === ".."))) ||
          (Object.hasOwn(args, "allow_workflow_changes") && typeof args.allow_workflow_changes !== "boolean")) {
        throw new Error("engineering_command_arguments_invalid");
      }
      const patchMode = Object.hasOwn(args, "patch_base64");
      if (patchMode) {
        if (Object.hasOwn(args, "changes") || !Object.hasOwn(args, "base_ref") ||
            !Object.hasOwn(args, "target_branch") ||
            !/^[A-Za-z0-9._/-]{1,120}$/.test(args.base_ref) ||

            args.base_ref.split("/").some(part => !part || part === "." || part === "..") ||
            !/^claude-patch\/[a-z0-9][a-z0-9-]{2,50}$/.test(args.target_branch) ||
            args.base_ref === args.target_branch ||
            !/^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$/.test(args.patch_base64)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        const patchBytes = Buffer.from(args.patch_base64, "base64");
        if (patchBytes.length < 1 || patchBytes.length > 32 * 1024 ||
            patchBytes.toString("base64") !== args.patch_base64) {
          throw new Error("engineering_command_arguments_invalid");
        }
      } else if (Object.hasOwn(args, "edits")) {
        if (Object.hasOwn(args, "changes") || !Array.isArray(args.edits) ||
            args.edits.length < 1 || args.edits.length > 100) {
          throw new Error("engineering_command_arguments_invalid");
        }
        let instructionBytes = 0;
        for (const edit of args.edits) {
          if (!edit || typeof edit !== "object" || Array.isArray(edit) ||
              !["replace", "append", "create", "rename", "delete"].includes(edit.operation) ||
              !safeRepositoryPath(edit.path) ||
              (edit.path.startsWith(".github/workflows/") && args.allow_workflow_changes !== true) ||
              isSensitiveGitHubPath(edit.path)) {
            throw new Error("engineering_command_arguments_invalid");
          }
          for (const key of ["find", "replacement", "content", "new_path"]) {
            if (Object.hasOwn(edit, key) && typeof edit[key] !== "string") {
              throw new Error("engineering_command_arguments_invalid");
            }
            if (typeof edit[key] === "string") instructionBytes += Buffer.byteLength(edit[key], "utf8");
          }
          if (edit.operation === "rename" &&
              (!safeRepositoryPath(edit.new_path) ||
               (edit.new_path.startsWith(".github/workflows/") && args.allow_workflow_changes !== true) ||
               isSensitiveGitHubPath(edit.new_path))) {
            throw new Error("engineering_command_arguments_invalid");
          }
        }
        if (instructionBytes > 24 * 1024) throw new Error("engineering_command_arguments_too_large");
      } else {
        if (!args.changes || typeof args.changes !== "object" || Array.isArray(args.changes)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        const entries = Object.entries(args.changes);
        if (entries.length < 1 || entries.length > 100) throw new Error("engineering_command_arguments_invalid");
        let totalBytes = 0;
        for (const [path, source] of entries) {
          if (!safeRepositoryPath(path) ||
              (path.startsWith(".github/workflows/") && args.allow_workflow_changes !== true) ||
              isSensitiveGitHubPath(path) ||
              typeof source !== "string" || Buffer.byteLength(source, "utf8") > 1024 * 1024) {
            throw new Error("engineering_command_arguments_invalid");
          }
          totalBytes += Buffer.byteLength(source, "utf8");
          if (totalBytes > 5 * 1024 * 1024) throw new Error("engineering_command_arguments_too_large");
        }
      }
      break;
    }
    default:
      throw new Error("engineering_operation_not_allowlisted");
  }
}

function isSensitiveGitHubPath(path) {
  const normalized = String(path).toLowerCase();
  const segments = normalized.split("/");
  return segments.some(segment => segment.startsWith(".env")) ||
    ["keystore", "secret", "credential", "signing"].some(part => normalized.includes(part)) ||
    [".jks", ".p12", ".pem", ".key", ".p8"].some(suffix => normalized.endsWith(suffix));
}

function quoteEngineeringJsonString(value) {
  return JSON.stringify(value)
    .replaceAll("\u2028", "\\u2028")
    .replaceAll("\u2029", "\\u2029");
}

export function canonicalEngineeringJson(value) {
  if (value === null) return "null";
  if (typeof value === "string") return quoteEngineeringJsonString(value);
  if (typeof value === "boolean") return value ? "true" : "false";
  if (typeof value === "number") {
    if (!Number.isSafeInteger(value)) throw new Error("engineering_argument_number_invalid");
    return Object.is(value, -0) ? "0" : String(value);
  }
  if (Array.isArray(value)) return "[" + value.map(canonicalEngineeringJson).join(",") + "]";
  if (typeof value === "object") {
    const keys = Object.keys(value).sort();
    if (keys.some(key => [...key].some(character => character.codePointAt(0) > 0x7f))) throw new Error("engineering_argument_key_invalid");
    return "{" + keys.map(key => JSON.stringify(key) + ":" + canonicalEngineeringJson(value[key])).join(",") + "}";
  }
  throw new Error("engineering_argument_type_invalid");
}

function validateRemoteTabletBatch(args, argumentKeys) {
  if (argumentKeys.length !== 1 || argumentKeys[0] !== "steps" ||
      !Array.isArray(args.steps) || args.steps.length < 1 || args.steps.length > 12) {
    throw new Error("engineering_command_arguments_invalid");
  }
  const hash = value => typeof value === "string" && /^[0-9a-f]{64}$/.test(value);
  const text = (value, max = 96) => typeof value === "string" &&
    value.trim().length > 0 && value.length <= max &&
    ![...value].some(character => character.codePointAt(0) < 0x20);
  const integer = (value, min = 0, max = 8191) =>
    Number.isSafeInteger(value) && value >= min && value <= max;
  let textBytes = 0;
  let screenshots = 0;
  for (const step of args.steps) {
    if (!step || typeof step !== "object" || Array.isArray(step) ||
        typeof step.kind !== "string") throw new Error("engineering_command_arguments_invalid");
    const keys = Object.keys(step).sort();
    const exact = expected => JSON.stringify(keys) === JSON.stringify([...expected].sort());
    switch (step.kind) {
      case "snapshot":
        if (!exact(["kind"])) throw new Error("engineering_command_arguments_invalid");
        break;
      case "screenshot":
        screenshots++;
        if (!exact(["kind"])) throw new Error("engineering_command_arguments_invalid");
        break;
      case "launch_app": {
        const blockedPackages = new Set([
          "com.android.systemui", "com.android.permissioncontroller",
          "com.google.android.permissioncontroller", "com.android.packageinstaller"
        ]);
        if (!exact(["kind", "package_name"]) ||
            typeof step.package_name !== "string" ||
            !/^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$/.test(step.package_name) ||
            step.package_name.length > 255 || blockedPackages.has(step.package_name)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      }
      case "open_url": {
        if (!exact(["kind", "url", "expected_visible_text_after"]) ||
            !text(step.expected_visible_text_after)) throw new Error("engineering_command_arguments_invalid");
        let url;
        try { url = new URL(step.url); } catch { throw new Error("engineering_command_arguments_invalid"); }
        const blockedHost = url.hostname === "aistudio.google.com" ||
          url.hostname.endsWith(".aistudio.google.com");
        if (url.protocol !== "https:" || !url.hostname || blockedHost ||
            url.username || url.password || (url.port && url.port !== "443")) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      }
      case "tap":
        if (!exact(["kind", "x", "y", "expected_tree_sha256", "expected_visible_text_after"]) ||
            !integer(step.x) || !integer(step.y) || !hash(step.expected_tree_sha256) ||
            !text(step.expected_visible_text_after)) throw new Error("engineering_command_arguments_invalid");
        break;
      case "tap_node":
        if (!exact(["kind", "index", "expected_tree_sha256", "expected_visible_text_after"]) ||
            !integer(step.index, 0, 79) || !hash(step.expected_tree_sha256) ||
            !text(step.expected_visible_text_after)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      case "tap_label":
        if (!(exact(["kind", "label"]) || exact(["kind", "label", "expected_visible_text_after"])) ||
            !text(step.label) ||
            (step.expected_visible_text_after !== undefined && !text(step.expected_visible_text_after))) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      case "type":
        if (!exact(["kind", "text", "expected_tree_sha256", "expected_focused_input_length_after"]) ||
            typeof step.text !== "string" || step.text.length < 1 || step.text.length > 20_000 ||
            [...step.text].some(character => character.codePointAt(0) === 0 ||
              (character.codePointAt(0) < 0x20 && character !== "\n" && character !== "\t")) ||
            !hash(step.expected_tree_sha256) ||
            !integer(step.expected_focused_input_length_after, 0, 20_000)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        textBytes += Buffer.byteLength(step.text, "utf8");
        break;
      case "swipe":
        if (!exact(["kind", "start_x", "start_y", "end_x", "end_y", "duration_ms",
          "expected_tree_sha256", "expected_visible_text_after"]) ||
            !integer(step.start_x) || !integer(step.start_y) || !integer(step.end_x) ||
            !integer(step.end_y) || !integer(step.duration_ms, 80, 5000) ||
            !hash(step.expected_tree_sha256) || !text(step.expected_visible_text_after)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      case "type_focused":
        if (!(exact(["kind", "text"]) || exact(["kind", "text", "expected_focused_input_length_after"])) ||
            typeof step.text !== "string" || step.text.length < 1 || step.text.length > 20_000 ||
            [...step.text].some(character => character.codePointAt(0) === 0 ||
              (character.codePointAt(0) < 0x20 && character !== "\n" && character !== "\t")) ||
            (step.expected_focused_input_length_after !== undefined &&
              !integer(step.expected_focused_input_length_after, 0, 20_000))) {
          throw new Error("engineering_command_arguments_invalid");
        }
        textBytes += Buffer.byteLength(step.text, "utf8");
        break;
      case "scroll":
        if (!exact(["kind", "index", "direction", "duration_ms", "expected_tree_sha256",
          "expected_visible_text_after"]) ||
            !integer(step.index, 0, 79) || !["up", "down"].includes(step.direction) ||
            !integer(step.duration_ms, 80, 5000) ||
            !hash(step.expected_tree_sha256) || !text(step.expected_visible_text_after)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      case "scroll_auto":
        if (!(exact(["kind", "direction"]) || exact(["kind", "direction", "duration_ms"])) ||
            !["up", "down"].includes(step.direction) ||
            (step.duration_ms !== undefined && !integer(step.duration_ms, 80, 5000))) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      case "swipe_auto":
        if (!(exact(["kind", "direction"]) || exact(["kind", "direction", "duration_ms"])) ||
            !["left", "right", "up", "down"].includes(step.direction) ||
            (step.duration_ms !== undefined && !integer(step.duration_ms, 80, 5000))) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      case "back":
        if (exact(["kind"])) break;
        if (!exact(["kind", "expected_tree_sha256", "expected_visible_text_after"]) ||
            !hash(step.expected_tree_sha256) || !text(step.expected_visible_text_after)) {
          throw new Error("engineering_command_arguments_invalid");
        }
        break;
      default:
        throw new Error("engineering_command_arguments_invalid");
    }
  }
  if (screenshots > 1 || textBytes > 24_000) {
    throw new Error("engineering_command_arguments_invalid");
  }
}

export function buildTabletControlArguments(action, steps) {
  if (action === "status") {
    if (steps !== undefined) throw new Error("engineering_command_arguments_invalid");
    return { action: "remote_tablet_status" };
  }
  if (action === "execute") {
    const argumentsValue = { steps };
    validateRemoteTabletBatch(argumentsValue, ["steps"]);
    return { action: "remote_tablet_batch", steps };
  }
  throw new Error("engineering_command_arguments_invalid");
}

function isSafeSharedVaultPath(value, allowRoot) {
  if (typeof value !== "string" || value.length > 500) return false;
  if (value === "") return allowRoot;
  if (value.startsWith("/") || value.endsWith("/") || value.includes("\\")) return false;
  const segments = value.split("/");
  return segments.length <= 16 && segments.every(segment =>
    segment.length > 0 && segment.length <= 120 &&
    segment !== "." && segment !== ".." && !segment.startsWith(".") &&
    !/[\\:*?"<>|\u0000-\u001f]/u.test(segment)
  );
}

function validateSharedVaultArguments(operation, args, argumentKeys) {
  const contract = SHARED_VAULT_ARGUMENT_CONTRACTS[operation];
  if (!contract) throw new Error("engineering_command_arguments_invalid");
  const allowed = [...contract.required, ...contract.optional].sort();
  if (contract.required.some(key => !Object.hasOwn(args, key)) ||
      argumentKeys.some(key => !allowed.includes(key))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (Object.hasOwn(args, "path")) {
    const allowRoot = operation === "vault.list" || operation === "vault.search";
    if (!isSafeSharedVaultPath(args.path, allowRoot)) {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (!allowRoot && !args.path.toLowerCase().endsWith(".md")) {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
  if (Object.hasOwn(args, "limit")) {
    const maximum = operation === "vault.search" ? 20 : 50;
    if (!Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > maximum) {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
  if (operation === "vault.search" &&
      (typeof args.query !== "string" || args.query.trim().length < 1 || args.query.length > 120)) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (operation === "vault.create" || operation === "vault.update") {
    if (typeof args.content !== "string" || Buffer.byteLength(args.content, "utf8") < 1 ||
        Buffer.byteLength(args.content, "utf8") > 16 * 1024) {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
}

export function buildEngineeringCommand(
  operation, argumentsValue, idempotencyKey, sourceRevision, now = Date.now(), actor = null
) {
  if (actor !== null && !["CLAUDE", "ANTIGRAVITY", "GEMINI"].includes(actor)) throw new Error("engineering_command_actor_invalid");
  const allowedOperations = actor === "CLAUDE" ? CLAUDE_MCP_OPERATIONS :
    actor === "ANTIGRAVITY" ? ANTIGRAVITY_MCP_OPERATIONS :
      actor === "GEMINI" ? GEMINI_MCP_OPERATIONS : CHATGPT_ENGINEERING_OPERATIONS;
  if (!allowedOperations.has(operation)) throw new Error("engineering_operation_not_allowlisted");
  if (typeof idempotencyKey !== "string" || !/^[A-Za-z0-9._:-]{8,128}$/.test(idempotencyKey)) {
    throw new Error("engineering_command_idempotency_invalid");
  }
  if (!/^[0-9a-f]{40}$/.test(String(sourceRevision || ""))) {
    throw new Error("friday_source_revision_unavailable");
  }
  const args = argumentsValue && typeof argumentsValue === "object" && !Array.isArray(argumentsValue)
    ? argumentsValue : {};
  const argumentKeys = Object.keys(args).sort();
  const validationOperation = CLAUDE_FRIDAY_OPERATION_MAP[operation] || operation;
  if (operation.startsWith("vault.")) {
    validateSharedVaultArguments(operation, args, argumentKeys);
  }
  if (CLAUDE_COMPANION_OPERATIONS.has(operation)) {
    validateClaudeCompanionArguments(operation, args, argumentKeys);
  } else if (CLAUDE_MCP_BUSINESS_OPERATIONS.has(operation)) {
    validateClaudeMcpBusinessArguments(operation, args, argumentKeys);
  } else if (CLAUDE_GITHUB_OPERATIONS.has(operation)) {
    validateClaudeGitHubArguments(operation, args, argumentKeys);
  }

  if (validationOperation === "ui.act" && typeof args.action === "string" &&
      new Set([
        "enable_accessibility", "second_screen_start", "second_screen_status",
        "second_screen_screenshot", "second_screen_tap", "second_screen_swipe",
        "second_screen_type", "second_screen_key", "second_screen_stop", "launch_app",
        "remote_tablet_status", "remote_tablet_batch"
      ]).has(args.action)) {
    const action = args.action;
    const remoteTabletAction = action === "remote_tablet_status" || action === "remote_tablet_batch";
    if (remoteTabletAction) {
      if (Object.hasOwn(args, "expected_package")) throw new Error("engineering_command_arguments_invalid");
    } else if (action === "launch_app") {
      if (typeof args.expected_package !== "string" ||
          !/^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/.test(args.expected_package)) {
        throw new Error("engineering_command_arguments_invalid");
      }
    } else if (args.expected_package !== "ai.friday.assistant") {
      throw new Error("engineering_command_arguments_invalid");
    }
    const expectedKeys = {
      remote_tablet_status: ["action"],
      remote_tablet_batch: ["action", "steps"],
      enable_accessibility: ["action", "allow_existing_services", "expected_package"],
      second_screen_start: ["action", "expected_package"],
      second_screen_status: ["action", "expected_package"],
      second_screen_screenshot: ["action", "expected_package"],
      second_screen_tap: ["action", "display_id", "expected_package", "x", "y"],
      second_screen_swipe: ["action", "display_id", "duration_ms", "expected_package", "x1", "x2", "y1", "y2"],
      second_screen_type: ["action", "display_id", "expected_package", "text"],
      second_screen_key: ["action", "display_id", "expected_package", "key_code"],
      second_screen_stop: ["action", "expected_package"],
      launch_app: ["action", "expected_package"]
    }[action];
    if (argumentKeys.length !== expectedKeys.length ||
        argumentKeys.some((key, index) => key !== expectedKeys[index])) {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (action === "remote_tablet_batch") {
      validateRemoteTabletBatch({ steps: args.steps }, ["steps"]);
    }
    if (action === "enable_accessibility" && typeof args.allow_existing_services !== "boolean") {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (["second_screen_tap", "second_screen_swipe", "second_screen_type", "second_screen_key"].includes(action) &&
        (!Number.isSafeInteger(args.display_id) || args.display_id < 1)) {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (action === "second_screen_tap" &&
        (!Number.isSafeInteger(args.x) || args.x < 0 || args.x >= 540 ||
         !Number.isSafeInteger(args.y) || args.y < 0 || args.y >= 1200)) {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (action === "second_screen_swipe" &&
        (!Number.isSafeInteger(args.x1) || args.x1 < 0 || args.x1 >= 540 ||
         !Number.isSafeInteger(args.x2) || args.x2 < 0 || args.x2 >= 540 ||
         !Number.isSafeInteger(args.y1) || args.y1 < 0 || args.y1 >= 1200 ||
         !Number.isSafeInteger(args.y2) || args.y2 < 0 || args.y2 >= 1200 ||
         !Number.isSafeInteger(args.duration_ms) || args.duration_ms < 100 || args.duration_ms > 2000)) {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (action === "second_screen_type" &&
        (typeof args.text !== "string" || args.text.length < 1 || args.text.length > 200 ||
         [...args.text].some(character => character.codePointAt(0) < 0x20 || character.codePointAt(0) > 0x7e))) {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (action === "second_screen_key" &&
        ![4, 19, 20, 21, 22, 61, 62, 66, 67, 82].includes(args.key_code)) {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
  if (validationOperation === "models.status" && argumentKeys.length !== 0) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (validationOperation === "models.load_model") {
    if (argumentKeys.length !== 2 || argumentKeys[0] !== "model_id" ||
        argumentKeys[1] !== "provider_type" ||
        typeof args.provider_type !== "string" || typeof args.model_id !== "string") {
      throw new Error("engineering_command_arguments_invalid");
    }
    if (args.provider_type === "LOCAL_GGUF") {
      const allowedCatalogIds = new Set(["qwen3-0.6b", "qwen3.5-2b-uncensored"]);
      const importedId = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/.test(args.model_id);
      if (!importedId && !allowedCatalogIds.has(args.model_id)) {
        throw new Error("engineering_command_arguments_invalid");
      }
    }
  }
  if (validationOperation === "models.refresh_health" &&
      (argumentKeys.some(key => key !== "self_test") ||
       (Object.hasOwn(args, "self_test") && typeof args.self_test !== "boolean"))) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (validationOperation === "device.packages.scan" && argumentKeys.length !== 0) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (validationOperation === "device.packages.page" &&
      (argumentKeys.length !== 2 || argumentKeys[0] !== "limit" || argumentKeys[1] !== "offset" ||
       !Number.isSafeInteger(args.offset) || args.offset < 0 ||
       !Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 30)) {
    throw new Error("engineering_command_arguments_invalid");
  }
  if (validationOperation === "runtime.refresh_inventory") {
    const action = args.device_packages_action;
    if (action === undefined) {
      if (argumentKeys.length !== 0) throw new Error("engineering_command_arguments_invalid");
    } else if (action === "scan") {
      if (argumentKeys.length !== 1) throw new Error("engineering_command_arguments_invalid");
    } else if (action === "page") {
      if (argumentKeys.length !== 3 || argumentKeys[0] !== "device_packages_action" ||
          argumentKeys[1] !== "limit" || argumentKeys[2] !== "offset" ||
          !Number.isSafeInteger(args.offset) || args.offset < 0 ||
          !Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 30) {
        throw new Error("engineering_command_arguments_invalid");
      }
    } else {
      throw new Error("engineering_command_arguments_invalid");
    }
  }
  const maximumArgumentBytes = actor === "CLAUDE" ||
    CLAUDE_COMPANION_OPERATIONS.has(operation) || SHARED_VAULT_OPERATIONS.has(operation)
    ? 40 * 1024 : 8 * 1024;
  if (Buffer.byteLength(canonicalEngineeringJson(args), "utf8") > maximumArgumentBytes) {
    throw new Error("engineering_command_arguments_too_large");
  }
  const manifestHash = actor === "CLAUDE"
    ? CLAUDE_MCP_MANIFEST_HASH
    : usesV4Manifest(operation)
      ? CLAUDE_COMPANION_MANIFEST_HASH
      : usesV3Manifest(operation, args)
        ? ENGINEERING_MANIFEST_HASH
        : LEGACY_ENGINEERING_MANIFEST_HASH;
  const actorField = actor ? ',"actor":' + quoteEngineeringJsonString(actor) : "";
  const identityPayload = '{"operation":' + quoteEngineeringJsonString(operation) +
    actorField +
    ',"arguments":' + canonicalEngineeringJson(args) +
    ',"manifest_hash":' + quoteEngineeringJsonString(manifestHash) +
    ',"source_revision":' + quoteEngineeringJsonString(sourceRevision.toLowerCase()) +
    ',"idempotency_key":' + quoteEngineeringJsonString(idempotencyKey) + '}';
  const identitySha256 = createHash("sha256").update(identityPayload).digest("hex");
  const commandIdSeed = actor ? actor + ":" + idempotencyKey : idempotencyKey;
  const commandId = "cmd-" + createHash("sha256").update(commandIdSeed).digest("hex").slice(0, 32);
  return {
    schema: "friday-engineering-command-v2",
    command_id: commandId,
    operation,
    ...(actor ? { actor } : {}),
    arguments: args,
    manifest_hash: manifestHash,
    source_revision: sourceRevision.toLowerCase(),
    idempotency_key: idempotencyKey,
    identity_sha256: identitySha256,
    created_at_epoch_ms: now,
    expires_at_epoch_ms: now + 120_000
  };
}
export function validateEngineeringCommandResult(result, pending) {
  if (!result || typeof result !== "object" || Array.isArray(result) ||
      result.schema !== "friday-engineering-command-result-v1" ||
      result.command_id !== pending.commandId ||
      (pending.identitySha256
        ? result.identity_sha256 !== pending.identitySha256
        : !/^[0-9a-f]{64}$/.test(String(result.identity_sha256 || ""))) ||
      !["completed", "failed", "rejected"].includes(result.status) ||
      !Number.isSafeInteger(result.completed_at_epoch_ms) ||
      (result.failure_code !== undefined && !/^[a-z][a-z0-9_]{1,63}$/.test(result.failure_code)) ||
      (result.result !== undefined && (!result.result || typeof result.result !== "object" || Array.isArray(result.result))) ||
      Buffer.byteLength(JSON.stringify(result), "utf8") > 64 * 1024) {
    throw new Error("Friday returned invalid engineering command evidence.");
  }
  return result;
}
