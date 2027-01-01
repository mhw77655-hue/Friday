# Friday full-project coverage ledger — 2027-01-01

**Branch:** `audit/plan-consolidation-2027-01-01`  
**Scope:** live repository, current plans/specifications, connected project notes, prior architecture/algorithm material, connected Friday tools, and known physical-device evidence.  
**Status:** PARTIAL AUDIT — this is a coverage record, not a completion claim. No changes were made to `main`.

## 1. Live repository snapshot

Snapshot taken 2027-01-01 from GitHub's live API.

| Surface | Observed | Coverage / limitation |
|---|---:|---|
| Default branch | `main` at `db133f600ff80a4d539409d7423698fe7d66eaae` | FOUND |
| Recursive Git tree | 2,037 paths | Enumerated; not every source file audited |
| Markdown/text/RST files | 202 | Enumerated; not all read |
| Plan/spec/audit filename heuristic | 41 matches | Heuristic only; misses plan-like names such as `FRIDAY_ADAPTIVE_MODEL_EXECUTION_FABRIC.md` and end-of-year reports |
| Branches | At least 400 across first four 100-item pages | NOT EXHAUSTIVELY PAGINATED |
| Pull requests | 625 total (46 open / 579 closed) | Enumerated; not every PR diff/review thread read |
| Non-PR issues | 76 total (64 open / 12 closed) | Enumerated; relevant issues read selectively |
| GitHub Releases | 89 | Metadata enumerated; latest listed release tag was `friday-v1.0.1178` (2026-12-07) |
| Actions artifacts | 12,712 total | First 100 metadata records inspected only |
| Workflows/runs | Not exhaustively enumerated | NOT EXAMINED |
| Mainline source tree | 2,037 paths | Full component-by-component reachability audit NOT EXAMINED |

**Correction to earlier audit claims:** the earlier 1,659-path / 251-doc inventory is stale or used a different snapshot/scope. The live recursive tree now returns 2,037 paths and 202 Markdown/text/RST files. The 41 filename matches are not a complete plan count.

## 2. Governing authority — examined

| Source | State | Finding |
|---|---|---|
| `.ralph/FRIDAY_DELIVERY_PLAN.md` | EXAMINED in bounded chunks; 5,820 lines | Sole active delivery plan; revision 2026-12-28; current blob SHA `d2a776801e96811100d18510cefb36a7c671b5a7` |
| `.ralph/VISION.md` | EXAMINED | Product destination and owner intent |
| `.ralph/OWNER_WORDS.md` | EXAMINED | Owner-authored corrections and precedence |
| `.ralph/FRIDAY_BUILD_PLAN.md` | EXAMINED | Explicitly a superseded pointer; do not execute its old phases |
| `.ralph/CONTINUOUS_COMPLETION_DIRECTIVE.md` | EXAMINED | Voice-first, then neural inference, then continuity/memory, Android understanding/control, adaptive resource management, Builder and recovery |
| `.ralph/DEPENDENCY_SOVEREIGNTY.md` | EXAMINED | Replace unavailable vendors by capability, not by another paid dependency; phone is body/control centre, tablet is hands/eyes; CI runners are disposable |
| `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` | EXAMINED | 2026-12-18 brief specifies Qwen3 0.6B Stage 1 and a strict physical acceptance gate |
| `docs/FRIDAY_VISION_CONTRACT.md` | EXAMINED | Implementation constraints subordinate to the vision and owner corrections |
| `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md` | EXAMINED | Candidate isolation, evidence, independent verification, owner-controlled promotion |

### Authority and conflict notes

1. `.ralph/FRIDAY_DELIVERY_PLAN.md` is the only active delivery route. `.ralph/FRIDAY_BUILD_PLAN.md` is a superseded pointer.
2. The canonical plan says Termux is optional and external only: not bundled, not a Friday APK dependency, and not required for Friday's core. The owner's later 2026-12-31 conversation instruction says they intend to use OmniRoute through Termux and do not currently want a local model treated as present. Treat Termux as an optional external OmniRoute host if that is the chosen operating arrangement; do not bundle it or silently treat the 2026-12-18 Qwen brief as proof that Qwen is installed/accepted. The precise near-term brain execution sequence still needs an explicit canonical-plan reconciliation.
3. The Qwen brief's Stage 1 gate is not met by model files, CI, emulator tests or an available provider. It requires a real physical-phone neural response and memory/restart tests. PR #523's Q8_0 accounting remains prohibited from merge.
4. The owner's product definition is one continuing digital individual. Models, algorithms, tools, providers, devices and hosts are replaceable capabilities, not identity. Preserve local continuity offline; remote intelligence expands machine-side capability only.

