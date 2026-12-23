# Friday Coverage Ledger — 2026-12-23

Audit branch: `audit/friday-coverage-20261223`
Repository: `mhw77655-hue/Friday`
Observed main SHA: `542380d87a87bb94c3b53b98663d764a178475eb`

This is a live, evidence-bounded ledger. It deliberately distinguishes examined items from items not yet examined. A merged PR, passing CI job, or source declaration is not physical-device acceptance.

## Objective definition

Friday is one continuing individual with a human-world core and a machine-world capability surface. The human-world core owns identity, continuity, memory, cognition, self-model, relationships, goals, decision-making, learning and behaviour. The machine-world provides the capabilities available through software and hardware. These are not independent products or a UI facade over disconnected systems: capabilities must be coordinated by the individual core and must influence the same continuing individual through the production execution path.

Done means verified integration and behaviour in the shipped app, with source/CI evidence plus physical-phone acceptance. Source-only and emulator-only results are not device acceptance.

## Current high-priority findings

| ID | Finding | Evidence | Status |
|---|---|---|---|
| CORE-001 | Production turn assembly constructs and connects identity/experience substrate, self-model, emotion estimation, relationships, capability fabric, model manager, memory and cognitive engine. | `TurnPathAssembly.kt`, `FridayIndividual.kt`, `HumanCore.kt`, `CompanionCoreHolder.kt` inspected on main. | Examined; production behavioural depth not yet proven. |
| BRAIN-001 | Kotlin GGUF-to-ASMBIN converter differed from pinned native reference in ASMBIN v2 EOS/BOS header order and Q8_0 row layout. | PR #542 failure run `51086980508`; native `gg_q8_rows` reference in pinned `jpr5/llm.asm`; synthetic test was corrected. | Source fixes committed on draft PR #542; exact-head golden still pending. |
| RELEASE-001 | Latest signed-release workflow on current main failed before signing because the APK-bundled brain outcome brief diverged from canonical source. | Run `51255644426`, job `158325282882`, exact target `542380d87a87bb94c3b53b98663d764a178475eb`; log shows plan parity passed and brain brief `cmp` failed. PR #542 syncs canonical and bundled brief on its candidate branch. | Release blocked; do not publish. Signing steps were configured far enough to reach the parity gates, but no APK was produced. |
| BRAIN-003 | Main's canonical brain outcome brief and APK-bundled copy diverge; delivery plan copies match. | Current main blobs: canonical brief `7609144b591fb7bd3c2ad2099b67a02436a221d5`; bundled brief differs. PR #542 syncs both copies on its candidate branch. | Confirmed mainline packaging inconsistency; candidate correction pending merge. |
| BRAIN-002 | Candidate converter is not yet proven to be wired into the production resident-model bootstrap path. | `NanoAwareAarch64AsmBackend.kt`, `ResidentModelBootstrapWorker.kt`, `GgufRuntimeMemoryProfile` inspected. | Not accepted; file-backed memory accounting remains zero until install-time conversion and verified artifact integration. |
| CI-001 | Android source guard used recursive search over binary assets and was then repaired with source-file filtering; shell escaping required a second correction. | PR #542 workflow logs `51251843976`, `51258390791`, `51258651011`, `51259947982`. | Current run `51259947982` still in progress at ledger creation; prior failures did not establish a production Android defect. |
| CLAUDE-001 | Claude's bounded owner-reviewed GitHub patch workflow is merged. | PR #548 merged 2026-12-23; exact-head workflow runs `51210949288` and `51210949248` completed successfully. | CI verified; fresh Claude session and physical phone still not verified. |
| BIZ-001 | Business Workspace exists as app-private SQLite with leads, sites, inbox, message drafts, payments, follow-ups and site-content drafts; share intake and opt-in notification capture exist. | `BusinessLedgerDatabase.kt`, `BusinessShareIntakeRepository.kt`, `BusinessNotificationCaptureStore.kt`, `BusinessFollowUpWorker.kt`, `BusinessWorkspaceScreen.kt` inspected. | Source examined; physical-device behaviour not verified. |
| BIZ-002 | Before PR #553, Claude MCP had no Business Workspace operations; it could not operate the local business ledger. | `ClaudeCompanionOperations`, `engineering-command.js`, `FridayEngineeringCommandBridge.kt`, MCP tool registry inspected. | Candidate integration in draft PR #553; service tests passed on exact head `1545138d4d57ac799fa7494be8696cde84e33320`; Android CI still in progress. |
| BIZ-003 | No static website artifact store, local preview, export or deployment integration was found. | Recursive main tree search for website/site-preview/static-site/HTML-preview paths; BusinessSite stores metadata URL only. | Confirmed gap; not implemented. |
| SAFETY-001 | Payment receipt confirmation, external message sending and website publishing must remain explicit owner actions. | Existing DB uses `PENDING` and `CONFIRMED_BY_OWNER`; Workspace opens reviewable external drafts. | Preserved in PR #553 design; requires exact-head Android verification. |

