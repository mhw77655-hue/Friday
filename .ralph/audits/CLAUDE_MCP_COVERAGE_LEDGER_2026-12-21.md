# Claude-in-Friday MCP integration — coverage ledger

Audit branch: `audit/claude-mcp-integration-20261221`
Baseline main: `1e5cd781e4349a2eef655967e522aba7042c17e9`
Audit date: 2026-12-21
Scope: Claude Companion, Friday's MCP/control bridge, GitHub credential/repository client, Builder constraints, and the release/device path needed to ship this integration.

## Found and examined

| Item | State | Evidence / boundary |
|---|---|---|
| Canonical delivery plan | Examined | `.ralph/FRIDAY_DELIVERY_PLAN.md`, through Section 49; latest brain brief and active execution instruction reviewed. |
| Claude Companion implementation | Examined | `ClaudeCompanion.kt`, `ClaudeCompanionScreen.kt`, navigation references, tests, `docs/CLAUDE_COMPANION.md`. |
| Android command bridge | Examined | `FridayEngineeringCommandBridge.kt`; typed operations, authorization, manifest validation and command identity. |
| MCP service | Examined | `server.js`, `engineering-command.js`, `security.js`, OAuth consent UI, service tests. |
| GitHub credential storage | Examined | `GitHubCredentialStore.kt`; Android Keystore AES-GCM encryption. Token value was not read or exposed. |
| GitHub repository client | Examined | `GitHubDevelopmentRepositoryClient.kt`; fixed Friday repo, read-source and candidate PR publishing methods, path/size/secret restrictions. |
| Live phone status | Examined | Friday Live Inspection: app 1.0.1516, source revision 8d4d127ff443ea2ead08c17008d1226f9a953bfb. |
| Live capability manifest | Examined | Manifest v4 hash f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3; declarations are not runtime proof. |
| Live Builder readiness | Examined | GitHub credential configured; zero eligible cloud Builder resources; execution BLOCKED; no active worker. |
| Relevant GitHub issues | Examined | #186, #189, #191, #192 and current open issue context. |
| Relevant open PRs | Examined | #523–#528; #523 remains Draft/unmerged; #526/#528 encode the zero-budget no-hosted-AI policy. |
| Mainline CI after workflow repair | Examined | Run 50717262726 succeeded. 2,633 JVM tests, zero failures/errors/skips; whole-repository source audit passed; Android lint and actionlint passed; debug-apk passed; disposable phone-twin job passed. |
| Signed candidate | Examined | Run 50719954876 succeeded on main 1e5cd781; artifact friday-signed-release-1528 (artifact 17404192640); publication step skipped. Not installed. |
| Supabase OAuth/MCP docs | Examined | Supabase OAuth 2.1 MCP docs confirm DCR support. Claude CIMD is not supported by Supabase as of current docs/issues; Claude should use DCR fallback. Actual Friday project DCR setting not inspected. |

## Not examined / not verified

| Item | State | Reason |
|---|---|---|
| Full repository-wide 100x audit | Not examined | This ledger is deliberately scoped to the Claude integration and its immediate dependencies, not every Friday subsystem. |
| Branch inventory after page 4 | Not examined | GitHub reports at least 400 branches across the first four 100-item pages; remaining pages and all branch histories were not enumerated. |
| All closed PRs, issues, comments and historical artifacts | Not examined | Not required to establish the current Claude integration gap; only relevant current issues/PRs were inspected. |
| Actual Claude mobile custom-connector OAuth handshake | Not run | No Claude account/app UI session is available to this execution environment. |
| Supabase OAuth 2.1 / DCR dashboard flags for `friday-auth` | Not examined | Connected Supabase project metadata does not expose those Auth settings through available tools. |
| Phone-side GitHub API read/write permission | Not run | Live Builder status proves only that a credential is configured, not its repository permissions. |
| New GitHub read/write operations through Claude | Not run | They are not implemented/exposed yet. |
| Claude UI actions, memory operations and model/Builder controls | Not run | No actor-isolated Claude permission surface exists yet. |
| Physical phone installation of current signed candidate | Not run | The candidate does not contain the new Claude full-control/GitHub bridge; installing it would not complete this objective. |

