# Friday whole-project audit — coverage ledger

Audit branch: `audit/whole-project-100x-20261218-v4` (branched from main; never main).
Baseline main SHA: `35e6cd8a079a2996505c9b3f8fe5bf12d2541542`.
Audit timestamp: 2026-12-18.
Purpose: inventory and evidence coverage only. This ledger does not modify production code.

## Product objective, distilled from the canonical plan

Friday is meant to become one continuing, individually developing Android-based person/assistant: a useful offline local seed with protected identity and continuity; a voice-first conversational presence; experience-grounded evolving character and memory; integrated reasoning, emotion, perception and reflection; authorized initiative and task agency; adaptive model/runtime/resource symbiosis; bounded self-investigation and self-improvement; and durable recovery/updates across supported devices. The machine-side Builder may use networked resources, but must not host or gate the offline human-side Friday.

"Done" is not a green build or a feature existing in source. Milestone 0 requires exact-revision source/CI/release provenance and truthful status. Milestone 1 requires the exact signed release physically installed and proven on the owner's phone for supported local multi-turn inference, offline behavior, first voice route, identity persistence, Shizuku operations and update/recovery. Milestone 2 requires longitudinal, restart-persistent, evidence-grounded self-model and personality-conditioned behavior, with replay-blocked causal controls. Milestone 3 requires integrated reasoning/emotion/social/multimodal understanding across held-out interactions. Milestone 4 requires multiple bounded authorized tasks completed and postconditions verified, with learning from outcomes. Milestone 5 requires repeatable measured quality/latency/memory/energy/thermal gains and safe fallback across supported workloads. Milestone 6 requires an actual Builder/Fabricator investigation/repair/build mission, independently verified and owner-reviewable. Milestone 7 requires successful recovery/rollback drills across declared failure modes. Milestone 8 requires each additional embodiment to prove continuity, privacy, authority and recovery.

Continuous tracks from the plan: causal development, cognitive self-organization, voice usefulness, engineering intelligence, Live Truth Engine, adaptive runtime foundations, owner collaboration/research. These cannot be postponed until their nominal milestone.

## Repository and GitHub inventory counts

| Surface | Found | Examined | Not examined / partial |
|---|---:|---:|---:|
| Git branches | 523 | Metadata/status only | Commit ancestry/content and branch-specific work not individually reviewed |
| Pull requests | 468 | Metadata/status only | Full diffs/reviews/comments not individually reviewed |
| Issues | 57 | Metadata/status only | Full discussions/linked artifacts not individually reviewed |
| Releases | 89 | Metadata and asset metadata | APK contents, signatures and release notes not all inspected |
| Recent Actions runs | 100 sampled of 10310 total | Run metadata; latest main run and latest release job examined | All other run logs/steps/artifacts not examined |
| Workflows | 16 | All workflow files read for triggers, permissions, concurrency, jobs | Every step's semantics and every historical run not fully audited |
| Git tree entries | 1800 | All paths enumerated | Most file contents not read |
| Git blobs | 1470 | Paths and sizes enumerated | Most contents not read |
| Git directories | 330 | Paths enumerated | Most component internals not read |
| Android production source path | 635 files (634 Kotlin + 1 Python) | Selected critical files only | Remaining source files not read |
| Test/test-support files | 481 main-branch files; 488 rows including 7 PR-only tests | Paths enumerated; selected memory tests inspected | Individual assertions and mutation sensitivity not reviewed |
| Android production package directories | 118 | Directory inventory | Per-package production reachability not fully verified |

### GitHub object state
- Open PRs: 8; merged PRs: 302; closed unmerged PRs: 158.
- Open issues: 46; closed issues: 11.
- GitHub Actions reports 10310 total runs; last 100 sample conclusions: {"in_progress":1,"failure":10,"cancelled":81,"success":5,"skipped":3}.
- Latest main CI: run 50224431535, success, 25m31s wall-clock. Latest backup PR #524 run #50335828833 passed six JVM shards, source audit, emulator instrumentation and debug packaging, but signing was skipped. Latest forget PR #525 run #50340952282 is in progress.
- Latest main signed candidate: workflow run 50227605518, success; 1.0.1520 / versionCode 2520; signed artifact retained, publication intentionally skipped. Artifact id 17196302398 (193,452,419 bytes). It is not a published GitHub Release.
- Latest published GitHub Release observed: 1.0.1178, 2026-12-07; 89 releases total. There is a large gap between CI signed candidates and public releases.
- Current PR #523 is OPEN + DRAFT. Do not merge. Current branch head: `7183bf1abc61ec075f8e9576979275c10dae5d6e`; 137 commits / 28 files and 5 commits behind current main. Latest run #50336037781 fails in Q8 dequantization.

