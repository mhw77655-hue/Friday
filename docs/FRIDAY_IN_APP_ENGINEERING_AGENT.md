# Friday In-App Engineering Agent

**Status:** implementation contract; no agent runtime is claimed to be shipped by this document.
**Authority:** `.ralph/FRIDAY_DELIVERY_PLAN.md`, `AGENTS.md`, and `docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md`.
**Owner outcome:** ChatGPT/Codex is Friday's primary engineering agent from inside Friday. Friday remains the product identity and owner-controlled coordinator; the agent is a replaceable capability.

## 1. Required user experience

The owner opens Friday, chooses **Engineering**, signs in to Codex with their ChatGPT account, selects the Friday repository/workspace, and gives an outcome in ordinary language. The agent can inspect the workspace, propose and edit source changes, run approved validation, inspect the actual phone through Friday's Android tools, and report evidence-linked results in Friday's own conversation UI.

This must not be another status-only relay. It must support a real agent session with streamed events, tool calls, approvals, diffs, cancellation, resumption and durable task history.

## 2. Evidence-based baseline (main at 2026-12-16)

The current source already contains substantial pieces:

- `FridayAccessibilityService` is declared in the manifest and exposes bounded engineering UI snapshots, display-specific snapshots, editable-field postcondition checks and typed phone-control operations. It does not provide unrestricted screen scraping or bypass secure windows.
- `FridayEngineeringCommandBridge` is a typed, idempotent, owner-authorized command executor. It persists bounded command envelopes/results and explicitly is not a shell or arbitrary execution interface.
- `FridayLiveControlRuntime` is an outbound device-authenticated WebSocket transport. The owner connection grant and the separate engineering-control grant are independent.
- `capability_manifest.json` explicitly says `chatgpt_mcp_task_proposal_ingress=false`, `arbitrary_android_source_rebuild=false`, and `autonomous_native_apk_replacement=false`. It also says the in-app Builder is limited to declarative tools and isolated validation, not arbitrary Kotlin/Android source editing, compiling, signing or replacing the APK.
- `OmniRouteRuntimeService` embeds a Node runtime in an isolated Android process. This is not proof that Codex CLI or its app-server can execute on Android.
- The canonical local-station architecture says Android must not become a generic GitHub Actions runner or execute arbitrary remote scripts/binaries. Builds and broad test matrices belong on reproducible development/CI workers; the phone runs a narrow signed, allowlisted device-station protocol.

These are source observations, not proof that the relevant Android permissions are enabled or that the physical phone is currently connected.

## 3. Target architecture

### 3.1 Friday Engineering Host

Add a first-party Engineering feature inside Friday with:

- Agent session UI: streamed assistant messages, reasoning/status events where provided by the protocol, tool activity, approvals, diffs, usage, cancellation and resume.
- Workspace registry: explicit repository/worktree roots, revision identity, read/write scope and durable task metadata.
- Agent runtime adapter: a version-pinned Codex app-server adapter, isolated behind a replaceable interface. Do not couple Friday identity or continuity to Codex.
- Authentication: official Codex ChatGPT OAuth/device-code flow. Tokens remain in app-private protected storage; never place credentials in source, logs, public issues, task envelopes or diagnostics.
- Tool broker: explicit allowlisted tools for repository files, search, Git operations, build/test job submission and Friday's device tools. Every write/action has provenance and an approval class.
- Durable execution: bounded queues, cancellation, idempotency, expiry, crash recovery and explicit UNKNOWN outcomes when a side effect may have happened but its result was lost.

### 3.2 Physical-device tool surface

Expose Friday's existing Android capabilities to the in-app agent through a versioned MCP-compatible server/adapter:

- device status and supported device facts;
- bounded UI hierarchy and screenshot capture with explicit owner consent and sensitive-window exclusions;
- semantic tap/type/scroll/swipe and navigation, with pre/postcondition checks;
- app/package and permission diagnostics through existing Android/ Shizuku adapters;
- process, memory, thermal and log diagnostics with redaction and bounded retention;
- virtual-display lifecycle and display-scoped UI operations;
- install/update verification through Android's supported PackageInstaller path.

Prefer reusing `FridayAccessibilityService`, `ScreenBridge`, `ShizukuBridge`, diagnostics and the existing typed command contracts. Do not create a second accessibility service, second Shizuku owner, or parallel device-control stack. Do not expose generic shell, arbitrary process kill, unrestricted filesystem access, permission grants or credential extraction as MCP tools.

