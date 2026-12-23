# Friday whole-product coverage ledger

**Audit branch:** `audit/friday-coverage-20261223-v2` (never merge this branch as product code)  
**Baseline:** 2026-12-23, live main SHA `e82e437c7867b479433be587840aa7b950c5c8cd`  
**Status:** PARTIAL — a live baseline and prioritized gaps are recorded; this is not a completed repository, dependency, test, or physical-device audit.

## Governing product definition

Friday is one continuing individual with two inseparable aspects: the human-world side is Friday herself, with the human-like capacities and continuity current technology can support; the machine-world side is the open capability space she can access, combine, adapt, replace, and eventually create. This must not become a central executive over disconnected assistants or a fixed cognitive module atlas. Essential human-side identity, memory, learning, relationship and ordinary interaction must remain network-independent. The protected floor (owner authority, privacy, provenance, permission boundaries, signing, continuity, recovery and rollback) is not liquid.

Canonical authority: `.ralph/FRIDAY_DELIVERY_PLAN.md`, `.ralph/VISION.md`, `.ralph/OWNER_WORDS.md`, and the current owner direction. `.ralph/FRIDAY_BUILD_PLAN.md` is a superseded pointer, not a second roadmap.

## Repository and GitHub inventory — found

| Surface | Found at baseline | Examined in this pass |
|---|---:|---|
| Main tree entries | 1,845 | Tree metadata enumerated |
| Tracked files | 1,505 |  selected source/docs/config only; full file-by-file audit NOT DONE |
| Directories | 340 | Directory list enumerated; each directory's purpose NOT DONE |
| Kotlin files | 1,131 | Selected files only |
| Java files | 6 | Not individually examined |
| Android test files | Included in 478 test-path matches | Not individually examined |
| Test source files | 478 | Selected plan/ADB tests only; assertion quality and production reachability NOT DONE |
| Markdown/text docs | 191 | Selected authoritative docs only |
| GitHub workflow files | 18 | `.github/workflows/build.yml` inspected; remaining workflows NOT DONE |
| Gradle/build-related files | 9 | App build config inspected partially; full dependency graph/licences NOT DONE |
| Repository size | 232,053 KiB (about 226.6 MiB) | Metadata only |
| Repository licence | No SPDX licence metadata returned | Licence status unresolved; dependency licences NOT DONE |
| Branches | At least 300 across the first three 100-item API pages | Names only; every branch's purpose/age/merge status NOT DONE |
| Open PRs | 22 | Titles/heads/draft state enumerated; diffs/reviews/comments/CI for all NOT DONE |
| Closed PRs | At least 200 across first two 100-item pages | Not individually examined |
| Open issues | 48 | Titles enumerated; full bodies/comments NOT DONE |
| Closed issues | 8 in first page; no second-page results | Bodies/comments NOT DONE |
| Releases | 89 | Metadata count only; assets and signing provenance NOT DONE |
| Recent Actions runs | Latest 30 queried | Latest build run and recent run summaries inspected; full run/job/log/artifact audit NOT DONE |

Counts are lower bounds where pagination has not been exhausted. Do not convert a page count into an exact repository total.

## Authoritative documents examined

- `.ralph/FRIDAY_DELIVERY_PLAN.md`: 5,387 lines / 760,054 characters retrieved. Core destination, protected trunk/liquid branches, objectives A–G, milestone dependencies, work management and evidence rules (sections 1–13) examined; current brain decision and Claude/full-inspection requirements (sections 49–51) examined. Historical log sections 14–48 were indexed by headings and selectively sampled, not read line-by-line. **Partial, not fully examined.**
- `.ralph/OWNER_WORDS.md`: 334 lines retrieved; current source excerpts and corrections through 2026-12-23 examined.
- `.ralph/VISION.md`: retrieved; opening architecture and core identity/development/protected-floor sections examined; later sections not fully examined.
- `.ralph/CONTINUOUS_COMPLETION_DIRECTIVE.md`: 39 lines examined.
- `.ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md`: 45 lines examined.
- `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md`: examined; Qwen3 0.6B demand-paging stage is the brain critical path, with reserve and physical acceptance gates.
- `.ralph/FRIDAY_BUILD_PLAN.md`: examined; confirmed superseded pointer.
- `.ralph/REPO_FACTS.md`: examined.
- `docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md`: 127 lines retrieved; selected adaptation contract and status section examined, not every line.
- `docs/SHIZUKU_DEVICE_AGENCY.md`: examined; typed Shizuku operations and explicit device-acceptance boundaries reviewed.
- Remaining plans/specs/docs in the tree: FOUND but NOT EXAMINED.

