# Friday next-update coverage ledger

Audit branch: `audit/next-update-coverage-20261228`
Audit date: 2026-12-28
Repository: `mhw77655-hue/Friday`
Baseline main SHA: `2e85de8650fbf2725282bfc9d870f34997e25049`

This is a live coverage ledger, not a completion claim. Status meanings:
- **FOUND** — the item exists in the live repository/system.
- **EXAMINED** — the relevant current source/evidence was inspected in this audit.
- **PARTIAL** — some evidence was inspected; full scope remains open.
- **NOT EXAMINED** — not inspected in this audit, with reason.
- **BLOCKED** — an attempted verification could not be completed; exact reason recorded.

## Repository and authority

| Area | Status | Evidence / reason |
|---|---|---|
| Repository metadata and default branch | FOUND / EXAMINED | GitHub repository `mhw77655-hue/Friday`; default branch `main`; private repository; connected account has push/admin permissions. |
| Canonical delivery plan | FOUND / PARTIAL | `.ralph/FRIDAY_DELIVERY_PLAN.md`, 5,545 lines. Read latest delivery section (30) and latest owner correction (52) plus selected preceding context; entire plan not yet re-read in this audit. |
| AGENTS.md | FOUND / PARTIAL | Read authority, git, verification, product and owner-correction rules. Remaining file sections not exhaustively checked. |
| VISION.md | FOUND / PARTIAL | Read product definition and development requirements. Full file not yet exhaustively checked. |
| OWNER_WORDS.md | FOUND / PARTIAL | Read provenance rules and initial owner-authored excerpts. Full file not yet exhaustively checked. |
| README.md | FOUND / EXAMINED | Read project identity, Android source path, build commands and core architecture links. |
| Objective ledger and all supporting plans/specs | FOUND / NOT EXAMINED | Canonical path(s) and full inventory not established yet. GitHub code search did not return indexed results for "objective ledger"; directory inventory remains required. |
| Repository structure, dependencies, licenses, history bloat | FOUND / NOT EXAMINED | No full tree/dependency/license/history audit completed. |
| Default branch latest commit | FOUND / EXAMINED | Audit baseline is `2e85de8650fbf2725282bfc9d870f34997e25049`; it includes the two REA workflow commits recorded below. |
| All branches | FOUND / PARTIAL | First 100 branch names enumerated; pagination cursor remained, so additional branches are NOT EXAMINED. |
| All PRs, comments, closed PRs, releases and artifacts | FOUND / NOT EXAMINED | Search snapshot showed 51 open PRs. Full pagination, closed PRs, comment threads, release/artifact enumeration not completed. |

## Product / workstream evidence

| Workstream | Status | Evidence / reason |
|---|---|---|
| Integrated release coordinator | FOUND / EXAMINED | Issue #617 body inspected. It defines one integrated update and explicit acceptance gates. |
| REA/self-repair | FOUND / PARTIAL | Issue #175 inspected. Live Builder → REA → isolated sandbox → independent evidence → repair/promotion still not proven end-to-end. |
| Recursive engineering learning | FOUND / PARTIAL | Issue #616 inspected in part. Full body and production reachability audit remain. |
| Business workspace | FOUND / PARTIAL | Issues #555/#556 and PRs #553/#577–#579 inspected in part. PR #553 is closed unmerged; #577–#579 are open and stacked on a site-artifact branch. End-to-end business acceptance not established. |
| AI council / consumer relay | FOUND / PARTIAL | PR #595/#596 inspected. Both are design-level drafts; no actual cross-provider consumer-session automation is established. |
| Tablet control | FOUND / PARTIAL | Issue #611 inspected; current installed phone was historically older than tablet handler. Physical Tab A7 state and acceptance not inspected in this audit. |
| Model admission / native crashes | FOUND / PARTIAL | Issues #609/#614 inspected. Historical phone evidence exists; fresh device state and exact reproduction not inspected in this audit. |
| Claude GitHub capabilities | FOUND / PARTIAL | Issue #615 and PR #556 inspected. Installed-phone acceptance remains unverified in this audit. |
| OmniRoute and specialist distillation | FOUND / NOT EXAMINED | No implementation inventory, training dataset, model evaluation, or local specialist integration inspected in this audit. |
| Business external delivery / payments | FOUND / NOT EXAMINED | No configured provider or real external action receipt examined. |
| Physical phone / Tab A7 | FOUND / NOT EXAMINED | No connected-device telemetry, crash logs, installed version, pairing state or physical action test executed in this audit. |
| Current published release and signing lineage | FOUND / NOT EXAMINED | No fresh release enumeration or signing/artifact verification performed in this audit. |