## Pull requests and changes examined

- PR #552 — merged. Human-world / machine-world definition reconciled into 13 targeted documents. Merge commit: `542380d87a87bb94c3b53b98663d764a178475eb`.
- PR #548 — merged. Bounded owner-reviewed Claude GitHub patch workflow. Exact-head CI passed; no physical-device verification.
- PR #547 — merged. Local-first Business Workspace. Source inspected; no claim of phone acceptance.
- PR #546 — merged. Complete skill-bundle persistence. Full implementation and fresh Claude session acceptance not re-audited in this pass.
- PR #542 — open draft. Converter corrections and plan/brief parity sync committed; exact-head CI pending. Do not merge until real-model golden, Kotlin/native parity, production integration and memory accounting are proven.
- PR #553 — open draft. Permissioned Claude Business Workspace MCP operations and skill updates. Service tests pass; Android CI pending. Do not merge until Android tests and exact-head checks pass.
- PR #523 — open draft. Explicitly do not merge while memory accounting under-counts.
- PR #550 — instrumentation thread failure was observed in a prior run; exact latest head and current status not re-audited here.

## Latest checkpoint — 2026-12-23 05:55 UTC

- PR #542 exact-head workflow run `51259947982`: all six JVM shards passed; embedded runtime preparation passed; source inventory, debug APK and disposable phone-twin instrumentation remained in progress at this checkpoint. The real-model converter golden result is not yet available.
- PR #553 service test run `51260445885` passed on exact head `1545138d4d57ac799fa7494be8696cde84e33320`. A subsequent Android workflow run `51260479281` was still in progress; the PR then received additional owner-priority plan/asset updates and requires a new exact-head run.
- PR #553 now records owner priority in section 52 of the canonical delivery plan and APK-bundled copy; those two files were written with identical blob hash `6726afcb6ea0e8dab013a5895768ce082740253a` on the candidate branch. This is not merged to main.
- PR #553 also updates the Claude business skill: the local Friday ledger is canonical when connected; up to ten individually researched prospects/day; complete Arabic-first site and marketing package; no bulk spam or fixed price assumption. Not yet merged or phone-verified.

## Release and repository inventory checkpoint — 2026-12-23

- Latest published release found: `friday-v1.0.1178`, published 2026-12-07, commit `fae62552bdaca55cbbda3a2bf7c7e058fab1b8c8`; APK asset size 54,902,194 bytes. Release notes say its certificate is checked against the pinned fingerprint.
- Current main at this checkpoint: `542380d87a87bb94c3b53b98663d764a178475eb`, commit time 2026-12-23T04:56:45Z. The latest published release therefore predates current main by more than two weeks. No signed release candidate from current main has been verified in this audit.
- GitHub branch listing returned the first 100 branches; it includes many historical audit/build branches. Complete pagination and per-branch disposition are not yet examined.
- The latest 10 published releases were inspected; no release after `friday-v1.0.1178` appeared in that page. Complete historical release/artifact enumeration remains not examined.

## Physical-phone evidence — fresh live snapshot 2026-12-23

Read-only inspection was performed through the enrolled phone; no model load, memory mutation, UI action or settings change was attempted.

