# Friday plan reconciliation — coverage ledger

- Audit branch: `audit/plan-reconciliation-2026-12-25`
- Base: current `main` at branch creation (2026-12-25)
- Scope: plans, specifications, owner-authored vision, research, objective ledgers, implementation evidence and historical decisions.
- Rule: a file is **examined** only when its complete content has been retrieved and reviewed. A filename, search hit, excerpt or prior chat summary is not examination.
- This ledger is deliberately conservative. Do not infer completeness from the number of candidate files previously reported.

## Repository reality captured

- Repository: `mhw77655-hue/Friday`
- Default branch: `main`
- Visibility: public
- Repository size reported by GitHub: 237,936 KB
- Connected GitHub permissions: admin/maintain/push/pull
- Branch search returned 100 branch names in its first page; cursor-based continuation is required for complete branch inventory.
- A dedicated audit branch was created. No mainline file was changed and no PR was merged.

## File coverage

| Path | Found | Examined | Evidence / limitation |
|---|---|---|---|
| `.ralph/FRIDAY_DELIVERY_PLAN.md` | yes | partial | Retrieved opening and selected ranges; full line-by-line review still required. SHA at inspection: `bc5802d832f03ff5bbf931157f762aa95fe69780`. |
| `.ralph/VISION.md` | yes | yes* | Full fetch was requested; confirm no connector truncation before final audit sign-off. |
| `.ralph/OWNER_WORDS.md` | yes | yes* | Full fetch was requested; confirm no connector truncation before final audit sign-off. |
| `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md` | yes | yes* | Full fetch was requested; confirm no connector truncation before final audit sign-off. |
| `docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md` | yes | yes* | Full fetch was requested; confirm no connector truncation before final audit sign-off. |
| `docs/FRIDAY_SYMBIOTIC_INTELLIGENCE.md` | yes | yes* | Full fetch was requested; connector output was truncated globally; inspect in bounded chunks before sign-off. |
| `docs/FRIDAY_IN_APP_ENGINEERING_AGENT.md` | yes | yes* | Full fetch was requested; content establishes design contract, not shipped runtime. |
| Other plan/spec/research/objective files | candidate set only | no | Prior count of 38 was not accompanied by a complete path inventory in this audit session. Must enumerate from repository tree and inspect each. |
| Archived plans and owner corrections | not enumerated | no | Must inventory archive and history; preserve all owner requirements and provenance. |
| Objective ledger(s) | not identified conclusively | no | Locate authoritative machine-readable and human-readable ledgers; reconcile both. |
| Current source/runtime and installed-device evidence | not examined in this plan audit | no | Must be correlated by exact commit, APK digest, versionCode and device report. |

* A fetch was issued, but a full examination claim is withheld until bounded retrieval proves the entire file was returned without truncation.

## Branch inventory

The branch search first page returned 100 branch names. This is not a complete inventory. Continue with returned cursor until exhausted, then classify every branch as active work, audit, build, release, stale, merged-equivalent or unknown. Never delete branches as part of this audit.

## PRs, issues, CI, releases and artifacts

Not yet examined exhaustively in this pass. Must enumerate open and closed PRs, issues, review threads/comments, workflow definitions, recent runs and job logs, artifacts, releases and release assets. Prior conversational status reports are not evidence.

## Required completion criteria

- [ ] Enumerate all candidate documents and archive paths from the repository tree.
- [ ] Read every relevant document completely, recording path, blob SHA, line count and disposition.
- [ ] Extract every owner requirement; map it to canonical destination and acceptance evidence.
- [ ] Build a contradiction/duplication/supersession matrix without deleting intent.
- [ ] Inventory all branches, PRs, issues, workflows, runs, releases and artifacts.
- [ ] Compare plan claims against current production source wiring and latest exact-head CI.
- [ ] Correlate installed-device report with exact APK/source provenance where available.
- [ ] Produce a lossless requirement traceability matrix and updated objective ledger.
- [ ] Validate canonical and packaged plan synchronization.
- [ ] Submit changes as a draft PR from this audit branch; do not merge or publish a release.

## Known architectural constraints retained

- Friday is one continuing individual; human-world individual and machine-world capabilities are aspects of the same Friday, not separate agents/products.
- The protected continuity/security/authority trunk remains stable; ordinary capabilities remain replaceable and composable.
- Human-side continuity and everyday interaction must not depend on network availability.
- Phone is a physical device station, not an unrestricted remote shell/build runner.
- Local-first, zero-budget constraints remain; no paid API/cloud dependency may be silently introduced.
- External assistants are replaceable collaborators/resources, not Friday's identity.
- Business development proceeds in parallel and is background infrastructure supporting Friday.
- No automatic release on every green build. Signing, provenance, tests, compatibility, approval and actual device acceptance remain distinct gates.
- PR #523 (Q8_0 layout finding) must not be merged while its memory accounting under-counts.
- A CI pass is not physical-device proof; a build is not a release; a stored trace is not learning; a restart is not recovery.

## Audit status

**INCOMPLETE — no upgraded canonical roadmap is proposed as authoritative yet.** This branch records the audit method and known coverage gaps so later work cannot mistake partial inspection for completion.


## 2026-12-25 audit continuation — verified live inventory

- Main revision: `e82e437c7867b479433be587840aa7b950c5c8cd`.
- Recursive tree: 1,845 entries / 1,505 blobs; not truncated.
- Repository size: 237,936 KB; default branch `main`; latest push observed 2026-12-24T23:37:41Z.
- Canonical plan: 5,387 lines, full file returned; blob `bc5802d832f03ff5bbf931157f762aa95fe69780`.
- Packaged Android plan: exact same blob SHA and size on main.
- Branches: 588 enumerated across six pages; classification not complete.
- Open PRs/issues and all-state PRs/issues: initial pages retrieved; complete pagination and comment/review inventory not complete.
- Latest published release: Friday 1.0.1178, published 2026-12-07T01:17:57Z; APK 54,902,194 bytes.
- Latest Actions snapshot: audit PR build run 51689544582 in progress; supervisor service run 51687609041 succeeded; Android run 51687609063 in progress.
- Existing audit PR #583 was discovered and is being continued. No duplicate branch or PR was created.

### Complete document payloads fetched and structurally reviewed

See `docs/audit/2026-12-25-PLAN_RECONCILIATION_FINDINGS.md` for the complete path list, line counts, authority/disposition and remaining gaps. The fetched/reviewed set includes the canonical plan, VISION, OWNER_WORDS, brain outcome brief, Claude full-inspection objective, end-of-year reports, Claude/ChatGPT integration contracts, governance, host adaptation, human-individual research, language/formal methods, Laya research, local/cloud architecture, REA, self-governance, vision contract, Objective 1 plans/reports, physical-device acceptance, MCP plans, resident memory plan, and historical JARVIS specifications/research/audits.

Important classification correction: `vault/` explicitly labels the JARVIS material as historical, read-only-by-default and non-authoritative. It may be mined for mechanisms only; it cannot override Friday's current identity, architecture, endpoints, permissions or roadmap.

### Current status

- [x] Enumerated complete recursive main tree (1,505 files).
- [x] Enumerated all 588 branch names (six API pages).
- [x] Retrieved full canonical plan and verified packaged-plan blob equality.
- [x] Retrieved and structurally reviewed the document set listed in the findings report.
- [ ] Complete semantic requirement extraction from all remaining documents and owner-history sources.
- [ ] Classify all 588 branches and map active/merged/stale branches to PRs and commits.
- [ ] Paginate all-state PRs/issues and inventory comments, reviews and inline comments.
- [ ] Inventory every workflow, recent run/job log, artifact and release asset.
- [ ] Trace production source reachability and test sensitivity for each objective.
- [ ] Reconcile current phone/tablet evidence and exact installed artifact/source lineage.
- [ ] Produce lossless owner-requirement traceability and contradiction/supersession matrix.
- [ ] Complete Phase 4 ranked leverage analysis before replacing canonical plans.

**Current audit status: PARTIAL.** Do not mark the programme reconciled, do not replace the canonical roadmap, and do not merge this PR until all required coverage is complete.


## 2026-12-25 — GitHub-wide pagination and workflow inventory

- [x] All 588 branch names enumerated across six API pages; branch classification remains open.
- [x] All 524 PRs enumerated across six pages: 39 open, 485 closed, 315 merged, 170 closed-unmerged, 125 draft.
- [x] Issue endpoint paginated: 59 issue-only records (48 open, 11 closed); endpoint also includes PR records.
- [x] All 18 workflow definitions fetched and structurally reviewed.
- [x] All 89 published release records enumerated; latest is 1.0.1178 from Dec 7.
- [x] Artifact metadata reports 10,733 records; first 100 metadata rows sampled.
- [x] Recent 30 workflow runs enumerated; only a subset of job logs examined.
- [ ] PR comments/reviews/inline comments/commit comments and every PR diff/commit history.
- [ ] All issue bodies/comments/history.
- [ ] Full job logs, durations, skipped/flaky steps and artifact-to-commit lineage.
- [ ] Artifact ZIP contents (not inspected; only metadata sampled).
- [ ] Branch-by-branch classification and commit graph.
- [ ] Production source reachability, dependencies/licenses, external services and phone/tablet acceptance.

See `docs/audit/2026-12-25-PLAN_RECONCILIATION_FINDINGS.md` for exact counts, workflow names, sampled run IDs, release and artifact facts, and risk observations.


## 2026-12-25 — exact-head audit PR CI inspection

- [x] Retrieved exact-head workflow run 51690044381 for audit PR #583 head `83c33a162245b5ae0125e0364d69580d80526599`.
- [x] Retrieved job summaries and full logs for failed debug APK and disposable Android jobs.
- [x] Confirmed six JVM shards, aggregate JVM evidence, source inventory and embedded OmniRoute runtime preparation passed.
- [x] Confirmed Android APK assembly failed before emulator boot/instrumentation; emulator boot and test steps were skipped, not passed.
- [x] Captured exact dependency conflict: `:mobile:app:mergeDebugJavaResource` found four copies of `META-INF/versions/9/OSGI-INF/MANIFEST.MF` from jspecify 1.0.0 and BouncyCastle bcpkix/bcutil/bcprov 1.82.
- [x] Captured Android Lint dependency resolution conflict: `kotlin-stdlib-jdk7` strictly resolved to 1.8.0 in `debugRuntimeClasspath`, while MockWebServer 4.12.0 requests 1.8.21 through kotlin-stdlib-jdk8; additional identical dependency failures were reported.
- [ ] Trace when and where these dependency conflicts were introduced; compare main and relevant feature PR dependency graphs before changing versions or packaging rules.
- [ ] Add the CI failure and exact-head status to the PR audit findings after root cause and safe repair are established.