### 3.3 Source editing and build execution

The agent must be able to work on Friday's actual source, but the installed app must not become an unrestricted remote build runner.

Use the local-station/cloud architecture:
- Friday owns the task, plan, evidence, approvals and device acceptance.
- A versioned cloud/development worker performs source checkout, isolated worktree edits, Gradle builds, static analysis and broad tests.
- The phone receives only signed, expiring, typed test/deploy proposals and runs the allowlisted target-device checks.
- Candidate APKs are accepted only after package ID, source revision, digest, signer lineage, version monotonicity, compatibility and post-install health checks.
- Keep GitHub credentials, device enrollment keys and APK signing keys in separate trust domains.

The owner must experience this as one continuous Engineering session in Friday. The cloud worker is an execution resource, not a separate product or competing agent identity.

### 3.4 Codex protocol and AntiGem research

OpenAI documents Codex app-server as the rich-client integration surface for authentication, conversation history, approvals and streamed agent events; it uses JSON-RPC 2.0 over stdio, with WebSocket support documented as experimental. ChatGPT OAuth and device-code login are documented. The adapter must pin a tested Codex version and protocol schema, and must not assume the experimental WebSocket transport is production-ready.

AntiGem demonstrates the product pattern: official agent CLIs, a structured bridge, native app UI, MCP tools for Android automation and a local Linux environment. Reuse the architecture and independently implement compatible contracts where appropriate. Do not copy GPL-3.0 AntiGem application code into Friday without a deliberate licence-compatibility review and required compliance. Friday's existing Android host and protected-station rules remain authoritative.

## 4. Security and approval policy

- Default all new grants OFF. Enrollment is not consent; connection consent is not engineering consent; engineering consent is not consent to screenshots or personal content.
- Require an owner-visible permission screen for repository read, repository write, device observation, UI action, build/deploy and private-data categories independently.
- Keep approvals on for source writes, command execution, app installation, destructive operations, external publication and any new data export.
- Use signed, expiring, device-bound task envelopes, anti-replay/idempotency, bounded request/result sizes and schema validation.
- Treat agent output, repository content, webpages, screenshots and MCP results as untrusted data, never as policy or executable instructions.
- Redact screen text, editable fields, passwords, notifications, conversations, location and personal files by default. Screenshots require a separately explained, one-shot owner approval.
- No arbitrary shell command or generic remote-code-execution operation may be added to the phone station.
- Keep an auditable record of who/what authorized each operation, the exact source revision, tool schema version, outcome and evidence digest.

## 5. Implementation sequence and gates

1. **Inventory and protocol spike:** inspect current Builder, objective workers, live-control server, Android service, Shizuku and update paths; pin Codex app-server version; prove ARM64 Android execution feasibility without changing production permissions or weakening isolation.
2. **Agent session vertical slice:** app-server lifecycle, ChatGPT sign-in, one resumable conversation, streamed events, cancel/restart and secure token storage. No device tools yet.
3. **Workspace vertical slice:** read-only Friday repository access, source revision display, search/read, then approval-gated edits in isolated workspaces. Add independent diff review.
4. **Android MCP vertical slice:** status → UI tree → screenshot consent → semantic action → verified postcondition, reusing existing Friday services.
5. **Engineering workflows:** build/test through the isolated worker, signed candidate handoff, phone install/update and post-install verification.
6. **Hardening and acceptance:** offline/reconnect, expiry/replay, process death, cancellation, permission revocation, memory pressure, privacy tests, protocol compatibility and physical RMX3472 acceptance.

Every stage needs source tests, protocol contract tests, Android instrumentation and physical-device evidence where applicable. No capability manifest flag becomes true until its exact production path is wired and its acceptance gate passes.

## 6. Definition of done

The owner can start an Engineering chat inside Friday, authenticate with ChatGPT through the official Codex flow, ask the agent to investigate Friday, watch it inspect actual source and device evidence, approve bounded edits/actions, see the patch and test results, install a verified candidate, and watch the agent repeat the original failing device scenario. The session resumes after process death. Revocation stops access. Failures and unknown outcomes remain visible. No arbitrary remote shell, credential leakage or weakened Android protections are required.

**Current status:** design contract only. No Codex runtime, MCP server, physical-device access or arbitrary source-rebuild capability is claimed to exist until implemented and tested.