## 3. End-of-year outcome material — examined

- The end-of-year programme is represented by the current canonical delivery plan, not by a separate active roadmap.
- `2026-12-12-end-of-year-delivery.md` and `Friday-End-of-Year-Delivery-Report.md` are identical (same blob SHA `af3863b5726c322125179a4f9f39ef2fefe28fad`) and are a historical 2026-12-12 execution report, not the current plan.
- `docs/superpowers/plans/2026-12-10-friday-december-completion.md` was examined. It records brain, Builder, memory and integration goals but must be reconciled against the later canonical plan and owner corrections.
- The 2026-12-28 canonical plan correction requires one evolving individual, one task/evidence authority, and a continuous observe → understand → remember → improve → challenge → adopt/reject → transfer loop. It explicitly rejects a fixed gateway/router as Friday's identity.

## 4. Tablet and device-control material — examined

| Source | State | Finding |
|---|---|---|
| `docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md` | EXAMINED | Claude/reasoning client plus Friday's secure perception/execution boundary; compact context, bounded action batches and verification |
| `docs/architecture/UNIVERSAL_CHAT_VOICE_TABLET_CONTROL.md` | EXAMINED | Natural-language/voice route into typed tablet actions |
| `docs/architecture/REMOTE_ADB_CLAUDE_INTEGRATION.md` | EXAMINED | Typed action integration |
| `docs/architecture/REMOTE_TABLET_ADB_DECISION.md` | EXAMINED | ADB transport decision |
| `docs/architecture/REMOTE_UI_PERCEPTION_ACCURACY.md` | EXAMINED | UI observation/accuracy limits |
| `docs/PHYSICAL_DEVICE_ACCEPTANCE_AND_SLEEP_WORKFLOW.md` | EXAMINED | Physical acceptance and lifecycle gates |
| `docs/SHIZUKU_DEVICE_AGENCY.md` | EXAMINED | Shizuku is a distinct capability fabric, not merely a model-memory governor |
| User's current tablet test report | EXAMINED in conversation | Pairing works; installed-app list works; Chrome is approved; no actual tap/type/swipe/scroll action has yet been confirmed in this conversation |

**Tablet status:** the source plan describes a typed batch executor for tap, text, swipe, scroll and postcondition receipts. The user's current app screen exposes pairing, inspection and app-scope approval, not a visible general-purpose control console. Source/CI implementation is not proof that the action path is reachable from the installed production entry point or works on the physical Tab A7. Physical action acceptance remains NOT VERIFIED.

The old issue #611 records an installed 1.0.1590 build missing the remote-tablet command handler on 2026-12-27. That evidence is historical and may have been superseded by the user's later install/test; current installed version/source SHA is NOT VERIFIED because the connected live bridge is unavailable.

## 5. Brain, memory, learning and resource fabric — examined