## Mainline CI workflow inventory

- `.github/workflows/analyze-device-logs.yml` (12740 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/antigem-bridge-regression.yml` (2437 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/build.yml` (54424 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/candidate-sandbox-contract.yml` (3557 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/candidate-sandbox.yml` (31555 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/device-report.yml` (4828 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/extract-1463-forensic-report.yml` (3724 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/formal.yml` (965 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/friday-identity-migration.yml` (5829 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/friday-live-control-v2.yml` (969 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/inspect-uploaded-screenshots.yml` (4398 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/opencode-builder.yml` (27130 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/rea-assimilation-contract.yml` (878 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/rea-investigation.yml` (6809 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/rea-neomas-investigation.yml` (2625 bytes) — file read; see workflow files for exact jobs.
- `.github/workflows/release.yml` (26386 bytes) — file read; see workflow files for exact jobs.

Recent main build 50224431535:
- 6/6 JVM test shards passed; aggregate JUnit evidence passed.
- Full source inventory / Kotlin vision audit passed.
- Disposable Android phone twin: app+instrumentation APK build, pinned ARMv8.0 worker build, KVM boot, instrumented evidence all passed.
- debug-apk: source/plan/authority checks, workflow lint, APK build, worker build, Android lint and focused regression suites passed.
- Gradle dependency-structure capture was skipped.
- Deliberate-mutant authorization test was skipped.
- Disposable release-variant build was skipped.
- Release workflow built and signature-verified production APK but did not publish it.
- Main build duration: 25m31s. The most recent 100 runs are recorded in the GitHub object inventory; numerous PR runs are cancelled by stale-run concurrency.

## Physical device snapshot (read-only; 2026-12-18)

- Device: realme RMX3472, Android 14/API 34, arm64-v8a, 7,397 MiB total RAM.
- Installed app: 1.0.1516, versionCode 2516, package `ai.friday.assistant`.
- Device source revision reported by the live objective ledger: `8d4d127ff443ea2ead08c17008d1226f9a953bfb`. Current main is five commits ahead, but comparison shows those five commits only modify canonical/packaged plan, brain brief and release workflow; no Android product source files differ.
- App-process PSS: 39 MiB. This is the app process only, not the isolated inference worker. No verified worker RssAnon/RssFile/PSS/VmHWM values were present in this snapshot.
- Android available RAM about 1,595 MiB at model-status sample; Shizuku/kernel available RAM about 1,219 MiB at diagnostics sample. CPU aggregate busy 80.9% in model sample and 91.3% in diagnostics sample. Thermal level 2; battery 76%, not charging; recent OOM kills 0; PSI unavailable.
- Model status: active provider is `HEURISTIC`, explicitly labelled deterministic heuristic fallback. One Qwen3 0.6B catalog file is present and verified installed by catalog hash, but active provider is not neural. Imported models are present and size-matched only, not checksum-verified in the status payload. Two candidate GGUFs are blocked at 4096 context; 0.6B estimate 428 MiB weights and 2B estimate 1,447 MiB weights; both need more working set + 512 MiB worker allowance + 1,536 MiB Android reserve than the host reports. Reasoning tier is not loaded.
- Voice lifecycle: 115 retained content-free events; 26 session starts; 8 empty recognition results; 5 final transcripts; 4 accepted turns; 4 delivered replies; 7 TTS completions (bounded snapshot, events can span/overlap). STT locale support reports CHECK_ERROR for en-US and ar-EG; Silero VAD reports FAILED. This is partial evidence, not complete speech-quality acceptance.
- Diagnostics: one recent failure; 10 crash records; 5 native process-exit records; 14 phone-action trace events; turn-trace count unavailable. No claim that crash records equal unique crashes.
- Builder: BLOCKED. No no-additional-payment Builder cloud resources registered; local execution disabled; local source synthesis disabled; worker inactive. GitHub credential configured. Planning not ready.
- Live objective ledger: 7 objectives; 9 milestones; 67 tasks. A-E UNASSESSED; F/G REASSESSMENT_REQUIRED. Milestones 0–8 all REASSESSMENT_REQUIRED with zero evidence references. Several old assessment tasks are STALE_PLAN_CHANGED; objectives B-E are BLOCKED after six decomposition retries due free Builder resource rate limits; 6 parent tasks queued and no eligible children.
- System graph: 50 nodes, 87 edges; all 50 are DECLARED_IN_SYSTEM_GRAPH and NOT_MEASURED at runtime. The graph is a declared architecture map, not proof of runtime reachability.

## Known blockers and highest-signal discrepancies
1. Neural model file presence/handle availability is not neural generation. The authoritative provider is HEURISTIC and reasoning tier is unloaded; no neural output was evidenced.
2. Builder's configured GitHub credential and scheduled WorkManager state do not constitute an execution resource. No cloud resource; worker inactive; local synthesis disabled.
3. Objective ledger cannot progress: stale plan-derived tasks and blocked decomposition with zero evidence refs.
4. Voice has observed successful transcript/reply/TTS events but incomplete and failure-heavy speech pipeline; locale support and VAD are not healthy.
5. The runtime graph has 50/50 nodes unmeasured; tests and declarations can pass without proving the real app constructs or executes every component.
6. Physical worker memory telemetry is not exposed in the sampled snapshot; only app-process PSS is present. Therefore Q8 mmap/demand-paging performance and per-process RAM are not measurable yet.
7. PR #523's direct GGUF mapping remains disabled and memory admission charges zero file-backed bytes; it must remain draft until the worker tests, golden comparison and actual memory accounting are proven.
8. Release pipeline retains a valid signed 1.0.1520 candidate but intentionally withheld publication; latest public release is 1.0.1178.
9. Repository contains four ~15–20 MB root ZIP archives and several device/incident evidence JSON reports. Archive contents and complete secret/PII scan are not yet reviewed; this is an exposure-review item, not a claim of a leak.
10. CI has many cancelled PR runs and a ~25.5-minute main build; source audit, test shards, emulator and packaging all duplicate work. Main run explicitly skips mutation proof and release-variant build.

## Review status and explicit inaccessible/unexamined items

- Every path in the current main Git tree is in `REPOSITORY_PATH_INVENTORY.tsv`; every branch/PR/issue/release and last-100 run is in `GITHUB_OBJECT_INVENTORY.tsv`.
- The test path list is in `TEST_INVENTORY.tsv`; every test is found, but most assertions have not been read and no per-test "can fail" judgement is claimed.
- All 16 workflow YAML files were fetched and their top-level trigger/permissions/concurrency/job structure inspected. Most historical run logs and all run artifacts beyond the latest main build and signed release are not examined.
- All 118 Android production package directories were enumerated. Only selected inference/memory and CI files were read; per-component production entry-point tracing remains incomplete.
- Full comments/reviews for all 466 PRs and all 57 issues are not examined. Selected high-impact threads require separate review.
- Four ZIP archives are listed but their contents are not examined. Large repo binary/history objects and full LFS/submodule state not measured.
- Full dependency tree/license compatibility audit not completed; repo-level license metadata is absent/null. The pinned llm.asm license file exists, but all transitive dependency licenses need review.
- Connected external services/repos/spaces beyond reachable GitHub references and live Friday device control have not all been inspected. Cloud resource reachability was checked via live Builder status: none registered. Any private external service without an exposed connector is inaccessible.
- Device raw private conversation/memory contents were not queried. Only privacy-bounded operational telemetry, model inventory, voice lifecycle, diagnostics, task ledger and system graph were read.
- The 1.0.1520 signed APK artifact is accessible in GitHub Actions but was not downloaded or installed during the audit phase.
- No physical neural prompt, voice utterance, recovery drill, sustained load test or update was performed during this read-only inventory.

## Phase gate
Phase 1 is **inventory started, not complete**. Phase 2 is **partial**. Phase 3 is **partial**. Phase 4 ranking is provisional until the remaining file/comment/dependency audits are finished. This file is a living ledger and must be updated as coverage expands.


## Phase 4 live refresh — 2026-12-18

- Live GitHub inventory refreshed: 523 branches; 468 PRs (8 open, 302 merged, 158 closed unmerged); 57 issues (46 open, 11 closed); 1,180 issue comments; 89 releases / 267 release assets; 10,310 Actions runs. Last 100 run states: 81 cancelled, 10 failed, 5 succeeded, 3 skipped, 1 in progress. Cancellations are not evidence of flaky tests.
- Open PR #525 was discovered after the initial inventory: production memory forget propagation, 36 commits / 14 files, non-draft, mergeable true; head advanced to 22df296. Run #50340446501 was cancelled after the head moved; latest run #50340952282 is in progress. Main production forget path is currently null/unwired. PR #525 is a candidate fix but has token-overlap, atomicity, fail-closed and completion-reporting risks; do not merge until corrected.
- Open PR #524 is the small backup flag fix; still incomplete for Android device-transfer exclusions. PR #523 remains Draft and must not merge; latest run #50336037781 failed in the Q8 dequantization test. PR #502 remains non-mergeable and over-scoped.
- Main CI #50224431535 succeeded in 25m31s. Signed candidate #50227605518 succeeded: 1.0.1520 / versionCode 2520, 193,452,419-byte Actions artifact; latest published GitHub Release is 1.0.1178. Release publication was intentionally withheld.
- Latest PR #523 run #50336037781: six JVM shards and static source audit passed; worker/Q8 test failed with `TypeError: can't multiply sequence by non-int of type 'float'` in Python dequantization after the actual assembly byte-layout comparison reached expected output. Phone-twin and debug APK jobs failed; no installable artifact from this run.
- Latest PR #525 run #50340446501 was in progress at audit time; no test conclusion or artifact.
- Current main tree: 1,800 entries (1,470 files, 330 directories); 118 Android production package directories; 2 Gradle modules; 16 workflow files; 481 main-branch test/test-support files (421 JVM, 51 Android instrumentation, 6 service, 3 research). Three additional Q8/patch-continuation test files exist only on PR #523 branch.
- 83 planning/architecture/governance-adjacent documents found; 17 full, 66 partial, 0 unindexed. The 66 partial entries have headings and selected acceptance/status/evidence lines sampled, not full line-by-line review. Canonical delivery plan has 5,298 lines, 45 distinct integer-numbered level-2 sections through §49 (numbering gaps), 52 numbered §48.25 updates, 81 numeric level-2 headings and 236 numeric level-3 headings. All headings/openers were indexed; active gates and tail were read; the full historical prose was not read line-by-line.
- Repository path inventory: 1,800 paths found; 330 directories enumerated; among 1,470 files, 20 fully examined, 84 partially examined and 1,366 not content-reviewed. The 481 test files are inventoried, but only selected assertions have been reviewed.
- Phone evidence is recorded in `AUDIT/PHONE_EVIDENCE.md`; core components and production reachability are in `AUDIT/COMPONENT_AUDIT.md`; ranking is in `AUDIT/PHASE4_RANKING.md`; plans/specs are in `AUDIT/PLAN_SPEC_INVENTORY.tsv`; open PRs and artifacts are separately inventoried.
- Privacy-bounded phone inspection read model, voice, objective, builder, diagnostic, process-exit, task, capability and system-graph summaries. Raw private memory/conversations and raw crash payloads were not accessed. Physical worker RSS/anon/file/KV telemetry is unavailable.
- Unexamined/inaccessible: all 1,366 not-content-reviewed tracked files; full assertion review of 481 tests; 1,180 issue-comment bodies except selected high-signal threads; historical artifacts outside the three sampled runs; private repositories/Spaces not named in source; Railway/Supabase billing tier; raw generic ZIP contents; full Git object/LFS/submodule history; full transitive dependency SBOM/license audit.
- Phase 1 path/object enumeration is complete for the current snapshot, but content coverage remains partial and is explicitly recorded. Phase 2 and Phase 3 are risk-weighted/partial rather than a line-by-line audit of every package and test. Phase 4 ranking is evidence-backed but should be treated as provisional until the not-examined items are covered.

- PR #524's latest run #50335828833 completed SUCCESS: six JVM shards, source audit, emulator instrumentation and debug APK packaging passed. The signing gate was skipped, so it produced no production-signed APK. The one instrumentation test checks only `FLAG_ALLOW_BACKUP=0`; no cloud/device-transfer extraction-rule test exists.

- PR #525 source review was expanded at head 22df296: the CognitiveEngine selects memories on ANY token overlap and passes entire selected memory content to the tombstone store. This can erase/suppress unrelated memories; the specific locker-code test does not cover generic-token collisions. The branch's token floor (<4 chars ignored), broad remember un-tombstoning, non-atomic rewrite, silent corrupt-line skip, missing VectorStore and false completed result remain unresolved.
- The PR #525 current run #50340952282 was still in progress; no acceptance result.

- Current repo metadata: size 210,557 KB (includes this audit branch); GitHub license metadata null and no LICENSE/COPYING/NOTICE file found in the main tree.
- Main source tree counts: 1,800 entries (1,470 blobs / 330 directories); 118 Android production package directories; two Gradle modules; 16 workflow files. The path inventory records 20 files fully examined, 84 partially examined, 1,366 not content-reviewed, plus 330 directories enumerated.
- Planning/architecture-adjacent inventory: 80 documents found; 14 full, 23 partial, 43 not content-reviewed. Objective definitions and exit criteria are in `AUDIT/OBJECTIVE_DEFINITION_OF_DONE.md`.
- Test inventory: 481 main-branch test/support files (421 JVM, 51 Android instrumentation, 6 service, 3 research), plus 3 PR #523 tests, 3 PR #525 tests and 1 PR #524 test. Only selected assertions reviewed; no full mutation-sensitivity audit.
- Main current route count is 15 in FridayNavHost; 9 routes have interaction tests and 6 remain read-only in the current screen acceptance matrix.
- PR #524: 2 commits / 2 files, Draft, mergeable; run #50335828833 passed, but only FLAG_ALLOW_BACKUP is tested and no dataExtractionRules cover device transfer.
- PR #525: 36 commits / 14 files, non-draft, mergeable; current head 22df29627157ef333dd0c0b7622e76e004f36c5d; run #50340446501 cancelled after head moved, latest #50340952282 in progress. Source review finds production forget unwired on main and serious any-token overblocking/atomicity/false-completion risks in the candidate.
- PR #502: 13 commits / 37 files, non-mergeable and over-scoped. PR #277 and #276 remain draft/non-mergeable; #115/#116 are stale draft cloud-pool proposals.
- Latest artifact sample: 16 main-CI artifacts, 1 signed-release candidate, 13 PR #523 artifacts, 16 PR #524 artifacts and 6 PR #525 JUnit shard artifacts (52 total across these sampled runs). PR #525 has no APK artifact; only test results. The signed release candidate is 193,452,419 bytes; main debug test APK 268,719,064 bytes; OmniRoute runtime artifact about 368.9 MB. These are Actions artifact sizes, not exact installed APK sizes.
- Generic root ZIPs: 74,928,787 bytes total; with the separate 476,111-byte forensic ZIP, all root ZIPs total 75,404,898 bytes. ZIP contents not examined. Eight root JSON reports had privacy metadata/common-secret-pattern scan only; no repository-wide secret scan.

- PR #525 run #50340952282 has six JUnit shard artifacts and two failed shards (0 and 5), with four failures across 2,608 tests. Exact evidence: (1) TurnPathAssemblyTest InvalidTestClassError because the new runBlocking test returns Boolean from directory.deleteRecursively(); (2) WallClockAllowlistTest finds FridaySeedSubstrate direct wall-clock reads increased 1→2 while allowlist remains 1; (3–4) AdapterManifestTest AC1 says M3 is not tombstoned by id, and AC2 expected [M1,M2,M4,M5] but got [M2,M3,M4,M5]. Cause of AdapterManifest mismatches not yet isolated. Other four JVM shards passed; overall run was still in progress and no APK artifact existed.

- PR #525 run #50340952282 has now produced an unverified debug APK candidate (268,565,726 bytes), static source/lint/trace artifacts and all six JVM shard reports. The debug APK is not production-signed; the disposable phone twin was still building the AArch64 worker. The four JVM test failures remain.