Important: this failed run is evidence about the exact audit-branch head. It does not, by itself, prove the same failure exists on current main or identify which PR introduced it. Do not patch by blindly excluding all META-INF resources or forcing a Kotlin version without checking dependency metadata and existing compatibility policy.


## 2026-12-25 — critical candidate PR source/CI audit

- [x] Inspected exact PR metadata, source patches and CI job summaries for #556, #563, #564, #566, #567, #568 and #581.
- [x] #556 head `7e4e550f4284599212dc2f65c5559f85f89d2a26`: build run 51685192445 passed; all six JVM shards, aggregate evidence, disposable Android instrumentation, debug APK assembly and verified debug test APK packaging passed. This is CI/emulator evidence only; PR remains draft/unmerged and no physical-phone or business acceptance is established.
- [x] #563 head `77ffa8f27b648b2e17dc4848bd1cc1f73a919b53`: build run 51602811675 and Live Control service run 51602811702 passed. Source contains a forked Kadb host transport, owner-only PAKE pairing/pin enrollment, TLS trust-manager pin verification, typed remote actions and separate Claude grant. The PR's own plan states physical Tab A7 pairing, reconnect/mismatch rejection and real owner-approved workflow are not verified.
- [x] #564 head `a0a276e60853dbb1b066d70714da0f4c0ea58957`: build run 51520331187 passed. This candidate contributes policy/perception contracts and tests; its design document explicitly says this increment alone does not include a live ADB transport/parser/action executor/Claude operation/pairing UI.
- [x] #568 head `a6394d762c694958ae3cceb153d85a34fb1ff71c`: build run 51677529776 passed, including JVM shards, emulator instrumentation, debug APK and test APK packaging. It is stacked on the remote ADB branch and its plan retains actual Tab A7 acceptance as the completion gate. CI does not establish physical pairing or real tablet workflow success.
- [x] #566 head `ee037ea6dd92133561909e099fb181a2102e5ac2`: build run 51572314543 passed, including emulator instrumentation and debug APK packaging. This does not prove native inference is the production brain; the candidate plan explicitly records that the b12971 JNI runtime is not yet wired into `InferenceService` and lacks required streaming/cancellation/POINT embedding contract parity.
- [x] #567 head `d69bab20e05b005a7624f3ef4384add3aca3e586`: build run 51614946211 passed, including emulator instrumentation and debug APK packaging. Review comment identifies a production-reachability gap: no capability adapter opts into the evidence contract, verifier registration defaults to reject, and no shipped app entry point calls `TaskExecutor.runTask`. Failure evidence persistence was repaired, but this remains a prototype rather than a production autonomous task-completion feature.
- [x] #581 head `adb82b227ec3791f858c7e7e0d1fc38eb06b6684`: build run 51687609063 and Live Control service run 51687609041 passed, including emulator instrumentation and debug APK packaging. No live ChatGPT/Claude supervisor round-trip or physical phone verification is evidenced.
- [ ] Audit complete commit histories and all changed-file diffs for these PRs, including transitive stacked-base dependencies.
- [ ] Verify physical phone and Tab A7 behavior; no owner-device evidence was attached to these CI runs.
- [ ] Verify the latest audit PR #583 run 51693876008 after completion; it was in progress at this checkpoint.


## 2026-12-25 — fresh physical-phone read-only inspection

