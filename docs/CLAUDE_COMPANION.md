# Claude Companion for Friday

Friday is the Android app and the phone-side authority. Claude is a first-class remote MCP client of Friday; this is not a separate Android application and does not require connecting GitHub directly inside Claude.

## Connection model

Claude's mobile app connects to Friday's dedicated remote MCP endpoint:

```
https://friday-inspection-production.up.railway.app/claude/mcp
```

Friday reuses its existing authenticated outbound WebSocket to the enrolled phone. Claude never receives the GitHub credential or signing material. No Anthropic API key, new AI vendor, tunnel, phone-local listening port or additional backend service is introduced.

Create the custom connector on claude.ai web under **Customize → Connectors → Add → Custom → Web**. Enter this URL, choose OAuth, then select **Automatic registration (DCR)**. Complete Friday owner sign-in. The connector then syncs to Claude mobile; the mobile app cannot create the custom connector directly. Enable it in a mobile chat from **+ → Connectors**. Dynamic client registration must be enabled in the existing Supabase project under **Authentication → OAuth Server**. The setting and a real Claude login must still be verified on the owner's account before calling the connector production-accepted.

## Separate actor and consent

The `/claude/mcp` route creates commands with `actor=CLAUDE` and the v5 Claude operation manifest. The existing `/mcp` ChatGPT endpoint retains its existing operation manifest and engineering authorization. The Android executor includes the actor in the command identity digest and rejects actor/operation mismatches.

The Claude master switch is off by default. Each higher-impact permission is also off by default:

- Friday memory read and memory fact write
- Friday UI inspection/actions (Friday package only; Android Accessibility must also be enabled)
- Device package inventory (read-only; existing device inspection prerequisites still apply)
- Local model management
- Friday Builder kick
- GitHub repository read access
- GitHub candidate branch/PR creation
- GitHub Actions workflow edits (separate extra grant)
- Obsidian read and write
- GitHub skill import

Status, objectives, tasks, diagnostics and other bounded read operations require the Claude master switch. The ChatGPT engineering grant is not inherited or required for the Claude actor. Existing Android subsystem checks remain in force.

## Friday operations exposed to Claude

The typed Claude surface maps to Friday's existing command executor; it does not add arbitrary shell, filesystem, ADB or unrestricted Android control.

| Area | Claude operations |
|---|---|
| Tasks and state | `claude.friday.tasks.list`, `claude.friday.objectives.status`, `claude.friday.system.graph` |
| Models and runtime | `claude.friday.models.*`, `claude.friday.runtime.status`, `claude.friday.runtime.refresh_inventory` |
| Diagnostics | `claude.friday.diagnostics.*`, `claude.friday.events.observe` |
| Memory | `claude.friday.memory.query`, `claude.friday.memory.history`, `claude.friday.memory.add_fact` |
| Phone UI | `claude.friday.ui.snapshot`, `claude.friday.ui.act` |
| Device inventory | `claude.friday.device.packages.scan`, `claude.friday.device.packages.page` |
| Builder | `claude.friday.builder.status`, `claude.friday.builder.kick` |

The UI operator remains restricted to Friday's own package. It cannot use a generic shell or operate other applications. The Builder status must be checked before a kick; a permission grant does not manufacture a missing worker or cloud resource.

## GitHub access through Friday

The repository scope is fixed to `mhw77655-hue/Friday`. Claude calls Friday's phone-side GitHub operations; it does not need its own GitHub account or GitHub connector.

| Operation | Capability |
|---|---|
| `claude.github.status` | Check whether Friday has a credential and read effective repository metadata/permissions |
| `claude.github.tree` | Paginated repository tree listing; each page reports its count and continuation state |
| `claude.github.read_file` | Read a bounded file or a line range (up to 500 lines per call) |
| `claude.github.read_commit` | Read a commit diff |
| `claude.github.inventory` | Paginated branches, all-state issues/PRs, issue comments, reviews, inline review comments, releases/assets, workflows, runs, artifacts, PR files/commits, full repository commit history and commit comments |
| `claude.github.issues.list/read` | Summary issue view and full issue detail |
| `claude.github.pulls.list/read` | Summary PR view and full PR detail |
| `claude.github.actions.runs/jobs/logs` | Summary workflow runs, jobs and bounded redacted logs |
| `claude.github.candidate.create` | Create a bounded candidate branch, commit and pull request |