There is no standalone repository file named `.ralph/OBJECTIVE_LEDGER.md` in the main tree. The live objective execution ledger is implemented in Android source at `mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveExecutionLedgerStore.kt`; its full behavior and all migrations/tests are NOT fully examined.

## Live physical-phone evidence

Read-only Live Control v2 status and snapshot were fresh at capture time. No private memory, conversation, transcripts, screen content, personal files, credentials or tokens were requested.

- Installed app: Friday `1.0.1590`, versionCode `2590`, Android API 34.
- Installed source revision: `1945e651b43ad4313b62819d86d6bab6286af1b9`; current main is `e82e437c7867b479433be587840aa7b950c5c8cd`. The phone is not running current main.
- Packaged capability manifest and live command manifest report source revision `1945e651...`; `runtime_availability_verified=false`.
- Actual model status: active provider `HEURISTIC`, explicitly the deterministic fallback. A cached in-app backend handle is not a loaded reasoning model. Qwen3 0.6B model file is present and size-matched, but its current preflight is blocked at 2,507 MB required versus about 1,519 MB available. Qwen3.5 2B is also blocked (3,526 MB required). Do not weaken the 1,536 MiB Android reserve or 512 MiB worker allowance to force admission.
- One recent ModelManager load failure is classified `RESOURCE_EXHAUSTION`.
- Voice lifecycle history: 26 recognizer creations/sessions, 13 STT failures, 4 accepted turns, 4 delivered replies, 7 TTS completions and 28 cancellations in the retained bounded event history. This is historical telemetry, not a fresh live spoken acceptance test. Voice runtime `READY` is not proof of reliable end-to-end speech.
- Process-exit history includes five `NATIVE_CRASH` records: one `:voice`, four `:omniroute`. Native tombstones/backtraces were not available in the returned snapshot; causes NOT EXAMINED.
- Objective state: seven objectives; A–E `UNASSESSED`, F/G `REASSESSMENT_REQUIRED`; nine phases require reassessment with zero evidence references. There are 69 task records; queued assessments await decomposition and no child work is queued. Builder reports no eligible execution resource and is `BLOCKED`.
- Shizuku reports ready. Shizuku telemetry and helper-process scan are unavailable in this snapshot. CPU sampling is unreadable/malformed. Event history was truncated at cursor 50; remaining events NOT EXAMINED.
- The user has OmniShizuku, not Shizuku-Next. Friday's current manifest package visibility already includes `com.krishna.omnishizuku` and `moe.shizuku.privileged.api`; `FridayShizuku.kt` uses the Shizuku API/Binder and does not hardcode the manager package. This supports compatibility at the source/API level, not a fresh physical OmniShizuku permission/UID operation test.
- Separate Samsung Tab A7 has NOT been paired or physically controlled in this audit.

## Current exact-head CI evidence

- Main build run `51285500300`, exact SHA `e82e437c...`, was still in progress at last check.
- All six deterministic JVM test shards and aggregate JVM evidence completed successfully on that exact SHA.
- Whole-repository source/Kotlin vision audit and embedded OmniRoute Android runtime preparation were still running. The debug APK job depends on the OmniRoute preparation job and had not yet been proven successful.
- Signed-release workflow for this head was skipped; no signed release or installable candidate is proven by this run.
- Previous run `51285013774` was cancelled after a dependency compileSdk mismatch; do not count it as passing.

