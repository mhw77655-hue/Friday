# Friday whole-project 100× audit — coverage ledger

Audit date: 2026-12-19 (Africa/Cairo)
Audit branch: `audit/whole-project-100x-20261219-complete`
Base: `35e6cd8a079a2996505c9b3f8fe5bf12d2541542` (main)
Repository: `mhw77655-hue/Friday`
Status: Phase 1 inventory in progress; this ledger deliberately distinguishes found from examined. No source changes or merges are made by this audit entry.

## Product and completion contract

Friday is one continuing digital individual, not a model, a chatbot shell, or a collection of features. Models, algorithms, memory encodings, voices, tools, Builder workers, devices and cloud/CI hosts are replaceable resources. Friday's protected continuity/authority/privacy/provenance/recovery floor must survive changes in those resources. Her human-side identity, relationship, memory, learning, everyday interaction and continuity must work offline. She should develop through causal experience (experience → persistent internal change → measurably changed later behaviour), dynamically discover capabilities and use authorized actions, and develop/build/repair capabilities. Do not claim consciousness or biological equivalence. Completion is judged by integrated, production-wired behaviour on the actual handset and across authorized hosts, not source presence, PRs, CI green, emulator tests, plans or reports alone.

### Objective completion meanings (canonical plan §6)

- **A — Install and establish first Friday:** permanent signed Android identity; real local interaction/inference; offline essential continuity; durable state across restart and same-key update; plan/task resumption; handset proof.
- **B — Voice-first presence:** complete real mic → recognition → contextual turn → audible response path; partials, interruption, turn-taking and cancellation; Egyptian Arabic/mixed language evaluated on the owner's device; providers replaceable and truthfully identified.
- **C — Developmental individuality and relationship continuity:** experience causes persistent, provenance-backed change that alters later behaviour; restart/replay-blocked/mechanism-off/held-out tests; autobiographical and relationship continuity without fabricated memory or fixed persona.
- **D — Universal perception, understanding and action:** natural intent + multi-signal context selects declared affordances; permission/privilege-aware authorized execution; verified postconditions, fallbacks and learning.
- **E — Liquid Symbiosis / NAE:** adapt to measured host/resource field; compose/select algorithms and models; benchmark quality, latency, memory, energy and graceful degradation; prove end-to-end benefit.
- **F — Builder / capability acquisition / self-development:** production-wired repository/system inspection, research, gap diagnosis, isolated candidate creation, build/test, independent review, provenance, safe promotion and reusable learning; REA and failed-candidate repair are mandatory.
- **G — Intrinsic immune system / continuity / delivery:** independent failure domains, incident diagnosis/containment/recovery, signed updates, checkpoint/rollback, postcondition verification and regression/playbook learning; test Android force-stop/removal/reboot/permission-loss boundaries honestly.

## Repository baseline found

- Public repository; default branch `main`; main head `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`; repository size reported by GitHub: 209,210 KB; Android module `mobile/app`; package `ai.friday.assistant`.
- Mainline latest commit message: “Verify packaged brain brief matches canonical release source” (2026-12-18).
- Canonical delivery plan: `.ralph/FRIDAY_DELIVERY_PLAN.md`, 742,819 characters in fetched content; revision 2026-12-16; sections 1–49, with a large chronological append-only history. §6 defines seven product objectives. §49 points to the controlling brain brief.
- `.ralph/FRIDAY_BUILD_PLAN.md` explicitly says it is superseded; sole active roadmap is the canonical delivery plan.
- `.ralph/VISION.md`, `.ralph/OWNER_WORDS.md`, `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` found. Brain brief sets seven-stage order: real neural response; cortex; memory; nervous system; sleep; learning; honest status. It says installed 1.0.1516/versionCode 2516 has SERVICE_READY, zero active models, HEURISTIC provider; this is a plan-recorded device status, not a fresh device probe.
- Mainline root has numerous forensic reports and historical ZIPs, including four ZIPs around 15–20 MB each. The repository size and duplicate/historical evidence files merit a deliberate hygiene review, not blind deletion.

## Ranked findings at this checkpoint (evidence; not all root causes established)

1. **No verified real neural conversation on the phone.** The controlling brain brief records zero active models and HEURISTIC as provider on installed 1.0.1516 / code 2516. Stage 1 physical acceptance is still open. This blocks the intended everyday offline individual experience.
2. **PR #523 is not mergeable/release-ready.** It is open and Draft. Current Actions run #50436583124 on candidate head `83b50c763f3c1d96479407ce7cb7821579bb4859` failed. Do not merge. Its Kotlin memory accounting and native layout gates remain safety-critical; raw GGUF Q8_0 must not be counted as file-backed.
3. **Current CI failure is specifically in the real-model Q8 regression test's assembler invocation.** Run #50436583124 job `debug-apk` failed at `scripts/tests/test_q8_layout.py:113`, called from line 198: `aarch64-linux-gnu-as ... q8_test.s` returned exit 1. The test captures stderr but drops it, so the exact assembler diagnostic is not in the log. The failure is localized; its underlying cause is **not yet diagnosed**. The real-model test was also skipped in an earlier test invocation when the model was not configured. Synthetic layout tests passed; this is not proof of real-model success.
4. **Current candidate did not produce an installable APK.** The failed worker/test step caused debug APK and later packaging/signing steps to be skipped. The run produced diagnostic/JUnit/source-audit artifacts, not a verified installable candidate.
5. **The phone acceptance evidence is stale relative to current main.** The repository's detailed `DEVICE_EVIDENCE_LOG.md` is dated through 2026-12-12 and older forensic reports explicitly describe older builds. The current 1.0.1516 / 2516 claim comes from the 2026-12-18 brain brief, not a live handset inspection in this session. Physical device telemetry/crash logs/installed revision: not freshly examined.
6. **CI churn is substantial.** The latest 30 run window includes many cancelled runs clustered during PR #523 iteration; latest PR run lasted about 18m17s (03:16:21–03:34:38 UTC). Recent successful main build #50224431535 ran about 25m31s. Need full run history and workflow-by-workflow timing before proposing pipeline changes.
7. **Canonical plan/history is unusually large.** The active plan is ~743 KB and has 49 top-level sections with repeated/misnumbered chronological entries. This is a navigability/reconciliation risk, not a reason to delete owner history. Separate current acceptance/ledger from immutable history while preserving canonical authority.
8. **Repository has significant historical/binary payload.** GitHub reports 209,210 KB; root includes four ZIP archives ~15–20 MB each plus other forensic ZIPs/reports. Need identify tracked-vs-needed, duplicate content, license/provenance and Git history impact before cleanup.
9. **The open work queue is broad and integration-heavy.** At least 8 open PRs surfaced (model paging, private-state backup, memory-forget, Shizuku rebinding, one-shot approval, Sentinel tests, Friday Table, Builder acceptance) and many open issues. PR count alone is not progress; production reachability and integration status need per-component proof.
10. **Workflow and code surface are wide.** 16 GitHub Actions workflows found. A whole-repository source-audit/code-trace job ran successfully on the failing PR head and produced artifacts, but that lexical index is not proof of production runtime reachability. Each workflow, module, package and test still needs individual review.

## Coverage ledger

Status definitions: **FOUND** = enumerated/located; **EXAMINED** = contents/results actually inspected; **NOT EXAMINED** = inaccessible, incomplete, capped, stale, or not yet individually inspected. Counts below are item counts, not quality scores.

| Area | Found | Examined | Not examined / limitation |
|---|---|---|---|
| Repository metadata/default branch/head/size | 1 | 1 | — |
| Mainline root entries | 52+ | 10 sampled in detail | Remaining root docs/assets/files |
| `.ralph` files | 14+ | 7 key docs inspected/outlined | Full audit scripts, archive, incidents and remaining docs |
| Canonical delivery plan | 1 | 1 (all section headings; §6 objectives and §§1–4, §49 reviewed) | Not every historical subsection's full prose reconciled yet; plan is ~743 KB |
| Objective definitions | 7 | 7 | Detailed objective implementation mapping pending |
| GitHub branches | 525 across 7 cursor pages; all branch names enumerated | names/count examined | branch heads, commit ages, merged/abandoned state and reachability not individually examined |
| Pull requests | 8 open; 100 closed results returned (search cap) | PR #523 details/diff/comments/reviews inspected; all 8 open titles/statuses enumerated | every other open/closed PR body/diff/comments/reviews; closed PRs beyond first 100 |
| Issues | 100 open/closed search caps | Recent open issue list summarized; #24 not fully reviewed | All issue bodies/comments and older pages |
| Releases | 30 requested | Latest returned release record sampled | Full release pagination, asset verification and latest signed candidate reconciliation |
| Actions workflows | 16 found | build.yml inspected in part | Remaining workflow contents/triggers/permissions |
| Actions runs | 10,346 total reported; 30 recent PR runs; 15 recent main runs | Recent runs summarized; latest failed run jobs/artifacts and debug job logs inspected | Full history, all workflows, durations/flakiness/skipped/artifacts |
| Source directories | root dirs found incl. mobile, scripts, runtime, services, governance, tools, third_party, etc. | selected paths only | Every directory/module/package recursively |
| Tests | test paths found in CI/logs; Q8 test inspected | Q8 test and script inspected | Every test and whether it can fail; coverage and mutation quality |
| Dependencies/licenses | Gradle root config found | root plugins sampled | full Gradle graph, native vendored dependencies and license inventory |
| Other repos/services | pinned `jpr5/llm.asm`, `ggml-org/llama.cpp`, `Qwen/Qwen3-0.6B-GGUF`, OmniRoute embedded runtime surfaced in scripts/workflow | pins/roles sampled | live external repo/service health, full provenance/license review |
| Connected phone | enrolled phone connected; live inspection v5 and typed read-only commands available | fresh snapshot, model status, runtime, diagnostics, process exits, objective ledger, Builder and task inbox examined | raw crash text, transcripts, screen contents and personal memory are intentionally not exposed; no privileged model-load/UI/memory-write action attempted |

## Latest CI evidence inspected

- PR run #50436583124: failed, 03:16:21–03:34:38 UTC (~18m17s), candidate SHA `83b50c7`.
- Jobs: source inventory/code trace succeeded; pinned OmniRoute cache restore succeeded; JVM shards reported success; `debug-apk` failed during AArch64/Q8 validation; debug APK and mainline signing jobs skipped.
- Artifacts present include virtual-phone evidence, six JVM JUnit shards, Sentinel inventory, failure-to-source traces, whole-app code trace, Python coverage, OmniRoute runtime (368,865,007 bytes), source audit, Android lint report. Artifact presence is not proof of app correctness.
- The actual-model Q8 test's assembler stderr is suppressed by `capture_output=True`; improve diagnostic surfacing before rerunning. Do not disable or skip the regression.

## Explicitly not examined / unavailable

- No live connected-phone inspection tool is available in this session; do not claim current installed version, crash state, counters, permissions or model runtime.
- No full paginated enumeration of branches, issues, PRs, comments, releases, artifacts or all 10,346 Actions runs yet.
- No recursive per-file audit of all source modules, tests, native code, permissions, assets, Gradle dependencies, licenses or Git history yet.
- No full review of every supporting specification/objective document and every historical plan subsection yet.
- No physical handset installation or interaction test was performed.
- No PR merge, release, signing operation or source fix was performed in this ledger commit.

## Next audit/engineering steps

1. Finish recursive inventory and per-objective production reachability mapping.
2. Retrieve the exact assembler stderr (currently suppressed) and inspect generated `q8_test.s` plus pinned `gg_q8_rows` context before diagnosing.
3. Add a regression assertion that preserves subprocess stderr on failure; run the focused test, then the exact-head CI.
4. Keep PR #523 Draft and unmerged until memory accounting, native conversion, real-model golden and physical RMX3472 acceptance all pass.
5. Rank/execute the highest-leverage product blocker after Phase 4; every claimed improvement needs before/after measurements and a versionCode-bound installable build.


## Live enrolled-phone inspection — 2026-12-19 (fresh, read-only)

Connection status: connected, enrolled, not revoked; snapshot fresh. Installed app is `1.0.1516`, versionCode `2516`, source revision `8d4d127ff443ea2ead08c17008d1226f9a953bfb`. Comparing that revision to main shows main is five commits ahead and the device revision is an ancestor (no code commits behind main). This is now direct handset evidence, not a historical report.

### Runtime and resource facts
- Android API 34; network transport reports ready (not proof of internet); battery 18%, not charging.
- System available memory: ~2,741 MiB (Android ActivityManager); Shizuku/kernel MemAvailable ~2,411 MiB; total RAM 7,397 MiB; Android low-memory false; thermal level 0; aggregate CPU busy ~24.14%; no recent OOM kills in the reported 15-minute window.
- Friday process PSS: 59 MiB. Shizuku telemetry age ~59 seconds. PSI unavailable. One Shizuku helper process observed; no init-parented helper candidate and no termination requested/verified.
- Inference service is SERVICE_READY, backend `aarch64.asm.nano`, native library present; zero active models, zero active generations, zero point-embedding jobs. Provider is HEURISTIC and explicitly marked deterministic fallback, not neural generation.
- Model bootstrap is `WAITING_FOR_HOST_CAPACITY`; model import is IDLE. Three GGUF files are present by path/size: one catalog model (396,704,416 bytes) and two imported private-vault models.
- Catalog Qwen3 0.6B preflight is blocked: estimated resident 428 MiB (direct 205, Q8-converted 218, auxiliary 6); required 2,507 MiB versus 2,411 MiB host availability, a 96 MiB shortfall under the current policy. Imported Qwen3.5 2B preflight is blocked: estimated resident 1,447 MiB (direct 532, converted 903, auxiliary 13); required 3,526 MiB versus 2,411 MiB, a 1,115 MiB shortfall. Neither model is loaded. No attempt was made to bypass admission or reduce the protected reserve.
- Runtime provider connections: none active; no available remote runtimes reported.

### Voice and crash facts
- Voice host BOUND and READY, ping latency 3 ms, zero restarts. On-device speech recognizer reports available; Egyptian Arabic and English system locale checks remain CHECK_PENDING.
- Offline inventory advertises Sherpa Moonshine v2 Arabic/English, but the Arabic model files are not present; Moonshine English is present. Silero VAD is present/READY. Listed TTS model files are absent; Android system TTS exists.
- 115 retained voice-turn events: 26 recognizer creations, 26 sessions started, 28 cancellations, 8 empty results, 5 final transcripts, 4 accepted turns, 7 TTS starts/completions, 4 reply deliveries. 13 STT failures; last code `PLATFORM_RECOGNIZER_ERROR`. This does not establish Egyptian Arabic end-to-end quality.
- Diagnostics report 10 crash records; process-exit summary has 5 `NATIVE_CRASH` records (one `:voice`, four `:omniroute`); no Android LOW_MEMORY exit reason in the captured set. One recent classified ModelManager failure: `RESOURCE_EXHAUSTION`, retryable, recovery action RETRY.
- Diagnostics returned no raw crash text, as designed.

### Objective/Builder/ledger facts
- Engineering ledger integrity VERIFIED; head sequence 3,473; event count 3,472 in the snapshot; command queue empty (0 pending), 1,864 completed commands, 0 quarantined; capacity 32.
- All seven objectives are UNASSESSED except F and G marked REASSESSMENT_REQUIRED. All nine phases are REASSESSMENT_REQUIRED, with zero evidence references and no last-verified timestamps.
- Objective execution state: `OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION`; 67 tasks. Several A tasks are STALE_PLAN_CHANGED with dependency state NOT_EXTRACTED_FROM_CANONICAL_PLAN. B/C/D/E objective assessments are BLOCKED after six decomposition attempts due to no-additional-payment Builder resource rate limits; retry budget exhausted and owner action required.
- Builder: BLOCKED, no cloud Builder resource, no local execution authorization, local investigation unavailable, local source synthesis disabled, no resident/reasoning/local model available. GitHub repository credential is configured. No task was kicked or approved.
- Task Inbox: 5 retained entries; 4 COMPLETED, 1 FAILED. Inbox completion is explicitly not proof of build/test/release/deployment.

### Updated assessment
The primary product blocker is now precisely bounded: the phone has the native inference service and three model files, but the active provider is still HEURISTIC because the safe model admission gate blocks the 0.6B model by 96 MiB and the 2B model by 1,115 MiB. This is a measurable capacity/admission gap, not a missing model download. Do not weaken the 1,536 MiB Android reserve or 512 MiB worker allowance. The next viable improvement must reduce actual model working set through verified conversion/layout/demand paging, or demonstrate a safe host-memory change, then re-measure on the same handset.

Builder is a separate systemic blocker: current runtime has neither a free cloud worker nor a local synthesis path, while objective assessments have become stale and decomposition retries are exhausted. A zero-budget/on-device implementation path is required; the current Builder readiness contract does not satisfy it.


## Additional production-wiring and cross-cutting findings — 2026-12-19

### Live system graph is registration, not runtime proof
- `system.graph` returns `evidence_type=architecture_registration`, `runtime_availability_verified=false`, 62 declared nodes, 91 edges; the response truncates nodes at 50.
- All 50 returned nodes have `registration_state=DECLARED_IN_SYSTEM_GRAPH` and `runtime_availability=NOT_MEASURED`. This graph cannot be used as proof that every component is instantiated, reachable or healthy.
- The real composition path inspected is `FridayEngine.init → TurnPathAssembly.assemble → LatencyPipeline`; it constructs a single ModelManager, ResourceGovernor, CognitiveEngine, memory substrate, and `UnifiedProcessAlgorithm`. The UPA is passed into the production LatencyPipeline.
- `GlobalNervousSystem.kt` exists, but neither `FridayEngine.kt` nor `TurnPathAssembly.kt` references or constructs it; the system graph does not list it among the returned nodes. Therefore it is **not evidenced as part of the active production turn path**. Treat it as source-only/dormant until a full reference/instantiation trace proves otherwise. Do not silently replace UPA; the canonical design says extend both.
- This exposes duplicate/parallel coordination authorities: the production turn uses UPA + CapabilityFabric/DeterministicCapabilityRouter; the separate GlobalNervousSystem owns another CapabilityRouter/OrganismCoordinator/registry. Their integration and authority boundary are not proven.

### Model/brain and memory coupling
- `TurnPathAssembly` builds a persistent app-private `FridayIndividual` (identity, experience substrate, character evidence ledger and reflection gate) independent of ModelManager. It also builds SQLite-backed MemoryGraphStore, BlendedMemoryRetriever, identity/world/emotion/social/continuity stack and a single CognitiveEngine.
- `ActiveModelPointEmbeddingProvider` obtains embeddings from the already-loaded model's native POINT operation. If no compatible model is warm, it throws a typed `EmbeddingUnavailableException`; `BlendedMemoryRetriever` falls back to lexical retrieval and rate-limits failed embedding probes. Thus persistent memory can remain available without a neural model, but semantic embedding recall is degraded/disabled until a model is active.
- The app composition root creates `UniversalResearchEngine` with a CloudModelRouter and `InMemoryMechanismsStore`; this is demand-driven and not evidence of a zero-cloud offline Builder/research worker. Its mechanism store is not durable across process death.
- The source indexes Kokoro TTS and Moonshine v2 Arabic/English STT capabilities into capability memory. The live phone inventory, however, reports no Kokoro/Silero TTS model files and no Arabic Moonshine model files (English Moonshine is present; Android system TTS exists). This declared-vs-installed capability mismatch needs an availability gate before the router advertises these as ready.

### Builder and objective decomposition
- Live Builder state is BLOCKED: zero free cloud workers, no local execution authorization, local investigation unavailable, local source synthesis disabled, and no resident/reasoning/local model available. GitHub repository credential is configured, but this does not provide an on-device Builder execution engine.
- Objective state has 67 tasks; all seven objectives are UNASSESSED or REASSESSMENT_REQUIRED; nine phases are REASSESSMENT_REQUIRED; evidence references and last-verified timestamps are absent.
- A-task dependency state is `NOT_EXTRACTED_FROM_CANONICAL_PLAN`; B/C/D/E assessments are blocked after six decomposition attempts by no-additional-payment Builder rate limits. The current plan hash has changed since prior decomposition. This is a systemic execution/control-plane blocker, not just a model issue.

### PR #523 implementation boundary
- The PR's catalog switches the resident model from the phone's current Q4_K_M artifact (396,704,416 bytes) to Q8_0 (639,446,688 bytes). The Q8_0 model is larger on disk.
- The assembly patch rejects direct mmap of raw GGUF (`ME_FMT=1)); it maps only native `.asmbin` rows (`ME_FMT=0`) with verified row layout. The CI worker script uses the upstream Python `gguf_to_asmbin.py` as a format oracle and tests a generated .asmbin, but this is build-time/CI-only.
- `UniversalGgufImporter` in the app imports/verifies the GGUF file; the production `NanoAwareAarch64AsmBackend` passes that GGUF to the worker. No app-private streaming GGUF→native .asmbin conversion, native artifact SHA-256 verification, or runtime native-artifact selection is present in the inspected app path. The PR body itself acknowledges these remain unimplemented.
- Consequently, the current PR is a safety/format-validation stage, not yet a shipped demand-paging memory reduction. Until the app path creates and verifies .asmbin, raw GGUF matrix weights remain anonymous/converted in the worker; no physical RAM savings may be claimed. The 639 MB Q8 catalog switch may increase the anonymous working set relative to the current Q4 phone model until conversion is wired.
- Memory safety check: current `GgufInspector` sets `fileBackedWeightBytes=0` for raw GGUF, and `ModelWorkingSetEstimate` rejects any nonzero raw-GGUF file-backed weight bytes. This is conservative and must remain. The actual undercount question still requires full tensor-layout and runtime peak-RSS verification; do not merge based solely on static checks.

### Newly examined production paths
- `FridayEngine.init`: constructs `ProcessIsolatedModelBackend`, one failure surface/recovery controller/ImmuneSystem, local durable turn trace and provenance stores, `NanoSymbioticController`, and `TurnPathAssembly`; it installs the resulting LatencyPipeline into LatencyLayer.
- `TurnPathAssembly`: constructs `FridayIndividual`, `MemoryGraphStore`, `BlendedMemoryRetriever`, identity/emotion/social/continuity and capability layers, one ModelManager/ResourceGovernor/CognitiveEngine, UPA and LatencyPipeline.
- `UnifiedProcessAlgorithm` is production-wired; `GlobalNervousSystem` remains unproven/dormant in that path.
- `FridayIndividual` persists identity, experiences and evidence-backed character changes under app-private `filesDir/friday`; this is a real model-independent continuity substrate, not a neural model.


## Full branch/PR enumeration update

- Branch search completed all cursor pages: **525 branches** enumerated over 7 pages, including `main`, current `work/brain-demand-paged-dense-weights`, 50+ audit/repair/feature/plan branches and the new dedicated audit branch. All names are known; branch tips, commit ages, PR linkage, merge status and stale/orphan status remain unexamined one-by-one. Do not bulk-delete.
- Open PR search returned exactly **8** open PRs. PR #523 is the demand-paged model candidate; the other seven cover Android backup privacy, memory-forget propagation, Shizuku rebinding, one-shot approvals, Sentinel/Android/recovery tests, Friday Table and Builder acceptance.
- Closed PR search returned 100 entries (search cap); complete closed history and review/comment threads remain unexamined. PR #523 has no top-level comments, no reviews and no inline review comments at the time checked.
- Actions repository metadata reports **10,346 total workflow runs**; full historical pagination is still not completed. Recent-run window and relevant PR runs have been inspected.


## Mainline signed artifact / phone-version reconciliation — 2026-12-19

- Latest main push build: run `50224431535`, main SHA `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`, success (04:24:33–04:50:04 UTC; ~25m31s).
- Latest signed release workflow: run `50227605518`, run number 1520, success. The signing job built the production APK, verified its signature and emitted metadata; it preserved the signed APK artifact but deliberately withheld GitHub release publication because `publish_release` defaults to false and publication is owner-dispatched by design. Permanent signing secrets were configured; this was not a missing-credential failure.
- Artifact `friday-signed-release-1520`, artifact ID `17196302398`, 193,452,419 bytes, SHA-256 of ZIP `60bd345fa4b51fa92aa60d5054b5f42153f31e37e2020cfdd92cd2db5ad86762`. It contains `app-release.apk` (201,650,120 bytes), release metadata and an APK SHA file.
- Embedded metadata: applicationId `ai.friday.assistant`, versionName `1.0.1520`, versionCode `2520`, source SHA `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`, certificate SHA-256 `FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8`, update mode `same-signature-in-place`, APK SHA-256 `3056933e72815dd168a6f74fe975f0032e0884268ded770c9cae8888cf9a806d`.
- Independently streamed the APK bytes from the artifact and confirmed the actual APK SHA-256 exactly matches embedded metadata. CI's `Verify APK signature` step passed. The local container lacks `apksigner`; `jarsigner` is not an Android v2/v3 APK verifier and its "jar unsigned" output is not treated as evidence against the CI signature result.
- Live enrolled phone remains `1.0.1516` / versionCode `2516`, source SHA `8d4d127f...`. It is four versionCode increments behind the latest signed mainline artifact and five commits behind current main. The current 1.0.1520 artifact is installable mainline output, but it does not contain PR #523 changes and is not a new verified improvement from this audit.


### Release publication control clarification
The signed-release workflow has `contents: write` and uses the workflow `GITHUB_TOKEN`. Its `publish_release` dispatch input defaults to false; a successful mainline run creates a signed candidate artifact without publishing a GitHub Release. The run #50227605518 passed signing verification and intentionally preserved the artifact while skipping publication. No credential gap was observed.


## Q8 assembler failure root cause and correction — 2026-12-19

- The diagnostic-enhanced CI run #50439155988 exposed the exact error: `q8_test.s:13: Error: immediate cannot be moved by a single instruction`.
- Generated harness line 13 was `ldr x2, =#<output_size>`. GNU AArch64 assembler treated the `#` as an immediate form, which cannot encode the large real-model output size in a single instruction. This was a harness-generation bug, not evidence of an invalid `gg_q8_rows` routine.
- Corrected the pseudo-op to `ldr x2, =<output_size>` (literal-pool load) in PR #523 branch commit `6e035798f2807ada604e597c5675c99ecc671faf`. The previous failure is the before measurement; the fix has been committed and CI run #50440368012 is in progress. Do not call this verified until the actual-model Q8 test, full CI and installable artifact pass.


## Exhaustive main-tree directory and test-file inventory — main 35e6cd8a079a2996505c9b3f8fe5bf12d2541542

Source tree snapshot: `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`; Git tree contains 1800 entries (not truncated). The following inventory records all source/test directories and all discovered test-source files. File-level assertion/meaningfulness review is not yet complete; unreviewed tests remain explicitly NOT EXAMINED rather than presumed useful.

### Directory/package inventory (297 paths)
- `builder-requests/` — FOUND; directory/package inventory only; individual contents not all examined.
- `formal/` — FOUND; directory/package inventory only; individual contents not all examined.
- `formal/lean/` — FOUND; directory/package inventory only; individual contents not all examined.
- `formal/lean/FridayFormal/` — FOUND; directory/package inventory only; individual contents not all examined.
- `governance/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/bootstrap/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/bootstrap/host/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/bootstrap/plan/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/cloud/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/diagnostics/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/env/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/failure/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/github/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/github/reporting/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/livecontrol/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/memory/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/adapters/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/asm/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/storage/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/reverseengineering/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/runtime/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/screens/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/update/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/androidTest/java/ai/friday/assistant/voice/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/assets/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/assets/friday/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/cpp/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/cpp/silero_vad/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/aiworkforce/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/aiworkforce/table/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/alerts/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/anchor/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/android/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/approval/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/approvals/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/body/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/bootstrap/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/bootstrap/host/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/builder/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/capability/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cloud/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognition/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognition/workspace/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/capability/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/execution/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/graft/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/immune/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/memory/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/model/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/planning/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/cognitive/seed/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/contract/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/engine/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/identity/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/presence/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/render/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/resource/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/companioncore/ui/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/continuity/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/diagnostics/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/emotion/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/env/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/evolution/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/failure/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/federation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/genome/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/github/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/github/outbox/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/github/reporting/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/algo/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/bus/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/fallback/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/mod/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/pipeline/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/protocol/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/humancore/store/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/identity/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/identity/owner/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/inbox/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/integration/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/integration/antigem/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/language/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/latency/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/livecontrol/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/memory/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/memory/provenance/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/microsystem/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/model/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/model/adapters/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/model/asm/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/model/config/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/model/storage/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/modelsim/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/mutant/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/mutation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/nervous/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/onefriday/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/operations/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/organism/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/policy/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/prediction/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/process/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/research/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/research/universal/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/resolution/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/resource/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/reverseengineering/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/runtime/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/runtime/discovery/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/sandbox/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/selfreconfig/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/selfrepair/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/selfstudy/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/session/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/social/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/symbiosis/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/threads/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/trace/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/tts/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/turn/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/ui/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/ui/components/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/ui/navigation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/ui/preferences/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/ui/screens/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/ui/theme/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/update/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vad/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/validation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/animation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/components/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/demo/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/glow/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/hud/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/motion/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/orb/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/orbital/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/particle/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/reactor/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/theme/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/tokens/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vf/typography/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/video/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/vision/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/voice/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/java/ai/friday/assistant/voice/provider/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/drawable/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/font/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/mipmap-anydpi/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/mipmap-anydpi-v26/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/values/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/res/xml/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/resources/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/main/resources/replay/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/aiworkforce/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/aiworkforce/table/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/alerts/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/anchor/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/android/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/approval/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/approvals/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/body/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/host/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/builder/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/capability/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cloud/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognition/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognition/workspace/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/execution/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/graft/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/immune/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/model/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/planning/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/continuity/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/emotion/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/env/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/evolution/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/failure/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/federation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/genome/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/github/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/github/outbox/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/humancore/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/humancore/mod/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/humancore/store/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/identity/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/identity/owner/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/inbox/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/integration/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/integration/antigem/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/language/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/latency/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/memory/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/memory/provenance/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/microsystem/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/model/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/model/adapters/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/model/asm/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/modelsim/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/mutant/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/mutation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/nervous/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/operations/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/organism/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/phaseb/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/prediction/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/process/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/research/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/research/universal/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/resolution/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/resource/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/runtime/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/sandbox/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/selfreconfig/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/selfrepair/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/selfstudy/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/social/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/threads/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/trace/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/tts/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/turn/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/update/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/validation/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/vf/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/voice/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/java/ai/friday/assistant/voice/provider/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/resources/` — FOUND; directory/package inventory only; individual contents not all examined.
- `mobile/app/src/test/resources/selfrepair/` — FOUND; directory/package inventory only; individual contents not all examined.
- `research/` — FOUND; directory/package inventory only; individual contents not all examined.
- `research/legacy-prototypes/` — FOUND; directory/package inventory only; individual contents not all examined.
- `research/legacy-prototypes/buildtwin/` — FOUND; directory/package inventory only; individual contents not all examined.
- `research/legacy-prototypes/toolbuilder/` — FOUND; directory/package inventory only; individual contents not all examined.
- `runtime/` — FOUND; directory/package inventory only; individual contents not all examined.
- `runtime/friday_fabric/` — FOUND; directory/package inventory only; individual contents not all examined.
- `runtime/native/` — FOUND; directory/package inventory only; individual contents not all examined.
- `scripts/` — FOUND; directory/package inventory only; individual contents not all examined.
- `scripts/rea/` — FOUND; directory/package inventory only; individual contents not all examined.
- `services/` — FOUND; directory/package inventory only; individual contents not all examined.
- `services/friday-live-control-v2/` — FOUND; directory/package inventory only; individual contents not all examined.
- `services/friday-live-control-v2/src/` — FOUND; directory/package inventory only; individual contents not all examined.
- `services/friday-live-control-v2/supabase/` — FOUND; directory/package inventory only; individual contents not all examined.
- `services/friday-live-control-v2/supabase/migrations/` — FOUND; directory/package inventory only; individual contents not all examined.
- `services/friday-live-control-v2/test/` — FOUND; directory/package inventory only; individual contents not all examined.
- `third_party/` — FOUND; directory/package inventory only; individual contents not all examined.
- `third_party/licenses/` — FOUND; directory/package inventory only; individual contents not all examined.
- `tools/` — FOUND; directory/package inventory only; individual contents not all examined.
- `tools/friday-builder/` — FOUND; directory/package inventory only; individual contents not all examined.
- `tools/rea/` — FOUND; directory/package inventory only; individual contents not all examined.
- `tools/rea/adapters/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/agent-logs/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/architecture/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/design-system/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/design-system/system/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/progress_exports/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/reviews/` — FOUND; directory/package inventory only; individual contents not all examined.
- `vault/tool_registry/` — FOUND; directory/package inventory only; individual contents not all examined.

### Test-source inventory (469 files)
- `mobile/app/src/androidTest/java/ai/friday/assistant/PresenceNavigationInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/SharedTextIntakeInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ShizukuInstallBinderContractTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/ChatGPTPlanIdTokenInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/ChatGPTPlanRevocationInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/ChatGPTPlanSeatApiInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/ChatGPTPlanSeatInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/ChatGPTTaskApprovalInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/ChatGPTTaskWorkerApiInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/aiworkforce/table/SecureMockWebServer.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/bootstrap/BootstrapManagerInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/bootstrap/host/HostAcceptanceEvidenceInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/bootstrap/plan/ObjectiveExecutionLedgerRepairInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/cloud/AnthropicTaskWorkerInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/cloud/OmniRouteCredentialMigrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/diagnostics/PhoneActionDiagnosticsInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/diagnostics/SystemScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/env/LiquidEnvironmentManagerInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/failure/MainThreadLivenessMonitorInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/github/reporting/FridayAgentTaskRelayConsentStoreInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/github/reporting/GitHubCredentialStoreInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/livecontrol/FridayLiveControlInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/memory/AndroidMemoryGraphStoreForgetInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/AndroidResourceSnapshotInstrumentedFixture.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/InferenceProcessExitInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/InferenceServiceAbiFallbackInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/InferenceServiceMessageSnapshotInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/adapters/NativeInferenceBoundaryInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/asm/Aarch64AsmWorkerLaunchInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/model/storage/OfflineModelLibraryInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/reverseengineering/InstalledApkAnalyzerInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/runtime/FridayExternalConnectionForegroundServiceInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/runtime/OmniRouteEmbeddedRuntimeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/runtime/WorkManagerForegroundServiceManifestTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/AlertsScreenInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/FridayActionLayoutInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/HomeScreenActionabilityInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/IndividualScreenPersonaInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/ModelScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/ModelSimulationScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/MoreSheetNavigationInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/SettingsScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/SystemScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/TaskDetailNavigationInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/screens/EnvironmentScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/screens/HomeScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/screens/PresenceScreenInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/ui/screens/TaskInboxInteractionInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/update/FridayUpdateResumableDownloadTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/update/FridayUpdateStateInstrumentedTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/androidTest/java/ai/friday/assistant/voice/VoiceSubstrateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayEngineDeviceControlEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayMicEndpointingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayShellServiceOutputReaderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayShellServiceParsingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayShellServiceProcessDiagnosticsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/FridayTtsErrorFallbackTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/LocalTurnJournalTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/ScreenBridgeAppOpsValidationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/ScreenBridgeStatusTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/SpeechBridgeFailureCodeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/VideoShareSummaryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/VoiceListenTraceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/aiworkforce/table/ChatGPTTaskWorkerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/aiworkforce/table/FridayTableFailureSemanticsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/aiworkforce/table/OvhAnonymousSeatTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/aiworkforce/table/TaskCapsuleCompilerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/alerts/LocalAlertStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/anchor/AnchorEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidAppLaunchCapabilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidAppOpsAuditCapabilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidCapabilityChainExtensionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidDeviceHealthSnapshotCapabilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidInstalledPackageInventoryCapabilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidMediaControlCapabilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/AndroidSystemServiceProbeCapabilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/DeviceControlRouterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/MediaSessionControlBackendTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/RiskGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/ScreenBridgeControlBackendTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/android/ShizukuDeviceAcceptanceRunnerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/approval/ApprovalGateSecurityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/approval/TaskWritePathPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/approvals/LocalApprovalQueueJsonTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/approvals/LocalApprovalQueueTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/body/BodyCommunicationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/body/MemoryStoreRetentionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/body/SerializedMailboxTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/body/StreamingTtsChannelTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/body/SystemTtsTestEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/host/HostAcceptanceEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/host/HostBootstrapPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/host/HostSetupChecklistTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/BuilderCloudTaskWorkerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/CandidateRepairPlannerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveBuilderAntiGemEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveBuilderCandidateExecutorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveCloudDecompositionWorkerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveExecutionLedgerStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectivePlanParserTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectivePlanSyncPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveTaskDecomposerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveTaskDecompositionValidatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/bootstrap/plan/ObjectiveTaskDependencyGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/builder/FabricatorCapabilityBridgeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/builder/FabricatorEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/builder/FileFabricationArtifactStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/builder/ToolValidatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/capability/CapabilityRouterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/AnthropicMessagesProviderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/BuilderCloudProviderPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/CloudModelRouterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/CloudRouterModelProviderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/ModelOperationalMemoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/OmniRouteCloudProviderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/OmniRouteManagementClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cloud/OvhAnonymousCloudProviderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognition/workspace/ContinuityLawProductionWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognition/workspace/ContinuityLawTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognition/workspace/FileIdentityEvidenceWorkspaceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognition/workspace/WorkspaceCoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/AmbiguousReferenceClarificationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/AttentionEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/CognitiveContextBuilderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/CognitiveEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/CognitiveStateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/ContextWindowAssemblerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/GoalDecompositionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/IntentClassificationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/IntentInferenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/PronounResolverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/ReferenceStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/SalienceScorerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/Stage01AIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/Stage01BIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/Stage01CIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/StaleContextDecayTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/StepExecutionLoopTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/TaskWorkingMemoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/TopicTrackerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/WorkingMemoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/CapabilityEvidenceLedgerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/CapabilityExecutorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/DebugReplanTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/DebugTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/FabricTestSupport.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/ImmuneIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/InvocationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/LifecycleTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/RegistryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/capability/ResolutionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/execution/ExecutionEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/execution/ExecutionIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/graft/CognitiveReconstitutionPlannerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/immune/ContainmentTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/immune/ImmuneMemoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/immune/ImmuneSystemTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/immune/PolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/ContinuityManagerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/ContinuityRestartTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/ExperienceRecordTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/MemoryCandidateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/MemoryConflictResolverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/MemoryConsolidatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/MemoryProvenanceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/memory/MemoryUpdateEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/model/ModelSubsystemSmokeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/planning/CognitivePlanningIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/planning/DecisionEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/planning/GoalPlannerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/planning/PlanGraphTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/CharacterReflectionGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/FridayDevelopmentLearningAblationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/FridayIndividualTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/FridayModelFreeMindTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/FridaySeedSubstrateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/IndividualCharacterLedgerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/IndividualGoalContinuityReplayTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/cognitive/seed/IndividualGoalContinuityStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/AnimationControllerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/BindingParityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/CompanionClockTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/CompanionCoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/CurrentActionDiscriminatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/DependencyLintTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/EmotionExpressionLayerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/FakeBinding.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/HumanCoreIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/MobileResourceManagementTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/OrbStateMachineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/PresenceEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/SignalMapperTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/companioncore/TestFixtures.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/continuity/ContinuityGateProductionPathTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/continuity/ContinuityGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/ActionTraceStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/CrashJournalTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/DiagnosticEventLogTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/DiagnosticRunnerSignalClassificationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/EngineFailureHealthGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/FridayInspectionSnapshotTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/FridayTaskProposalTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/LiveCapabilityInventoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/ModelRuntimeDiagnosticSummaryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/PhoneMemoryPressureAnalyzerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/ProcessExitDiagnosticsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/RuntimeTraceJournalTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/ShizukuBindingHealthGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/diagnostics/TurnDiagnosticJournalTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/emotion/EmotionFusionTier1ProductionPathTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/emotion/FusionLayerTier1Test.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/env/AndroidHostSnapshotTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/env/EnvironmentProfileTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/env/EnvironmentRepositoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/env/FridayHybridStartupSelectionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/evolution/CandidateGeneratorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/evolution/DiagnoseRepairIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/evolution/LlmSpecSynthesizerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/evolution/PromotionRollbackTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/BackoffPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/CircuitBreakerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/EngineContainmentEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/FailureEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/FailureStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/NervousSystemFailureTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/RecoveryControllerFailureBusTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/failure/RecoveryControllerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/federation/FederationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/genome/GenomeArchiveTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/genome/GenomeRegistryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/genome/GenomeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/outbox/DevelopmentRequestOutboxTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/AgentTaskReplyInboxBridgeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/AgentTaskReplyStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/FridayAgentTaskRelayTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/FridayGitHubReportClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/GitHubAgentTaskRelayClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/GitHubDevelopmentRepositoryClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/github/reporting/ReaAssimilationPacketStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/AlgoTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/ConflictResolverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/ConsistencyGuardTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/CriticalFixRegressionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/LongHorizonSimulationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/PipelineIntegrityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/StorePersistenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/TestHarness.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/mod/RelationshipModelingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/mod/SocialIntelligenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/humancore/store/FileStorageAtomicityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/HumanCognitiveEmotionalArchitectureTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/IdentityContextAffectFormattingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/PersonaTunerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/SelfModelTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/Stage03IntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/UserModelTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/WorldModelServiceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/owner/FileOwnerBindingPort.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/identity/owner/OwnerBiometricBindingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/inbox/LocalTaskInboxJsonTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/inbox/LocalTaskInboxRecoveryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/inbox/LocalTaskInboxTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/integration/antigem/AntiGemBridgeClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/integration/antigem/AntiGemDiagnosticReportTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/ForgetProductionWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/IdentityInChatPipelineGroundTruthTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/JvmCompositionHarness.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/JvmCompositionHarnessTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/ThreadObjectsProductionWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/TurnTraceProductionWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/jvmtest/WorkspaceProductionWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/language/DialectDetectorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/language/DialectIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/AckPhrasesTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/ContextWindowAssemblerGroundTruthTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/LatencyPipelineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/OllamaModelBackendLiveWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/PhaseAIdentityWiringLiveTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/PhaseAIntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/PhaseAMemoryWiringLiveTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/ReasoningTierServeGroundTruthTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/SequentialTtsPreloaderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/Stage04LiveWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/latency/WarmupEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/EngineReadinessTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/EngineScopeContainmentTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/EngineScopeTripwireTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/EngineSlotAccessorTripwireTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/FailingOrganContainmentTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/FakeOllama.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/LanguageTagResolutionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/OllamaDownSurvivalTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/OllamaGapRecordingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/ResidentTierLoadTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/SynthesisCompletionGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/TtsReadinessTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/TypedTurnGenerationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/launchsurvival/UiEngineAccessTripwireTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/BuilderWorkDiagnosticsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FakeSharedPreferences.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayDevicePackageInventoryIntegrityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandAuthorizationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandBridgeBuilderReadinessTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandBridgeModelStatusTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandCanonicalJsonTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandDiagnosticsFailureTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandExpiryPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandMemoryPreflightTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandModelStatusTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandObjectiveStatusTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringEventLedgerRecoveryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringUiOperatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayEngineeringUiPostconditionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayLiveControlClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayLiveControlStatusTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayLiveControlStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayProcessExitSummaryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayResourceAdmissionSemanticsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/livecontrol/FridayVirtualScreenRuntimeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/BlendedMemoryRetrieverAsyncTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/BlendedMemoryRetrieverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/ConsolidationDaemonTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/CorrectionChainTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/EmbeddingProviderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/KotlinVectorStore.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/MemoryConsolidationLoopTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/MemoryGraphStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/MemoryImportanceScorerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/SignalSplitScorerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/Stage02IntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/TestEmbeddingProvider.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/provenance/AdapterManifestTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/provenance/ForgetPropagationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/provenance/ProvenanceLedgerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/memory/provenance/ProvenanceProductionWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/microsystem/MicroSystemRegistryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/AndroidThermalStatusMappingTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/CognitiveAdmissionPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/FakeModelBackend.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/FakeModelBackendContractTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/FakeResourceSnapshot.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ModelBackendCapabilitiesTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ModelBackendContractTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ModelManagerLifecycleTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ModelManagerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/OllamaModelBackendTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ResolvedModelIdentityStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ResourceGovernorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/ShizukuMemoryTelemetryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/Stage04IntegrationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/UnavailableModelBackend.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/VerifiedBundleModelActivationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/adapters/LocalInferenceEngineResourceConfigTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/asm/Aarch64AsmWorkerSelectorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/asm/AsmWorkerProtocolPointTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/asm/AsmWorkerProtocolTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/asm/NanoAwareAarch64AsmTextTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/asm/NanoAwareWorkingSetEstimateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/Aarch64GgufRuntimeCapabilitiesTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/AtomicModelFilePromoterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/Edge0AndroidHostCompatibilityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/Edge0AssetCatalogAdapterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/GgufInspectorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/ImportedModelVaultPathPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/ModelBundleDirectoryVerifierTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/ModelBundleManifestValidatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/ModelBundleVaultTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/OfflineModelCatalogTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/OfflineModelLibraryCancellationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/PinnedModelDownloaderPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/model/storage/ResidentModelBootstrapPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/modelsim/ModelHubCatalogTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/mutant/EnvironmentLifecycleTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/mutation/EnvironmentFactoryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/mutation/FitnessModelEvidenceTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/mutation/LlmSynthesisProviderRepairTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/mutation/MutationEvolutionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/nervous/NervousSystemTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/EntryParityTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/FakeMemoryGraphStore.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/InjectedClockTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/JvmPlatformPorts.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/TurnPathAssemblyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/TurnPathClockAllowlistTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/onefriday/WallClockAllowlistTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/operations/ManagedOperationControllerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/organism/OrganismLifecycleTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/phaseb/PhaseBDisconnectedSubsystemWiringTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/prediction/ExpectationStateEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/process/UnifiedProcessAlgorithmTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/research/ResearchPipelineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/research/UniversalResearchTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/research/universal/UniversalResearchPipelineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/resolution/FuzzyCommandResolverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/resource/ResourceGovernorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/runtime/FridayRuntimeControllerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/runtime/RuntimeBinderAttachmentTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/runtime/RuntimeBinderHealthTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/sandbox/CloudVmSandboxExecutorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfreconfig/SystemGraphTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfrepair/DiagnosisEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfrepair/GradleXmlFailureObserverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfrepair/SandboxGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfrepair/SelfRepairLoopTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfrepair/SourcePatchTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfstudy/ApplicationSelfStudyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfstudy/ApplicationSourceIndexTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/selfstudy/SelfStudyDevelopmentRequestBridgeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/social/ConfidentialityFirewallTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/social/PersonRelationshipModelTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/social/PersonRelationshipProductionPathTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/AdaptiveFabricBenchmarkRunnerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/AdaptiveMemoryPlannerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/AtomicPropertiesFileTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/HostAdaptationEnvelopeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/HostStudyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/LiquidSymbiosisEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/NanoSymbioticPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/NanoWorkloadPlannerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/StorageDirectorySafetyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/UniversalAdaptiveFabricTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/ValidatedComputeProfileSelectorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/VenomContinuityStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/VenomHostMigrationCoordinatorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/symbiosis/VenomSymbioticBondTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/threads/ThreadObjectsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/trace/TurnTraceStoreTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/tts/SystemTtsDurationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/turn/FridayReplyDeliveryTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/update/FridayShizukuPackageInstallerResultTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/update/PendingUpdateVersionRelationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/validation/PromotionGateTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/validation/ValidationTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/vf/AnimationEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/vf/JvTokensTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/vf/MotionEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/vf/ParticleEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/vf/ReactorEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/vf/TypographyEngineTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/FridayPhoneDecisionToolTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/FridaySpeechRecognizerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/HotwordAvailabilityProbeTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/HybridVoiceSpeechRecognizerPortTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/IncrementalSentenceSegmenterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/JevDecisionClientTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/JevPhoneActionPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/MoonshineModelSelectionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/Pcm16WavReaderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/Pcm16WavWriterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/PhoneActionPlannerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/PhoneCommandInterpreterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/PhoneCommandOrchestratorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/PhoneTargetResolverTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/SimpleSystemSpeechRecognizerPortTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/SystemTtsDefaultSelectionTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceActivityMeterTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceCaptureLimitsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceMetricsTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceModelManagerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceModelManifestTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceOutputPathFailureTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceProsodyExtractorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceProviderSelectorTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceSchedulerTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceSynthesisFallbackPolicyTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/VoiceTurnLifecycleRecorderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/provider/ReferenceAudioLoaderTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).
- `mobile/app/src/test/java/ai/friday/assistant/voice/provider/SherpaSynthesisCancellationCallbackTest.kt` — FOUND; NOT EXAMINED individually (assertion semantics, false-positive/never-fail risk, and production reachability pending).

### Inventory notes
- Main source packages under `mobile/app/src/main/java/ai/friday/assistant`: 123 directory paths enumerated.
- Test-source file count includes Kotlin/Java/Python/shell test files under source test roots; it is a file inventory, not a count of individual test methods.
- PR-only test files in PR #523/#524/#525 are not part of this main-tree snapshot; they are tracked separately in the PR audit sections.
- Test methods, test assertions, mock/fake usage, and reachability still require a per-file review. CI pass/fail does not prove that a test could fail for the intended defect.


## Repository size and binary footprint — main 35e6cd8

- GitHub repository metadata: public, default branch `main`, reported repository size **209,210 KiB** (~204.3 MiB).
- Complete main tree: 1,800 entries, 1,470 blobs, current working-tree blob bytes **183,817,065** (~175.3 MiB), 8 blobs larger than 1 MiB.
- Largest current blobs:
  - Sherpa ONNX Android AAR `local-repo/com/k2fsa/sherpa/onnx/sherpa-onnx-android/1.13.2/sherpa-onnx-android-1.13.2.aar`: 56,655,608 bytes (~54.03 MiB).
  - `jniLibs/arm64-v8a/libonnxruntime.so`: 25,831,632 bytes (~24.63 MiB).
  - Four root ZIPs `New Folder 2.zip`, `New Folder 1.zip`, `New folder.zip`, `New Folder 3.zip`: combined 74,676,569 bytes (~71.2 MiB). Their contents, licensing, origin and runtime necessity are **NOT EXAMINED**. They are suspiciously named and large; do not delete until contents and history are verified.
  - Sherpa ONNX JNI/C API binaries: 4.41 MiB and 4.13 MiB, plus C++ API 0.40 MiB.
- The 4 root ZIPs alone are ~40.6% of current tree blob bytes. The AAR and ONNX runtime are large but likely production dependencies; their exact license and duplicate status still need verification.
- Current-tree size versus repository size suggests additional historical object storage, but exact git-history bloat/commit count has not been measured. No destructive cleanup performed.


## Hard-constraint audit: cloud integrations, vendor SDKs and APK footprint — 2026-12-19

The current user directive permits open-source/on-device runtime and GitHub CI delivery only. The current main source still contains optional external AI/provider integrations that conflict with that constraint, even though the live phone currently reports no active provider connection.

### External AI/cloud surfaces found in production source
- `FridayEngine.kt` constructs/retains `CloudModelRouter` and `BuilderCloudModelRouter`, and wires cloud reasoning into the research engine. It also contains comments about cloud adapters and bounded external reasoning.
- `SettingsScreen.kt` exposes ChatGPT Plan Seat background reasoning, Anthropic API key/provider, OmniRoute subscription gateway (including account login, MFA, management key creation/revocation and subscription-only inference), optional Jev cloud decision support, and REA GitHub Actions cloud investigation.
- `FridayApplication.kt` automatically resumes the embedded OmniRoute runtime when an OmniRoute credential is configured.
- `OmniRouteRuntimeService.kt` starts a private loopback Node server in the isolated `:omniroute` process. This is a local gateway to external subscription providers, not an on-device neural model.
- The live `runtime.status` read-only operation reports `active_connection=null` and no available external runtimes. `builder.status` reports no cloud resources. No provider request was made during this audit.
- The live diagnostics record four `NATIVE_CRASH` exits for `:omniroute` and one for `:voice`. Raw crash logs are not exposed by the privacy-filtered diagnostics source. The current runtime is not active.
- These external provider paths are not acceptable under the current zero-cloud/no-account constraint. The production app must not start or call them; GitHub CI remains the only explicitly permitted hosted execution path for building/testing/releasing.

### APK evidence from signed mainline 1.0.1520
- APK path was extracted from verified Actions artifact `friday-signed-release-1520`; APK SHA-256 matched embedded metadata.
- `libnode.so` is **94,827,640 bytes** (~90.4 MiB) inside the APK.
- The same APK contains `libfriday_omniroute_runtime.so` (1.08 MiB), confirming the embedded Node/OmniRoute runtime is packaged.
- The same APK contains Google ML Kit face detection: `libface_detector_v2_jni.so` is 8,520,960 bytes; bundled ML Kit models/assets plus its marker total 12,798,912 bytes (~12.2 MiB).
- These two runtimes account for ~107.6 MiB of the 201.65 MB APK before counting other dependencies. Removing unused/forbidden runtime components could materially reduce APK size, memory pressure, crash surface and attack surface.

### Vendor SDK reachability
- `mobile/app/build.gradle.kts` includes `com.google.mlkit:face-detection:16.1.7`, a proprietary Google SDK, contrary to the current no-vendor-SDK constraint.
- It is used by `vision/CameraPresenceController.kt`, which is only referenced by `ui/screens/VisionScreen.kt`.
- `VisionScreen` is not among the 15 production routes in `FridayNavHost.kt`; repository code search found no other `VisionScreen` references, and Tools/Settings do not link to it. Thus the ML Kit face-detection code is source-present but not production-reachable, yet its native library and model assets are still packaged.
- The Android route matrix dated 2026-12-10 is partly stale: current main still has 15 routes, and now has direct interaction tests for Environment, Home, Presence and Task Inbox; however Missions, Memory, Tools, Voice Studio and Bootstrap still lack direct screen interaction tests in the inspected UI test tree.
- `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` is also a vendor-origin library but is open-source and on-device; its exact license and the Sherpa AAR's license notices still need explicit verification. The repo's `third_party/licenses` currently contains only the llm.asm MIT license; no separate Sherpa/ONNX notices were found at that path.
- `jniLibs/arm64-v8a/README.md` says Android Studio users need only `libonnxruntime.so` and `libsherpa-onnx-jni.so`; the APK also contains `libsherpa-onnx-c-api.so` and `libsherpa-onnx-cxx-api.so` (~4.8 MiB combined). Their actual dynamic-link necessity is not yet verified; do not delete until ELF dependencies and runtime tests are checked.

### Assessment
The main architecture mismatch is not merely that Builder lacks a free worker. The app still ships cloud subscription-provider UI and a 90 MiB Node gateway while the user's current hard constraint requires local/open-source/on-device AI. The live Builder is blocked and no provider is connected, so these paths add size and crash surface without delivering the requested local capability. A separate, test-first local-only enforcement/removal stage is warranted. Do not remove credentials or attempt remote revocation without explicit owner consent; first disable all runtime calls and provider UI, then remove dead packaged runtimes after production-reachability and CI proof.


### Embedded Node/OmniRoute build-chain detail
- `scripts/prepare_omniroute_android.sh` downloads pinned Node.js Mobile Android SDK `v24.22.1-0` from `fogtape/nodejs-mobile` (SHA-256 pinned), clones `cheaper-inference/OmniRoute` ref `release/v3.8.55` at commit `a4bb92e665c001956af30134db55e52e430dadb2`, installs a pinned npm graph, builds a minimal standalone Next.js server, and packages it as `mobile/app/src/main/assets/omniroute-runtime.zip`.
- It copies `libnode.so` for arm64-v8a and x86_64 into `jniLibs`, and CMake builds `libfriday_omniroute_runtime.so` from `omniroute_node_jni.cpp`.
- `mobile/app/src/main/cpp/CMakeLists.txt` currently fails the build if the Node library or headers are absent; the release build therefore depends on this external Node/OmniRoute toolchain even though the user's requested AI runtime is on-device and the live Builder reports no cloud worker.
- The server manifest says it binds to `127.0.0.1:20128`, stores under Friday's `noBackupFilesDir`, and uses an embedded JNI runtime. It is a loopback gateway to OmniRoute subscription providers, not a local model engine.
- This build chain is the source of the 90.4 MiB `libnode.so` payload and must be removed or replaced if the zero-cloud policy is enforced. The local-only implementation must preserve the independent Silero VAD JNI target in CMake.


## CI-generated full source/test/capability inventories — run #50440368012

The workflow's whole-repository inventory and Kotlin vision audit completed successfully; artifacts were downloaded and inspected.

### Source inventory / heuristic audit
- 1,225 tracked code/config files inventoried; 220,623 lines.
- 635 production Kotlin files passed through the whole-file vision audit.
- 48 Python files syntax-compiled; 8 shell scripts syntax-checked.
- Main audit JSON reports 338 heuristic deviations, 615 observations, 0 model calls. Deviation categories: 238 named-wire, 59 flat-threshold, 32 fixed-classification, 9 meaning-arbiter. These are rubric findings, not verified defects; many fixed enums and numeric limits are legitimate. Every item requires evidence before changing.
- The audit's self-check reports 7 deviations and 6 observations. It is a static rubric tool, not a test of runtime behavior.

### Test mapping
- `source-test-map.tsv` maps 635 production Kotlin files: 261 by symbol-reference and 231 by filename (492 with at least one candidate test); **143 have no mapped test candidate**.
- This is lexical mapping only. It does not prove the candidate test exercises the production path, asserts meaningful behavior, or can fail when the defect is present.
- The main tree contains 469 test-source files, while the audit map is limited to 635 production Kotlin files. Per-test assertion and reachability review remains not examined for most files.

### Whole-app code trace
- 1,261 source files, 239,085 lines, 10,066 symbols, 11,215 unique lexical call edges, 11,467 ambiguous call sites.
- No failure stack-frame trace was supplied to this artifact; its zero failure locations means **no logs were supplied**, not that runtime has no failures.
- The trace explicitly warns it is a navigation aid, not proof of runtime reachability. It cannot resolve the dormant GlobalNervousSystem vs production UPA question by itself.

### Sentinel static capability inventory
- 635 production Kotlin files; 13 manifest permissions; 13 manifest components; 37 SharedPreferences; 0 DataStore; 0 Room; 2 SQLite databases; 115 app-private file path candidates; 10 WorkManager workers; 11 source-declared network hosts.
- Every host/worker/resource in this artifact has `runtime_verified=false`; treat them as source-declared only.
- The 11 hosts include Anthropic, OpenAI/auth, Typesafe/Jev, OVHcloud hosted inference, GitHub, Hugging Face, neomas.app and Railway. This confirms the external AI/cloud surface found in Settings and source. GitHub/Hugging Face delivery hosts are separable from cloud inference; Railway live-control is a separate control-plane dependency.
- The 37 SharedPreferences include credential/consent stores for Anthropic, ChatGPT Plan Seat, OmniRoute, Jev, GitHub reporting and live control. Values were not read. Credential contents remain **NOT EXAMINED** for privacy.
- Two SQLite databases are `galaxy_memory_graph.db` and `galaxy_memory_vectors.db`. The app-private file path list includes persistent identity/experience, memory provenance, model vault, task/approval, voice and OmniRoute runtime stores.


## Issue / PR inventory refresh — 2026-12-19

- Open issues: 46; closed issues returned: 11. Search results appear complete at these counts (no pagination overflow observed).
- Open PRs: 10; closed PRs returned: 100. Closed-PR results are capped at 100; full historical PR/comment audit remains NOT EXAMINED beyond the returned set.
- Search result comment-count sum across returned issues and PRs: 1208. This is metadata only; individual comments/review threads have not all been read.
- Branch page 6 returned 27 branches; current branch count is at least 500 + 27. A full paginated branch-name inventory was captured earlier; new branches since then include the active audit/security/MLKit work branches.
- Releases returned: 89; full release inventory below. Latest current release: friday-v1.0.1178 (Friday 1.0.1178); release asset and signature details for older releases are NOT EXAMINED.

### Open issues — found, individual bodies/comments not examined
- #505 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/505) — comments: 2; FOUND, NOT EXAMINED individually.
- #501 [Enable memory-safe dense resident inference on constrained 7–8 GiB Android devices](https://github.com/mhw77655-hue/Friday/issues/501) — comments: 3; FOUND, NOT EXAMINED individually.
- #270 [Prove the complete voice-first turn on-device, including Egyptian Arabic](https://github.com/mhw77655-hue/Friday/issues/270) — comments: 9; FOUND, NOT EXAMINED individually.
- #421 [CRITICAL: provision and activate a real resident neural model on the owner's phone](https://github.com/mhw77655-hue/Friday/issues/421) — comments: 27; FOUND, NOT EXAMINED individually.
- #186 [Integrate ChatGPT intelligence and capabilities into Friday's operation](https://github.com/mhw77655-hue/Friday/issues/186) — comments: 23; FOUND, NOT EXAMINED individually.
- #482 [[Friday Task friday-maint-2463-20261214] Friday one-button maintenance 1.0.1463](https://github.com/mhw77655-hue/Friday/issues/482) — comments: 7; FOUND, NOT EXAMINED individually.
- #393 [Reconcile imported-model inventory across live inspection and models.status](https://github.com/mhw77655-hue/Friday/issues/393) — comments: 5; FOUND, NOT EXAMINED individually.
- #385 [Establish a whole-app truth contract: no capability, runtime or progress claims without evidence](https://github.com/mhw77655-hue/Friday/issues/385) — comments: 6; FOUND, NOT EXAMINED individually.
- #188 [Build the read-only live-device bridge: Friday phone ↔ ChatGPT Cloud inspection](https://github.com/mhw77655-hue/Friday/issues/188) — comments: 33; FOUND, NOT EXAMINED individually.
- #396 [Build Friday-owned persistent engineering workspace and host-neutral resource field](https://github.com/mhw77655-hue/Friday/issues/396) — comments: 2; FOUND, NOT EXAMINED individually.
- #465 [[Friday Task friday-maint-2410-20261212] Friday one-button maintenance 1.0.1410](https://github.com/mhw77655-hue/Friday/issues/465) — comments: 0; FOUND, NOT EXAMINED individually.
- #266 [Start canonical objectives programme — seed acceptance, voice-first, Builder execution](https://github.com/mhw77655-hue/Friday/issues/266) — comments: 18; FOUND, NOT EXAMINED individually.
- #403 [Repair the entire Friday Android app alongside the active end-of-year delivery programme](https://github.com/mhw77655-hue/Friday/issues/403) — comments: 90; FOUND, NOT EXAMINED individually.
- #391 [Replace fixed Builder routes with a liquid, provider-neutral resource field](https://github.com/mhw77655-hue/Friday/issues/391) — comments: 7; FOUND, NOT EXAMINED individually.
- #378 [Build continuous Android Device Health, Battery Attribution, and Threat Triage](https://github.com/mhw77655-hue/Friday/issues/378) — comments: 1; FOUND, NOT EXAMINED individually.
- #379 [Build Device Health Sentinel: longitudinal resource attribution and security triage](https://github.com/mhw77655-hue/Friday/issues/379) — comments: 0; FOUND, NOT EXAMINED individually.
- #184 [Repair installed Friday 1.0.1054: typed/voice conversation and continuity](https://github.com/mhw77655-hue/Friday/issues/184) — comments: 24; FOUND, NOT EXAMINED individually.
- #203 [Build Friday's individual continuity and developmental loop in parallel with REA assimilation](https://github.com/mhw77655-hue/Friday/issues/203) — comments: 13; FOUND, NOT EXAMINED individually.
- #326 [Evolve the inference backend contract for streaming, cancellation and runtime capabilities](https://github.com/mhw77655-hue/Friday/issues/326) — comments: 8; FOUND, NOT EXAMINED individually.
- #324 [Integrate Friday's demand-paged expert fabric with a real sparse-model execution worker](https://github.com/mhw77655-hue/Friday/issues/324) — comments: 14; FOUND, NOT EXAMINED individually.
- #175 [Implement isolated GitHub Actions sandbox and activate Friday's self-repair loop](https://github.com/mhw77655-hue/Friday/issues/175) — comments: 16; FOUND, NOT EXAMINED individually.
- #217 [Build Friday's intelligent Canta-class Android app management and debloating](https://github.com/mhw77655-hue/Friday/issues/217) — comments: 7; FOUND, NOT EXAMINED individually.
- #325 [Add a verified multi-file model bundle vault for adaptive inference backends](https://github.com/mhw77655-hue/Friday/issues/325) — comments: 4; FOUND, NOT EXAMINED individually.
- #271 [Verify and regression-test the WorkManager foreground-service crash](https://github.com/mhw77655-hue/Friday/issues/271) — comments: 5; FOUND, NOT EXAMINED individually.
- #269 [Unify local and cloud intelligence in Friday's hybrid model fabric](https://github.com/mhw77655-hue/Friday/issues/269) — comments: 2; FOUND, NOT EXAMINED individually.
- #268 [Make engineering command relay durable across Friday process death](https://github.com/mhw77655-hue/Friday/issues/268) — comments: 2; FOUND, NOT EXAMINED individually.
- #233 [Expose Friday's local task inbox through the direct ChatGPT tunnel](https://github.com/mhw77655-hue/Friday/issues/233) — comments: 0; FOUND, NOT EXAMINED individually.
- #169 [Friday Intrinsic Immune System: autonomous diagnosis, cloud repair, recovery and cumulative evolution](https://github.com/mhw77655-hue/Friday/issues/169) — comments: 7; FOUND, NOT EXAMINED individually.
- #234 [Make updater distinguish ambiguous Shizuku commit from a failed installed release](https://github.com/mhw77655-hue/Friday/issues/234) — comments: 0; FOUND, NOT EXAMINED individually.
- #187 [Complete glass + AMOLED visual system across all Friday screens](https://github.com/mhw77655-hue/Friday/issues/187) — comments: 1; FOUND, NOT EXAMINED individually.
- #208 [Build the full verified Shizuku capability fabric for Friday](https://github.com/mhw77655-hue/Friday/issues/208) — comments: 10; FOUND, NOT EXAMINED individually.
- #204 [Build owner-triggered self-diagnosis and evidence handoff (no live surveillance)](https://github.com/mhw77655-hue/Friday/issues/204) — comments: 5; FOUND, NOT EXAMINED individually.
- #189 [Build Friday's local-memory / task-scoped Cloud AI bridge](https://github.com/mhw77655-hue/Friday/issues/189) — comments: 3; FOUND, NOT EXAMINED individually.
- #191 [Integrate Anthropic Claude as Friday's task-scoped cloud worker](https://github.com/mhw77655-hue/Friday/issues/191) — comments: 1; FOUND, NOT EXAMINED individually.
- #74 [Replace fixed development scorecards with evidence of real individual change](https://github.com/mhw77655-hue/Friday/issues/74) — comments: 1; FOUND, NOT EXAMINED individually.
- #2 [Cloud builder stopped: no lane answered, even after waiting](https://github.com/mhw77655-hue/Friday/issues/2) — comments: 1; FOUND, NOT EXAMINED individually.
- #76 [Remove private owner conversation archives from the public repository without losing vision provenance](https://github.com/mhw77655-hue/Friday/issues/76) — comments: 1; FOUND, NOT EXAMINED individually.
- #192 [Research a Continuity-First Task Fabric for Friday ↔ ChatGPT ↔ Claude collaboration](https://github.com/mhw77655-hue/Friday/issues/192) — comments: 0; FOUND, NOT EXAMINED individually.
- #190 [Build Friday's update-without-reinstall evolution runtime](https://github.com/mhw77655-hue/Friday/issues/190) — comments: 0; FOUND, NOT EXAMINED individually.
- #172 [Integrate upstream REA MCP and complete the first Shizuku/Termux capability investigation](https://github.com/mhw77655-hue/Friday/issues/172) — comments: 7; FOUND, NOT EXAMINED individually.
- #168 [Sentinel Phase 2: machine-readable capability inventory and continuity verification](https://github.com/mhw77655-hue/Friday/issues/168) — comments: 4; FOUND, NOT EXAMINED individually.
- #72 [Complete autonomous self-healing: verified promotion, signed delivery and phone rollback](https://github.com/mhw77655-hue/Friday/issues/72) — comments: 10; FOUND, NOT EXAMINED individually.
- #75 [Establish permanent app signing identity before first production update](https://github.com/mhw77655-hue/Friday/issues/75) — comments: 2; FOUND, NOT EXAMINED individually.
- #73 [Build vision-inspired autonomy and a private virtual phone twin for self-testing](https://github.com/mhw77655-hue/Friday/issues/73) — comments: 8; FOUND, NOT EXAMINED individually.
- #77 [Make runtime capability acquisition the default path for Friday's growth](https://github.com/mhw77655-hue/Friday/issues/77) — comments: 1; FOUND, NOT EXAMINED individually.
- #78 [Equip Friday's Android body with the full practical capability surface and guided permissions](https://github.com/mhw77655-hue/Friday/issues/78) — comments: 0; FOUND, NOT EXAMINED individually.

### Closed issues — found, individual bodies/comments not examined
- #487 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/487) — comments: 3; FOUND, NOT EXAMINED individually.
- #484 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/484) — comments: 0; FOUND, NOT EXAMINED individually.
- #474 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/474) — comments: 3; FOUND, NOT EXAMINED individually.
- #469 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/469) — comments: 1; FOUND, NOT EXAMINED individually.
- #444 [Register zero-price OVH Olala as Builder inference resource](https://github.com/mhw77655-hue/Friday/issues/444) — comments: 8; FOUND, NOT EXAMINED individually.
- #462 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/462) — comments: 1; FOUND, NOT EXAMINED individually.
- #457 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/457) — comments: 1; FOUND, NOT EXAMINED individually.
- #451 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/451) — comments: 0; FOUND, NOT EXAMINED individually.
- #24 [Friday automated maintenance: build or test failure](https://github.com/mhw77655-hue/Friday/issues/24) — comments: 772; FOUND, NOT EXAMINED individually.
- #200 [Resolved duplicate CI incident: workflow lint rejected job-level hashFiles](https://github.com/mhw77655-hue/Friday/issues/200) — comments: 0; FOUND, NOT EXAMINED individually.
- #1 [Cloud builder stopped: no lane answered, even after waiting](https://github.com/mhw77655-hue/Friday/issues/1) — comments: 1; FOUND, NOT EXAMINED individually.

### Open pull requests — found; selected PRs audited separately
- #527 [Remove unreachable proprietary ML Kit vision prototype](https://github.com/mhw77655-hue/Friday/pull/527) — comments: 0; FOUND. selected PR; see detailed evidence above/below.
- #526 [security: disable hosted Builder inference under offline-only policy](https://github.com/mhw77655-hue/Friday/pull/526) — comments: 0; FOUND. selected PR; see detailed evidence above/below.
- #525 [fix: wire production memory forget across all local carriers](https://github.com/mhw77655-hue/Friday/pull/525) — comments: 0; FOUND. selected PR; see detailed evidence above/below.
- #524 [security: keep private Friday state out of implicit Android backups](https://github.com/mhw77655-hue/Friday/pull/524) — comments: 0; FOUND. selected PR; see detailed evidence above/below.
- #523 [feat(inference): demand-page direct dense model weights](https://github.com/mhw77655-hue/Friday/pull/523) — comments: 0; FOUND. selected PR; see detailed evidence above/below.
- #502 [fix(shizuku): replace stale UserService before rebinding](https://github.com/mhw77655-hue/Friday/pull/502) — comments: 0; FOUND. NOT EXAMINED individually.
- #277 [feat: add exact-target one-shot approval consumption](https://github.com/mhw77655-hue/Friday/pull/277) — comments: 0; FOUND. NOT EXAMINED individually.
- #276 [ci/test: harden Sentinel, Android, recovery and action evidence](https://github.com/mhw77655-hue/Friday/pull/276) — comments: 0; FOUND. NOT EXAMINED individually.
- #116 [Specify Friday Table: local conductor and zero-bill AI council](https://github.com/mhw77655-hue/Friday/pull/116) — comments: 0; FOUND. NOT EXAMINED individually.
- #115 [Define Objective 1 Builder and direct AI-pool acceptance](https://github.com/mhw77655-hue/Friday/pull/115) — comments: 0; FOUND. NOT EXAMINED individually.

### Closed pull requests — found, individual bodies/comments not examined
- #522 [Use Android speech dialog as primary voice input route](https://github.com/mhw77655-hue/Friday/pull/522) — comments: 0; FOUND, NOT EXAMINED individually.
- #521 [Give voice recognition natural conversational pause tolerance](https://github.com/mhw77655-hue/Friday/pull/521) — comments: 1; FOUND, NOT EXAMINED individually.
- #520 [fix(voice): make Listen test self-explaining and add system dialog fallback](https://github.com/mhw77655-hue/Friday/pull/520) — comments: 0; FOUND, NOT EXAMINED individually.
- #519 [Verify Android system TTS defaults for English and Arabic](https://github.com/mhw77655-hue/Friday/pull/519) — comments: 0; FOUND, NOT EXAMINED individually.
- #518 [Replace voice default with simple Android system speech](https://github.com/mhw77655-hue/Friday/pull/518) — comments: 0; FOUND, NOT EXAMINED individually.
- #517 [feat(voice): prove microphone audio path with Listen trace](https://github.com/mhw77655-hue/Friday/pull/517) — comments: 0; FOUND, NOT EXAMINED individually.
- #516 [fix(voice): restore VAD fallback and correct speech support diagnostics](https://github.com/mhw77655-hue/Friday/pull/516) — comments: 0; FOUND, NOT EXAMINED individually.
- #515 [fix(live-control): accept current Android inference capabilities](https://github.com/mhw77655-hue/Friday/pull/515) — comments: 0; FOUND, NOT EXAMINED individually.
- #514 [fix(live-control): align v5 inspection schema with voice diagnostics](https://github.com/mhw77655-hue/Friday/pull/514) — comments: 0; FOUND, NOT EXAMINED individually.
- #511 [fix(voice): report real en-US and ar-EG on-device support](https://github.com/mhw77655-hue/Friday/pull/511) — comments: 0; FOUND, NOT EXAMINED individually.
- #513 [fix(voice): persist voice-habitat synthesis and playback failures](https://github.com/mhw77655-hue/Friday/pull/513) — comments: 0; FOUND, NOT EXAMINED individually.
- #512 [fix(voice): retain every local STT fallback failure](https://github.com/mhw77655-hue/Friday/pull/512) — comments: 0; FOUND, NOT EXAMINED individually.
- #510 [fix(voice): retry asynchronous Android TTS failures](https://github.com/mhw77655-hue/Friday/pull/510) — comments: 0; FOUND, NOT EXAMINED individually.
- #509 [Fix voice input visibility and isolate system TTS test](https://github.com/mhw77655-hue/Friday/pull/509) — comments: 0; FOUND, NOT EXAMINED individually.
- #508 [feat(vscreen): add scoped display wake lock and idle cleanup](https://github.com/mhw77655-hue/Friday/pull/508) — comments: 0; FOUND, NOT EXAMINED individually.
- #507 [fix(shizuku): replace stale UserService records before rebinding](https://github.com/mhw77655-hue/Friday/pull/507) — comments: 0; FOUND, NOT EXAMINED individually.
- #506 [feat(android): enable Friday accessibility through Shizuku](https://github.com/mhw77655-hue/Friday/pull/506) — comments: 0; FOUND, NOT EXAMINED individually.
- #504 [fix(live-control): preserve legacy v5 snapshot compatibility](https://github.com/mhw77655-hue/Friday/pull/504) — comments: 0; FOUND, NOT EXAMINED individually.
- #503 [fix(live-control): align v5 inspection snapshot contract](https://github.com/mhw77655-hue/Friday/pull/503) — comments: 2; FOUND, NOT EXAMINED individually.
- #497 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/497) — comments: 0; FOUND, NOT EXAMINED individually.
- #500 [build: improve Friday packaging without blocking functional delivery](https://github.com/mhw77655-hue/Friday/pull/500) — comments: 0; FOUND, NOT EXAMINED individually.
- #499 [diag(cognition): sample memory around production turns](https://github.com/mhw77655-hue/Friday/pull/499) — comments: 0; FOUND, NOT EXAMINED individually.
- #498 [fix(diagnostics): make failure-to-source traces trustworthy](https://github.com/mhw77655-hue/Friday/pull/498) — comments: 0; FOUND, NOT EXAMINED individually.
- #478 [build: improve Friday packaging without blocking functional delivery](https://github.com/mhw77655-hue/Friday/pull/478) — comments: 0; FOUND, NOT EXAMINED individually.
- #496 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/496) — comments: 0; FOUND, NOT EXAMINED individually.
- #495 [feat(voice): trace the production STT-to-reply lifecycle](https://github.com/mhw77655-hue/Friday/pull/495) — comments: 0; FOUND, NOT EXAMINED individually.
- #493 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/493) — comments: 0; FOUND, NOT EXAMINED individually.
- #494 [fix(ci): prepare embedded OmniRoute in current-main candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/494) — comments: 0; FOUND, NOT EXAMINED individually.
- #473 [feat(omniroute): embed Node 24 Android runtime foundation](https://github.com/mhw77655-hue/Friday/pull/473) — comments: 1; FOUND, NOT EXAMINED individually.
- #464 [feat(voice): wire production turn lifecycle diagnostics](https://github.com/mhw77655-hue/Friday/pull/464) — comments: 1; FOUND, NOT EXAMINED individually.
- #491 [fix(ci): prepare embedded OmniRoute runtime in candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/491) — comments: 1; FOUND, NOT EXAMINED individually.
- #492 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/492) — comments: 0; FOUND, NOT EXAMINED individually.
- #490 [feat(diagnostics): add bounded cross-process runtime forensic tracing](https://github.com/mhw77655-hue/Friday/pull/490) — comments: 0; FOUND, NOT EXAMINED individually.
- #486 [fix(diagnostics): reconcile imported model inventory counts](https://github.com/mhw77655-hue/Friday/pull/486) — comments: 1; FOUND, NOT EXAMINED individually.
- #485 [fix(models): verify imported GGUF integrity before activation](https://github.com/mhw77655-hue/Friday/pull/485) — comments: 0; FOUND, NOT EXAMINED individually.
- #489 [fix(shizuku): recover orphaned Friday UserService processes](https://github.com/mhw77655-hue/Friday/pull/489) — comments: 0; FOUND, NOT EXAMINED individually.
- #488 [fix(shizuku): contain interrupted shell output reader shutdown](https://github.com/mhw77655-hue/Friday/pull/488) — comments: 0; FOUND, NOT EXAMINED individually.
- #483 [Repair Friday 1.0.1463 forensic defects and reconcile acceptance findings](https://github.com/mhw77655-hue/Friday/pull/483) — comments: 0; FOUND, NOT EXAMINED individually.
- #481 [docs: record verified 1.0.1463 candidate and remaining acceptance gates](https://github.com/mhw77655-hue/Friday/pull/481) — comments: 0; FOUND, NOT EXAMINED individually.
- #480 [Report missing on-device semantic embedding capability](https://github.com/mhw77655-hue/Friday/pull/480) — comments: 0; FOUND, NOT EXAMINED individually.
- #479 [Fix remaining forensic diagnostics defects](https://github.com/mhw77655-hue/Friday/pull/479) — comments: 0; FOUND, NOT EXAMINED individually.
- #477 [docs: record successful post-merge CI verification](https://github.com/mhw77655-hue/Friday/pull/477) — comments: 0; FOUND, NOT EXAMINED individually.
- #476 [Repair forensic audit findings: model diagnostics, process evidence and Live Control lifecycle](https://github.com/mhw77655-hue/Friday/pull/476) — comments: 0; FOUND, NOT EXAMINED individually.
- #475 [fix(builder): preserve failure evidence and mark fallback turns degraded](https://github.com/mhw77655-hue/Friday/pull/475) — comments: 0; FOUND, NOT EXAMINED individually.
- #472 [Embed OmniRoute runtime inside Friday Android APK](https://github.com/mhw77655-hue/Friday/pull/472) — comments: 0; FOUND, NOT EXAMINED individually.
- #471 [test(settings): stabilize first runtime toggle interaction](https://github.com/mhw77655-hue/Friday/pull/471) — comments: 0; FOUND, NOT EXAMINED individually.
- #470 [feat(antigem): ingest redacted diagnostic reports into Builder](https://github.com/mhw77655-hue/Friday/pull/470) — comments: 0; FOUND, NOT EXAMINED individually.
- #463 [fix(builder): recover superseded objective queue wakeups](https://github.com/mhw77655-hue/Friday/pull/463) — comments: 1; FOUND, NOT EXAMINED individually.
- #468 [Replace Builder local/free-tier dependencies with OmniRoute](https://github.com/mhw77655-hue/Friday/pull/468) — comments: 0; FOUND, NOT EXAMINED individually.
- #467 [fix(cognition): repair unadmitted neural turns and resident model selection](https://github.com/mhw77655-hue/Friday/pull/467) — comments: 1; FOUND, NOT EXAMINED individually.
- #466 [fix(memory): keep cognition available when embeddings are offline](https://github.com/mhw77655-hue/Friday/pull/466) — comments: 0; FOUND, NOT EXAMINED individually.
- #461 [fix(builder): expose cloud decomposition work outcomes](https://github.com/mhw77655-hue/Friday/pull/461) — comments: 0; FOUND, NOT EXAMINED individually.
- #460 [fix(inference): propagate resolved model identity across IPC](https://github.com/mhw77655-hue/Friday/pull/460) — comments: 0; FOUND, NOT EXAMINED individually.
- #432 [fix(environment): activate custom profiles from the Environment screen](https://github.com/mhw77655-hue/Friday/pull/432) — comments: 1; FOUND, NOT EXAMINED individually.
- #459 [fix(runtime): align model admission and unblock Builder kicks](https://github.com/mhw77655-hue/Friday/pull/459) — comments: 0; FOUND, NOT EXAMINED individually.
- #458 [fix(ci): align build-only sandbox evidence path](https://github.com/mhw77655-hue/Friday/pull/458) — comments: 0; FOUND, NOT EXAMINED individually.
- #456 [fix(builder): enforce build/lint-only candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/456) — comments: 0; FOUND, NOT EXAMINED individually.
- #455 [docs(plan): correct Dec 11 post-merge delivery checkpoint](https://github.com/mhw77655-hue/Friday/pull/455) — comments: 0; FOUND, NOT EXAMINED individually.
- #453 [Fix resident inference admission and verify offline generation](https://github.com/mhw77655-hue/Friday/pull/453) — comments: 0; FOUND, NOT EXAMINED individually.
- #423 [feat(models): add owner-confirmed pinned resident model provisioning](https://github.com/mhw77655-hue/Friday/pull/423) — comments: 5; FOUND, NOT EXAMINED individually.
- #430 [fix(app): integrate session, settings, conversation, task and video repairs](https://github.com/mhw77655-hue/Friday/pull/430) — comments: 0; FOUND, NOT EXAMINED individually.
- #454 [Expose Builder follow-up execution in live status](https://github.com/mhw77655-hue/Friday/pull/454) — comments: 0; FOUND, NOT EXAMINED individually.
- #452 [Use fresh Shizuku CPU telemetry when app procfs is blocked](https://github.com/mhw77655-hue/Friday/pull/452) — comments: 0; FOUND, NOT EXAMINED individually.
- #450 [Fix Builder cloud worker observability](https://github.com/mhw77655-hue/Friday/pull/450) — comments: 0; FOUND, NOT EXAMINED individually.
- #449 [fix(model): stop reclaiming resident model for reserve-only pressure](https://github.com/mhw77655-hue/Friday/pull/449) — comments: 1; FOUND, NOT EXAMINED individually.
- #448 [fix(builder): route public work to free inference safely](https://github.com/mhw77655-hue/Friday/pull/448) — comments: 0; FOUND, NOT EXAMINED individually.
- #447 [fix(builder): repair free-provider marker delegation](https://github.com/mhw77655-hue/Friday/pull/447) — comments: 0; FOUND, NOT EXAMINED individually.
- #446 [feat(builder): add free OVH Olala inference for public tasks](https://github.com/mhw77655-hue/Friday/pull/446) — comments: 0; FOUND, NOT EXAMINED individually.
- #445 [feat(builder): add free OVH inference and reliable signed candidate path](https://github.com/mhw77655-hue/Friday/pull/445) — comments: 0; FOUND, NOT EXAMINED individually.
- #443 [fix(model): activate resident GGUF catalog assets in the resident tier](https://github.com/mhw77655-hue/Friday/pull/443) — comments: 0; FOUND, NOT EXAMINED individually.
- #442 [docs(plan): synchronize packaged delivery plan with canonical roadmap](https://github.com/mhw77655-hue/Friday/pull/442) — comments: 0; FOUND, NOT EXAMINED individually.
- #441 [docs(plan): integrate Microbrain X and adaptive cognition into December delivery](https://github.com/mhw77655-hue/Friday/pull/441) — comments: 0; FOUND, NOT EXAMINED individually.
- #440 [Fix host CPU and memory telemetry sampling](https://github.com/mhw77655-hue/Friday/pull/440) — comments: 0; FOUND, NOT EXAMINED individually.
- #439 [[skip ci] Build: move full source audit off the release critical path](https://github.com/mhw77655-hue/Friday/pull/439) — comments: 0; FOUND, NOT EXAMINED individually.
- #438 [[skip ci] Build: make phone acceptance the default](https://github.com/mhw77655-hue/Friday/pull/438) — comments: 0; FOUND, NOT EXAMINED individually.
- #437 [[skip ci] Builder: permit local planning without GitHub credentials](https://github.com/mhw77655-hue/Friday/pull/437) — comments: 0; FOUND, NOT EXAMINED individually.
- #436 [perf(ci): avoid reinstalling cached Android SDK components](https://github.com/mhw77655-hue/Friday/pull/436) — comments: 0; FOUND, NOT EXAMINED individually.
- #434 [Remove Kilo and make Builder GitHub-only](https://github.com/mhw77655-hue/Friday/pull/434) — comments: 0; FOUND, NOT EXAMINED individually.
- #431 [Replace chat/session UI with Presence and restore local neural inference](https://github.com/mhw77655-hue/Friday/pull/431) — comments: 0; FOUND, NOT EXAMINED individually.
- #435 [Fix misleading offline model admission failures](https://github.com/mhw77655-hue/Friday/pull/435) — comments: 0; FOUND, NOT EXAMINED individually.
- #433 [fix(builder): use Actions API for fine-grained GitHub tokens](https://github.com/mhw77655-hue/Friday/pull/433) — comments: 0; FOUND, NOT EXAMINED individually.
- #427 [fix(video): remove direction to hidden unfinished Video Experience](https://github.com/mhw77655-hue/Friday/pull/427) — comments: 1; FOUND, NOT EXAMINED individually.
- #429 [test(settings): stabilize keep-alive toggle visibility assertion](https://github.com/mhw77655-hue/Friday/pull/429) — comments: 0; FOUND, NOT EXAMINED individually.
- #428 [fix(sessions): serialize startup loading and session mutations](https://github.com/mhw77655-hue/Friday/pull/428) — comments: 0; FOUND, NOT EXAMINED individually.
- #425 [fix(home): distinguish engine readiness from neural model readiness](https://github.com/mhw77655-hue/Friday/pull/425) — comments: 0; FOUND, NOT EXAMINED individually.
- #426 [fix(conversation): stop calling provider success verified](https://github.com/mhw77655-hue/Friday/pull/426) — comments: 2; FOUND, NOT EXAMINED individually.
- #424 [fix(github): clarify Builder token permission verification](https://github.com/mhw77655-hue/Friday/pull/424) — comments: 0; FOUND, NOT EXAMINED individually.
- #422 [fix(model): preserve parsed working-set admission on streamed turns](https://github.com/mhw77655-hue/Friday/pull/422) — comments: 0; FOUND, NOT EXAMINED individually.
- #420 [fix(nae): preserve measured CPU and thermal provenance](https://github.com/mhw77655-hue/Friday/pull/420) — comments: 0; FOUND, NOT EXAMINED individually.
- #419 [docs(plan): finalize Sessions and Settings acceptance evidence](https://github.com/mhw77655-hue/Friday/pull/419) — comments: 0; FOUND, NOT EXAMINED individually.
- #418 [docs(plan): record Sessions acceptance and current release gate](https://github.com/mhw77655-hue/Friday/pull/418) — comments: 1; FOUND, NOT EXAMINED individually.
- #417 [test(settings): isolate Keep Friday alive toggle persistence failure](https://github.com/mhw77655-hue/Friday/pull/417) — comments: 0; FOUND, NOT EXAMINED individually.
- #416 [test(sessions): add direct screen persistence acceptance](https://github.com/mhw77655-hue/Friday/pull/416) — comments: 2; FOUND, NOT EXAMINED individually.
- #415 [test(settings): cover GitHub repository read-access verification](https://github.com/mhw77655-hue/Friday/pull/415) — comments: 0; FOUND, NOT EXAMINED individually.
- #414 [fix(model): make the complete Model Manager page scrollable](https://github.com/mhw77655-hue/Friday/pull/414) — comments: 0; FOUND, NOT EXAMINED individually.
- #413 [test(settings): verify GitHub credential entry and encrypted persistence](https://github.com/mhw77655-hue/Friday/pull/413) — comments: 0; FOUND, NOT EXAMINED individually.
- #411 [test: add Home navigation and BUILD/REPAIR acceptance coverage](https://github.com/mhw77655-hue/Friday/pull/411) — comments: 0; FOUND, NOT EXAMINED individually.
- #412 [test: align CI contract tests with ref-scoped concurrency](https://github.com/mhw77655-hue/Friday/pull/412) — comments: 0; FOUND, NOT EXAMINED individually.
- #410 [refactor: move response style control into Individual](https://github.com/mhw77655-hue/Friday/pull/410) — comments: 2; FOUND, NOT EXAMINED individually.
- #409 [fix: preflight GGUF chat template compatibility](https://github.com/mhw77655-hue/Friday/pull/409) — comments: 4; FOUND, NOT EXAMINED individually.

### Releases — found, old asset contents/signatures not examined
- `friday-v1.0.1178` — Friday 1.0.1178; published 2026-12-07T01:17:57Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1095` — Friday 1.0.1095; published 2026-12-06T17:37:10Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1094` — Friday 1.0.1094; published 2026-12-06T17:16:48Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1092` — Friday 1.0.1092; published 2026-12-06T15:48:53Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1073` — Friday 1.0.1073; published 2026-12-06T13:06:54Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1071` — Friday 1.0.1071; published 2026-12-06T11:37:17Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1068` — Friday 1.0.1068; published 2026-12-06T04:53:22Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1065` — Friday 1.0.1065; published 2026-12-06T01:25:21Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1043` — Friday 1.0.1043; published 2026-12-04T03:09:55Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1042` — Friday 1.0.1042; published 2026-12-04T01:21:05Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.981` — Friday 1.0.981; published 2026-12-03T06:49:56Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.971` — Friday 1.0.971; published 2026-12-03T06:02:26Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.969` — Friday 1.0.969; published 2026-12-03T05:36:04Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.967` — Friday 1.0.967; published 2026-12-03T05:07:14Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.963` — Friday 1.0.963; published 2026-12-03T04:30:37Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.959` — Friday 1.0.959; published 2026-12-03T03:56:58Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.955` — Friday 1.0.955; published 2026-12-03T03:03:42Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.952` — Friday 1.0.952; published 2026-12-03T01:22:47Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1041` — Friday 1.0.1041; published 2026-12-03T23:14:25Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1039` — Friday 1.0.1039; published 2026-12-03T22:45:52Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1038` — Friday 1.0.1038; published 2026-12-03T16:54:31Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1034` — Friday 1.0.1034; published 2026-12-03T15:07:18Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.1000` — Friday 1.0.1000; published 2026-12-03T07:48:05Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.951` — Friday 1.0.951; published 2026-12-02T21:51:08Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.949` — Friday 1.0.949; published 2026-12-02T21:01:41Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.943` — Friday 1.0.943; published 2026-12-02T20:25:02Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.940` — Friday 1.0.940; published 2026-12-02T13:39:03Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.939` — Friday 1.0.939; published 2026-12-02T04:18:28Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.933` — Friday 1.0.933; published 2026-12-02T02:55:14Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.919` — Friday 1.0.919; published 2026-12-02T02:18:01Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.907` — Friday 1.0.907; published 2026-12-01T22:26:24Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.904` — Friday 1.0.904; published 2026-12-01T20:25:51Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.903` — Friday 1.0.903; published 2026-12-01T19:27:12Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.901` — Friday 1.0.901; published 2026-12-01T18:42:33Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.898` — Friday 1.0.898; published 2026-12-01T15:49:35Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.897` — Friday 1.0.897; published 2026-12-01T14:49:18Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.896` — Friday 1.0.896; published 2026-12-01T13:47:00Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.895` — Friday 1.0.895; published 2026-12-01T12:47:03Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.894` — Friday 1.0.894; published 2026-12-01T05:11:44Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.893` — Friday 1.0.893; published 2026-12-01T04:22:57Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.892` — Friday 1.0.892; published 2026-12-01T02:56:52Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.891` — Friday 1.0.891; published 2026-12-01T02:34:25Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.889` — Friday 1.0.889; published 2026-12-01T00:35:18Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.885` — Friday 1.0.885; published 2026-11-30T22:37:42Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.884` — Friday 1.0.884; published 2026-11-30T20:29:37Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.883` — Friday 1.0.883; published 2026-11-30T19:29:57Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.882` — Friday 1.0.882; published 2026-11-30T16:33:21Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.881` — Friday 1.0.881; published 2026-11-30T13:12:57Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.880` — Friday 1.0.880; published 2026-11-29T15:35:21Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.877` — Friday 1.0.877; published 2026-11-29T13:43:01Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.876` — Friday 1.0.876; published 2026-11-29T12:58:56Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.875` — Friday 1.0.875; published 2026-11-29T11:57:45Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.873` — Friday 1.0.873; published 2026-11-29T11:22:07Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.869` — Friday 1.0.869; published 2026-11-29T03:04:18Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.867` — Friday 1.0.867; published 2026-11-29T02:33:58Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.828` — Friday 1.0.828; published 2026-11-28T21:39:42Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.747` — Friday 1.0.747; published 2026-11-28T18:16:01Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.657` — Friday 1.0.657; published 2026-11-28T13:49:12Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.653` — Friday 1.0.653; published 2026-11-28T08:01:41Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.639` — Friday 1.0.639; published 2026-11-28T07:02:26Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.631` — Friday 1.0.631; published 2026-11-28T01:59:45Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.611` — Friday 1.0.611; published 2026-11-28T00:54:06Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.610` — Friday 1.0.610; published 2026-11-27T21:13:29Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.609` — Friday 1.0.609; published 2026-11-27T21:01:25Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.601` — Friday 1.0.601; published 2026-11-27T18:24:48Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.588` — Friday 1.0.588; published 2026-11-27T17:31:32Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.583` — Friday 1.0.583; published 2026-11-27T16:24:28Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.577` — Friday 1.0.577; published 2026-11-27T13:02:59Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.571` — Friday 1.0.571; published 2026-11-27T12:34:42Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.569` — Friday 1.0.569; published 2026-11-26T23:27:06Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.568` — Friday 1.0.568; published 2026-11-26T23:05:47Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.567` — Friday 1.0.567; published 2026-11-26T17:59:41Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.548` — Friday 1.0.548; published 2026-11-26T07:17:18Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.547` — Friday 1.0.547; published 2026-11-26T05:23:59Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.543` — Friday 1.0.543; published 2026-11-25T23:58:00Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.539` — Friday 1.0.539; published 2026-11-25T08:20:01Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.538` — Friday 1.0.538; published 2026-11-25T07:49:34Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.528` — Friday 1.0.528; published 2026-11-24T14:55:51Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.522` — Friday 1.0.522; published 2026-11-24T13:30:05Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.521` — Friday 1.0.521; published 2026-11-24T13:13:52Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.520` — Friday 1.0.520; published 2026-11-24T00:13:56Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.512` — Friday 1.0.512; published 2026-11-23T23:08:57Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.510` — Friday 1.0.510; published 2026-11-23T18:27:20Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.509` — Friday 1.0.509; published 2026-11-23T17:06:56Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.508` — Friday 1.0.508; published 2026-11-23T16:39:15Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.506` — Friday 1.0.506; published 2026-11-23T14:55:11Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.492` — Friday 1.0.492; published 2026-11-22T14:35:26Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.491` — Friday 1.0.491; published 2026-11-22T07:15:21Z; assets 3; FOUND, older asset contents not examined.
- `friday-v1.0.477` — Friday 1.0.477; published 2026-11-22T06:12:31Z; assets 3; FOUND, older asset contents not examined.


## Complete branch and pull-request metadata inventory — 2026-12-19

### Branches (527; all pages 1–6 returned)
Every branch name is found. Individual branch tips were not all checked out or diffed; only selected active branches are examined in detail.
- `audit/approval-gate-shell-risk-precedence` — tip `0221db719cc0e5bdd24634ffa4bc94ff3e6a1451`; protected=false; FOUND, tip not individually examined.
- `audit/bind-execution-to-approval-permits` — tip `b18624994a9c8acf1a7b791183b1fe5eb7e98388`; protected=false; FOUND, tip not individually examined.
- `audit/bring-friday-to-life` — tip `cc2f80f0a7b8dc4256c57ebecb36c101afe0e094`; protected=false; FOUND, tip not individually examined.
- `audit/ci-honest-red-compile` — tip `d19b74e141b19ae8642381fbe4fad5e4273e06cd`; protected=false; FOUND, tip not individually examined.
- `audit/ci-honest-red-test` — tip `01c9cceb2ca682b901fc6cd3afcba48c28eb152a`; protected=false; FOUND, tip not individually examined.
- `audit/cloud-pool-rotate-after-total-failure` — tip `930218efda442d6b8c2210cf7297c9bc4952a7bc`; protected=false; FOUND, tip not individually examined.
- `audit/continuity-threshold` — tip `36ae9b657c82afda4d8fcc028777767a66c9fa99`; protected=false; FOUND, tip not individually examined.
- `audit/device-reporter-export` — tip `1c0f7b933c60394c4edc5dda30c0931e989cde9a`; protected=false; FOUND, tip not individually examined.
- `audit/environment-policy-activation-integrity` — tip `8fc3638e6828974267ff7098589921fcd928bd88`; protected=false; FOUND, tip not individually examined.
- `audit/fix-android-lint-correctness-errors` — tip `986e5bcc886f38dde8097a0b9578dda356ff1741`; protected=false; FOUND, tip not individually examined.
- `audit/fix-cloud-provider-false-fallback` — tip `3f499d116a9061f98db822469595ab45a9b4c69c`; protected=false; FOUND, tip not individually examined.
- `audit/foundation-audit-jules-13117307978636447482` — tip `6553994f390fcab0f4d9eecb21e85b59496fcca8`; protected=false; FOUND, tip not individually examined.
- `audit/friday-developmental-seed` — tip `8fbe08763b1d15c6b1c4674f658cfc21ad96ecc8`; protected=false; FOUND, tip not individually examined.
- `audit/friday-device-report-repair` — tip `d24f7ff2409cb9ca4cee5f0be9340218e10e9399`; protected=false; FOUND, tip not individually examined.
- `audit/friday-embodiment-reporter` — tip `7fe72d22356da8e3626918877953c239cb88e043`; protected=false; FOUND, tip not individually examined.
- `audit/friday-evidence-validation` — tip `31287e31d3b408027b896d883247eaaf54cbc301`; protected=false; FOUND, tip not individually examined.
- `audit/friday-evidence-validation-2` — tip `31287e31d3b408027b896d883247eaaf54cbc301`; protected=false; FOUND, tip not individually examined.
- `audit/friday-fidelity-audit` — tip `fbcb28ec135775a6da10d8a4ec366fe85392dde2`; protected=false; FOUND, tip not individually examined.
- `audit/friday-independent-life-core` — tip `a07186b3e4afbdd2c07074bb3fc2fec217e9abb3`; protected=false; FOUND, tip not individually examined.
- `audit/friday-independent-life-core-clean` — tip `fdcdb44a32db0b98bdac030ff38a884a19a4b07b`; protected=false; FOUND, tip not individually examined.
- `audit/friday-offline-runtime` — tip `ee3b08a627e1899d4d834a04ee9d6f2956e7445b`; protected=false; FOUND, tip not individually examined.
- `audit/friday-reconstruction` — tip `51a985a95decbc3d912c2cee2e534bf68e25259a`; protected=false; FOUND, tip not individually examined.
- `audit/friday-self-evolution-device-bridge` — tip `954081f98f5cfeda82eb7a88a8b62f7bc5d7230c`; protected=false; FOUND, tip not individually examined.
- `audit/friday-source-rebuild` — tip `f7a49a6a30b94cf797ed5ea5d25c919b15dd5ccd`; protected=false; FOUND, tip not individually examined.
- `audit/friday-trusted-publisher-dispatch-20261118` — tip `74183216b264a2991a629fd0f7eac916f0bd9dbc`; protected=false; FOUND, tip not individually examined.
- `audit/friday-unification` — tip `06c72522e085fdd5bf8e4a71e107e41b93edea94`; protected=false; FOUND, tip not individually examined.
- `audit/friday-video-jepa` — tip `e7d2f5024f0bfb57f411d0f5d0f8ef6e228bf05d`; protected=false; FOUND, tip not individually examined.
- `audit/full-app-android-lint-gate` — tip `e719cd5405f06c448702f94eb52697a18efb5d49`; protected=false; FOUND, tip not individually examined.
- `audit/ls-ollama-down-red` — tip `d5d6768185c960b6c7860b34cafedfe76286e616`; protected=false; FOUND, tip not individually examined.
- `audit/ls-wake-order-jules1-15815667853899805852` — tip `6be254ddf61b3d128096984d177a34ca98dceacd`; protected=false; FOUND, tip not individually examined.
- `audit/ls-wake-order-red` — tip `ca34ae7b4a1367a1adbc82994189765a0661d5b0`; protected=false; FOUND, tip not individually examined.
- `audit/nano-liquid-symbiote-and-english-models` — tip `1a1ea483461352236223e7a4008d8604deee662d`; protected=false; FOUND, tip not individually examined.
- `audit/one-3-to-6` — tip `f937b182678ab40e3e8267a3df39d3149f9157f4`; protected=false; FOUND, tip not individually examined.
- `audit/preserve-failed-update-health-evidence` — tip `e177f5ff874fbe9b7101c105236bbcc837254b6c`; protected=false; FOUND, tip not individually examined.
- `audit/proposal-publisher-actions-write-20261118` — tip `3d8744e40025f78ab398174fd54268494b694fa8`; protected=false; FOUND, tip not individually examined.
- `audit/proposal-publisher-permissions-20261118` — tip `e06f0a9a52ef2dd8869fddf68a052151299539b7`; protected=false; FOUND, tip not individually examined.
- `audit/restore-build-workflow-and-emulator-20261118` — tip `56480df70c53420c38b453ecbef6efd5d1e2a4c7`; protected=false; FOUND, tip not individually examined.
- `audit/route-only-healthy-organisms` — tip `af47f76f7147f6d62903798375d094c737f231da`; protected=false; FOUND, tip not individually examined.
- `audit/screen-capture-false-success` — tip `814f1b0d0646de7dda2e73fc1c2223e3877a5c42`; protected=false; FOUND, tip not individually examined.
- `audit/settings-credential-feedback` — tip `9a298b0b12995560ad750e41288f404492dbfc8a`; protected=false; FOUND, tip not individually examined.
- `audit/task-write-path-confinement` — tip `b05bb90f1eeb1473cb2a5cd0ac9448cf0508224e`; protected=false; FOUND, tip not individually examined.
- `audit/task-write-path-confinement-v2` — tip `5e5cf2ec191b834ea2bbf19f40e83d11ac1c1c9a`; protected=false; FOUND, tip not individually examined.
- `audit/thursday-release-candidate` — tip `694270ba7541fd9e5ab6782ad787514d6b70a0e9`; protected=false; FOUND, tip not individually examined.
- `audit/tts-readiness-jules-764305631079345897` — tip `b40f7d768ed14ca5b6105296cde0b15bcbfbb8fe`; protected=false; FOUND, tip not individually examined.
- `audit/video-experience-jepa-reflex` — tip `3b82ca99a7ae3379f1502331cfd88c5aaef046c1`; protected=false; FOUND, tip not individually examined.
- `audit/virtual-phone-system-readiness-20261118` — tip `f929dd6e812546d3b5ae5db796c9c20b9fa21906`; protected=false; FOUND, tip not individually examined.
- `audit/vision-alignment-first-deliverable` — tip `6f00a43cfa286d8e9c452344ba31fd9b1b50f373`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261218-full` — tip `994fbe9f23ad1524c99f84c7e18aa1de3ad13c82`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261218-v2` — tip `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261218-v3` — tip `5002b54e85b232cc3bcd08199dac0a2fe02afa99`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261218-v4` — tip `1dc64d9e8b7dba8b1349ee54dfec69718006fbe7`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261218` — tip `104a03b8385d62223b666358d3668decae9e169d`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261219-complete` — tip `12190552bed2d7ddd3c08e4861e426a5104b478c`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-100x-20261219` — tip `91fe82a3df740a501a601c0df61a31717dc855be`; protected=false; FOUND, tip not individually examined.
- `audit/whole-project-root-cause-plan-20261118` — tip `5455268e68680de32dc7b4d6f17bfccbd2cd9401`; protected=false; FOUND, tip not individually examined.
- `audit/wire-model-recovery-controller` — tip `c751ae0a797bddf62f4df7917999153a1af5717c`; protected=false; FOUND, tip not individually examined.
- `build/autonomous-development-on-connect` — tip `dbdf703bd4bb6e69e7a49deb53bff923f56a2642`; protected=false; FOUND, tip not individually examined.
- `build/bring-friday-to-life` — tip `67ecaf18d9548482251dbbf5ea69ade00f6cf54d`; protected=false; FOUND, tip not individually examined.
- `build/friday-offline-runtime` — tip `c8b6f187e92f7a34f9d15b38779cebe1b28ac942`; protected=false; FOUND, tip not individually examined.
- `build/friday-offline-runtime-clean` — tip `844fe803540032b72ea100c879f1d8f6a60c786a`; protected=false; FOUND, tip not individually examined.
- `build/make-source-audit-opt-in` — tip `601d178883a7d82f8390f278c0847b3ebd52660f`; protected=false; FOUND, tip not individually examined.
- `build/model-free-outcome-learning` — tip `0970f406114e087f3e4d92628656fd9feb6f9d99`; protected=false; FOUND, tip not individually examined.
- `build/nano-liquid-symbiote-and-english-models` — tip `8c41b1718328d589ba51a1cc0f3cb85fb6020313`; protected=false; FOUND, tip not individually examined.
- `build/phone-only-acceptance-default` — tip `bf1b8e7a3742a77991a383810ed5ca5e2f482fe9`; protected=false; FOUND, tip not individually examined.
- `build/require-real-self-repair-verification` — tip `aea5d9e1738aff3fb3a96eaddcf2291a4f30415f`; protected=false; FOUND, tip not individually examined.
- `builder/remote-status-and-kick` — tip `2bde3d372cf794705bbbe4b74a48d2eb0940a287`; protected=false; FOUND, tip not individually examined.
- `builder/remote-status-and-kick-v2` — tip `2bde3d372cf794705bbbe4b74a48d2eb0940a287`; protected=false; FOUND, tip not individually examined.
- `builder/wake-objective-executor-on-consent` — tip `45a72b768a743b212e4bc89a722cb54f1afb1c01`; protected=false; FOUND, tip not individually examined.
- `clarify-friday-owned-autonomous-development` — tip `d4d4a23edfc908dbec0c71d1584e3ec9568b670e`; protected=false; FOUND, tip not individually examined.
- `cloud/device-intelligence-accelerator` — tip `0633db5ea92494b374f975b77dc299154e70d3d4`; protected=false; FOUND, tip not individually examined.
- `cloud/device-intelligence-telemetry` — tip `4ddd8a761ed63581413ddd8c41bf024dd1336402`; protected=false; FOUND, tip not individually examined.
- `cloud/device-intelligence-workflow-fix` — tip `937a3727643c9418580f77421fbfdcbdf812f70f`; protected=false; FOUND, tip not individually examined.
- `codex/read-only-engineering-observability` — tip `a721a6cafc2e5f9b73ac7b76c7515570961fea52`; protected=false; FOUND, tip not individually examined.
- `codex/recovery-state-publication-order` — tip `67f9e4165fad6e43905640f3d54912048b9ef41b`; protected=false; FOUND, tip not individually examined.
- `codex/runtime-service-inventory` — tip `4052c4b19b0e515e543da97d0717368cb0e4fe9e`; protected=false; FOUND, tip not individually examined.
- `delivery/builder-runtime-readiness-integration` — tip `16855ccc93ff1ba38442d53c99e418bf1d32e5e3`; protected=false; FOUND, tip not individually examined.
- `design/friday-living-interface` — tip `dcb9f64f43acd7b7685b945869e2f95f337d037e`; protected=false; FOUND, tip not individually examined.
- `diag/cognitive-turn-memory-sampling` — tip `09d6a832080d13ff282fe99034b9c6532ce125ac`; protected=false; FOUND, tip not individually examined.
- `diagnostics/expose-live-voice-readiness` — tip `7a108e48998aac466217099597f97639cf399100`; protected=false; FOUND, tip not individually examined.
- `diagnostics/expose-live-voice-readiness-mainline` — tip `634eae88e35696fae8b06658c6a527da8896cb63`; protected=false; FOUND, tip not individually examined.
- `docs/december-cognition-roadmap` — tip `56f2d10a91d4ce163e3ef2035cd1e61bbb74e935`; protected=false; FOUND, tip not individually examined.
- `docs/finalize-settings-diagnostic-and-release-gate-2026-12-09` — tip `5e1ec6b1c7d6b497678b018573ac0966be3bc553`; protected=false; FOUND, tip not individually examined.
- `docs/fix-github-publisher-permission-blocker` — tip `5640fabe08fa340788e998d4868787c29a8910bc`; protected=false; FOUND, tip not individually examined.
- `docs/merge-year-end-outcome-and-major-update-learning` — tip `8cab48db4aaba214d090dcba4007ad8d91eb1510`; protected=false; FOUND, tip not individually examined.
- `docs/plan-post-merge-correction-20261211` — tip `ebdfb48354aafcc0d546c99d8b5d87ebc6791588`; protected=false; FOUND, tip not individually examined.
- `docs/rea-tool-identity-and-integration` — tip `f96622e9de9ddf43f1644a41dc27067a2fc3fe92`; protected=false; FOUND, tip not individually examined.
- `docs/record-nae-merge-and-reflection-gate` — tip `76a47b0dd6de339192833b0fe270e442d355f243`; protected=false; FOUND, tip not individually examined.
- `docs/record-post-merge-ci-49202450410` — tip `e948ca774c559fb784ab0a25060a9dc21da8eb14`; protected=false; FOUND, tip not individually examined.
- `docs/sessions-acceptance-and-release-gate-2026-12-09` — tip `478c47bc3db7b097775c1f9ff6a0311ba1672c5a`; protected=false; FOUND, tip not individually examined.
- `docs/sync-packaged-delivery-plan` — tip `c59b353124cb7d9aee85c839f38f38f4324a3114`; protected=false; FOUND, tip not individually examined.
- `docs/verified-1463-candidate-and-open-acceptance` — tip `8afe1e34707c5b10a0dc96da49ebcde7dbae4244`; protected=false; FOUND, tip not individually examined.
- `docs/2026-12-09-handset-evidence-reconciliation` — tip `9ab7c2267523e6dfe2fc6e8fb9a88c2bd3c6a946`; protected=false; FOUND, tip not individually examined.
- `end-year-human-individual-2027-aligned` — tip `96aa9252b63a5f0837b4f5e969ca80381511f440`; protected=false; FOUND, tip not individually examined.
- `engineering/2026-12-01-evidence-handoff` — tip `f7fea2c3585a34fac90fbc1c95efbef6e4155924`; protected=false; FOUND, tip not individually examined.
- `evolution/wire-continuity-law-into-persona` — tip `4a5caa38f081c9ecfe1b289957112a361bd0f606`; protected=false; FOUND, tip not individually examined.
- `execution/master-file-architecture-2026-12-02` — tip `f14c7b5e4950d5b3bbf5eb2b02c6fca818622bc5`; protected=false; FOUND, tip not individually examined.
- `feat/active-diagnostic-experiment-selection` — tip `4e87f6b3349ed5ad00d226f9f897186485495e26`; protected=false; FOUND, tip not individually examined.
- `feat/adaptive-fabric-benchmark-harness` — tip `12ef5897ade6f0d9fd35f7f7d1b75c76def843fa`; protected=false; FOUND, tip not individually examined.
- `feat/agent-task-channel-terminology` — tip `4d4037a89337433b7fb72af20dbe2dd9219544f0`; protected=false; FOUND, tip not individually examined.
- `feat/ai-council-connectors-memory-20261118` — tip `b160b03a0f7a8a42f56798e28d3a70a0f1d84c3b`; protected=false; FOUND, tip not individually examined.
- `feat/android-ai-provider-fabric-20261118` — tip `a84cfa81c5d4456143faf3f79d461569262f6799`; protected=false; FOUND, tip not individually examined.
- `feat/android-capability-provider-registration-20261118` — tip `25615feb3e3e128d5dac7149800457f605889975`; protected=false; FOUND, tip not individually examined.
- `feat/android-capability-provider-registration-clean-20261118` — tip `285a806af0a3761080f0a4ac6c8e4295321b9a31`; protected=false; FOUND, tip not individually examined.
- `feat/android-capability-provider-registration-v2-20261118` — tip `0e8e0b591829fed647ea7f3a7c79db4507deef57`; protected=false; FOUND, tip not individually examined.
- `feat/antigem-report-builder-ingestion` — tip `d05dad4de77a7ea6fbb3301d354b4d871b623cdd`; protected=false; FOUND, tip not individually examined.
- `feat/automatic-crash-to-github-repair-20261118` — tip `f00716c5d43ce37a7a40fa54a1c67057c28cc734`; protected=false; FOUND, tip not individually examined.
- `feat/automatic-signed-candidate-after-main-ci` — tip `395e7b6fcb162c54460da11192684c728995bfea`; protected=false; FOUND, tip not individually examined.
- `feat/autonomous-chatgpt-task-recovery` — tip `8ef7da97f722939a089bb7058b459fce2bd40d81`; protected=false; FOUND, tip not individually examined.
- `feat/background-device-intelligence` — tip `32dc063bcbe44953c8816ba26bcc0f9000bc229c`; protected=false; FOUND, tip not individually examined.
- `feat/builder-autonomous-repair-loop-20261118` — tip `04a96ddddd502ca0f8cdd5a9ead52ff823a03f1a`; protected=false; FOUND, tip not individually examined.
- `feat/builder-free-ovh-olala` — tip `a7e754dacc9b1dad48ba17bd0ec167691208e2b6`; protected=false; FOUND, tip not individually examined.
- `feat/builder-local-model-fallback-20261118` — tip `e952b49c4c9ba4b7a65743e3e1eeff266e2dba92`; protected=false; FOUND, tip not individually examined.
- `feat/builder-profile-aware-instrumented-sandbox` — tip `91ff16f09537df4be68bf3f515f22ddf6c13bd83`; protected=false; FOUND, tip not individually examined.
- `feat/candidate-sandbox-instrumented-contract` — tip `e7d9914b3ea3c7be7207b000185f25d91fb8837c`; protected=false; FOUND, tip not individually examined.
- `feat/canta-exact-approval-binding-20261129` — tip `b51784286b41cdb4eb41ef69fda2768fa204bbe7`; protected=false; FOUND, tip not individually examined.
- `feat/capability-execution-evidence-20261118` — tip `54a398c6493b97b063087e19cb41848fe271c0b4`; protected=false; FOUND, tip not individually examined.
- `feat/capability-execution-evidence-clean-20261118` — tip `55c6b96432d8515230add5bd499621834512f2a8`; protected=false; FOUND, tip not individually examined.
- `feat/capability-learning-foundation-20261118` — tip `4a803d59a81afedab5f26d57581f5d48555c3705`; protected=false; FOUND, tip not individually examined.
- `feat/chatgpt-main-turn-provider` — tip `793badf77355e96727da0ce8570dbe32b7aad464`; protected=false; FOUND, tip not individually examined.
- `feat/closed-loop-rea-builder-repair` — tip `5d73d4a31e9a280fa0ad7fc73a27dd005dca972f`; protected=false; FOUND, tip not individually examined.
- `feat/device-reporter-export` — tip `1aec50652d9936d2cde0b2d192ab21d51ba4cdff`; protected=false; FOUND, tip not individually examined.
- `feat/direct-friday-inspection-tunnel-20261129` — tip `d793a5aed7059fd046e6e6c35675bc64436de8b6`; protected=false; FOUND, tip not individually examined.
- `feat/direct-tunnel-mainline-20261129` — tip `b52bc58b7e358d21aae942030c3de0f1ffeafa98`; protected=false; FOUND, tip not individually examined.
- `feat/direct-tunnel-task-inbox-20261129` — tip `26537865b099152fcec59f2240ac5ccc1aec2bcb`; protected=false; FOUND, tip not individually examined.
- `feat/edge0-android-host-compatibility-gate` — tip `dddf3cb2ebff547ef07019b8df8fe9e12b957caa`; protected=false; FOUND, tip not individually examined.
- `feat/edge0-model-asset-catalog-adapter` — tip `285a6bb916881a5a52a71a0e8522b3728b7ecbba`; protected=false; FOUND, tip not individually examined.
- `feat/event-driven-development-inbox-20261118` — tip `a627fcc7fee6ecb2161b46eeffc1396299503a70`; protected=false; FOUND, tip not individually examined.
- `feat/exact-target-one-shot-approval-current-main` — tip `411db6c92be0b740ee51666748560376a7d272da`; protected=false; FOUND, tip not individually examined.
- `feat/friday-agent-relay-app-integration` — tip `4818ac99f92cb87a2c578e02681105a47db8e054`; protected=false; FOUND, tip not individually examined.
- `feat/friday-bounded-task-ingress-20261129` — tip `17af146014205e8230e0372e935f52bcf67adfb9`; protected=false; FOUND, tip not individually examined.
- `feat/friday-capability-discovery-mcp-20261129` — tip `471fd5562a3e8178ee52a4d18217159176ae0880`; protected=false; FOUND, tip not individually examined.
- `feat/friday-chatgpt-observability` — tip `d4e1412e1d519d71f4370b1e0f8883b6e150f1ae`; protected=false; FOUND, tip not individually examined.
- `feat/friday-cloud-conversation-provider` — tip `50d11a09f68c043d926a918df13f4d2c20f89569`; protected=false; FOUND, tip not individually examined.
- `feat/friday-cloud-conversation-verified` — tip `cb4015468c817f3d9ed33757b905f08a2fe2b32b`; protected=false; FOUND, tip not individually examined.
- `feat/friday-engineering-command-plane` — tip `91b7490c0ca6e7233d358c5f8950c9d967b99457`; protected=false; FOUND, tip not individually examined.
- `feat/friday-engineering-command-plane-final` — tip `94ad6dba261eb4b9151327ad4b891164717f88c2`; protected=false; FOUND, tip not individually examined.
- `feat/friday-engineering-control-plane-v1` — tip `c710f9ea7705bc491d4d16561145bd08ec533e63`; protected=false; FOUND, tip not individually examined.
- `feat/friday-evidence-guided-capability-selection` — tip `42cf7c9febfa0481e763755fc88b273c2c4f70a9`; protected=false; FOUND, tip not individually examined.
- `feat/friday-github-task-relay` — tip `130c2ba482982529521d0c331915d341a03b5109`; protected=false; FOUND, tip not individually examined.
- `feat/friday-legacy-command-transport` — tip `9fc18bcb7d7d5bb470cbe8123488e90d1f994055`; protected=false; FOUND, tip not individually examined.
- `feat/friday-legacy-command-transport-final` — tip `9fc18bcb7d7d5bb470cbe8123488e90d1f994055`; protected=false; FOUND, tip not individually examined.
- `feat/friday-live-control-bridge-v2` — tip `e75bf981e216d1de1edc7d2cf791f47f5e59079e`; protected=false; FOUND, tip not individually examined.
- `feat/friday-live-control-direct-mcp` — tip `1806b3bd4238a5bfc9f9952aeae9db39b1b05f01`; protected=false; FOUND, tip not individually examined.
- `feat/friday-lived-state-development-bridge` — tip `31287e31d3b408027b896d883247eaaf54cbc301`; protected=false; FOUND, tip not individually examined.
- `feat/friday-living-memory-experience` — tip `bee8435e7b2aacdc41ca3f5177de631efe019fa6`; protected=false; FOUND, tip not individually examined.
- `feat/friday-native-omniroute-management` — tip `2d502b3bd4fb5bcf182f359a5db5dd828f352f56`; protected=false; FOUND, tip not individually examined.
- `feat/friday-sentinel-continuous-reliability-audit` — tip `1bca6a7b080294b6a6012a5771c0c3177b18d87c`; protected=false; FOUND, tip not individually examined.
- `feat/github-task-relay-integrated` — tip `a317912e1867e67e6c9d84854d89058b333bbcde`; protected=false; FOUND, tip not individually examined.
- `feat/glass-settings-chatgpt-connection` — tip `61e0a8c4cd23c62443326ad248a4e9e027843252`; protected=false; FOUND, tip not individually examined.
- `feat/hybrid-amoled-presence` — tip `d8c351bf2356227c7601b06b3c32a451d9d858ad`; protected=false; FOUND, tip not individually examined.
- `feat/individual-continuity-20261118` — tip `0893b3d684c77713b5e3f51a72d990c638997a73`; protected=false; FOUND, tip not individually examined.
- `feat/inference-runtime-diagnostics` — tip `95edcc953db040e9e328e20c16a9aba430e3e5ca`; protected=false; FOUND, tip not individually examined.
- `feat/live-control-android-replacement` — tip `8f28b756c2d1c320a9c5f8e4da63632ce687bca3`; protected=false; FOUND, tip not individually examined.
- `feat/live-control-end-to-end-cleanup` — tip `ff83da9e9d65cb7489f295dcfe1af0c9ed700ab9`; protected=false; FOUND, tip not individually examined.
- `feat/live-inspection-inference-runtime` — tip `c377d1be325fad1bd705578c8cdbe4c834698ee6`; protected=false; FOUND, tip not individually examined.
- `feat/main-thread-liveness-watchdog` — tip `dafadf16b1508ebabfd69f22655d51fe935952bc`; protected=false; FOUND, tip not individually examined.
- `feat/model-free-phone-skill-resolution` — tip `b2e69fb0165935b7f359a3f45aaf0ab0b5fb1f76`; protected=false; FOUND, tip not individually examined.
- `feat/model-free-self-study-goals` — tip `18c6146cd14813675f739cbb77596aa9452a18f0`; protected=false; FOUND, tip not individually examined.
- `feat/model-memory-preflight` — tip `6fa712a4b01ba24bf76201d6a0cb41d82564d277`; protected=false; FOUND, tip not individually examined.
- `feat/native-point-embeddings` — tip `3630622f1f8b707dd1a8286933eb80df08f9e660`; protected=false; FOUND, tip not individually examined.
- `feat/native-point-embeddings-current-main` — tip `9d1ae70c80a2c0d4ede30f029e3ed39f1e0551bd`; protected=false; FOUND, tip not individually examined.
- `feat/native-point-embeddings-current-main-2` — tip `4adfb12622c653b8ece3be71f28da793e83b7955`; protected=false; FOUND, tip not individually examined.
- `feat/native-point-embeddings-mainline` — tip `bcd17631adf9c3843d24a456f304505176bd66a0`; protected=false; FOUND, tip not individually examined.
- `feat/omniroute-embedded-runtime` — tip `61404111223a2e24803d4c359e2bee693bbf8327`; protected=false; FOUND, tip not individually examined.
- `feat/omniroute-node-mobile-runtime` — tip `559e5578771e2f74e9ea7291e9882cf02695698c`; protected=false; FOUND, tip not individually examined.
- `feat/oracle-mcp-contract-20261201` — tip `2baf48538e262ec001739d2e8f9066232fe57c47`; protected=false; FOUND, tip not individually examined.
- `feat/ovh-free-builder-reviewed` — tip `1c43cdb37c6537ab8c20aaa03dfa242feb22e089`; protected=false; FOUND, tip not individually examined.
- `feat/ovh-free-builder-single` — tip `4f662a0975192c0b5ce9fed2d328854cd130c5b1`; protected=false; FOUND, tip not individually examined.
- `feat/permanent-release-signing-20261118` — tip `ec5d34258b40a50f14d3338c243430fbf03cb4fb`; protected=false; FOUND, tip not individually examined.
- `feat/phone-owned-self-build` — tip `fd39dd2bc7ee111781f96766cc2e91d710e0f33c`; protected=false; FOUND, tip not individually examined.
- `feat/phone-resident-builder-runtime-20261118` — tip `44f38b1999ac3b2cf906f07dea9ad05c098c864a`; protected=false; FOUND, tip not individually examined.
- `feat/preflight-gguf-tensor-compatibility` — tip `e99ba5796a9c532af215d445bcd50010d4e83c43`; protected=false; FOUND, tip not individually examined.
- `feat/private-chatgpt-task-worker` — tip `708cda9cec4f1b2da6d5f07b4ceffc519d08f3c1`; protected=false; FOUND, tip not individually examined.
- `feat/production-path-causal-learning-proof` — tip `cc1c110e48d269943abe46c27da17dd54d4430eb`; protected=false; FOUND, tip not individually examined.
- `feat/promote-verified-capability-learning` — tip `2b3cb5b1194e56445ee5131fded23c880a9883b7`; protected=false; FOUND, tip not individually examined.
- `feat/provider-neutral-builder-cloud-resources` — tip `46fa51f638e3e1c4d7747b823a9381d4284b1a1f`; protected=false; FOUND, tip not individually examined.
- `feat/rea-evidence-repair-feedback` — tip `5083b22d9d1b36770bbd1da7b8846fb79a5a7700`; protected=false; FOUND, tip not individually examined.
- `feat/rea-mcp-android-investigation` — tip `86efc597725afd7016db4549630b075f03804924`; protected=false; FOUND, tip not individually examined.
- `feat/release-signing-pipeline-20261118` — tip `18b2b17965936a97e639a7bbd23879826f4133c6`; protected=false; FOUND, tip not individually examined.
- `feat/relevance-ranked-character-evidence` — tip `afac55f2e8ea3029c90da8a0e67f69ea583af833`; protected=false; FOUND, tip not individually examined.
- `feat/reusable-instrumented-sandbox-contract` — tip `b0bca46912cd264bdb8dcafe72f2d012867ad872`; protected=false; FOUND, tip not individually examined.
- `feat/route-model-free-goals-to-repo` — tip `46a46235fd172c07b7161d6fc930c276fd7017d4`; protected=false; FOUND, tip not individually examined.
- `feat/runtime-forensic-tracer` — tip `8554a15966ab81dad3b395ffcabf4e64f0dcb709`; protected=false; FOUND, tip not individually examined.
- `feat/self-study-durable-development-handoff` — tip `51dbdc16d4a9962a151891a960fc96b6fdadcf3f`; protected=false; FOUND, tip not individually examined.
- `feat/sentinel-inventory-mainline-20261129` — tip `ae8753a8adb2c8a24aca6a7b24641dfdc12fd7dc`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-accessibility-and-display-capture` — tip `a7b51d9e7c67d2e1ba439ddcd26401e3e2d24fa1`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-appops-audit` — tip `bb99e32a3b73129d3436a2d96512df86431e8650`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-capability-fabric-package-inventory` — tip `1e12ff24762b7b9fcc9e117c61f260c40df67bcf`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-client-rebind-recovery` — tip `caeebf8c47d6e53a846b4e51c35183ee6eec8fe7`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-daemon-continuity-probe` — tip `56586dc87ede7d7e8ae9271d7e596420c1b0ba18`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-memory-pressure-governor` — tip `563fc0d58a8d795a70eb24f06f466766ab5409cb`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-package-inventory-capability` — tip `5c2fa0106381dc83e0ca09bb7a5c024abd69b108`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-package-manager-binder` — tip `2a4f3dd3dc01764a4dfd06212bb8f6af18d8a4c9`; protected=false; FOUND, tip not individually examined.
- `feat/shizuku-system-service-probe` — tip `84a2938a84e7774bb78bfbd0c011a8719a9e57fd`; protected=false; FOUND, tip not individually examined.
- `feat/source-grounded-character-reflection-gate` — tip `72e8288c08b520f957c3938bb03e36b541300307`; protected=false; FOUND, tip not individually examined.
- `feat/structured-operation-planning-20261118` — tip `e2479e716bca955572bd697bd7e001803f26e4c4`; protected=false; FOUND, tip not individually examined.
- `feat/system-load-adaptation` — tip `c6ed979621be2dcf86ab30a27969ef53de3ffaaa`; protected=false; FOUND, tip not individually examined.
- `feat/termux-shizuku-runtime-assimilation` — tip `875d71c3d58c56003b3d7a15174e5af974b60ad0`; protected=false; FOUND, tip not individually examined.
- `feat/trace-durable-turn-postconditions` — tip `9b312a64cf6cf1938b4c282a85c92ee210c56167`; protected=false; FOUND, tip not individually examined.
- `feat/upa-durable-evidence-trace` — tip `c6d168a4c69b9f0e0a50abe9021b4b90792abba5`; protected=false; FOUND, tip not individually examined.
- `feat/venom-adaptive-host-recovery` — tip `7c6628b3a1b636027792ee7d11aa4366f1821f27`; protected=false; FOUND, tip not individually examined.
- `feat/verified-bundle-model-activation` — tip `3d4c9610219c8206daeb7ce619e9c2980e2dbbd0`; protected=false; FOUND, tip not individually examined.
- `feat/verified-model-bundle-manifest` — tip `3b39349f407bbd6e053836a749169bb79643a473`; protected=false; FOUND, tip not individually examined.
- `feat/verified-model-bundle-vault` — tip `10ae733dc614c5afd6f19751f8c1d487a1241f15`; protected=false; FOUND, tip not individually examined.
- `feat/versioned-inference-capabilities` — tip `c6c6a7ba65d90bec79eff0ef197ddd3494046b45`; protected=false; FOUND, tip not individually examined.
- `feat/virtual-phone-twin-emulator-20261118` — tip `d144e841f843897aea9fb4a634c419c04e9d8ee8`; protected=false; FOUND, tip not individually examined.
- `feat/voice-live-partial-transcription` — tip `f4f88d15bec900bbae17f6f1a97fe38d874ed9e5`; protected=false; FOUND, tip not individually examined.
- `feat/voice-turn-lifecycle-evidence` — tip `131250de32d112a2abf71fc8bec3d4d9c3e2e85e`; protected=false; FOUND, tip not individually examined.
- `feat/voice-turn-lifecycle-mainline` — tip `18092c920e177280f3f5d871d083e8b3f375ff60`; protected=false; FOUND, tip not individually examined.
- `feat/voice-turn-lifecycle-production-wiring` — tip `e6760e24bcc943874eb2ec63b136ec4df69fb24a`; protected=false; FOUND, tip not individually examined.
- `feat/vscreen-power-and-idle-lifecycle` — tip `ef9f5835ef35c4627630fde86bad80e92cd6cd51`; protected=false; FOUND, tip not individually examined.
- `feature/friday-video-jepa` — tip `912c4e1edd3fca05e644f6dd4fd1322d09616f92`; protected=false; FOUND, tip not individually examined.
- `feature/nano-liquid-symbiosis` — tip `f812fc4c7d96ae149268a63a7c3b5a65b54d75fe`; protected=false; FOUND, tip not individually examined.
- `feature/simple-system-voice-default` — tip `c31ed952159b00733faf4c2a20384a933e295e87`; protected=false; FOUND, tip not individually examined.
- `feature/video-experience-jepa-reflex` — tip `818be6884e3a49ba6e06b740e7b2dbfe054861b0`; protected=false; FOUND, tip not individually examined.
- `fix/alerts-dismiss-action` — tip `19d88152d3ce7508953bbaba2a52f58d32eb1410`; protected=false; FOUND, tip not individually examined.
- `fix/allow-builder-commands-in-go-bridge` — tip `d256c74e9d6e06ee6edb7c6a357affa15eb0bfb8`; protected=false; FOUND, tip not individually examined.
- `fix/android-atd-emulator-budget-20261118` — tip `6f5f24380351d728c939a455e2f90e7c9faad528`; protected=false; FOUND, tip not individually examined.
- `fix/android-atd-emulator-budget-rebased-20261118` — tip `0f8ee281530cbd0fa958cc2315e1d794453a5700`; protected=false; FOUND, tip not individually examined.
- `fix/android-stale-engineering-inbox-recovery` — tip `a11776b267d908c24f8da40f863c78f91d04282f`; protected=false; FOUND, tip not individually examined.
- `fix/androidtest-mockwebserver-https` — tip `4744f7098689f7448c477b29e67293a17534baa6`; protected=false; FOUND, tip not individually examined.
- `fix/antigem-builder-root-cause` — tip `21537bc18f506e70c2fbb21b7a9d7ade6540aefb`; protected=false; FOUND, tip not individually examined.
- `fix/antigem-forensic-remnants` — tip `54573e3665bf929ae80848546f5d5b2839c40870`; protected=false; FOUND, tip not individually examined.
- `fix/antigem-residual-source-defects` — tip `8239d031fadae03c14cd883fa9f3acb0fc5bf3ca`; protected=false; FOUND, tip not individually examined.
- `fix/approval-queue-atomic-expiry-20261129` — tip `c4b07395b2fd53cfbabee491f07bd1efe9041bd3`; protected=false; FOUND, tip not individually examined.
- `fix/atomic-nae-evidence-persistence` — tip `c43a22b16ddc83fc068e75e1c18f4330d833383b`; protected=false; FOUND, tip not individually examined.
- `fix/atomic-storage-replacement-20261118` — tip `dd88d7be186db993730f3584e309ad968b37241f`; protected=false; FOUND, tip not individually examined.
- `fix/audit-closed-types-as-observations` — tip `776e5d4708a97fbd06f12aae18bf027ee027fb3c`; protected=false; FOUND, tip not individually examined.
- `fix/body-coordinator-serialized-lifecycle` — tip `a3a0829a13f05be6837dcdfc1cdbe24a80c59867`; protected=false; FOUND, tip not individually examined.
- `fix/body-memory-keyed-trimming-20261118` — tip `46de87f1660769628c39094ddf9be86d484d20a4`; protected=false; FOUND, tip not individually examined.
- `fix/bound-voice-metrics-retention` — tip `963f5ebd19724ecda76ee4a2b3a765664aaae78b`; protected=false; FOUND, tip not individually examined.
- `fix/build-only-sandbox-contract-path-20261211` — tip `976e4839f751a0f9c753286239d02a705185def7`; protected=false; FOUND, tip not individually examined.
- `fix/builder-cloud-worker-observability-20261210` — tip `8198f37262b33b538339d1b7716a346cfdc709c9`; protected=false; FOUND, tip not individually examined.
- `fix/builder-defect-vs-infrastructure-classification` — tip `2cf08430acc27e2c6560c1df19cc546820e3fe4b`; protected=false; FOUND, tip not individually examined.
- `fix/builder-event-driven-resource-wake` — tip `2f8f8b3fbcf94d3a66707df4b5ca84cb9a615ed9`; protected=false; FOUND, tip not individually examined.
- `fix/builder-fine-grained-token-ci-status-20261210` — tip `5d1b0a8c4a1037a8075ae3058f3032e75262b7a2`; protected=false; FOUND, tip not individually examined.
- `fix/builder-followup-work-observability-20261211` — tip `0881df0db6e833671fea3194337d2abee280b086`; protected=false; FOUND, tip not individually examined.
- `fix/builder-free-model-fallback-20261118` — tip `f01ba33673003ca659633b5f219f901e45526b3d`; protected=false; FOUND, tip not individually examined.
- `fix/builder-github-only-remove-kilo-20261210` — tip `efe8bf9a0315911da00e998821ac6691c49473d9`; protected=false; FOUND, tip not individually examined.
- `fix/builder-requeue-next-parent-after-race` — tip `678fb15bc7c0570f9022a67b7697d3ac0a8e08c5`; protected=false; FOUND, tip not individually examined.
- `fix/builder-resource-wait-retries` — tip `b7d996cb05b5cf61d9c9f5a68d31afd9e7a522e4`; protected=false; FOUND, tip not individually examined.
- `fix/builder-sandbox-build-only-20261211` — tip `b32845b4f0a4cd9501fc61940e914077cab5e40c`; protected=false; FOUND, tip not individually examined.
- `fix/builder-work-output-diagnostics-20261211` — tip `02400a2081b1b6e43cf84bd1a5221411bb68d439`; protected=false; FOUND, tip not individually examined.
- `fix/candidate-sandbox-prepare-omniroute` — tip `235a427aeef670b23d870d391c9b507be896666d`; protected=false; FOUND, tip not individually examined.
- `fix/candidate-sandbox-prepare-omniroute-mainline` — tip `1ca3c13edb6dd0f4b2495c458b69f27a63edfe5c`; protected=false; FOUND, tip not individually examined.
- `fix/chatgpt-mcp-auth-metadata` — tip `c3cfded3d8db45beb36efb2d125a57b5ff878929`; protected=false; FOUND, tip not individually examined.
- `fix/check-open-proposals-before-first-cycle` — tip `f1a966078dea66049dd1245808d256c05daf9c91`; protected=false; FOUND, tip not individually examined.
- `fix/ci-ref-scoped-concurrency-contract-tests` — tip `2725691122feef6ddd553bd781cba11444928fd6`; protected=false; FOUND, tip not individually examined.
- `fix/cloud-owned-source-generation` — tip `525a041129c8d63bc7a376c9702b07cec31f5875`; protected=false; FOUND, tip not individually examined.
- `fix/code-trace-only-reproduced-test-failures` — tip `90e4aa645f0d1edfac9d69e86ab1971b9ff9154c`; protected=false; FOUND, tip not individually examined.
- `fix/code-trace-stack-frame-deduplication` — tip `1e633135750b8ba346a4880beb71732cdd341cfe`; protected=false; FOUND, tip not individually examined.
- `fix/code-trace-stack-frame-deduplication-current-main` — tip `c6e430fd1342ffa2c5e7a4d86fe0f972cdd79bf0`; protected=false; FOUND, tip not individually examined.
- `fix/cognition-memory-retrieval-resilience` — tip `9d2a41328d69d2bdb86cd1b2e0b8f59465b5f5ca`; protected=false; FOUND, tip not individually examined.
- `fix/cognitive-event-test-snapshot-race` — tip `f57ba7cb42f6c0c91c8f32deca5cdff777fb15e9`; protected=false; FOUND, tip not individually examined.
- `fix/cognitive-operation-contract-20261118` — tip `ea79e4cac6d9f0f5a26b169a0a4fe0ab181fc851`; protected=false; FOUND, tip not individually examined.
- `fix/compose-interaction-reliability-20261129` — tip `29373f4b3a05409c91f11e2eec5f4253c7378c7b`; protected=false; FOUND, tip not individually examined.
- `fix/connect-failure-bus-to-recovery` — tip `666e40826b0d7a533a72f415b4bb42b5dacbb15e`; protected=false; FOUND, tip not individually examined.
- `fix/conversation-provider-status-label` — tip `83a6d37b3553c42c9812c09d3f38e71456ef6d3c`; protected=false; FOUND, tip not individually examined.
- `fix/cpu-telemetry-validity` — tip `72fa329f93b8fb8d1e94c14299b4f6bbd51111fd`; protected=false; FOUND, tip not individually examined.
- `fix/deferred-memory-reassessment` — tip `6ba5fb1aa51f65883550aac4e92c94aaa508ee5c`; protected=false; FOUND, tip not individually examined.
- `fix/device-control-evidence-fail-closed` — tip `d79bb7f05f22940f16073b7de0a82162b492a319`; protected=false; FOUND, tip not individually examined.
- `fix/device-package-inventory-integrity` — tip `9580d77ac1c916caff1aec3a7bc71ee87cc643de`; protected=false; FOUND, tip not individually examined.
- `fix/device-ui-controls-amoled-contrast` — tip `0d5ecb2dbcbfb6c1f1b77716430cbe8e7ac13d02`; protected=false; FOUND, tip not individually examined.
- `fix/diagnostic-failure-cause-evidence` — tip `8bf95c0aabc56aa115042034035dbb8b59318386`; protected=false; FOUND, tip not individually examined.
- `fix/direct-tunnel-diagnostics` — tip `b4d6df2404835d76a3c5b4942ae68bdac0b624ab`; protected=false; FOUND, tip not individually examined.
- `fix/direct-tunnel-inspection-v2-mainline` — tip `0fda91228f32b33f4594f177e43acaeba377b2d1`; protected=false; FOUND, tip not individually examined.
- `fix/direct-tunnel-inspection-v2` — tip `fd6d7e88cd44181079143375bfa2db7b7e556d02`; protected=false; FOUND, tip not individually examined.
- `fix/durable-turn-journal-ack` — tip `180b57b4c663c71bab5728e5586c4e94df189588`; protected=false; FOUND, tip not individually examined.
- `fix/engineering-command-digest-canonicalization` — tip `c306d2b75748bf86268731d17868ca32371d2241`; protected=false; FOUND, tip not individually examined.
- `fix/engineering-manifest-v3-compat` — tip `617ddfea9174ff0a76945f53e6e0174dbeb0bb08`; protected=false; FOUND, tip not individually examined.
- `fix/engineering-queue-quarantine-and-telemetry` — tip `bfe44d880a98aaffeca5b4fa982661fe24606168`; protected=false; FOUND, tip not individually examined.
- `fix/environment-custom-profile-activation` — tip `e53e938f8b14a725d3a4ef58912a037c78f55ecb`; protected=false; FOUND, tip not individually examined.
- `fix/environment-policy-activation-mainline` — tip `098b5bc951099a4cb97742bc2c68e660fdfb074d`; protected=false; FOUND, tip not individually examined.
- `fix/environment-policy-and-screen-evidence` — tip `f080d1a976fb73904c4ebe55a9ba3e55fb1b7242`; protected=false; FOUND, tip not individually examined.
- `fix/experience-record-id-entropy` — tip `07d3de948a58e96f8bf826a12526fe1f1d180d71`; protected=false; FOUND, tip not individually examined.
- `fix/extend-voice-turn-capture-window` — tip `63b021d65cde9358cfe88d2933d267c4a303efc1`; protected=false; FOUND, tip not individually examined.
- `fix/fail-closed-environment-activation` — tip `c7e7ee20d11bdc1f190f1136f01deef9e4b85658`; protected=false; FOUND, tip not individually examined.
- `fix/forensic-f005-shell-output-reader` — tip `6eb37a1d913c0c4ae6b1765f33ec9ab4095c47b2`; protected=false; FOUND, tip not individually examined.
- `fix/forensic-f005-shell-reader-io-cancellation` — tip `05a3d434490aa08791550f99093587b41ea47233`; protected=false; FOUND, tip not individually examined.
- `fix/friday-embodiment-reporter` — tip `3f0603c6099b5316db69d8d6adefe935ccc93b98`; protected=false; FOUND, tip not individually examined.
- `fix/friday-live-control-cross-spawn-7.1.2` — tip `287578573c4cda0cd2ad3b6cbd5a50a53815f7cc`; protected=false; FOUND, tip not individually examined.
- `fix/friday-mcp-oauth-offline-access` — tip `a1ffc8c444122c1cabcaf134447b0f8e357ef8ff`; protected=false; FOUND, tip not individually examined.
- `fix/friday-tunnel-setup-friction` — tip `780f4dcb917a28c3c8701ddd0adb3fd3dd2d64b7`; protected=false; FOUND, tip not individually examined.
- `fix/gguf-chat-template-preflight` — tip `c385bbe552def847469b41a52c067fcb51c6868e`; protected=false; FOUND, tip not individually examined.
- `fix/github-only-model-provisioning` — tip `4a342078cb90a9fbf8490d27fc348e82f7a86cb5`; protected=false; FOUND, tip not individually examined.
- `fix/github-token-scope-diagnostics` — tip `8fba1185f1d9250e3bea216859fef7cc4ad4821f`; protected=false; FOUND, tip not individually examined.
- `fix/goal-continuity-validation-20261118` — tip `c2145e0290e77263ef81153091e063be4a4a05b1`; protected=false; FOUND, tip not individually examined.
- `fix/goal-continuity-validation-clean-20261118` — tip `3452fdc53a8a791e8f49a379ac3327ebd85b523c`; protected=false; FOUND, tip not individually examined.
- `fix/guard-unadmitted-neural-turns` — tip `92af100273d6d4b19ce9d142b52332457e876d9c`; protected=false; FOUND, tip not individually examined.
- `fix/harden-selfrepair-input-boundaries` — tip `2ed68cbb58bba4d35cb7a21123a34ae1caf5ed57`; protected=false; FOUND, tip not individually examined.
- `fix/health-reconciliation-after-device-ui` — tip `9809ca26ea9c294241f307f5ea8671737a3f25d6`; protected=false; FOUND, tip not individually examined.
- `fix/home-engine-vs-model-readiness` — tip `c2d33e2e41fc7be9c054a5357129ef85fde709e9`; protected=false; FOUND, tip not individually examined.
- `fix/host-resource-telemetry-accuracy` — tip `0a78526d5bedcebb48b4f5878289a1a6b5d40ea8`; protected=false; FOUND, tip not individually examined.
- `fix/identity-store-transactionality-20261118` — tip `3cf46524914c62705911e2235d598a802d851a13`; protected=false; FOUND, tip not individually examined.
- `fix/imported-model-integrity-before-load` — tip `60896901d39ff0d49ecbca57c0ae62939a3af3f2`; protected=false; FOUND, tip not individually examined.
- `fix/imported-model-inventory-reconciliation` — tip `e9286e66e852b1d087ddedd47765e484ac82a5ad`; protected=false; FOUND, tip not individually examined.
- `fix/imported-model-load-diagnostics` — tip `be0a50c26671632b1c726b8a81dea4b06b7b567c`; protected=false; FOUND, tip not individually examined.
- `fix/independent-selfrepair-evidence` — tip `3987cc081f55daea7e4c55bcc9c29c3a5d2320df`; protected=false; FOUND, tip not individually examined.
- `fix/individual-identity-first-run-race-20261118` — tip `af93cc110da5c8a1e57a477e906f4a83dec73cfe`; protected=false; FOUND, tip not individually examined.
- `fix/inference-messenger-message-recycling` — tip `b6e388c796d207cb896c2c21ae0cd9e3cb7080e7`; protected=false; FOUND, tip not individually examined.
- `fix/inference-resolved-model-identity-20261211` — tip `c3c0a7d9943034913f6390cf26c5919b887b64e8`; protected=false; FOUND, tip not individually examined.
- `fix/inference-runtime-diagnostics` — tip `8e0cea4274c38d22b13992a27308d0e8332e54f1`; protected=false; FOUND, tip not individually examined.
- `fix/inspection-v2-model-import-contract` — tip `0a8218ae8da0a06749f4180105ebaafcaf161ec5`; protected=false; FOUND, tip not individually examined.
- `fix/jvm-memory-graph-forget-parity-20261129` — tip `da5714193ae729a32b44db9fdaeb181c01abb9e2`; protected=false; FOUND, tip not individually examined.
- `fix/keep-friday-alive-toggle-acceptance` — tip `35f45fdca2527227d80b674f4accdb4662ddddcd`; protected=false; FOUND, tip not individually examined.
- `fix/keep-owner-enabled-inspection-live-in-background` — tip `b20601ea9620e5f4589ad37bac5c9edaa8ff8fa6`; protected=false; FOUND, tip not individually examined.
- `fix/legacy-tool-package-scan-bridge` — tip `44b0dfc59eb2dabb39c6fce13b903596612a9bd2`; protected=false; FOUND, tip not individually examined.
- `fix/listen-trace-mic-ownership-accessibility` — tip `da97f2c074ff4b8db5ec17accc4e72e4aa8dfe6b`; protected=false; FOUND, tip not individually examined.
- `fix/listen-trace-prove-mic-audio` — tip `d77a164d683ff535f95f7cbc78c55cfe280b3121`; protected=false; FOUND, tip not individually examined.
- `fix/live-control-background-persistence` — tip `a864d393b897986031def965e5087609772885ec`; protected=false; FOUND, tip not individually examined.
- `fix/live-control-bounded-diagnostics-20261206` — tip `6378231ca7d8b05a801d8917a9baa8e62a65d0f8`; protected=false; FOUND, tip not individually examined.
- `fix/live-control-ledger-storage-root` — tip `3cd85dd6104dc6d2a5fa1a7da570dfa0a30374d1`; protected=false; FOUND, tip not individually examined.
- `fix/live-control-settings-dp-import` — tip `6d10723fb155982e8563381b485475a0a3e95e17`; protected=false; FOUND, tip not individually examined.
- `fix/live-inspection-renewable-consent-lease` — tip `7cde3dec30c5fc44ba28f6c5454effc34446cdea`; protected=false; FOUND, tip not individually examined.
- `fix/live-inspection-snapshot-contract` — tip `9671139a9c849ec6901b734f3a04469b4551ef24`; protected=false; FOUND, tip not individually examined.
- `fix/live-inspection-v5-backward-compatible-point-count` — tip `7641aa58ef7edde11fed3b76d1019ada56cf2898`; protected=false; FOUND, tip not individually examined.
- `fix/live-inspection-v5-inference-capabilities` — tip `cc2ad2d63e3c340300db5127d90f2fb42d0f29fe`; protected=false; FOUND, tip not individually examined.
- `fix/live-inspection-v5-point-embedding-contract` — tip `eb81b0e2fd0dc24299649a1deb529fb12d05925b`; protected=false; FOUND, tip not individually examined.
- `fix/live-inspection-v5-voice-contract` — tip `5cdacd88a0cdeff0d602577caaa652553aad122f`; protected=false; FOUND, tip not individually examined.
- `fix/local-builder-planning-without-github` — tip `5636f7bb8b1fb2b3b3b79a60e18efe3efd1721b5`; protected=false; FOUND, tip not individually examined.
- `fix/local-inference-diagnostics` — tip `b242d38fa2b42e335b47d767d9cdc0ce7ee404bc`; protected=false; FOUND, tip not individually examined.
- `fix/memory-consolidation-off-ui-thread` — tip `d82687ae40d4f7167c25c6a788e6a446102ea3f4`; protected=false; FOUND, tip not individually examined.
- `fix/memory-dialogue-storage-isolation-20261118` — tip `ebe9fdec053630d97fc0df6a9267031f4f0c53c1`; protected=false; FOUND, tip not individually examined.
- `fix/memory-dialogue-storage-isolation-clean-20261118` — tip `6a9909c3b42a0141e9f2bb2b81ca40d23ea24b04`; protected=false; FOUND, tip not individually examined.
- `fix/model-free-intent-routing` — tip `f2cad1141ce223594d8dad5b3098bfe474143a62`; protected=false; FOUND, tip not individually examined.
- `fix/model-free-self-study-evidence-thresholds` — tip `e6232d90dbf20aea83c6b0facdf13965ae624253`; protected=false; FOUND, tip not individually examined.
- `fix/model-import-reentrant-vault-lock` — tip `96cb1683e0742df2bcf12e646ca3f1f964203733`; protected=false; FOUND, tip not individually examined.
- `fix/model-manager-preset-status` — tip `0cc2a82e361327019c918baf6684b84f1412da43`; protected=false; FOUND, tip not individually examined.
- `fix/model-manager-provider-guidance` — tip `e9c36eea19b8d5dcfb243eb2e9b2078047cf93f8`; protected=false; FOUND, tip not individually examined.
- `fix/model-manager-whole-page-scrolling` — tip `78de2612d5d988f091bc2d6cfe17c576960195c6`; protected=false; FOUND, tip not individually examined.
- `fix/model-unavailable-reason-20261210` — tip `4bff6927a3cac5cbf13702e16b57b5506cdf7113`; protected=false; FOUND, tip not individually examined.
- `fix/nae-model-admission-reserve-accounting` — tip `3e8caadefe180ccc8aebe624c2dde01957db4769`; protected=false; FOUND, tip not individually examined.
- `fix/native-update-retain-failed-artifact` — tip `1476adf7e6f9b189bac944a613acbb509eba9eaa`; protected=false; FOUND, tip not individually examined.
- `fix/never-cancel-active-builds` — tip `4887bb20cda3c90de20d71f8e0b672098d843b76`; protected=false; FOUND, tip not individually examined.
- `fix/never-present-cpu-fallback-as-measured` — tip `77c2e200c8af09539fab35a77c21ff5a6b4b1cc0`; protected=false; FOUND, tip not individually examined.
- `fix/null-json-and-sourcepatch-parent-safety` — tip `9345bca4b162d6ee5af444b6f37026ff055a5f90`; protected=false; FOUND, tip not individually examined.
- `fix/offline-model-turn-routing` — tip `de9adc4afcfa1526f17f98e854ce5a990389c938`; protected=false; FOUND, tip not individually examined.
- `fix/omniroute-builder-cloud-path` — tip `fac6c38b50532463a045c70e7d14e5a723d80892`; protected=false; FOUND, tip not individually examined.
- `fix/opencode-workspace-temp-20261118` — tip `6fdeda1634cbd2966b11d00ce92a57e78a437111`; protected=false; FOUND, tip not individually examined.
- `fix/ovh-402-not-quota` — tip `99740d9c3f0cdd5b15833350253ff05ae0c350a9`; protected=false; FOUND, tip not individually examined.
- `fix/ovh-free-provider-marker-delegation` — tip `7a65481ce2969b9dc74f43c8596a0c98154595fe`; protected=false; FOUND, tip not individually examined.
- `fix/ovh-free-provider-marker-single` — tip `0296a10bb681260b66529121ce1738985ac03bb1`; protected=false; FOUND, tip not individually examined.
- `fix/owner-consented-model-provisioning` — tip `19fb042ba4421bbc23bd34793744cc260b9ed718`; protected=false; FOUND, tip not individually examined.
- `fix/package-inventory-schema-compat` — tip `f2c595e7b78e4349445c61aa95eb3d9597a78888`; protected=false; FOUND, tip not individually examined.
- `fix/paginate-device-command-channel` — tip `d97de2c09e4cf53c8e5f58fd84814dab30b0fd0c`; protected=false; FOUND, tip not individually examined.
- `fix/persist-curated-communication-preferences` — tip `04cdcab4c38366a6152bee3c9c4ac6c75322c722`; protected=false; FOUND, tip not individually examined.
- `fix/presence-and-resident-inference` — tip `034c14a4336b6a2cf3471859361011e4bf0471e7`; protected=false; FOUND, tip not individually examined.
- `fix/preserve-nano-resource-measurement-provenance` — tip `f14fa05efce08da5171187815775d0868da63567`; protected=false; FOUND, tip not individually examined.
- `fix/preserve-working-set-on-streamed-turns` — tip `a33867d76b3758e12a5928e5ef407d7ecec0ae86`; protected=false; FOUND, tip not individually examined.
- `fix/private-vault-backup-default-20261218` — tip `f64ae5b76f44f8a840e27d763e72d82f7e32e7d4`; protected=false; FOUND, tip not individually examined.
- `fix/proc-stat-read` — tip `a8fb051aeaef6edae047a14fea5d5597a61bcfd6`; protected=false; FOUND, tip not individually examined.
- `fix/production-forget-propagation-20261218` — tip `ec800e3828629d19c70382326ab9046bcd3adf59`; protected=false; FOUND, tip not individually examined.
- `fix/publish-live-control-persistence-update` — tip `925e70ddd6c2d73cfc37353768130563e8e791ef`; protected=false; FOUND, tip not individually examined.
- `fix/real-gguf-import-acceptance` — tip `48e01f95365a8a2fc4bcbcbf8c858a629af81554`; protected=false; FOUND, tip not individually examined.
- `fix/release-apk-size-budget` — tip `dd908eeb4aa5a34cdb301ed7cbddebd233668b89`; protected=false; FOUND, tip not individually examined.
- `fix/release-apk-size-budget-current-main` — tip `02d3ed1d075d0e4d9f44a7778447642db385c790`; protected=false; FOUND, tip not individually examined.
- `fix/remove-broken-video-experience-direction` — tip `978d04e539494db373105ba8951c11d5dcd04af0`; protected=false; FOUND, tip not individually examined.
- `fix/remove-unreachable-mlkit-vision-20261219` — tip `57cb676a264552520d161cf598d7d3185b5b7d35`; protected=false; FOUND, tip not individually examined.
- `fix/resident-catalog-tier-activation` — tip `3dbfb3dc0af0068c1ba2c282b3c06dc1f5126415`; protected=false; FOUND, tip not individually examined.
- `fix/resident-model-self-test-20261211` — tip `c2fcc396e8d8ba6a0fec75cefa10b27c1b700ace`; protected=false; FOUND, tip not individually examined.
- `fix/resident-reclaim-raw-memory-pressure-2026-12-10` — tip `c9a7adef129507c99280efd1aa1f3276df2eea1c`; protected=false; FOUND, tip not individually examined.
- `fix/resumable-updater-downloads` — tip `b32cca1ec9dae43f5d505af5dd3a96833a697746`; protected=false; FOUND, tip not individually examined.
- `fix/retire-private-archive-instructions-20261118` — tip `8850197a826cd1ac7d5347a8d50e8133127ca5e9`; protected=false; FOUND, tip not individually examined.
- `fix/seed-journal-bounds-and-transactionality-20261118` — tip `e8dbaedeea9f3c2ebfba98611459acb595ff650f`; protected=false; FOUND, tip not individually examined.
- `fix/seed-journal-durability-clean-20261118` — tip `e2ff87dd3c60845fdca5418a14ca81a862e850a9`; protected=false; FOUND, tip not individually examined.
- `fix/seed-learning-durable-commit-20261118` — tip `20cc02792ae9de8e517d91f7e9f0401e23f51ad1`; protected=false; FOUND, tip not individually examined.
- `fix/self-repair-aggregate-verification-evidence` — tip `0a20c393606b44534f09be97c6732dfa779d48fc`; protected=false; FOUND, tip not individually examined.
- `fix/self-repair-requires-independent-evidence` — tip `fae598354df2d47a4d6fa4775b1abcf1e2760504`; protected=false; FOUND, tip not individually examined.
- `fix/semantic-embedding-gap-diagnostics` — tip `11843c5075cfa59aad2684b9f73672202e54da0e`; protected=false; FOUND, tip not individually examined.
- `fix/sentinel-nightly-and-settings-fixture` — tip `4ac2405982e31f237a7cdfb35315e444242c1a8c`; protected=false; FOUND, tip not individually examined.
- `fix/serialize-ack-tts-preloads` — tip `aceca1165ee2627bd4596b9232520c1f65ea2114`; protected=false; FOUND, tip not individually examined.
- `fix/serialize-body-events-and-inputs` — tip `adc33195c97a8fd8a6c0428df575a3827cba4b8d`; protected=false; FOUND, tip not individually examined.
- `fix/session-manager-initialize-before-mutation` — tip `9cdc6c9b7cb0911d6772cc6d7d39f94ed1dc05cb`; protected=false; FOUND, tip not individually examined.
- `fix/session-settings-regression-integration` — tip `11b529cebed34f5c73a753855b1963f0738dfee5`; protected=false; FOUND, tip not individually examined.
- `fix/sessions-detail-navigation` — tip `6e6c0306ced6cf0e9f261aa1853a545d7a4da42c`; protected=false; FOUND, tip not individually examined.
- `fix/settings-io-boundaries` — tip `d9f503a10654636a1b1a1ac18dd8597191e5bfc8`; protected=false; FOUND, tip not individually examined.
- `fix/settings-manual-update-preserve-recovery` — tip `d559bc9c245efdd63e719c221cc277f636a2fee7`; protected=false; FOUND, tip not individually examined.
- `fix/settings-runtime-toggle-instrumentation` — tip `e4ec65419be6ac04ec6781ff3979c530b3ac4eb4`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-bind-off-main-thread` — tip `fdf356454120f3ef96548e86a3a04eaf5e7eb96b`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-binding-state-visibility` — tip `c99ad85859e5efac9240fc25d48e190f97121812`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-cpu-fallback-20261211` — tip `46e997369ba20283d782adf414eb65e9d7798386`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-reap-orphaned-friday-user-services` — tip `fa378c60d7229460a8284851b5ce09accf06e9d5`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-screenscape-verification` — tip `b86a25a192b1d3d57d934d897a148bcfb561f683`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-stale-user-service-rebind` — tip `408145a18e256c4555094dc4743f1d1c3ec2036f`; protected=false; FOUND, tip not individually examined.
- `fix/shizuku-stale-user-service-rebind-main` — tip `947541017dfe53dc1ca298edfe6b97cac70ce394`; protected=false; FOUND, tip not individually examined.
- `fix/social-deviation-zscore-bounds` — tip `e79a41a45c78d049edc0ce6b0d44fa7bbec0090a`; protected=false; FOUND, tip not individually examined.
- `fix/system-tts-init-and-rate-safety` — tip `c92a03f6ea641b37147fb6f5d77df0e3355d95b0`; protected=false; FOUND, tip not individually examined.
- `fix/task-inbox-detail-navigation` — tip `ef11bfa4d0276f8ba05562ab9c9b4183ce72fe25`; protected=false; FOUND, tip not individually examined.
- `fix/task-ingress-idempotency-20261129` — tip `74b4c78dc0acc3192eda89257b0715c00e726836`; protected=false; FOUND, tip not individually examined.
- `fix/trusted-publisher-validation` — tip `6edc49dd01c73104bacd9752874b6cb59cc64f35`; protected=false; FOUND, tip not individually examined.
- `fix/truthful-model-engineering-status` — tip `02eba519210fe11505333cbbe9cd731e857c48d4`; protected=false; FOUND, tip not individually examined.
- `fix/tts-interrupt-open-channel-loop` — tip `8aea407ac1b9446af3818d0ff3f83c8ab7e26742`; protected=false; FOUND, tip not individually examined.
- `fix/tunnel-emulator-gate` — tip `ac6f14d95a85602c9b29f202680dc7bbcb441d71`; protected=false; FOUND, tip not individually examined.
- `fix/universal-gguf-import` — tip `df674348adefa026b3d9baad2c89d0cdd04c12cf`; protected=false; FOUND, tip not individually examined.
- `fix/update-preserve-failed-artifact-on-newer-release` — tip `b92e80921b8cd073b9a1577064de9c3625d991c4`; protected=false; FOUND, tip not individually examined.
- `fix/update-timeout-progress-observability-20261129` — tip `aaa00c347c9c0cbf41c4d32710c201e9eb899351`; protected=false; FOUND, tip not individually examined.
- `fix/updater-ambiguous-shizuku-commit-20261129` — tip `2e4e32ee41f8f4202001f93c123a7e83216b5aa2`; protected=false; FOUND, tip not individually examined.
- `fix/updater-notification-cleanup-20261129` — tip `1d080e2b59afbc7ffbbea44688e35f1d5eee3c56`; protected=false; FOUND, tip not individually examined.
- `fix/voice-async-tts-fallback` — tip `df4f3b3347f8d59e95f30bcc70426c59057d4721`; protected=false; FOUND, tip not individually examined.
- `fix/voice-dialog-primary-inline-backup` — tip `9dbb7616461d1b671d5c3bc2e338d8449d47040c`; protected=false; FOUND, tip not individually examined.
- `fix/voice-evidence-and-visible-failures` — tip `223809690ca1be17c9831bec73b606534dbc33d4`; protected=false; FOUND, tip not individually examined.
- `fix/voice-listen-timeline-fallback` — tip `3363fcc3c92ec1af60d7a66f7b8626d82726002c`; protected=false; FOUND, tip not individually examined.
- `fix/voice-locale-specific-stt-evidence` — tip `7db6640b1f852d127b91cd7da9d7f4bf840c3756`; protected=false; FOUND, tip not individually examined.
- `fix/voice-natural-pause-tolerance` — tip `3f21e5f4eba97511c73b055e54c62e592de5eafc`; protected=false; FOUND, tip not individually examined.
- `fix/voice-output-failure-evidence` — tip `5959f23180893dbf7327dc96c0e40a181fae9be1`; protected=false; FOUND, tip not individually examined.
- `fix/voice-output-playback-and-stt-fallback` — tip `03ce04c641295c1b20b8a58d0ab99a97a6ec66bc`; protected=false; FOUND, tip not individually examined.
- `fix/voice-output-truthful-metadata` — tip `9199f129c0599937c1231be60db5fa9c61f86b55`; protected=false; FOUND, tip not individually examined.
- `fix/voice-preserve-all-local-fallback-warnings` — tip `7ad3e4fd876f73c3c7157488f28c930135023a8a`; protected=false; FOUND, tip not individually examined.
- `fix/voice-system-default-ci-regression` — tip `e68ec0fbd3c783ae8f1fae1f2cc2d8a71b6720ab`; protected=false; FOUND, tip not individually examined.
- `fix/voice-turn-lifecycle-evidence-20261211` — tip `ef2cf34660ab38c3468c23b95eca1164c578a166`; protected=false; FOUND, tip not individually examined.
- `fix/voice-vad-fallback-and-support-probe` — tip `85703ab4d55a909b93fe69f4aa3002b11de24cf3`; protected=false; FOUND, tip not individually examined.
- `fix/whole-device-resource-semantics` — tip `8ddf076709cbe6bc1b650f17d9c347ade7b06626`; protected=false; FOUND, tip not individually examined.
- `fix/workmanager-data-sync-contract-tests` — tip `8e1cf8578a8d0f877751e4ab906b6fa7388bf2f2`; protected=false; FOUND, tip not individually examined.
- `fmef/arm64-runtime-kernel-dispatch` — tip `d6ddc0c1a426c4fb6203a9ac6dac0173e4df013e`; protected=false; FOUND, tip not individually examined.
- `fmef/gguf-demand-paged-admission` — tip `6036009591e2b18a223332f3fb851e2d16ec3d6f`; protected=false; FOUND, tip not individually examined.
- `fmef/gguf-resident-rebase` — tip `b3112b2a9cfcd9c2b5f58544e1e87478ad1f5f77`; protected=false; FOUND, tip not individually examined.
- `friday/independent-guardian-rollback` — tip `dacae0472b153a00770fe434de4dd0e51376196f`; protected=false; FOUND, tip not individually examined.
- `friday/individual-experience-proof` — tip `002acf8225dd3ef9290fbb4cd0b3773a74771a05`; protected=false; FOUND, tip not individually examined.
- `friday/permanent-release-signing` — tip `f0c053b7a8f1ae903d145e92e63e4d111e2f80fc`; protected=false; FOUND, tip not individually examined.
- `friday/rea-device-capability` — tip `0e90f57be870769009184568f7ad66e3e5863511`; protected=false; FOUND, tip not individually examined.
- `friday/rea-system-foundation` — tip `3025f7c3b2f9a7541a60e66a1c48ab76ce77a0bd`; protected=false; FOUND, tip not individually examined.
- `friday-host-bootstrap-runtime` — tip `c7e4405726581077d49fbdcedb70cd187cc1d702`; protected=false; FOUND, tip not individually examined.
- `friday-native-ai-workforce-bridge` — tip `47ba7906dec048f7ba58c3118a57246e3754244d`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/bootstrap-queue-20261118` — tip `cb469f0caf7c2f1617f4ef365dce41d38591d1a2`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44096970175` — tip `7bae2988a5afa4fe48518212f64b808ba7937f34`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44788397051` — tip `461e80bd90c74e74c0e366946e8abd17e827afe4`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44792245121` — tip `4da1d3321280c68ad1715a90f97009b250aecdc5`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44810273981` — tip `340b34aa8439519da40c0a1ff473e4a870b541b2`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44817191472` — tip `7b6b3d14507869ff9cbc5cf568a97cf91c7fa5ed`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44838841019` — tip `c8762dd74e451bb85a7b7ec4621f4e4ce17950a0`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44848278556` — tip `c4ca80333a8bee06983dab0c7a3874e01b95d3ff`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/ci-44848340882` — tip `cd1bcc5f41ac8d374003030c8f52928e19f36ef6`; protected=false; FOUND, tip not individually examined.
- `friday-proposals/phone-resident-builder-runtime-20261118` — tip `22cc03314d48b15fa02af4774d40bc3d0def65f9`; protected=false; FOUND, tip not individually examined.
- `friday-table-zero-bill-ai-pool` — tip `5c062be0a7ecdbe7641b9def1db57313a2bbb964`; protected=false; FOUND, tip not individually examined.
- `frx/device-intelligence-installed-1.0.1178` — tip `a359232bc715d84a8a7762ffff42086d6c05b8ae`; protected=false; FOUND, tip not individually examined.
- `hardening/runtime-health-no-false-positives` — tip `ac47bd694978c52f00fc6b5a3dbd38cb16ee065f`; protected=false; FOUND, tip not individually examined.
- `human-friday-core-network-boundary` — tip `693a551c7231aa120d3c368fa575392ff5204280`; protected=false; FOUND, tip not individually examined.
- `inference/report-live-backend-availability` — tip `e18ae2c83fd604280fa21c1db9edbe7140bf93c2`; protected=false; FOUND, tip not individually examined.
- `inference/report-live-backend-availability-v2` — tip `e18ae2c83fd604280fa21c1db9edbe7140bf93c2`; protected=false; FOUND, tip not individually examined.
- `integrate/private-chatgpt-worker-mainline-20261129` — tip `bec71daa7fa9bd7d8fcd6f91727096c4d3e0f4f4`; protected=false; FOUND, tip not individually examined.
- `integrate/shizuku-memory-mainline-20261129` — tip `51c60cbc7250f944744e8861a28b0803eb891a97`; protected=false; FOUND, tip not individually examined.
- `main` — tip `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`; protected=false; FOUND, tip not individually examined.
- `milestone-2-grounded-character-state` — tip `831c4005f861cf416622af17a14910c73aacd0e0`; protected=false; FOUND, tip not individually examined.
- `objective1-builder-ci-verification` — tip `ddb685cfc5a024944396a52ae63c4fc59d5be78c`; protected=false; FOUND, tip not individually examined.
- `objective1-builder-mainline` — tip `b022808334871d1320f9e8da2deb2670533c312c`; protected=false; FOUND, tip not individually examined.
- `objective1-device-self-acceptance` — tip `ab1f3ce5658e9efaaa156af6e32f365fa4be58bd`; protected=false; FOUND, tip not individually examined.
- `objective1-strengthening-20261123` — tip `ddd20c0d55baa41cd821dc239cedcb578ce0af69`; protected=false; FOUND, tip not individually examined.
- `objective-1-ai-pool-builder-contract` — tip `af54b1e474b55066edf36dae9aa53aa7557e62be`; protected=false; FOUND, tip not individually examined.
- `objective-1/chatgpt-plan-seat` — tip `34b647c36ae8ec656fe0c9d594259d9a220d5edc`; protected=false; FOUND, tip not individually examined.
- `objective-1/chatgpt-plan-seat-final` — tip `bc9e84a6b2b87d2c258f9a6716364031bfb0f8f7`; protected=false; FOUND, tip not individually examined.
- `objective-1/github-device-reporting` — tip `84689627b554b37f846a6785b0d3f77382bd7505`; protected=false; FOUND, tip not individually examined.
- `objective-1/post-ci-chatgpt-review` — tip `1505e600fcec1511ca51c582df79b41e917aa233`; protected=false; FOUND, tip not individually examined.
- `objective-1/refresh-acceptance-record` — tip `a39b5b21de533f2ebfac00cc5cc1c70f64064b23`; protected=false; FOUND, tip not individually examined.
- `objective-1/self-repair-loop-contract` — tip `f773f6a75f8d9d7fc9d1e5087ad8b69dff728694`; protected=false; FOUND, tip not individually examined.
- `objective-1/shizuku-background-installer` — tip `68199052d0989007d50fdf21f294817c37c9226a`; protected=false; FOUND, tip not individually examined.
- `objective-1/shizuku-next-alignment` — tip `bb295e4e3e52f26b550052f0395109f26a4cf64f`; protected=false; FOUND, tip not individually examined.
- `objective-1/sync-bundled-delivery-plan` — tip `d497f9f99986c7e87fa06c52de22417d66d91e06`; protected=false; FOUND, tip not individually examined.
- `open-ended-invention-evolutionary-seed` — tip `c5eeed718a0ece32f2943e3042249f2a5c11b660`; protected=false; FOUND, tip not individually examined.
- `opt/incremental-memory-consolidation` — tip `0926005d5155a52535ed0e760306b26ac2c7a196`; protected=false; FOUND, tip not individually examined.
- `opt/incremental-memory-consolidation-main` — tip `41c4872f34ba842aa85887ecc2dd423baf528550`; protected=false; FOUND, tip not individually examined.
- `opt/incremental-memory-consolidation-v2` — tip `7887ac51fba470d081f399d1adb7fcf39da3454d`; protected=false; FOUND, tip not individually examined.
- `perf/fast-android-sdk-cache-guard` — tip `ac7445345d0796b86ee439e853f832e168479685`; protected=false; FOUND, tip not individually examined.
- `plan/agent-native-mechanisms-final-2026-12-01` — tip `f5d617b2ffad8772bac3261764b1671dae5a70f0`; protected=false; FOUND, tip not individually examined.
- `plan/agent-native-mechanisms-reviewed-2026-12-01` — tip `6c49033592c599372fa9bfc0897ced129c483a86`; protected=false; FOUND, tip not individually examined.
- `plan/continuous-resilience-cognition-efficiency` — tip `ac42480401c46c95484f15fe7979945d90b819ad`; protected=false; FOUND, tip not individually examined.
- `plan/current-main-cross-objective-requirements` — tip `62a7b751228cf97c7bcf79d7c060d1ac517516d6`; protected=false; FOUND, tip not individually examined.
- `plan/integrate-agent-native-mechanisms-2026-12-01` — tip `f5d617b2ffad8772bac3261764b1671dae5a70f0`; protected=false; FOUND, tip not individually examined.
- `plan/live-diagnostic-feedback-loop` — tip `1f732d00248e49483329428e87d945723c871905`; protected=false; FOUND, tip not individually examined.
- `plan/parallel-swarm-execution-model` — tip `a712e2f386a9529d88e078f737d1b41a6d337e61`; protected=false; FOUND, tip not individually examined.
- `plan/self-constructing-brain-2026-12-04` — tip `abff10e3cb094dd547d7ad67820aaf8f6d786eb7`; protected=false; FOUND, tip not individually examined.
- `ralph/wip` — tip `6c9df3cf3e3504a4209de03aea1a5741c6906369`; protected=false; FOUND, tip not individually examined.
- `rebuild/friday-coherent-individual` — tip `40538d40c95bc5e3f98b437974718e46b3166128`; protected=false; FOUND, tip not individually examined.
- `rebuild/friday-independent-life-core` — tip `a5d403bc035b9bd573917aaf35071c0396785407`; protected=false; FOUND, tip not individually examined.
- `rebuild/friday-model-free-development` — tip `673bc5b0feb3f3138abefb77467f4b4379a92f10`; protected=false; FOUND, tip not individually examined.
- `rebuild/friday-unified-input` — tip `8df6dce5bfc7daabd2876daf1d57fbf19060111e`; protected=false; FOUND, tip not individually examined.
- `refactor/personality-control-to-individual` — tip `cb693960fd723c3890d5e0368ead6e0c08c056f2`; protected=false; FOUND, tip not individually examined.
- `release/approve-live-control-ledger-recovery` — tip `21935253e2b9a4475ffe9bd524eca6901e8a3965`; protected=false; FOUND, tip not individually examined.
- `release/one-time-publish-queue-recovery` — tip `755d2c71153ae0e2488f33566e67b7ca679d518f`; protected=false; FOUND, tip not individually examined.
- `release/universal-fabric-model-import-recovery` — tip `e1e5953cf67524d664cb732557cd13179a18eed7`; protected=false; FOUND, tip not individually examined.
- `repair/app-wide-alongside-end-year` — tip `6fc5919e8b61e44534e342983e9e35ff3eef6ff9`; protected=false; FOUND, tip not individually examined.
- `repair/forensic-audit-f01-f14` — tip `175d5b0f42f7d3a1d89a70d1ab0248c7343f1174`; protected=false; FOUND, tip not individually examined.
- `repair/full-app-resilience-audit` — tip `678d21c71effc9bb48b3f4765641f6b4efc1a25f`; protected=false; FOUND, tip not individually examined.
- `repair/full-app-resilience-audit-v2` — tip `62ba455ad46177e433119000b2e3cd58ff773bdb`; protected=false; FOUND, tip not individually examined.
- `repair/full-app-resilience-audit-v3` — tip `e4a65f77813121b2b1004241f73d248e0fbd3fa0`; protected=false; FOUND, tip not individually examined.
- `reports/cloud` — tip `3de93f3afd58446c3c69ffd5030f1b05c0bbc727`; protected=false; FOUND, tip not individually examined.
- `reports/phone` — tip `6a6ee9c38d2e1882fe2f4a6955739783fed930d7`; protected=false; FOUND, tip not individually examined.
- `security/disable-cloud-builder-20261219` — tip `5268ff115e31a5d7375080582a7e3f7103ab88c5`; protected=false; FOUND, tip not individually examined.
- `security/live-control-cross-spawn-audit` — tip `7b932028d1297701f2bbc5cb2daf56bf55889baa`; protected=false; FOUND, tip not individually examined.
- `security/ralph-draft-only-isolated-worker-20261118` — tip `cc6825d6dcc985d8f7fd567858c9406d9a566c44`; protected=false; FOUND, tip not individually examined.
- `security/remove-public-owner-archives-20261118` — tip `3fd2809cce42aa2cee9ed8fa125036e2e7105dc9`; protected=false; FOUND, tip not individually examined.
- `security/remove-unused-actions-write-20261118` — tip `ae2820f5d4b193cc39f320b5b910813be16650ee`; protected=false; FOUND, tip not individually examined.
- `spike/openai-secure-mcp-tunnel-android-20261129` — tip `970fbaaecd8e9342d81fcf3fb542339d53632af3`; protected=false; FOUND, tip not individually examined.
- `test/experience-learning-ablation-restart` — tip `29bc6a0ceb12cf490fb66ddc8fbb5f4eaf5d394e`; protected=false; FOUND, tip not individually examined.
- `test/github-credential-settings-acceptance` — tip `f24c223e82855a67350e4a16f92a3598fffaf549`; protected=false; FOUND, tip not individually examined.
- `test/home-screen-build-repair-acceptance` — tip `3237ee6c834f5a8fbed592111b97777129f34344`; protected=false; FOUND, tip not individually examined.
- `test/individual-goal-continuity-replay` — tip `492f5b0a24b0b48a9cc5ed3944d3c7e618416252`; protected=false; FOUND, tip not individually examined.
- `test/live-objective-ledger-repair-contract` — tip `b4378542544bd80bf933d12e09935a5f0ab57aa0`; protected=false; FOUND, tip not individually examined.
- `test/model-free-outcome-learning-persistence` — tip `d9bb314fe6c8a7f153d22d92d4aa87d99e2dc8f0`; protected=false; FOUND, tip not individually examined.
- `test/sessions-screen-persistence-acceptance` — tip `de889d28153e9cbf2b355965ea311b2b407e70d1`; protected=false; FOUND, tip not individually examined.
- `test/settings-github-read-access-acceptance` — tip `356f456182e70bc0827646e168470da577525135`; protected=false; FOUND, tip not individually examined.
- `test/settings-runtime-toggle-visibility` — tip `dbee17e44ec5cc1d393aefd66b4f95ab85b8277b`; protected=false; FOUND, tip not individually examined.
- `universal-adaptive-model-import-fix` — tip `c7acf4529fb52ab0d0d6f44f4ec554d546fbbe40`; protected=false; FOUND, tip not individually examined.
- `voice/fix-arabic-tts-provider-routing` — tip `c20eb64a4e9576412b3157bc33b225aba9256fe1`; protected=false; FOUND, tip not individually examined.
- `wip/one-3-to-6` — tip `f937b182678ab40e3e8267a3df39d3149f9157f4`; protected=false; FOUND, tip not individually examined.
- `work/adaptive-resource-fabric-2026-12-02` — tip `f99c6175253f7288efee133d0ca6cfd28a2ff50c`; protected=false; FOUND, tip not individually examined.
- `work/adaptive-vram-residency-budget-2026-12-02` — tip `03664558968ef3668b1fb53f0f57ed8d28e48f75`; protected=false; FOUND, tip not individually examined.
- `work/brain-demand-paged-dense-weights` — tip `6e035798f2807ada604e597c5675c99ecc671faf`; protected=false; FOUND, tip not individually examined.
- `work/coupled-friday-seed` — tip `9bff92e6523aafe7e04b93d4b036f4755b1a0033`; protected=false; FOUND, tip not individually examined.
- `work/friday-expert-fabric-metrics-2026-12-02` — tip `8e00bd8779a8a2ca47ac640516b33a3ac5446c08`; protected=false; FOUND, tip not individually examined.
- `work/friday-integrated-core-validation-2026-12-02` — tip `3521b8d7ddc2c72f75d4600f78151c8f57edd8a2`; protected=false; FOUND, tip not individually examined.
- `work/friday-model-operational-learning-2026-12-02` — tip `61cba33a369f13c69a5510978bfed41ad8dfbb4c`; protected=false; FOUND, tip not individually examined.
- `work/friday-model-operational-learning-rebased-2026-12-02` — tip `7b8191de08d58815114b8fe69918a17c8873270a`; protected=false; FOUND, tip not individually examined.
- `work/friday-model-operational-learning-validation-2026-12-02` — tip `7b8191de08d58815114b8fe69918a17c8873270a`; protected=false; FOUND, tip not individually examined.
- `work/friday-native-expert-fabric-2026-12-02` — tip `bb11f004987c35432f9b42116b96dd1831ae3299`; protected=false; FOUND, tip not individually examined.
- `work/friday-persistent-cuda-expert-cache-2026-12-02` — tip `9ae8cb4aed77f177859f3597e5832c6368494db7`; protected=false; FOUND, tip not individually examined.
- `work/friday-persistent-cuda-expert-cache-rebased-2026-12-02` — tip `1417e181086b0bb386a84777f60fc50774e1a625`; protected=false; FOUND, tip not individually examined.
- `work/friday-transformer-decode-core-2026-12-02` — tip `2387a7c5cad6be816c336fa8e4e4d620da9ce1e1`; protected=false; FOUND, tip not individually examined.
- `work/offline-human-core-nano-integration-2026-12-02` — tip `5a0ebda1f42581b8b5df83a3c32cab92840a36a7`; protected=false; FOUND, tip not individually examined.
- `work/owner-pairing-page` — tip `686314b2996dac4b1556dde719b28afb94520db1`; protected=false; FOUND, tip not individually examined.
- `work/phone-first-offline-bootstrap` — tip `8fbe08763b1d15c6b1c4674f658cfc21ad96ecc8`; protected=false; FOUND, tip not individually examined.
- `work/strata-migration-after-operational-learning-2026-12-02` — tip `4d1aae55a57798f2ed065a46b868fa7bb867fcdb`; protected=false; FOUND, tip not individually examined.
- `work/strata-migration-mainline-2026-12-02` — tip `9e714b0ee7eb5ba62f193265a5e633cc2e07d719`; protected=false; FOUND, tip not individually examined.
- `work/unified-process-algorithm-2026-12-02` — tip `ef9a780c3553fb3a848eb186270b7534e151ed52`; protected=false; FOUND, tip not individually examined.
- `work/upa-mainline-2026-12-03` — tip `ca5dc915da383b95564fd3f34ae875d65881db0c`; protected=false; FOUND, tip not individually examined.
- `work/upa-validation-2026-12-02` — tip `ea08d1291f88234d1d00a383b307ea275b71fdd6`; protected=false; FOUND, tip not individually examined.
- `work/venom-durable-continuity-2026-12-02` — tip `d89baa4c667dd7210e0cd3b36d96379093eb7e8c`; protected=false; FOUND, tip not individually examined.
- `work/vision-alignment-first-deliverable` — tip `11c1446f874dd6937e2b47fe7ff2fa0f969021d1`; protected=false; FOUND, tip not individually examined.

### All pull requests (470; pages 1–5 returned)
Counts: 10 open; 460 closed; 302 merged; 158 closed unmerged.
For every PR, metadata is inventoried below. Comment/review bodies are not all read; counts are recorded and selected active PRs have separate detailed audit notes.
- #527 [Remove unreachable proprietary ML Kit vision prototype](https://github.com/mhw77655-hue/Friday/pull/527) — state=open; draft=true; merged=no; head=`fix/remove-unreachable-mlkit-vision-20261219`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-19T04:08:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #526 [security: disable hosted Builder inference under offline-only policy](https://github.com/mhw77655-hue/Friday/pull/526) — state=open; draft=false; merged=no; head=`security/disable-cloud-builder-20261219`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-19T04:12:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #525 [fix: wire production memory forget across all local carriers](https://github.com/mhw77655-hue/Friday/pull/525) — state=open; draft=false; merged=no; head=`fix/production-forget-propagation-20261218`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-19T04:00:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #524 [security: keep private Friday state out of implicit Android backups](https://github.com/mhw77655-hue/Friday/pull/524) — state=open; draft=true; merged=no; head=`fix/private-vault-backup-default-20261218`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-19T03:58:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #523 [feat(inference): demand-page direct dense model weights](https://github.com/mhw77655-hue/Friday/pull/523) — state=open; draft=true; merged=no; head=`work/brain-demand-paged-dense-weights`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-19T03:55:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #522 [Use Android speech dialog as primary voice input route](https://github.com/mhw77655-hue/Friday/pull/522) — state=closed; draft=false; merged=2026-12-17T19:33:35Z; head=`fix/voice-dialog-primary-inline-backup`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-17T19:33:35Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #521 [Give voice recognition natural conversational pause tolerance](https://github.com/mhw77655-hue/Friday/pull/521) — state=closed; draft=false; merged=no; head=`fix/voice-natural-pause-tolerance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-17T19:02:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #520 [fix(voice): make Listen test self-explaining and add system dialog fallback](https://github.com/mhw77655-hue/Friday/pull/520) — state=closed; draft=false; merged=2026-12-17T17:55:52Z; head=`fix/voice-listen-timeline-fallback`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-17T17:55:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #519 [Verify Android system TTS defaults for English and Arabic](https://github.com/mhw77655-hue/Friday/pull/519) — state=closed; draft=false; merged=no; head=`fix/voice-system-default-ci-regression`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-17T02:21:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #518 [Replace voice default with simple Android system speech](https://github.com/mhw77655-hue/Friday/pull/518) — state=closed; draft=false; merged=2026-12-17T00:33:13Z; head=`feature/simple-system-voice-default`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-17T00:33:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #517 [feat(voice): prove microphone audio path with Listen trace](https://github.com/mhw77655-hue/Friday/pull/517) — state=closed; draft=false; merged=2026-12-16T22:34:41Z; head=`fix/listen-trace-prove-mic-audio`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T22:34:41Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #516 [fix(voice): restore VAD fallback and correct speech support diagnostics](https://github.com/mhw77655-hue/Friday/pull/516) — state=closed; draft=false; merged=2026-12-16T18:09:57Z; head=`fix/voice-vad-fallback-and-support-probe`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T18:09:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #515 [fix(live-control): accept current Android inference capabilities](https://github.com/mhw77655-hue/Friday/pull/515) — state=closed; draft=false; merged=2026-12-16T16:40:23Z; head=`fix/live-inspection-v5-inference-capabilities`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T16:40:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #514 [fix(live-control): align v5 inspection schema with voice diagnostics](https://github.com/mhw77655-hue/Friday/pull/514) — state=closed; draft=false; merged=2026-12-16T16:38:24Z; head=`fix/live-inspection-v5-voice-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T16:38:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #513 [fix(voice): persist voice-habitat synthesis and playback failures](https://github.com/mhw77655-hue/Friday/pull/513) — state=closed; draft=false; merged=2026-12-16T06:43:38Z; head=`fix/voice-output-failure-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T06:43:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #512 [fix(voice): retain every local STT fallback failure](https://github.com/mhw77655-hue/Friday/pull/512) — state=closed; draft=false; merged=2026-12-16T06:43:35Z; head=`fix/voice-preserve-all-local-fallback-warnings`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T06:43:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #511 [fix(voice): report real en-US and ar-EG on-device support](https://github.com/mhw77655-hue/Friday/pull/511) — state=closed; draft=false; merged=2026-12-16T07:14:34Z; head=`fix/voice-locale-specific-stt-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T07:14:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #510 [fix(voice): retry asynchronous Android TTS failures](https://github.com/mhw77655-hue/Friday/pull/510) — state=closed; draft=false; merged=2026-12-16T06:43:32Z; head=`fix/voice-async-tts-fallback`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T06:43:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #509 [Fix voice input visibility and isolate system TTS test](https://github.com/mhw77655-hue/Friday/pull/509) — state=closed; draft=false; merged=2026-12-16T05:05:17Z; head=`fix/voice-evidence-and-visible-failures`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T05:05:17Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #508 [feat(vscreen): add scoped display wake lock and idle cleanup](https://github.com/mhw77655-hue/Friday/pull/508) — state=closed; draft=false; merged=2026-12-16T01:27:09Z; head=`feat/vscreen-power-and-idle-lifecycle`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T01:27:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #507 [fix(shizuku): replace stale UserService records before rebinding](https://github.com/mhw77655-hue/Friday/pull/507) — state=closed; draft=false; merged=2026-12-16T00:56:20Z; head=`fix/shizuku-stale-user-service-rebind-main`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T00:56:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #506 [feat(android): enable Friday accessibility through Shizuku](https://github.com/mhw77655-hue/Friday/pull/506) — state=closed; draft=false; merged=2026-12-16T00:18:53Z; head=`feat/shizuku-accessibility-and-display-capture`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-16T00:36:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #504 [fix(live-control): preserve legacy v5 snapshot compatibility](https://github.com/mhw77655-hue/Friday/pull/504) — state=closed; draft=false; merged=2026-12-15T20:46:24Z; head=`fix/live-inspection-v5-backward-compatible-point-count`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:46:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #503 [fix(live-control): align v5 inspection snapshot contract](https://github.com/mhw77655-hue/Friday/pull/503) — state=closed; draft=false; merged=2026-12-15T20:43:02Z; head=`fix/live-inspection-v5-point-embedding-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:43:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #502 [fix(shizuku): replace stale UserService before rebinding](https://github.com/mhw77655-hue/Friday/pull/502) — state=open; draft=false; merged=no; head=`fix/shizuku-stale-user-service-rebind`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:26:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #500 [build: improve Friday packaging without blocking functional delivery](https://github.com/mhw77655-hue/Friday/pull/500) — state=closed; draft=false; merged=2026-12-15T20:24:02Z; head=`fix/release-apk-size-budget-current-main`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:24:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #499 [diag(cognition): sample memory around production turns](https://github.com/mhw77655-hue/Friday/pull/499) — state=closed; draft=false; merged=2026-12-15T20:23:59Z; head=`diag/cognitive-turn-memory-sampling`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:23:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #498 [fix(diagnostics): make failure-to-source traces trustworthy](https://github.com/mhw77655-hue/Friday/pull/498) — state=closed; draft=false; merged=2026-12-15T20:23:55Z; head=`fix/code-trace-stack-frame-deduplication-current-main`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:23:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #497 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/497) — state=closed; draft=false; merged=2026-12-15T20:24:06Z; head=`feat/native-point-embeddings-current-main-2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T20:24:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #496 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/496) — state=closed; draft=true; merged=no; head=`feat/native-point-embeddings-current-main`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T16:08:27Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #495 [feat(voice): trace the production STT-to-reply lifecycle](https://github.com/mhw77655-hue/Friday/pull/495) — state=closed; draft=false; merged=2026-12-15T16:07:48Z; head=`feat/voice-turn-lifecycle-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T16:07:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #494 [fix(ci): prepare embedded OmniRoute in current-main candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/494) — state=closed; draft=false; merged=2026-12-15T15:11:40Z; head=`fix/candidate-sandbox-prepare-omniroute-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T15:11:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #493 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/493) — state=closed; draft=true; merged=no; head=`feat/native-point-embeddings-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T16:05:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #492 [feat(memory): add native POINT embeddings from the warm local model](https://github.com/mhw77655-hue/Friday/pull/492) — state=closed; draft=true; merged=no; head=`feat/native-point-embeddings`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T05:48:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #491 [fix(ci): prepare embedded OmniRoute runtime in candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/491) — state=closed; draft=false; merged=no; head=`fix/candidate-sandbox-prepare-omniroute`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T12:19:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #490 [feat(diagnostics): add bounded cross-process runtime forensic tracing](https://github.com/mhw77655-hue/Friday/pull/490) — state=closed; draft=false; merged=2026-12-15T05:43:09Z; head=`feat/runtime-forensic-tracer`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T05:43:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #489 [fix(shizuku): recover orphaned Friday UserService processes](https://github.com/mhw77655-hue/Friday/pull/489) — state=closed; draft=false; merged=no; head=`fix/shizuku-reap-orphaned-friday-user-services`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T04:58:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #488 [fix(shizuku): contain interrupted shell output reader shutdown](https://github.com/mhw77655-hue/Friday/pull/488) — state=closed; draft=false; merged=no; head=`fix/forensic-f005-shell-reader-io-cancellation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T04:58:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #486 [fix(diagnostics): reconcile imported model inventory counts](https://github.com/mhw77655-hue/Friday/pull/486) — state=closed; draft=false; merged=2026-12-15T05:04:24Z; head=`fix/imported-model-inventory-reconciliation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T05:04:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #485 [fix(models): verify imported GGUF integrity before activation](https://github.com/mhw77655-hue/Friday/pull/485) — state=closed; draft=false; merged=2026-12-15T04:58:27Z; head=`fix/imported-model-integrity-before-load`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T04:58:27Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #483 [Repair Friday 1.0.1463 forensic defects and reconcile acceptance findings](https://github.com/mhw77655-hue/Friday/pull/483) — state=closed; draft=false; merged=2026-12-15T04:57:59Z; head=`fix/forensic-f005-shell-output-reader`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T04:57:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #481 [docs: record verified 1.0.1463 candidate and remaining acceptance gates](https://github.com/mhw77655-hue/Friday/pull/481) — state=closed; draft=false; merged=2026-12-14T23:39:02Z; head=`docs/verified-1463-candidate-and-open-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-14T23:39:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #480 [Report missing on-device semantic embedding capability](https://github.com/mhw77655-hue/Friday/pull/480) — state=closed; draft=false; merged=2026-12-14T14:26:00Z; head=`fix/semantic-embedding-gap-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-14T14:26:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #479 [Fix remaining forensic diagnostics defects](https://github.com/mhw77655-hue/Friday/pull/479) — state=closed; draft=false; merged=2026-12-14T11:52:32Z; head=`fix/antigem-forensic-remnants`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-14T11:52:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #478 [build: improve Friday packaging without blocking functional delivery](https://github.com/mhw77655-hue/Friday/pull/478) — state=closed; draft=false; merged=no; head=`fix/release-apk-size-budget`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T16:18:18Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #477 [docs: record successful post-merge CI verification](https://github.com/mhw77655-hue/Friday/pull/477) — state=closed; draft=false; merged=2026-12-14T03:59:36Z; head=`docs/record-post-merge-ci-49202450410`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-14T03:59:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #476 [Repair forensic audit findings: model diagnostics, process evidence and Live Control lifecycle](https://github.com/mhw77655-hue/Friday/pull/476) — state=closed; draft=false; merged=2026-12-14T03:01:50Z; head=`repair/forensic-audit-f01-f14`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-14T03:01:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #475 [fix(builder): preserve failure evidence and mark fallback turns degraded](https://github.com/mhw77655-hue/Friday/pull/475) — state=closed; draft=true; merged=no; head=`fix/antigem-builder-root-cause`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-14T02:24:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #473 [feat(omniroute): embed Node 24 Android runtime foundation](https://github.com/mhw77655-hue/Friday/pull/473) — state=closed; draft=true; merged=no; head=`feat/omniroute-node-mobile-runtime`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T12:24:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #472 [Embed OmniRoute runtime inside Friday Android APK](https://github.com/mhw77655-hue/Friday/pull/472) — state=closed; draft=false; merged=2026-12-13T15:35:45Z; head=`feat/omniroute-embedded-runtime`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-13T15:35:45Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #471 [test(settings): stabilize first runtime toggle interaction](https://github.com/mhw77655-hue/Friday/pull/471) — state=closed; draft=false; merged=2026-12-13T00:31:34Z; head=`fix/settings-runtime-toggle-instrumentation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-13T00:31:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #470 [feat(antigem): ingest redacted diagnostic reports into Builder](https://github.com/mhw77655-hue/Friday/pull/470) — state=closed; draft=false; merged=2026-12-12T22:18:15Z; head=`feat/antigem-report-builder-ingestion`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-12T22:22:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #468 [Replace Builder local/free-tier dependencies with OmniRoute](https://github.com/mhw77655-hue/Friday/pull/468) — state=closed; draft=false; merged=2026-12-12T16:54:15Z; head=`fix/omniroute-builder-cloud-path`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-12T16:54:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #467 [fix(cognition): repair unadmitted neural turns and resident model selection](https://github.com/mhw77655-hue/Friday/pull/467) — state=closed; draft=false; merged=2026-12-12T09:10:14Z; head=`fix/guard-unadmitted-neural-turns`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-12T09:10:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #466 [fix(memory): keep cognition available when embeddings are offline](https://github.com/mhw77655-hue/Friday/pull/466) — state=closed; draft=false; merged=2026-12-12T06:36:34Z; head=`fix/cognition-memory-retrieval-resilience`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-12T06:36:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #464 [feat(voice): wire production turn lifecycle diagnostics](https://github.com/mhw77655-hue/Friday/pull/464) — state=closed; draft=false; merged=no; head=`feat/voice-turn-lifecycle-production-wiring`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-15T12:24:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #463 [fix(builder): recover superseded objective queue wakeups](https://github.com/mhw77655-hue/Friday/pull/463) — state=closed; draft=false; merged=2026-12-12T21:56:34Z; head=`fix/builder-requeue-next-parent-after-race`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-12T21:56:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #461 [fix(builder): expose cloud decomposition work outcomes](https://github.com/mhw77655-hue/Friday/pull/461) — state=closed; draft=false; merged=2026-12-11T20:33:47Z; head=`fix/builder-work-output-diagnostics-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-11T20:33:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #460 [fix(inference): propagate resolved model identity across IPC](https://github.com/mhw77655-hue/Friday/pull/460) — state=closed; draft=false; merged=2026-12-11T20:05:55Z; head=`fix/inference-resolved-model-identity-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-11T20:05:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #459 [fix(runtime): align model admission and unblock Builder kicks](https://github.com/mhw77655-hue/Friday/pull/459) — state=closed; draft=false; merged=2026-12-11T01:42:04Z; head=`fix/nae-model-admission-reserve-accounting`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-11T01:42:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #458 [fix(ci): align build-only sandbox evidence path](https://github.com/mhw77655-hue/Friday/pull/458) — state=closed; draft=false; merged=2026-12-11T00:11:15Z; head=`fix/build-only-sandbox-contract-path-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-11T00:11:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #456 [fix(builder): enforce build/lint-only candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/456) — state=closed; draft=false; merged=2026-12-11T00:01:09Z; head=`fix/builder-sandbox-build-only-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-11T00:01:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #455 [docs(plan): correct Dec 11 post-merge delivery checkpoint](https://github.com/mhw77655-hue/Friday/pull/455) — state=closed; draft=false; merged=2026-12-10T23:34:20Z; head=`docs/plan-post-merge-correction-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:34:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #454 [Expose Builder follow-up execution in live status](https://github.com/mhw77655-hue/Friday/pull/454) — state=closed; draft=false; merged=2026-12-10T23:27:15Z; head=`fix/builder-followup-work-observability-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:27:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #453 [Fix resident inference admission and verify offline generation](https://github.com/mhw77655-hue/Friday/pull/453) — state=closed; draft=false; merged=2026-12-10T23:32:49Z; head=`fix/resident-model-self-test-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:32:49Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #452 [Use fresh Shizuku CPU telemetry when app procfs is blocked](https://github.com/mhw77655-hue/Friday/pull/452) — state=closed; draft=false; merged=2026-12-10T23:13:33Z; head=`fix/shizuku-cpu-fallback-20261211`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:13:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #450 [Fix Builder cloud worker observability](https://github.com/mhw77655-hue/Friday/pull/450) — state=closed; draft=false; merged=2026-12-10T23:09:00Z; head=`fix/builder-cloud-worker-observability-20261210`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:09:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #449 [fix(model): stop reclaiming resident model for reserve-only pressure](https://github.com/mhw77655-hue/Friday/pull/449) — state=closed; draft=false; merged=2026-12-10T19:08:28Z; head=`fix/resident-reclaim-raw-memory-pressure-2026-12-10`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T19:08:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #448 [fix(builder): route public work to free inference safely](https://github.com/mhw77655-hue/Friday/pull/448) — state=closed; draft=false; merged=2026-12-10T18:14:29Z; head=`fix/ovh-402-not-quota`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T18:14:29Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #447 [fix(builder): repair free-provider marker delegation](https://github.com/mhw77655-hue/Friday/pull/447) — state=closed; draft=false; merged=2026-12-10T17:24:37Z; head=`fix/ovh-free-provider-marker-single`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T17:24:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #446 [feat(builder): add free OVH Olala inference for public tasks](https://github.com/mhw77655-hue/Friday/pull/446) — state=closed; draft=false; merged=2026-12-10T17:20:19Z; head=`feat/ovh-free-builder-reviewed`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T17:20:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #445 [feat(builder): add free OVH inference and reliable signed candidate path](https://github.com/mhw77655-hue/Friday/pull/445) — state=closed; draft=false; merged=no; head=`feat/ovh-free-builder-single`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T17:19:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #443 [fix(model): activate resident GGUF catalog assets in the resident tier](https://github.com/mhw77655-hue/Friday/pull/443) — state=closed; draft=false; merged=2026-12-10T17:01:36Z; head=`fix/resident-catalog-tier-activation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T17:01:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #442 [docs(plan): synchronize packaged delivery plan with canonical roadmap](https://github.com/mhw77655-hue/Friday/pull/442) — state=closed; draft=false; merged=2026-12-10T16:59:40Z; head=`docs/sync-packaged-delivery-plan`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T16:59:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #441 [docs(plan): integrate Microbrain X and adaptive cognition into December delivery](https://github.com/mhw77655-hue/Friday/pull/441) — state=closed; draft=false; merged=2026-12-10T16:55:13Z; head=`docs/december-cognition-roadmap`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T16:55:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #440 [Fix host CPU and memory telemetry sampling](https://github.com/mhw77655-hue/Friday/pull/440) — state=closed; draft=false; merged=2026-12-10T15:44:40Z; head=`fix/host-resource-telemetry-accuracy`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T15:44:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #439 [[skip ci\] Build: move full source audit off the release critical path](https://github.com/mhw77655-hue/Friday/pull/439) — state=closed; draft=false; merged=2026-12-10T07:11:46Z; head=`build/make-source-audit-opt-in`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T07:11:46Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #438 [[skip ci\] Build: make phone acceptance the default](https://github.com/mhw77655-hue/Friday/pull/438) — state=closed; draft=false; merged=2026-12-10T07:05:20Z; head=`build/phone-only-acceptance-default`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T07:05:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #437 [[skip ci\] Builder: permit local planning without GitHub credentials](https://github.com/mhw77655-hue/Friday/pull/437) — state=closed; draft=false; merged=2026-12-10T07:02:58Z; head=`fix/local-builder-planning-without-github`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T07:02:58Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #436 [perf(ci): avoid reinstalling cached Android SDK components](https://github.com/mhw77655-hue/Friday/pull/436) — state=closed; draft=false; merged=2026-12-10T06:50:03Z; head=`perf/fast-android-sdk-cache-guard`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T06:50:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #435 [Fix misleading offline model admission failures](https://github.com/mhw77655-hue/Friday/pull/435) — state=closed; draft=true; merged=no; head=`fix/model-unavailable-reason-20261210`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T05:11:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #434 [Remove Kilo and make Builder GitHub-only](https://github.com/mhw77655-hue/Friday/pull/434) — state=closed; draft=false; merged=2026-12-10T06:10:58Z; head=`fix/builder-github-only-remove-kilo-20261210`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T06:10:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #433 [fix(builder): use Actions API for fine-grained GitHub tokens](https://github.com/mhw77655-hue/Friday/pull/433) — state=closed; draft=false; merged=2026-12-10T04:43:40Z; head=`fix/builder-fine-grained-token-ci-status-20261210`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T04:43:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #432 [fix(environment): activate custom profiles from the Environment screen](https://github.com/mhw77655-hue/Friday/pull/432) — state=closed; draft=false; merged=2026-12-11T19:56:44Z; head=`fix/environment-custom-profile-activation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-11T19:56:49Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #431 [Replace chat/session UI with Presence and restore local neural inference](https://github.com/mhw77655-hue/Friday/pull/431) — state=closed; draft=false; merged=2026-12-10T06:05:32Z; head=`fix/presence-and-resident-inference`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T06:05:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #430 [fix(app): integrate session, settings, conversation, task and video repairs](https://github.com/mhw77655-hue/Friday/pull/430) — state=closed; draft=false; merged=no; head=`fix/session-settings-regression-integration`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:31:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #429 [test(settings): stabilize keep-alive toggle visibility assertion](https://github.com/mhw77655-hue/Friday/pull/429) — state=closed; draft=false; merged=no; head=`test/settings-runtime-toggle-visibility`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T00:22:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #428 [fix(sessions): serialize startup loading and session mutations](https://github.com/mhw77655-hue/Friday/pull/428) — state=closed; draft=false; merged=no; head=`fix/session-manager-initialize-before-mutation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T00:22:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #427 [fix(video): remove direction to hidden unfinished Video Experience](https://github.com/mhw77655-hue/Friday/pull/427) — state=closed; draft=false; merged=no; head=`fix/remove-broken-video-experience-direction`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T00:22:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #426 [fix(conversation): stop calling provider success verified](https://github.com/mhw77655-hue/Friday/pull/426) — state=closed; draft=false; merged=no; head=`fix/conversation-provider-status-label`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T00:22:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #425 [fix(home): distinguish engine readiness from neural model readiness](https://github.com/mhw77655-hue/Friday/pull/425) — state=closed; draft=false; merged=2026-12-10T00:15:43Z; head=`fix/home-engine-vs-model-readiness`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T00:15:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #424 [fix(github): clarify Builder token permission verification](https://github.com/mhw77655-hue/Friday/pull/424) — state=closed; draft=false; merged=2026-12-09T23:55:43Z; head=`fix/github-token-scope-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T23:55:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #423 [feat(models): add owner-confirmed pinned resident model provisioning](https://github.com/mhw77655-hue/Friday/pull/423) — state=closed; draft=false; merged=no; head=`fix/owner-consented-model-provisioning`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-10T23:31:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #422 [fix(model): preserve parsed working-set admission on streamed turns](https://github.com/mhw77655-hue/Friday/pull/422) — state=closed; draft=false; merged=2026-12-09T22:56:39Z; head=`fix/preserve-working-set-on-streamed-turns`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T22:56:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #420 [fix(nae): preserve measured CPU and thermal provenance](https://github.com/mhw77655-hue/Friday/pull/420) — state=closed; draft=false; merged=2026-12-09T22:05:03Z; head=`fix/preserve-nano-resource-measurement-provenance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T22:05:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #419 [docs(plan): finalize Sessions and Settings acceptance evidence](https://github.com/mhw77655-hue/Friday/pull/419) — state=closed; draft=false; merged=2026-12-09T21:18:31Z; head=`docs/finalize-settings-diagnostic-and-release-gate-2026-12-09`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T21:18:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #418 [docs(plan): record Sessions acceptance and current release gate](https://github.com/mhw77655-hue/Friday/pull/418) — state=closed; draft=false; merged=no; head=`docs/sessions-acceptance-and-release-gate-2026-12-09`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T20:45:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #417 [test(settings): isolate Keep Friday alive toggle persistence failure](https://github.com/mhw77655-hue/Friday/pull/417) — state=closed; draft=false; merged=2026-12-09T20:44:50Z; head=`fix/keep-friday-alive-toggle-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T20:44:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #416 [test(sessions): add direct screen persistence acceptance](https://github.com/mhw77655-hue/Friday/pull/416) — state=closed; draft=false; merged=2026-12-09T20:38:29Z; head=`test/sessions-screen-persistence-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T20:38:29Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #415 [test(settings): cover GitHub repository read-access verification](https://github.com/mhw77655-hue/Friday/pull/415) — state=closed; draft=false; merged=2026-12-09T19:00:34Z; head=`test/settings-github-read-access-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T19:00:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #414 [fix(model): make the complete Model Manager page scrollable](https://github.com/mhw77655-hue/Friday/pull/414) — state=closed; draft=false; merged=2026-12-09T18:59:26Z; head=`fix/model-manager-whole-page-scrolling`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T18:59:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #413 [test(settings): verify GitHub credential entry and encrypted persistence](https://github.com/mhw77655-hue/Friday/pull/413) — state=closed; draft=false; merged=2026-12-09T18:43:12Z; head=`test/github-credential-settings-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T18:43:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #412 [test: align CI contract tests with ref-scoped concurrency](https://github.com/mhw77655-hue/Friday/pull/412) — state=closed; draft=false; merged=2026-12-09T17:30:47Z; head=`fix/ci-ref-scoped-concurrency-contract-tests`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T17:30:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #411 [test: add Home navigation and BUILD/REPAIR acceptance coverage](https://github.com/mhw77655-hue/Friday/pull/411) — state=closed; draft=false; merged=2026-12-09T18:17:01Z; head=`test/home-screen-build-repair-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T18:17:01Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #410 [refactor: move response style control into Individual](https://github.com/mhw77655-hue/Friday/pull/410) — state=closed; draft=false; merged=no; head=`refactor/personality-control-to-individual`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T15:15:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #409 [fix: preflight GGUF chat template compatibility](https://github.com/mhw77655-hue/Friday/pull/409) — state=closed; draft=false; merged=no; head=`fix/gguf-chat-template-preflight`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T15:15:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #408 [fix: make task inbox rows open real task details](https://github.com/mhw77655-hue/Friday/pull/408) — state=closed; draft=false; merged=no; head=`fix/task-inbox-detail-navigation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T15:15:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #407 [feat: make alert dismissal actionable](https://github.com/mhw77655-hue/Friday/pull/407) — state=closed; draft=false; merged=no; head=`fix/alerts-dismiss-action`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T15:15:18Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #406 [fix: clarify bundled model preset status](https://github.com/mhw77655-hue/Friday/pull/406) — state=closed; draft=false; merged=2026-12-09T07:04:59Z; head=`fix/model-manager-preset-status`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T07:04:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #405 [fix: make saved session rows open real history](https://github.com/mhw77655-hue/Friday/pull/405) — state=closed; draft=false; merged=2026-12-09T07:45:12Z; head=`fix/sessions-detail-navigation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T07:45:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #404 [docs: integrate whole-app repair into end-of-year delivery](https://github.com/mhw77655-hue/Friday/pull/404) — state=closed; draft=false; merged=no; head=`repair/app-wide-alongside-end-year`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T07:46:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #402 [fix: fail closed when environment activation is incomplete](https://github.com/mhw77655-hue/Friday/pull/402) — state=closed; draft=false; merged=2026-12-09T04:10:07Z; head=`fix/fail-closed-environment-activation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T04:10:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #401 [feat: make Friday Builder provider-neutral and no-cost](https://github.com/mhw77655-hue/Friday/pull/401) — state=closed; draft=false; merged=2026-12-09T03:50:52Z; head=`feat/provider-neutral-builder-cloud-resources`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T03:50:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #400 [fix: report unknown CPU readings as unknown, not 100%](https://github.com/mhw77655-hue/Friday/pull/400) — state=closed; draft=false; merged=2026-12-09T01:07:38Z; head=`fix/never-present-cpu-fallback-as-measured`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T01:07:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #399 [docs: reconcile Dec 9 handset evidence with canonical delivery plan](https://github.com/mhw77655-hue/Friday/pull/399) — state=closed; draft=false; merged=2026-12-09T01:05:42Z; head=`docs/2026-12-09-handset-evidence-reconciliation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T01:05:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #398 [Merge end-year delivery with major-update verification and learning gates](https://github.com/mhw77655-hue/Friday/pull/398) — state=closed; draft=false; merged=2026-12-08T23:49:03Z; head=`docs/merge-year-end-outcome-and-major-update-learning`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T23:49:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #397 [Never cancel an active Friday build when newer work arrives](https://github.com/mhw77655-hue/Friday/pull/397) — state=closed; draft=false; merged=2026-12-09T00:42:24Z; head=`fix/never-cancel-active-builds`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T00:42:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #395 [Wake blocked Builder work from authorization events](https://github.com/mhw77655-hue/Friday/pull/395) — state=closed; draft=false; merged=2026-12-08T23:54:47Z; head=`fix/builder-event-driven-resource-wake`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T23:54:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #394 [Keep Builder tasks resumable while execution resources are unavailable](https://github.com/mhw77655-hue/Friday/pull/394) — state=closed; draft=false; merged=2026-12-08T23:24:13Z; head=`fix/builder-resource-wait-retries`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T23:24:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #392 [fix: expose failure causes in live diagnostics](https://github.com/mhw77655-hue/Friday/pull/392) — state=closed; draft=false; merged=2026-12-09T00:42:54Z; head=`fix/diagnostic-failure-cause-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T00:42:54Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #390 [fix: make CPU and memory diagnostics unambiguous](https://github.com/mhw77655-hue/Friday/pull/390) — state=closed; draft=false; merged=2026-12-08T22:10:22Z; head=`fix/whole-device-resource-semantics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T22:10:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #389 [Keep source-code synthesis in Friday's cloud factory](https://github.com/mhw77655-hue/Friday/pull/389) — state=closed; draft=true; merged=no; head=`fix/cloud-owned-source-generation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T21:18:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #388 [Connect Friday self-study to her durable development-request outbox](https://github.com/mhw77655-hue/Friday/pull/388) — state=closed; draft=false; merged=2026-12-08T21:19:42Z; head=`feat/self-study-durable-development-handoff`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T21:19:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #387 [Make Venom host adaptation recoverable and resource-adaptive](https://github.com/mhw77655-hue/Friday/pull/387) — state=closed; draft=false; merged=2026-12-08T18:26:29Z; head=`feat/venom-adaptive-host-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T18:26:29Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #386 [feat(app): put Friday's self-development controls on the phone](https://github.com/mhw77655-hue/Friday/pull/386) — state=closed; draft=true; merged=no; head=`feat/phone-owned-self-build`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T21:29:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #384 [fix(diagnostics): make Friday telemetry and capability reports truthful](https://github.com/mhw77655-hue/Friday/pull/384) — state=closed; draft=false; merged=2026-12-08T21:26:48Z; head=`fix/cpu-telemetry-validity`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T21:26:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #383 [feat(models): expose imported GGUF memory preflight](https://github.com/mhw77655-hue/Friday/pull/383) — state=closed; draft=false; merged=2026-12-08T21:27:14Z; head=`feat/model-memory-preflight`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T21:27:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #382 [fix(diagnostics): report actual local GGUF runtime readiness](https://github.com/mhw77655-hue/Friday/pull/382) — state=closed; draft=false; merged=2026-12-08T14:36:57Z; head=`fix/local-inference-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T14:36:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #381 [fix(model-manager): clarify native offline model activation](https://github.com/mhw77655-hue/Friday/pull/381) — state=closed; draft=false; merged=2026-12-08T14:36:48Z; head=`fix/model-manager-provider-guidance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T14:36:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #380 [fix(inference): preserve isolated runtime failure diagnostics](https://github.com/mhw77655-hue/Friday/pull/380) — state=closed; draft=false; merged=2026-12-08T14:36:37Z; head=`fix/inference-runtime-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T14:36:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #377 [Route stale connector package scans through cloud workflow](https://github.com/mhw77655-hue/Friday/pull/377) — state=closed; draft=false; merged=2026-12-07T21:17:11Z; head=`fix/legacy-tool-package-scan-bridge`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T21:17:11Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #376 [Patch Live Control dependency and enforce critical audit gate](https://github.com/mhw77655-hue/Friday/pull/376) — state=closed; draft=false; merged=2026-12-07T21:21:57Z; head=`security/live-control-cross-spawn-audit`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T21:21:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #375 [Harden background package inventory persistence and paging](https://github.com/mhw77655-hue/Friday/pull/375) — state=closed; draft=false; merged=2026-12-08T12:54:59Z; head=`fix/device-package-inventory-integrity`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-08T12:54:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #374 [fix(live-control): use dedicated Android package scan operations](https://github.com/mhw77655-hue/Friday/pull/374) — state=closed; draft=false; merged=2026-12-07T20:57:43Z; head=`cloud/device-intelligence-workflow-fix`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T20:57:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #373 [feat(live-control): combine package and resource intelligence](https://github.com/mhw77655-hue/Friday/pull/373) — state=closed; draft=false; merged=2026-12-07T17:17:09Z; head=`cloud/device-intelligence-telemetry`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T17:17:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #372 [feat(live-control): cloud device-intelligence accelerator](https://github.com/mhw77655-hue/Friday/pull/372) — state=closed; draft=false; merged=2026-12-07T17:13:44Z; head=`cloud/device-intelligence-accelerator`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T17:13:44Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #371 [fix(live-control): accept scoped engineering manifest v3 commands](https://github.com/mhw77655-hue/Friday/pull/371) — state=closed; draft=false; merged=2026-12-07T16:37:53Z; head=`fix/engineering-manifest-v3-compat`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T16:37:53Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #370 [fix(live-control): bridge stale package inventory tool schema](https://github.com/mhw77655-hue/Friday/pull/370) — state=closed; draft=false; merged=2026-12-07T16:18:43Z; head=`fix/package-inventory-schema-compat`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T16:18:44Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #369 [feat(device-intelligence): scan installed packages without foreground UI](https://github.com/mhw77655-hue/Friday/pull/369) — state=closed; draft=false; merged=2026-12-07T15:04:05Z; head=`feat/background-device-intelligence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T15:04:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #368 [feat: add adaptive local inference admission and Device Intelligence](https://github.com/mhw77655-hue/Friday/pull/368) — state=closed; draft=false; merged=2026-12-07T05:41:34Z; head=`fmef/gguf-demand-paged-admission`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T05:41:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #367 [perf(inference): dispatch optimized AArch64 worker by device capabilities](https://github.com/mhw77655-hue/Friday/pull/367) — state=closed; draft=false; merged=2026-12-07T04:40:48Z; head=`fmef/arm64-runtime-kernel-dispatch`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T04:40:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #366 [feat: begin Device Intelligence & Recovery on installed source baseline](https://github.com/mhw77655-hue/Friday/pull/366) — state=closed; draft=true; merged=no; head=`frx/device-intelligence-installed-1.0.1178`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-07T04:45:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #365 [Adapt Friday to whole-device resource pressure](https://github.com/mhw77655-hue/Friday/pull/365) — state=closed; draft=true; merged=no; head=`feat/system-load-adaptation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T21:51:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #364 [Unblock Live Control diagnostics and isolate retired bridge storage](https://github.com/mhw77655-hue/Friday/pull/364) — state=closed; draft=false; merged=2026-12-06T17:21:37Z; head=`fix/live-control-bounded-diagnostics-20261206`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T17:21:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #363 [Approve the validated Live Control ledger recovery release](https://github.com/mhw77655-hue/Friday/pull/363) — state=closed; draft=false; merged=2026-12-06T17:00:14Z; head=`release/approve-live-control-ledger-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T17:00:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #362 [Use the Live Control namespace for the engineering event ledger](https://github.com/mhw77655-hue/Friday/pull/362) — state=closed; draft=false; merged=2026-12-06T16:55:52Z; head=`fix/live-control-ledger-storage-root`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T16:55:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #361 [Expose engineering queue health in live inspection snapshots](https://github.com/mhw77655-hue/Friday/pull/361) — state=closed; draft=false; merged=2026-12-06T12:49:03Z; head=`fix/engineering-queue-quarantine-and-telemetry`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T12:49:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #360 [Publish the verified Android command-queue recovery update](https://github.com/mhw77655-hue/Friday/pull/360) — state=closed; draft=false; merged=2026-12-06T11:20:35Z; head=`release/one-time-publish-queue-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T11:20:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #359 [Recover stale Android engineering command inbox entries](https://github.com/mhw77655-hue/Friday/pull/359) — state=closed; draft=false; merged=2026-12-06T11:19:37Z; head=`fix/android-stale-engineering-inbox-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T11:19:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #358 [Complete Live Control transport replacement and remove legacy tunnel build](https://github.com/mhw77655-hue/Friday/pull/358) — state=closed; draft=false; merged=2026-12-06T04:37:06Z; head=`feat/live-control-end-to-end-cleanup`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T04:37:06Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #357 [Superseded — dedicated Live Control transport is already on main](https://github.com/mhw77655-hue/Friday/pull/357) — state=closed; draft=true; merged=no; head=`feat/live-control-android-replacement`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T15:20:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #356 [Fix compile error in Live Control settings (missing dp import)](https://github.com/mhw77655-hue/Friday/pull/356) — state=closed; draft=true; merged=no; head=`fix/live-control-settings-dp-import`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T00:48:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #355 [Publish the verified Live Control background-persistence update](https://github.com/mhw77655-hue/Friday/pull/355) — state=closed; draft=false; merged=no; head=`fix/publish-live-control-persistence-update`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T00:48:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #354 [Keep Live Control tunnel connected while Friday is backgrounded](https://github.com/mhw77655-hue/Friday/pull/354) — state=closed; draft=false; merged=2026-12-06T02:54:24Z; head=`fix/live-control-background-persistence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T02:54:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #353 [fix(mcp): request refresh-token scope for persistent ChatGPT connection](https://github.com/mhw77655-hue/Friday/pull/353) — state=closed; draft=false; merged=2026-12-06T02:14:57Z; head=`fix/friday-mcp-oauth-offline-access`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T02:14:58Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #352 [fix: patch critical cross-spawn dependency in Live Control v2](https://github.com/mhw77655-hue/Friday/pull/352) — state=closed; draft=false; merged=no; head=`fix/friday-live-control-cross-spawn-7.1.2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T02:32:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #351 [Replace Friday inspection relay backend with Live Control v2](https://github.com/mhw77655-hue/Friday/pull/351) — state=closed; draft=false; merged=2026-12-06T01:06:56Z; head=`feat/friday-live-control-bridge-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-06T01:06:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #350 [feat(release): automatically build signed candidates after main CI](https://github.com/mhw77655-hue/Friday/pull/350) — state=closed; draft=false; merged=2026-12-05T23:18:51Z; head=`feat/automatic-signed-candidate-after-main-ci`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T23:18:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #349 [feat(inspection): expose isolated inference runtime truth](https://github.com/mhw77655-hue/Friday/pull/349) — state=closed; draft=false; merged=2026-12-05T23:09:26Z; head=`feat/live-inspection-inference-runtime`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T23:09:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #348 [feat(models): activate trusted multi-file bundles through ModelManager](https://github.com/mhw77655-hue/Friday/pull/348) — state=closed; draft=false; merged=2026-12-05T22:25:15Z; head=`feat/verified-bundle-model-activation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T22:25:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #347 [feat(fabric): add reproducible multi-architecture benchmark harness](https://github.com/mhw77655-hue/Friday/pull/347) — state=closed; draft=false; merged=2026-12-05T22:11:26Z; head=`feat/adaptive-fabric-benchmark-harness`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T22:11:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #346 [feat(models): add verified multi-file bundle vault](https://github.com/mhw77655-hue/Friday/pull/346) — state=closed; draft=false; merged=2026-12-05T21:37:18Z; head=`feat/verified-model-bundle-vault`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T21:37:19Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #345 [feat(inference): expose isolated runtime diagnostics](https://github.com/mhw77655-hue/Friday/pull/345) — state=closed; draft=false; merged=2026-12-05T21:23:38Z; head=`feat/inference-runtime-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T21:23:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #344 [feat(diagnostics): trace durable turn journal postconditions](https://github.com/mhw77655-hue/Friday/pull/344) — state=closed; draft=false; merged=2026-12-05T22:25:07Z; head=`feat/trace-durable-turn-postconditions`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T22:25:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #343 [fix(social): retain curated communication preference summaries](https://github.com/mhw77655-hue/Friday/pull/343) — state=closed; draft=false; merged=2026-12-05T16:35:41Z; head=`fix/persist-curated-communication-preferences`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T16:35:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #342 [fix(voice): extend bounded local speech turns to 30 seconds](https://github.com/mhw77655-hue/Friday/pull/342) — state=closed; draft=false; merged=2026-12-05T16:35:36Z; head=`fix/extend-voice-turn-capture-window`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T16:35:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #341 [fix(voice): bound rolling diagnostic metrics retention](https://github.com/mhw77655-hue/Friday/pull/341) — state=closed; draft=false; merged=2026-12-05T16:20:43Z; head=`fix/bound-voice-metrics-retention`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T16:20:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #340 [fix(social): clamp deviation z scores symmetrically](https://github.com/mhw77655-hue/Friday/pull/340) — state=closed; draft=false; merged=2026-12-05T16:20:37Z; head=`fix/social-deviation-zscore-bounds`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T16:20:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #339 [fix(memory): use safe UUIDs for experience identifiers](https://github.com/mhw77655-hue/Friday/pull/339) — state=closed; draft=false; merged=2026-12-05T16:20:32Z; head=`fix/experience-record-id-entropy`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T16:20:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #338 [fix(memory): rescore deferred experiences during consolidation](https://github.com/mhw77655-hue/Friday/pull/338) — state=closed; draft=false; merged=2026-12-05T16:20:25Z; head=`fix/deferred-memory-reassessment`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T16:20:27Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #337 [Make turn-journal persistence durable and backpressure explicit](https://github.com/mhw77655-hue/Friday/pull/337) — state=closed; draft=false; merged=2026-12-05T15:15:31Z; head=`fix/durable-turn-journal-ack`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T15:15:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #336 [Adapt Edge0 35B assets to Friday's verified model bundle vault](https://github.com/mhw77655-hue/Friday/pull/336) — state=closed; draft=false; merged=2026-12-05T01:27:14Z; head=`feat/edge0-model-asset-catalog-adapter`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T01:27:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #335 [Make parallel swarm execution the default delivery model](https://github.com/mhw77655-hue/Friday/pull/335) — state=closed; draft=false; merged=2026-12-05T00:32:05Z; head=`plan/parallel-swarm-execution-model`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T00:32:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #334 [Test persistent experience learning with an ablation control](https://github.com/mhw77655-hue/Friday/pull/334) — state=closed; draft=false; merged=2026-12-05T00:32:01Z; head=`test/experience-learning-ablation-restart`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T00:32:01Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #333 [Test WorkManager data-sync foreground service contract](https://github.com/mhw77655-hue/Friday/pull/333) — state=closed; draft=false; merged=2026-12-05T00:49:02Z; head=`fix/workmanager-data-sync-contract-tests`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T00:49:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #332 [Add conservative Edge0 Android host compatibility gate](https://github.com/mhw77655-hue/Friday/pull/332) — state=closed; draft=false; merged=2026-12-05T01:27:19Z; head=`feat/edge0-android-host-compatibility-gate`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T01:27:19Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #331 [Test idempotent individual goal continuity replay](https://github.com/mhw77655-hue/Friday/pull/331) — state=closed; draft=false; merged=2026-12-04T23:50:50Z; head=`test/individual-goal-continuity-replay`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T23:50:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #330 [Add privacy-safe voice turn lifecycle evidence](https://github.com/mhw77655-hue/Friday/pull/330) — state=closed; draft=false; merged=2026-12-05T00:31:57Z; head=`feat/voice-turn-lifecycle-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T00:31:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #329 [Add trusted multi-file model bundle manifest validation](https://github.com/mhw77655-hue/Friday/pull/329) — state=closed; draft=false; merged=2026-12-05T00:32:18Z; head=`feat/verified-model-bundle-manifest`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-05T00:32:19Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #328 [Add versioned inference backend capabilities and stream event contract](https://github.com/mhw77655-hue/Friday/pull/328) — state=closed; draft=false; merged=2026-12-04T23:18:57Z; head=`feat/versioned-inference-capabilities`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T23:18:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #327 [Fix concurrent iteration in CognitiveEngine event test](https://github.com/mhw77655-hue/Friday/pull/327) — state=closed; draft=false; merged=2026-12-04T21:44:45Z; head=`fix/cognitive-event-test-snapshot-race`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T21:44:46Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #323 [Plan Friday's self-constructing brain and open-ended cognitive self-organisation](https://github.com/mhw77655-hue/Friday/pull/323) — state=closed; draft=false; merged=2026-12-04T21:44:42Z; head=`plan/self-constructing-brain-2026-12-04`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T21:44:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #322 [Preflight GGUF tensor compatibility before launching Friday's worker](https://github.com/mhw77655-hue/Friday/pull/322) — state=closed; draft=false; merged=2026-12-04T16:23:49Z; head=`feat/preflight-gguf-tensor-compatibility`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T16:23:49Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #321 [Fix v2 inspection model-import schema mismatch](https://github.com/mhw77655-hue/Friday/pull/321) — state=closed; draft=false; merged=2026-12-04T15:49:31Z; head=`fix/inspection-v2-model-import-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T15:49:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #320 [Keep canonical and packaged delivery plan aligned with merged work](https://github.com/mhw77655-hue/Friday/pull/320) — state=closed; draft=true; merged=no; head=`docs/record-nae-merge-and-reflection-gate`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T16:23:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #319 [Add source-grounded provisional reflection gate for Friday](https://github.com/mhw77655-hue/Friday/pull/319) — state=closed; draft=false; merged=2026-12-04T15:49:27Z; head=`feat/source-grounded-character-reflection-gate`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T15:49:27Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #318 [Make Nano Adaptive Environment evidence snapshots crash-safe](https://github.com/mhw77655-hue/Friday/pull/318) — state=closed; draft=false; merged=2026-12-04T15:13:49Z; head=`fix/atomic-nae-evidence-persistence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T15:13:49Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #317 [Promote repeated verified capability outcomes into Friday's learning](https://github.com/mhw77655-hue/Friday/pull/317) — state=closed; draft=false; merged=2026-12-04T14:59:51Z; head=`feat/promote-verified-capability-learning`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T14:59:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #316 [Retrieve Friday character evidence by relevance and recency](https://github.com/mhw77655-hue/Friday/pull/316) — state=closed; draft=false; merged=2026-12-04T14:59:36Z; head=`feat/relevance-ranked-character-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T14:59:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #315 [Serialize acknowledgement TTS preloads to prevent Binder exhaustion](https://github.com/mhw77655-hue/Friday/pull/315) — state=closed; draft=false; merged=2026-12-04T13:56:03Z; head=`fix/serialize-ack-tts-preloads`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T13:56:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #314 [Add risk-aware parallel diagnostic experiment selection](https://github.com/mhw77655-hue/Friday/pull/314) — state=closed; draft=false; merged=2026-12-04T06:43:53Z; head=`feat/active-diagnostic-experiment-selection`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T06:43:53Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #313 [Persist UPA execution evidence across Friday sessions](https://github.com/mhw77655-hue/Friday/pull/313) — state=closed; draft=false; merged=2026-12-04T06:43:45Z; head=`feat/upa-durable-evidence-trace`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T06:43:45Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #312 [Preserve exact GGUF load failures across isolated inference](https://github.com/mhw77655-hue/Friday/pull/312) — state=closed; draft=false; merged=2026-12-04T06:43:36Z; head=`fix/imported-model-load-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T06:43:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #311 [Keep owner-enabled Friday inspection connected in background](https://github.com/mhw77655-hue/Friday/pull/311) — state=closed; draft=false; merged=2026-12-04T04:51:50Z; head=`fix/keep-owner-enabled-inspection-live-in-background`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T04:51:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #310 [Start evidence-grounded Friday character development in the live turn path](https://github.com/mhw77655-hue/Friday/pull/310) — state=closed; draft=false; merged=2026-12-04T04:51:25Z; head=`milestone-2-grounded-character-state`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T04:51:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #309 [Keep owner-enabled live inspection connected while Friday is active](https://github.com/mhw77655-hue/Friday/pull/309) — state=closed; draft=false; merged=2026-12-04T02:52:34Z; head=`fix/live-inspection-renewable-consent-lease`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T03:11:01Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #308 [Align end-year plan with full human Friday and repair offline model activation](https://github.com/mhw77655-hue/Friday/pull/308) — state=closed; draft=false; merged=2026-12-04T03:25:50Z; head=`end-year-human-individual-2027-aligned`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T03:25:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #307 [P0: add model-neutral GGUF inspection and local import](https://github.com/mhw77655-hue/Friday/pull/307) — state=closed; draft=false; merged=2026-12-04T00:38:04Z; head=`fix/universal-gguf-import`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-04T00:38:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #306 [P0: fix Android model import and unblock diagnostic handoff](https://github.com/mhw77655-hue/Friday/pull/306) — state=closed; draft=false; merged=2026-12-03T22:30:08Z; head=`fix/real-gguf-import-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T22:30:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #305 [Route ordinary offline turns through available local models](https://github.com/mhw77655-hue/Friday/pull/305) — state=closed; draft=false; merged=2026-12-03T16:36:04Z; head=`fix/offline-model-turn-routing`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T16:36:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #304 [Align direct Android tunnel with privacy-bounded inspection v2](https://github.com/mhw77655-hue/Friday/pull/304) — state=closed; draft=false; merged=2026-12-03T14:58:26Z; head=`fix/direct-tunnel-inspection-v2-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T14:58:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #303 [Align direct Android tunnel with privacy-bounded inspection v2](https://github.com/mhw77655-hue/Friday/pull/303) — state=closed; draft=true; merged=no; head=`fix/direct-tunnel-inspection-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T14:22:11Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #302 [Align live inspection bridge with current privacy-bounded snapshot](https://github.com/mhw77655-hue/Friday/pull/302) — state=closed; draft=true; merged=no; head=`fix/live-inspection-snapshot-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T14:19:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #301 [Fix model importer self-deadlock after SHA-256 verification](https://github.com/mhw77655-hue/Friday/pull/301) — state=closed; draft=true; merged=no; head=`fix/model-import-reentrant-vault-lock`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T14:16:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #300 [Friday integrated update: model repair, universal fabric, live inspection and targeted fixes](https://github.com/mhw77655-hue/Friday/pull/300) — state=closed; draft=false; merged=2026-12-03T07:22:27Z; head=`universal-adaptive-model-import-fix`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T07:22:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #299 [Add live Friday diagnostic feedback loop to delivery plan](https://github.com/mhw77655-hue/Friday/pull/299) — state=closed; draft=false; merged=no; head=`plan/live-diagnostic-feedback-loop`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T06:33:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #298 [Integrate Unified Process Algorithm into Friday's production turn path](https://github.com/mhw77655-hue/Friday/pull/298) — state=closed; draft=false; merged=2026-12-03T01:04:09Z; head=`work/upa-mainline-2026-12-03`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-03T01:04:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #297 [Integrate offline Human Friday core and Unified Process Algorithm](https://github.com/mhw77655-hue/Friday/pull/297) — state=closed; draft=false; merged=no; head=`work/upa-validation-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T03:05:54Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #296 [Validate and harden the Unified Process Algorithm](https://github.com/mhw77655-hue/Friday/pull/296) — state=closed; draft=false; merged=no; head=`work/upa-validation-2026-12-02`; base=`work/offline-human-core-nano-integration-2026-12-02`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T20:59:54Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #295 [Integrate the Unified Process Algorithm into Friday's human turn path](https://github.com/mhw77655-hue/Friday/pull/295) — state=closed; draft=false; merged=2026-12-02T20:50:19Z; head=`work/unified-process-algorithm-2026-12-02`; base=`work/offline-human-core-nano-integration-2026-12-02`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T20:50:19Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #294 [Enforce offline human core and isolate machine-side Strata](https://github.com/mhw77655-hue/Friday/pull/294) — state=closed; draft=false; merged=no; head=`work/offline-human-core-nano-integration-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T03:05:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #293 [Adapt persistent CUDA expert residency to live VRAM pressure](https://github.com/mhw77655-hue/Friday/pull/293) — state=closed; draft=false; merged=2026-12-02T20:01:59Z; head=`work/adaptive-vram-residency-budget-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T20:01:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #292 [Move Friday inference to Strata and preserve the unified core](https://github.com/mhw77655-hue/Friday/pull/292) — state=closed; draft=false; merged=no; head=`work/strata-migration-after-operational-learning-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T03:05:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #291 [Move Friday inference to Strata and preserve the unified core](https://github.com/mhw77655-hue/Friday/pull/291) — state=closed; draft=false; merged=no; head=`work/strata-migration-mainline-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T17:57:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #290 [Validate persistent model-operation learning and update retry-state fix](https://github.com/mhw77655-hue/Friday/pull/290) — state=closed; draft=false; merged=2026-12-02T17:33:48Z; head=`work/friday-model-operational-learning-validation-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T17:33:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #289 [Add persistent CUDA expert residency and accurate prefetch metrics](https://github.com/mhw77655-hue/Friday/pull/289) — state=closed; draft=false; merged=2026-12-02T15:23:55Z; head=`work/friday-persistent-cuda-expert-cache-rebased-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T15:23:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #288 [Add persistent model-operation learning and model-free routing](https://github.com/mhw77655-hue/Friday/pull/288) — state=closed; draft=false; merged=no; head=`work/friday-model-operational-learning-rebased-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T16:56:29Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #287 [Add persistent model-operation learning and model-free routing](https://github.com/mhw77655-hue/Friday/pull/287) — state=closed; draft=true; merged=no; head=`work/friday-model-operational-learning-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T14:19:53Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #286 [Add Friday's reference transformer decoder core](https://github.com/mhw77655-hue/Friday/pull/286) — state=closed; draft=false; merged=2026-12-02T14:18:13Z; head=`work/friday-transformer-decode-core-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T14:18:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #285 [Improve expert paging metrics and persistent CUDA residency](https://github.com/mhw77655-hue/Friday/pull/285) — state=closed; draft=true; merged=no; head=`work/friday-persistent-cuda-expert-cache-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T14:21:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #284 [Add bounded persistent CUDA expert residency](https://github.com/mhw77655-hue/Friday/pull/284) — state=closed; draft=true; merged=no; head=`work/friday-persistent-cuda-expert-cache-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T13:30:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #283 [Make expert-prefetch metrics reflect successful reuse](https://github.com/mhw77655-hue/Friday/pull/283) — state=closed; draft=true; merged=no; head=`work/friday-expert-fabric-metrics-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T13:30:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #282 [Build Friday-native adaptive resource and expert runtime](https://github.com/mhw77655-hue/Friday/pull/282) — state=closed; draft=false; merged=2026-12-02T13:24:37Z; head=`work/friday-native-expert-fabric-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T13:24:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #281 [Validate Friday Strata core and human cognitive-emotional integration](https://github.com/mhw77655-hue/Friday/pull/281) — state=closed; draft=false; merged=no; head=`work/friday-integrated-core-validation-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T03:29:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #280 [Transform Friday app around Strata cloud inference and adaptive memory fabric](https://github.com/mhw77655-hue/Friday/pull/280) — state=closed; draft=false; merged=no; head=`work/adaptive-resource-fabric-2026-12-02`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T16:56:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #279 [Build the human Friday core without network-backed conversation](https://github.com/mhw77655-hue/Friday/pull/279) — state=closed; draft=true; merged=no; head=`human-friday-core-network-boundary`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T03:07:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #278 [fix: fail-closed environment activation and policy enforcement](https://github.com/mhw77655-hue/Friday/pull/278) — state=closed; draft=true; merged=no; head=`fix/environment-policy-activation-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-09T04:10:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #277 [feat: add exact-target one-shot approval consumption](https://github.com/mhw77655-hue/Friday/pull/277) — state=open; draft=true; merged=no; head=`feat/exact-target-one-shot-approval-current-main`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:06:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #276 [ci/test: harden Sentinel, Android, recovery and action evidence](https://github.com/mhw77655-hue/Friday/pull/276) — state=open; draft=true; merged=no; head=`fix/sentinel-nightly-and-settings-fixture`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:05:49Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #275 [Connect Friday Hybrid cloud intelligence to live conversation](https://github.com/mhw77655-hue/Friday/pull/275) — state=closed; draft=false; merged=2026-12-02T00:07:20Z; head=`feat/friday-cloud-conversation-verified`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:07:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #274 [Connect cloud intelligence to Friday's live conversation](https://github.com/mhw77655-hue/Friday/pull/274) — state=closed; draft=true; merged=no; head=`feat/friday-cloud-conversation-provider`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T22:43:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #273 [Publish resolved failure state before recovery success events](https://github.com/mhw77655-hue/Friday/pull/273) — state=closed; draft=false; merged=2026-12-01T21:45:15Z; head=`codex/recovery-state-publication-order`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T21:45:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #272 [Expose owner-controlled runtime service state in engineering inventory](https://github.com/mhw77655-hue/Friday/pull/272) — state=closed; draft=false; merged=2026-12-01T21:45:25Z; head=`codex/runtime-service-inventory`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T21:45:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #267 [Unblock read-only engineering diagnostics without mutation approval](https://github.com/mhw77655-hue/Friday/pull/267) — state=closed; draft=false; merged=2026-12-01T22:01:26Z; head=`codex/read-only-engineering-observability`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T22:01:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #265 [Add manifest-bound MCP capability contract](https://github.com/mhw77655-hue/Friday/pull/265) — state=closed; draft=false; merged=2026-12-01T18:19:46Z; head=`feat/oracle-mcp-contract-20261201`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T18:19:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #264 [Allow Builder status and kick in typed MCP command bridge](https://github.com/mhw77655-hue/Friday/pull/264) — state=closed; draft=false; merged=2026-12-01T14:28:05Z; head=`fix/allow-builder-commands-in-go-bridge`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T14:28:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #263 [Map six agent-native mechanisms into Friday's existing objectives](https://github.com/mhw77655-hue/Friday/pull/263) — state=closed; draft=false; merged=2026-12-01T15:27:21Z; head=`plan/agent-native-mechanisms-reviewed-2026-12-01`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T15:27:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #262 [Map six agent-native mechanisms into Friday's existing objectives](https://github.com/mhw77655-hue/Friday/pull/262) — state=closed; draft=false; merged=no; head=`plan/agent-native-mechanisms-final-2026-12-01`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T14:13:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #261 [Map six agent-native mechanisms into Friday's existing objectives](https://github.com/mhw77655-hue/Friday/pull/261) — state=closed; draft=false; merged=no; head=`plan/integrate-agent-native-mechanisms-2026-12-01`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T14:13:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #260 [Integrate Builder control and live model/voice readiness](https://github.com/mhw77655-hue/Friday/pull/260) — state=closed; draft=false; merged=2026-12-01T13:27:14Z; head=`delivery/builder-runtime-readiness-integration`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T13:27:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #259 [Treat resident inference as unavailable when its isolated process dies](https://github.com/mhw77655-hue/Friday/pull/259) — state=closed; draft=false; merged=no; head=`inference/report-live-backend-availability-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:56:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #258 [Expose Builder readiness and an owner-authorized queue trigger](https://github.com/mhw77655-hue/Friday/pull/258) — state=closed; draft=false; merged=no; head=`builder/remote-status-and-kick-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:56:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #257 [Expose Builder readiness and an owner-authorized queue trigger](https://github.com/mhw77655-hue/Friday/pull/257) — state=closed; draft=false; merged=no; head=`builder/remote-status-and-kick`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:47:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #256 [Treat resident inference as unavailable when its isolated process dies](https://github.com/mhw77655-hue/Friday/pull/256) — state=closed; draft=false; merged=no; head=`inference/report-live-backend-availability`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:50:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #255 [Wake the Builder queue immediately after background authorization](https://github.com/mhw77655-hue/Friday/pull/255) — state=closed; draft=false; merged=no; head=`builder/wake-objective-executor-on-consent`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:55:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #254 [Expose real voice and speech readiness in safe inspection snapshots](https://github.com/mhw77655-hue/Friday/pull/254) — state=closed; draft=false; merged=no; head=`diagnostics/expose-live-voice-readiness-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:33:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #253 [Expose real voice and speech readiness in safe inspection snapshots](https://github.com/mhw77655-hue/Friday/pull/253) — state=closed; draft=false; merged=no; head=`diagnostics/expose-live-voice-readiness`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:27:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #252 [Route Arabic speech to Friday's Arabic TTS provider](https://github.com/mhw77655-hue/Friday/pull/252) — state=closed; draft=false; merged=no; head=`voice/fix-arabic-tts-provider-routing`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:32:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #251 [Make identity development evidence-gated and restart-durable](https://github.com/mhw77655-hue/Friday/pull/251) — state=closed; draft=false; merged=2026-12-01T12:25:11Z; head=`evolution/wire-continuity-law-into-persona`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:25:11Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #250 [Record verified December 1 engineering baseline](https://github.com/mhw77655-hue/Friday/pull/250) — state=closed; draft=false; merged=no; head=`engineering/2026-12-01-evidence-handoff`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T12:59:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #249 [Make Friday's engineering model status reflect real availability](https://github.com/mhw77655-hue/Friday/pull/249) — state=closed; draft=false; merged=2026-12-01T04:02:58Z; head=`fix/truthful-model-engineering-status`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T04:02:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #248 [Make Friday's updater resume interrupted APK downloads](https://github.com/mhw77655-hue/Friday/pull/248) — state=closed; draft=false; merged=2026-12-01T04:55:16Z; head=`fix/resumable-updater-downloads`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T04:55:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #247 [Fix cross-runtime Friday engineering command digest](https://github.com/mhw77655-hue/Friday/pull/247) — state=closed; draft=false; merged=2026-12-01T02:38:00Z; head=`fix/engineering-command-digest-canonicalization`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T02:38:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #246 [Use existing Friday tools as a typed engineering command transport](https://github.com/mhw77655-hue/Friday/pull/246) — state=closed; draft=false; merged=2026-12-01T00:15:00Z; head=`feat/friday-legacy-command-transport-final`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T00:15:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #245 [Keep Friday engineering commands compatible with frozen MCP tool catalogues](https://github.com/mhw77655-hue/Friday/pull/245) — state=closed; draft=false; merged=no; head=`feat/friday-legacy-command-transport`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T00:04:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #244 [Add owner-authorized Friday engineering command plane](https://github.com/mhw77655-hue/Friday/pull/244) — state=closed; draft=false; merged=2026-11-30T23:59:12Z; head=`feat/friday-engineering-command-plane-final`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T23:59:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #243 [Add owner-authorized Friday engineering command plane](https://github.com/mhw77655-hue/Friday/pull/243) — state=closed; draft=false; merged=no; head=`feat/friday-engineering-command-plane`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T23:58:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #242 [Expand Friday's direct MCP engineering inventory](https://github.com/mhw77655-hue/Friday/pull/242) — state=closed; draft=false; merged=2026-11-30T23:24:45Z; head=`feat/friday-engineering-control-plane-v1`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T23:24:45Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #241 [Expose Friday diagnostics and capabilities through MCP](https://github.com/mhw77655-hue/Friday/pull/241) — state=closed; draft=false; merged=2026-11-30T22:15:22Z; head=`feat/friday-chatgpt-observability`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T22:15:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #240 [Make Friday tunnel setup simpler and retry-safe](https://github.com/mhw77655-hue/Friday/pull/240) — state=closed; draft=false; merged=2026-11-30T20:10:40Z; head=`fix/friday-tunnel-setup-friction`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T20:10:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #239 [Make the Android tunnel JNI smoke tests mandatory](https://github.com/mhw77655-hue/Friday/pull/239) — state=closed; draft=false; merged=2026-11-30T19:08:44Z; head=`fix/tunnel-emulator-gate`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T19:08:44Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #238 [Complete Friday's OpenAI tunnel identity, workspace association and diagnostics](https://github.com/mhw77655-hue/Friday/pull/238) — state=closed; draft=false; merged=2026-11-30T16:16:08Z; head=`fix/direct-tunnel-diagnostics`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T16:16:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #237 [Clear stale updater progress notifications on state transitions](https://github.com/mhw77655-hue/Friday/pull/237) — state=closed; draft=false; merged=no; head=`fix/updater-notification-cleanup-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T13:00:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #236 [Expose Friday's local task inbox through the direct ChatGPT tunnel](https://github.com/mhw77655-hue/Friday/pull/236) — state=closed; draft=false; merged=2026-11-30T12:55:22Z; head=`feat/direct-tunnel-task-inbox-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-30T12:55:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #235 [Make updater recovery truthful after ambiguous installer commits](https://github.com/mhw77655-hue/Friday/pull/235) — state=closed; draft=false; merged=2026-11-29T15:16:20Z; head=`fix/updater-ambiguous-shizuku-commit-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T15:16:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #232 [Redact forgotten plaintext from superseded memory graph history](https://github.com/mhw77655-hue/Friday/pull/232) — state=closed; draft=false; merged=2026-11-29T13:21:12Z; head=`fix/jvm-memory-graph-forget-parity-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T13:21:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #231 [Bring direct Android inspection tunnel onto current main with live updater evidence](https://github.com/mhw77655-hue/Friday/pull/231) — state=closed; draft=false; merged=2026-11-29T15:04:50Z; head=`feat/direct-tunnel-mainline-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T15:04:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #230 [Add project-wide Sentinel capability and persistence inventory](https://github.com/mhw77655-hue/Friday/pull/230) — state=closed; draft=false; merged=2026-11-29T15:03:50Z; head=`feat/sentinel-inventory-mainline-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T15:03:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #229 [Connect Friday's Android diagnostics to a direct OpenAI MCP tunnel](https://github.com/mhw77655-hue/Friday/pull/229) — state=closed; draft=false; merged=no; head=`feat/direct-friday-inspection-tunnel-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T02:14:18Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #228 [Fix Friday update timeout and expose live install progress](https://github.com/mhw77655-hue/Friday/pull/228) — state=closed; draft=false; merged=2026-11-29T12:35:52Z; head=`fix/update-timeout-progress-observability-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T12:35:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #227 [Make ChatGPT task proposal retries idempotent](https://github.com/mhw77655-hue/Friday/pull/227) — state=closed; draft=false; merged=2026-11-29T11:41:22Z; head=`fix/task-ingress-idempotency-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T11:41:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #226 [Make ChatGPT task proposal retries idempotent](https://github.com/mhw77655-hue/Friday/pull/226) — state=closed; draft=false; merged=no; head=`feat/friday-bounded-task-ingress-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T11:07:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #225 [Prototype Android-hosted OpenAI Secure MCP Tunnel](https://github.com/mhw77655-hue/Friday/pull/225) — state=closed; draft=false; merged=2026-11-29T11:41:30Z; head=`spike/openai-secure-mcp-tunnel-android-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T11:41:30Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #224 [Add bounded ChatGPT task ingress and local status tools](https://github.com/mhw77655-hue/Friday/pull/224) — state=closed; draft=false; merged=2026-11-29T11:04:21Z; head=`feat/friday-bounded-task-ingress-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T11:04:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #223 [Expose Friday's validated capability manifest through MCP](https://github.com/mhw77655-hue/Friday/pull/223) — state=closed; draft=false; merged=2026-11-29T10:47:10Z; head=`feat/friday-capability-discovery-mcp-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T10:47:11Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #222 [Fix Compose interaction and conversation draft reliability](https://github.com/mhw77655-hue/Friday/pull/222) — state=closed; draft=false; merged=2026-11-29T10:47:07Z; head=`fix/compose-interaction-reliability-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T10:47:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #221 [Make local approval decisions atomic and expiry-safe](https://github.com/mhw77655-hue/Friday/pull/221) — state=closed; draft=false; merged=2026-12-02T00:00:58Z; head=`fix/approval-queue-atomic-expiry-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:00:58Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #220 [Integrate private ChatGPT task worker and encrypted result recovery](https://github.com/mhw77655-hue/Friday/pull/220) — state=closed; draft=false; merged=no; head=`integrate/private-chatgpt-worker-mainline-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T23:13:37Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #219 [Add exact-target one-shot approval consumption for Android package actions](https://github.com/mhw77655-hue/Friday/pull/219) — state=closed; draft=false; merged=no; head=`feat/canta-exact-approval-binding-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:02:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #218 [Integrate Shizuku memory-pressure telemetry on current mainline](https://github.com/mhw77655-hue/Friday/pull/218) — state=closed; draft=false; merged=2026-11-29T02:15:08Z; head=`integrate/shizuku-memory-mainline-20261129`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T02:15:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #216 [Feed Shizuku PSI and OOM telemetry into Friday's resource governor](https://github.com/mhw77655-hue/Friday/pull/216) — state=closed; draft=true; merged=no; head=`feat/shizuku-memory-pressure-governor`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T23:07:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #215 [Add a read-only per-package AppOps audit through Shizuku](https://github.com/mhw77655-hue/Friday/pull/215) — state=closed; draft=false; merged=2026-11-28T23:02:46Z; head=`feat/shizuku-appops-audit`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T23:02:46Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #214 [Add Shizuku device-health and system-service discovery capabilities](https://github.com/mhw77655-hue/Friday/pull/214) — state=closed; draft=false; merged=2026-11-28T22:27:04Z; head=`feat/shizuku-package-inventory-capability`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T22:27:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #213 [Recover Friday's Shizuku UserService binding without manual reconnect](https://github.com/mhw77655-hue/Friday/pull/213) — state=closed; draft=false; merged=2026-11-28T22:27:51Z; head=`feat/shizuku-client-rebind-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T22:27:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #212 [Use trusted HTTPS for Android MockWebServer instrumentation](https://github.com/mhw77655-hue/Friday/pull/212) — state=closed; draft=false; merged=2026-11-28T21:17:33Z; head=`fix/androidtest-mockwebserver-https`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T21:17:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #211 [Prevent false-positive Shizuku screen-capture verification](https://github.com/mhw77655-hue/Friday/pull/211) — state=closed; draft=false; merged=2026-11-28T22:27:35Z; head=`fix/shizuku-screenscape-verification`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T22:27:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #210 [Query installed apps through Shizuku's direct Package Manager Binder](https://github.com/mhw77655-hue/Friday/pull/210) — state=closed; draft=false; merged=2026-11-28T22:26:42Z; head=`feat/shizuku-package-manager-binder`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T22:26:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #209 [Add a verified Shizuku system-service Binder discovery probe](https://github.com/mhw77655-hue/Friday/pull/209) — state=closed; draft=true; merged=2026-11-28T22:26:15Z; head=`feat/shizuku-system-service-probe`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T22:26:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #207 [Expand Shizuku into a verified local device capability](https://github.com/mhw77655-hue/Friday/pull/207) — state=closed; draft=false; merged=2026-11-28T22:25:10Z; head=`feat/shizuku-capability-fabric-package-inventory`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T22:25:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #206 [Prove Friday's production-path experience transfer with ablation](https://github.com/mhw77655-hue/Friday/pull/206) — state=closed; draft=false; merged=2026-11-29T02:15:21Z; head=`feat/production-path-causal-learning-proof`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T02:15:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #205 [Make background Builder task recovery idempotent](https://github.com/mhw77655-hue/Friday/pull/205) — state=closed; draft=false; merged=2026-11-28T23:06:19Z; head=`feat/autonomous-chatgpt-task-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T23:06:19Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #202 [Harden ChatGPT MCP OAuth metadata and challenges](https://github.com/mhw77655-hue/Friday/pull/202) — state=closed; draft=false; merged=2026-11-28T04:10:47Z; head=`fix/chatgpt-mcp-auth-metadata`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T04:10:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #201 [Add a private owner pairing-code page for live inspection](https://github.com/mhw77655-hue/Friday/pull/201) — state=closed; draft=false; merged=2026-11-28T03:49:55Z; head=`work/owner-pairing-page`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T03:49:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #199 [Clarify Friday's agent task channel as task exchange, not chat](https://github.com/mhw77655-hue/Friday/pull/199) — state=closed; draft=false; merged=2026-11-28T00:51:39Z; head=`feat/agent-task-channel-terminology`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T00:51:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #198 [Integrate Friday GitHub task relay and Android inbox](https://github.com/mhw77655-hue/Friday/pull/198) — state=closed; draft=false; merged=2026-11-28T00:37:03Z; head=`feat/github-task-relay-integrated`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T00:37:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #197 [Add owner-approved private ChatGPT task worker](https://github.com/mhw77655-hue/Friday/pull/197) — state=closed; draft=false; merged=no; head=`feat/private-chatgpt-task-worker`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T23:13:35Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #196 [Begin hybrid AMOLED presence visual upgrade](https://github.com/mhw77655-hue/Friday/pull/196) — state=closed; draft=true; merged=no; head=`feat/hybrid-amoled-presence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T10:55:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #195 [Add Friday public GitHub collaboration controls and reply polling](https://github.com/mhw77655-hue/Friday/pull/195) — state=closed; draft=true; merged=no; head=`feat/friday-agent-relay-app-integration`; base=`feat/friday-github-task-relay`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T03:37:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #194 [Add durable GitHub task-thread transport for Friday agent collaboration](https://github.com/mhw77655-hue/Friday/pull/194) — state=closed; draft=true; merged=no; head=`feat/friday-github-task-relay`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-29T03:37:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #193 [Fix recycled Messenger request race in isolated inference service](https://github.com/mhw77655-hue/Friday/pull/193) — state=closed; draft=false; merged=2026-11-27T20:57:26Z; head=`fix/inference-messenger-message-recycling`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-27T20:57:26Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #185 [Glass UI refresh, compact Settings, and verifiable ChatGPT connection](https://github.com/mhw77655-hue/Friday/pull/185) — state=closed; draft=false; merged=2026-11-27T20:42:36Z; head=`feat/glass-settings-chatgpt-connection`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-27T20:42:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #183 [Fix Friday's existing voice playback and speech recognition path](https://github.com/mhw77655-hue/Friday/pull/183) — state=closed; draft=false; merged=2026-11-27T17:30:38Z; head=`fix/voice-output-playback-and-stt-fallback`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-27T17:30:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #182 [Exercise the durable live candidate-to-repair ledger path](https://github.com/mhw77655-hue/Friday/pull/182) — state=closed; draft=false; merged=2026-11-27T16:57:17Z; head=`test/live-objective-ledger-repair-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-27T16:57:17Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #181 [Make the exact-candidate instrumented sandbox reusable and verifiable](https://github.com/mhw77655-hue/Friday/pull/181) — state=closed; draft=false; merged=2026-11-27T16:00:28Z; head=`feat/reusable-instrumented-sandbox-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-27T16:00:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #180 [Exercise the reusable instrumented candidate sandbox on main](https://github.com/mhw77655-hue/Friday/pull/180) — state=closed; draft=false; merged=no; head=`feat/candidate-sandbox-instrumented-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T05:55:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #179 [Route failed emulator checks through an instrumented candidate sandbox](https://github.com/mhw77655-hue/Friday/pull/179) — state=closed; draft=false; merged=2026-11-26T23:09:09Z; head=`feat/builder-profile-aware-instrumented-sandbox`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T23:09:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #178 [Classify candidate failures before autonomous repair](https://github.com/mhw77655-hue/Friday/pull/178) — state=closed; draft=false; merged=2026-11-26T22:47:49Z; head=`fix/builder-defect-vs-infrastructure-classification`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T22:47:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #177 [Show live partial speech recognition in Friday conversation](https://github.com/mhw77655-hue/Friday/pull/177) — state=closed; draft=false; merged=2026-11-26T17:27:06Z; head=`feat/voice-live-partial-transcription`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T17:27:06Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #176 [Connect REA findings to failed-candidate repair diagnosis](https://github.com/mhw77655-hue/Friday/pull/176) — state=closed; draft=true; merged=no; head=`feat/rea-evidence-repair-feedback`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T17:22:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #174 [Probe Shizuku daemon continuity across Friday force-stop](https://github.com/mhw77655-hue/Friday/pull/174) — state=closed; draft=false; merged=no; head=`feat/shizuku-daemon-continuity-probe`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T07:33:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #173 [Integrate REA, Shizuku continuity and autonomous candidate verification](https://github.com/mhw77655-hue/Friday/pull/173) — state=closed; draft=false; merged=2026-11-26T17:07:03Z; head=`feat/rea-mcp-android-investigation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T17:07:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #171 [Correct Friday plan: integrate the Reverse Engineer Anything tool](https://github.com/mhw77655-hue/Friday/pull/171) — state=closed; draft=false; merged=2026-11-26T07:01:52Z; head=`docs/rea-tool-identity-and-integration`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T07:01:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #170 [Add native Shizuku daemon recovery supervisor to Friday](https://github.com/mhw77655-hue/Friday/pull/170) — state=closed; draft=false; merged=no; head=`feat/termux-shizuku-runtime-assimilation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T06:49:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #167 [feat: add Friday Sentinel continuous reliability audit](https://github.com/mhw77655-hue/Friday/pull/167) — state=closed; draft=false; merged=no; head=`feat/friday-sentinel-continuous-reliability-audit`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:00:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #166 [fix(update): protect failed recovery APK in manual Settings updater](https://github.com/mhw77655-hue/Friday/pull/166) — state=closed; draft=false; merged=2026-11-26T05:02:39Z; head=`fix/settings-manual-update-preserve-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T05:02:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #165 [fix(update): preserve failed recovery APK when newer releases appear](https://github.com/mhw77655-hue/Friday/pull/165) — state=closed; draft=false; merged=2026-11-26T04:33:46Z; head=`fix/update-preserve-failed-artifact-on-newer-release`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T04:33:46Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #164 [Retain failed native-update APK for recovery](https://github.com/mhw77655-hue/Friday/pull/164) — state=closed; draft=false; merged=2026-11-26T04:16:50Z; head=`fix/native-update-retain-failed-artifact`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-26T04:16:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #163 [Fail closed on environment activation and screen-capture errors](https://github.com/mhw77655-hue/Friday/pull/163) — state=closed; draft=false; merged=no; head=`fix/environment-policy-and-screen-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-28T03:34:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #162 [Fail closed on missing device-control verification evidence](https://github.com/mhw77655-hue/Friday/pull/162) — state=closed; draft=false; merged=2026-11-25T23:40:50Z; head=`fix/device-control-evidence-fail-closed`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:40:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #161 [Prove Friday's production individual experience loop](https://github.com/mhw77655-hue/Friday/pull/161) — state=closed; draft=false; merged=2026-11-25T23:27:36Z; head=`friday/individual-experience-proof`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:27:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #160 [Add verified Android app-launch capability to Friday](https://github.com/mhw77655-hue/Friday/pull/160) — state=closed; draft=false; merged=2026-11-25T23:26:24Z; head=`friday/rea-device-capability`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:26:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #159 [Integrate Friday resilience, recovery, and engineering operations](https://github.com/mhw77655-hue/Friday/pull/159) — state=closed; draft=false; merged=2026-11-25T23:15:01Z; head=`repair/full-app-resilience-audit-v3`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:15:01Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #158 [Build Friday's universal REA and repair phone evidence gaps](https://github.com/mhw77655-hue/Friday/pull/158) — state=closed; draft=false; merged=2026-11-25T07:56:55Z; head=`friday/rea-system-foundation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T07:56:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #157 [Friday Local Station, autonomous project maintenance, and resilience repairs](https://github.com/mhw77655-hue/Friday/pull/157) — state=closed; draft=false; merged=no; head=`repair/full-app-resilience-audit-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T08:01:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #156 [Keep Shizuku binding off the UI thread and expose connection progress](https://github.com/mhw77655-hue/Friday/pull/156) — state=closed; draft=true; merged=no; head=`fix/shizuku-bind-off-main-thread`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:51:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #155 [Prevent main-thread bootstrap stalls and bound readiness waits](https://github.com/mhw77655-hue/Friday/pull/155) — state=closed; draft=false; merged=no; head=`repair/full-app-resilience-audit`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T16:25:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #154 [Fix nullable JSON persistence and tighten self-repair path validation](https://github.com/mhw77655-hue/Friday/pull/154) — state=closed; draft=true; merged=no; head=`fix/null-json-and-sourcepatch-parent-safety`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:51:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #153 [Harden Android system TTS initialization and speech-rate handling](https://github.com/mhw77655-hue/Friday/pull/153) — state=closed; draft=true; merged=no; head=`fix/system-tts-init-and-rate-safety`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:51:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #152 [Fix TTS interrupt infinite loop on an open empty channel](https://github.com/mhw77655-hue/Friday/pull/152) — state=closed; draft=true; merged=no; head=`fix/tts-interrupt-open-channel-loop`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:51:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #151 [Avoid rescanning historical sessions during memory consolidation](https://github.com/mhw77655-hue/Friday/pull/151) — state=closed; draft=false; merged=2026-11-24T13:51:43Z; head=`opt/incremental-memory-consolidation-main`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:51:44Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #150 [Detect and record Android UI freezes independently of Friday's engine scope](https://github.com/mhw77655-hue/Friday/pull/150) — state=closed; draft=true; merged=no; head=`feat/main-thread-liveness-watchdog`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-25T23:51:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #149 [Avoid rescanning historical sessions during memory consolidation](https://github.com/mhw77655-hue/Friday/pull/149) — state=closed; draft=true; merged=no; head=`opt/incremental-memory-consolidation-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:33:06Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #148 [Move Settings secure-store and staged-file work off the UI thread](https://github.com/mhw77655-hue/Friday/pull/148) — state=closed; draft=false; merged=2026-11-24T13:47:16Z; head=`fix/settings-io-boundaries`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:47:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #147 [Make Shizuku binding state thread-safe for diagnostics controls](https://github.com/mhw77655-hue/Friday/pull/147) — state=closed; draft=false; merged=2026-11-24T13:43:21Z; head=`fix/shizuku-binding-state-visibility`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:43:21Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #146 [Keep memory consolidation off the UI thread and recover its idle loop](https://github.com/mhw77655-hue/Friday/pull/146) — state=closed; draft=false; merged=2026-11-24T13:32:09Z; head=`fix/memory-consolidation-off-ui-thread`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:32:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #145 [Connect every reported subsystem failure to independent recovery](https://github.com/mhw77655-hue/Friday/pull/145) — state=closed; draft=true; merged=no; head=`fix/connect-failure-bus-to-recovery`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:00:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #144 [Add Friday's cross-objective resilience and adaptive computation requirements](https://github.com/mhw77655-hue/Friday/pull/144) — state=closed; draft=false; merged=2026-11-24T13:30:00Z; head=`plan/current-main-cross-objective-requirements`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:30:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #143 [Expand Friday's cross-objective resilience and adaptive intelligence plan](https://github.com/mhw77655-hue/Friday/pull/143) — state=closed; draft=true; merged=no; head=`plan/continuous-resilience-cognition-efficiency`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:18:58Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #142 [Only advertise and route capabilities backed by ready healthy organisms](https://github.com/mhw77655-hue/Friday/pull/142) — state=closed; draft=false; merged=2026-11-24T13:11:51Z; head=`audit/route-only-healthy-organisms`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:11:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #141 [Wire model failures into Friday's recovery controller](https://github.com/mhw77655-hue/Friday/pull/141) — state=closed; draft=false; merged=2026-11-24T13:11:46Z; head=`audit/wire-model-recovery-controller`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T13:11:46Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #140 [Fix Android Lint findings and strengthen native/runtime compatibility](https://github.com/mhw77655-hue/Friday/pull/140) — state=closed; draft=false; merged=2026-11-24T12:51:50Z; head=`audit/fix-android-lint-correctness-errors`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-24T12:51:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #139 [Make environment activation truthful and enforce live safety policy](https://github.com/mhw77655-hue/Friday/pull/139) — state=closed; draft=false; merged=no; head=`audit/environment-policy-activation-integrity`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:05:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #138 [Stop screen-capture failures from counting as verified actions](https://github.com/mhw77655-hue/Friday/pull/138) — state=closed; draft=false; merged=no; head=`audit/screen-capture-false-success`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:05:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #137 [Keep cloud model pool rotation moving after total failure](https://github.com/mhw77655-hue/Friday/pull/137) — state=closed; draft=false; merged=2026-11-23T23:32:12Z; head=`audit/cloud-pool-rotate-after-total-failure`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T23:32:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #136 [Confine direct TaskExecutor file writes to private app storage](https://github.com/mhw77655-hue/Friday/pull/136) — state=closed; draft=false; merged=no; head=`audit/task-write-path-confinement-v2`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:06:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #135 [Prevent shell execution capability from being downgraded by action verb](https://github.com/mhw77655-hue/Friday/pull/135) — state=closed; draft=false; merged=2026-11-23T23:22:51Z; head=`audit/approval-gate-shell-risk-precedence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T23:22:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #134 [Make Jev credential controls report failures instead of appearing inert](https://github.com/mhw77655-hue/Friday/pull/134) — state=closed; draft=false; merged=no; head=`audit/settings-credential-feedback`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-02T00:06:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #133 [Preserve failed update evidence for recovery](https://github.com/mhw77655-hue/Friday/pull/133) — state=closed; draft=false; merged=2026-11-23T23:22:45Z; head=`audit/preserve-failed-update-health-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T23:22:45Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #132 [Prevent cloud model selection from silently falling back to heuristic](https://github.com/mhw77655-hue/Friday/pull/132) — state=closed; draft=false; merged=2026-11-23T23:19:52Z; head=`audit/fix-cloud-provider-false-fallback`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T23:19:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #131 [Add Android Lint to the full application audit gates](https://github.com/mhw77655-hue/Friday/pull/131) — state=closed; draft=false; merged=no; head=`audit/full-app-android-lint-gate`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T23:14:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #130 [Stop runtime discovery from reporting false healthy connections](https://github.com/mhw77655-hue/Friday/pull/130) — state=closed; draft=false; merged=2026-11-23T23:22:33Z; head=`hardening/runtime-health-no-false-positives`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T23:22:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #129 [Reconcile Friday engine health with active failure evidence](https://github.com/mhw77655-hue/Friday/pull/129) — state=closed; draft=false; merged=2026-11-23T22:47:53Z; head=`fix/health-reconciliation-after-device-ui`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T22:47:53Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #128 [Fix device controls and AMOLED button contrast](https://github.com/mhw77655-hue/Friday/pull/128) — state=closed; draft=false; merged=no; head=`fix/device-ui-controls-amoled-contrast`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T18:58:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #127 [Refresh Objective 1 acceptance records after merged implementation](https://github.com/mhw77655-hue/Friday/pull/127) — state=closed; draft=false; merged=no; head=`objective-1/refresh-acceptance-record`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T13:11:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #126 [Keep the APK-bundled delivery plan byte-identical to canonical](https://github.com/mhw77655-hue/Friday/pull/126) — state=closed; draft=false; merged=no; head=`objective-1/sync-bundled-delivery-plan`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-27T16:26:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #125 [Use the consented ChatGPT Seat for independent post-CI Builder review](https://github.com/mhw77655-hue/Friday/pull/125) — state=closed; draft=false; merged=no; head=`objective-1/post-ci-chatgpt-review`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T13:08:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #124 [Align Friday's setup and update channel with Shizuku-Next](https://github.com/mhw77655-hue/Friday/pull/124) — state=closed; draft=false; merged=2026-11-23T18:02:26Z; head=`objective-1/shizuku-next-alignment`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T18:02:27Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #123 [Add direct ChatGPT plan Seat to Friday's Builder](https://github.com/mhw77655-hue/Friday/pull/123) — state=closed; draft=false; merged=2026-11-23T18:02:23Z; head=`objective-1/chatgpt-plan-seat-final`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T18:02:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #122 [Connect Friday to eligible ChatGPT plans through official SIWC](https://github.com/mhw77655-hue/Friday/pull/122) — state=closed; draft=false; merged=no; head=`objective-1/chatgpt-plan-seat`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T16:41:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #121 [Add Shizuku-backed automatic background self-updates](https://github.com/mhw77655-hue/Friday/pull/121) — state=closed; draft=false; merged=2026-11-23T16:39:22Z; head=`objective-1/shizuku-background-installer`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T16:39:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #120 [Specify Objective 1 installed-host update foundation](https://github.com/mhw77655-hue/Friday/pull/120) — state=closed; draft=true; merged=no; head=`objective-1/self-repair-loop-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T16:41:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #119 [Make physical-host acceptance self-running inside Friday](https://github.com/mhw77655-hue/Friday/pull/119) — state=closed; draft=false; merged=2026-11-23T16:20:05Z; head=`objective1-device-self-acceptance`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T16:20:06Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #118 [Deliver the installed Objective 1 Builder on current main](https://github.com/mhw77655-hue/Friday/pull/118) — state=closed; draft=false; merged=2026-11-23T14:32:39Z; head=`objective1-builder-mainline`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-23T14:32:40Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #117 [Verify corrected Objective 1 Builder on current source](https://github.com/mhw77655-hue/Friday/pull/117) — state=closed; draft=false; merged=no; head=`objective1-builder-ci-verification`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T23:39:44Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #116 [Specify Friday Table: local conductor and zero-bill AI council](https://github.com/mhw77655-hue/Friday/pull/116) — state=open; draft=true; merged=no; head=`friday-table-zero-bill-ai-pool`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T22:57:09Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #115 [Define Objective 1 Builder and direct AI-pool acceptance](https://github.com/mhw77655-hue/Friday/pull/115) — state=open; draft=true; merged=no; head=`objective-1-ai-pool-builder-contract`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T22:38:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #114 [Define Friday's open-ended invention and evolutionary fabrication seed](https://github.com/mhw77655-hue/Friday/pull/114) — state=closed; draft=true; merged=no; head=`open-ended-invention-evolutionary-seed`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T13:10:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #113 [Integrate subscription-authenticated AI workers into Friday's objective planner](https://github.com/mhw77655-hue/Friday/pull/113) — state=closed; draft=true; merged=no; head=`friday-native-ai-workforce-bridge`; base=`friday-host-bootstrap-runtime`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T22:25:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #112 [Build Friday's first-launch host study and self-evolving Builder seed](https://github.com/mhw77655-hue/Friday/pull/112) — state=closed; draft=false; merged=no; head=`friday-host-bootstrap-runtime`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T23:49:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #111 [Clarify Friday-owned autonomous development and AI worker pool](https://github.com/mhw77655-hue/Friday/pull/111) — state=closed; draft=false; merged=no; head=`clarify-friday-owned-autonomous-development`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-12-01T13:10:10Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #110 [Objective 1: phone-to-GitHub reporting and Shizuku acceptance](https://github.com/mhw77655-hue/Friday/pull/110) — state=closed; draft=false; merged=2026-11-22T14:06:36Z; head=`objective-1/github-device-reporting`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T14:06:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #109 [Add permanent-key signed APK release pipeline](https://github.com/mhw77655-hue/Friday/pull/109) — state=closed; draft=false; merged=2026-11-22T06:26:25Z; head=`friday/permanent-release-signing`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-22T06:26:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #108 [Friday development proposal: ci-44848340882](https://github.com/mhw77655-hue/Friday/pull/108) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44848340882`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #107 [Friday development proposal: ci-44848278556](https://github.com/mhw77655-hue/Friday/pull/107) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44848278556`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #106 [Friday development proposal: ci-44838841019](https://github.com/mhw77655-hue/Friday/pull/106) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44838841019`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #105 [Friday development proposal: ci-44817191472](https://github.com/mhw77655-hue/Friday/pull/105) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44817191472`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:19Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #104 [Friday development proposal: ci-44810273981](https://github.com/mhw77655-hue/Friday/pull/104) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44810273981`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:17Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #103 [Friday development proposal: ci-44792245121](https://github.com/mhw77655-hue/Friday/pull/103) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44792245121`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #102 [Friday development proposal: ci-44788397051](https://github.com/mhw77655-hue/Friday/pull/102) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44788397051`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #101 [chore(integration): fold trusted publisher and release work into Friday integration](https://github.com/mhw77655-hue/Friday/pull/101) — state=closed; draft=true; merged=no; head=`audit/friday-trusted-publisher-dispatch-20261118`; base=`feat/friday-evidence-guided-capability-selection`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:29Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #100 [ci(android): reduce emulator resource pressure in CI](https://github.com/mhw77655-hue/Friday/pull/100) — state=closed; draft=true; merged=no; head=`fix/android-atd-emulator-budget-rebased-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:32:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #99 [ci(android): reduce emulator resource pressure in CI](https://github.com/mhw77655-hue/Friday/pull/99) — state=closed; draft=true; merged=no; head=`fix/android-atd-emulator-budget-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T21:45:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #98 [fix(builder): validate exact proposal commits before trusted promotion](https://github.com/mhw77655-hue/Friday/pull/98) — state=closed; draft=true; merged=no; head=`audit/friday-trusted-publisher-dispatch-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #97 [feat(friday): integrate living UI, local builder, trusted publisher and learning](https://github.com/mhw77655-hue/Friday/pull/97) — state=closed; draft=true; merged=no; head=`feat/friday-evidence-guided-capability-selection`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-21T15:04:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #96 [design(android): give Friday a distinct living identity and rebuilt app experience](https://github.com/mhw77655-hue/Friday/pull/96) — state=closed; draft=true; merged=no; head=`design/friday-living-interface`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:35Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #95 [feat(ai): wire native multi-provider advisers and shared phone context](https://github.com/mhw77655-hue/Friday/pull/95) — state=closed; draft=true; merged=no; head=`feat/android-ai-provider-fabric-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:33Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #94 [docs(architecture): define Android AI council, connector hub and shared project memory](https://github.com/mhw77655-hue/Friday/pull/94) — state=closed; draft=true; merged=no; head=`feat/ai-council-connectors-memory-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T13:54:17Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #93 [fix(ci): restore canonical build workflow and integrate emulator validation](https://github.com/mhw77655-hue/Friday/pull/93) — state=closed; draft=false; merged=2026-11-18T23:27:22Z; head=`audit/restore-build-workflow-and-emulator-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T23:27:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #92 [fix(builder): grant trusted publisher Actions permission for validation dispatch](https://github.com/mhw77655-hue/Friday/pull/92) — state=closed; draft=false; merged=no; head=`audit/proposal-publisher-actions-write-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:41Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #91 [fix(builder): remove redundant workflow dispatch from trusted publisher](https://github.com/mhw77655-hue/Friday/pull/91) — state=closed; draft=false; merged=no; head=`audit/proposal-publisher-permissions-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T13:19:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #90 [docs(audit): whole-project root-cause and dependency-ordered build plan](https://github.com/mhw77655-hue/Friday/pull/90) — state=closed; draft=true; merged=no; head=`audit/whole-project-root-cause-plan-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:38:11Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #89 [feat(builder): make phone-resident self-development real and persistent](https://github.com/mhw77655-hue/Friday/pull/89) — state=closed; draft=false; merged=no; head=`friday-proposals/phone-resident-builder-runtime-20261118`; base=`audit/restore-build-workflow-and-emulator-20261118`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #88 [feat(builder): make phone-resident self-development real and persistent](https://github.com/mhw77655-hue/Friday/pull/88) — state=closed; draft=false; merged=no; head=`feat/phone-resident-builder-runtime-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T12:27:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #87 [Phone-resident Friday Builder: runtime growth and capability recovery](https://github.com/mhw77655-hue/Friday/pull/87) — state=closed; draft=false; merged=no; head=`feat/phone-resident-builder-runtime-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T12:26:23Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #86 [feat(release): establish permanent signing and verified release publishing](https://github.com/mhw77655-hue/Friday/pull/86) — state=closed; draft=false; merged=2026-11-18T12:18:45Z; head=`feat/permanent-release-signing-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T13:25:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #85 [feat(release): establish permanent signing and CI-verified in-place update releases](https://github.com/mhw77655-hue/Friday/pull/85) — state=closed; draft=false; merged=no; head=`feat/release-signing-pipeline-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T12:18:54Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #84 [fix(builder): fall back across free coding models instead of waiting 50 minutes](https://github.com/mhw77655-hue/Friday/pull/84) — state=closed; draft=false; merged=2026-11-18T11:50:48Z; head=`fix/builder-free-model-fallback-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:50:49Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #83 [feat(builder): repair failed proposals and safely promote verified changes](https://github.com/mhw77655-hue/Friday/pull/83) — state=closed; draft=false; merged=no; head=`feat/builder-autonomous-repair-loop-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #82 [test(android): run Friday inside a disposable virtual phone](https://github.com/mhw77655-hue/Friday/pull/82) — state=closed; draft=false; merged=no; head=`feat/virtual-phone-twin-emulator-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T22:37:45Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #81 [security: remove stale private-archive instructions from Friday's development path](https://github.com/mhw77655-hue/Friday/pull/81) — state=closed; draft=false; merged=2026-11-18T11:22:52Z; head=`fix/retire-private-archive-instructions-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:22:53Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #80 [feat(android): register verified media operations in Friday's live capability fabric](https://github.com/mhw77655-hue/Friday/pull/80) — state=closed; draft=false; merged=2026-11-18T11:22:02Z; head=`feat/android-capability-provider-registration-clean-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:22:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #79 [security: remove private owner archives and give Builder its real mission](https://github.com/mhw77655-hue/Friday/pull/79) — state=closed; draft=false; merged=no; head=`security/remove-public-owner-archives-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:02:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #71 [feat(diagnostics): send app crashes to GitHub for autonomous repair](https://github.com/mhw77655-hue/Friday/pull/71) — state=closed; draft=false; merged=2026-11-18T11:18:29Z; head=`feat/automatic-crash-to-github-repair-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:18:29Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #70 [fix(seed): commit learning experiences before updating individual state](https://github.com/mhw77655-hue/Friday/pull/70) — state=closed; draft=false; merged=2026-11-18T11:11:55Z; head=`fix/seed-learning-durable-commit-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:11:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #69 [feat(android): register verified media operations in Friday's capability fabric](https://github.com/mhw77655-hue/Friday/pull/69) — state=closed; draft=false; merged=no; head=`feat/android-capability-provider-registration-v2-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:15:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #68 [feat(cognition): establish structured executable planning contract](https://github.com/mhw77655-hue/Friday/pull/68) — state=closed; draft=false; merged=2026-11-18T11:12:12Z; head=`feat/structured-operation-planning-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:12:12Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #67 [fix(cognition): require executable operation IDs for capability dispatch](https://github.com/mhw77655-hue/Friday/pull/67) — state=closed; draft=true; merged=no; head=`fix/cognitive-operation-contract-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T02:09:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #66 [security(actions): remove unused publisher workflow permissions](https://github.com/mhw77655-hue/Friday/pull/66) — state=closed; draft=false; merged=2026-11-18T02:08:15Z; head=`security/remove-unused-actions-write-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T02:08:15Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #65 [fix(memory): enforce fact and preference retention limits](https://github.com/mhw77655-hue/Friday/pull/65) — state=closed; draft=false; merged=2026-11-18T01:58:59Z; head=`fix/body-memory-keyed-trimming-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:58:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #64 [fix(identity): validate goal continuity graphs before persistence](https://github.com/mhw77655-hue/Friday/pull/64) — state=closed; draft=false; merged=2026-11-18T01:52:43Z; head=`fix/goal-continuity-validation-clean-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:52:43Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #63 [fix(identity): prevent concurrent first-launch identity divergence](https://github.com/mhw77655-hue/Friday/pull/63) — state=closed; draft=false; merged=2026-11-18T01:29:05Z; head=`fix/individual-identity-first-run-race-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:29:05Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #62 [fix(storage): isolate body memory from internal dialogue history](https://github.com/mhw77655-hue/Friday/pull/62) — state=closed; draft=false; merged=2026-11-18T01:52:30Z; head=`fix/memory-dialogue-storage-isolation-clean-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:52:30Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #61 [fix(identity): validate goal continuity graphs before persistence](https://github.com/mhw77655-hue/Friday/pull/61) — state=closed; draft=true; merged=no; head=`fix/goal-continuity-validation-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:30:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #60 [fix(storage): enforce atomic file replacement and shared locking](https://github.com/mhw77655-hue/Friday/pull/60) — state=closed; draft=false; merged=2026-11-18T01:21:24Z; head=`fix/atomic-storage-replacement-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:21:24Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #59 [security(ralph): isolate worker credentials and require draft PR promotion](https://github.com/mhw77655-hue/Friday/pull/59) — state=closed; draft=false; merged=2026-11-18T01:23:56Z; head=`security/ralph-draft-only-isolated-worker-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:23:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #58 [fix(identity): make durable revisions transactional](https://github.com/mhw77655-hue/Friday/pull/58) — state=closed; draft=false; merged=2026-11-18T01:13:50Z; head=`fix/identity-store-transactionality-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:13:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #57 [fix(storage): isolate body memory from internal dialogue history](https://github.com/mhw77655-hue/Friday/pull/57) — state=closed; draft=true; merged=no; head=`fix/memory-dialogue-storage-isolation-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:19:28Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #56 [feat(capabilities): connect execution outcomes to durable learning](https://github.com/mhw77655-hue/Friday/pull/56) — state=closed; draft=false; merged=2026-11-18T01:58:38Z; head=`feat/capability-execution-evidence-clean-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:58:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #55 [feat(capabilities): connect execution outcomes to durable learning](https://github.com/mhw77655-hue/Friday/pull/55) — state=closed; draft=true; merged=no; head=`feat/capability-execution-evidence-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:05:17Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #54 [feat(capabilities): add durable evidence-based capability learning foundation](https://github.com/mhw77655-hue/Friday/pull/54) — state=closed; draft=false; merged=2026-11-18T01:04:48Z; head=`feat/capability-learning-foundation-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T01:04:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #53 [feat(identity): preserve Friday's individual continuity across restarts](https://github.com/mhw77655-hue/Friday/pull/53) — state=closed; draft=false; merged=2026-11-18T00:49:20Z; head=`feat/individual-continuity-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T00:49:20Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #52 [Friday development proposal: bootstrap-queue-20261118](https://github.com/mhw77655-hue/Friday/pull/52) — state=closed; draft=false; merged=2026-11-17T23:53:08Z; head=`friday-proposals/bootstrap-queue-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T23:53:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #51 [feat(builder): execute durable inbox requests without manual dispatch](https://github.com/mhw77655-hue/Friday/pull/51) — state=closed; draft=false; merged=2026-11-17T23:20:02Z; head=`feat/event-driven-development-inbox-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T23:20:03Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #50 [fix(builder): keep OpenCode worker scratch files inside checkout](https://github.com/mhw77655-hue/Friday/pull/50) — state=closed; draft=false; merged=2026-11-17T22:56:49Z; head=`fix/opencode-workspace-temp-20261118`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T22:56:50Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #49 [feat: resolve supported phone actions without a model](https://github.com/mhw77655-hue/Friday/pull/49) — state=closed; draft=false; merged=2026-11-18T11:34:45Z; head=`feat/model-free-phone-skill-resolution`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-18T11:34:46Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #48 [fix: make trusted publisher retryable and expose the required GitHub setting](https://github.com/mhw77655-hue/Friday/pull/48) — state=closed; draft=false; merged=2026-11-17T17:04:38Z; head=`docs/fix-github-publisher-permission-blocker`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T17:04:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #47 [fix: prevent speculative model-free development goals](https://github.com/mhw77655-hue/Friday/pull/47) — state=closed; draft=false; merged=2026-11-17T17:28:38Z; head=`fix/model-free-self-study-evidence-thresholds`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T17:28:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #46 [feat: connect Friday's model-free goals to repository development](https://github.com/mhw77655-hue/Friday/pull/46) — state=closed; draft=false; merged=2026-11-17T16:52:55Z; head=`feat/route-model-free-goals-to-repo`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T16:52:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #45 [fix: stop counting every closed data type as a vision violation](https://github.com/mhw77655-hue/Friday/pull/45) — state=closed; draft=false; merged=2026-11-17T16:47:01Z; head=`fix/audit-closed-types-as-observations`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T16:47:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #44 [feat: let Friday form evidence-based development goals without a model](https://github.com/mhw77655-hue/Friday/pull/44) — state=closed; draft=false; merged=2026-11-17T16:42:59Z; head=`feat/model-free-self-study-goals`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T16:42:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #43 [fix: use Friday's local intent when no model is loaded](https://github.com/mhw77655-hue/Friday/pull/43) — state=closed; draft=false; merged=2026-11-17T16:36:07Z; head=`fix/model-free-intent-routing`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T16:36:07Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #42 [fix: serialize body routing and own coordinator lifecycle](https://github.com/mhw77655-hue/Friday/pull/42) — state=closed; draft=false; merged=2026-11-17T16:35:55Z; head=`fix/body-coordinator-serialized-lifecycle`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T16:35:55Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #41 [fix: require independent self-repair and complete evidence](https://github.com/mhw77655-hue/Friday/pull/41) — state=closed; draft=false; merged=2026-11-17T16:34:54Z; head=`fix/independent-selfrepair-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T16:34:54Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #40 [fix: enforce evidence-based fitness and promotion gates](https://github.com/mhw77655-hue/Friday/pull/40) — state=closed; draft=true; merged=no; head=`friday-proposals/ci-44096970175`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T15:20:18Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #39 [fix: serialize body inputs and prevent silent event loss](https://github.com/mhw77655-hue/Friday/pull/39) — state=closed; draft=true; merged=no; head=`fix/serialize-body-events-and-inputs`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T15:42:57Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #38 [fix: paginate GitHub device command comments](https://github.com/mhw77655-hue/Friday/pull/38) — state=closed; draft=false; merged=2026-11-17T13:44:36Z; head=`fix/paginate-device-command-channel`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T13:44:36Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #37 [fix: prevent untrusted proposal code from running in publisher](https://github.com/mhw77655-hue/Friday/pull/37) — state=closed; draft=false; merged=2026-11-17T13:41:51Z; head=`fix/trusted-publisher-validation`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T13:41:52Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #36 [fix: harden self-repair patch and test evidence boundaries](https://github.com/mhw77655-hue/Friday/pull/36) — state=closed; draft=false; merged=2026-11-17T13:44:02Z; head=`fix/harden-selfrepair-input-boundaries`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T13:44:02Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #35 [fix: prevent duplicate autonomous cycles on fresh installs](https://github.com/mhw77655-hue/Friday/pull/35) — state=closed; draft=false; merged=2026-11-17T13:46:25Z; head=`fix/check-open-proposals-before-first-cycle`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T13:46:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #34 [fix: require complete self-repair verification evidence](https://github.com/mhw77655-hue/Friday/pull/34) — state=closed; draft=true; merged=no; head=`fix/self-repair-aggregate-verification-evidence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T15:20:13Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #33 [test: verify model-free outcome learning survives restart](https://github.com/mhw77655-hue/Friday/pull/33) — state=closed; draft=false; merged=2026-11-17T12:56:59Z; head=`test/model-free-outcome-learning-persistence`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T12:56:59Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #32 [fix: require real verification before evolution self-repair promotion](https://github.com/mhw77655-hue/Friday/pull/32) — state=closed; draft=false; merged=2026-11-17T12:58:06Z; head=`build/require-real-self-repair-verification`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T12:58:06Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #31 [fix: feed model-free outcomes into Friday's experience learning](https://github.com/mhw77655-hue/Friday/pull/31) — state=closed; draft=false; merged=2026-11-17T12:44:54Z; head=`build/model-free-outcome-learning`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T12:44:54Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #30 [Friday: start autonomous development when GitHub is connected](https://github.com/mhw77655-hue/Friday/pull/30) — state=closed; draft=false; merged=2026-11-17T12:27:39Z; head=`build/autonomous-development-on-connect`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T12:27:39Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #29 [Friday: route typed and spoken input through one action path](https://github.com/mhw77655-hue/Friday/pull/29) — state=closed; draft=false; merged=2026-11-17T12:24:15Z; head=`rebuild/friday-unified-input`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T12:24:16Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #28 [Friday: unify individual identity and continuity behavior](https://github.com/mhw77655-hue/Friday/pull/28) — state=closed; draft=false; merged=2026-11-17T12:27:21Z; head=`rebuild/friday-coherent-individual`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T12:27:22Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #27 [Friday: direct self-development from content-free runtime evidence](https://github.com/mhw77655-hue/Friday/pull/27) — state=closed; draft=false; merged=2026-11-17T11:53:51Z; head=`feat/friday-lived-state-development-bridge`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T11:53:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #26 [Friday: consolidate the model-independent individual and phone development line](https://github.com/mhw77655-hue/Friday/pull/26) — state=closed; draft=false; merged=2026-11-17T01:00:32Z; head=`audit/friday-unification`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:01:48Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #25 [Integrate phone runtime and autonomous development into the unified Friday line](https://github.com/mhw77655-hue/Friday/pull/25) — state=closed; draft=true; merged=2026-11-16T23:55:35Z; head=`audit/friday-self-evolution-device-bridge`; base=`audit/friday-unification`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-16T23:55:35Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #23 [Friday: owner-grounded vision + persistent runtime + autonomous evolution](https://github.com/mhw77655-hue/Friday/pull/23) — state=closed; draft=true; merged=2026-11-17T01:00:34Z; head=`audit/friday-self-evolution-device-bridge`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:00:35Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #22 [Build Friday's model-independent life substrate](https://github.com/mhw77655-hue/Friday/pull/22) — state=closed; draft=true; merged=no; head=`audit/friday-independent-life-core-clean`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-16T21:47:51Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #21 [Rebuild Friday around a model-independent life core](https://github.com/mhw77655-hue/Friday/pull/21) — state=closed; draft=true; merged=no; head=`audit/friday-independent-life-core`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-16T21:28:41Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #20 [Rebuild Friday around a model-independent life core](https://github.com/mhw77655-hue/Friday/pull/20) — state=closed; draft=true; merged=no; head=`rebuild/friday-independent-life-core`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-16T21:28:38Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #19 [Friday: repair device-reported startup, model-free memory and diagnostics](https://github.com/mhw77655-hue/Friday/pull/19) — state=closed; draft=true; merged=no; head=`audit/friday-device-report-repair`; base=`audit/thursday-release-candidate`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:01:11Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #18 [Friday: source-vision-aligned runtime and embodiment repair](https://github.com/mhw77655-hue/Friday/pull/18) — state=closed; draft=true; merged=no; head=`audit/friday-embodiment-reporter`; base=`audit/thursday-release-candidate`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:01:08Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #17 [Friday Thursday candidate: add constrained-phone model fallback](https://github.com/mhw77655-hue/Friday/pull/17) — state=closed; draft=true; merged=no; head=`audit/thursday-release-candidate`; base=`audit/friday-offline-runtime`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:01:04Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #16 [feat: add TikTok video intake and JEPA development direction](https://github.com/mhw77655-hue/Friday/pull/16) — state=closed; draft=true; merged=no; head=`audit/friday-video-jepa`; base=`audit/friday-offline-runtime`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T11:59:42Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #15 [feat: add first nano-liquid symbiosis substrate](https://github.com/mhw77655-hue/Friday/pull/15) — state=closed; draft=true; merged=no; head=`feature/nano-liquid-symbiosis`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-15T10:39:30Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #14 [Friday: Nano Liquid Symbiosis and lightweight English models](https://github.com/mhw77655-hue/Friday/pull/14) — state=closed; draft=true; merged=no; head=`audit/nano-liquid-symbiote-and-english-models`; base=`audit/friday-offline-runtime`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:01:25Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #13 [Friday: Nano Liquid Symbiosis and lightweight English models](https://github.com/mhw77655-hue/Friday/pull/13) — state=closed; draft=true; merged=no; head=`build/nano-liquid-symbiote-and-english-models`; base=`audit/friday-offline-runtime`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-15T09:52:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #12 [Bring Friday's offline intelligence runtime into the Android app](https://github.com/mhw77655-hue/Friday/pull/12) — state=closed; draft=true; merged=no; head=`audit/bring-friday-to-life`; base=`audit/device-reporter-export`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:01:01Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #11 [Friday: offline intelligence, nano-liquid symbiosis, video and predictive cognition](https://github.com/mhw77655-hue/Friday/pull/11) — state=closed; draft=true; merged=2026-11-17T01:00:34Z; head=`audit/friday-offline-runtime`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:00:34Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #10 [Bring Friday's offline intelligence runtime into the Android app](https://github.com/mhw77655-hue/Friday/pull/10) — state=closed; draft=true; merged=no; head=`build/bring-friday-to-life`; base=`audit/device-reporter-export`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-15T08:59:31Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #9 [Add Friday's in-app offline model installation](https://github.com/mhw77655-hue/Friday/pull/9) — state=closed; draft=true; merged=no; head=`build/friday-offline-runtime-clean`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-15T08:59:14Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #8 [Build Friday's in-app offline model foundation](https://github.com/mhw77655-hue/Friday/pull/8) — state=closed; draft=true; merged=no; head=`build/friday-offline-runtime`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-15T08:58:47Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #7 [Draft: add on-device diagnostic reporter export](https://github.com/mhw77655-hue/Friday/pull/7) — state=closed; draft=true; merged=no; head=`audit/device-reporter-export`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:00:56Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #6 [Draft: align Friday's build plan with the Vision; gate TTS cache on completion](https://github.com/mhw77655-hue/Friday/pull/6) — state=closed; draft=true; merged=no; head=`audit/vision-alignment-first-deliverable`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-17T01:00:53Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #5 [feat: TTS engine readiness gate and process single-owner pattern](https://github.com/mhw77655-hue/Friday/pull/5) — state=closed; draft=false; merged=2026-11-11T21:26:44Z; head=`audit/tts-readiness-jules-764305631079345897`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-11T21:26:44Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #4 [Foundation Architectural and Operational Audit](https://github.com/mhw77655-hue/Friday/pull/4) — state=closed; draft=false; merged=2026-11-11T21:26:32Z; head=`audit/foundation-audit-jules-13117307978636447482`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-11T21:26:32Z; FOUND; comment bodies NOT EXAMINED except selected PRs.
- #3 [feat: LAUNCH-WAKE-ORDER - engine readiness gating and waking surface](https://github.com/mhw77655-hue/Friday/pull/3) — state=closed; draft=false; merged=2026-11-10T04:56:00Z; head=`audit/ls-wake-order-jules1-15815667853899805852`; base=`main`; commits=undefined; changed_files=undefined; comments=undefined; review_comments=undefined; updated=2026-11-10T04:56:00Z; FOUND; comment bodies NOT EXAMINED except selected PRs.


## Complete release and release-asset inventory — 2026-12-19

### `friday-v1.0.1178` — Friday 1.0.1178 (published 2026-12-07T01:17:57Z)
- release_id=471691044; draft=false; prerelease=false; target=fae62552bdaca55cbbda3a2bf7c7e058fab1b8c8; assets=3.
  - `app-release.apk` — 54902194 bytes; downloads=15; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=748; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=2; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1095` — Friday 1.0.1095 (published 2026-12-06T17:37:10Z)
- release_id=471394551; draft=false; prerelease=false; target=e70e02eb6e8f5d1cc2ebf2907780df1b4aaabb8a; assets=3.
  - `app-release.apk` — 54876430 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=24; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1094` — Friday 1.0.1094 (published 2026-12-06T17:16:48Z)
- release_id=471380157; draft=false; prerelease=false; target=791f75cd8ed18577340061693d536fc31a265977; assets=3.
  - `app-release.apk` — 54877198 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=4; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1092` — Friday 1.0.1092 (published 2026-12-06T15:48:53Z)
- release_id=471314883; draft=false; prerelease=false; target=842d3f26f999ea3ddeb288103875072048b09c67; assets=3.
  - `app-release.apk` — 54876942 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1073` — Friday 1.0.1073 (published 2026-12-06T13:06:54Z)
- release_id=471193630; draft=false; prerelease=false; target=560f154a779a951b9a715ce96c4ba24ca950024f; assets=3.
  - `app-release.apk` — 54875294 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=8; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1071` — Friday 1.0.1071 (published 2026-12-06T11:37:17Z)
- release_id=471134029; draft=false; prerelease=false; target=1eb5a6ba9cfcef7aa3722be993980584af103116; assets=3.
  - `app-release.apk` — 54873278 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=8; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1068` — Friday 1.0.1068 (published 2026-12-06T04:53:22Z)
- release_id=470910094; draft=false; prerelease=false; target=2570fa99e11ca1c15956fde361ed0863acf27be3; assets=3.
  - `app-release.apk` — 54873118 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=13; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1065` — Friday 1.0.1065 (published 2026-12-06T01:25:21Z)
- release_id=470799913; draft=false; prerelease=false; target=fd56a40fe0a8e9726753d3b018c993ef97d64f8b; assets=3.
  - `app-release.apk` — 71236267 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=22; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1043` — Friday 1.0.1043 (published 2026-12-04T03:09:55Z)
- release_id=468637757; draft=false; prerelease=false; target=3de8befdcdbeea7e0d5ae93654731ba854672faa; assets=3.
  - `app-release.apk` — 71080251 bytes; downloads=4; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=213; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1042` — Friday 1.0.1042 (published 2026-12-04T01:21:05Z)
- release_id=468558996; draft=false; prerelease=false; target=dda501582332c94c5b559e5c8c2d7ebebf7ed3cb; assets=3.
  - `app-release.apk` — 71079139 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=13; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.981` — Friday 1.0.981 (published 2026-12-03T06:49:56Z)
- release_id=467355673; draft=false; prerelease=false; target=d57e288d47d6f7b6dea066a4073ecfde817775cf; assets=3.
  - `app-release.apk` — 70995155 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.971` — Friday 1.0.971 (published 2026-12-03T06:02:26Z)
- release_id=467319297; draft=false; prerelease=false; target=93d8865f0029e67d439a3a82d67d8c5cbc711ecf; assets=3.
  - `app-release.apk` — 70986687 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.969` — Friday 1.0.969 (published 2026-12-03T05:36:04Z)
- release_id=467300992; draft=false; prerelease=false; target=7e0a315745f2b4e6f49f3d59d8dff1d88c4a4c38; assets=3.
  - `app-release.apk` — 70985919 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=4; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.967` — Friday 1.0.967 (published 2026-12-03T05:07:14Z)
- release_id=467280647; draft=false; prerelease=false; target=72fcc49dd116056918e38d7efed1f95c9fdad0c8; assets=3.
  - `app-release.apk` — 70984791 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.963` — Friday 1.0.963 (published 2026-12-03T04:30:37Z)
- release_id=467256451; draft=false; prerelease=false; target=849587ae3a7285e4f8b9152f175d4fd3100a69ce; assets=3.
  - `app-release.apk` — 70982115 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=10; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.959` — Friday 1.0.959 (published 2026-12-03T03:56:58Z)
- release_id=467233294; draft=false; prerelease=false; target=f0fd0fbf32903a5c7a30da4213423657dc2446bf; assets=3.
  - `app-release.apk` — 70979599 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=4; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.955` — Friday 1.0.955 (published 2026-12-03T03:03:42Z)
- release_id=467196067; draft=false; prerelease=false; target=a560f6f8a1a4d86c7544f10f57b8096b58e57c7c; assets=3.
  - `app-release.apk` — 70965131 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=8; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.952` — Friday 1.0.952 (published 2026-12-03T01:22:47Z)
- release_id=467121767; draft=false; prerelease=false; target=878cb17c88ba2c8d6b46064211694045cfbd4980; assets=3.
  - `app-release.apk` — 70946119 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=9; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1041` — Friday 1.0.1041 (published 2026-12-03T23:14:25Z)
- release_id=468475318; draft=false; prerelease=false; target=8fe0020007b055d0c07f0ea2b62abd0c30564cfb; assets=3.
  - `app-release.apk` — 71057739 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=8; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1039` — Friday 1.0.1039 (published 2026-12-03T22:45:52Z)
- release_id=468451242; draft=false; prerelease=false; target=8dcf146f10aba1826b829c0ba2e07220f4bedd5a; assets=3.
  - `app-release.apk` — 71056979 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=4; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1038` — Friday 1.0.1038 (published 2026-12-03T16:54:31Z)
- release_id=468059789; draft=false; prerelease=false; target=b3ffbace36d3913aef1de3bca644fcb6d0e053d6; assets=3.
  - `app-release.apk` — 71052147 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1034` — Friday 1.0.1034 (published 2026-12-03T15:07:18Z)
- release_id=467919472; draft=false; prerelease=false; target=fb7862f848cb2cf29337e512e767ae54694dfd1a; assets=3.
  - `app-release.apk` — 71050567 bytes; downloads=5; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=12; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.1000` — Friday 1.0.1000 (published 2026-12-03T07:48:05Z)
- release_id=467404779; draft=false; prerelease=false; target=bf79cff209f43b7586775c59bb44ebbeb2da4dba; assets=3.
  - `app-release.apk` — 71033831 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 370 bytes; downloads=19; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.951` — Friday 1.0.951 (published 2026-12-02T21:51:08Z)
- release_id=466941046; draft=false; prerelease=false; target=529c85d16bdcc0acacc02753b7ba112c30acb769; assets=3.
  - `app-release.apk` — 177081177 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.949` — Friday 1.0.949 (published 2026-12-02T21:01:41Z)
- release_id=466887238; draft=false; prerelease=false; target=bbb44dd9cb595b5428e4e4d6baae56bdb3f40d20; assets=3.
  - `app-release.apk` — 177081177 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.943` — Friday 1.0.943 (published 2026-12-02T20:25:02Z)
- release_id=466845942; draft=false; prerelease=false; target=73a079618072a55cd837c9dde97f1f0b933a7a63; assets=3.
  - `app-release.apk` — 177076469 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=3; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.940` — Friday 1.0.940 (published 2026-12-02T13:39:03Z)
- release_id=466361467; draft=false; prerelease=false; target=2c920f64141aa7241012c0b462b29c9e4c9d5c6e; assets=3.
  - `app-release.apk` — 177060089 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=42; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.939` — Friday 1.0.939 (published 2026-12-02T04:18:28Z)
- release_id=465808510; draft=false; prerelease=false; target=b390a0a82ef13d9884707d65e424e58a2b34b4fa; assets=3.
  - `app-release.apk` — 177027321 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.933` — Friday 1.0.933 (published 2026-12-02T02:55:14Z)
- release_id=465750568; draft=false; prerelease=false; target=3f0d29958e54fdd4169668e5f5b9becb8309fa53; assets=3.
  - `app-release.apk` — 177010933 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.919` — Friday 1.0.919 (published 2026-12-02T02:18:01Z)
- release_id=465724271; draft=false; prerelease=false; target=e1c8932d21bb1b5f19ffd6125fa0aa8b0c965276; assets=3.
  - `app-release.apk` — 177004957 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=8; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.907` — Friday 1.0.907 (published 2026-12-01T22:26:24Z)
- release_id=465536193; draft=false; prerelease=false; target=556b59726004ed4bb95d0fcce641f1ab04ba0a94; assets=3.
  - `app-release.apk` — 176967605 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=21; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.904` — Friday 1.0.904 (published 2026-12-01T20:25:51Z)
- release_id=465390717; draft=false; prerelease=false; target=c7040c34433c4cb79458ada1ec6ebf42f837bd26; assets=3.
  - `app-release.apk` — 176967605 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.903` — Friday 1.0.903 (published 2026-12-01T19:27:12Z)
- release_id=465310605; draft=false; prerelease=false; target=7bb30efb2b7090d571c1105b26a7005a77e056a0; assets=3.
  - `app-release.apk` — 176845769 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=4; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.901` — Friday 1.0.901 (published 2026-12-01T18:42:33Z)
- release_id=465236784; draft=false; prerelease=false; target=332f83bb4942d51354cd3b81e355120959348a4f; assets=3.
  - `app-release.apk` — 176845769 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.898` — Friday 1.0.898 (published 2026-12-01T15:49:35Z)
- release_id=465007707; draft=false; prerelease=false; target=e66d36a1cea66bf40f50ffeed78a7834bdfaab4b; assets=3.
  - `app-release.apk` — 176712665 bytes; downloads=7; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=17; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.897` — Friday 1.0.897 (published 2026-12-01T14:49:18Z)
- release_id=464926332; draft=false; prerelease=false; target=05de23aa2b7f869c560a870ad64606a1de2b551f; assets=3.
  - `app-release.apk` — 176703957 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=2; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.896` — Friday 1.0.896 (published 2026-12-01T13:47:00Z)
- release_id=464841179; draft=false; prerelease=false; target=836bab5eb475e83a5675e4cf57b10332ab9095ec; assets=3.
  - `app-release.apk` — 176703957 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=9; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.895` — Friday 1.0.895 (published 2026-12-01T12:47:03Z)
- release_id=464762574; draft=false; prerelease=false; target=1a23382cd5b3dc09cdf4e3fd81831e4663ee0342; assets=3.
  - `app-release.apk` — 176685653 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=13; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.894` — Friday 1.0.894 (published 2026-12-01T05:11:44Z)
- release_id=464310724; draft=false; prerelease=false; target=0a2abdc8b6a3c9595850df6bf9e2b57cda3e8f27; assets=3.
  - `app-release.apk` — 176685649 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.893` — Friday 1.0.893 (published 2026-12-01T04:22:57Z)
- release_id=464277754; draft=false; prerelease=false; target=db0b4e9b92d4febb9d26a671755834874024a5b6; assets=3.
  - `app-release.apk` — 176685649 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=8; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.892` — Friday 1.0.892 (published 2026-12-01T02:56:52Z)
- release_id=464218515; draft=false; prerelease=false; target=a987530245215e2122ff894cfe752ff955fca8b3; assets=3.
  - `app-release.apk` — 176685653 bytes; downloads=5; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=12; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.891` — Friday 1.0.891 (published 2026-12-01T02:34:25Z)
- release_id=464202927; draft=false; prerelease=false; target=17db426cd7871a23f33da2f9ab8f232026516d1e; assets=3.
  - `app-release.apk` — 176685649 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=2; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.889` — Friday 1.0.889 (published 2026-12-01T00:35:18Z)
- release_id=464118702; draft=false; prerelease=false; target=ecc51e7ec9bd67a763d7efc960448cdef9b4d05a; assets=3.
  - `app-release.apk` — 176683525 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=10; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.885` — Friday 1.0.885 (published 2026-11-30T22:37:42Z)
- release_id=464032240; draft=false; prerelease=false; target=cfbd90327a383e9c13b3e30b88af816eca450042; assets=3.
  - `app-release.apk` — 176519685 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=15; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.884` — Friday 1.0.884 (published 2026-11-30T20:29:37Z)
- release_id=463905470; draft=false; prerelease=false; target=a5edeab56d609f2e2f44d742b40a8f8181c3f7e9; assets=3.
  - `app-release.apk` — 176503305 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.883` — Friday 1.0.883 (published 2026-11-30T19:29:57Z)
- release_id=463842183; draft=false; prerelease=false; target=579fe0129ca3983535e1dcae90e38247acd17940; assets=3.
  - `app-release.apk` — 176503301 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.882` — Friday 1.0.882 (published 2026-11-30T16:33:21Z)
- release_id=463643406; draft=false; prerelease=false; target=b6c4599bfababef4e8aa251d21b0161bb748d032; assets=3.
  - `app-release.apk` — 176503305 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.881` — Friday 1.0.881 (published 2026-11-30T13:12:57Z)
- release_id=463392683; draft=false; prerelease=false; target=d7dc2f8ab29995ecf1f735d451410a452bd602ad; assets=3.
  - `app-release.apk` — 176503305 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=6; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.880` — Friday 1.0.880 (published 2026-11-29T15:35:21Z)
- release_id=462455200; draft=false; prerelease=false; target=b086bc8c3e8d5a369862cc2c63b4ab04bf8ce91e; assets=3.
  - `app-release.apk` — 176355849 bytes; downloads=9; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=25; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.877` — Friday 1.0.877 (published 2026-11-29T13:43:01Z)
- release_id=462380114; draft=false; prerelease=false; target=ad456dee0f547d0e98ab47c17a7165c86745870d; assets=3.
  - `app-release.apk` — 130005360 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=10; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.876` — Friday 1.0.876 (published 2026-11-29T12:58:56Z)
- release_id=462351550; draft=false; prerelease=false; target=517c95439f9a99367a4d2cc603ea0f2af702538f; assets=3.
  - `app-release.apk` — 130005360 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.875` — Friday 1.0.875 (published 2026-11-29T11:57:45Z)
- release_id=462315064; draft=false; prerelease=false; target=54ba9af9c559c22050fae96501586a24cdaa10c2; assets=3.
  - `app-release.apk` — 129988976 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=10; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.873` — Friday 1.0.873 (published 2026-11-29T11:22:07Z)
- release_id=462294287; draft=false; prerelease=false; target=8f1ce3c2dfc5383a7ac81b1e0b3e4fcc74879463; assets=3.
  - `app-release.apk` — 129988976 bytes; downloads=4; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=7; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.869` — Friday 1.0.869 (published 2026-11-29T03:04:18Z)
- release_id=462033520; draft=false; prerelease=false; target=a2bd99d46302e4148d0298bfc61668e2fd639863; assets=3.
  - `app-release.apk` — 129972320 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=12; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.867` — Friday 1.0.867 (published 2026-11-29T02:33:58Z)
- release_id=462019945; draft=false; prerelease=false; target=c7b15b0c705308a26b662502329f384c09bf4dca; assets=3.
  - `app-release.apk` — 129972320 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.828` — Friday 1.0.828 (published 2026-11-28T21:39:42Z)
- release_id=461878650; draft=false; prerelease=false; target=6eec725789d9a013793b24d945b419ce04f13111; assets=3.
  - `app-release.apk` — 129935792 bytes; downloads=9; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=49; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.747` — Friday 1.0.747 (published 2026-11-28T18:16:01Z)
- release_id=461760496; draft=false; prerelease=false; target=6a1176f992dc2c5cafc1fcd8a5a1f699c2b5aee4; assets=3.
  - `app-release.apk` — 129903028 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=74; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.657` — Friday 1.0.657 (published 2026-11-28T13:49:12Z)
- release_id=461591610; draft=false; prerelease=false; target=e4e53c65f4e46e4219b6a3534c7a2258d95df066; assets=3.
  - `app-release.apk` — 129853876 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=64; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.653` — Friday 1.0.653 (published 2026-11-28T08:01:41Z)
- release_id=461397529; draft=false; prerelease=false; target=42b716a8f1d5c3b876b969eb72a09ab4673d32cd; assets=3.
  - `app-release.apk` — 129837492 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.639` — Friday 1.0.639 (published 2026-11-28T07:02:26Z)
- release_id=461369535; draft=false; prerelease=false; target=bee8435e7b2aacdc41ca3f5177de631efe019fa6; assets=3.
  - `app-release.apk` — 129804724 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=22; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.631` — Friday 1.0.631 (published 2026-11-28T01:59:45Z)
- release_id=461229247; draft=false; prerelease=false; target=3af5f9480b22705eb25b32aa27b7551d88677efe; assets=3.
  - `app-release.apk` — 129802992 bytes; downloads=5; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=24; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=10; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.611` — Friday 1.0.611 (published 2026-11-28T00:54:06Z)
- release_id=461197946; draft=false; prerelease=false; target=076eaa376654bae037f3598ff1f35b892ca46556; assets=3.
  - `app-release.apk` — 129786608 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=25; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.610` — Friday 1.0.610 (published 2026-11-27T21:13:29Z)
- release_id=461069330; draft=false; prerelease=false; target=3212211c915644e2ceb2f8e524baaee4dad644b4; assets=3.
  - `app-release.apk` — 129737452 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=19; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.609` — Friday 1.0.609 (published 2026-11-27T21:01:25Z)
- release_id=461060584; draft=false; prerelease=false; target=c77a5e952f9f37562357db7d7aea88b2e83b686a; assets=3.
  - `app-release.apk` — 129737452 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.601` — Friday 1.0.601 (published 2026-11-27T18:24:48Z)
- release_id=460940357; draft=false; prerelease=false; target=399a97e0cfc290c61447c697bf0d5fce7e6aff39; assets=3.
  - `app-release.apk` — 129721072 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=19; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.588` — Friday 1.0.588 (published 2026-11-27T17:31:32Z)
- release_id=460895411; draft=false; prerelease=false; target=b8fbbc0ffa0ec1a039fe37baa574f078ed6470c1; assets=3.
  - `app-release.apk` — 129719620 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=24; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.583` — Friday 1.0.583 (published 2026-11-27T16:24:28Z)
- release_id=460833653; draft=false; prerelease=false; target=7f3b4e5cd0970aa79db2a187adf0591c952f3536; assets=3.
  - `app-release.apk` — 129718028 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=14; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.577` — Friday 1.0.577 (published 2026-11-27T13:02:59Z)
- release_id=460609041; draft=false; prerelease=false; target=030385767c7036ab2ca2b49227c0326dc936ae7c; assets=3.
  - `app-release.apk` — 129717576 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=12; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.571` — Friday 1.0.571 (published 2026-11-27T12:34:42Z)
- release_id=460580820; draft=false; prerelease=false; target=31cfbeb99bde12fda64aa31534b63d3dbb7d8c33; assets=3.
  - `app-release.apk` — 129715136 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=15; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.569` — Friday 1.0.569 (published 2026-11-26T23:27:06Z)
- release_id=459995321; draft=false; prerelease=false; target=0187fbd90a2ce488b5372e3364f213d266650a0e; assets=3.
  - `app-release.apk` — 129714460 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=4; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.568` — Friday 1.0.568 (published 2026-11-26T23:05:47Z)
- release_id=459983528; draft=false; prerelease=false; target=15ce678a89bd9609bbe8352cc082a1579e1cf769; assets=3.
  - `app-release.apk` — 129713136 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.567` — Friday 1.0.567 (published 2026-11-26T17:59:41Z)
- release_id=459749251; draft=false; prerelease=false; target=54dad1cc456c759e82bbc878ac3d68e06b2998fd; assets=3.
  - `app-release.apk` — 129713136 bytes; downloads=2; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=5; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.548` — Friday 1.0.548 (published 2026-11-26T07:17:18Z)
- release_id=459072722; draft=false; prerelease=false; target=9084f09106ffb80e5a1f19a552a2a027f626bdcb; assets=3.
  - `app-release.apk` — 129756844 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=46; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.547` — Friday 1.0.547 (published 2026-11-26T05:23:59Z)
- release_id=458994752; draft=false; prerelease=false; target=27a712b097d29523335939ab321313a82bcdc587; assets=3.
  - `app-release.apk` — 129755264 bytes; downloads=27; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=9; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.543` — Friday 1.0.543 (published 2026-11-25T23:58:00Z)
- release_id=458780003; draft=false; prerelease=false; target=65aaf89168c07ee1dd25a6989664ade3143ea68f; assets=3.
  - `app-release.apk` — 129738880 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=16; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.539` — Friday 1.0.539 (published 2026-11-25T08:20:01Z)
- release_id=457822702; draft=false; prerelease=false; target=f037ee8a99ffb789ab6ece2c700724167c7a7086; assets=3.
  - `app-release.apk` — 129672336 bytes; downloads=12; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=54; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.538` — Friday 1.0.538 (published 2026-11-25T07:49:34Z)
- release_id=457795552; draft=false; prerelease=false; target=5eb761d79e88939aef6da5e12bbe12bbc5c9c8cd; assets=3.
  - `app-release.apk` — 129655952 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=6; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.528` — Friday 1.0.528 (published 2026-11-24T14:55:51Z)
- release_id=456913831; draft=false; prerelease=false; target=78687c1756a9922eee2127e8d2ab186bb78ea00c; assets=3.
  - `app-release.apk` — 129648816 bytes; downloads=12; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=63; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.522` — Friday 1.0.522 (published 2026-11-24T13:30:05Z)
- release_id=456804914; draft=false; prerelease=false; target=0926005d5155a52535ed0e760306b26ac2c7a196; assets=3.
  - `app-release.apk` — 129644412 bytes; downloads=4; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=65; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.521` — Friday 1.0.521 (published 2026-11-24T13:13:52Z)
- release_id=456785448; draft=false; prerelease=false; target=b6f6d8e8c994f41f6138f5f5561e2c2df366674b; assets=3.
  - `app-release.apk` — 129628028 bytes; downloads=5; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=12; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.520` — Friday 1.0.520 (published 2026-11-24T00:13:56Z)
- release_id=456151785; draft=false; prerelease=false; target=5134f98e0b5b859c5348901ad6f81097dda0a7c5; assets=3.
  - `app-release.apk` — 130853290 bytes; downloads=5; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.512` — Friday 1.0.512 (published 2026-11-23T23:08:57Z)
- release_id=456107058; draft=false; prerelease=false; target=8027efdbdb649636ea7d5f695102f5a8ef7e23f3; assets=3.
  - `app-release.apk` — 130853290 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=49; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.510` — Friday 1.0.510 (published 2026-11-23T18:27:20Z)
- release_id=455823277; draft=false; prerelease=false; target=24e653589fa623ce5819387a9179dfe878a0a720; assets=3.
  - `app-release.apk` — 130853290 bytes; downloads=4; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.509` — Friday 1.0.509 (published 2026-11-23T17:06:56Z)
- release_id=455734004; draft=false; prerelease=false; target=c5067f92fbb16b6e34da19b954b3d79ae4837cba; assets=3.
  - `app-release.apk` — 130836906 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=16; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.508` — Friday 1.0.508 (published 2026-11-23T16:39:15Z)
- release_id=455698594; draft=false; prerelease=false; target=27b997c87c31c3d4e0ce88c5f59dc0f4f50fdf1b; assets=3.
  - `app-release.apk` — 130836906 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=13; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.506` — Friday 1.0.506 (published 2026-11-23T14:55:11Z)
- release_id=455571445; draft=false; prerelease=false; target=36c87d67e50cb39751bbe7415cc81fae86e973dc; assets=3.
  - `app-release.apk` — 130819706 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=20; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.492` — Friday 1.0.492 (published 2026-11-22T14:35:26Z)
- release_id=454509526; draft=false; prerelease=false; target=8cc07c8feb4726e8028f169d4f6b96bcac259e19; assets=3.
  - `app-release.apk` — 130655047 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=133; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.491` — Friday 1.0.491 (published 2026-11-22T07:15:21Z)
- release_id=454271390; draft=false; prerelease=false; target=302ebfd17966fc6a5100e9c2e4a12efc8cd590e0; assets=3.
  - `app-release.apk` — 130638663 bytes; downloads=3; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=22; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
### `friday-v1.0.477` — Friday 1.0.477 (published 2026-11-22T06:12:31Z)
- release_id=454243652; draft=false; prerelease=false; target=a604f38c2251fcce3685032f1976694fd7a36a08; assets=3.
  - `app-release.apk` — 130638659 bytes; downloads=1; content_type=application/vnd.android.package-archive; FOUND, asset bytes not individually downloaded/verified.
  - `friday-release-metadata.json` — 369 bytes; downloads=11; content_type=application/json; FOUND, asset bytes not individually downloaded/verified.
  - `friday.apk.sha256` — 77 bytes; downloads=1; content_type=application/octet-stream; FOUND, asset bytes not individually downloaded/verified.
- All 89 release records and their attached asset metadata were enumerated. Only the current signed release candidate artifact 1.0.1520 and the latest 1.0.1520 APK were cryptographically inspected; older release assets were not downloaded or signature-verified.


## Workflow inventory and artifact/privacy observations — 2026-12-19

### All 16 workflow files found and high-level inspected
- `analyze-device-logs.yml`: owner-triggered or log.zip path-triggered, privacy-filtered device-log analysis; last run not found in latest 100 global runs.
- `antigem-bridge-regression.yml`: focused JDK/Gradle regression tests; no run in latest 100.
- `build.yml`: main CI; builds app, prepares embedded OmniRoute runtime, runs six JVM shards, emulator/instrumented tests, source audit, release gate and failure report. Latest relevant run #50440368012; debug job passed, disposable emulator still in progress at audit time.
- `candidate-sandbox-contract.yml`: reusable build/lint-only sandbox contract and evidence verification; no run in latest 100.
- `candidate-sandbox.yml`: reusable isolated candidate verification with Android/JADX tooling; no run in latest 100.
- `device-report.yml`: owner issue-triggered workflow archives sanitized device reports as Actions artifacts; cloud/GitHub issue relay, not a model API; no run in latest 100.
- `extract-1463-forensic-report.yml`: historical forensic ZIP validation/extraction; no run in latest 100.
- `formal.yml`: Lean 4 formal contract build; no run in latest 100.
- `friday-identity-migration.yml`: one-time high-privilege migration with contents:write/actions:write; trigger file `.friday-identity-migration.trigger` is absent from current main tree, so not active; no run in latest 100.
- `friday-live-control-v2.yml`: Node 22 service check/test for the live-control service; no run in latest 100.
- `inspect-uploaded-screenshots.yml`: validates and extracts four root screenshot archives and uploads raw screenshots as a 7-day Actions artifact.
- `opencode-builder.yml`: hosted OpenCode coding agent; defaults to OVHcloud endpoint `oai.endpoints.kepler.ai.cloud.ovh.net`; this is a hosted AI API and conflicts with current hard constraints. PR #526 disables hosted Builder inference but is not merged.
- `rea-assimilation-contract.yml`: Node syntax and contract tests for REA evidence converter; no run in latest 100.
- `rea-investigation.yml`: GitHub Actions REA static APK investigation, downloads JADX/Shizuku/Termux public assets; no recent run in latest 100.
- `rea-neomas-investigation.yml`: headless Chrome/REA investigation of public Neomas website; no recent run in latest 100.
- `release.yml`: signed candidate build; publication owner-dispatched and defaults false. Latest run #50227605518 succeeded with publication withheld by design.
- The latest 100 global workflow runs contain only `build` and `Friday signed release`; 14 other workflow files have no run in this 100-run window. Their last historical run/status and all older job logs remain NOT EXAMINED.
- External action versions are pinned mostly by major tags (e.g. checkout@v4, upload-artifact@v4, setup-java@v4); no comprehensive action SHA pinning audit was completed.

### Screenshot archive result and public exposure risk
- `inspect-uploaded-screenshots.yml` succeeded on run #48902943396 (job #150398370382).
- The workflow extracted 235 image files: 57 from `New Folder 1.zip`, 62 from `New Folder 2.zip`, 49 from `New Folder 3.zip`, 67 from `New folder.zip`.
- It uploaded raw images plus manifest as public-repository Actions artifact `friday-screenshot-review`, artifact ID 16583303838, size 74,870,071 bytes, retention 7 days. No redaction is performed by the workflow.
- The ZIPs themselves are tracked in the public repository and total ~71.2 MiB. Their contents were not visually inspected in this audit because screenshots may contain private on-screen data. Treat this as a potential privacy exposure until owner confirms they are safe to publish; do not repeat any personal screenshot content or delete the archives without explicit owner direction.
- The older `New folder.zip` filename has a prior history entry (2026-11-18) with commit message `security: remove private owner archive from public repository tree`, then a new upload on 2026-12-11. The current file is a new commit/blob and the screenshot workflow reports 67 images, but content identity versus the removed archive was not verified.

### Latest build run #50440368012 artifact inventory
- `friday-omniroute-android-runtime`: 368,000,000+ bytes, 3-day retention; huge Node/OmniRoute runtime package.
- `unverified-debug-apk-candidate`: 268,571,689 bytes, 3-day retention.
- `friday-whole-repository-source-audit`: 122,xxx bytes.
- `friday-whole-app-code-trace`: ~1 MiB.
- `friday-sentinel-capability-inventory`: ~8 KiB.
- `friday-python-coverage`: ~7 KiB.
- The build job itself has passed; the disposable Android emulator job was still in progress when this inventory was captured. Artifact retention and duplicate packaging are major CI storage/size costs.


## Live objective ledger and Builder state — 2026-12-19

Fresh read-only `objectives.status` from the connected phone:
- `objective_count=7`; `phase_count=9`; `task_count=67`.
- Objectives A–E are `UNASSESSED`; F and G are `REASSESSMENT_REQUIRED`.
- All nine phases are `REASSESSMENT_REQUIRED` after the plan hash changed.
- Execution state: `OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION`.
- Six parent assessment tasks are queued; no eligible child tasks exist.
- The first parent task has `STALE_PLAN_CHANGED`; the remaining A–E tasks have repeated `BUILDER_RATE_LIMITED` blocks. `resume_requires_owner_action=true`.
- Builder status from the connected phone: no local execution authorization, no local source synthesis, no cloud resources/free workers, and no active build. The prior attempt was rate-limited. No Builder task was kicked during this audit.
- A separate `tasks.list` read returns the Task Inbox (5 tasks, 4 completed, 1 failed); it is **not** the 67-entry objective execution ledger and must not be conflated with it.
- The objective ledger's complete 67 task records are not exposed in the current `objectives.status` response (it truncates after 18). The remainder are **NOT EXAMINED**. No task was changed.

### Objective completion meanings, reconciled from the canonical delivery plan and controlling brain brief
- **A — First installed individual:** Friday is installed, signed, offline-capable and durable on the phone; her identity, private memory and local inference survive same-signature updates; the first real neural response is verified on-device, not inferred from a green build.
- **B — Voice presence:** complete speech input → understanding → response → speech output on the phone, including interruption/turn-taking and the required language quality; no network fallback is mistaken for offline voice.
- **C — Individual development:** a persistent individual with causal experience, autobiographical/semantic memory, relationship continuity, corrections and measurable learning; not merely a persona prompt or a transcript store.
- **D — Universal perception/action:** safely perceive and understand relevant phone/user context, choose authorized capabilities, execute actions and verify outcomes; no fake success or unverified system control.
- **E — Nano/Liquid Symbiosis:** adaptive, resource-aware cognition that routes work among memory, algorithms and replaceable local models, preserves battery/RAM, and demonstrates measured improvement on the actual host.
- **F — Builder/self-development:** inspect the live repository, understand dependencies, plan, implement, test, repair, review and deliver installable builds through GitHub CI with provenance and rollback; no unverified remote worker or local shell execution.
- **G — Immune/recovery system:** detect faults, isolate them, preserve identity/memory, recover safely, verify repair and learn from failure without corrupting the individual.
- Across all objectives, the canonical brain brief makes the model a replaceable computational resource that Friday reaches through her own orchestration/nervous system. Model size or token throughput is not the success criterion.


## Production cognitive-path reachability audit — 2026-12-19

- The real production path is assembled in `onefriday/TurnPathAssembly.kt`: it constructs `FridayIndividual`, `UnifiedProcessAlgorithm`, the cognitive engine and latency pipeline. This is not merely test-only code.
- `CognitiveEngine` receives a model-call capability and can invoke the currently managed language model. The model-free path exists, but it is a bounded seed/expression path; it does not yet provide the same open-ended language/reasoning capability as the model path.
- `FridayIndividual` is constructed in production and participates in the individual/experience path. It is a genuine foundation, but its presence alone does not prove autonomous developmental learning or cross-session recall quality.
- `GlobalNervousSystem` exists in source, but the CI lexical code trace found references only from legacy research/tool-builder prototypes, not the production `TurnPathAssembly` path. Treat it as source-present but not production-wired.
- The production orchestrator is currently `UnifiedProcessAlgorithm` plus the latency/capability pipeline. The controlling brain brief says extend the existing `GlobalNervousSystem` and `UnifiedProcessAlgorithm` rather than replacing them; that integration remains incomplete.
- The connected phone reports the active model provider as `HEURISTIC`, no loaded model, and no neural token generation. Thus production currently exercises the model-free/heuristic path, not the intended first neural response.
- The current design has moved beyond a single prompt wrapper, but it is not yet the model-agnostic, Friday-owned cognitive system described in the outcome brief. The next architecture work must make Friday's need/state decide when and how to call models, rather than letting the model be the default source of all behavior.


## Verified PR #523 Q8 harness stage — run #50440368012 (2026-12-19)

- The exact assembler failure was fixed in branch commit `6e035798f2807ada604e597c5675c99ecc671faf`: generated `ldr x2, =#<output_size>` became `ldr x2, =<output_size>` so GNU AArch64 GAS emits a literal-pool load for the large output size.
- Before: run #50439155988 failed at `q8_test.s:13` with `immediate cannot be moved by a single instruction`.
- After: run #50440368012 completed **successfully**. All six JVM shards passed; debug APK build passed; aggregate JVM evidence passed; disposable Android emulator instrumentation passed **127 tests, 1 skipped, 0 failed**; native worker test reported `worker_test: all groups passed (7.4s)`.
- The AArch64 worker-launch instrumentation test was skipped on the x86_64 emulator (architecture mismatch); this is not physical-device acceptance. No real phone model was loaded and no neural tokens were generated.
- The failure-to-source trace artifact recorded 46 stack-frame occurrences, but these resolved to Android Binder/Parcel stubs plus the expected simulated VoiceService crash. The trace explicitly says it is navigation evidence, not root-cause proof. No new product failure was established by that trace.
- The run packaged only an **unverified debug candidate** and test evidence. Mainline signing gate was skipped for this PR branch; no installable signed build was produced from this PR.
- This verifies the Q8 worker/harness stage only. It does **not** validate raw GGUF direct mapping, install-time conversion, file-backed memory accounting, physical RMX3472 loading, reserve preservation, OOM/ANR behavior, or five-turn continuity. PR #523 remains Draft and must not be merged while the accounting under-count remains.


## Fresh connected-phone snapshot — 2026-12-19 (read-only)

- Installed app: `1.0.1516`, versionCode `2516`; source revision `8d4d127ff443ea2ead08c17008d1226f9a953bfb`; Android API 34.
- Network transport, battery, Shizuku, microphone permission, speech-recognition service and voice host report ready. Network readiness explicitly means active transport only, not verified Internet.
- Available RAM: **2,413,961,216 bytes** (~2,300 MiB). Available storage: **6,558,106,600 bytes** (~6.11 GiB).
- Native inference library present; inference service is `SERVICE_READY_NO_MODEL`; model runtime degraded; bootstrap is `WAITING_FOR_HOST_CAPACITY`; active model count 0; active generation count 0; active point embeddings 0.
- Three GGUF inventory entries = one catalog model + two imported private-vault files. Model import idle; no model load or conversion was started.
- Voice host is bound/ready, but this is not end-to-end quality proof. Voice events: 115; recognizer-created 26; sessions started 26; cancellations 28; empty results 8; final transcripts 5; accepted turns 4; TTS started/completed 7; replies delivered 4; STT failures 13, last code `PLATFORM_RECOGNIZER_ERROR`.
- Speech-recognition checks for `en-US` and `ar-EG` report `CHECK_ERROR`. Offline Moonshine English model is present; Arabic Moonshine model is absent; Silero VAD is present. No Kokoro or Nabra Arabic TTS model is present. Android system TTS engine exists, but no acoustic quality acceptance was run.
- Event count 144; failure count 15. These are aggregate counters, not 15 proven product defects.
- Engineering command queue: 0 pending, 1,890 completed, 0 quarantined; ledger integrity `VERIFIED`; 3,524 ledger events; capacity 32. Queue is empty and healthy; it is separate from the 67 objective execution tasks.
- Snapshot privacy flags confirm no conversation text, credentials, model error text, personal files/memory, raw event messages, screen/notification content, transcripts or audio were included.


## PR #523 memory-accounting recheck after latest commit

- Latest `GgufInspector.kt` explicitly requires `fileBackedWeightBytes == 0` for raw GGUF and comments that Q8_0 layout is not assumed to match the engine's converted row layout. It counts Q8 conversion bytes as resident/anonymous. This is materially safer than the earlier direct-mapping undercount.
- `NanoAwareAarch64AsmBackend.kt` explicitly states that no GGUF matrix is proven to be in native engine layout and refuses file-backed accounting. It passes the raw GGUF path to the worker only after the conservative RAM admission check.
- `OfflineModelLibrary.importFromUri` still copies, hashes, inspects and atomically installs the raw GGUF; it does not produce a native-layout artifact.
- `ResidentModelBootstrapWorker` still loads the raw GGUF through the worker. `GgufNativeConversionSource` captures the metadata/tensor descriptors/tokens/merges needed for a converter, but no Kotlin/native converter class or verified `.asmbin` vault path is present.
- Updated assessment: I did **not** find raw GGUF weights being counted as file-backed in the current PR #523 branch; the earlier undercount appears addressed conservatively in source. However, the native-layout mismatch and missing install-time converter remain unresolved, and there is no physical-device load/peak-RAM evidence. Keep PR #523 Draft and do not merge until converter, artifact verification, conservative working-set accounting, and physical-phone acceptance all pass.


## Detailed phone diagnostics and model admission — fresh reads 2026-12-19

### Model runtime (`models.status`)
- Active provider is `HEURISTIC`, explicitly described as a deterministic fallback, not neural generation. Only available provider is `HEURISTIC`; resident/reasoning/voice/vision tiers are all unloaded and no model handle is cached.
- Catalog Qwen3 0.6B Q4_K_M: file present, 396,704,416 bytes, catalog installation verified; profile estimates 428 MiB resident weights (205 direct + 218 converted Q8 + 6 auxiliary), but admission is blocked. Required memory 2,507 MiB including 512 MiB worker allowance and 1,536 MiB Android reserve; host estimate 1,966 MiB. Shortfall 541 MiB.
- Imported Qwen3.5 2B: 1,270,808,032 bytes; Qwen3 0.6B Instruct AWQ: 396,704,416 bytes. Both are present and size-matched, but state is explicitly `PRESENT_SIZE_MATCHED_NOT_CHECKSUM_VERIFIED`; do not treat them as trusted or runnable. Qwen3.5 estimates 1,447 MiB resident and needs 3,526 MiB; host estimate 1,966 MiB; blocked.
- Resource admission: effective headroom 0 MiB; system available sample 2,303 MiB; total RAM 7,397 MiB; Android threshold 432 MiB; low-memory flag false; thermal level 2, thermal status available but measured; battery 39%, not charging; recent OOM kills 0. The preflight's reason explicitly says thermal pressure is high and to wait for cooling.
- The model-load failure log contains one classified, retryable `ModelManager.load` failure: `RESOURCE_EXHAUSTION`, attempt 1. This aligns with the preflight block; it is not evidence of a native crash or a model-format defect.
- No model load was attempted during this audit.

### Process exits
- Five Friday-package process exits are recorded, all classified `NATIVE_CRASH`: one `ai.friday.assistant:voice` exit and four `ai.friday.assistant:omniroute` exits. Android reports PSS/RSS as zero for these historical exit records; no low-memory kill is recorded. The four OmniRoute process crashes support retiring that gateway; they do not prove the voice crash had the same cause.

### Diagnostics status and voice lifecycle
- `recent_failure_count=1`; `phone_action_trace_event_count=14`; `crash_record_count=10` (broader crash ledger, not identical to the five process-exit records).
- Voice lifecycle retains 115 content-free events; 40 are returned per diagnostics read and the result is truncated. Events include recognizer creation/session start, empty recognition results, final transcripts, accepted turns, TTS start/completion, cancellations and reply delivery. No transcript or audio content was exposed.
- Turn trace is enabled but its detailed record count is unavailable. Shizuku telemetry is available and recent: 2,152 MiB available, 7,397 MiB total, CPU load 24.11%, one helper process, zero helper termination requests. Android ActivityManager reports 2,422 MiB available; the diagnostics snapshot reports 2,413 MiB. The model admission sample differs (1,966 MiB host estimate), so admission uses its own more conservative sample.
- Shizuku PSI is unavailable; no PSI values are inferred.

### Engineering event ledger
- `events.observe` reports integrity `VERIFIED`, head sequence **3,533**, head hash `a9b289a8e9c7af215448ae6821c66d5d540e7cdd975edd690dfc82c1d5c2fddf`.
- The read returned the first 50 events only, with `has_more=true` and `next_cursor=50`. The remaining 3,483 event records were **NOT EXAMINED** individually. Early sample events 1–17 include historical `command_source_revision_mismatch` failures and one `ui_scope_mismatch`; later sampled operations complete. Do not conflate these old engineering-command ledger failures with the single current ModelManager failure.


### Builder runtime status — fresh read 2026-12-19
- Builder has 0 candidates, 0 jobs, 0 active jobs, 0 pending actions; queue is idle; auto-execution is false.
- `provider_policy=NO_ADDITIONAL_PAYMENT`; `execution_backend=UNAVAILABLE`; `can_execute_candidate=false`; no cloud worker resources are configured.
- Last failure code is `APPROVAL_POLICY_MISSING`. This is a separate blocker from cloud provider removal: Builder has neither an available local execution backend nor a configured owner-approval policy. The live state does not prove that candidate generation, tests, or GitHub delivery work.
- The new local-only app policy deliberately empties cloud provider pools. Builder therefore remains blocked until a local execution backend and explicit approval policy are implemented and tested. No cloud fallback should be restored.


## Execution update — local-only runtime and Builder safety (source changes, not yet verified)

A stacked draft PR, **#528**, on branch `security/disable-in-app-cloud-providers-20261219` implements the following. These are source changes only; the connected phone still runs the previously installed build and has not exercised them.

### Removed/disabled remote AI paths
- Central `FridayLocalOnlyPolicy`: external inference, Builder cloud providers, remote phone decisions and embedded OmniRoute are false; all Builder source changes require owner approval.
- `AndroidPlatformPorts` now returns empty external and Builder provider lists; `TurnPathAssembly` also gates both lists through the central policy.
- Removed ChatGPT plan-seat, Anthropic, OmniRoute and Jev account/provider UI from Settings.
- Removed OmniRoute auto-start, Android manifest service registration, Node/CMake target, CI build/release packaging, JNI source and preparation scripts.
- Deleted OmniRoute service/runtime/provider/management/browser implementation and its tests.
- Deleted ChatGPT plan-seat auth/credential/worker/provider implementations and tests; deleted Anthropic provider/task-worker implementations and tests; deleted Jev API client/key store and remote-client tests.
- Replaced phone-action decision logic with a deterministic local policy: only recognized reversible low-risk commands execute immediately; arbitrary taps, private text entry and consequential actions require explicit confirmation. No remote judge is constructed.
- Historical ChatGPT/Anthropic/Jev proposal docs were retained but marked superseded by the current local-only constraint.

### Builder fail-closed behavior
- Removed cloud-only `BuilderCloudTaskWorker` and `ObjectiveBuilderCandidateExecutor`.
- `ObjectiveExecutionWorker` no longer dispatches hosted decomposition, candidate synthesis or second-pass review. Existing GitHub CI/sandbox evidence reconciliation remains; unavailable local decomposition/review is recorded as blocked/incomplete, never passed.
- Kept `ObjectiveCloudDecompositionWorker` only as a compatibility shim for persisted WorkManager requests; it records that legacy cloud work is disabled and performs no network/model call.
- Local model decomposition parsing now forces `requires_owner_approval=true`; the durable ledger independently applies the same central policy. Executor state is `LOCAL_MODEL_REQUIRED`; queued source tasks are reported as `WORK_BREAKDOWN_READY_AWAITING_OWNER_APPROVAL`.
- The in-app local Builder inference backend and owner-approval UI are still **not implemented**. The Builder therefore remains unavailable rather than silently falling back to cloud. Live phone status still reports 0 candidates/jobs, `execution_backend=UNAVAILABLE`, and `APPROVAL_POLICY_MISSING` because the new source is not installed.

### Verification state
- Added `tools/friday-builder/test_local_only_app_runtime_policy.py` to assert provider pools are empty, remote UI/services/build artifacts are absent, retired provider implementations are absent, the legacy worker is non-networking, and Builder tasks cannot self-approve.
- Reworked phone decision and objective-decomposition tests for local-only behavior.
- Latest CI run observed: **50446417230**, queued at the time of this ledger update on commit `c1b70f85`. Earlier runs on intermediate commits were cancelled by newer pushes; they are not verification.
- **Not yet verified:** Kotlin compilation, JVM suite, Android instrumented suite, release packaging, APK size delta, and on-phone behavior. Do not call this stage shipped until a final CI run passes and an installable APK is produced.
