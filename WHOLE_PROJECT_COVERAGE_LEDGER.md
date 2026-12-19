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