- [x] Authenticated Live Control status and fresh privacy-minimised inspection snapshot retrieved.
- [x] Installed Friday: versionName `1.0.1590`, versionCode `2590`, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`, Android API 34. Source revision is exactly 9 commits behind current main `e82e437c7867b479433be587840aa7b950c5c8cd`, with no ahead commits.
- [x] Phone reports network/battery/Shizuku/microphone permission/speech runtime ready; voice host/state BOUND/READY; voice restart count 0 and ping latency 6 ms.
- [x] Phone reports model runtime degraded; active provider HEURISTIC; inference backend `aarch64.asm.nano`; inference service ready but active model count 0. Qwen3 0.6B catalog GGUF is verified present (396,704,416 bytes), but no model is loaded.
- [x] Current admission snapshot: Android system available memory ~2,520 MiB, effective post-reserve admission headroom 474 MiB, battery 16%, not charging, thermal level 2/status available, CPU load unavailable/unmeasured, PSI unavailable. Model preflight denied both imported candidates; Qwen3 0.6B AWQ estimated resident 428 MiB but required load memory 2,507 MiB; Qwen3.5 2B estimated resident 1,447 MiB but required 3,526 MiB. No model load attempted during audit.
- [x] Builder status: BLOCKED / WAITING_FOR_CLOUD_RESOURCE; zero registered eligible resources; local execution disabled; no worker active (periodic work scheduled only); six queued parent assessments, zero eligible child tasks; objectives B–E blocked after six decomposition attempts; phases reassessment-required; multiple old tasks stale after plan changes.
- [x] Diagnostics: 10 crash records; one recent classified model-load failure RESOURCE_EXHAUSTION (retryable). Shizuku telemetry unavailable. Voice lifecycle retains 115 content-free events; 5 final transcripts, 4 accepted turns, 4 replies delivered, 13 STT failures; locale status for en-US and ar-EG currently CHECK_ERROR.
- [x] Update channel reports app up to date at versionCode 2590, no staged/pending candidate.
- [ ] Correlate crash records to stack traces/build revision; snapshot intentionally does not expose raw crash text. Obtain authorized redacted stack-trace artifact if available.
- [ ] Verify actual microphone recognition in English and Egyptian Arabic and complete end-to-end audible turn on the physical phone.
- [ ] Verify neural model installation/load/real token output; none is active.
- [ ] Verify live tablet pairing, TLS pin mismatch, screenshot/hierarchy and real workflow; not established by this phone snapshot.

No model load, settings mutation, memory mutation, task submission, Builder kick, update or device control was performed during this inspection.


## 2026-12-25 — process-exit and device/main delta follow-up

- [x] Retrieved bounded `diagnostics.process_exits`: five retained Friday package process exits, all classified `NATIVE_CRASH` (one `:voice`, four `:omniroute`). These are historical process exits, not proof of a current crash loop. Android low-memory exit classification is supported; no low-memory exits were recorded in this sample.
- [x] Compared installed device revision to main in the forward direction: main is nine commits ahead. Those commits touch owner/vision/brain/plan documents, README, adaptive environment, remote Android device documentation/client/settings/tests and the Friday business-operator skill. No device-only commits are ahead of main.
- [x] Confirmed current Live Control read-only bridge is connected, enrolled, unrevoked and snapshot-fresh. The older issue #188's December 14 offline observation is stale relative to this fresh December 25 session.
- [ ] Obtain authorized stack-trace evidence for the five native crashes; current process-exit summary contains no native tombstone/stack details.
- [ ] Confirm whether the new remote ADB secure transport candidate is installed; current phone revision predates all unmerged PR #556/#563/#568 branches.

## 2026-12-25 — expanded open-PR / issue / release audit

- [x] Rechecked repository metadata: public repo, default branch main, repository size 239,055 KB, no root LICENSE or COPYING file found.
- [x] Rechecked latest published release via GitHub API: Friday 1.0.1178, tag commit fae62552bdaca55cbbda3a2bf7c7e058fab1b8c8, published 2026-12-07, APK asset 54,902,194 bytes with SHA-256 dff660d95ccc15e2124068428da2b86386b957c526f5dcc467a1b0b3c1585771.
- [x] Compared current main to latest release: main is 653 commits ahead. Compared installed phone source to latest release: device source is 644 commits ahead; current main is 9 commits ahead of the phone.
- [x] Enumerated 48 open issue-only records. Deeply inspected 13 high-priority issue bodies/comments (business, model, voice, Builder, truth contract, live device, continuity, maintenance failure); remaining 35 open issue bodies/comments are not deeply examined.
- [x] Rechecked open PR inventory: 39 open PRs from the all-state paginated inventory; the owner-recent PR query returned 36. Deep source/CI audit performed on primary business, tablet, brain, task-executor, supervisor, build, privacy and efficiency candidates; remaining open PRs are metadata/body-triaged only or not deeply examined.
- [x] Inspected exact-head CI and relevant source diffs for PRs #556, #563, #564, #566, #567, #568, #577, #578, #579, #581, #542, #557, #559, #558, #561, #565, #540, #525, #524, #527, #502, #582, #562, #116, #115, #276 and #277.
- [x] Inspected current main production source for Android backup rules, PlatformPorts/AndroidPlatformPorts forgetter wiring, TurnPathAssembly, OfflineModelCatalog, PinnedModelDownloader and ResidentModelBootstrapWorker.
- [x] Inspected PR #525 patches for tombstone-store/MemoryForgetter production wiring and PR #524 manifest backup policy patch.
- [x] Inspected PR #557 and #556 overlapping Gradle patches; flagged PR #557's broad license/notice resource exclusions as unsafe to copy.
- [ ] Deep review of all 39 open PRs, all 485 closed PRs, every PR review/inline comment/commit comment and all PR diffs remains incomplete.
- [ ] Deep review of all 48 open issue histories/comments and 11 closed issue histories/comments remains incomplete.
- [ ] Full 588-branch classification and commit graph/orphan analysis remains incomplete.
- [ ] Full 10,733 artifact content/retention/lineage inspection remains incomplete (only metadata count and first 100 sampled previously).
- [ ] Full dependency/license inventory and transitive SBOM remain incomplete; no root license declaration exists.
- [ ] Full source/test reachability audit across every package and every test remains incomplete.
- [ ] Physical Tab A7 acceptance, current phone audio acceptance, native model generation, installed signer identity and update install/rollback acceptance remain incomplete.

## 2026-12-25 — root archive reintroduction

- [x] Recursive main tree confirms four root ZIPs uploaded 2026-12-11 (15.1–20.0 MB each) after issue #76's current-tree cleanup claim; commit/path metadata recorded in findings section 22.
- [x] Confirmed issue #76 remains open and its only comment documents earlier removal of a different 16.2 MB device-evidence archive and log.zip.
- [ ] Binary contents and exact classification of the four ZIPs plus the 476 KB forensic-report ZIP are not examined; connector does not support binary archive extraction and container has no outbound network.
- [ ] Do not delete until contents are classified; remove private/secret-bearing content from all refs and complete history purge only after verified classification.

## 2026-12-25 — source and test tree counts

- [x] Current main recursive Git tree: 1,845 entries, 1,505 files, 340 directories, not truncated.
- [x] App source inventory: 646 production Kotlin files, 422 Kotlin/Java unit-test source files, 53 Android instrumentation source files.
- [x] Other test source inventory: 24 Python test files, 10 JavaScript/MJS test files, one C++ test source.
- [x] Top-level source package counts and module layout recorded in findings section 23.
- [x] Exact PR #556 emulator run 51685192445 logs inspected: 141 instrumentation tests, 0 failed, 1 skipped (ARM64 ASM worker launch test on x86_64 emulator); emulator setup had SDK/ADB retry noise before recovery.
- [x] Confirmed two Ollama model tests excluded from default unit-test sweep and only run by manual verifyLiveOllama task; default build workflow does not execute it.
- [ ] Assertion-by-assertion review of all 422 unit and 53 instrumentation sources not complete.
- [ ] Full runtime reachability and test effectiveness analysis for all source packages not complete.

## 2026-12-25 — self-repair production reachability

- [x] Inspected current main CloudVmSandboxExecutor.kt: retired, always-fail closed.
- [x] Inspected current main SelfRepairLoop.kt: explicitly TEST-AND-TOOLING-ONLY.
- [x] Inspected FridayEngine.kt: no SelfRepairLoop or CloudVmSandboxExecutor reference.
- [x] Inspected ObjectiveExecutionWorker.kt and ObjectiveBuilderCandidateExecutor.kt: WorkManager reconciliation/CI polling exists, parent decomposition and source synthesis are cloud-only; no local synthesis fallback and no REA sandbox execution in the live worker.
- [x] Correlated with fresh phone builder.status: zero eligible resources, local execution disabled, no active worker.
- [ ] End-to-end Friday-owned GitHub Actions candidate sandbox and REA loop not implemented/verified.

## 2026-12-25 — workflow worker reachability and policy audit

- [x] Read full opencode-builder.yml (557 lines) and candidate-sandbox.yml (645 lines).
- [x] Confirmed OpenCode agent job has no persisted write credential; separate publisher has scoped contents/PR write, path/size/secret checks and no merge/release.
- [x] Confirmed OpenCode default model endpoint is OVH hosted API, not on-device or ChatGPT/Claude subscription; noncompliant with zero-vendor-cloud-API constraint.
- [x] Confirmed OpenCode agent does not run tests; publish job only syntax/patch checks and records PR CI/sandbox as pending.
- [x] Confirmed candidate sandbox builds/lints exact SHA, runs failure-only REA/JADX analysis when a failed candidate APK can be assembled, and uploads provenance evidence.
- [x] Confirmed candidate-sandbox manual/test_profile validation only accepts android-debug; later android-instrumented code is unreachable through current advertised schema/validation.
- [ ] Connect Friday live ObjectiveExecutionWorker to allowlisted GitHub Actions candidate verification and exact task/run polling.
- [ ] Replace OVH hosted inference with a compliant local or explicitly owner-authorized subscription collaboration route.

## 2026-12-25 — Railway and Supabase live service inspection

- [x] Railway workspace/project/environment enumerated; friday-live-control-v2 production service is online, one replica, zero recent failures, latest successful deployment commit exactly matches installed phone source 1945e651b43ad4313b62819d86d6bab6286af1b9.
- [x] Railway project has 500 MB mounted friday-inspection-state volume and 500 MB unmounted friday-omniroute-data volume; no deletion performed.
- [x] Railway billing checked: trial plan, $0 current/projected bill, $4.49 credits, $0.4667 list-price usage in current period; long-term free sustainability not guaranteed.
- [x] Supabase friday-auth project status ACTIVE_HEALTHY, organization Free plan, two migrations, no public-schema tables or Storage buckets/objects.
- [x] Supabase auth aggregates inspected without reading identifiers/secrets: one user, six live OAuth clients, two authorizations (zero unexpired), four non-revoked consents, five active sessions, 439 refresh-token rows (434 revoked, five unrevoked).
- [x] Supabase security advisor reports leaked-password protection disabled; no configuration changed.
- [x] Source parity: phone and Railway service are both at commit 1945e651; source includes Claude v5 GitHub inventory operations and phone-side credential/policy routing.
- [ ] Actual Claude client DCR/OAuth handshake, live inventory call and refresh/task-resume round trip not executed; this ChatGPT connector exposes only ChatGPT actor v4.
- [ ] Confirm retention/purpose of unmounted Railway volume and establish sustainable no-cost hosting before trial credits expire.

## 2026-12-25 — roadmap conflict reconciliation

- [x] Verified canonical plan precedence: latest brain workstream order is delegated to FRIDAY_BRAIN_OUTCOME_BRIEF; the brief was updated 2026-12-23 and freezes broad voice refactoring during Stage 1.
- [x] Verified older CONTINUOUS_COMPLETION_DIRECTIVE last updated 2026-12-17 retains voice-first order; Objective B in canonical plan still retains Voice-first Presence.
- [x] Correlated with phone telemetry: 4 accepted turns/replies, 13 STT failures, locale CHECK_ERROR; physical audio smoke test remains not examined.
- [x] Recorded a narrow gate reconciliation in findings section 27: one integrated physical voice smoke test, only fix voice blockers if they prevent Stage1 integrated turn, otherwise preserve voice freeze and continue brain brief.
- [x] Recorded that PR #523 no-merge gate supersedes the brain brief's shorthand reference to #523; #542 is not yet fully validated.
- [x] Recorded later GitHub-only model acquisition boundary supersedes historical Hugging Face URL in plan section 48.24.
- [x] Recorded JARVIS/legacy architecture and Continuity-First Task Fabric as historical/research, not alternate identity or second memory/task substrate.
- [ ] Canonical plan and Brain Outcome Brief edits to synchronize these reconciliations are deferred until Phase 4 consolidated report and owner approval.

## 2026-12-25 — capability manifest drift

- [x] Read current main capability_manifest.json in full; updated 2026-12-06, schema v2.
- [x] Compared it with current main ClaudeGitHubOperations, FridayEngineeringCommandBridge, service Claude MCP v5 manifest, and fresh phone status.
- [x] Recorded stale/ambiguous claims for Claude GitHub tools, ChatGPT task ingress/status, physical-device install and runtime availability; correctly matching model/voice/learning limitations preserved.
- [ ] Update capability manifest after owner-approved distinction between source path, runtime availability, physical device acceptance and current-release installation.

## 2026-12-25 — merged Claude patch workflow

- [x] Deep-inspected merged PR #548 patch, metadata, comments/reviews and exact-head CI.
- [x] Confirmed build run 51210949288 and Live Control service run 51210949248 passed.
- [x] Confirmed owner-reviewed patch dispatch is bounded to 32 KiB, claude-patch/* branch, explicit base ref, separate workflow-write grant, no direct main push, draft PR creation.
- [x] Confirmed merged source is deployed to Railway at commit 1945e651, matching installed phone source.
- [ ] Live Claude DCR/OAuth and actual task/patch/PR round trip not verified from this ChatGPT session.

## 2026-12-25 — Claude full-inspection acceptance

- [x] Inspected merged PR #530 and #533 source patches, objective file, reviews/comments and exact-head CI; both build and Live Control service runs passed.
- [x] Confirmed merged PR #548 owner-reviewed patch workflow and live Railway deployment source parity with installed phone revision 1945e651.
- [x] Confirmed current app/service source includes Claude v5 GitHub inventory and patch workflow.
- [x] Confirmed .ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md remains explicitly In progress.
- [ ] Production signer identity, live Claude OAuth/DCR handshake, actual Claude GitHub tool call and task/patch round-trip remain not examined.
- [ ] Full repository/PR/comment/artifact audit remains incomplete; Claude full-inspection objective is not accepted/complete.

## 2026-12-25 — private archive history proof

- [x] Retrieved commit history for New Folder chats.zip, New folder (1).zip and log.zip.
- [x] Compared each archive-add commit to current main; all three add commits remain ancestors of main, proving historical blobs remain reachable.
- [x] Issue #76 explicitly classifies New Folder chats.zip as private owner conversation data and log.zip as unclassified diagnostics; current tree deletion did not purge history.
- [x] Distinguished later Dec11 ZIP uploads (four new root files) from the older archives; their contents remain unclassified.
- [ ] Coordinated history rewrite, force-update of all refs/forks and any required credential rotation not executed; issue #76 remains open.

## 2026-12-25 — shipped tablet capability reachability

- [x] Inspected current main RemoteAndroidDeviceClient.kt and RemoteAdbEndpointPolicy.
- [x] Confirmed current main can validate local IP/port/pairing code, pair/connect, inspect device identity/screen geometry, and launch an app only.
- [x] Confirmed no current-main screenshot, hierarchy, tap/type/swipe, action batch executor or Claude tablet tool surface; no peer/tablet TLS pin validation.
- [x] Compared with #563/#564/#568 candidate chain: peer pinning, bounded perception, typed actions and Claude batches exist only on unmerged branches.
- [ ] Physical Galaxy Tab A7 pairing and action acceptance not examined; no tablet connected in current live snapshot.

## 2026-12-25 — tablet candidate safety and acceptance review

- [x] Inspected #563 RemoteAdbKadbTransport, TLS pin policy, #568 batch executor and Claude operation adapter.
- [x] Confirmed peer TLS pin persisted only after owner-approved PAKE, fail-closed mismatch/revocation policy, typed no-shell operations, fresh tree SHA/postconditions, 12-step/20KB/10s bounds, password protection and sensitive action blocking.
- [x] Confirmed screenshot image pixels are not redacted for email/phone PII; UI hierarchy text is redacted. Remote screenshot use requires explicit owner grant/disclosure.
- [x] Confirmed high-impact action labels are blocked and there is no one-shot owner approval token; owner must physically act on consequential buttons.
- [x] Confirmed candidate is restricted to Chrome/aistudio.google.com.
- [ ] Physical Tab A7 pairing, TLS pin mismatch, screenshot, hierarchy, gestures, reconnect and real AI Studio workflow remain not examined.

## 2026-12-25 — fresh read-only neural model preflight

- [x] Ran read-only models.status on live phone; no model load/unload/provider change performed.
- [x] Confirmed active provider HEURISTIC only; no resident/reasoning/voice/vision neural tier loaded.
- [x] Confirmed catalog Qwen3 0.6B file present and verified by catalog (396,704,416 bytes; SHA prefix b0638f08417a).
- [x] Confirmed 0.6B working-set preflight blocked: estimated 428 MB resident, 2,507 MB required incl. 512 MB worker allowance + 1,536 MB Android reserve, host 2,222 MB (285 MB short).
- [x] Confirmed 2B imported model blocked: 1,447 MB estimated resident, 3,526 MB required, host 2,193 MB (1,333 MB short).
- [x] Recorded 89 MB effective admission headroom vs 432 MB threshold; battery 10% not charging; CPU load unmeasured due proc-stat read failure; no recent OOM kill.
- [x] Confirmed second imported 0.6B file is only size/prefix matched, not full-checksum verified; no file deleted.
- [ ] Physical model load/generation and measured memory/latency/energy comparison between ASM demand paging and b12971 mmap not performed.


## 2026-12-25 — full branch protection and 1,000-run CI inventory

- [x] Live API branch pages rechecked: 588 branches; 0 marked protected.
- [x] Repository rulesets endpoint empty; main branch metadata protected=false; classic protection endpoint 403 to integration.
- [x] Current PR inventory rechecked: 524 PRs, 39 open, 485 closed, 315 merged, 170 closed-unmerged, 125 drafts.
- [x] Branch-to-PR mapping: 39 open-PR branch refs, 314 unique merged-PR branch refs, 164 closed-unmerged branch refs, 71 branches without any PR head.
- [x] Compared 20 high-priority unassociated branches to main; detailed outcomes recorded in findings section 33. Remaining 51 unassociated branches not individually diff-classified.
- [x] Reused raw inventory from audit/friday-coverage-20261224-continuation only after independently parsing and cross-checking its counts with live API. Snapshot has 1,000 unique workflow runs over 2026-12-21 to 2026-12-24.
- [x] Recomputed CI totals and duration stats: 318 success, 124 failure, 541 cancelled, 11 skipped, 5 in progress, 1 queued; build successful median 1,661s, p90 1,918s; Live Control v2 244 success/74 failure.
- [x] Sampled service failure #51566521547 logs: two Claude v5 manifest hash parity assertions failed on an earlier tablet commit; current #563 exact head build and service runs pass.
- [x] Release workflow run history: 14 runs, 3 success, 2 failure, 9 skipped; latest current-main build failure causes release skip; latest successful signed candidate #51220180431 is not a published release.
- [ ] Root-cause all 124 failures/541 cancellations and inspect all workflow job logs/artifacts remain incomplete.
- [ ] Classify remaining 51 unassociated branches.


## 2026-12-25 — signed candidate artifact and APK size audit

- [x] Retrieved signed candidate artifact #51220180431 / artifact 17616825122; inspected ZIP contents.
- [x] Verified GitHub artifact ZIP digest against locally computed SHA-256.
- [x] Verified embedded APK SHA-256 against release metadata; versionCode 2590, versionName 1.0.1590, source revision 1945e651, certificate fingerprint recorded.
- [x] Correlated candidate metadata with live phone version/source; installed signer identity remains not exposed/not independently verified.
- [x] Inspected APK entries and measured 201,822,121-byte APK; identified OmniRoute runtime ZIP 124.93 MiB and libnode.so 90.43 MiB uncompressed.
- [x] Retrieved PR #561 unverified debug APK artifact 17650285306 and measured app-debug.apk 76,252,903 bytes; no OmniRoute runtime ZIP/libnode/libfriday_omniroute_runtime present.
- [x] Recorded raw candidate-vs-release size difference 125,569,218 bytes (62.2%), explicitly marked non-apples-to-apples because debug/release and ABI sets differ; PR #561 has four instrumentation failures.
- [ ] Build and compare same-variant/same-ABI signed release APK after PR #561 test repairs; confirm owner subscription-collaboration requirements before removing runtime.


## 2026-12-25 — PR #542 native layout and memory accounting audit

- [x] Inspected #542 metadata and all 42 changed filenames; branch is 49 commits ahead/13 behind main.
- [x] Inspected NanoAwareAarch64AsmBackend, ModelWorkingSetEstimate changes, NanoSymbioticPolicy tests, OfflineModelCatalog diff and GgufToAsmbinConverter patch.
- [x] Confirmed fail-closed file-backed accounting requires verified ASMBIN proof; raw GGUF cannot claim file-backed memory.
- [x] Confirmed converter only supports pinned Qwen3 Q8_0/F32 layout, rejects Q4_K_M and Qwen3.5; Kotlin golden fixture is synthetic 13-tensor.
- [x] Confirmed PR changes catalog to 639,446,688-byte Q8_0 model from Hugging Face, conflicting with later GitHub-only acquisition boundary.
- [x] Confirmed tests still deny cold-load on 2,371 MB host for Q4@4096 (2,589 MB required) and Q8_0@512 (2,772 MB required); actual phone had 2,222 MB host-available.
- [ ] Verified real-model QEMU golden on exact final head and physical cold-load/latency/RSS/energy measurements not completed.


## 2026-12-25 — PR #566 native JNI reachability

- [x] Rechecked PR #566 exact head and CI run #51572314543: build success; 137 emulator instrumentation tests, 0 failures, 1 ARM64 worker test skipped on x86_64.
- [x] Inspected b12971 JNI C++ and Kotlin surface: load/generate-string/unload only, mmap flag, no streaming/cancel/POINT embeddings.
- [x] Confirmed InferenceService and production backend factory are unchanged; live phone still uses aarch64.asm.nano.
- [x] Confirmed CMake comments contradict FetchContent/add_library behavior and still require embedded Node/OmniRoute runtime.
- [x] Recorded deprecation warnings and no real model generation test.
- [ ] Production backend adapter, physical model load/generation, streaming/cancellation/POINT compatibility and measured memory/thermal acceptance not completed.


## 2026-12-25 — Q8_0 memory undercount proven

- [x] Compared current main GgufInspector.kt with PR #523 head e123e0fc.
- [x] Verified main counts LD_EMB_EXTRA=64 extra embedding rows as a second resident allocation.
- [x] Verified #523 removes EMBEDDING_EXTRA_ROWS and the extra-row accounting block.
- [x] Verified the #523 assembly patch changes loader.s only and does not remove upstream LD_EMB_EXTRA model-init allocation; converter writes source.tokens.size embedding rows without 64-row padding.
- [x] Calculated Qwen3 0.6B Q8_0 extra allocation: 1,088 bytes/row × 64 = 69,632 bytes (68 KiB).
- [x] Confirmed #542 inherits the same omission; owner no-merge gate remains in force.
- [ ] Add worker/layout golden test and restore/account the extra rows or prove the worker no longer reserves them before any merge.


## 2026-12-25 — GitHub-only model provisioning branch

- [x] Inspected unassociated fix/github-only-model-provisioning branch diff (11 ahead/287 behind) and downloader, catalog and policy tests.
- [x] Confirmed GitHub-only HTTPS host allowlist, pinned tag commit/release asset ID/filename/size/digest, bounded redirects and unmetered Wi-Fi network binding.
- [x] Confirmed branch uses third-party wuliao00/PriceLens mirror, not owner-controlled/Qwen-maintained asset; provenance/license chain not independently verified.
- [x] Compared its 396,705,472-byte / ac2d9771... model artifact with current phone's 396,704,416-byte / b0638f08... verified catalog artifact; they are not byte-identical.
- [ ] Rebase downloader-only slice, verify provenance/license and pin owner-controlled GitHub release asset not done.


## 2026-12-25 — main CI failure root cause

- [x] Inspected main run #51285500300 exact SHA e82e437c; JVM shards/aggregate passed, debug APK and instrumentation failed.
- [x] debug-apk exact failure: Maven Central HTTP 429 for com.github.Flyfish233:spake2-java:1.0.5.
- [x] instrumentation exact failure: duplicate META-INF/versions/9/OSGI-INF/MANIFEST.MF from jspecify 1.0.0 and BouncyCastle 1.82 jars at mergeDebugJavaResource.
- [x] Verified PR #556 includes matching Gradle packaging exclusion and test dependency exclusions; exact-head build #51685192445 passed.
- [x] Compared PR #556 to current main: 190 commits ahead/8 behind; draft; do not merge wholesale.
- [ ] Extract/rebase minimal packaging fix and verify on current main not performed.


## 2026-12-25 — public raw evidence and mainline build blocker

- [x] Confirmed five public ZIP paths in main: four raw screenshot archives and one 1.0.1463 forensic archive.
- [x] Inspected central directories: 239 screenshots / 74,676,569 uncompressed bytes across four archives; forensic archive contains two screenshots plus UI hierarchy XML and report content.
- [x] Opened existing draft PR #584 removing exactly those five files; no app source changed. Exact-head checks fail at duplicate Android Java resource merge; signing checks skipped.
- [x] Inspected complete Gradle exception: four dependencies duplicate META-INF/versions/9/OSGI-INF/MANIFEST.MF (jspecify 1.0.0 and BouncyCastle 1.82 family).
- [x] Opened narrow one-file PR #585 adding only the packaging exclusion; based directly on current main. Exact-head CI has only queued cancel-stale-runs at the latest check snapshot; build not yet verified.
- [ ] Inspect archive pixels and extracted UI hierarchy for actual sensitive contents; not done.
- [ ] Coordinate owner-approved Git history purge / forks / cache handling; not done.
- [ ] Verify PR #585 exact-head APK + instrumentation CI; pending.


## 2026-12-25 — live physical-phone acceptance snapshot

- [x] Connected enrolled phone and obtained fresh privacy-minimised inspection snapshot: app 1.0.1590 / code 2590 / Android API 34 / source revision 1945e651b43ad4313b62819d86d6bab6286af1b9.
- [x] Read packaged capability manifest and exact typed engineering operation declarations; manifest says runtime availability is not proven.
- [x] Read model status: production provider HEURISTIC only, no neural model loaded, aarch64.asm.nano backend, Qwen3 0.6B pinned file verified but preflight blocked, two imported GGUFs present/size-matched but not checksum verified.
- [x] Recorded model admission measurements: 2,170 MiB system available, 123 MiB effective admission headroom; Qwen3 0.6B requires 2,507 MiB; Qwen3.5-2B requires 3,526 MiB.
- [x] Read voice stage counters and failures: 13 STT failures, 5 final transcripts, 4 accepted turns, 4 replies delivered; en-US/ar-EG locale checks pending.
- [x] Read Builder/objective status: no cloud Builder resources, local execution disabled, Builder blocked, 7 objectives / 9 phases / 69 tasks, phases all reassessment required, no child tasks, B-E retries exhausted.
- [x] Read failure and process-exit summaries: one classified model resource-exhaustion event; five native process crashes (voice 1, OmniRoute 4).
- [ ] Reconcile phone source revision 1945e651... and plan SHA with current main/release; not yet done.
- [ ] Obtain crash stack traces and correlate the five native exits to source/build; not yet done.
- [ ] Achieve physical neural inference, sustained generation, memory safety and cross-session recall; not yet done.
- [ ] Achieve on-device Egyptian Arabic STT/TTS quality and latency acceptance; not yet done.
- [ ] Resolve Builder resource policy and demonstrate active decomposition; not yet done.


## 2026-12-25 — external service and zero-budget audit

- [x] Verified Railway project/service inventory: Friday Live Inspection / friday-live-control-v2, production environment, one online replica, 500 MB persistent /data volume, successful deployment from main SHA e82e437c.
- [x] Verified live control source requires Railway + Supabase Auth; Supabase friday-auth project is ACTIVE_HEALTHY.
- [x] Read Railway current-period bill/usage: trial plan, $0.48 list-price usage, $0 current bill, $0 projected bill, $4.49 remaining credits, no paid plan/invoices. This is trial/free allowance, not proof of permanently zero cost.
- [x] Confirmed no service mutation, restart, deployment, variable read, or spend action was performed.
- [x] Inspected direct Android dependencies, Node package-lock, local sherpa AAR and current third-party license paths; complete SBOM/license verification remains open.


## 2026-12-25 — Live Control persisted enrollment fail-closed fix

- [x] Inspected production state loader in services/friday-live-control-v2/src/server.js; confirmed broad catch resets all read/parse failures to empty pairing/device state.
- [x] Opened PR #586 on isolated branch fix/live-control-preserve-corrupt-state-2026-12-25.
- [x] Added five tests first (missing first-run state, valid enrollment preservation, malformed JSON, invalid shape, non-ENOENT read error), then extracted hardened loader and wired production server to it.
- [x] Only ENOENT initializes empty state; malformed/unreadable/invalid state now refuses startup and leaves original bytes untouched.
- [ ] Verify PR #586 Node service CI run #51729138292; queued at last check.
- [ ] Add fsync/rename/power-loss fault-injection tests for persistState; not done.
- [ ] No Railway deployment/restart/state volume mutation performed.


## 2026-12-25 — inspect CI whole-repository audit artifacts

- [x] Downloaded and inspected friday-whole-repository-source-audit.zip from run #51727944042.
- [x] Source inventory: 1,242 tracked code/config files, 225,905 lines; 646 production Kotlin files passed through the vision text scanner; 43 Python syntax checks and 8 shell syntax checks.
- [x] Parsed audit JSON: 346 heuristic deviations (238 named_wire, 63 flat_threshold, 32 fixed_classification, 13 meaning_arbiter) and 629 observations (314 closed_type, 314 flat_threshold, 1 ownership_naming); 0 model calls, no patch/branch. These are not 346 verified bugs.
- [x] Downloaded and inspected whole-app code trace: 1,277 files / 244,248 lines / 10,278 symbols / 23,670 lexical call edges / 11,944 ambiguous call sites; zero stack-frame occurrences because no failure log was supplied.
- [x] Recorded tool limitations: text audit cannot resolve reachability/call graphs; trace is navigation aid only; source-test map is not coverage; JaCoCo line/branch reports still need review.


## 2026-12-25 — source-to-test mapping audit

- [x] Parsed source-test-map.tsv for all 646 production Kotlin files: 232 filename candidates, 262 symbol-reference candidates, 152 unmapped.
- [x] Flagged high-impact unmapped files for deep assertion review: ObjectiveExecutionWorker, RemoteAndroidDeviceClient, Aarch64AsmModelBackend, UniversalGgufImporter, FridayEngineeringInventoryStore and HumanCore pipeline/state components.
- [ ] Verify each candidate test asserts observable failure/success, and obtain JaCoCo line/branch coverage; not completed. Mapping is heuristic, not proof of no tests or coverage.


## 2026-12-25 — state corruption recovery repair advanced

- [x] PR #586 test-first branch opened; tests initially exposed regex wording mismatch and an existing MCP integration child missing NODE_ENV=test.
- [x] Captured exact failing logs; corrected test regex and set NODE_ENV=test only in the isolated integration child.
- [x] Added initialization marker to distinguish first-run from deleted state; explicit production bootstrap flag; marker file and parent directory fsync.
- [x] Added tests for missing-by-default, explicit first run, missing-after-initialization, malformed marker, marker write/fsync failures.
- [ ] Latest exact-head Node CI run #51730499498 queued; not yet verified.
- [ ] State-file persistence fsync/atomic failure injection not yet implemented.


## 2026-12-25 — PR #585 debug APK artifact inspection

- [x] Inspected exact PR #585 debug job steps: debug APK built, Android lint passed, focused regression suites passed, launcher icon check passed, debug APK artifact uploaded; release signing/build step explicitly skipped.
- [x] Downloaded artifact 17827091338 and inspected APK contents: 284,634,948-byte universal debug APK; embedded runtime ZIP 124.93 MiB / 13,135 entries; arm64 libnode 90.43 MiB; x86_64 libnode 92.48 MiB; ONNX runtime 24.63/29.87 MiB; multiple dex files.
- [x] Confirmed artifact is debug/unverified candidate, not signed release; no phone install.
- [ ] Trace actual runtime dependency closure and reduce APK footprint with optional on-demand runtime/ABI splits; not done.


## 2026-12-25 — PR #586 CI verification

- [x] Latest exact-head Node workflow run #51730794997 passed.
- [x] npm run check passed.
- [x] npm test: 76 tests, 76 passed, 0 failed, 0 skipped.
- [ ] Production Railway deployment and persistent-volume verification remain unperformed (owner approval boundary).
- [ ] Atomic state-file persistState fsync/fault-injection remains open.


- [x] Inspected debug APK aapt badging: package ai.friday.assistant, versionCode 1, versionName 1.0.0-seed, minSdk 26, targetSdk 36, MainActivity launcher, arm64-v8a + x86_64. This is not update-compatible with installed phone versionCode 2590 and is not a release build.


## 2026-12-25 — PR #585 emulator completion and PR #587 QEMU coverage

- [x] PR #585 run #51727944042 all jobs completed successfully.
- [x] Debug APK + Android Lint passed; all 2,655 JVM tests passed.
- [x] Android 15 x86_64 emulator: 137 tests, 136 passed, 0 failed, 1 ignored (explicit ARM64-only sandbox execution assumption).
- [x] Inspected test-result.textproto, per-class HTML report and test-results.log; confirmed skip reason is `Build.SUPPORTED_ABIS.firstOrNull() == arm64-v8a`, not an unexplained skip.
- [x] Confirmed intentional voice process crash/restart test is the sole `FATAL EXCEPTION` marker in emulator log; no unexpected test failure.
- [x] Opened PR #587 to restore the existing QEMU runtime/POINT protocol test suite in CI by installing qemu-user/python3-venv and removing the skip flag; latest run queued at audit snapshot.
- [ ] PR #587 exact-head QEMU CI result not yet verified.
- [ ] Physical ARM64 Galaxy Tab A7 inference execution remains unverified; x86_64 emulator and QEMU are not physical-device acceptance.


- [x] Investigated PR #586 full Android CI failure #51730794998: both APK and emulator jobs failed at `mergeDebugJavaResource` due to the same OSGi manifest and Kotlin test dependency conflicts fixed by PR #585; Node-only suite passed 76/76.
- [x] Copied exact reviewed `mobile/app/build.gradle.kts` prerequisite from PR #585 onto PR #586 branch (commit bd1048af3216f88164e53097e5d14d8ab74b37d1) to unblock full CI without merging either PR.
- [ ] Full Android CI rerun #51735128720 pending.


- [x] Diagnosed PR #587 first QEMU-enabled CI failure #51734866391: Android build failed at duplicate OSGi manifest before QEMU script executed; no QEMU test conclusion can be drawn.
- [x] Copied exact PR #585 `mobile/app/build.gradle.kts` packaging prerequisite onto PR #587 in commit a945d85ce7876fc88a8cb9aea3fd5fd295e7ca81; new run #51738704709 queued.
- [x] PR #586 full Android run #51735128720: debug APK, source audit, runtime preparation, all six JVM shards and aggregation passed; emulator instrumentation still running at this snapshot.
- [x] PR #586 Node-only run #51735128724 passed.

- [x] Added a build-workflow contract regression test on PR #587 to assert QEMU runtime testing is enabled and the skip flag cannot silently return.
- [ ] Exact-head result for new PR #587 regression test and QEMU execution remains pending.


## Correction — QEMU coverage already existed in the Android emulator job

- [x] Inspected both occurrences of the AArch64 worker build step in `.github/workflows/build.yml`; `debug-apk` intentionally skips QEMU to avoid duplication, while `android-emulator` installs qemu-user/python3-venv and runs the full script.
- [x] PR #586 full run #51735128720 proves QEMU: both portable and optimized workers passed GGUF reference/forward-pass fixtures, forced Q4 interleaved kernel, and POINT/HIDDEN worker protocol groups.
- [x] Closed PR #587 unmerged as unnecessary duplicate CI work; its branch-only changes do not affect main.
- [x] PR #586 full Android run #51735128720 completed successfully; 137 emulator tests, 136 passed, 0 failed, 1 ARM64-only test ignored. All JVM shards, source audit, debug APK and Android Lint passed.
- [x] PR #586 Node run #51735128724: 76/76 tests passed.
- [ ] Physical ARM64 Galaxy Tab A7 inference/sandbox acceptance remains unverified.


- [x] Extended PR #586 state persistence: unique exclusive temp file, mode 0600, temp-file fsync, atomic rename, parent-directory fsync, cleanup and durability-uncertain error reporting.
- [x] Added fault-injection tests for fsync/rename order, pre-rename temp cleanup, post-rename directory-fsync failure and real filesystem output.
- [ ] Latest Node CI for persistence extension (head 16d28b5c1fb586cb5d8341679066eee6fce3b246, run #51739596220) queued; not yet verified.
- [ ] Full Android CI rerun after persistence extension not yet started/verified.

- [x] Latest PR #586 Node CI run #51739596220 for head 16d28b5c1fb586cb5d8341679066eee6fce3b246: 80/80 tests passed, 0 failed, 0 skipped; syntax check passed.
- [ ] Latest-head full Android CI #51739596207 queued; earlier full Android success predates durable writer extension.


## 2026-12-25 — fresh physical phone inspection

- [x] Read live connection status and fresh privacy-minimised snapshot; enrolled physical phone connected, app 1.0.1590 / code 2590, source revision 1945e651b43ad4313b62819d86d6bab6286af1b9.
- [x] Read Builder status: blocked by zero configured no-additional-payment cloud resources; local Builder execution/source synthesis disabled; no worker active.
- [x] Read objective ledger: seven objectives, nine phases; zero phase evidence refs; B/C/D/E decomposition retry budget exhausted; zero bounded child tasks.
- [x] Read models status: heuristic fallback only; no model handle loaded; Qwen3-0.6B and Qwen3.5-2B blocked by NAE; captured exact working-set and RAM admission evidence.
- [x] Read diagnostics: one recent resource-exhaustion model-load failure; five process-exit NATIVE_CRASH records (one voice, four OmniRoute); no tombstone stack traces exposed by privacy-bounded tool.
- [x] Read voice/resource telemetry: 13 STT failures, last PLATFORM_RECOGNIZER_ERROR; Shizuku telemetry unavailable; CPU /proc/stat status malformed/unreadable; no PSI sample.
- [ ] Physical-device neural inference/voice quality tests and native-crash tombstone attribution remain unexamined because the current inspection API does not expose those details and no on-device diagnostic file export was available.

- [x] Diagnosed PR #586 latest-head JVM shard 3 failure: Maven Central HTTP 429 while resolving JitPack-only `com.github.Flyfish233:spake2-java:1.0.5`.
- [x] Added repository-routing contract test and filtered `com.github.Flyfish233` out of Maven Central mirror/Central, exclusively into JitPack on PR #586.
- [ ] Exact-head full Android CI #51740917245 and Node CI #51740917228 queued; routing fix not yet verified.

- [x] Compared physical phone source revision to main: main is 9 commits ahead and 0 behind; diff includes canonical and APK-bundled delivery plan changes, consistent with live ledger phase tasks marked STALE_PLAN_CHANGED.


- [x] Re-inspected current PR #542 production wiring: FridayEngine enqueues ResidentModelBootstrapWorker; worker converts/verifies pinned native artifact and admits before shared ModelManager request; NanoAware backend selects exact verified artifact; isolated worker receives that path.
- [x] Added policy regression on PR #542 for proof-backed file-backed memory credit vs unverified raw GGUF, preserving 1,536 MiB Android reserve and 512 MiB worker allowance.
- [x] Corrected stale PR #542 body/audit statement that production conversion was not wired; current branch has source-level integration, main does not.
- [ ] PR #542 exact-head full CI #51741632645 in progress; no physical ARM64 memory/load acceptance.
- [ ] PR #542 remains 13 commits behind main and requires reconciliation/rebase before merge.


## 2026-12-25 — tablet automation stack

- [x] PR #568 exact-head full CI #51677529776: all six JVM shards, source audit, runtime prep, debug APK/Lint/package verification, emulator instrumentation and QEMU worker groups passed.
- [x] Inspected `friday-virtual-phone-evidence` artifact; AndroidJUnitRunner reports 146 tests, one explicit ARM64-only sandbox execution test ignored, zero failures; both ARM64 ELF packaging checks pass.
- [x] Inspected PR #568 scope and updated its body: secure ADB/PAKE/TLS pinning, bounded hierarchy projection, typed batches/postconditions; screenshot export remains blocked.
- [x] Confirmed current physical phone source revision predates remote-ADB implementation; no physical tablet pairing or Claude website workflow verified.
- [x] Identified branch stack: #568 -> #563 -> `feat/business-site-artifacts-20261223`; #563 is dirty, and #577–#579 also depend on that business base.
- [ ] Reconcile business base and remote-ADB stack to current main; do not merge/retarget blindly.
- [ ] Implement privacy-safe screenshot capture/relay and validate with real Claude, only under explicit owner grant.
- [ ] Physical Galaxy Tab A7 pairing, TLS pin persistence/mismatch/revocation, real UI action receipts and end-to-end website flow.

- [x] PR #542 new proof-backed memory admission regression passed in JVM shard 3 of run #51741632645: 600 MiB mapped weight credit only with pinned token; 12 MiB auxiliary anonymous; 2,172 MiB required; unverified/raw profile denied at 2,772 MiB; 1,536 MiB Android reserve preserved.
- [ ] PR #542 full exact-head workflow #51741632645 still in progress.


## 2026-12-25 — Additional PR #586 integrity fixes and QEMU coverage correction

- [x] Reviewed complete `state-store.js` and state-store tests on PR #586 branch.
- [x] Found parse-valid `{}` / missing `devices` registry still normalized to empty device map; added test-first regression and required `devices` object.
- [x] Found first-run bootstrap marker was created without durable `state.json`; added durable empty-state persistence before marker and second-start regression.
- [x] Latest exact-head Node run #51746930583: 81 tests, 81 passed, 0 failed, 0 skipped.
- [ ] Latest exact-head full Android run #51746930543 was queued at last check; awaiting result.
- [x] Corrected previous QEMU diagnosis: PR #586 run #51735128720 emulator job executed both AArch64 worker test groups under qemu-aarch64; each reports `worker_test: all groups passed` and POINT fixture comparisons passed.
- [x] PR #587 closed without merge as redundant; QEMU suite already executes in emulator job; no workflow modification needed.
- [ ] Physical Galaxy Tab A7 AArch64 runtime proof remains unverified.
- [ ] Production Railway deployment and real persistent-volume state acceptance remain unperformed (owner approval boundary).


## 2026-12-25 — Tablet screenshot MCP delivery and PR stack audit

- [x] Inspected PR #568 Android ADB screenshot capture, batch executor privacy/stability gates, and MCP server response path.
- [x] Found screenshot was serialized as Base64 inside JSON text, not returned as native MCP image content.
- [x] Added native MCP image-block transform + strict 20 KiB/JPEG/Base64/dimension validation + three Node regression tests on PR #568 branch.
- [x] Exact-head service CI #51747590220 passed: 76/76 tests, 0 failed, 0 skipped.
- [ ] Actual Claude client rendering of image block remains unverified.
- [ ] Physical Galaxy Tab A7 screenshot/action workflow remains unverified.
- [x] Confirmed PR #568 is stacked on PR #563 branch, not main; its recorded base SHA is six commits behind PR #563 head. PR #563 is based on `feat/business-site-artifacts-20261223` and reports mergeable=false/dirty.
- [ ] Reconcile the business-artifact → remote-ADB → perception/action stack onto current main before integration; do not merge #568 independently.


- [x] Inspected PR #556/#563/#564/#568 dependency chain; recorded stacked integration order and stale base snapshots in findings report.
- [ ] Rebase/reconcile PR #563 onto current #556 head and PR #568 onto current #563 head; no merge performed.


## 2026-12-25 — Production Live Control read-only inspection

- [x] Inspected Railway production environment and service configuration; live/online 1/1, no pending changes, no recent failures/warnings.
- [x] Confirmed `friday-inspection-state` 500 MB volume mounted at `/data`; separate OmniRoute volume unmounted.
- [x] Confirmed latest deployment commit `1945e651...` (2026-12-23), not latest main.
- [x] Listed service-volume backups: zero backups, zero schedules.
- [x] Listed service variable names without reading values; legacy `CONTROL_PLANE_API_KEY` and `CONTROL_PLANE_TUNNEL_ID` names remain.
- [ ] Actual `/data/state.json` bytes and marker state are inaccessible through the available connector; not examined.
- [ ] Production deploy of PR #586 withheld until verified state recovery copy / owner-reviewed recovery procedure exists; no paid backup feature used.


## 2026-12-25 — Physical phone inspection via Live Control v2

- [x] Read live phone status: enrolled/connected, fresh snapshot, app 1.0.1590 / versionCode 2590 / Android API 34 / source revision 1945e651.
- [x] Read privacy-minimised inspection snapshot: backend `aarch64.asm.nano`, model runtime service-ready but no model loaded, active provider heuristic fallback.
- [x] Read `models.status`: Qwen3.5-2B preflight blocked at 3,526 MB required vs 2,228 MB available; Qwen3-0.6B blocked at 2,507 MB vs 2,225 MB available; effective headroom after reserves 170 MB.
- [x] Read classified `diagnostics.failures`: one recent ModelManager `RESOURCE_EXHAUSTION` model-load failure, retryable.
- [x] Read process-exit summary: five retained `NATIVE_CRASH` exits (one voice, four OmniRoute); no low-memory classification in those five.
- [x] Read bounded diagnostics status: 10 crash records total; 13 STT failures, last `PLATFORM_RECOGNIZER_ERROR`; voice lifecycle 4 accepted/4 replies delivered.
- [x] Read runtime status and queue integrity: no external provider runtime connection; engineering ledger VERIFIED, 2,125 completed, zero pending/quarantined.
- [ ] No model was loaded; no device settings, memory reserves, app source, or production data were changed.


- [x] Compared physical phone version/source (1.0.1590 / 2590 / 1945e651) with current main (e82e437) and latest published release (1.0.1178, 2026-12-07, target fae62552); recorded updater “up to date” semantics gap.
- [ ] Trace installed 1.0.1590 artifact provenance/signature and reconcile updater channel against current main and published release.


- [x] Tightened screenshot MCP image validator with JPEG SOI/EOI signature checks; test-first non-JPEG regression added.
- [x] Exact-head Node CI #51748559409 passed 76/76 tests, 0 failures, 0 skipped.


- [x] Inspected physical phone v4 engineering capability manifest: no `remote_tablet.status` or `remote_tablet.batch` operations are exposed by installed app; `runtime_availability_verified=false`.
- [ ] Ship and verify remote-tablet operation manifest + phone runtime only after stack rebase, physical Tab A7 pairing and action acceptance.


- [x] Read physical phone `objectives.status`: 7 objectives, 9 phases, 69 tasks; all 9 phases reassessment required, zero evidence refs/verified timestamps; B–E blocked after six free Builder resource retries; task listing truncated.
- [x] Read physical phone `builder.status`: no cloud resources, no local execution, no active worker, periodic work merely enqueued, execution BLOCKED by `no_cloud_builder_resource_available`.
- [ ] Inspect all 69 phone-side tasks individually; status result was truncated.
- [ ] Reconcile the stale phone plan/source revision and recover stale tasks after approved Builder resource path exists.


- [x] Read phone `tasks.list`: 5 local inbox entries (4 completed, 1 failed), all external-agent proposal reviews; confirmed operation semantics explicitly do not prove code/build/test/release/deployment.


- [x] Located signed-release workflow #51220180431 for installed source commit 1945e651; artifact 17616825122 downloaded and inspected.
- [x] Verified artifact SHA-256 against release metadata; `apksigner verify` succeeded in workflow log with pinned certificate SHA-256 matching metadata.
- [x] Confirmed signed artifact package/version/source match physical phone report: ai.friday.assistant / 1.0.1590 / versionCode 2590 / commit 1945e651.
- [x] Inspected signed APK size and largest assets; confirmed no `libfriday_llama_b12971.so` or llama/ggml JNI library, only existing AArch64 ASM workers.
- [ ] Direct installed-device certificate fingerprint / byte-for-byte APK identity not available; matching version/source and signed artifact are strong but not conclusive proof.
- [x] Confirmed signed artifact is not a published GitHub release; latest published release still 1.0.1178.


## 2026-12-25 — corrected AArch64 coverage and state persistence queue regression

- [x] Inspected PR #586 emulator job logs: `qemu-user` installed; both portable and optimized AArch64 worker suites executed; GGUF reference and POINT fixtures passed; `worker_test: all groups passed` for both configurations.
- [x] Confirmed PR #587's proposed QEMU change duplicated existing emulator-job coverage; PR #587 closed without merge. The standalone debug-APK job's skip flag does not disable emulator-job QEMU tests.
- [x] Inspected all five `persistState()` call sites; each awaits the result.
- [x] Added test-first regression for serial persistence queue recovery after a failed save; helper now absorbs prior rejection only in internal queue tail while returning each operation's own promise.
- [x] Live Control Node workflow run #51764216797: 82 tests, 82 passed, 0 failed, 0 skipped.
- [ ] Full Android/build workflow #51764216805 on exact head `0bde3651d30a1f4f1cbd65524d5f01a555486fc7` is in progress; await result before marking complete.
- [ ] Production Railway volume crash/power-loss test and deployment remain unperformed.


## 2026-12-25 — fresh live phone and Builder/model admission inspection

- [x] Live Inspection status confirms enrolled phone connected, not revoked, fresh snapshot; app 1.0.1590 / versionCode 2590 / source `1945e651b43ad4313b62819d86d6bab6286af1b9`.
- [x] Fresh privacy-minimized phone snapshot retrieved; no conversations, transcripts, personal files or credentials returned.
- [x] Fresh `models.status`: active provider HEURISTIC; no neural backend handle loaded; 0 MB effective admission headroom; thermal critical level 2; battery 43%, not charging; ~1.2 GB raw available RAM; no recent OOM kills.
- [x] Model preflight confirms Qwen3 0.6B requires 2,507 MB at 4k context; Qwen3.5-2B requires 3,526 MB. No model load or reserve bypass attempted.
- [x] Fresh `builder.status`: no eligible cloud resources, local execution/source synthesis disabled, worker inactive, Builder blocked; objective ledger 7 objectives / 9 phases / 69 tasks / 0 decomposed child tasks / 6 queued parent tasks / zero phase evidence refs.
- [x] Fresh diagnostics: Shizuku app readiness true but kernel telemetry unavailable, CPU `/proc/stat` unreadable/malformed, PSI unavailable; 13 STT failures, 5 historical native process exits. No device mutations performed.
- [ ] Diagnose why Shizuku kernel telemetry does not reach the current model admission snapshot; inspect binding, UserService read result and persisted snapshot lifecycle before changing code.
- [ ] Establish a zero-additional-cost Builder execution resource or safe local task decomposition path; do not enable unauthorized local Builder inference or assume external subscription/API access.


- [x] Traced Shizuku application-context lifecycle: `FridayApplication` called `ShizukuBridge.init()` without context; `scheduleUserServiceBind()` refuses to bind when its stored application context is null; Activity resume binds separately.
- [x] Opened PR #589 to pass `this@FridayApplication` into `ShizukuBridge.init` and add a source-contract regression test first.
- [ ] PR #589 CI pending; no claim that the live phone telemetry is repaired until candidate installation and fresh snapshot.


- [x] Rechecked active tablet/native/NOCA PRs #564, #566, #567 and #568: exact-head full workflow checks all passed; all remain draft/unmerged.
- [x] Rechecked supervisor PR #581: exact-head full Android and Node checks passed; remains draft/unmerged.
- [x] Rechecked collaboration PR #582: initial run #51686801609 passed JVM/source audit but failed APK/emulator on the known OSGi/Kotlin packaging conflicts; copied exact PR #585 Gradle prerequisite onto its branch.
- [ ] PR #582 full rerun #51765500149 pending.
- [ ] PR #589 full workflow #51765187463 pending.
- [ ] PR #586 full Android/build #51764216805 pending.


- [x] PR #586 latest full workflow #51764216805: whole-repository source inventory/Kotlin vision audit passed; all six JVM shards passed; aggregate JVM evidence job passed. Android runtime preparation remains in progress, so debug APK/emulator/signing gates have not started.
- [ ] Await remaining runtime preparation and dependent Android jobs before marking exact-head full verification complete.


## 2026-12-25 — PR586 full pass and exact packaging prerequisite correction

- [x] PR #586 exact-head full Android run #51764216805 passed: all six JVM shards, aggregate 2,655/2,655 tests, source audit, runtime prep, disposable emulator instrumentation, debug APK, lint and test APK packaging.
- [x] PR #586 Live Control Node run #51764216797 passed 82/82 tests.
- [x] PR #589 run #51765187463 diagnosed: duplicate OSGi manifest remains because previous Gradle prerequisite copy was stale/partial. Exact current PR #585 build file copied to PR #589 in `e504392d6d2ab09b995ab33c5ddd1aa05ae5fcc4`; new full run #51769373485 queued.
- [x] PR #582 run #51765500149 diagnosed: same stale/partial Gradle prerequisite plus Maven Central HTTP 429 for `spake2-java:1.0.5` in JVM shard 4. Exact current PR #585 build file copied in `990166d7b0dac5c0e56f09ea747f08180f965124`; new full run #51769380827 queued.
- [x] Updated PR descriptions and audit findings with the precise failures and corrections; no merge/release.
- [ ] Await PR #589 and #582 reruns; ensure all six shards execute (not just pass aggregate from five).
- [ ] Physical device installation and telemetry validation remain unperformed.


- [x] Confirmed main's OpenCode Builder workflow sends prompts/source to OVH hosted inference through a local proxy; identified policy violation under current zero-cloud constraint.
- [x] Reviewed PR #526 and found it bundles the Builder security change with 60+ unrelated business, Claude companion, MCP, updater, textbook/OCR and plan changes; not mergeable. Did not merge or cherry-pick the broad branch.
- [x] Extracted only hosted Builder shutdown into focused draft PR #590: workflow hard-disable, policy notice, removal of OVH proxy/tests, CI policy regression test.
- [ ] PR #590 exact-head CI run #51769878205 pending.
- [ ] In-app Builder still cloud-only; separate safe local decomposition/synthesis design and execution proof remains outstanding.


- [x] Inspected Kadb 1.3.0 published POM: runtime dependency `com.github.Flyfish233:spake2-java:1.0.5` is pulled into app via `implementation("com.flyfishxu:kadb:1.3.0")`.
- [x] Inspected exact upstream `Flyfish233/spake2-java` tag 1.0.5 LICENSE and README: GPL-3.0; README credits GPL-3.0-derived Curve25519-java methods. Current master has changed license text to LGPL-3.0, but pinned artifact tag remains GPL-3.0.
- [x] Confirmed Friday GitHub repository metadata reports `license: null`.
- [ ] Full dependency graph/license/SBOM inventory and distribution compatibility review remain outstanding; do not claim legal conclusions.


- [x] Diagnosed repeated Maven Central HTTP 429 for JitPack-only SPAKE2 transitive artifact in PR #589.
- [x] Opened focused PR #591 with exclusive Gradle repository routing for `com.github.Flyfish233` to JitPack and regression test.
- [x] Carried exact settings/test repair to PR #582 and #589 branches.
- [ ] Exact-head runs #51770397758 (PR591), #51770442542 (PR589), #51770449993 (PR582) pending.


- [x] Re-inspected production tablet path in PR #563/#568: Kadb ADB shell input, uiautomator dump hierarchy, action postcondition polling, compact projection and transport-independent policy reachability.
- [x] Found current production scope restricted to Chrome + `aistudio.google.com`; other apps/sites are not supported by the live executor despite generic tap/type/swipe primitives.
- [x] Found text-entry performance defect: separate `adb.shell()` call per 120-character chunk. Repaired on PR #568 with one bounded shell stream per text entry; added seven regression cases.
- [x] Added per-action `elapsed_ms` receipts to PR #568 for future on-device performance measurement.
- [x] Independently compiled and ran pure Kotlin encoder checks in container: 7/7 passed.
- [ ] PR #568 exact-head full CI #51776698673 and Live Control #51776698560 pending.
- [ ] Physical phone tunnel currently unavailable (`Tunnel-client has not been seen for 300 seconds`); actual Galaxy Tab pairing, taps, text entry, swipe/scroll and latency benchmarks remain not examined.
- [ ] General owner-approved app/domain scopes and tablet-resident event-driven accessibility companion remain unimplemented.


- [x] Diagnosed PR #568 synthetic merge compile failure: latest base branch had added TapLabel/TypeFocused cases; stale requireAiStudioContext references survived in merge result.
- [x] Reconciled PR #568 with latest PR #563 base using a two-parent merge commit; PR now mergeable=true / unstable pending CI.
- [x] Added owner-approved app scopes, generic HTTPS navigation with AI Studio block, exact-label tap, focused typing, semantic scroll, single-shell text entry and elapsed action receipts.
- [x] Local pure Kotlin checks: encoder 7/7; app scope and URL policy 8/8.
- [ ] Exact merged-head CI #51778798696 and Live Control #51778798690 pending.
- [ ] Physical phone/tablet tunnel unavailable; physical actions and p50/p95 latency remain not examined.


## 2026-12-25 — Tablet runtime exact-head regression and live-device boundary recheck

- [x] Re-read PR #568 exact-head production text path. `RemoteAdbKadbTransport.type()` calls `RemoteAdbInputTextEncoder.shellCommand(text)` once, so the previous per-120-character ADB shell stream bottleneck is removed in this branch; no claim about measured physical latency.
- [x] Reproduced the remaining encoder test mismatch by source inspection: the test expected literal spaces, while Android `input text` requires spaces encoded as `%s`. Corrected the fixture without weakening shell quoting or production validation; current PR #568 head `b0728527cfa281077617ce48177072dfc490c53`.
- [x] Corrected earlier incomplete diagnosis in PR #568 discussion; the remaining mismatch was encoded-space expectation, not an additional backslash defect.
- [x] Exact-head full Android workflow #51797964351 is running; Live Control workflow #51797964225 passed. JVM shards/source audit/runtime prep were in progress at last inspection. No full-pass claim.
- [x] Rechecked PR dependency chain: #568 is based on #563's branch; #563 is based on `feat/business-site-artifacts-20261223` and currently reports mergeable=false; #564 is a separate sibling policy PR on the same base. No PR merged.
- [x] Re-read #563 TLS trust implementation: custom `X509ExtendedTrustManager` calls the peer verifier in both SSLSocket and SSLEngine handshake callbacks; missing peer identity/certificate and pin mismatch throw CertificateException. Source review only; no physical handshake acceptance.
- [x] Fresh Live Control snapshot: enrolled phone remains app 1.0.1590 / versionCode 2590 / source `1945e651b43ad4313b62819d86d6bab6286af1b9`, not the tablet branch. Packaged manifest says runtime availability unverified and exposes no tablet-specific operation in the installed phone's typed operation list.
- [ ] Physical Galaxy Tab A7 is not enrolled/reachable through available Live Control tools; no physical pairing, screenshot, tap, type, swipe, scroll or latency test performed.
- [ ] Need resolve #563 mergeability/base conflicts and verify complete TLS handshake against a real tablet before treating the transport as production-ready.
- [ ] Exact-head #568 full Android workflow #51797964351 must pass before further integration; physical-device acceptance remains a separate release gate.


## 2026-12-25 — JUnit artifact-level diagnosis and corrected Kotlin escaping fixture

- [x] Downloaded and inspected exact JUnit XML artifact `friday-jvm-junit-4` (artifact 17853542027) from workflow #51797964351 rather than relying on truncated Gradle logs.
- [x] Confirmed shard 4 executed 458 tests: 457 passed, 1 failed. Sole failure: `RemoteAdbInputTextEncoderTest.shellMetacharactersAndQuotesRemainInsideSingleQuotedArguments`.
- [x] JUnit XML showed expected output `input text 'a''';...` but actual output `input text 'a'\\'';...`. Root cause: Kotlin interpreted the single-backslash apostrophe escape in the expected string and removed the literal backslash. Earlier diagnoses blaming only spaces/%s were incomplete and are explicitly corrected in PR #568 discussion.
- [x] Updated the assertion to concatenate a separately escaped Kotlin fragment so the expected runtime string contains the literal POSIX quote-escape backslash. Commit `fa100e5a5945fdd90948dcfccf68b63c13c4a316`. Production encoder unchanged.
- [ ] New exact-head CI not triggered by the connector's GitHub file-write commit. Available GitHub Actions integration exposes rerun operations but no workflow-dispatch action; rerunning the prior run would test the old SHA and is not acceptable evidence. Latest fix remains unverified until a workflow runs against exact head.
- [x] Fast Anything current public docs reviewed: deterministic workload required; win requires output/check equivalence and a timing gain beyond noise, with 95% lower confidence bound and memory budget; MCP binds to a project and tools execute workloads with caller permissions. Treat as isolated engineering tool, not Android runtime component.
- [ ] Do not install Fast Anything blindly on Android. Its current documented Node 24.14+ and platform worker prerequisites are host-tool requirements; physical Android profiling remains Android Macrobenchmark/Perfetto plus device measurements.


## 2026-12-25 — Branch topology and installed-phone capability boundary

- [x] Compared #563's head `feat/galaxy-tab-remote-adb-20261223` against its base `feat/business-site-artifacts-20261223`: branches are diverged, 153 commits ahead and 26 behind (merge base `27230e6e87bcb00966f92aeaaa6e3cac8d74b832`). This explains why mergeability cannot be assumed; exact conflicting hunks were not returned by the compare summary. Do not retarget or merge blindly.
- [x] Compared the #563 base branch against main: `feat/business-site-artifacts-20261223` is 190 commits ahead and 8 behind main (merge base `542380d87a87bb94c3b53b98663d764a178475eb`). Tablet work is stacked on a materially diverged business branch, creating integration and conflict risk.
- [x] Fresh installed-phone typed capability manifest v4: source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`; `runtime_availability_verified=false`. It exposes generic phone `ui.snapshot` and `ui.act` under ENGINEERING_CONTROL_AND_FRIDAY_PACKAGE_SCOPE, but no remote-tablet target selection/pairing/screenshot/action operations. Thus generic phone UI control is not evidence of Galaxy Tab control.
- [x] Manifest says cloud reasoning provider configured=false; offline model installed_and_loaded=false; self-rebuild arbitrary Android source false; physical device install verified=false; physical device task ingress verified=false. Live snapshot confirms inference service ready but no active model, voice host ready but only four delivered replies from 115 voice-turn events and 13 STT failures. These are current device observations, not acceptance of the tablet branch.
- [ ] Physical Tab A7 remains not enrolled/reachable via available tools. Need add explicit tablet target transport to installed production composition, then real pairing and action receipts.