## Current high-leverage findings (not all are root-caused)

1. **P0 — No actual neural generation:** HEURISTIC is active; selected Qwen3 model is blocked by measured admission arithmetic. Investigate demand-paging memory accounting and PR #523 without merging it while its Q8_0 accounting under-counts.
2. **P0 — First complete voice loop not proven:** historical STT failure/cancellation dominates successful sessions; run a fresh English and Egyptian Arabic physical acceptance after the next safe update.
3. **P0 — Objective execution does not progress:** 69 parent/task records, no decomposed child work, stale-plan tasks, and no eligible Builder resource. The phone's task ledger is not a substitute for the external engineering work being performed here.
4. **P1 — Installed source is behind main:** phone revision differs from main; signed in-place update and source identity must be proven before phone acceptance of recent changes.
5. **P1 — Updater status is stale/inconsistent:** installed versionCode is 2590 while the persisted status string reports "up to date" at 2587. Inspect updater status projection and distinguish live PackageManager identity from a historical stored message.
6. **P1 — Native crashes lack evidence:** five NATIVE_CRASH records (voice/OmniRoute) have no tombstone/backtrace in the inspected snapshot.
7. **P1 — Tablet control is only a narrow first slice:** current remote ADB client pairs/connects, reads identity/display and requests app launch; it does not yet deliver closed-loop screenshots, hierarchy, touch/text, task verification and recovery. TLS server-certificate pinning is explicitly not implemented.
8. **P1 — Claude connection is not end-to-end accepted:** packaged tool declarations and MCP v4 manifest are present, but live OAuth, every grant boundary, repository operations and signed-update acceptance remain distinct gates.
9. **P1 — Shizuku telemetry/helper cleanup is incomplete:** the bridge is ready, but telemetry and helper scan are unavailable in the current phone snapshot; do not infer OmniShizuku server health from package visibility alone.
10. **P2 — Repository/CI overhead is high:** repository is about 226.6 MiB with at least 300 branches, at least 200 closed PRs, 89 releases, 18 workflow files and 478 test source files. Branch/PR retention, duplicated workflows, native binaries and artifact churn require a measured hygiene pass before any destructive cleanup.

## Explicit NOT EXAMINED / incomplete coverage

- Full enumeration and purpose classification of every branch, issue, PR, comment, review, release asset and artifact.
- Every workflow definition, every recent run/job/log, all artifact ZIP contents and durations/flakiness/skips.
- Every source file, directory, Gradle module/package, manifest permission/component/resource, test assertion and production call path.
- Complete dependency graph, resolved versions, licences, SBOM, native ABI footprint and repo history/blob bloat.
- External repos/services: complete current OmniRoute, AntiGem, REA, llm.asm, Strata, Supabase, Railway and provider/deployment verification.
- Full plan history sections 14–48, all supporting specs, all incident records and all objective-ledger migration/recovery paths.
- Fresh voice session, actual neural generation token trace, Egyptian Arabic listening quality, sustained battery/thermal/memory measurements.
- Tablet ADB pairing, screenshot/UI actions, reconnect, app-specific browser interaction, physical postcondition verification.
- Installed signing certificate, signed release artifact digest, in-place update and rollback on phone.
- All private phone surfaces not explicitly authorized; they remain deliberately unexamined.

## Next execution order

1. Finish the exact-head main CI run and diagnose any failure; do not claim APK or signed release success early.
2. Fix the updater's stale-status truth contract with a regression test, keeping live installed identity separate from historical status.
3. Continue the brain Stage 1 investigation around Qwen3 0.6B demand-paging; PR #523 remains unmergeable until its accounting is correct.
4. Continue voice root-cause and acceptance in accordance with the canonical plan and brain-phase freeze boundary.
5. Build tablet remote control as a permissioned closed loop; add certificate pinning before unattended use.
6. Reconcile Claude MCP/skills/GitHub and Builder against sections 50–51, with live OAuth and signed phone acceptance.
7. Continue full coverage on this audit branch; never treat this ledger as a completed audit.