## Evidence-backed findings

1. The app already has a Claude Companion, persistent skill library, Obsidian SAF integration, and a remote MCP service.
2. The current Claude operation set is limited to nine Obsidian/skill operations. It does not expose Friday repository browsing, issue/PR/Actions operations, or the full Friday command surface under Claude-specific authorization.
3. The existing MCP service is Supabase OAuth 2.1 protected. Supabase documents DCR for MCP clients; Supabase does not yet support Claude's preferred CIMD client identity, so use Claude's DCR fallback.
4. The Android bridge currently uses the existing global ChatGPT engineering grant for non-read-only commands. Claude requires a separate actor identity and independent granular consent.
5. The app's GitHub token is encrypted in Android Keystore and the GitHub client is fixed to `mhw77655-hue/Friday`; however, the token's effective API permissions have not been tested on the phone.
6. The current GitHub client can read selected source and create bounded candidate PRs, but does not expose general tree/issues/PRs/Actions APIs through MCP. Candidate writes are limited to 12 files/512 KiB and never merge or publish releases.
7. Builder is currently blocked because no no-additional-payment cloud resource is available. PRs #526 and #528 are explicitly disabling hosted/cloud AI under the zero-budget policy. Claude's own mobile app should act as the reasoning client through MCP; Friday must not call the Anthropic API.
8. The phone is behind current main and does not prove the latest Companion implementation is installed.
9. The existing app screen still advertises the generic `/mcp` endpoint and warns that Claude OAuth compatibility must be verified.
10. The signed 1.0.1528 candidate is available as an Actions artifact but is not the completed integration build and is not installed.

## First execution sequence

1. Add a dedicated Claude MCP route and actor-bound command envelope; preserve the existing ChatGPT endpoint and backward compatibility.
2. Add Claude-owned granular grants for Friday diagnostics, memory, UI control (Friday package only), model management, Builder kick, device inventory, Obsidian, skills and GitHub repository read/write.
3. Reuse the encrypted on-device GitHub credential to expose bounded Friday-repository tree/file/commit/issue/PR/Actions inspection and candidate branch/PR creation. Never return the token. Never merge, publish, sign or expose shell access.
4. Add tests first for OAuth resource discovery, actor isolation, grant enforcement, GitHub URL/path/argument safety, token redaction and candidate-write restrictions.
5. Update the Companion UI and docs with the Claude DCR connector endpoint and exact permissions.
6. Run service CI, Android JVM/Gradle/phone-twin CI, deploy the existing service, produce a signed candidate, install only by the existing in-place signed update path, and test the live Claude connector and phone operations. Stop if the signer does not match.


## Progress update — 2026-12-21

### Current repository state

- Main HEAD at this update: d0dac870a04d0b52ef92279e9e919a963bd71c85.
- Latest Android product source commit: 58382f53db5829be3c5699a517e2d78650ef4c01.
- Latest Friday Live Control service source commit: 7f64ab76f322e523bc2a00cd9ca76fad893bde14.
- Latest Railway deployment: 3a42aa34-0cd7-4f84-8fe0-7669129a5048, source main commit ff95ac2c16b54ee2997cb7796d202528f6fbfba2, deployment status SUCCESS.
- Existing ChatGPT /mcp resource remains separate from Claude /claude/mcp.

### Implemented in source

- Dedicated /claude/mcp remote MCP endpoint with actor=CLAUDE, independent from the ChatGPT /mcp endpoint.
- Claude v5 command manifest with hash 72c248ac55fe5e880775f38ebcf1c5398e374e80d6c59b67d5f2579670478630; 44 typed operations: 9 companion, 23 existing Friday operations, 12 fixed-repository GitHub operations.
- Actor is included in the signed command identity. Claude command IDs are namespaced to prevent idempotency collisions with ChatGPT.
- Android-side Claude master switch and independent grants for Obsidian read/write, skill import, Friday memory read/write, UI, device inventory, model control, Builder, GitHub read, candidate PR writes and workflow edits. Defaults are off.
- Fixed Friday repository GitHub client for metadata, bounded tree/file/commit reads, issues, PRs, Actions runs/jobs/logs and candidate PR creation. GitHub token stays on the phone, uses Android Keystore-backed encryption, and is not returned through MCP.
- Claude Companion screen now provides a masked fine-grained GitHub token entry, local repository access verification, one-tap import of the Friday Engineering skill, and connector setup instructions. Remote UI access is blocked while a nonempty token is being entered.
- Candidate PR writes require both GitHub read and write grants; workflow files require the extra workflow-edit grant. Candidate writes are bounded (12 files, 24 KiB per file, 36 KiB total) and cannot merge or publish.
- Reusable skill added at skills/friday-engineering/SKILL.md.
- Canonical delivery plan and bundled Android plan copy are synchronized with the owner direction. Docs describe the Claude web connector setup and mobile sync.