## Pull requests inspected

| PR | Status observed | What was inspected |
|---|---|---|
| #523 | OPEN, DRAFT, NOT MERGED | PR description and partial diff; owner no-merge restriction preserved due Q8_0 memory-accounting undercount. |
| #553 | CLOSED, NOT MERGED | Metadata and business MCP scope; not accepted. |
| #595 | OPEN, DRAFT | Collaboration protocol diff; documentation only. |
| #596 | OPEN, DRAFT | Consumer chat relay design; no runtime relay. |
| #608 | CLOSED, NOT MERGED | Failure-family helper diff; no longer an active open PR. |
| #610 | CLOSED, MERGED | Builder ChatGPT-plan provider route; merge is not proof of eligible account resource/consent or real worker execution. |
| #625 | OPEN | Full CI job/step summaries inspected; all reported jobs passed, including six JVM shards, Android phone twin, debug APK and source inventory. No signed release or physical acceptance. |
| #628 | OPEN | Full relevant workflow diff, failed CI job and logs inspected. Candidate sandbox built; REA investigation was skipped because provider doctor ran in the same shell before GITHUB_ENV was applied. Independent verifier failed because full REA artifact was absent. |
| #629 | OPEN | Full CI job/step summaries inspected; all reported jobs passed, including six JVM shards, phone twin, debug APK, source inventory and lint. No signed release or physical acceptance. |
| #577–#579 | OPEN, DRAFT | Metadata and current stacked base inspected; exact integrated-head verification and business workflow acceptance not performed. |

## Verified workflow evidence

| Run | Candidate | Result | Qualification |
|---|---|---|---|
| 52179282749 | PR #625 head `93f79c202ac1b4fbaf0b19fbacb99919bac43c31` | PASS | Source inventory, six JVM shards, emulator phone twin, debug APK, lint and workflow validation all reported success. Not production-signed or physically accepted. |
| 52177392776 | PR #629 head `48ba2baa125444f33cb8e286498616b1fe4c5143` | PASS | Source inventory, six JVM shards, emulator phone twin, debug APK, lint and workflow validation all reported success. Not production-signed or physically accepted. |
| 52177191176 | PR #628 head `061c96d43a044f5fd3c8c7648704a8ead0392cf2` | FAIL | Candidate build passed; pinned REA provider health check failed; REA inspection skipped; independent evidence job failed on missing `friday-candidate-rea-evidence-52177191176`. Exact logs examined. |

## Changes made during this audit

1. Main commit `330b93c9aee74d6ddd4dbdff14da01df53862b05` changed `.github/workflows/candidate-sandbox.yml`: separated REA provider installation from the doctor step so `GITHUB_ENV` is applied before provider readiness is checked.
2. Main commit `2e85de8650fbf2725282bfc9d870f34997e25049` added `.github/workflows/candidate-sandbox-rea-contract.yml` from the existing PR #628 candidate to preserve exact-candidate REA evidence as a contract.
3. PR #628 branch commit `9d63a6d0d04352a94a185e8bad243d99893f79a3` received the same workflow correction so its PR validation can exercise the fix.

**Verification status of these changes:** SOURCE-CHANGED, NOT CI-VERIFIED. GitHub connector run lookup returned no workflow runs for these newly created commits; this audit has no workflow-dispatch action available. Do not claim the fix works until the exact new head runs the contract and uploads the expected evidence artifact.

## Explicitly not examined / next audit actions