## Live inventory refresh — 2026-12-23 (supersedes older lower-bound counts above)

### Repository metadata and complete GitHub pagination

Observed against live GitHub API pages, with pagination exhausted:

| Surface | Exact count | Result |
|---|---:|---|
| Main branch | 1 | `e82e437c7867b479433be587840aa7b950c5c8cd` |
| Branches | 566 | 0 report as protected; no branch protection evidence |
| Pull requests | 502 | 26 open, 476 closed; 106 currently marked draft across states |
| Issues (excluding PR records) | 59 | 48 open, 11 closed |
| Releases | 89 | Latest is `friday-v1.0.1178`, published 2026-12-07 |
| Workflows | 18 | All 18 workflow files enumerated from the main tree |
| Repository size | 233,072 KiB | GitHub metadata; not a measurement of installed app data |
| SPDX repository licence | none | No root or nested LICENSE/COPYING/NOTICE file found in main tree |

Main-tree snapshot: 1,845 tree entries (1,505 files, 340 directories), 1,131 Kotlin files, 6 Java files, 43 Python files, 191 Markdown/text documents, 18 workflow YAML files, 5 Gradle/settings/version files, 53 Android instrumentation source files and 422 JVM test source files. Counts describe the main tree at the observed SHA, not every historical branch.

The repository has no protected branches according to the complete branch listing. I did not change repository settings: branch-protection changes require owner authorization. Do not delete the 566 branches or close historical PRs as cleanup without an explicit retention decision.

### Candidate PR #561 — current integration checkpoint

- PR #561 is an open draft against `main`, not merged. Candidate branch: `feat/local-only-runtime-mainline-20261223`. Current candidate head at this refresh: `75f9b8426b5651e7e34097ae02ec9153ff22384e`.
- It is a 96-file integration candidate combining the local-only runtime removal, corrected individual-core definition, Kadb JitPack routing, Builder task authorization and related CI repairs. It is not a release.
- Earlier exact-head runs exposed the failures in sequence: `51293508831` reported obsolete cloud-provider/OmniRoute workflow assertions, stale wall-clock allowlist entries and Builder fixtures missing operation/provenance fields; that run also exposed duplicate OSGi Java resource metadata. `51297322622` exposed Kotlin 1.8 JDK7/JDK8 shim conflicts in OkHttp test fixtures and a Python `re` import/regex bug in the local-only policy test. `51298608659` then exposed the remaining Android instrumentation compile failure: tests still imported the removed `JevApiKeyStore` and expected retired hosted-provider controls.
- Repairs committed to the candidate: remove stale allowlist entries; align workflow tests with the local-only build; exclude only obsolete Kotlin JDK7/JDK8 shim artifacts from test-only OkHttp fixtures; exclude duplicate OSGi metadata; migrate settings instrumentation to the current local-only/GitHub credential UI. No provider was restored to satisfy old tests.
- Run `51300516538` on the repaired head: all six JVM shards, aggregate JVM evidence, debug APK, Android Lint and whole-repository source audit passed. The disposable-phone job compiled the app and instrumentation APKs and built the pinned AArch64 worker; emulator boot and runtime instrumentation were still in progress at the time of this ledger update. This is not yet a fully green run.
- No signed release, release publication, merge or physical-phone install was performed.

### Source-audit artifact interpretation

The CI inventory for the PR candidate reports 1,201 tracked code/config files and 216,234 lines, with 628 production Kotlin files passed through the vision scan, 42 Python files syntax-compiled and 7 shell scripts syntax-checked. Its source/test heuristic has 151 production Kotlin files with no matching test candidate. Treat those as coverage leads, not proof of dead or untested code.