## 2026-12-25 21:xx local — exact-head CI and updater instrumentation regression

- [x] Exact-head PR #568 workflow #51806721222 ran against `fa100e5a5945fdd90948dcfccf68b63c13c4a316`: all six JVM shards passed; aggregate JVM evidence passed; debug APK assembly passed; Live Control v2 #51806721236 passed.
- [x] The previous shell-escape failure is resolved at exact head: 6/6 JVM shards green. This is the first verified result for the corrected Kotlin assertion.
- [x] Disposable Android instrumentation job booted the emulator and executed the suite, but failed one unrelated updater instrumentation test: `FridayUpdateStateInstrumentedTest.newerInstalledVersionSupersedesOlderPendingCandidate`, assertion expected progress phase `current`, observed `failed`. The failure is not a tablet action test. One unrelated AArch64 worker instrumentation test was skipped; 147 tests were reported, 1 skip and 1 failure.
- [x] Re-ran only the failing instrumentation job `160165921477` against the same immutable head to determine repeatability. Rerun is in progress at last check; no result yet.
- [ ] Diagnose whether updater failure is a real version-classification defect or test-state contamination. Test manipulates shared preferences/files in the same app package; inspect exact runner ordering and artifact XML before changing production logic.
- [x] Updated branch topology measurement: #563 head compared directly with main is 317 commits ahead and 8 behind, because it is stacked on a business branch already 190 ahead / 8 behind main. #563 vs its immediate business base remains 153 ahead / 26 behind. The 317-commit integration surface makes direct retargeting/merging unsafe without dependency decomposition.
- [x] Fast Anything current npm page now reports V4.0.1, published 20 hours ago at search time, requiring Node 24.14+ and Git; V3 removed `scan --android`. V4 is host-side workload optimization, not an Android runtime or tablet profiler. Correct earlier stale 3.1.0/V3.2 claims; do not integrate an old CLI command or claim Android support.
- [ ] Next integration step: identify minimum commit/file dependency set from #563/#564/#568 and rebuild a clean stack from a current main base, preserving the ADB library license and business work separately. No rebase/retarget/merge performed yet.


