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
| GitHub branches | 100 returned on first page | 1 (page sampled) | Cursor indicates further pages; all branch heads/ages not enumerated |
| Pull requests | 8 open surfaced; 100 closed results capped | PR #523 inspected; open list summarized | All PRs beyond caps, every closed PR and all comment/review threads |
| Issues | 100 open/closed search caps | Recent open issue list summarized; #24 not fully reviewed | All issue bodies/comments and older pages |
| Releases | 30 requested | Latest returned release record sampled | Full release pagination, asset verification and latest signed candidate reconciliation |
| Actions workflows | 16 found | build.yml inspected in part | Remaining workflow contents/triggers/permissions |
| Actions runs | 10,346 total reported; 30 recent PR runs; 15 recent main runs | Recent runs summarized; latest failed run jobs/artifacts and debug job logs inspected | Full history, all workflows, durations/flakiness/skipped/artifacts |
| Source directories | root dirs found incl. mobile, scripts, runtime, services, governance, tools, third_party, etc. | selected paths only | Every directory/module/package recursively |
| Tests | test paths found in CI/logs; Q8 test inspected | Q8 test and script inspected | Every test and whether it can fail; coverage and mutation quality |
| Dependencies/licenses | Gradle root config found | root plugins sampled | full Gradle graph, native vendored dependencies and license inventory |
| Other repos/services | pinned `jpr5/llm.asm`, `ggml-org/llama.cpp`, `Qwen/Qwen3-0.6B-GGUF`, OmniRoute embedded runtime surfaced in scripts/workflow | pins/roles sampled | live external repo/service health, full provenance/license review |
| Connected phone | plan/report references identify RMX3472 | historical device evidence read | live connection unavailable here; current telemetry/crashes/model/runtime/install/source-vs-main not freshly queried |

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