### Service verification

- Friday Live Control v2 CI run 50724847556 passed: 58 tests, 0 failures.
- Railway deployment on current service source completed successfully.
- Current deployment HTTP verifiers passed:
  - /health returns 200.
  - /.well-known/oauth-protected-resource/claude/mcp returns 200 and identifies the Claude resource.
  - Unauthenticated POST /claude/mcp returns 401 with a challenge pointing to Claude's protected-resource metadata.
  - Existing /.well-known/oauth-protected-resource remains 200 and identifies /mcp.
  - Claude resource metadata declares the existing Supabase /auth/v1 authorization server.
- One initial verifier script failed because it referenced TARGET_URL as a global; corrected script uses Bun.env.TARGET_URL and passed. This was a verifier-script error, not a service failure.
- Actual Claude OAuth/DCR registration and tool discovery remain NOT RUN. Supabase DCR enablement under Authentication → OAuth Server has not been inspected.

### Android CI and failures

- Current Android build run 50726167900 is QUEUED. Actionlint, debug-apk, JVM shards, source audit, emulator instrumentation, signing and release are not yet verified for the latest source.
- Earlier build run 50723167372 failed during Kotlin compilation because the Claude actor JSON string was incorrectly escaped. Corrected in FridayEngineeringCommandBridge.kt.
- Earlier build run 50723642452 failed during Kotlin test compilation because the command identity test string was incorrectly escaped. Corrected in FridayClaudeCompanionCommandPolicyTest.kt.
- Service CI run 50724646571 caught a stale diagnostics.trace entry in the Claude read-only manifest, causing a v5 hash mismatch. Removed the unsupported operation from the service manifest and Android operation map; service CI run 50724847556 then passed.
- No failures have been bypassed.

### Phone and end-to-end boundary

- Latest phone inspection still reports version 1.0.1516, versionCode 2516, source revision 8d4d127ff443ea2ead08c17008d1226f9a953bfb.
- Phone still reports the legacy v4 manifest hash f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3. It does not yet run the Claude v5 code.
- Phone connection is online. No new APK has been installed.
- A read-only ui.snapshot attempt failed with shizuku_helper_unavailable. Remote UI automation/install path is therefore not available in this session.
- GitHub credential presence and effective repository access on the phone are NOT VERIFIED. The new screen can configure and locally verify it after installation.
- claude.github.status, Claude skills import/list/read, Obsidian, memory, models, UI, device inventory, Builder and GitHub candidate PR checks are NOT RUN on the updated phone.
- Obsidian SAF access is implemented for Android-exposed folders; private-only Obsidian app storage remains inaccessible without a separate Obsidian-side bridge.

### Release and delivery boundary

- The signed release workflow defaults to publish_release=false. After a successful build it produces a signed candidate artifact but does not publish a GitHub Release automatically.
- No signed artifact for the latest Android source has been produced yet.
- The GitHub connector available in this session supports GET-only fetch and does not expose workflow_dispatch or artifact upload. I cannot trigger owner-dispatched publication or install the APK.
- Never install an unsigned debug APK or uninstall Friday. In-place installation remains pending a signed candidate, owner-dispatched publication through the existing release workflow, and the phone's existing update/install flow.

### No-new-vendor / cost check

- No Anthropic API key, hosted inference, new vendor, new service, or new paid API was added.
- Existing GitHub, Railway and Supabase services are reused.
- No secrets or credential values were added to chat, source files, tool arguments or this ledger.