## 2026-12-25 — Full tablet PR stack topology recheck

- [x] PR #564 head compared directly with main: 173 commits ahead, 8 behind, 35 changed files. It is also stacked on the same diverged business branch; do not merge/retarget without extracting its independent delta.
- [x] PR #568 head compared with its declared base (#563 branch): 131 commits ahead, 0 behind, 35 changed files. #568's branch is therefore a long-lived stack, not a small one-commit child. Its PR file list must be compared against #563 to identify truly incremental files; the branch should not be treated as an independent patch.
- [x] PR #564 exact head had successful build workflow #51520331187; this is source/CI evidence only and does not establish its old policy-only scope as physical tablet control.
- [ ] Need produce a minimal, reviewable integration stack based on current main. Current GitHub connector has Git object/branch operations but no native rebase/cherry-pick; any tree-based reconstruction must preserve concurrent main changes and cannot simply copy whole stale files.


## 2026-12-26 — Physical-test preparation and hard readiness boundary

- [x] PR #568 exact code head `fa100e5a5945fdd90948dcfccf68b63c13c4a316`, workflow #51806721222, rechecked: all six JVM shards passed; disposable Android instrumentation passed; debug APK and verified debug test APK packaging passed; whole-repository source inventory passed; Live Control v2 passed. The previous updater instrumentation failure was resolved in the successful rerun; this supersedes the earlier in-progress note.
- [x] Workflow artifact inventory confirms `friday-verified-debug-test-apk` artifact ID `17868655664`, 273,594,340 bytes, not expired at inspection. It is a debug/test artifact; workflow's `Enforce full verification before mainline signing` step was skipped. This is not a production-signed release and is not an installed physical-phone build.
- [x] Added owner-supervised physical acceptance runbook `docs/testing/REMOTE_TABLET_PHYSICAL_ACCEPTANCE.md` on #568 branch, commit `47420433821adad35ad1314191496cde9b2804b8`. It covers pairing, pinned reconnect, safe test actions, receipt requirements, performance sampling, revocation and hard-stop conditions.
- [x] The runbook-only commit did not trigger a new Actions run (no push or pull_request run returned for exact SHA). Code CI evidence therefore remains tied to code head `fa100e5...`; documentation commit itself is not claimed CI-tested.
- [x] Fresh enrolled phone inspection: connected and snapshot fresh, but installed app remains `1.0.1590`, versionCode `2590`, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`. Live typed operation manifest is v4 and has generic Friday `ui.snapshot/ui.act`, but no remote-tablet operations. Thus tablet runtime is not installed/reachable from the phone's current production build.
- [x] Latest #568 branch compared directly with main: 449 commits ahead, 8 behind, 125 changed files. It is not a safe candidate for direct merge. Earlier 131-ahead figure was only relative to #563's declared base and understated the full inherited branch history.
- [ ] No physical Galaxy Tab A7 pairing, TLS handshake, pin-mismatch rejection, UI snapshot, screenshot, tap/type/swipe/scroll, reconnect, revocation or p50/p95 latency has been tested. Runbook is preparation only.
- [ ] No clean current-main tablet integration branch exists yet. Existing #563/#564/#568 branch stack includes unrelated business changes; do not merge as-is. Need isolate the ADB library + production wiring + Live Control server contract into a fresh main-based branch, preserve plan parity, run full CI, then install the resulting debug build on phone.
- [ ] A critical transport trust boundary still requires explicit physical negative test: TLS trust manager source is custom and rejects missing peer context / mismatched pin, but emulator tests do not prove actual ADB pairing and certificate pin continuity on the target Android release.