The static vision scan reported 334 candidate deviations and 600 observations (mostly named-wire, fixed-classification and threshold patterns). It is a heuristic with false positives; none of those 334 is accepted as a verified defect without source-path tracing and a regression test. The audit is a report, not an automatic rewrite instruction.

### Cross-PR reconciliation

- PR #561 already contains the six owner-definition files changed by PR #560 and the filtered JitPack repository configuration from PR #559. The JitPack regression test from #559 is not yet in #561.
- PR #527 (removal of unreachable proprietary ML Kit vision prototype) remains a separate open draft and is not yet incorporated into #561. The candidate still contains the ML Kit dependency; local-only dependency compliance is therefore incomplete.
- PR #558 (updater installed-identity truth) remains open and is not incorporated.
- PR #557 (batched read-only Claude operations), #556 (reference-based GitHub/phone operator), #553/#550 (Business Workspace MCP and local business tools), #551 (website-growth agency package), #540 (model-storage deduplication), and #542 (Qwen3 brain candidate) remain separate open workstreams. They are not made complete by PR #561.
- PR #523 remains explicitly DO NOT MERGE while its memory accounting under-count is unresolved.
- Issue #505 is the automated incident record for failed run #51298608659; keep it open until a subsequent exact-head run fully verifies the repair.

### Additional verified release/security blockers

1. Latest published release is `friday-v1.0.1178`, 54,902,194-byte APK, published 2026-12-07. No signed release from current main or PR #561 is verified.
2. The repository has no declared SPDX licence. The Kadb dependency is published as Apache-2.0, but its transitive `com.github.Flyfish233:spake2-java` is listed GPL-3.0. Do not distribute a production APK with this unresolved licence combination until the owner selects/approves the repository licence and dependency strategy.
3. Kadb's current TLS utility accepts any peer certificate. The tablet adapter does not pin the Samsung tablet's TLS identity; it is not safe for unattended sensitive UI control. Pairing and host-key authorization do not replace server-certificate validation.
4. Friday's task authorization currently derives deletion origin from model-produced task JSON. A model's `resource_origin=FRIDAY_CREATED` assertion is not independent provenance. Until a trusted provenance store is connected, deletion must remain owner-approved; also ensure release publication and PR close/merge operations cannot self-authorize.
5. The candidate still includes proprietary `com.google.mlkit:face-detection` even though its only vision prototype is unreachable. PR #527 removes this dead prototype and its bundled model payload; incorporate and verify that removal before claiming no vendor SDKs.
6. OmniShizuku is the owner's provider, not Shizuku-Next. Friday's manifest already includes package visibility for `com.krishna.omnishizuku`, and the app uses the standard Rikka Shizuku API. Source compatibility is supported by the provider's standard API_V23 binder contract; an actual physical binder/UID operation has not been verified in this pass.
7. No current physical-phone snapshot was obtained in this pass. The older phone snapshot above is historical and must not be treated as current. The Samsung Tab A7 has not been paired or controlled.

### Updated NOT EXAMINED

- Contents of every PR review/comment thread and every closed PR diff; 502 PRs make this a separate exhaustive review task.
- Per-branch age, ancestry, purpose, open-PR relation and retention decision for all 566 branches.
- All 89 release asset digests/signing certificates and all workflow artifacts.
- Full logs/durations/flakiness/skip reasons for every historical workflow run.
- Full resolved dependency graph/SBOM and licences of every transitive dependency.
- Complete repository history/blob-size analysis and app-private installed-data accounting.
- Current live phone telemetry, signing identity, installed version/source revision, model state, voice state, Shizuku binder state and helper process inventory.
- Physical OmniShizuku permission grant and real operation test.
- Physical Samsung Tab A7 pairing, TLS identity pinning, screenshots, UI hierarchy, text entry, recovery and postcondition verification.