- `docs/FRIDAY_ADAPTIVE_MODEL_EXECUTION_FABRIC.md`: adaptive model/runtime execution, measured resource negotiation and replaceable selection policy.
- `docs/FRIDAY_UNIVERSAL_ADAPTIVE_FABRIC.md`: cross-domain capability/resource adaptation.
- `docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md`: individuality, continuity and developmental learning research.
- `docs/FRIDAY_CONTINUOUS_PRESENCE_AND_SELF_DEVELOPMENT.md`: continuity and self-development.
- `docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md`: REA investigates; Friday reasons; Builder constructs; independent verification gates promotion.
- `docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md`: durable task state belongs to Friday; cloud/CI workers are replaceable.
- `docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md`: host/resource adaptation.
- `docs/FRIDAY_PREDICTIVE_COGNITION_JEPA_VIDEO_AND_MODEL_STRATEGY.md` (where present under the repository's actual path): predictive cognition/model research; experimental proposals require validation.
- `docs/FRIDAY_AUTONOMOUS_ENGINEERING_PROGRESS.md`: historical 2026-12-early progress; not current live truth.
- Open issue #616: recursive engineering learning/self-development remains open.
- Open issues #668/#669: voice/model failure evidence and generalized REA dispatch remain open.

No source document or algorithm catalogue proves the production app's developmental learning acceptance. Required evidence includes verified experience, persistence/restart, held-out later behaviour, baseline comparison and rollback.

## 6. Builder, REA, task authority and 24/7 operation — examined

- `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md`, `docs/FRIDAY_SELF_GOVERNANCE_AND_REPOSITORY_TRUTH.md`, `docs/FRIDAY_AUTONOMOUS_ENGINEERING_PROGRESS.md`, `docs/FRIDAY_AGENT_TASK_RELAY.md`, `docs/FRIDAY_PRIVATE_CHATGPT_TASK_WORKER.md`, `docs/FRIDAY_MCP_TASK_INGRESS.md`, and issue #616 were examined.
- The canonical task authority is the existing `ObjectiveExecutionLedgerStore`; do not add a second task queue, scheduler, Builder or memory authority.
- Continuous operation means durable event intake, periodic reconciliation, idempotent task records, checkpoints, restart recovery, bounded concurrency, backoff, per-candidate retry caps and circuit breakers—not an immortal Android process.
- Android cannot be made immune to force-stop, package removal, power loss, OEM process killing or missing network ingress by code alone. The phone should host local continuity and owner control; external workers/relays are optional and replaceable.
- REA must produce provenance-bearing evidence packets; it does not reason or mutate production. Builder constructs in isolated exact-SHA workspaces; an independent verifier gates integration.
- Open issue #617 is the integrated-update umbrella and remains open. It explicitly lists phone/voice, tablet, AI council, Builder/REA, continuous supervisor, learning, business and release acceptance as incomplete until demonstrated.

## 7. Live GitHub work and protected items

- Pull requests: 625 total; 46 open, 579 closed.
- Non-PR issues: 76 total; 64 open, 12 closed.
- Open PR #523 is explicitly marked **DO NOT MERGE**. Its body says Q8_0 memory accounting remains unresolved; latest source head has no observed exact-head CI run. It must remain untouched until independently corrected and verified.
- Relevant open issues examined: #617 (integrated update umbrella), #616 (recursive learning), #611 (historical installed-handler mismatch), #615 (installed phone missing 14 GitHub operations), #609 (model resource admission), #668/#669 (voice/model failure evidence and REA dispatch), #687 (QR pairing/differential update acceptance), #695 (Live Control v2 failure family), #396 (persistent engineering workspace).
- Open PRs #691/#690 are differential APK update candidates; #646/#605/#583 are plan reconciliation candidates; #640/#619 are runtime-toggle diagnostics; #581 is stacked on a stale/closed gateway branch. These were inventoried but not all diffs/review threads were read.
- 89 GitHub releases are listed; latest release metadata returned `friday-v1.0.1178` published 2026-12-07. Later signed APKs exist as Actions artifacts, not necessarily GitHub Releases.
- Actions reports 12,712 artifacts. Only the first 100 artifact metadata records were inspected. Full artifact/download/hash inventory is NOT EXAMINED.
- All 707 branch names were enumerated. Branch tips/diffs of all 707 branches are NOT EXAMINED.
- All 64 open issues and 12 closed issues were enumerated; issue bodies/comments and closed issue timelines are not all semantically reviewed.

## 8. Connected tools, services and notes

### Friday MCP tools
- Friday tool declarations include read-only bridge health/status/capability operations and typed Live Control operations such as UI snapshot/action, task submit, device report and GitHub status.
- Current tool calls failed: Friday Live Control v2 returned HTTP 404 from the Railway-hosted endpoint; the direct Friday bridge health check reported the client had not been seen for 300 seconds. This is a cloud ChatGPT-to-phone bridge outage, not evidence that the user's local phone-to-tablet ADB pairing is broken.
- The repository's dependency-sovereignty plan says Railway trial/agent limits made the hosted relay unavailable; a Friday-owned replacement has not passed private/live reconnect and physical acceptance.

### Notion
- Notion Memory returned: **No memories have been saved yet.**
- Search found one Friday project page: `Friday — Complete Engineering Conversation Log and Oracle-First Architecture` (page ID `429133f3-c0b5-81a2-b50c-ffbc6757b425`). It is 186,952 characters / 1,768 lines and its recorded history ends 2026-12-06. It was fetched and structurally reviewed. It is historical context, not the current authority.
- Other Notion results are Business Operating HQ / business workflow records; no separate Friday/Jarvis plan corpus was found by search.
- The canonical plan explicitly says not to introduce Notion or another hosted knowledge hub as a second source of truth.

### Project Library
- Root Library enumeration returned 265 records (files/folders).
- Fully read major historical sources: `FRIDAY_PROJECT_MASTER_INVENTORY.md` (2,730 lines), `JARVIS_ALGORITHM_AND_TOOL_ATLAS_HANDOFF.md` (1,958 lines), `JARVIS_PROJECT_SOURCE_OF_TRUTH.md` (2,801 lines), `USER_ONLY_READ_AUDIT.md` (19,995 lines), `JARVIS_HUMAN_CORE_SPEC.md` (1,007 lines), and `JARVIS_MASTER_ROADMAP_v5.md` (2,249 lines).
- Other Library documents were sampled or partially read, including the cognitive-spine audit, master-architecture audit, complete project report, Builder guide, identity/voice specifications, organism blueprints and milestone reports. The complete 265-item Library has NOT been read file-by-file.
- The older Jarvis material is historical design evidence. It must not override the current Friday vision, canonical plan or later owner corrections.

## 9. Material unresolved conflicts and decisions

1. **Qwen vs OmniRoute/Termux:** the 2026-12-18 brain brief makes Qwen3 0.6B the Stage 1 critical path. The owner's later 2026-12-31 instruction says they intend to use OmniRoute through Termux and there is no local model currently. Treat the latter as the current operating instruction; preserve the offline/local continuity objective, but do not force-load Qwen or claim it is present. Canonical plan/brief reconciliation remains required.
2. **Tablet controls:** a typed batch executor is specified/source-implemented, but the visible tablet settings screen lacks action controls and physical action acceptance is missing. Need trace actual production entry path before adding UI or duplicating the executor.
3. **24/7:** no Android app can guarantee an immortal process. Build resilient durable continuity, restart recovery, foreground-service compliance and independent workers; state OS/physical limits explicitly.
4. **Cloud bridge:** Railway-hosted Friday Live Control is unavailable; do not treat a healthy source build or local ADB pairing as proof that ChatGPT can reach the phone.
5. **Objective ledger:** current plan names `ObjectiveExecutionLedgerStore` as the single runtime authority. A separate 517-line `.ralph/FRIDAY_COVERAGE_LEDGER.md` exists on `audit/friday-full-coverage-20261221`; it is dated 2026-12-21 and is a historical audit ledger, not proof of the current mainline objective store. The exact current source/database implementation has not been traced.
6. **End-of-year report:** the 2026-12-12 report is historical and contains older device/build facts. Do not use its 2026-12-12 installed state as current.

## 10. Not examined / next audit gates

- All 202 Markdown/text/RST files line-by-line.
- All plan-like documents missed by filename heuristics; complete plan/spec catalog still requires a path-by-path classification.
- All 265 Library records and their full contents; some very large files (including the 1.6 MB audit corpus and legacy prompt pack) are not fully read.
- Full branch pagination beyond the first four pages, every branch diff and branch protection/rules.
- All 46 open PRs' full diffs, reviews, comments, checks and artifacts; all closed PRs and comments.
- All 64 open issues' full comments and all 12 closed issue timelines.
- Every workflow definition, recent run, skipped step, duration, flake and artifact. Only a partial recent artifact page was inspected.
- Complete objective/task database state and production reachability of `ObjectiveExecutionLedgerStore`.
- Complete source/module/dependency/license/test inventory.
- Current installed phone version/source SHA and current Friday process/resource state; the live bridge is unavailable.
- Physical Tab A7 screenshots/actions, action success/latency, reconnect/recovery and battery/RAM/thermal soak.
- Full 24/7 endurance/reboot/force-stop/OEM process tests.
- Full Builder → REA → regression-first repair → independent verification → signed update → install/postcondition loop.

**Audit rule:** no item is PASS from a plan, code path, green CI, emulator, signed artifact or user-interface label alone. Keep source, CI, emulator, signed release, installation and physical/longitudinal acceptance as separate evidence classes.


## 11. Additional architecture, algorithm and tool documents read in the expanded pass

- `docs/FRIDAY_SYMBIOTIC_INTELLIGENCE.md` — proposal subordinate to the canonical plan. Describes one continuing individual, replaceable instruments, capability construction, adaptive body/resource fabric, learning without self-corruption and owner-controlled autonomy.
- `docs/FRIDAY_SEED_DESIGN_HYPOTHESIS.md` — explicitly a revisable hypothesis, not final architecture. Distinguishes model-independent seed/continuity from optional model capabilities; ONA/OpenNARS and MeTTa/Hyperon are research candidates, not production requirements.
- `docs/FRIDAY_IN_APP_ENGINEERING_AGENT.md` — implementation contract only; it explicitly says a full Codex/app-server engineering runtime is not yet shipped. Existing typed command bridge is not an unrestricted shell.
- `docs/FRIDAY_REPOSITORY_DEVELOPMENT.md` — repository-native development contract; canonical main is product line, with isolated reviewable changes and evidence gates. The audit branch remains a reporting exception required by the owner audit directive.
- `docs/engineering/PROJECT_FASTLANE.md` — specifies provider-neutral compact read-only batches and a typed `friday_tablet_control` command surface (status/open/tap/type/scroll/swipe/back/cancel), with app scopes, confirmations and postconditions. This is a command/tool surface, not a promise that the tablet settings screen contains those buttons.
- `docs/FRIDAY_AUTONOMOUS_ENGINEERING_PROGRESS.md` — historical progress record; its 2026-12-early phone state is not current. It explicitly distinguishes source, CI, installed app and physical evidence.
- `docs/FRIDAY_ANDROID_CAPABILITY_TRUTH_AUDIT.md`, `docs/FRIDAY_ANDROID_SCREEN_ACCEPTANCE_MATRIX.md`, `DEVICE_CAPABILITIES.md`, `DEVICE_EVIDENCE_LOG.md`, `RUNTIME_AND_PROCESS_MAP.md`, `KNOWN_FAILURES.md`, `UNVERIFIED_CAPABILITIES.md`, `USER_WORKFLOWS.md`, `APPLICATION_MAP.md`, `SCREEN_AND_SETTINGS_CATALOG.md`, and `INTEGRATION_CONFIGURATION.md` were inspected. Most are dated 2026-12-12 and describe an older installed build/revision; they are historical baseline evidence, not current phone truth.
- `docs/FRIDAY_CONTINUOUS_PRESENCE_AND_SELF_DEVELOPMENT.md`, `docs/FRIDAY_ADAPTIVE_MODEL_EXECUTION_FABRIC.md`, `docs/FRIDAY_UNIVERSAL_ADAPTIVE_FABRIC.md`, `docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md`, `docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md`, `docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md`, `docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md`, `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md`, `docs/FRIDAY_SELF_GOVERNANCE_AND_REPOSITORY_TRUTH.md`, `docs/FRIDAY_AUTONOMOUS_ENGINEERING_PROGRESS.md`, `docs/FRIDAY_AGENT_TASK_RELAY.md`, `docs/FRIDAY_PRIVATE_CHATGPT_TASK_WORKER.md`, and `docs/FRIDAY_MCP_TASK_INGRESS.md` were fetched and structurally examined. Some very large documents were summarized by sections/decision-bearing lines rather than reproduced verbatim in the ledger.

### Tool-surface finding

The repository's Fastlane contract expects a typed `friday_tablet_control` interface for ChatGPT/Claude. The available connected Friday tools were inspected, but calls to the live Live Control v2 service returned HTTP 404 and the direct bridge health check said the client had not been seen for 300 seconds. Therefore the planned remote command interface is not currently reachable through this ChatGPT connection. This is separate from the owner's local phone-to-Tab A7 ADB pairing and installed-app enumeration, which the owner reports are working.

### Algorithm and mechanism families recovered

- Unified Process Algorithm (UPA) + the production CapabilityFabric as the existing execution authority; do not activate a second GlobalNervousSystem/MicroSystemRegistry as a competing production router.
- REA evidence acquisition → Friday reasoning/capability gap → isolated Builder/Fabricator candidate → regression-first tests → independent verifier → owner-gated promotion/rollback.
- Need / Affordance / Resource Field / Outcome / Continuity contracts; adaptive, replaceable capability selection.
- Working, episodic, semantic and procedural memory with provenance, confidence, decay, supersession, contradiction handling and retrieval.
- Reflexion-style episodic learning, reusable versioned skills, held-out evaluation, causal learning and rollback; no claim of foundation-model weight training.
- NAE/resource-aware admission and scheduling across CPU/GPU/NPU, RAM, storage, battery, thermal state, network, privacy, latency and cost.
- Streaming/paging/prefetch/caching/context compression and model routing as measured techniques, not guaranteed wins; Q8_0 demand paging remains blocked by PR #523's accounting restriction.
- Android perception/action via ADB, Shizuku, Accessibility/UI hierarchy, screenshot, typed gestures and postcondition receipts, each with independent permission and hardware acceptance.
- Sleep/dream is bounded consolidation/replay while charging and idle, not an immortal process or unverified model training.



## 12. Correction — historical objective ledger discovered

A further full-tree pass found the root file `Repository_status_update__1_.txt` (1,282 lines; heading `FRIDAY — DELIVERY OBJECTIVE LEDGER`). This corrects the earlier wording that no static objective-ledger document had been found.

Its status is **HISTORICAL / NOT CURRENT AUTHORITY**:
- It contains a historical seven-objective delivery ledger and a later 14-gate checklist.
- It records a stale source baseline at `f08ba4c`, a phone report for Friday 1.0.1475 / versionCode 2475, Qwen3 0.6B present but not loaded, four LOW_MEMORY process exits, and voice service readiness without a successful voice-turn record.
- It explicitly records a previous owner-directed critical-path change that made OmniRoute non-blocking, followed by a voice-first repair task. The owner's later 2026-12-31 instruction to use OmniRoute through Termux is newer and must be treated as the current direction for the external reasoning resource.
- It says the then-current objective assessment queue had not yet been decomposed into a trustworthy completed ledger.

Therefore:
- `Repository_status_update__1_.txt` is a valuable historical objective ledger and owner-decision record; it must be reconciled, not blindly treated as current.
- `ObjectiveExecutionLedgerStore` remains the canonical runtime/task authority named by the current delivery plan.
- The exact production implementation and current database state of `ObjectiveExecutionLedgerStore` still have NOT been traced.
- The old `.ralph/FRIDAY_COVERAGE_LEDGER.md` on `audit/friday-full-coverage-20261221` remains a separate 2026-12-21 audit ledger, not the live objective store.


## 13. Complete GitHub text-file retrieval sweep

The recursive tree's full set of **202 Markdown/text/RST files** was fetched from current `main` in bounded batches and structurally scanned for headings, status claims, owner corrections, objective/ledger references, model/provider decisions, tablet/Builder/REA work and 24/7/background constraints. This is a content-retrieval sweep, not a claim that every line of all 202 files received full human semantic review. The core current plan/spec corpus and the large historical algorithm/architecture sources listed above received deeper section-by-section review; some legacy design-system, audit and milestone files were classified as archival or supporting evidence.

Exact parity was verified:
- `.ralph/FRIDAY_DELIVERY_PLAN.md` and `mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md` have identical blob SHA `d2a776801e96811100d18510cefb36a7c671b5a7` (5,820 lines / 831,554 characters).
- `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` and `mobile/app/src/main/assets/friday/FRIDAY_BRAIN_OUTCOME_BRIEF.md` have identical blob SHA `da1fea2d9c506e4cd3c44e3067e508360ed2a110` (62 lines / 5,637 characters).
- The packaged delivery plan is therefore not a divergent second roadmap; it is an exact copy of the canonical plan at this commit.

Additional important findings from the text-file sweep:
- `services/friday-live-control-v2/README.md` confirms the Node/MCP service and Android client exist in source, but the Railway production service is offline because its trial expired; no replacement public MCP endpoint has passed deployment and physical acceptance.
- `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` confirms typed tablet actions are intended to run on the phone through `RemoteAdbBatchExecutor`; the relay provides public reachability and command routing, not Friday's brain or Android execution runtime.
- `docs/FRIDAY_ADAPTIVE_MODEL_EXECUTION_FABRIC.md` says the production local inference path still has fixed candidate lists and a heuristic cloud-provider mapping; full adaptive execution and device validation remain outstanding.
- `docs/FRIDAY_IN_APP_ENGINEERING_AGENT.md` explicitly says arbitrary Android source rebuild, autonomous native APK replacement and full in-app Codex/app-server agent runtime are not shipped.
- `docs/OBJECTIVE_1_FOUNDATION_ACCEPTANCE.md` is an older acceptance record that says Termux is not a production dependency and should be removed after Friday owns the runtime. This aligns with the current embedded OmniRoute source, which builds its own Node runtime in the `:omniroute` Android process without Termux, shell, Docker or an external server. The owner's current use of OmniRoute through Termux is therefore an optional external/provider arrangement, not a requirement to bundle Termux into Friday.
- `docs/architecture/REMOTE_TABLET_AGENT_RUNTIME_PLAN.md` and `docs/architecture/UNIVERSAL_CHAT_VOICE_TABLET_CONTROL.md` both say the tablet implementation is integrated in PRs #597/#607 while physical Galaxy Tab A7 acceptance remains pending.
- `docs/testing/REMOTE_TABLET_PHYSICAL_ACCEPTANCE.md` is a prepared runbook, explicitly not evidence of a physical tablet action succeeding.
- `vault/README.md` and `vault/RESEARCH_CORPUS_RULES.md` explicitly classify the old Jarvis vault as historical, read-only-by-default, non-authoritative donor material. It must not be treated as the active Friday architecture.
- `vault/JARVIS_BUILDING_SYSTEM.md` (4,232 lines) was read in chunks. Its durable ideas—one authority per responsibility, disposable candidate environments, provenance, resource governance, bounded workers, evidence-based promotion and no direct live mutation—are preserved in the current Friday governance. Its old JARVIS runtime and subsystem layout are not copied wholesale.
- The old design-system and JARVIS milestone reports describe a different historical product stage. They may donate visual or algorithmic mechanisms only after current-source wiring and acceptance checks.

### Source files still unavailable

- `GitHub_File_Deletion.txt` / `GitHub_File_Deletion__1_.txt` is referenced by historical architecture documents but was not found in the live 2,037-path GitHub tree or the enumerated Project Library names/search. Treat the source archive as NOT LOCATED, not as read.
- `FRIDAY_ULTIMATE_MASTER_PROMPT.txt` appears as a Project Library record, but both Files read and materialization failed to provide content/raw bytes in this session. It is NOT READ.
- The complete 265-record Project Library is not yet read file-by-file; several very large historical audits and prompt archives remain partial/unavailable.


## 14. Complete branch pagination correction

GitHub branch pagination was continued through page 8. Pages 1–7 each returned 100 branches; page 8 returned 7; page 9 returned 0. **Total branches: 707.** The earlier "at least 400" wording is superseded by this complete count.

All 707 branch names were enumerated. The branch tips/diffs of all 707 branches were not read or reconciled. This remains a significant stale-branch and duplicated-work audit item.


## 15. Latest merged tablet/OmniRoute changes and signed artifact

Verified against live GitHub PR/commit/workflow APIs:
- PR #699 `feat(runtime): resume configured embedded OmniRoute after reboot` is merged at `8f4c2dc38b656f19487b81d75d29afb24dba76db`.
- PR #700 `fix(runtime): start embedded OmniRoute on demand` is merged at `2ed7f00eafa244490f5c78dd4f930eafd7350a9f`.
- PR #698 `fix(adb): align wireless pairing with AOSP host authentication` is merged at current main `db133f600ff80a4d539409d7423698fe7d66eaae`.
- Mainline `build` workflow run `53004501454` completed successfully for that exact main SHA.
- Signed-release run `53006936830` completed successfully for the same SHA and produced non-expired artifact `friday-signed-release-1671`, artifact ID `18346613502`, 222,525,421 bytes.

The signed artifact and passing CI prove a signed build was produced from the merged source. They do not prove that the Galaxy Tab A7 accepts a physical tap/type/swipe workflow or that Friday's long-running phone processes survive OEM/thermal/battery conditions.

PR #523 remains open and untouched. No PR was merged by this audit.

## 16. 2027-01-01 live-state correction and expanded coverage

This section supersedes older counts and status claims above where they conflict.

### Current GitHub counts

- Main SHA: db133f600ff80a4d539409d7423698fe7d66eaae.
- Branches: **708** (fresh cursor pagination; earlier 707 count was a prior snapshot).
- Pull requests: **625 total / 46 open / 579 closed**.
- Issues: **64 open / 12 closed**.
- Releases: **89**.
- Actions workflow runs: **14,829**.
- Actions artifacts: **12,712**.
- Current workflow definitions: **23**.
- Recursive main tree: 2,037 paths, not truncated.
- Main plan/spec/roadmap candidate filter: 51 paths; PR #605's draft inventory lists 98 candidate source paths. The latter is a proposed audit inventory, not an authority list.
- All 23 current workflow definitions have now been fetched and reviewed. Stale/unsafe automation findings are in the foundation map and execution plan.
- All 46 open PR titles/status/body excerpts and all 64 open issue titles/status/body excerpts were retrieved. Full semantic reads were performed for the controlling/high-impact PRs and issue threads; not every open description/comment is fully read. All 579 closed PR diffs/comments and 12 closed issue timelines remain not examined.

### Reconciled plan artifacts on audit branch

- New foundation: https://github.com/mhw77655-hue/Friday/blob/audit/friday-foundation-20270101/.ralph/FRIDAY_FOUNDATION_AND_PLAN_MAP_2027-01-01.md
- New ordered plan proposal: https://github.com/mhw77655-hue/Friday/blob/audit/friday-foundation-20270101/.ralph/FRIDAY_RECONCILED_EXECUTION_PLAN_2027-01-01.md
- Pull request inventory (625 total): https://github.com/mhw77655-hue/Friday/blob/audit/plan-consolidation-2027-01-01/.ralph/FRIDAY_PULL_REQUEST_INVENTORY_2027-01-01.md
- Issue inventory (76 total): https://github.com/mhw77655-hue/Friday/blob/audit/plan-consolidation-2027-01-01/.ralph/FRIDAY_ISSUE_INVENTORY_2027-01-01.md
- The existing canonical main plan was not modified. No source changes were made to main.

### Additional live-source and artifact findings

- The signed APK from run 53006936830 was downloaded and inspected: versionName 1.0.3261, versionCode 4261, SHA-256 cf085520be6318f8b03ddb3fc4979f1617346e2094ced359e2b247e62cb2ab88, 225,256,203 bytes. It is signed, not installed or published.
- The embedded OmniRoute runtime archive is 160.44 MB compressed / 508.6 MB expanded with 13,385 files. libnode.so contributes another 33.86 MB compressed / 94.83 MB expanded. Together they are about 86% of the compressed APK. A pinned optional on-demand runtime bundle is a high-value size optimization candidate, not yet implemented.
- REA run 53008357317 completed against that exact APK using REA 7.2.0 and JADX 0.8.0; static-only. Artifact SHA-256 d314b3e599e1ca33e1b25e44213a76343b7b315fbaa8812a2774d9a1d597b8ec. No physical device was attached.
- Source trace proves the current turn assembly includes CognitiveEngine, UPA, ModelManager, active-model point embeddings, memory retrieval/consolidation, ExpectationStateEngine observation, CapabilityFabric, FailureSurface and the durable ObjectiveExecutionLedgerStore. Predictive output is traced but not yet proven to alter behavior; heavy sleep consolidation and causal learning remain open.
- RemoteTabletOperations is connected to the external FridayEngineeringCommandBridge and local ADB runtime, but is **not registered in AndroidPlatformPorts.registerCapabilities**. Friday's normal CognitiveEngine/CapabilityFabric path therefore cannot invoke tablet control yet. This is a critical production integration gap.
- Voice failure-path correction: FridayEngine constructs VoiceOrganismHost with onFailure -> FailureSurface, and the host emits generic synthesis/recognition/fallback/process-death reports across Binder. However VoiceService's richer VoiceFailureController and VoiceModelManager callbacks still terminate in Log.w inside :voice; provider/model-specific failure taxonomy is lost and host-level reports are not yet shown to create REA child objectives. The old issue #668 claim about an in-memory REA mechanisms store is stale: current FridayEngine uses FileMechanismsStore.
- Current ReaInvestigationCoordinator supports Android APK and Neomas website target families only. It persists child objectives in the existing ledger; issue #669's narrow target adapter gap remains.
- ImmuneSystem/FailureSurface/RecoveryController are production-wired but run inside the main FridayEngine process. No separate independent immune/recovery process is declared in the manifest.
- Shizuku currently supports identity, diagnostics, Doze, launch and read-only package inventory; Canta-class uninstall/restore is not implemented.
- Current AndroidPlatformPorts cloudProviders() starts OmniRouteRuntimeService on the first authorized machine-side request. The provider is pinned to auto/subscription and refuses paid/API fallback. Successful in-app inference is not yet verified.
- Main already contains BSDIFF40 patch generation/application with exact base-version/SHA and reconstructed APK signature/metadata checks; the signed candidate includes a 5,061,385-byte delta from base versionCode 4258. Do not add a duplicate delta updater. Physical application of the delta remains unverified.
- Current RemoteTabletSettingsSection contains Pair with QR code and manual six-digit pairing. QR UI is present; physical QR acceptance is not.
- The private JARVIS repo is an early scaffold, not Friday's brain. Tva-system is a separate Termux/proot commerce automation project with paid hosted APIs and a tracked .env; .env and log/full-dump files were deliberately not opened. These repos are donor/research only, not runtime dependencies.
- Friday's Railway Live Control environment is offline; Supabase friday-auth is ACTIVE_HEALTHY but no Edge Functions are listed. The Notion Friday engineering log is 1,768 lines and last updated Dec 6; no additional JARVIS Notion pages were found.
- Current bridge/inspection connector tools return 404/NOT_FOUND because the tunnel client has not been seen for 300 seconds. Current phone/tablet installed state remains not examined.

### Remaining not examined

- All 579 closed PR diffs/reviews/comments and all 12 closed issue timelines.
- All 707 branch tips/diffs and stale branch histories.
- All 12,712 artifact contents (only the exact current signed APK and REA evidence artifact were downloaded).
- Every source/test file, complete dependency license/SBOM, and all third-party action provenance.
- Full semantic read of every historical vault/JARVIS/TVA file; the historical vault is explicitly non-authoritative and selected donors were read.
- Sensitive device dumps, raw logs, tracked .env values, and private archives were not opened.
- Personal Gmail/Calendar and unrelated connectors were not searched because no evidence makes them Friday source-of-truth systems.



### Voice source-trace correction

- VoiceOrganismHost is already wired from FridayEngine to the main FailureSurface and reports generic synthesis/recognition/fallback/process-death events. The VoiceService's richer VoiceFailureController and VoiceModelManager reports still log only inside :voice; provider/model-specific taxonomy is lost across Binder.
- VoiceTurnLifecycleRecorder is an in-memory diagnostic utility; no production call site was found in the inspected FridayEngine, VoiceService, VoiceOrganismHost, FridayMic or VoiceOutputPath entry files. VoiceListenTrace and cognitive TurnTraceStore are separate evidence surfaces; a single correlated content-free end-to-end voice lifecycle remains not accepted.