- Installed app reports version name `1.0.1590`, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`. Update channel reports version code `2587`, "up to date", no staged/pending candidate, and no failed artifacts. Main at inspection was `542380d...` (documentation-only merge); no new APK was installed.
- **Neural model is loaded, but generation acceptance is blocked.** A fresh snapshot reports `model_bootstrap_state=MODEL_READY`, `inference_active_model_count=1`, `inference_readiness=model_loaded`, and `resident_loaded=true`/`resident_handle_cached=true`. `models.status.active_provider=HEURISTIC` refers to the legacy provider registry, not the separate in-app inference backend; it must not be used alone to conclude no neural model is loaded. However `inference_active_generation_count=0`, and `models.refresh_health(self_test=true)` returned `completed=false, skipped=true, error_code=resident_model_resource_admission_blocked`. Its preflight says `resident_weights_already_loaded=true`, requested context 2048, required incremental memory 735 MB, mode `CRITICAL`, reason `Thermal pressure is high; wait for the phone to cool`, `should_unload_resident_model=true`. No generation was performed; actual neural response remains unverified.
- Qwen3 0.6B catalog file is present, 396,704,416 bytes, verified installed by path/checksum prefix `b0638f08417a`; preflight is blocked. At context 4096, estimated resident 428 MB, required 2,507 MB, host available 2,277 MB (about 230 MB short), with the 1,536 MB Android reserve and 512 MB worker allowance intact. Failure cause in diagnostics: `ModelManager.load`, classified `RESOURCE_EXHAUSTION`, retryable.
- Imported Qwen3.5 2B file is present and size-matched (1,270,808,032 bytes) but **not checksum verified**; preflight blocked, estimated resident 1,447 MB, required 3,526 MB, host available 2,268 MB. Do not load it.
- Resource admission: 7,397 MB total, 2,274–2,277 MB Android available, 231 MB effective admission headroom, 49% battery/charging, thermal level 2/status available, no recent OOM kills. CPU telemetry is not measured (`proc_stat_unreadable_or_malformed`); Shizuku telemetry unavailable. Friday process PSS 65 MB.
- Runtime connection status reports no external provider runtime connections. This is separate from the in-app heuristic fallback.
- Diagnostics: one recent classified model-load failure; five recorded native process exits (one `:voice`, four `:omniroute`), all classified `NATIVE_CRASH`; no low-memory-kill classification. Voice lifecycle retained 115 events and returned 40 truncated events; observed English STT empty results and completed TTS cycles, but Arabic `ar-EG` recognition and audible output were not verified.
- Engineering ledger integrity is `VERIFIED`, head sequence 3815, head hash `b96855becf203d97d43d8b6340119d2b6aca8a4717a32ece28cb745e82f0b4c2`.
- Objective engine reports 7 objectives, all A–E `UNASSESSED`, F/G `REASSESSMENT_REQUIRED`; 9 phases are `REASSESSMENT_REQUIRED`, all with zero evidence refs. 69 tasks exist; many are `STALE_PLAN_CHANGED`; objectives B–E are `BLOCKED` after six decomposition attempts with Builder rate-limit errors. No active task.
- Builder reports `BLOCKED` by `no_cloud_builder_resource_available`; no cloud resources, reasoning model unavailable, local model available but local execution/source synthesis disabled for Builder, cloud execution unauthorized. The worker is scheduled but not active. Five task-inbox items were returned: one failed and four completed external-agent proposal reviews; these are not build/test/release proof.

**Acceptance consequence:** Friday is installed and reachable, but the current production response path is still heuristic, not neural. The installed Qwen3 0.6B cannot pass memory admission with the current loader/working-set accounting. The ASMBIN converter and production loader integration remain the highest technical path to resolving this without reducing reserves. Voice/native crashes and missing telemetry require separate diagnosis. Do not relax reserves or load larger models.

## MCP and live-runtime correction — 2026-12-23

- Railway project `Friday Live Inspection`, service `friday-live-control-v2`, production deployment `e8b01e27-6b5a-4156-b40c-aa3ebc4a987a` is `SUCCESS` at source `1945e651b43ad4313b62819d86d6bab6286af1b9`. Railway logs show MCP `initialize`, `tools/list`, and `tools/call` requests returning HTTP 200. This proves the MCP service is live and receiving clients; it does not prove every tool call succeeded.
- The current Android snapshot also reports `inference_active_model_count=1`, `model_bootstrap_state=MODEL_READY`, and `inference_readiness=model_loaded`. No generation was active at capture. The resident model is loaded; generation self-test was refused by thermal admission, not by a missing model.
- `mcp__Friday__friday_bridge_health` separately failed with `Tunnel-client has not been seen for 300 seconds`. Treat this as an auxiliary Android-hosted bridge health failure; do not conflate it with the live Railway MCP service.
- The latest phone snapshot reports Shizuku readiness `ready`, but an actual read-only `ui.snapshot` command still fails with `shizuku_helper_unavailable`. The status flag is therefore not proof that the helper can execute UI operations.
- Business Operator skill PR #529 is merged (`de9c6bae`). The skill is present in GitHub main. Its import into Friday's private skill-bundle library is not verified; ChatGPT's current phone-control schema does not expose `claude.skills.bundle.import`, although the app's Claude MCP operation exists. Do not claim it is installed in Claude's account-level Skills library.
- The production Railway deployment still runs source `1945e651`; PR #553's new Business Workspace MCP operations are not live until that PR merges and a new deployment succeeds.

## Phone-control acceptance checkpoint — 2026-12-23

- Read-only `ui.snapshot` was attempted through the enrolled phone and returned `SHIZUKU_HELPER_UNAVAILABLE`; no UI tree or screenshot was obtained. Do not retry blindly or bypass the helper/grant.
- The phone remains reachable for status/diagnostic commands, but graphical inspection and owner-approved UI automation are not verified. This blocks proving the Business Workspace preview/export/share flow through the actual UI.
- Business Workspace code already has local leads, sites, inbox, message queue, payments, follow-ups, share-intake media storage and a Termux workshop tab. It does not yet persist website source files or provide an in-app static preview/export/deploy lifecycle. The Claude skill accurately documents this limitation.
- Business message queue opens WhatsApp for owner review and explicitly does not treat opening as delivery. The schema has `confirmed_sent_at`, but the current UI has no owner confirmation action to set it; this is a concrete remaining send-queue gap.
- The local business UI supports inbox-to-lead attachment and lead-stage updates, but the Claude MCP bridge does not yet expose those operations. Keep the UI and MCP capability boundaries distinct.

## Coverage summary

### Found and examined
- Main branch SHA and selected PR metadata/heads.
- PR #552 definition change and 13-document reconciliation.
- PR #548 merge and exact-head CI result.
- PR #542 converter, native Q8 row routine, golden/unit tests, candidate model backend and resident bootstrap code.
- PR #542 workflow logs and exact job states through run `51259947982`.
- Business Workspace database schema/API, UI, share intake, notification capture and follow-up scheduler.
- Claude Companion permission store/policy/UI, MCP operation registry, server validation and Android command dispatch.
- PR #553 service tests and exact-head Android workflow state through run `51260479281`.

### Not yet examined
- Every repository branch, issue, PR and comment exhaustively.
- Every directory/module/package, native binary, asset, manifest, Gradle configuration and dependency/license.
- Entire canonical delivery plan and every other plan/spec/objective file, line by line.
- Complete objective execution ledger and every objective's acceptance evidence.
- Every CI workflow and every recent run/artifact, including durations/flakiness/skips.
- Full test inventory and assertion quality.
- All closed PRs, releases, artifacts and repository history/bloat.
- Other connected repositories/services beyond the selected Railway/Supabase/GitHub surfaces.
- Live connected phone telemetry, crash logs, installed versionCode, installed source revision, model runtime reports, memory ledger and physical behaviour.
- Signed release candidate and install/update path.
- Fresh Claude session, live MCP tool discovery and business workflow acceptance.
- Actual customer prospecting, website generation, deployment, outreach or revenue outcomes.

## Acceptance rules

1. Never infer physical-device acceptance from source or emulator tests.
2. Never credit GGUF file-backed memory until the converted artifact is generated, hash-verified, consumed by the production loader and accounted without under-counting.
3. Keep the Android reserve and worker allowance unchanged until measured, device-backed evidence authorizes a change.
4. Keep #523 unmerged.
5. Keep Claude business reads/writes behind separate explicit on-device grants.
6. Never expose payment confirmation, external sending or site publishing as autonomous Claude actions.
7. Keep website artifact creation, preview, export and deployment marked incomplete until implemented and verified.
8. Append evidence with exact commit/run/job IDs and before/after measurements; do not overwrite failures with success summaries.