- Complete all 5,545 lines of the canonical plan and every supporting plan/spec/decision/ledger.
- Enumerate all branches (continue from the returned pagination cursor), all 51+ open PRs, all closed PRs, issues, comments, workflows, recent runs, artifacts and releases.
- Inventory each Android module, service, package, source directory, manifest, permission, resource, asset, dependency and test.
- Identify every test's assertion and whether it can fail; map production entry-point reachability.
- Reconcile #625/#629 with the current main SHA before any integration decision.
- Verify #628 corrected workflow on a fresh exact head; diagnose any new failure from logs, not assumptions.
- Inspect business site artifact storage, preview, export, QA and consent in production paths; prove a complete workflow.
- Inspect provider-neutral task/mailbox/agent gateway and Obsidian access through Friday; do not create a parallel memory authority.
- Inspect trace recording, dataset filtering, distillation training and OmniRoute routing; benchmark a first specialist on held-out tasks.
- Inspect current phone and tablet only through authorized live telemetry; physical action tests require actual connected devices and explicit grants.
- Verify signed release workflow, signer lineage, monotonic versionCode, digest, rollback and exact artifact provenance.


---

## 2026-12-29 live-system delta

Audit date: 2026-12-29
Current main SHA at inspection: `bd506f7bc49ae48ede967908a5db7360c727f862`
This delta does not replace the incomplete full-inventory work above.

### Repository / plans / objectives

| Area | Status | Evidence / reason |
|---|---|---|
| Current main | FOUND / EXAMINED | `main` resolved to `bd506f7bc49ae48ede967908a5db7360c727f862` during this inspection. Recheck before merge/promotion. |
| Canonical delivery plan | FOUND / PARTIAL | Current `.ralph/FRIDAY_DELIVERY_PLAN.md` (approx. 816 KB) heading inventory extracted; current 9-workstream scope and recent 2026-12-28/29 sections read. Full body of all historical sections not line-by-line reviewed. |
| Vision | FOUND / PARTIAL | `.ralph/VISION.md` read through its current top-level product definition and selected corrections; full 30 KB file not exhaustively read. |
| Full-inspection objective | FOUND / PARTIAL | `.ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md` read. It remains explicitly In progress and requires full GitHub inventory, source/test reachability, coverage ledger, deployed MCP health and post-install inspection. |
| Product contract | FOUND / PARTIAL | `docs/FRIDAY_VISION_CONTRACT.md` headings and leading requirements read; not every section exhaustively reviewed. |
| REA architecture | FOUND / PARTIAL | `docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md` read in part. It explicitly requires the real upstream `morluto/rea` / `rea-agents` tool, catalog-driven target discovery, immutable artifact provenance, independent implementation and verification. |
| AI council setup | FOUND / PARTIAL | `docs/FRIDAY_AI_COUNCIL_MCP_SETUP.md` read. It distinguishes configured routes from real provider sessions; Antigravity/Gemini DCR and real provider round trips remain pending. |
| Remote tablet plan | FOUND / PARTIAL | `docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md` read. Physical Tab A7 acceptance remains pending by owner direction. |
| Objective ledger | FOUND / NOT EXAMINED | Runtime `ObjectiveExecutionLedgerStore` exists in source. No checked-in master objective-ledger file was found in the current main tree inventory; actual on-device ledger contents were not read because phone/tablet acceptance is deferred. |
| Complete supporting plan/spec inventory | PARTIAL | Tree inventory found multiple objective/audit/architecture files. Not every plan, historical spec, comment or objective file was read; do not claim complete audit. |

### Work completed / in flight on current-main-based branches