The Claude Companion screen can store a fine-grained GitHub token locally through a masked field. Restrict the token to mhw77655-hue/Friday. Read-only use needs Metadata read, Contents read, Pull requests read, Issues read and Actions read. Candidate PR creation needs Contents read/write and Pull requests read/write. Add Workflows read/write only if workflow edits are explicitly needed. Friday encrypts the token with a non-exportable Android Keystore key; the screen's **Verify Friday repository access** action checks the credential locally and reports repository read/push access without returning the token. The token is never included in MCP arguments or results and must never be pasted into Claude/chat. Candidate changes are limited to 12 files, 24 KiB per file and 36 KiB per request. The default path allowlist covers Friday Android source/tests, Live Control service source/tests, docs and `.ralph`. Workflow files require the separate workflow-edit grant. Secret-like content and unsafe paths are rejected.

Claude can inspect CI and prepare a candidate PR. It cannot merge PRs, publish releases, sign APKs, read signing keys, delete repository content, dispatch arbitrary workflows or modify protected workflow files without the additional grant.

### Task-first context and token budget

Friday is the context gateway. Do not reconstruct the whole project or read the whole delivery plan for an ordinary task.

1. Start with the exact user-requested outcome and the current task/PR/branch if one is named.
2. Use `friday_tool_search` to discover only the required operation and argument contract. Do not call the expanded capability catalogue for routine work.
3. Read the smallest relevant Obsidian notes first using search, then read only the selected note or section. Never dump the whole vault.
4. Read only the relevant GitHub files and line ranges. Claude MCP GitHub file reads are capped at 12 Ki characters per response and explicit ranges at 120 lines; split larger files into sequential chunks and stop when the requested decision is supported.
5. Use `friday_engineering_batch` for related read-only checks so multiple inspections share one round trip. Its aggregate response is capped at 16 KiB; when details exceed the budget, Friday preserves operation statuses and marks truncated results. Keep each batch focused; do not combine unrelated inventories.
6. Return a compact task capsule: goal, current source SHA, relevant decisions, evidence links, exact blockers and next action. Preserve it through Friday's authorized memory/Obsidian handoff instead of repeating chat history.
7. Do not automatically enumerate every branch, issue, comment, artifact, test, directory or plan. A complete repository audit is a separate, explicitly requested objective. When requested, perform it in bounded phases and maintain the audit ledger; do not try to fit the entire audit into one conversation.
8. Treat provider usage limits as external constraints. Friday cannot raise Claude's plan quota; it can avoid wasting that quota on repeated history, oversized tool descriptions, duplicate reads and irrelevant context.

The MCP capability catalogue uses progressive disclosure: the compact capability summary gives manifest identity and operation count; `friday_tool_search` supplies the exact operation IDs and argument contracts for the current task. This is intentional.

### Full Friday inspection

Only when the owner explicitly requests a full audit, follow the separate staged audit procedure in the canonical delivery plan and the Friday engineering skill. Do not trigger that procedure merely because the owner asks for progress, a plan update, a bug fix or work on one subsystem.
## Skills and Obsidian

A ready-to-import Friday engineering skill is included in this repository:

`https://github.com/mhw77655-hue/Friday/tree/main/skills/friday-engineering`

Import or re-import that folder through the Claude Companion skill importer after the signed app update is installed and the skill-import permission is enabled. The updated skill teaches Claude the mandatory full phone-and-repository inspection procedure, paginated GitHub inventory, large-file chunking, evidence ledger, candidate PR limits and safety boundaries.

The persistent skill library stores imported `SKILL.md` instructions in Friday's app-private storage and exposes:

- `claude.skills.import`
- `claude.skills.list`
- `claude.skills.read`

Import supports public GitHub repository, `/tree/<branch>/<folder>`, and `/blob/<branch>/<folder>/SKILL.md` URLs. Only Markdown skill instructions are installed; scripts, binaries, Actions, MCP servers and dependencies are not executed. Reimporting the same source replaces its installed copy.

Obsidian uses Android's Storage Access Framework to access the folder the owner selects. It exposes status, list, search and read, plus create/update when the separate write grant is enabled. It does not bypass Obsidian's private app sandbox. A vault that Android will not allow Friday to select requires a separate Obsidian-side integration.

## Verification boundary

Source code and CI tests are not proof of a working Claude connector. Acceptance requires:

1. A signed Friday APK containing the exact source revision is installed in-place over the existing app; never uninstall Friday.
2. The phone reports the exact source revision and v5 Claude MCP manifest.
3. Claude completes the DCR OAuth flow and lists Friday's tools, including the new read-only GitHub inventory operation.
4. Live tests succeed for Friday status, skill list/read/import, Obsidian permissions, GitHub tree pagination, large-file line chunks, all inventory resource families/pages, and the enabled Friday controls.
5. Claude completes a full inspection and produces a coverage ledger with found / examined / not examined entries, source-revision comparison, CI evidence and permission gaps.
6. Disabling the Claude master switch immediately blocks subsequent Claude commands.
7. The existing ChatGPT `/mcp` endpoint and its authorization behavior remain unchanged.

Until those checks are run on the connected phone and Claude account, the feature is source/CI-only, not phone-verified.
