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