| Change | Status | Evidence / qualification |
|---|---|---|
| Durable REA research memory + packet assimilation | SOURCE-CHANGED / CI-PARTIAL | PR #675, branch `integration/rea-durable-research-current-main-20261229`, based on current main. Adds app-private file-backed mechanism store, content-addressed identities, Unicode/Arabic recall, and imports validated REA proposals as `CandidateSource.REA` + `HYPOTHESIS` with evidence references and non-executable constraints. Coordinator retries from the saved packet and only marks it ready after assimilation. Six JVM shards passed in run #52554737004; whole-source audit, debug APK and disposable phone-twin instrumentation were still running at last poll. Not merged; not full universal REA target dispatch or independent verification. |
| Person-scoped predictive learning | SOURCE-CHANGED / CI-PARTIAL | PR #674, branch `fix/person-scoped-prediction-20261229`. Uses stable opaque persisted graph-fact identity for registered people; coarse state only; unknown interlocutors receive no prediction history. Registration and identity lookup are serialized. Exact-head run #52555593840 was in progress at last poll. Not merged. |
| Original durable research PR | FOUND / PARTIAL | PR #659 remains open on a stale branch; it is superseded as the current integration candidate by #675. Do not merge #659 without reconciliation. |
| Q8_0 memory-accounting PR | FOUND / BLOCKED | PR #523 remains under the owner's no-merge restriction. |
| REA target generalization | FOUND / NOT EXAMINED | Existing issue #669 describes target-dispatch generalization. Current REA coordinator still has fixed Android APK-batch and Neomas website paths; arbitrary installed tablet apps, source repositories, browser targets, voice/model runtime targets are not accepted as universally dispatchable. |
| Automatic REA invocation from global objective worker | FOUND / NOT EXAMINED | Durable store and packet assimilation are now wired through the REA coordinator; no evidence yet that the global objective worker automatically discovers arbitrary capability gaps, chooses target adapters and starts REA. |
| Independent judging / promotion | FOUND / NOT EXAMINED | Imported REA proposals remain hypotheses. No complete held-out test, independent judge, promotion or production self-repair loop was verified in this delta. |

### Live cloud infrastructure — corrected current state

| Area | Status | Evidence / reason |
|---|---|---|
| Railway project | FOUND / EXAMINED | Only project returned: `Friday Live Inspection`, production environment. Service is named `friday-live-control-v2`; configured domain is `friday-inspection-production.up.railway.app`. |
| Current Railway deployment | FOUND / BLOCKED | Deployment `b30bcf35-1740-4464-8047-70cb15cb20f2`, previously recorded as SUCCESS on 2026-12-28, is now `REMOVED`. The current non-removed latest deployment is `42bd2415-e8bb-4d59-90d1-6b2c25220770`, status FAILED at BUILD_IMAGE (2026-11-28). Latest service status reports no pending work and `numReplicas=null`; no currently successful deployment was returned by the SUCCESS filter. The 50 most recent deployment records contained 37 SKIPPED and 13 REMOVED. Therefore the earlier 2026-12-28 statement that production is ONLINE is stale and must not be used as current acceptance evidence. |
| Railway source configuration | FOUND / PARTIAL | Current service root directory is `/services/friday-live-control-v2`, and that repository directory/package exists. Current deployment is not proven. The removed 2026-12-28 deployment and failed 2026-11-28 deployment need separate diagnosis before any redeploy. |
| Railway cost/credits | FOUND / EXAMINED | Workspace is on a trial/no-paid-plan state at inspection: current bill $0.46, projected $0.86, remaining credits $4.49. Friday Live Control service usage was reported as $1.278 current period, predominantly memory allocation. This is credit consumption, not zero resource usage. No deployment/restart was attempted because the project has a zero-budget constraint and the live data/volume impact is not established. |
| Supabase `friday-auth` | FOUND / EXAMINED | Project status ACTIVE_HEALTHY. Edge Function inventory returned no deployed functions. It is the auth/database project, not a currently verified replacement MCP gateway. |
| Supabase business project | FOUND / PARTIAL | Project exposes a `task-runner` Edge Function; it is not evidence that the Friday council/MCP gateway is deployed. |
| Live AI council MCP endpoints | FOUND / BLOCKED | Source/docs and prior historical deployment evidence exist, but the only Railway deployment previously recorded as successful is now REMOVED. No current successful gateway deployment or real Antigravity/Gemini/Claude session was verified. Do not claim the provider endpoints are live. |
| Railway redeploy | NOT ATTEMPTED | A new deployment could consume remaining trial credits and the current service state/volume safety has not been established. No paid deployment or resource mutation was performed. |

