# Claude Companion for Friday

## What it adds

Claude connects to the existing Friday Live Control MCP endpoint; no second cloud service, tunnel, or phone-local listening port is created. The phone continues to make the authenticated outbound WebSocket connection that Friday already uses.

The Friday Android app adds a **Claude Companion** screen with:
- an independent master permission for Claude companion operations;
- a user-selected Obsidian vault tree using Android's Storage Access Framework;
- independent Obsidian read and write grants;
- a GitHub importer that installs public `SKILL.md` files from a repository, a folder link or a single-file link and stores their instructions inside Friday's private app storage.

The skill importer is intentionally not a generic repository runner. `claude.skills.import` takes one `repository_url`:

| URL form | What is installed |
|---|---|
| `https://github.com/owner/repo` | every `SKILL.md` in the default branch, including a `SKILL.md` at the repository root |
| `https://github.com/owner/repo/tree/<branch>` | every `SKILL.md` on that branch |
| `https://github.com/owner/repo/tree/<branch>/<folder>` | the skill in that folder, or, when the folder has no `SKILL.md`, every skill below it |
| `https://github.com/owner/repo/blob/<branch>/<folder>/SKILL.md` | that single file |

Branch names that contain a slash are not supported. At most ten `SKILL.md` files are installed per import (the result reports `skipped_count` when more were found), each bounded to 24 KiB. Importing the same source again replaces the installed copy, which is how a skill is updated. It does not install or execute scripts, binaries, GitHub Actions, MCP servers, dependencies, or arbitrary source code. Private repositories and repositories with truncated Git trees are rejected.

## Claude connector

Use Friday's existing MCP URL:

```
https://friday-inspection-production.up.railway.app/mcp
```

The endpoint already uses Friday's owner OAuth flow. Complete connector authorization in Claude. A configured URL alone does not prove that Claude has successfully authorized or called the tools; verify by invoking the command list after connecting.

Keep Friday paired and Live Control enabled. The phone's separate engineering-control setting is still required for mutating commands/import. Claude's master permission and Obsidian permissions are separate and default off. These owner-side settings are checked again on the phone for every command.

## MCP operations

All operations use the existing `friday_engineering_command` tool with a stable idempotency key.

| Operation | Arguments | Permission |
|---|---|---|
| `claude.obsidian.status` | none | Claude master |
| `claude.obsidian.list` | optional `path`, `limit` | Obsidian read |
| `claude.obsidian.search` | `query`, optional `path`, `limit` | Obsidian read |
| `claude.obsidian.read` | `path` | Obsidian read |
| `claude.obsidian.create` | `path`, `content` | Obsidian write + engineering grant |
| `claude.obsidian.update` | `path`, `content` | Obsidian write + engineering grant |
| `claude.skills.list` | none | Claude master |
| `claude.skills.read` | `skill_id` | Claude master |
| `claude.skills.import` | `repository_url` | Skill-import grant + engineering grant |

Obsidian operations are constrained to Markdown notes inside the selected vault tree. Hidden folders (including `.obsidian`) are excluded. Path traversal, hidden paths, non-Markdown files, oversized payloads, and delete operations are not supported. Search is bounded by file count, byte budget, depth, and result count.

## Obsidian storage limitation

The system picker can grant access only to folders Android exposes to Friday. If a vault is stored solely inside Obsidian's private app storage and cannot be selected, this SAF path cannot bypass Android's app sandbox. A separate Obsidian-side plugin/API integration is required for that storage layout; this release does not claim private-vault access.

## Reusable-skill semantics

Imported skills persist in Friday between Claude conversations and are discoverable through MCP list/read operations. Claude can retrieve a skill's instructions when needed. This is not the same as installing the skill into Anthropic's account-level Skills library; that remains a separate Claude product surface.

## Verification boundary

Source and CI tests prove the typed operation and permission logic compiles/tests. They do not prove that the deployed Railway service has been updated, Claude OAuth authorization succeeds, or this feature has worked on the owner's phone. Those require the new APK, a connected device running that exact source revision, and a successful Claude MCP round trip.