### Current acceptance boundary

- Physical phone and tablet tests remain NOT EXAMINED by explicit owner direction until the integrated update is delivered.
- PR #674 and #675 are not merged; their latest CI runs were incomplete at the time of this ledger update.
- No signed APK/release work is claimed here; this delta concerns update requirements and cloud/source integration, not app delivery.
- The 2026-12-28 Railway ONLINE statement is superseded by the live 2026-12-29 evidence above.
- Full branch/issue/PR/comment/release/artifact/workflow enumeration, full source-tree/test reachability audit, universal REA target dispatch, global objective-worker integration, independent verification, and live provider/device acceptance remain open.


### Upstream REA version and catalog reconciliation

| Area | Status | Evidence / qualification |
|---|---|---|
| Friday active REA pin | FOUND / EXAMINED | Main was pinned to `rea-agents@6.10.1` in the Android investigation, candidate sandbox, Neomas website runner and candidate-runner version guard. |
| Current upstream REA | FOUND / EXAMINED | GitHub release `rea-agents-7.2.0` published 2026-12-17. It follows major release 7.0.0 (2026-11-30) and 7.1.0 (2026-12-09). |
| Relevant upstream additions | FOUND / EXAMINED | 7.0 adds larger offline artifact coverage, retained/partial evidence, structured retry guidance and lower-startup MCP sessions. 7.1 adds read-only Windows UI/process observation, PyTorch checkpoint inspection without unpickling and additional firmware/.NET readers. 7.2 adds Supabase SDK endpoint recognition/PostgREST replay, retained Evidence clustering, broader ELF/firmware/desktop artifact coverage and more robust abort handling. |
| Friday upgrade candidate | SOURCE-CHANGED / CI-PENDING | PR #678 updates active pins to exact 7.2.0, preserves runtime npm integrity lookup, includes per-tool `_meta` in the REA tool-catalog artifact, adds PR-time Neomas integration and extends runner syntax contracts. |
| Compatibility acceptance | NOT VERIFIED | PR #678's exact-runner REA doctor, MCP initialize, tools/list, candidate APK and browser integration runs were queued at last check. Do not claim 7.2.0 compatibility until those finish. MCP protocol remains at 2025-03-26 pending observed handshake. |
| Target catalog coverage | PARTIAL | Friday's current adapters remain a fixed Android APK investigation and Neomas website investigation. The new catalog artifact records actual upstream tool metadata, but a generic provider/target registry is not yet implemented. |


### Exact-head CI follow-up — 2026-12-29 15:55 UTC

| PR | Exact head | Verified results | Still running / queued |
|---|---|---|---|
| #675 durable REA store + packet assimilation | `0129fad36d0222642ac4edaf447b767a116645de` | Run #52554737004: all six JVM shards PASS; whole-repository source inventory/Kotlin vision audit PASS; embedded OmniRoute runtime preparation PASS; debug APK assembly PASS; aggregate JVM evidence PASS. | Disposable Android phone-twin instrumentation still IN_PROGRESS. Not physical-device acceptance. |
| #674 person-scoped prediction | `6369220e7fd984b7e1c6dde74515d5f14e07aeef` | Run #52555593840: all six JVM shards PASS; embedded OmniRoute runtime preparation PASS; debug APK assembly PASS; aggregate JVM evidence PASS. | Whole-repository source audit and disposable phone-twin instrumentation still IN_PROGRESS. |
| #678 REA 7.2.0 upgrade | `b05ff44f29a38eda74ac4604e8be0880df0d8279` | No exact-runner result yet. | Main build, action validation, REA runner contract, Neomas live-browser investigation, REA assimilation contract and candidate APK contract QUEUED. |

No PR above was merged at this checkpoint. Passing JVM shards do not substitute for the remaining jobs, independent review or physical acceptance.


### REA 7.2.0 live catalog evidence — PR #678

- Exact Neomas integration run #52557236649 completed successfully using `rea-agents@7.2.0`.
- Artifact `friday-rea-neomas` (ID `18159702523`, 6,529,516 bytes) contains the raw evidence, assimilation packet, summary and tool catalog.
- The captured catalog contains **288 tools across 19 families**. Every tool includes `_meta["io.github.morluto/rea"].family`; family metadata is not a top-level `_meta.family`.
- Observed families include `adb`, `android`, `artifact`, `browser`, `application`, `native`, `session`, `javascript-runtime`, `electron`, `firmware`, `managed`, `frida`, `flutter`, `apktool`, `pcap`, `uefi`, `jeb`, `direct` and `enhanced`.
- Concrete target capabilities exposed by the catalog include ADB device/package inventory, APK pull, logcat, bugreport, process/window/display inspection and screen capture; Android package/class/method analysis; browser and WebMCP discovery; native/firmware/ELF/PE/Mach-O inspection; process/crash capture; and model-artifact inspection.
- The Neomas run completed with 8 evidence references and 0 capability candidates. It inspected only the unauthenticated public landing page; it did not create an account, authenticate, submit forms or establish private application behavior.
- This proves the 7.2.0 browser/MCP handshake and dynamic catalog retrieval on the hosted runner. It does **not** prove Android ADB connectivity to the owner's tablet, voice/model runtime collection, or universal Friday target dispatch. The current Friday dispatcher remains limited to the existing fixed Android release and Neomas website workflows.


### Mainline reconciliation after PR #659 merge — 2026-12-29 16:02 UTC

- Main advanced from `bd506f7bc49ae48ede967908a5db7360c727f862` to merge commit `9533a422901469b6bb3c31983ca33c69f9a1a375`. PR #659 merged at 2026-12-29 15:58:32 UTC.
- The merge includes the durable `FileMechanismsStore`, immutable research-candidate identity, persistence/recovery tests, generic typed REA evidence packets (PR #658), ledger-backed concurrent REA child tasks, bounded installed-app inventory through authorized tablet ADB (PR #664), exact signed-candidate REA inspection (PR #666), and the latest organism/voice failure wiring.
- Therefore the earlier ledger row saying PR #659 remained open is superseded. The durable store and generic packet foundation are now on main.
- PR #675 passed its exact-head full CI, but was closed as superseded because it duplicated the now-merged store. Its unique packet-to-research assimilation change was ported onto current main as PR #679.
- PR #679 (`rea/assimilate-packets-to-research-20261229`, head `e4bc31e1bef9baf475ec298a91e6c3b85b4ac50d`) adds only the missing packet-to-store bridge and tests. Its full build run #52558894194 was queued at last poll.
- PR #674 person-scoped prediction was rebased onto current main as head `2b800543e2add76586dad028f93c7933b9659946`; new exact-head build run #52559256187 was queued.
- PR #678 REA 7.2.0 upgrade was rebased onto current main as head `1b47f1c482db9e5389fa015d39d744be2f3431a4`; exact-head build, workflow validation, REA assimilation contract, instrumented sandbox, candidate APK, runner contract and Neomas integration runs #52559347630, #52559347789, #52559347608, #52559347685, #52559347736, #52559347777 and #52559347612 were queued.
- The prior PR #678 Neomas integration run #52557236649 passed on the same 7.2.0 script content and produced the 288-tool catalog, but it is not a substitute for the new exact-head run after rebase.

### Updated REA target coverage interpretation

- **Integrated foundation:** typed/open-ended packet schema and provenance validation; concurrent durable REA task ledger; exact workflow revision; authorized installed-app inventory; exact signed-candidate inspection.
- **Still missing:** a generic provider registry that discovers installed REA tool families/readiness and dispatches each target to the correct adapter. The production coordinator still starts the fixed Android release and Neomas website workflows. Installed-app inventory exists but is not yet connected to a generic per-package REA investigation; voice/model runtime traces and arbitrary source-repository/browser targets are not yet end-to-end dispatchable.
- **Still missing:** automatic global-objective-worker discovery of capability gaps and selection/launch of REA adapters; independent judging, held-out tests, promotion and production self-repair.
