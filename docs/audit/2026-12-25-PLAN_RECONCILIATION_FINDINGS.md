# Friday plan reconciliation — first evidence findings

**Audit snapshot:** 2026-12-25  
**Repository:** `mhw77655-hue/Friday`  
**Main revision:** `e82e437c7867b479433be587840aa7b950c5c8cd`  
**Tree:** 1,845 entries, 1,505 blobs; tree response was not truncated.  
**Repository size:** 237,936 KB.  
**Default branch:** `main`.  
**Latest push observed:** 2026-12-24T23:37:41Z.

## 1. Corrections to prior assumptions

- The canonical `.ralph/FRIDAY_DELIVERY_PLAN.md` is 5,387 lines (760,054 characters returned; Git blob size 761,381 bytes), not a small/compact roadmap. Its blob is `bc5802d832f03ff5bbf931157f762aa95fe69780`.
- `mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md` has the exact same blob SHA and size on main. Canonical/packaged content is currently byte-identical.
- The previous count of 38 potential plan/spec/report files is not a reliable inventory. A wider tree filter finds substantially more candidates, including objective plans, research reports, archived JARVIS specifications, forensic reports, device reports, build plans and implementation handovers. Exact document count remains to be finalized using an explicit classification rule.
- The canonical plan's latest numbered sections on main are 49 (brain outcome brief, 2026-12-18), 50 (Claude phone-side workspace, 2026-12-21) and 51 (full-connection inspection, 2026-12-21). The live source tree and PR activity continued through Dec 24. The plan is therefore stale in its current-state snapshot, not necessarily obsolete in its core vision.
- The prior conversation's claim that cooperation section 55 is in main is not supported by this main revision. PR #581 is still open/draft, targets a feature branch rather than main, and is not merged.
- PR #583 already exists as the dedicated plan-reconciliation draft on this audit branch. Continue it; do not create a competing audit branch or duplicate PR.

## 2. Authority and document disposition discovered

1. `.ralph/VISION.md` defines the destination and owner corrections.
2. `.ralph/OWNER_WORDS.md` preserves curated owner-authored statements and provenance.
3. `.ralph/FRIDAY_DELIVERY_PLAN.md` declares itself the sole active delivery plan.
4. `.ralph/FRIDAY_BUILD_PLAN.md` explicitly says it is a superseded pointer, not a second roadmap.
5. `vault/README.md` and `vault/RESEARCH_CORPUS_RULES.md` explicitly classify the JARVIS-labelled vault as historical, non-authoritative research. Its specs may be mined for algorithms, but old identities, architecture claims, endpoints, permissions, package names and implementation roadmaps must not be reactivated.
6. `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` (2026-12-18) is an owner-approved controlling brief for the brain workstream and says not to reopen architecture selection or substitute speculative designs. Any broader research programme must preserve this constraint: evaluate only where the brief permits and do not displace its fixed implementation order.
7. `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md` is a normative engineering/evidence standard, not a competing roadmap.
8. Supporting contracts (vision contract, REA architecture, local station/cloud architecture, Claude Companion, MCP capability contract, Android acceptance matrix) remain subordinate specifications.

## 3. Complete files fetched and reviewed in this pass

The following complete text payloads were returned by GitHub's file endpoint and structurally reviewed for full content, headings, purpose, authority and current caveats. Large documents were not all semantically reconciled line-by-line yet; they remain examined for inventory/structure, with deep requirement extraction still open:

- `.ralph/FRIDAY_DELIVERY_PLAN.md` — 5,387 lines; full fetch returned; section structure and latest sections inspected.
- `.ralph/VISION.md` — 223 lines.
- `.ralph/OWNER_WORDS.md` — 334 lines.
- `.ralph/FRIDAY_BUILD_PLAN.md` — 17 lines; superseded pointer.
- `.ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md` — 45 lines.
- `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` — 60 lines.
- `2026-12-12-end-of-year-delivery.md` — 529 lines; historical execution report.
- `2026-12-12-final-acceptance-report.md` — 146 lines; device-grounded historical acceptance report.
- `Plan_Claude_Android_App___1_.txt` — 679 lines; collaboration/Claude integration conversation plan.
- `docs/CHATGPT_PLAN_SEAT.md` — 41 lines.
- `docs/CLAUDE_COMPANION.md` — 121 lines.
- `docs/CLAUDE_PROJECT_HANDOVER_2026-11-28.txt` — 728 lines.
- `docs/FRIDAY_ANDROID_SCREEN_ACCEPTANCE_MATRIX.md` — 60 lines.
- `docs/FRIDAY_ARCHITECTURE_TRUTH_AUDIT.md` — 90 lines; explicitly historical snapshot.
- `docs/FRIDAY_EXECUTION_AND_EVOLUTION_GOVERNANCE.md` — 297 lines.
- `docs/FRIDAY_HOST_ADAPTATION_CONTROL_PLANE.md` — 127 lines.
- `docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md` — 340 lines.
- `docs/FRIDAY_LANGUAGE_AND_FORMAL_METHOD_RESEARCH.md` — 175 lines.
- `docs/FRIDAY_LAYA_AND_ARCHITECTURE_RESEARCH_AUDIT.md` — 231 lines.
- `docs/FRIDAY_LOCAL_STATION_AND_CLOUD_DEVELOPMENT_ARCHITECTURE.md` — 228 lines.
- `docs/FRIDAY_REA_SYSTEM_ARCHITECTURE.md` — 292 lines.
- `docs/FRIDAY_SELF_GOVERNANCE_AND_REPOSITORY_TRUTH.md` — 98 lines.
- `docs/FRIDAY_VISION_CONTRACT.md` — 118 lines.
- `docs/OBJECTIVE_1_ADVERSARIAL_VALIDATION_PLAN.md` — 207 lines.
- `docs/OBJECTIVE_1_BUILDER_CANDIDATE.md` — 35 lines.
- `docs/OBJECTIVE_1_EXECUTION_RETROSPECTIVE.md` — 143 lines.
- `docs/OBJECTIVE_1_FOUNDATION_ACCEPTANCE.md` — 241 lines.
- `docs/OBJECTIVE_1_SOURCE_AUDIT_TRIAGE.md` — 99 lines.
- `docs/PHYSICAL_DEVICE_ACCEPTANCE_AND_SLEEP_WORKFLOW.md` — 98 lines.
- `docs/REALME_9_PRO_5G_DEVICE_PROFILE.md` — 51 lines.
- `docs/REA_FIRST_STATIC_ANDROID_INVESTIGATION_2026-11-26.md` — 149 lines.
- `docs/superpowers/plans/2026-12-01-friday-mcp-capability-contract.md` — 83 lines.
- `docs/superpowers/plans/2026-12-10-friday-december-completion.md` — 146 lines.
- `docs/superpowers/plans/2026-12-10-resident-reclaim-raw-memory-pressure.md` — 52 lines.
- `vault/JARVIS_BUILDING_SYSTEM.md` — 4,232 lines; archival, not current instructions.
- `vault/JARVIS_NEXT_BUILD_TARGET.md` — 63 lines; archival.
- `vault/architecture/COMPANION_CORE_IMPLEMENTATION_PLAN.md` — 441 lines; archival plan, explicitly old JARVIS project.
- `vault/architecture/COMPANION_CORE_SPEC.md` — 1,023 lines; archival specification, explicitly old JARVIS project.
- `vault/architecture/JARVIS_ENGINEERING_HANDOFF.md` — 785 lines; historical handoff.
- `vault/architecture/JARVIS_HUMAN_CORE_SPEC.md` — 1,008 lines; historical specification.
- `vault/architecture/JARVIS_IDENTITY_ENGINE_SPEC.md` — 247 lines; historical visual/identity specification.
- `vault/architecture/JARVIS_PHASE1_RESEARCH.md` — 722 lines.
- `vault/architecture/JARVIS_PHASE1_RESOURCE_MODEL.md` — 587 lines.
- `vault/architecture/JARVIS_VOICE_ORGANISM_SPEC.md` — 601 lines.
- `vault/reviews/COMPANION_CORE_PLAN_AUDIT.md` — 255 lines; archival audit.
- `vault/reviews/COMPANION_CORE_PLAN_FIX_REPORT.md` — 149 lines; archival audit disposition.
- `vault/README.md` — 8 lines; archive authority rules.
- `vault/RESEARCH_CORPUS_RULES.md` — 16 lines; archive authority rules.
- `FRIDAY_BUILDER_FAILURE_ROOT_CAUSE_REPORT.md` — 510 lines; historical root-cause report, must be checked against current source before treating as live.
- `FRIDAY_COMPLETE_APPLICATION_FORENSIC_TEST_AND_FAILURE_REPORT.md` — 474 lines; historical forensic report, its own basis says source-only and stale local revision.

This is a substantial reviewed subset, not the complete repository's plan/research/archive corpus. Additional design-system, milestone, agent-log, forensic JSON, device-report, incident and research files remain to classify and review.

## 4. Live GitHub state captured

- Main SHA: `e82e437c7867b479433be587840aa7b950c5c8cd`.
- Recursive tree: 1,845 entries / 1,505 blobs; not truncated.
- Branches: 588 total across six API pages (100, 100, 100, 100, 100, 88). The branch names have been enumerated; branch-by-branch classification is not complete.
- Open PR list currently includes #583 (this audit), #582 (Claude→ChatGPT task mailbox), #581 (supervisor consultation), #556 (Claude GitHub/phone operator), #567 (NOCA-inspired evidence task runtime), #566 (native inference), #568 (tablet runtime), #563/#564 (tablet ADB), #577 (business website QA), #578/#579 (business skill/consent), #560 (individual-core definition), #561/#526 (local-only/cloud Builder policy) and others. Full all-state PR pagination and review/comment inventory remain open.
- The repository API reports 86 open issues (GitHub's open_issues count includes pull requests); issue-only exact count and all-state pagination still need explicit reconciliation.
- Latest release returned by GitHub is `Friday 1.0.1178`, tag `friday-v1.0.1178`, published 2026-12-07T01:17:57Z. Its APK asset is 54,902,194 bytes. The release exists; it does not prove the current main source or any later candidate is installed.
- Latest observed Actions run is build run `51689544582` for this audit branch at `aded1d08393cae0d85176f58ddcd69101ac14f44`, in progress at snapshot time. Supervisor service run `51687609041` succeeded, while its Android build run `51687609063` was in progress. Earlier exact-head failure run `51686801609` belongs to PR #582.
- PR #523 remains open and draft. Its Q8_0 memory-accounting issue remains a protected no-merge constraint.

## 5. High-value contradictions and risks requiring resolution

1. **Plan currentness vs product reality:** the core vision remains aligned with the owner, but its last recorded implementation baseline/sections are Dec 21 while main received changes through Dec 24. Update current state only after full inventory, not by appending unverified claims.
2. **One active plan vs multiple candidate plans:** the repository includes end-of-year reports, December completion plans, old JARVIS plans and many audit branches. The existing governance already says only the canonical plan is authoritative. Preserve supporting specs and archival material; don't create a second roadmap.
3. **Research scope vs brain freeze:** the December 18 brain outcome brief freezes architecture selection and a fixed implementation order. New algorithms (JEPA, successor representations, causal learning, state-space, program synthesis, etc.) must be classified as already-approved research, deferred experiments, or out-of-scope—not silently added to the brain's critical path.
4. **Local-only runtime vs remote engineering:** owner direction requires the human Friday to remain network-independent; network may expand the machine-world engineering/resources. Any external AI or cloud worker must remain optional and must not become the human-side runtime.
5. **Claude/ChatGPT cooperation vs waking semantics:** consumer model turns cannot be assumed programmatically wakeable. Existing MCP/task mailbox is a transport, not proof of automatic supervisor invocation or a new turn in this chat.
6. **Builder autonomy vs provider availability:** offline/zero-budget constraints and recent disablement of hosted Builder mean a background worker can be architecturally present yet have no eligible execution resource. "Blocked" must be an explicit truthful state; do not add hidden paid APIs.
7. **Device capability vs physical acceptance:** source/CI does not prove Shizuku, remote ADB, certificate pinning, tablet gestures, voice, or neural inference on the real handset/tablet.
8. **Business track vs actual revenue:** business workspace, website storage/QA and consent gates are infrastructure. They are not revenue until a real customer accepts scope, receives work and payment is verified.
9. **Archive ambiguity:** old JARVIS "Human Core" documents conflict with later owner-authored Friday identity language and are explicitly archival. Extract mechanisms, not identity or architecture authority.
10. **Historical forensic reports:** old failure reports are useful leads, but their device/source revisions are stale. Reproduce every retained defect against current main before declaring it live.

## 6. Not yet examined

- Full content and exact line-by-line requirement extraction from every remaining document candidate, including all `vault/agent-logs`, milestone reports, design-system docs, forensic JSON, device report JSON, incident records and remaining research corpus.
- Every PR in all states, every issue in all states, comments/reviews/inline comments/commit comments, all workflow files, all recent job logs, all artifacts and artifact contents.
- Full branch classification and commit-history/branch relationships.
- Production source reachability for each objective, including current Android application composition, JNI backend construction, streaming/embedding contracts, supervisor executor, tablet transport and business MCP.
- Test-by-test failure sensitivity, fixture/stub classification and production-path reachability.
- Dependency/license inventory, external repositories/services, current Live Control deployment revision and exact phone/tablet evidence.
- Device report upload/stack-trace availability and exact installed version/source/APK provenance.

## 7. Next audit sequence

1. Finish all document/archive and objective-ledger inventory; extract owner requirements and exact provenance.
2. Paginate all branches, PRs, issues, comments, reviews, workflows, runs, jobs, releases and artifacts; inspect exact-head outcomes.
3. Trace top objectives through production entry points, tests and current CI; distinguish source-only from reachable.
4. Reconcile latest device reports, APK/release lineage and accessible live device surfaces.
5. Produce requirement traceability, contradiction/supersession map, dependency graph and revised objective ledger.
6. Only after Phases 1–4 are complete, issue the consolidated ranked report and then prepare the upgraded canonical programme and synchronized Android asset.

**Status: PARTIAL AUDIT. Do not adopt the proposal as canonical.**


## 8. Canonical plan full-range review and expanded candidate inventory

The 5,387-line canonical delivery plan has now been retrieved in bounded ranges covering lines 1–5,387, with all 500-line chunks (and final 386-line chunk) returned at the requested sizes. The plan's main structure and dated updates through sections 49–51 were inspected. It explicitly says the plan is append-only for historical evidence, one active roadmap, and owner requirements are not to be deleted or silently rewritten.

The 134-file candidate filter used for the broader plan/spec/report/research/ledger/acceptance inventory is a deliberately broad *discovery set*, not a claim that all 134 are plans. It includes:
- active roadmap/vision/owner/brain/Claude and objective documents;
- research, implementation plans, architecture contracts and acceptance matrices;
- historical archive plans/specs/audits/milestone reports;
- device and forensic reports;
- workflow definitions relevant to evidence, builds and releases;
- JSON device reports and manifests requiring structured rather than Markdown review.

The 134 exact paths were emitted by the recursive tree filter during this audit. Candidate classification and review are still required. The earlier 38-file estimate is superseded and must not be repeated.

### Further complete payloads reviewed

- `docs/FRIDAY_ANDROID_CAPABILITY_TRUTH_AUDIT.md` — 180 lines.
- `docs/FRIDAY_SENTINEL_CONTINUOUS_RELIABILITY_AUDIT.md` — 121 lines.
- `docs/NANO_LIQUID_SYMBIOSIS_AND_PHONE_VOICE.md` — 42 lines.
- `.ralph/FRIDAY_1_0_1475_PHYSICAL_ACCEPTANCE_2026-12-15.md` — 72 lines.
- `.ralph/archive/FRIDAY_DELIVERY_PLAN_pre_reform_2026-11-26.md` — 1,117 lines; historical/superseded.
- `.ralph/incidents/2026-07-28_voice_pipeline.md` — 121 lines.
- `.ralph/incidents/2026-11-10_tts_cold_start_readiness.md` — 44 lines.
- `FRIDAY_1421_FULL_AUDIT.md` — 570 lines; device forensic snapshot.
- `FRIDAY_COMPLETE_FORENSIC_FAILURE_AUDIT.md` — 340 lines; historical source audit, must revalidate.
- `IDLE_RAM_AND_PROCESS_LIFECYCLE_AUDIT.md` — 151 lines; historical device/source report.

### Additional plan-level findings from the canonical sections

- The canonical programme is intentionally outcome-led, not a fixed organ/module list. NAE/UPA are coordination/adaptation mechanisms, not permanent cognitive ownership.
- Human-side Friday must remain locally continuous and network-independent; remote model/engineering tasks may pause when their remote resources are unavailable.
- The protected trunk includes identity continuity, authority, security, privacy, recovery and provenance; replaceable capabilities must not mutate it.
- Adaptive-method research is accepted as a method portfolio, but promotion requires a falsifiable hypothesis, baseline, measured quality/latency/memory/energy/reliability/complexity, safe fallback and reusable provenance.
- The plan requires independent candidate verification and physical-device evidence distinct from CI/emulator evidence.
- The owner explicitly required that Objective 2 / engineering enablement accelerate Objective 1 / the actual human-Friday outcome, not replace it or monopolize the schedule.
- The December brain brief fixes the current brain implementation order; broad research candidates cannot displace it.
- The plan already requires a business/financial track to be kept subordinate to Friday's identity while still enabling actual user outcomes; newer issue #551/#544 implementation status must be reconciled separately.

### Updated audit status

- [x] Full canonical plan fetched in bounded ranges from line 1 through line 5,387.
- [x] Canonical and packaged plan blob identity confirmed.
- [x] Expanded 134-file discovery set enumerated.
- [ ] Review and classify all remaining candidate files (especially design-system, agent logs, milestone reports, device JSON, manifests and all archival reviews).
- [ ] Extract every owner requirement into a traceability matrix with source path/line and canonical destination.
- [ ] Reconcile all-state GitHub and runtime/device evidence.


## 9. GitHub inventory pagination and workflow inspection

### Branches
- All 588 branch names were enumerated across six API pages. Branch-by-branch relationship/classification (active PR, stale, merged-equivalent, audit, build, release, orphaned) remains incomplete.

### Pull requests
- All-state PR endpoint: 524 PRs across six pages.
- 39 open; 485 closed; 315 merged; 170 closed without merge; 125 currently marked draft.
- Open PRs include this audit (#583), cooperation mailbox (#582), supervisor consultation (#581), business consent/skill/site QA (#579/#578/#577/#556), tablet control/perception (#568/#564/#563), NOCA task runtime (#567), native inference (#566/#542/#523), local-only runtime (#561/#526), definition alignment (#560), updater truth (#558), Claude efficiency (#557), production memory forget (#525), Shizuku rebind (#502), and older approval/Sentinel work (#277/#276).
- PR-by-PR diff, review threads and commit history still require classification; title inventory alone is not review.

### Issues
- All-state issues endpoint returned 583 records, comprising 524 PR records and 59 issue-only records.
- Issue-only: 48 open and 11 closed.
- Key active issues include #551 business growth workspace, #544 business workspace/skill persistence, #505 automated maintenance failure, #501 dense resident inference, #421 real resident neural model, #403 whole-app repair, #396 engineering workspace, #385 truth contract, #391 liquid Builder resources, #270 voice-first device proof, #203 continuity/development, #192 continuity-first collaboration and #188 live device bridge.
- Full body/comment/history review for all 59 issues remains open.

### Releases and artifacts
- GitHub returned 89 published releases. Latest is 1.0.1178 (2026-12-07); all 89 release records are enumerated, but historical release-to-mainline/device lineage is not yet audited.
- Actions artifact endpoint reports 10,733 artifacts. First 100 metadata rows were inspected; artifact ZIP contents were not downloaded or examined. Artifact content inspection is not implied by metadata inventory.
- Recent artifacts include verified debug APKs, source-audit reports, whole-app traces, JVM test shards and virtual-phone evidence. These remain separate evidence classes; none by itself proves owner-device acceptance.

### Workflows
All 18 files under `.github/workflows/` were fetched and structurally reviewed (trigger, permissions, concurrency, jobs and purpose):
1. `analyze-device-logs.yml`
2. `antigem-bridge-regression.yml`
3. `apply-owner-patch.yml`
4. `build.yml`
5. `candidate-sandbox-contract.yml`
6. `candidate-sandbox.yml`
7. `device-report.yml`
8. `extract-1463-forensic-report.yml`
9. `extract-arabic-textbook.yml`
10. `formal.yml`
11. `friday-identity-migration.yml`
12. `friday-live-control-v2.yml`
13. `inspect-uploaded-screenshots.yml`
14. `opencode-builder.yml`
15. `rea-assimilation-contract.yml`
16. `rea-investigation.yml`
17. `rea-neomas-investigation.yml`
18. `release.yml`

Notable design facts requiring deeper risk/behavior review:
- `build.yml` runs on main push and PR; full source audit and automated tests are separately opt-in in workflow_dispatch.
- `release.yml` automatically creates a signed candidate after successful main build, but `publish_release` defaults false and is owner-dispatched. This is not auto-publication of every green build.
- `opencode-builder.yml` accepts bounded task requests via repository files or dispatch; job permissions are scoped at job level.
- `candidate-sandbox.yml` is a build/lint-only isolated verification profile, not proof of full emulator or owner-device behavior.
- `extract-arabic-textbook.yml` currently runs on every main push, despite only needing a bounded OCR extraction. PR #580 is an open path-filter candidate; do not assume the optimization is integrated.
- `apply-owner-patch.yml` has a workflow-dispatch path with contents/PR write permissions; protected workflow/signing/updater boundaries need exact policy tests and branch protection/ruleset correlation.

### Recent Actions snapshot
- 30 most recent repository runs were retrieved; only a subset of their job logs/results were examined.
- Audit branch build run 51689544582 was in progress at the captured snapshot; follow-up commit run state is still to be checked.
- Supervisor service run 51687609041 succeeded; Android build run 51687609063 was in progress at the snapshot.
- Job-level durations, flaky tests, skipped steps, full logs and artifacts for all recent runs are not yet reconciled.

### Updated audit status
- [x] All branch names enumerated (588).
- [x] All-state PR list paginated (524).
- [x] All-state issue/PR records paginated (59 issue-only).
- [x] All 18 workflow definitions fetched and structurally reviewed.
- [x] All 89 release records enumerated.
- [x] Artifact metadata total discovered (10,733); first 100 metadata entries sampled.
- [ ] PR reviews/comments/inline comments/commit comments and per-PR diff/commit evidence.
- [ ] All issue bodies/comments/history.
- [ ] All 10,733 artifact contents and retention/lineage (not feasible to claim inspected from metadata).
- [ ] Full workflow run/job log, skipped/flaky/duration/artifact audit.
- [ ] Branch classification and commit graph reconciliation.


## 10. Production-source spot check: objective ledger and Builder resource dependency

This is a bounded production-source spot check, not yet a full source/test audit.

### Objective ledger implementation
- `mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveExecutionLedgerStore.kt` exists on main (870 lines; SHA `1d41de11500d72442b849328d96335ebd4162a9a`).
- It persists the imported canonical plan at app-private `filesDir/friday-development/plan/canonical-delivery-plan.md`, the durable execution ledger at `execution-ledger.json`, and plan-integrity metadata at `objective-ledger.json`.
- Reconciliation checks the canonical plan SHA against integrity metadata; it preserves old phases/objectives/task history and marks changed content `REASSESSMENT_REQUIRED` rather than resetting accepted work. A damaged ledger is preserved and causes an error rather than being silently replaced.
- This is a real runtime ledger implementation, but it is **not a checked-in GitHub objective ledger**. Its current contents and phone-side persistence were not inspected. The superseded JSON PRD in `.ralph/archive/prd_stage3_2026-11-20_superseded.json` is not the current execution ledger.
- The corresponding JVM test file has four tests covering queued-vs-decomposed state, cloud/local executor labeling and duplicate assessment registration. This does not establish full ledger durability, worker recovery or real phone behavior by itself.

### Builder resource dependency
- `ObjectiveExecutionWorker.kt` (513 lines; SHA `8d142431354b105105906f702022181ef84c4990`) reconciles the plan, recovers interrupted tasks, creates assessment packets, prioritizes Objective F child work and only dispatches parent decomposition when a configured `builderCloudModelRouter` has resource IDs.
- The worker comments and branches explicitly state that Builder planning is cloud-only and the local conversational/model stack is not a fallback.
- `ObjectiveBuilderCandidateExecutor.kt` (471 lines; SHA `8f55372f55eaee0ab4200db9bb3ec81ce46b6f92`) is cloud-first, transmits source context only after verifying the repository is public, and blocks private/unknown repositories or absent cloud resources.
- `FridayEngine.kt` assigns `assembly.builderCloudModelRouter` into the Builder router. This proves a source-level connection to the assembly, not an eligible resource or successful task run.
- This creates a material policy tension with the zero-budget/offline-only direction and PR #526, which would disable hosted Builder inference. PR #526 is open and unmerged, so its policy is not the current main behavior. Resolve this explicitly in the upgraded plan: either an owner-authorized, genuinely available subscription resource is allowed (not a paid API key/vendor SDK), or Builder remains blocked until a permitted local/host-neutral execution resource exists. Never quietly assume a provider or paid subscription is available.
- This is a top-ranked autonomy blocker: the background task ledger can persist work, but the current source path cannot synthesize/review candidates without an eligible cloud resource. Local inference is deliberately not used as a Builder fallback.

### Other architecture proposals reconciled
- `docs/FRIDAY_SYMBIOTIC_INTELLIGENCE.md` (177 lines) defines a system-wide Symbiotic Reconfiguration Loop, identity kernel, host capability manifests, Fabricator lifecycle, adaptive resource fabric, experience provenance and least-privilege autonomy. It explicitly says it is subordinate to the canonical plan. Its desktop compositor stage is future host embodiment, not a reason to build a desktop OS now.
- `docs/FRIDAY_IN_APP_ENGINEERING_AGENT.md` (99 lines) is a design contract only. It proposes an in-app Codex app-server/OAuth agent session, but states no Codex runtime or arbitrary source-rebuild capability is currently shipped. It also preserves the Android phone as a bounded device station, with broad builds on isolated development workers and separate approval gates.
- These proposals should be mapped into the master programme rather than promoted to independent roadmaps. Their implementation order must not override the 2026-12-18 Brain Outcome Brief or the current owner-approved phone-first/local-continuity constraints.


## 11. Exact-head CI evidence — audit PR #583 (2026-12-25)

The retrieved workflow run for PR #583 head `83c33a162245b5ae0125e0364d69580d80526599` is run `51690044381`, workflow `build`, conclusion **failure**.

### What passed
- Whole-repository source inventory and Kotlin vision audit: passed.
- Embedded OmniRoute Android runtime preparation: passed.
- All six JVM test shards and aggregate JVM evidence: passed.
- Python harness tests: 161 tests, passed.
- Focused regression test steps in the debug job: passed.

### What failed before device tests
- `:mobile:app:assembleDebug` failed at `:mobile:app:mergeDebugJavaResource`.
- Gradle reported four duplicate inputs for `META-INF/versions/9/OSGI-INF/MANIFEST.MF`: `org.jspecify:jspecify:1.0.0`, `org.bouncycastle:bcpkix-jdk18on:1.82`, `org.bouncycastle:bcutil-jdk18on:1.82`, and `org.bouncycastle:bcprov-jdk18on:1.82`.
- The disposable Android job failed while building the app and instrumentation APKs. Emulator boot, app installation and instrumentation did not run; skipped steps are not passing tests.
- Android Lint failed resolving `debugAndroidTestRuntimeClasspath`: `org.jetbrains.kotlin:kotlin-stdlib-jdk7` was strictly constrained to 1.8.0 by consistent resolution from `debugRuntimeClasspath`, while MockWebServer 4.12.0 requests 1.8.21 through its Kotlin 1.8.21 dependency path. Gradle reported two additional failures with identical causes. The log also reported a configuration-cache serialization failure for the Android lint model; dependency resolution is the explicit underlying task failure shown.

### Interpretation and next verification

This is a real candidate CI blocker, not a device/runtime defect. Source inventory, JVM tests and Python harness results do not substitute for APK assembly. The failure is observed on the audit branch head; it must not be attributed to current main or a particular feature PR until dependency graphs and commit history are compared. A safe repair must identify the source of each duplicate resource and the strict Kotlin constraint, preserve required cryptographic/runtime resources, add a regression check and rerun the exact head. Do not blindly exclude broad META-INF paths or force a dependency version without compatibility evidence.

The audit PR remains draft and unmerged. No installable artifact was produced by this run. No physical-device acceptance is claimed.


## 12. Critical candidate PRs — exact-head evidence and production reachability

### Business workspace / Claude GitHub operator — PR #556

- Head: `7e4e550f4284599212dc2f65c5559f85f89d2a26`, draft, based on main.
- Exact-head build run `51685192445` passed. Its jobs show six JVM shards, aggregate JVM evidence, disposable Android instrumentation, debug APK assembly and verified debug test APK packaging all succeeded. Live Control v2 service run `51685192440` also passed.
- The candidate includes the business workspace, Claude business read/write grants, static site artifact storage, same-open-file-descriptor SHA-256-verified preview stream, local preview and owner-controlled ZIP export, bounded GitHub candidate operations and isolated UI control.
- The Android dependency/build failures observed on the audit branch are addressed in this candidate by excluding only the duplicated OSGi manifest path and excluding the legacy `kotlin-stdlib-jdk7` bridge from the two MockWebServer Android-test dependencies. This is an exact-head green candidate, not a merged-main fix.
- Still draft/unmerged. No physical phone acceptance, public site deployment, customer delivery, verified revenue or full end-to-end business operation is established.

### Tablet transport and runtime — PRs #563 → #568, with #564 policy work

- PR #563 head `77ffa8f27b648b2e17dc4848bd1cc1f73a919b53` is based on #556's feature branch. It vendors/forks the Kadb host transport and adds TLS peer pin validation inside the trust-manager handshake callback, owner-only PAKE pairing/pin enrollment, Keystore-backed host key and peer-pin storage, typed tablet actions and a separate default-off Claude remote-tablet grant. Exact-head build run `51602811675` and Live Control service run `51602811702` passed.
- PR #564 head `a0a276e60853dbb1b066d70714da0f4c0ea58957` is also based on #556. Its policy/perception code is useful but explicitly transport-independent; its own docs say it does not provide the live ADB transport, parser, executor, Claude operation or pairing UI. Exact-head build run `51520331187` passed.
- PR #568 head `a6394d762c694958ae3cceb153d85a34fb1ff71c` is stacked on #563's remote ADB branch. It integrates compact actionable/scrollable hierarchy projection and a bounded verified batch runtime into the existing `RemoteAdbClaudeOperations → RemoteAdbRuntime → RemoteAdbConnectionManager → RemoteAdbBatchExecutor → RemoteAdbKadbTransport` production path. It fixes blank content-description fallback by choosing the first nonblank label. Exact-head build run `51677529776` passed, including emulator instrumentation and debug APK packaging.
- The 60-node compact JSON test's under-70% threshold is a fixture byte-size comparison, not a measured Claude token reduction. Do not report a quantified token saving from it.
- The chain remains draft and stacked; no Tab A7 physical pairing, TLS mismatch/reconnect proof, screenshot/hierarchy on the actual tablet, real Chrome/AI Studio workflow or owner-approved external task is evidenced. This is source + CI/emulator, not physical-device acceptance.

### Native inference — PR #566

- Head `ee037ea6dd92133561909e099fb181a2102e5ac2`; exact-head build run `51572314543` passed, including emulator instrumentation and debug APK packaging.
- The plan/source audit still says the production `InferenceService.onCreate` constructs `NanoAwareAarch64AsmBackend`; b12971 `LlamaCppNative` is not on that production construction path. Its current JNI API does not yet preserve streaming/cancellation, POINT embeddings and typed message/sampler behavior. A green candidate build proves the library compiles/tests, not that Friday uses it for conversation.
- PR #523 remains protected from merge while its memory accounting undercounts. No attempt was made to merge it.

### Evidence-backed task completion — PR #567

- Head `d69bab20e05b005a7624f3ef4384add3aca3e586`; exact-head build run `51614946211` passed, including emulator instrumentation and debug APK packaging.
- The PR adds a model-independent outcome assessor and preserves structured failure assessments across inbox restart. However, a review comment identifies four production blockers: no real capability adapter emits acceptance requirements/evidence; no trusted verifier is registered (default verifier rejects); no production entry point is shown invoking `TaskExecutor.runTask`; and the original failure details were discarded (later fixed in the candidate).
- Therefore this is a tested framework/prototype, not a shipped autonomous task-completion path. Next work must trace the actual existing `CapabilityExecutor` authority and integrate there rather than creating a parallel executor.

### Supervisor consultation — PR #581

- Head `adb82b227ec3791f858c7e7e0d1fc38eb06b6684`; exact-head build run `51687609063` and Live Control service run `51687609041` passed, including disposable Android instrumentation and debug APK packaging.
- It reuses the existing objective ledger/worker/repair pipeline and restricts consultation retrieval to queued, low-risk, reversible tasks that do not require owner approval. Advice is pinned to candidate SHA and treated as untrusted.
- The MCP mailbox is a request/response surface, not proof that the phone can autonomously wake an already-open consumer ChatGPT or Claude conversation. Actual provider round-trip, Claude parity, worker wake after response and phone installation remain unverified. PR is draft and stacked on #556.

### Audit PR #583 CI status

The prior head run `51690044381` failed due dependency conflicts documented in section 11. After adding the evidence to the audit branch, a new exact-head run `51693876008` started for head `f80d892270540fe3f7e69729633781134fb33a5c`; it was still in progress when this section was written. The previous failure remains part of the evidence history and must not be hidden if the new run passes.


## 13. Fresh phone evidence and objective ledger reality — 2026-12-25

A fresh authenticated read-only Live Control snapshot was obtained from the enrolled physical phone. It reports Friday `1.0.1590`, versionCode `2590`, Android API 34, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`. GitHub commit comparison shows that installed source is **9 commits behind current main** (`e82e437c7867b479433be587840aa7b950c5c8cd`) and has no commits ahead of main. The connected phone is real and inspectable, but it is not running current main or any of the unmerged PR #556/#563/#566/#568/#581 candidates.

### Actual runtime state

- The model runtime is **degraded**. Active provider is `HEURISTIC`, explicitly a deterministic fallback and not neural generation. Production inference backend reports `aarch64.asm.nano`; inference service is ready, but active model count is zero.
- The Qwen3 0.6B catalog GGUF is verified present at 396,704,416 bytes, but no neural model is loaded. Two imported models are present/size-matched but not checksum-verified. Model admission denied both: the 0.6B AWQ profile estimates 428 MiB resident but requires 2,507 MiB including reserves/worker allowance; the 2B profile estimates 1,447 MiB resident and requires 3,526 MiB. Effective post-reserve admission headroom was 474 MiB; Android system available memory was approximately 2,520 MiB. Battery was 16%, not charging; CPU utilization could not be measured, PSI unavailable. The model preflight reported thermal pressure as a denial reason, while the top-level telemetry reports thermal level 2/status available; retain this as a source/telemetry discrepancy, not a proven thermal diagnosis.
- The installed production composition explicitly reports `ProcessIsolatedModelBackend → InferenceService (:inference) → NanoAwareAarch64AsmBackend → packaged AArch64 llm.asm worker`. This confirms that the shipped brain remains the ASM path, not the unmerged b12971 JNI migration. A native inference library being present is not evidence that the app uses it.
- Builder is **BLOCKED / WAITING_FOR_CLOUD_RESOURCE**. It has zero registered no-additional-payment resources, local execution is disabled, no worker is active (only periodic work is scheduled), six queued parent assessments and zero eligible child tasks. Objectives B–E are blocked after six decomposition attempts; phases require reassessment; older tasks remain stale after plan changes. The phone does not currently have an authorized engineering synthesis resource.
- The app reports the update channel is up to date at versionCode 2590, with no staged or pending candidate. This is not a statement that versionCode 2590 matches current main.

### Voice and reliability

- Voice host and state report BOUND/READY, zero restarts and 6 ms ping latency. This is component readiness, not end-to-end audio quality.
- The content-free voice lifecycle ledger has 115 retained events: 5 final transcripts, 4 accepted turns, 4 replies delivered, 13 STT failures and 8 empty recognition results (additional cancellation events exist). Current recognition readiness for en-US and ar-EG is `CHECK_ERROR`; offline model inventory lists Moonshine English and Silero VAD present/ready, but the snapshot does not prove recognition quality.
- Diagnostics reports 10 crash records and one recent classified model-load failure (`RESOURCE_EXHAUSTION`, retryable). The privacy-minimised snapshot intentionally omits raw stack traces. Shizuku telemetry is unavailable. CPU load is not measurable from the current proc-stat source.

### Consequences for roadmap ranking

1. The first neural-model milestone is not complete on the actual phone: the active provider is HEURISTIC and no model is loaded. This is a hard reality check regardless of candidate CI.
2. Builder autonomy is not operational: durable task scheduling exists, but no eligible resource can decompose or synthesize source candidates. Do not count scheduled work as a running worker.
3. Current phone version is nine commits behind main. Candidate PRs must not be mistaken for installed capabilities; the update chain and device acceptance remain required.
4. Voice is only partially evidenced: a small number of turns complete, but recognizer failures and locale CHECK_ERROR prevent an end-to-end quality claim.
5. The #567 evidence assessor is not yet the production task boundary; current capability manifest says remote task proposal ingress is retired, and no production path invokes its executor.

No model load, Builder kick, task submission, memory mutation, setting change, update, or tablet operation was performed during this inspection. Physical tablet acceptance remains not examined.


## 14. Additional device/issue reconciliation

### Native process exits

The physical phone's bounded `diagnostics.process_exits` endpoint returned five retained Friday-package process exits, all classified `NATIVE_CRASH`: one `ai.friday.assistant:voice` and four `ai.friday.assistant:omniroute`. The summary supports Android low-memory-kill classification, but none of these five was classified as low-memory. Their timestamps predate this fresh snapshot; this is historical crash evidence, not proof of a current crash loop. Native tombstones/stack traces were not available through the privacy-minimised operation, so the cause of these crashes remains unknown.

### Installed revision delta

The installed revision `1945e651b43ad4313b62819d86d6bab6286af1b9` is the common ancestor of current main, which is nine commits ahead. The nine commits change owner/vision/brain/roadmap language, adaptive-environment and continuous-presence docs, remote Android device docs/client/settings/tests, and add the Friday business-operator skill. There are no device-only commits ahead of main. The phone therefore does not contain the latest main plan corrections or the latest candidate branches. The old `RemoteAndroidDeviceClient` present on the phone must not be conflated with the newer unmerged secure Tab A7 ADB transport in #563/#568.

### Issue #188 — read-only live-device bridge

The historical issue update on Dec 14 said the phone was offline. The fresh Dec 25 Live Control v2 inspection now reports connected=true, enrolled=true, revoked=false, snapshot_fresh=true, with a fresh privacy-minimised snapshot. Thus the read-only bridge is presently available at this audit checkpoint. This does not imply remote UI control, arbitrary screen access, shell, or tablet control. The current source capability manifest says task proposal ingress is retired; the typed Live Control engineering operation set remains separate and owner-authorized.

### Issue #385 — truth contract

The current phone demonstrates why this issue remains central: the snapshot distinguishes service-ready inference from active model generation, model file presence from load success, scheduled Builder work from active worker execution, and voice host readiness from end-to-end audio quality. However, the current manifest still has `runtime_availability_verified=false`, no model loaded, no physical installation proof for a current-main build, no Egyptian Arabic voice quality acceptance, and no developmental-learning acceptance. CPU telemetry is explicitly unavailable/unmeasured, and Shizuku telemetry is unavailable. This is better than falsely reporting readiness, but the whole-app truth contract remains open.

### Issue #391 — resource field / Builder neutrality

The live Builder state confirms the core issue is not a UI status bug: no eligible cloud resource is registered, local source synthesis is disabled, and no worker is active. A periodic WorkManager schedule exists, but it is not execution. The installed app has no provider-neutral execution resource field able to discover and choose among multiple eligible resources. The issue's earlier details (ChatGPT Plan connection, background consent and GitHub credential) are historical and must not be copied as current state; the fresh status reports GitHub repository credential configured, but zero eligible synthesis resources and no background ChatGPT Plan connection.

### Issue #501 — neural brain gate

The live phone and issue body agree on the controlling seven-stage brain order: only Stage 1 is active; Cortex, Memory, Nervous System, Sleep, Learning and Honest Status remain unstarted. The phone's verified Qwen3 0.6B catalogue file is present but cannot currently pass NAE admission; active provider remains HEURISTIC. The issue's old 2026-12-19 runner/task details are historical. Do not use the stale PR #523 CI run or withdrawn token figures as current acceptance evidence.

### Business issue #551/#544

The issue requirements call for persistent client projects, full asset versioning, reproducible static-site QA, safe preview/export, lawful consent, and verified collected revenue. PR #556 now implements much of the bounded local artifact, preview/export and MCP surface and its exact-head CI passes, but it does not yet demonstrate version history/rollback, public deployment, fresh-session real phone workflow, customer acceptance, collected payment or contribution margin. Keep both issues open until those real acceptance criteria are evidenced; do not mistake an artifact store for a working business.

### Continuity issues #203/#192

Issue #203 requires persistent identity/experience-to-development behaviour and explicit integration with REA and memory without a second memory/task substrate. Issue #192 is explicitly future architecture research and says it must not displace installed-app repair or REA proof. Do not promote the Continuity-First Task Fabric into another authoritative architecture plan before its dependency gates. The audit proposal's context projection/lease idea is compatible as a research candidate, not an approved replacement for the existing Builder/authority plane.


## 15. Business delivery and consent candidate chain — exact-head CI

The current business chain is #556 (base main) with #577/#578/#579 stacked on #556. These are distinct candidate layers; none is merged or physically accepted.

- **#577 deterministic static-site QA** head `927e472b17041c11decc3acf5ba9a9e01510355e`: Live Control service run `51685127678` passed and full Android build run `51685127763` passed. Job summary confirms all six JVM shards, aggregate JVM evidence, debug APK assembly, disposable Android instrumentation and verified debug test APK packaging passed. It checks basic local site readiness (title, viewport, h1, language/direction, alt text, local resources, safe paths and digest integrity). It is not browser automation, SEO ranking, accessibility certification or public deployment.
- **#578 business operator legal/delivery wording** head `0c191c330aad0ced1872c59a28f73593fe00e39c`: full Android build run `51677010458` passed, including JVM shards, disposable Android instrumentation and APK packaging. It corrects the skill to match actual local preview/export capabilities and blocks outbound marketing absent documented prior explicit consent and applicable permit/licence. This is a policy/documentation change, not independent legal verification.
- **#579 app-enforced outbound consent gate** head `93384e6345e34cc5fe61699258b8df61baba1194`: Live Control service run `51677003391` and full Android build run `51677003412` passed, including instrumentation and APK packaging. It adds per-lead/channel owner-recorded evidence, blocks draft creation and external-app opening without it, rechecks on open and supports revocation. The evidence is owner attestation/reference, not independent legal verification.
- These candidates substantially advance the local business pipeline and make the consent rule enforceable in app source. They still do not establish a real fresh-Claude-session flow on the physical phone, a public deployment, a lawful contacted prospect, customer acceptance, collected cash or contribution margin. Keep the issue #551/#544 open.
- All three PRs remain draft/unmerged and depend on #556. Preserve this chain; do not merge duplicate #550/#553/#575 package-store work or create a parallel business database.

## 16. PR base divergence and integration graph

At current main snapshot e82e437c7867b479433be587840aa7b950c5c8cd, exact commit comparisons show:

| PR | Head vs current main | Integration implication |
|---|---:|---|
| #556 | 190 commits ahead, 8 commits behind; diverged | Active business integration base. Three overlapping main-changed files: mobile/app/build.gradle.kts, AndroidManifest.xml, SettingsScreen.kt. GitHub reports mergeable, but these overlaps require content-level reconciliation before merge. |
| #563 | stacked on #556 | Secure ADB transport must be integrated after/with #556, not independently to main. |
| #564 | stacked on #556 | Policy/perception-only increment; no independent live transport. |
| #568 | stacked on #563 | Runtime/perception integration depends on #563 secure transport. |
| #577/#578/#579 | stacked on #556 | Business QA, legal wording and consent enforcement depend on the integrated business workspace. |
| #581 | stacked on #556 | Supervisor consultation depends on the existing objective/Builder/business branch state. |
| #566 | 31 commits ahead, no divergence | Native inference candidate is based on current main and has exact-head green CI; production wiring remains incomplete. |
| #567 | 22 commits ahead, no divergence | Evidence assessor candidate is based on current main and has exact-head green CI; production task-executor reachability remains incomplete. |
| #523 | 256 commits ahead, 129 commits behind; heavily diverged | High integration risk and protected no-merge condition remains. Do not merge while Q8_0 accounting undercounts. Requires full rebase/revalidation even after the accounting defect is fixed. |
| #526 | 20 commits ahead, 10 commits behind; diverged | Hosted-Builder policy candidate is stale relative to main and conflicts with current Builder resource state. Requires policy reconciliation and full rebase/revalidation. |

The current PR #556 branch's main delta touches the same three files listed above. The exact Gradle diff confirms that #556's narrower exact OSGi path exclusion and scoped kotlin-stdlib-jdk7 exclusions address the audit-run failure. PR #566 independently proposes a broader wildcard OSGi exclusion and Kotlin test-classpath alignment in the same file. Consolidate the build fix deliberately during integration; do not retain competing packaging/dependency rules merely because both candidate branches are green.

### Dependency graph / integration risks

- #556 is the root candidate for the owner-priority business workflow and the base for #563/#564/#577/#578/#579/#581. Do not merge stacked PRs before their base; do not treat child PR green CI as proof that each is independently mergeable to main.
- #563 adds the secure transport; #568 adds the perception/runtime projection on top. The actual Tab A7 acceptance gate remains outstanding.
- #566 and #567 are independent current-main candidates, but each needs its production integration gap closed before calling the objective done.
- #523 and #526 are old divergent branches. Their green or historical tests cannot certify current main. #523 retains the explicit memory accounting no-merge gate.
- #583 audit PR itself remains a docs-only branch. Its earlier exact-head run failed due missing build fixes; the next run was cancelled after subsequent documentation commits, and no exact-head run has yet been observed for its current head. This is not evidence that its latest head passed or failed.

## 17. Privacy, memory-forget and model-provisioning production gaps

### Forget propagation is not wired in current main

The current production composition calls ports.memoryForgetter() from TurnPathAssembly. PlatformPorts provides a default implementation returning null, and the current AndroidPlatformPorts implementation does not override it. Therefore the shipped Android cognitive engine currently receives no production MemoryForgetter. The existence of ForgetTombstone/MemoryForgetter classes or JVM tests does not mean the user's forget request propagates to all durable carriers.

PR #525 contains the missing production integration: AndroidPlatformPorts creates a private JsonlTombstoneStore; TurnPathAssembly shares it with FridayIndividual, attaches it to MemoryStore, and constructs MemoryForgetter with graph, body-memory, individual-experience and provenance/trace adapters. Its historical build run #50445273912 passed, but the branch is based on old main 35e6cd8 and has 45 commits; it must be rebased/revalidated before any integration. This is a privacy/continuity priority, not a cosmetic feature.

### Android platform backup currently includes more than the business exclusions

Current main AndroidManifest.xml declares fullBackupContent and dataExtractionRules but omits android:allowBackup="false". The referenced friday_backup_rules.xml and friday_data_extraction_rules.xml exclude only the business ledger database/WAL/SHM and business-media directory. They do not exclude the Friday identity, experience/memory graph, local turn journal, model vault, or other private continuity state. Android's default allowBackup is true unless overridden. This leaves a privacy and continuity-policy gap: private individual state may be included in OS cloud backup/device transfer under the current rules.

PR #524 adds android:allowBackup="false" and a regression test; its old exact-head run #50440628835 passed, but the branch is based on old main 35e6cd8 and remains draft. The safe direction is explicit owner-controlled encrypted/versioned backup/restore, not silently relying on OS backup. Rebase and verify the current package/restore behavior before integration.

### Pinned model acquisition still uses a non-GitHub host

Current OfflineModelCatalog pins Qwen3 0.6B Q4_K_M at Hugging Face repository/revision. PinnedModelDownloader constructs a huggingface.co URL and explicitly permits redirects only within Hugging Face domains. The download path does enforce owner confirmation, unmetered validated Wi-Fi, immutable revision, exact byte count, SHA-256, GGUF header and atomic promotion. However, this does not satisfy the recorded owner boundary that model acquisition should use GitHub-hosted/bundled verified assets rather than a Hugging Face host. No verified GitHub-hosted copy was found in the examined material. The phone already has a verified catalog file, so no download was attempted. New provisioning remains blocked until an independently byte-verified GitHub asset (or bundled asset) is available.

### Possible duplicate model storage

The live phone reports one verified catalog GGUF plus two imported size-matched GGUFs. The imported Qwen3 0.6B file has the same byte count and SHA-256 prefix as the catalog file, but current models.status explicitly says imported-file state is not full-checksum verified. Treat it as a possible duplicate, not a proven duplicate. The 1.27 GB Qwen3.5 import remains present but fails admission and is unsupported by the worker's template fingerprint. PR #540 adds safe digest-verified duplicate prevention and storage accounting, but its physical before/after state is unverified and the PR is based on an old main revision. No file was deleted or altered.

### Candidate engine alternatives are not yet production choices

- PR #542 modifies the existing ASM path and has a historical run with Python-reference Q8_0/QEMU golden evidence, but current exact-head CI #51267300719 does not execute that real-model golden; the Kotlin converter's byte parity and app-private conversion/bootstrap selection are still unverified. The current PR head is 49 commits ahead and 13 behind main.
- PR #566 adds b12971 llama.cpp JNI with a minimal load/generate/unload string API; it is not wired into the production InferenceService and does not expose the existing streaming/cancellation/POINT embedding contract. Its exact-head CI passed compilation/emulator tests, not production model generation.
- Building two competing native engines before either is connected to the production entry point increases maintenance and ABI/memory-policy complexity. Pick one production migration path only after a measured, exact-device benchmark and full interface parity; do not count library presence as brain improvement.

## 18. Open-PR triage beyond the primary candidate chains

### Local-only policy — PR #561

PR #561 is the current-mainline attempt to remove the embedded OmniRoute/Node runtime (~352 MiB extracted build payload), direct Anthropic API-key paths, ChatGPT Plan Seat inference, OVH proxy and remote Jev phone-action decisions, while retaining the Claude owner-authorized MCP surface and typed device-control boundaries. It is a coherent candidate for the zero-paid-API local-core policy, but it intentionally leaves Builder blocked until local source synthesis is proven. Its exact-head run #51300516538 failed Android instrumentation: 116 tests, 4 failures. Two ObjectiveExecutionLedgerRepair tests throw JSONException "No value for operation"; two SettingsScreen tests fail click/scroll semantics after settings UI changes. Debug APK itself passed, all six JVM shards passed. The runner also emitted /dev/kvm and SDK installation warnings, but the test process ran and produced these four source/test failures. Do not merge until those regressions are repaired and the owner-approved Claude/subscription handoff boundary is reconciled with the local-only policy.

PR #526/#528 are older, heavily divergent precursors; #561 explicitly supersedes their stale/stacked branch content. Do not merge #526 or #528 as separate policy changes.

### Separate-app experiment — PR #565

PR #565 adds a second standalone application identity ai.friday.next rather than integrating the individual core into the existing Friday application. Its special Friday-Next workflow passes, but normal Android build run #51442512399 fails at repository policy/plan parity and dependency packaging. The PR is not a continuation of the installed app and risks creating a competing identity/app rather than improving Friday's single continuity. Treat it as research only; do not merge it into the shipped product without an explicit architecture decision.

### Claude efficiency — PR #557

PR #557 adds an eight-operation, read-only, per-step allowlisted batch MCP call with independent idempotency, per-step timing and a complete-response 8 KiB cap. Exact-head Live Control service run #51614213770 and Android build run #51614213879 passed. It reduces tool round trips and bounds returned bytes; provider token savings remain unmeasured. Its base is an older main snapshot (de9c6bae...) and it must be reconciled with current main before merge. This is a useful low-risk efficiency layer, not a substitute for durable on-device task checkpoints or a running Builder.

### Dependency origin and licensing — PR #559 / #563

Main currently depends on com.flyfishxu:kadb:1.3.0 and has an unfiltered JitPack repository. PR #559 narrows JitPack to the SPAKE2 group after a Maven Central 429 and documents that the transitive spake2-java artifact is listed GPL-3.0 while the Friday repository has no root LICENSE/COPYING file or declared SPDX licence. Its exact-head run #51288520406 failed on the same duplicate-resource and Kotlin-jdk7 build blockers. PR #563 vendors an Apache-2.0 Kadb-derived host transport but still uses the SPAKE2 dependency path. This is a distribution/legal review blocker, not merely a repository URL fix. No legal conclusion is made here; the release must not silently assume the whole dependency chain is Apache-2.0.

### Updater truth — PR #558

PR #558 corrects the mismatch between persisted "up to date" text and the actual PackageManager-installed versionCode/source revision. Its exact-head run #51288148055 failed on the shared duplicate-resource/Kotlin test-classpath blockers, not on the updater assertion itself. The fresh phone now reports installed 1.0.1590/versionCode 2590/source 1945e..., and update channel says up to date at 2590; this removes the previously observed 2587 text discrepancy but does not validate PR #558 or prove the installed source equals current main. Rebase and test against current main before accepting.

### Unreachable ML Kit payload — PR #527

PR #527 proposes removing com.google.mlkit:face-detection and the unreferenced CameraPresenceController/VisionScreen prototype. Its historical exact-head CI run #50441563877 passed; it is based on old main 35e6cd and needs rebase. Current main still declares ML Kit and the repository has no root licence declaration. Its body reports 12.8 MB of ML Kit payload in a signed APK and no route from the production navigation graph; verify the current graph and measured current APK before deleting. This is a credible APK/dependency cleanup candidate, but lower leverage than the live brain, Builder, privacy and tablet blockers.

### Storage accounting — PR #540

PR #540's exact-head run #51082414074 passed CI, but its branch is based on 0b79f77 and is 45 commits deep. It adds safe digest-based deduplication and bounded aggregate storage accounting; it explicitly avoids deleting any possible duplicate. The phone currently reports one catalog model and two imported GGUFs, with a possible same-size/same-prefix 396.7 MB duplicate that is not full-digest verified. Rebase and compare current storage before any cleanup. Never delete the 1.27 GB imported model or possible duplicate without full digest, selection/in-use and backup checks.

### Backup privacy and forget — PRs #524 and #525

Both candidates contain concrete privacy improvements and old green CI runs, but both are based on old main 35e6cd. They must be rebased and tested against current main; the production gaps they address remain present in main. Their priority is higher than speculative new cognitive modules.

### Other open candidates

- #582 and #562 are explicit Claude/ChatGPT task-mailbox PRs marked "do not merge"; they are handoff artifacts, not product code.
- #554 is a site preview branch marked "do not merge"; it is a customer/site artifact, not Friday application code.
- #555 is an older website share-intake candidate and overlaps the newer bounded artifact flow in #556; reconcile rather than merge two independent content pipelines.
- #549 is diagnostic-only and based on a previous main; its credential-save timeout change must not be mistaken for a production fix.
- #541 is service-side OAuth rejection logging; its historical production metrics are from a previous main/deployment and need current service verification before claiming current health.
- #502 Shizuku stale UserService cleanup has a historical failing build and no physical PID/rebind proof; keep it separate from the fresh phone bridge state.
- #116/#115 describe a zero-bill AI pool and Objective 1 Builder contract, but are old exploratory architecture proposals. The live phone has zero eligible Builder resources; do not build a second "AI pool" abstraction without proving a no-additional-payment provider or local synthesis path.
- #276/#277 are old Sentinel/one-shot approval candidates and need current-main rebase and exact-head verification before integration.

## 19. Mainline build reproducibility — separate failures and safe consolidation

The exact main push run #51285500300 on e82e437 is **failed**, not a clean baseline. It shows:
- Source inventory, all six JVM shards and aggregate JVM evidence passed.
- debug APK and disposable Android instrumentation failed.
- Gradle dependency resolution hit Maven Central HTTP 429 for com.github.Flyfish233:spake2-java:1.0.5, which is required by com.flyfishxu:kadb:1.3.0. The artifact's declared origin is JitPack, so repository ordering is wrong for that group.
- APK assembly failed because four libraries contribute META-INF/versions/9/OSGI-INF/MANIFEST.MF: jspecify 1.0.0 and BouncyCastle bcpkix/bcutil/bcprov 1.82.
- Android Lint's AGP model also produced a configuration-cache serialization failure; the dependency graph failure was the explicit nested task failure.

Three candidate PRs address overlapping pieces:
- #556 uses an exact OSGi metadata path exclusion and excludes kotlin-stdlib-jdk7 from MockWebServer/OkHttp TLS Android-test dependencies. Exact-head full Android run #51685192445 passed, including all six JVM shards, APK build, Android instrumentation and test APK packaging.
- #557 adds the same dependency exclusions plus a no-configuration-cache Lint invocation; exact-head service run #51614213770 and Android run #51614213879 passed. However, its Gradle patch also excludes META-INF/DEPENDENCIES, META-INF/LICENSE* and META-INF/NOTICE* across all dependencies. That broad exclusion is not acceptable without a complete replacement attribution inventory; it can strip required third-party notices from the distributed APK. Do not copy those broad exclusions.
- #559 routes only the com.github.Flyfish233 group through JitPack before Maven Central and adds a repository policy test. Its exact-head run #51288520406 still fails the other resource/Kotlin blockers. It has not proven a clean integrated build.

Correct integration is a deliberate merge of the narrow exact duplicate-resource exclusion, scoped Kotlin jdk7 exclusions, lint no-configuration-cache workaround where needed, and filtered JitPack origin routing—while preserving license/notice resources. Then run from a cold Gradle cache to prove the dependency origin and build are reproducible. PR #556's green run alone does not prove the JitPack 429 cannot recur; its patch does not change settings.gradle.kts. PR #557's green run is not a reason to discard all license metadata.

## 20. Published release versus installed phone and current main

The GitHub API reports the latest published release as Friday 1.0.1178, tag friday-v1.0.1178, published 2026-12-07. It contains a signed app-release.apk of 54,902,194 bytes, SHA-256 dff660d95ccc15e2124068428da2b86386b957c526f5dcc467a1b0b3c1585771, plus release metadata and checksum assets. Its tag points to commit fae62552bdaca55cbbda3a2bf7c7e058fab1b8c8.

Current main e82e437c is 653 commits ahead of that release tag. The installed phone reports versionName 1.0.1590, versionCode 2590 and source revision 1945e651b43ad4313b62819d86d6bab6286af1b9, which is 644 commits ahead of the release tag and 9 behind current main. This is a later development/source build than the latest published release; do not assume it is the latest signed release or that its signing certificate is compatible with the published APK. The installed package's signing certificate and release-to-device in-place update compatibility were not exposed by the current read-only snapshot.

The current main build run #51285500300 failed and produced no verified APK. The audit PR #583 has no successful exact-head build after its latest documentation commits. The latest published release is therefore not an installable delivery of the current main candidate. Release workflow inspection confirms publication is owner-dispatched (publish_release defaults false); automatic signed-candidate creation after main CI is not the same as publication. No release was created or installed in this audit.

### Consequence

The delivery path is a hard objective: after mainline build blockers and candidate integration are resolved, produce a reproducible signed candidate, verify signer/package/version/checksum, compare installed signer before offering in-place update, then perform owner-authorized installation and post-update health/continuity checks. A green build alone is not delivery.

## 21. Repository governance and evidence access limits

- GitHub repository metadata confirms public visibility, default branch main and admin-level permission for the linked owner account.
- The repository's GitHub rulesets endpoint returned an empty list. The classic main branch protection endpoint returned HTTP 403 "Resource not accessible by integration"; therefore classic branch protection status is **not examined**, not assumed disabled. The connector cannot currently verify required reviews, status checks, force-push restrictions or bypass permissions.
- Root LICENSE and COPYING files are absent. The repository therefore has no root-level declared project licence in the checked paths. Third-party dependency licence/notice inventory is incomplete; this is a release-governance gap.
- GitHub secrets and signing-key material were not read and are not exposed by the connected integration. The release signing workflow's secret presence and installed phone signer identity remain not examined.
- The GitHub source archive could not be downloaded into the analysis container: outbound DNS/network access is unavailable. Repository-wide source inspection therefore relied on GitHub file/diff APIs and prior tree enumeration, not a local full clone. Full dependency/SBOM scanning and every-test static reachability analysis remain incomplete.
- No connected Galaxy Tab A7 was visible in the live phone snapshot. Tablet transport candidate code/CI was examined, but physical tablet pairing and remote control remain not examined.

## 22. Reintroduced root ZIP archives — privacy incident requires content classification

A fresh recursive tree of current main (e82e437c...) contains four root-level ZIP archives uploaded on 2026-12-11 after issue #76's documented cleanup:
- New folder.zip — 19,677,866 bytes; commit 755d7d87 (2026-12-11T23:53:25Z).
- New Folder 1.zip — 19,919,741 bytes; commit 9edbc8e3 (2026-12-11T23:54:44Z).
- New Folder 2.zip — 20,007,039 bytes; commit 48995b56 (2026-12-11T23:56:15Z).
- New Folder 3.zip — 15,071,923 bytes; commit 2511b1b5 (2026-12-11T23:57:24Z).

Issue #76 says the earlier root-level owner archives and a later New folder (1).zip/device-evidence archive were removed from the current tree, while the historical Git-object purge remains outstanding. These four later uploads contradict the issue's current-tree-clean claim. Their names are ambiguous; they may be owner-provided evidence or private conversation exports. Their binary contents were not inspected because the connected GitHub file reader does not support binary archive extraction and the analysis container has no outbound network. Do not claim they are private conversations, but treat them as potentially sensitive public exposure until classified. Do not silently delete them without content classification because they may be evidence needed by the project. The forensic-report ZIP is a separate 476,146-byte archive added 2026-12-14 and may be a legitimate report artifact; it too has not been opened.

Immediate safe action is to stop further archive uploads, classify each archive's purpose/content through a trusted owner-provided manifest or secure local inspection, then remove any private conversation or secret-bearing archive from every current ref and perform the coordinated history purge described in issue #76. The issue remains open. Current public-tree privacy cleanup is not complete.

## 23. Source/test inventory and test-quality blind spots

A fresh recursive Git tree for current main e82e437c returned 1,845 entries (1,505 files, 340 directories; not truncated). Main app contains 1,156 entries. The source inventory includes 646 production Kotlin files under mobile/app/src/main/java/ai/friday/assistant and 422 Kotlin/Java unit-test source files under src/test plus 53 Android instrumentation source files under src/androidTest. Other test sources include 24 Python test files, 10 JavaScript/MJS test files and one C++ test source. This is file inventory, not a count of individual assertions or tests executed. The tree has 1,131 Kotlin files overall and 179 Markdown files.

The main package has 90+ top-level organ/feature packages, with large groups in cognitive (59 source files), humancore (53), model (46), voice (46), UI (34), companioncore (29), vf (19), bootstrap (18), memory (18), diagnostics (16), identity (16), body (15), GitHub (14), symbiosis (14), Android (13), cloud (13), livecontrol (13), research (12), cognition (11), failure (11). The app is a large monolith/module, not a small set of independently buildable Android libraries; only :mobile:app and :mobile:shizuku-hidden-api-stub are Gradle modules. Other areas include service, runtime, tools, research, formal Lean, docs and vault.

### Concrete test blind spots

- The Android emulator in exact-head build #556 run 51685192445 executed 141 instrumentation tests with 0 failures and 1 skip. The skipped test was Aarch64AsmWorkerLaunchInstrumentedTest.packagedWorkerSelectionExecutesInsideFridayAppSandbox because the emulator ABI is x86_64. Thus the green emulator run does not prove the production ARM64 worker can launch in the app sandbox.
- The current main Gradle file explicitly excludes OllamaModelBackendTest and OllamaModelBackendLiveWiringTest from default unit-test sweeps. They are only run by the manual verifyLiveOllama task against a pre-warmed local server. The default build workflow does not run this task; there is no real-model generation proof from these tests in CI.
- Research/legacy-prototypes test files are outside the two configured Gradle modules; their presence in the tree does not mean they run in the Android build.
- The x86_64 emulator and JVM test shards cannot establish Tab A7 Wireless Debugging, TLS pinning, real screen capture, real touch/swipe, ARM64 native worker execution or actual model generation on the owner phone.
- The CI source inventory and static vision audit are not runtime reachability tests. The #567 task executor remains unreachable from production despite passing unit/instrumentation tests; the #566 JNI engine remains unconstructed by InferenceService despite passing compile/instrumentation.
- Full assertion-level review of the 422 unit and 53 instrumentation sources has not been completed. The counts above must not be presented as test quality or coverage percentages.

### Test execution quality / flaky environment evidence

In #556's passing emulator run, Android SDK installation initially retried and adb/emulator console emitted failures before the emulator recovered and completed the 141-test run. This is a flaky environment symptom, not a test failure. The final test result was 0 failures, 1 architecture skip. Record setup retries and skipped architecture-specific tests separately from pass/fail; do not call the entire Android matrix fully covered.

## 24. The actual self-repair loop is not running in Friday

Current main source verifies the critical gap described by open issue #505:
- CloudVmSandboxExecutor is explicitly retired, documented as not wired into FridayEngine, and always returns a failed StressResult with "cloud VM sandbox is not implemented".
- SelfRepairLoop is explicitly documented TEST-AND-TOOLING-ONLY and says nothing instantiates it in the live FridayEngine. A direct source check of FridayEngine.kt contains no SelfRepairLoop or CloudVmSandboxExecutor reference.
- ObjectiveExecutionWorker is a durable WorkManager reconciler/decomposer, but its parent decomposition is cloud-only through FridayEngine.builderCloudModelRouter. It does not invoke REA or an isolated candidate sandbox; it polls candidate CI and records results.
- ObjectiveBuilderCandidateExecutor is cloud-first, public-repository-only, requires an eligible OmniRoute subscription route and refuses local-model fallback. It can publish a bounded draft candidate, but does not independently execute/verify it.
- The live phone confirms zero eligible Builder resources, local execution disabled, no active worker and six queued parent assessments. The scheduled periodic WorkManager job is not a running worker.
- The repository's candidate-sandbox workflow is an isolated CI profile (build/lint/contracts), not a connected Friday-owned REA repair cycle. A green repository build is not the same as Friday diagnosing a runtime failure, generating a patch, testing it in an isolated sandbox, and verifying the postcondition.

This is the highest-leverage engineering autonomy gap. The repair should not resurrect a cloud VM or add another parallel executor. Use a typed, allowlisted GitHub Actions candidate worker: task ID, exact candidate branch/ref and SHA, fixed test profile, no arbitrary shell/workflow names; verify checked-out SHA; run bounded build/tests/emulator/lint; persist logs, artifacts, APK digest and a machine-readable result; phone polls the exact run/task and preserves checkpoints. REA must be a version-pinned investigation tool invoked by the same task authority. The model-generated patch remains untrusted; source changes to workflows, signing, manifest, permissions, update/security or authority require owner approval. This can be zero-additional-cost for a public repo on GitHub-hosted Actions, subject to public runner limits, timeouts and concurrency.

The external ChatGPT/Claude collaboration gap remains separate: PR #581 is a mailbox/consultation proposal, not a mechanism that can wake an already-open consumer conversation. Do not claim autonomous external model wake until an actual request→assistant response→task resume round trip is measured.

## 25. CI worker capabilities — what exists versus what is still missing

A more detailed read of the two relevant workflows refines section 24:

### OpenCode Builder workflow exists, but uses a prohibited cloud model endpoint

- .github/workflows/opencode-builder.yml has a typed task envelope, exact-base-SHA validation, public-repository gate, a read-only agent job with no persisted write credential, a separate publisher job with contents/PR write, a 12-file/512-KiB patch cap, path/credential checks and draft PR creation. It does not merge or release.
- The coding agent is explicitly instructed not to run tests/emulators/instrumentation, and the publish job only performs patch/path/secret/whitespace checks plus Python syntax compilation. It records verification as pending PR CI and sandbox.
- The default model endpoint is OVH's hosted OpenAI-compatible service (oai.endpoints.kepler.ai.cloud.ovh.net), via tools/friday-builder/ovh_paced_proxy.py. It is described as free/unauthenticated, but it is still a third-party hosted cloud model API and is outside the owner's zero-vendor-cloud-API boundary. It is not on-device or a ChatGPT/Claude consumer-subscription connection. Do not count it as compliant merely because it is free.
- The workflow is an isolated patch generator and publisher, not a verified autonomous repair loop. It does not dispatch the candidate-sandbox workflow after opening the PR and does not update the phone's durable objective worker with the PR/verification outcome in the same workflow.

### Candidate sandbox is a useful verifier, but not a full test profile

- .github/workflows/candidate-sandbox.yml validates typed task/SHA inputs, checks out the exact SHA, builds the debug APK, runs Android Lint, creates a machine-readable summary, verifies provenance and uploads bounded artifacts. When CI failed and the APK can still be assembled, it can install pinned REA/JADX tooling and inspect the exact candidate APK, then upload REA evidence.
- Its manual dispatch input only offers android-debug, and its initial shell validation accepts only android-debug. The later android-instrumented/KVM/emulator code path is therefore unreachable through the advertised workflow inputs and also rejected by the current validation. It is dead/inert code until the schema and validation are reconciled.
- The advertised android-debug profile explicitly runs no test suites or emulator. This is acceptable as a fast static/build diagnostic profile, but it cannot be called full candidate verification.
- The workflow has no source-repair stage. REA inspects a failed APK; it does not author or apply a patch. The phone's ObjectiveExecutionWorker does not dispatch this workflow or poll its exact task ID/run ID.
- The agent patch workflow, candidate sandbox and phone objective worker are separate pieces. They are not yet a closed observe→diagnose→patch→isolated verify→repair→reverify→owner review loop.

The zero-budget path should retain the strong task/SHA/publish boundaries, remove the OVH dependency, and connect the live worker to an allowlisted GitHub Actions verifier. For model synthesis, use a local runner model or explicit user-driven ChatGPT/Claude subscription collaboration; do not silently substitute another vendor cloud endpoint.

## 26. Live Railway/Supabase deployment and zero-budget sustainability

### Railway production service

The connected Railway workspace has one project, Friday Live Inspection, production environment. Service friday-live-control-v2 is online with one running replica, zero crashed replicas, zero recent failures, zero warning/critical issues and no staged changes. Its latest successful deployment is e8b01e27, created 2026-12-23 01:13 UTC, source commit 1945e651b43ad4313b62819d86d6bab6286af1b9. This exactly matches the installed phone source revision. The service watches only services/friday-live-control-v2/**, so the nine later main commits do not require a service redeploy. The attached friday-inspection-state volume is live and mounted at /data (500 MB).

The environment also contains an unmounted 500 MB volume named friday-omniroute-data. It is not mounted on any current service. Do not delete it until its contents/retention purpose are confirmed; it is a potential orphaned storage cost and data-retention surface.

### Railway cost reality

The Railway workspace is on the **trial** plan, not a permanent free plan. Current bill is $0, projected bill $0, credits remaining $4.49. This billing period's pre-credit list-price usage is $0.4667: about $0.4627 service container/memory, $0.00393 unassigned disk, $0.00166 egress and $0.00087 CPU. No invoice was issued. The unassigned disk cost is consistent with the unmounted volume, but exact per-volume attribution was not available. This is currently covered by trial credits, not a guaranteed indefinitely zero-cost service. It conflicts with the strict zero-budget requirement as a long-term dependency unless replaced or a sustainable no-cost hosting arrangement is explicitly accepted.

### Supabase DCR project

The Friday-auth Supabase project dtvhwuhmcynpbqfehlvs is ACTIVE_HEALTHY in eu-central-1 and belongs to a Free-plan organization. It has two committed migrations (friday_mcp_audience_hook and claude_mcp_resource_audience). The auth schema has one user, six non-deleted OAuth clients, two authorization records (zero unexpired authorizations), four non-revoked consent records, five active/not-expired sessions and 439 refresh-token records (434 revoked, five unrevoked). These are aggregate counts only; client IDs, redirect URIs, scopes, emails, refresh-token values and user data were not read. No custom public-schema tables or Storage buckets/objects were found in the project inventory. The service environment uses SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY; no service-role key is listed in the service variable names.

Supabase security checks are complete and report one warning: leaked-password protection is disabled. Because this is an OAuth/DCR service with one user, this does not establish an active password attack or DCR failure; it is still a hardening item if password-based sign-in is enabled. No Auth settings were changed.

### Claude GitHub connection: source present, live Claude acceptance still not examined

Current main source includes CLAUDE_MCP_MANIFEST_V5_OPERATIONS and ClaudeGitHubOperations for bounded GitHub repository inventory, tree/file reads, issue/PR bodies, issue comments, reviews, inline review comments, commit comments, releases, workflows, runs, artifacts metadata, PR files/commits and workflow job logs. FridayEngineeringCommandBridge routes Claude's github operations through the phone-side GitHub credential store and permission checks. The GitHub inventory is paginated and redacts secrets. The exact installed phone source revision 1945e651 is also the latest successful Railway service deployment, so the app/service source pair is aligned.

The implementation is not unlimited: issue/PR/comment bodies are truncated in inventory summaries (for example 1,000 characters for comments and 2,000 for inventory bodies), workflow jobs are capped at eight with 12 steps each, and extracted job logs are capped at 48 KiB (512 KiB extraction); artifact contents are not downloaded. The full repository audit therefore requires paging, full file reads and explicit truncation tracking.

The ChatGPT connector currently exposes the ChatGPT actor's v4 phone-operation manifest, not the separate Claude v5 OAuth/DCR endpoint. Source and deployment are present, but an actual Claude client DCR handshake, live GitHub inventory call, OAuth consent/refresh and post-consent task round trip were not executed from this session. Do not claim live Claude acceptance solely from passing source tests or Supabase DCR row counts.

## 27. Plan precedence and conflicting execution orders

The canonical plan is outcome-led and its latest sections explicitly defer the brain workstream's implementation order to the owner-approved FRIDAY_BRAIN_OUTCOME_BRIEF. The Brain Outcome Brief was updated 2026-12-23 and freezes broad voice implementation/refactoring during Stage 1 unless a proven blocker prevents an integrated turn. The older CONTINUOUS_COMPLETION_DIRECTIVE (last updated 2026-12-17) says the basic voice loop should be completed first. Canonical Objective B also retains "Voice-first Presence" as a user-visible product objective.

These are not safely resolved by blindly choosing one document:
- The physical phone reports voice host/state BOUND/READY, 5 final transcripts, 4 accepted turns and 4 replies delivered, but 13 STT failures and en-US/ar-EG locale CHECK_ERROR. This is partial evidence of a working path, not physical audio-quality acceptance.
- The latest Brain Outcome Brief is more specific and newer for the brain Stage 1 implementation; the canonical plan explicitly gives it that authority. Therefore do not launch a broad voice rewrite while Stage 1 model loading/generation is the critical path.
- Preserve Objective B by requiring one narrow physical voice smoke test as a gate: wake/recognize one owner utterance, receive the real neural response, speak it audibly, and confirm one follow-up turn. If the current voice path blocks that integrated turn, repair only the proven blocker. If it succeeds, keep voice frozen and continue the brain brief's Stage 1. Stage 2 Cortex then owns full voice↔brain↔memory integration.
- Do not declare voice complete from service readiness or transcript counters. The physical audio smoke test remains not examined.

The Brain Outcome Brief also references PR #523 for the Q8_0 working-set stage. The owner no-merge constraint remains controlling: PR #523 cannot merge while memory accounting undercounts. PR #542 is a separate rebase candidate with safer raw-GGUF accounting, but its current head is 13 commits behind main, and the exact-head CI does not rerun the real-model QEMU golden after the final fixes. The brief must eventually be reconciled to a corrected successor or a fixed #523; do not simply ignore the explicit memory gate.

The canonical plan's model provisioning section still pins the Qwen artifact to Hugging Face. A later owner boundary in issue #421 says acquisition must be GitHub-hosted/bundled and not depend on Hugging Face. The later owner instruction supersedes that historical URL. Update the plan only after a GitHub-hosted artifact with exact byte/digest/header verification exists; do not invent a replacement URL.

The legacy JARVIS, old companion-core and older phase/milestone reports remain historical architecture/provenance, not competing product definitions. The active definition is the single continuing human Friday; machine-side models, tools, workers and remote devices are replaceable background capabilities. Issue #192's Continuity-First Task Fabric is research-only and must not create a second authoritative memory/task substrate.

The engineering-agent design doc is also only a design contract; it assumes Codex app-server/OAuth availability, which is not present in the current live app and is not an entitlement to assume for the owner's Free ChatGPT plan. The current OpenCode workflow uses OVH cloud inference, which violates the zero-vendor-cloud-API boundary. Replace the implementation direction with the bounded GitHub Actions worker plus explicit ChatGPT/Claude consumer-assistant collaboration, not a new paid API dependency.

## 28. Capability manifest drift versus live source and device evidence

Current main's mobile/app/src/main/assets/capability_manifest.json says updated=2026-12-06 and schema_version=2. It is not synchronized with the Dec 23 Claude GitHub source integration:
- The manifest's claude_companion limitation says only Obsidian and persistent SKILL.md operations are exposed. Current main has ClaudeGitHubOperations, Claude MCP v5 inventory/tree/read_file/actions/candidate operations, and FridayEngineeringCommandBridge routes the Claude actor to those operations. The phone and Railway service are both at source commit 1945e651, which contains this code.
- The manifest says ChatGPT task proposal ingress and task status query are false/retired, while the connected plugin tool catalogue still advertises friday_submit_task and friday_task_status. The live phone's capability manifest says owner-gated external task intake is false. No task was submitted during this audit. This discrepancy must be resolved before using those tools.
- The manifest says physical_device_install_verified=false, but a fresh live inspection confirms Friday 1.0.1590/versionCode 2590 is installed on the owner's phone at source revision 1945e651. This does not mean current main or a current signed release is installed; the field needs narrower semantics.
- The manifest says runtime availability is not verified, while the fresh Live Control snapshot reports connected, enrolled, not revoked and snapshot_fresh=true. This is likely a stale/static source manifest, not a live connection health reading.
- It correctly says offline_model_installed_and_loaded=false, cloud reasoning provider configured=false, Egyptian Arabic voice quality not device-verified, developmental-learning acceptance not proven and arbitrary source rebuild/native APK replacement unavailable. These match current evidence.
- permanent_production_signing_configured=true is a source-level flag, not proof that all five release secrets are currently available or that the installed 1.0.1590 signer matches the published release. Secrets were not read.

The manifest's own evidence_semantics says true only proves a source-level production path and false means not currently verified. The Dec 6 date makes it stale relative to the Dec 23 phone/service source. Regenerate/update it only after the owner-approved source/CI/live acceptance distinctions are encoded. Keep the static manifest separate from runtime health telemetry; do not make one boolean carry both meanings.

## 29. Claude GitHub owner-reviewed patch flow — merged and deployed source

PR #548 ("feat(claude): add bounded owner-reviewed GitHub patch workflow") is closed/merged into main at 2026-12-23 01:13 UTC. Its exact-head build run #51210949288 and Live Control service run #51210949248 both passed. It adds:
- Claude GitHub candidate creation via a fixed workflow_dispatch action, with a task ID, title/body, existing base ref, claude-patch/* target branch and base64 unified patch capped at 32 KiB.
- Separate githubWorkflowWrite consent for patch dispatch; workflow files are excluded from the normal patch path and require a distinct workflow grant.
- No direct push to main: the workflow checks out a base, creates a separate claude-patch branch and opens a PR.
- Scoped GitHub token permissions, patch path/size/secret validation and owner-reviewed PR handoff.
- Safe Claude MCP connection diagnostics with bounded fields and no request secrets.

The live Railway deployment commit 1945e651 includes this merged source and matches the phone's installed source revision. Therefore the bounded Claude patch path is implemented and deployed at source level. It is not proof that a live Claude account completed OAuth/DCR, that the owner enabled the required GitHub write/workflow grants, or that a full task was created and resumed. The actual Claude endpoint was not exercised from this ChatGPT session. It also does not automatically connect to the ObjectiveExecutionWorker or dispatch candidate-sandbox after PR creation.

## 30. Claude full-inspection objective — merged source, partial physical acceptance

PR #530 ("Fix Claude Companion build and complete Friday inspection connection") and PR #533 ("Complete phone updater and repository-history inspection") are both closed/merged on 2026-12-21. Their exact-head build and Live Control service runs passed:
- #530: build #50767534706 and service #50767534698.
- #533: build #50767410410 and service #50767410454.

They add/extend the full-inspection objective, paginated GitHub inventory (branches, all-state issues/PRs, issue comments, reviews, inline review comments, commit comments, releases/assets, workflows/runs/artifacts, PR files/commits and commit history), source file ranges, workflow log access, updater state projection, owner grants, and Claude v5 manifest parity tests. PR #548 then adds the bounded owner-reviewed patch dispatch described in section 29.

The objective file .ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md still explicitly says Status: In progress — implementation and phone verification are not complete. Its acceptance requires a signed Friday update installed, Claude's OAuth/DCR handshake, a fresh live phone inspection, and complete evidence-based repository inspection. Current evidence now advances part of that gate:
- Phone source revision 1945e651 is installed and the matching Railway service deployment is live at the same revision.
- The service source and app source include the Claude v5 GitHub inventory and owner-reviewed patch workflow.
- The Supabase Friday-auth DCR project is active and contains OAuth clients/consents.

But the installed build's production signer identity is not verified; the latest published release is still 1.0.1178 (653 commits behind main); no Claude client DCR/OAuth handshake or live Claude tool call was executed in this session; the GitHub inventory implementation has response/job/log limits; and the full repository/PR/comment/artifact audit remains incomplete. Therefore the objective is **partially implemented and deployed, not accepted/complete**. Update the canonical plan's stale Dec21 reconciliation only after these acceptance gaps are closed or explicitly recorded as blocked.

### 22.1 Historical private archive reachability — verified

Issue #76 and its owner comment explicitly identify New Folder chats.zip as private owner conversation data and log.zip as an unclassified diagnostic archive. Both were removed from the current tree, but their addition commits remain ancestors of current main:
- New Folder chats.zip addition commit 1aec50652d9936d2cde0b2d192ab21d51ba4cdff is an ancestor of main (3,831 commits follow it).
- New folder (1).zip device-evidence addition commit 594a91bfc73cad32d30710bf5131e7fe085836bf is an ancestor of main (2,108 commits follow it).
- log.zip addition commit 5e036d234e01bb452a53fd3e9a99f749d36ad0c1 is an ancestor of main (1,777 commits follow it).

Therefore the old private conversation archive blob is still reachable from public Git history even though the current tree no longer lists that filename. The issue itself says history purge is outstanding. Do not claim the privacy incident is resolved. A coordinated history rewrite plus force-update of all refs/forks and invalidation/rotation of any exposed credentials is required if the archives contain secrets; the user must be warned that public forks/caches may retain copies.

The four Dec 11 ZIPs are distinct later uploads. Their contents remain unclassified and must not be labelled private or safe until inspected. The 476 KB forensic report ZIP is also not classified.

## 31. Actual shipped tablet capability versus the requested Claude hands

Current main's RemoteAndroidDeviceClient.kt is a limited ADB utility:
- It validates a private/link-local IP, pairing port and six-digit Wireless Debugging code.
- It performs Kadb PAKE pairing, creates a TLS ADB connection, encrypts the host certificate/private key at rest using Android Keystore AES-GCM, and reads model/release/SDK/screen size/density.
- Its only action is a fixed app launch request using monkey plus dumpsys confirmation. It has no screenshot capture, UI hierarchy extraction, tap/type/swipe actions, action batch executor or Claude tool surface.
- It does not persist or validate a peer/tablet TLS certificate pin; the stored certificate fingerprint is the Friday host identity, not proof of the tablet peer identity.

Therefore the installed/current-main app does not yet deliver the requested "Claude is the brain, Galaxy Tab A7 is the hands" capability. It can pair/connect/inspect/launch only. The full candidate path is in unmerged PRs #563 and #568: owner-only PAKE pairing, peer TLS pin verification, bounded screenshot/hierarchy projection, typed tap/type/swipe/scroll actions and bounded Claude-controlled action batches. PR #564 adds policy/perception contracts but no transport or executor. These candidates are source + CI/emulator only; the actual Tab A7 has not been paired or tested.

The current Claude v5 manifest on main does not include tablet action operations; the candidate tablet branch adds them. Do not advertise screenshot/UI control or remote gestures as available in the installed app until the stack is integrated, deployed, installed and physically accepted on the Tab A7. The current phone snapshot did not show a connected tablet.

### 31.1 Candidate tablet safety contract — strong controls, deliberate workflow limits

Source inspection of PR #563's RemoteAdbKadbTransport, RemoteAdbTlsPinPolicy and PR #568's RemoteAdbBatchExecutor confirms meaningful safety controls:
- Tablet peer TLS certificate pin is observed during the PAKE pairing handshake and persisted only after successful PAKE completion; reconnect fails closed on pin mismatch. Pin revocation requires explicit owner approval.
- The Claude operation accepts typed JSON steps only (snapshot, screenshot, open_url, tap, tap_node, type, swipe, back); no caller-supplied shell field. It is capped at 12 steps, one screenshot, 24,000 text characters, 10 seconds per step and 20 KiB compressed screenshot.
- Actions require fresh tree SHA-256 and postconditions. Execution stops at the first failure and returns structured receipts.
- Screenshot capture is blocked if a password field is present before or after capture; password input/tap is blocked; UI hierarchy redacts email/phone text and password field values; Chrome address-bar interaction is blocked.
- The operation is restricted to Chrome on aistudio.google.com, not arbitrary websites. The current Tab A7 workflow must fit this host allowlist or a separate explicitly approved site policy is required.

Two limitations remain:
- Screenshot pixels are not redacted for email/phone/other private text. The hierarchy redaction does not redact pixels. Remote screenshot access therefore needs an explicit owner grant and clear disclosure; avoid capturing unrelated private screens.
- High-impact actions whose visible label matches send/pay/delete/remove/purchase/buy/publish/submit/generate/run/install/merge/confirm are rejected with remote_adb_owner_approval_required. The batch schema has no one-shot owner approval token, so Claude cannot remotely complete these steps. This is safe by default, but it means the requested workflow may stop at a consequential button until the owner physically acts. If remote one-shot approval is added later, it must be task-scoped, action-specific, time-limited, bound to the current UI-tree digest and issued only by a local owner interaction; never weaken the block with a generic global grant.

## 32. Fresh phone model preflight — exact reason the neural brain is not running

A read-only models.status command completed on the live phone at 2026-12-25 14:54 UTC. It confirms:
- Active provider is HEURISTIC; it is explicitly a deterministic heuristic fallback, not neural generation. The reported active_health.model_loaded=true refers to the heuristic-fallback model only.
- Available providers are exactly [HEURISTIC]. Resident, reasoning, voice and vision tiers are all unloaded; resident/reasoning handles are not cached.
- The catalog Qwen3 0.6B Q4_K_M GGUF is present and marked verified_installed=true: 396,704,416 bytes, SHA-256 prefix b0638f08417a.
- A second imported Qwen3 0.6B file has identical byte count and SHA prefix but is only PRESENT_SIZE_MATCHED_NOT_CHECKSUM_VERIFIED. It is a possible duplicate, not a verified duplicate.
- The imported Qwen3.5 2B file is 1,270,808,032 bytes and only size-matched, not checksum verified.

The 0.6B model is not rejected because the file is absent. It is blocked by the current full-load working-set admission:
- Qwen3 0.6B: estimated resident 428 MB (205 MB direct weights + 218 MB converted Q8_0 weights + 6 MB auxiliary), required total 2,507 MB including 512 MB worker allowance and 1,536 MB Android reserve; host available 2,222 MB. It is short by 285 MB; admitted context is zero.
- Qwen3.5 2B: estimated resident 1,447 MB, required 3,526 MB, host available 2,193 MB; short by 1,333 MB.
- Effective admission headroom is only 89 MB against a 432 MB memory threshold. Total RAM is 7,397 MB, system-available RAM 2,136 MB, battery 10% and not charging, thermal level 0.
- CPU load is not measured: proc-stat read is malformed/unreadable and admission uses an unknown-load substitute. No recent OOM kill was recorded.

This is the actual brain bottleneck: the app has the correct small model file but the current resident-weight backend keeps matrices resident and the conservative worker/Android reserves prevent loading it. Do not lower reserves blindly or force-load the model at 10% battery. The right comparison is a measured demand-paged/file-backed path with correct accounting (PR #542) versus the b12971 mmap backend (PR #566), with exact physical-device peak RSS, p95 latency, token throughput, battery/thermal and memory-pressure measurements. The chosen backend must preserve streaming, cancellation, chat template, tokenizer, context accounting and POINT embeddings before production selection. Until then, Friday's "brain" is the deterministic heuristic fallback; no neural inference is active.


## 33. Git branch governance and unassociated branch inventory

The live GitHub API reports 588 branches and 524 pull requests (39 open, 485 closed; 315 merged and 170 closed-unmerged). The all-state PR inventory contains 125 drafts. Mapping PR head refs to branches gives 39 branches with open PRs, 314 unique branches associated with merged PRs, 164 associated with closed-unmerged PRs and 71 branches with no PR head. The mismatch between PR counts and branch counts is expected because some PRs reused branch refs.

A live paginated branch query shows 0 of 588 branches are marked protected. The repository rulesets endpoint is empty. The classic main branch protection endpoint returns 403 to this integration, but branch metadata explicitly reports main.protected=false. There is no evidence of required review/status-check enforcement. Main is currently unprotected. The latest main commit e82e437c is also not GitHub-verified/signed. This is a high-severity authority and supply-chain control gap: any write-capable path or compromised account can push directly to main, and release signing workflows are downstream of an unprotected source branch. Add a repository ruleset requiring PR review and exact required checks, disallow force-push/deletion, restrict bypass to the owner, and protect workflow/signing changes with explicit review. Do not enable bypass for automation.

The 71 unassociated branches are not all abandoned. A first-pass compare of 20 high-priority branches against main found:
- Three are already ancestors of main despite no current PR head; these are stale refs, not pending changes.
- Recent audit continuations audit/friday-coverage-20261224-continuation (6 commits ahead, no behind) and audit/friday-coverage-20261223-v2 (3 ahead) contain raw audit inventory artifacts. The Dec24 continuation's six JSON files were independently parsed and cross-checked against the live API; its counts are one day stale (585 branches/521 PRs versus live 588/524), but its issue/release counts match.
- fix/github-only-model-provisioning is 11 commits ahead and 287 behind; it contains a candidate but is too divergent for direct integration.
- feat/closed-loop-rea-builder-repair is 90 commits ahead and 1,854 behind; feat/builder-local-model-fallback is 4 ahead/2,785 behind; feat/builder-free-ovh-olala is 11 ahead/536 behind. These are historical divergent candidates, not safe merge targets.
- The remaining 51 unassociated branches have not been individually diff-classified. The full 588-branch list is inventoried, but classification remains partial.

### CI history: 1,000-run raw inventory independently checked

The Dec24 audit branch contains two non-overlapping files with 1,000 unique workflow-run records covering 2026-12-21 09:09 UTC through 2026-12-24 15:44 UTC. These are raw API records, not a summary claim. Recomputed totals:
- 318 success, 124 failure, 541 cancelled, 11 skipped, 5 in progress, 1 queued.
- Build workflow: 641 runs; 49 success, 47 failure, 539 cancelled, 5 in progress, 1 queued. Successful build median 1,661 seconds (27.7 min), p90 1,918 seconds; failed build median 1,112 seconds (18.5 min).
- Friday Live Control v2: 320 runs; 244 success, 74 failure, 2 cancelled. Success median 23 seconds; failure median 22 seconds. Sampled recent failure #51566521547 on an earlier tablet branch commit failed two Claude v5 manifest-hash parity tests (expected 4c7bd8... but actual 941c74...). The later exact #563 head 77ffa8f has successful build #51602811675 and service #51602811702, so this particular drift was repaired before the current head; the 74 failures as a whole have not been root-caused.
- Extract Arabic textbook: 18/18 successful, median 208 seconds; this workflow runs on every main push and is a candidate for path filtering.
- Friday signed release: 14 runs; 3 success, 2 failure, 9 skipped. The latest main build run failed and its release workflow run was skipped. The most recent successful signed candidate is run #51220180431 at source commit 1945e651 (424 seconds); it is not a published GitHub release.

The 539 build cancellations are largely explained by per-ref concurrency cancellation during repeated pushes, but the raw run set does not prove how much compute was saved or wasted. Preserve concurrency cancellation for obsolete runs, but reduce branch push churn, avoid triggering unrelated textbook extraction on every push, and use a single exact-head candidate verification run rather than stacking repeated commits that cancel prior runs.


## 34. Signed candidate artifact verification and measured APK-size regression

The most recent successful signed-candidate workflow run is #51220180431 at main source commit 1945e651b43ad4313b62819d86d6bab6286af1b9. Its unexpired artifact is friday-signed-release-1590 (artifact ID 17616825122), 193,437,342 bytes, GitHub artifact digest SHA-256 30a3d8c355753244963b286cdc9caf5410ce3bdb4b80a5e813592096c4401919. The artifact was downloaded and inspected:
- It contains app-release.apk (201,822,121 bytes), release metadata and APK checksum.
- Metadata says applicationId ai.friday.assistant, versionName 1.0.1590, versionCode 2590, commit 1945e651..., certificate SHA-256 FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8, APK SHA-256 2a26aa8593501e2609720f447d86af913c945de7086af0d10ffc3ff355e8da72, update_mode same-signature-in-place.
- Independently computed SHA-256 of the APK matches the embedded metadata. Independently computed ZIP SHA-256 matches the GitHub artifact digest.
- The live phone reports the same versionName, versionCode and source commit. Thus the installed package metadata exactly matches this signed candidate artifact. The installed package signer itself is not exposed by the phone snapshot, and apksigner is not installed in the analysis container, so signer equality between the installed package and candidate certificate remains not independently verified.
- This candidate is not a published GitHub Release. Latest published release remains 1.0.1178; current main e82e437 is 9 commits ahead of the phone/candidate and its build failed, so no newer signed candidate exists.

### APK size regression and local-only candidate measurement

The 1.0.1590 release APK is 201,822,121 bytes (about 192.5 MiB), versus the latest published 1.0.1178 APK asset at 54,902,194 bytes (about 52.4 MiB): the candidate is about 3.7× larger. Inspection of its ZIP entries shows the largest contributors:
- assets/omniroute-runtime.zip: 124.93 MiB stored inside the APK.
- lib/arm64-v8a/libnode.so: 90.43 MiB uncompressed / 32.29 MiB compressed.
- lib/arm64-v8a/libonnxruntime.so: 24.63 MiB / 9.01 MiB compressed.
- DEX files: approximately 39.8 MiB uncompressed.
- ML Kit face detector JNI: 8.13 MiB / 3.22 MiB compressed.
- Sherpa ONNX JNI/C API: approximately 8.5 MiB / 3.5 MiB compressed.

The 1.0.1590 APK therefore carries a 125 MiB embedded OmniRoute runtime archive plus Node runtime and native integration, despite the live phone reporting only HEURISTIC as an available provider and zero eligible Builder resources.

PR #561's exact-head CI run #51300516538 uploaded an unverified debug APK candidate (artifact 17650285306). Its app-debug.apk is 76,252,903 bytes and contains neither assets/omniroute-runtime.zip nor libnode.so nor libfriday_omniroute_runtime.so. It is 125,569,218 bytes (62.2%) smaller than the 1.0.1590 release APK **despite the debug APK including both arm64-v8a and x86_64 libraries**. This is not an apples-to-apples release comparison: build type and ABI set differ, and the PR's instrumentation suite has four failures. It is nevertheless direct evidence that removing the unused embedded runtime materially shrinks the package. A release-variant rebuild after fixing PR #561's four instrumentation failures is required before claiming a production APK-size improvement.

This is a high-leverage cleanup candidate: keep the local neural model and offline voice runtime; remove the unused embedded Node/OmniRoute payload only after confirming no accepted consumer-subscription workflow depends on it. The current local-only PR is not merge-ready because its instrumentation tests fail and its removal of provider paths must be reconciled with the owner's explicit future ChatGPT/Claude subscription-collaboration boundary.


## 35. PR #542 is safer accounting, not yet a proven model-load fix

PR #542 is open, 49 commits ahead and 13 behind main, and changes 42 files across Android inference, model catalog, worker scripts, tests and duplicated plan assets. It should not be merged wholesale as a "memory fix":
- It adds a fail-closed ModelWorkingSetEstimate with direct, converted, auxiliary, file-backed and per-token KV-cache accounting. Raw GGUF cannot claim file-backed bytes; only OfflineModelLibrary's verified ASMBIN proof may do so. This is a meaningful improvement over the current main estimator.
- Its GgufToAsmbinConverter is deliberately narrow: pinned Qwen3 Q8_0 matrices plus F32 norm vectors, tied output head, little-endian; it rejects Q4_K_M, Qwen3.5 and unsupported layouts. The converter's Kotlin golden test constructs a synthetic 13-tensor fixture, not the complete real 0.6B GGUF. A separate llama.cpp/QEMU golden exists, but the exact final PR head's real-model golden was not verified in this audit.
- It changes the resident catalog from Qwen3 0.6B Q4_K_M (396,704,416 bytes, current phone model) to Qwen3 0.6B Q8_0 (639,446,688 bytes) with a Hugging Face repository/revision. That violates the later GitHub-only model acquisition boundary and requires a GitHub-hosted artifact with exact hash/header verification before adoption.
- It lowers resident context defaults to 512 and adds exact KV cache geometry (229,376 bytes/token). Tests show Q4 at 4,096 context needs 2,589 MB and is denied on a 2,371 MB host; Q8_0 at 512 context needs 2,772 MB and is denied on a 2,371 MB host. The actual phone preflight had only 2,222 MB host-available RAM. Thus the tested raw-model path still does not cold-load on the owner phone.
- The file-backed path is intentionally not credited until the ASMBIN artifact is generated, hashed and verified. No exact physical-device measurement demonstrates that the verified ASMBIN cold-loads the actual model while preserving the 1,536 MB Android reserve and 512 MB worker allowance.
- The branch also changes objective ledger/sync and liveness monitoring; these should be split from the native model layout to reduce review surface.

Use #542 as a design/test source for conservative accounting and native-layout verification, not as proof the phone can run Qwen3. The correct next experiment is a minimal rebased slice: preserve the current Q4 model source (or a GitHub-hosted Q8_0 artifact), implement a verified file-backed layout with exact bytes/digest/header, cold-load on the physical phone at safe battery/thermal state, and measure peak RSS, p95 token latency, throughput, battery and OOM behavior. Only then decide whether to replace the current ASM worker or integrate the b12971 JNI backend.


## 36. PR #566 b12971 JNI — compiled, but not a production backend

PR #566 is still a draft. Its exact-head build run #51572314543 succeeded, with six JVM shards, aggregate JVM evidence, debug APK, disposable emulator instrumentation and package verification all green. The emulator reported 137 instrumentation tests, 0 failures and 1 skip: Aarch64AsmWorkerLaunchInstrumentedTest was skipped on x86_64. Emulator/ADB startup emitted retries and console errors before recovery.

Source inspection shows:
- It adds llama.cpp b12971 through CMake FetchContent and compiles friday_llama_b12971 JNI.
- LlamaCppNative exposes only load(path, context, threads), generate(prompt,maxTokens,seed)->String, and unload(handle). It uses LLAMA_LOAD_MODE_MMAP and the GGUF chat template, but generation is one-shot, not token streaming; there is no cancellation API, no POINT embedding implementation and no streaming event adapter.
- The new LlamaCppNative class is not referenced by InferenceService. PR #566 does not change InferenceService, ModelManager or the production backend factory. The live phone still reports inference_backend_id=aarch64.asm.nano, and current main's InferenceService constructs NanoAwareAarch64AsmBackend.
- CMakeLists comments say old llama JNI sources are migration history and are not fetched/compiled/packaged, but the same file then FetchContent-fetches llama.cpp b12971 and adds friday_llama_b12971. The comments are contradictory.
- The same CMake file still requires the embedded Node runtime and builds friday_omniroute_runtime; the build job "Prepare embedded OmniRoute Android runtime" ran successfully. Thus #566 does not remove the 125 MiB OmniRoute asset or 90 MiB libnode payload.
- C++ compilation emits deprecated API warnings for llama_batch_init, llama_decode and llama_batch_free. No test actually loads the owner's Qwen3 model through LlamaCppNative or produces a neural response.

The green CI proves the JNI source compiles and the APK assembles. It does not prove a usable inference backend, physical-device model load, streaming/cancellation, memory accounting, or production reachability. Do not merge #566 as a model fix until it has an adapter preserving the existing StreamingModelBackend/PointEmbeddingModelBackend contract, is selected by InferenceService, and passes a real model generation test on the physical phone under measured memory/thermal limits.


## 37. Exact reason the Q8_0 memory-accounting no-merge gate remains

A direct comparison of current main GgufInspector.kt with PR #523 head e123e0fc confirms a concrete accounting regression:
- Current main defines EMBEDDING_EXTRA_ROWS = 64 and explicitly documents the pinned llm.asm loader's LD_EMB_EXTRA reservation: up to 64 rows beyond vocabulary are copied into a separate resident matrix allocation even though those bytes overlap following file data. Main counts those rows a second time in the working-set estimate.
- PR #523 removes EMBEDDING_EXTRA_ROWS and the entire extra-row accounting block. Its assembly patch modifies aarch64/loader.s for demand paging but does not modify the upstream model-init LD_EMB_EXTRA allocation. Its GgufToAsmbinConverter writes the embedding matrix using source.tokens.size rows and does not emit/pad the extra 64 rows.
- The new estimator therefore omits memory that the pinned worker still reserves. For the Qwen3 0.6B Q8_0 embedding width of 1,024, one Q8_0 row is 1,088 bytes; 64 rows are 69,632 bytes (68 KiB). The byte count is small, but it is a proven undercount and the converter/worker layout contract is also inconsistent until the padding behavior is resolved.
- PR #542 carries the same removal. Its stronger KV-cache and file-backed proof accounting does not fix this omitted LD_EMB_EXTRA allocation.

This exactly supports the owner's no-merge rule for #523. Do not merge #523 or treat #542 as a safe successor until one of these is implemented and proven: (a) restore and account the 64 extra rows in the native artifact and estimator, or (b) change the pinned worker/model-init contract so it no longer reserves them, then add a golden test proving tensor offsets, allocation sizes and model output remain correct. The test must assert the full memory total against the worker's actual allocation, not merely test the row converter in isolation.


## 38. GitHub-only model provisioning branch — good transport, unverified mirror provenance

The unassociated branch fix/github-only-model-provisioning (11 commits ahead, 287 behind main) contains a strong transport design:
- Only exact GitHub hosts are trusted: github.com, api.github.com, release-assets.githubusercontent.com and objects.githubusercontent.com.
- Model source URL is derived from pinned catalog fields; callers cannot supply arbitrary URLs.
- It validates the lightweight tag's exact commit SHA, release tag, immutable release asset ID, filename, uploaded state, exact byte count and GitHub-published SHA-256 digest.
- Redirects remain HTTPS and inside the GitHub host allowlist; redirect count is bounded.
- All requests are bound to the exact validated, unmetered Wi-Fi network; if Wi-Fi disappears, it fails rather than falling back to mobile data.
- Download bytes are capped to the expected size, exact byte count is required, the file is fsynced and caller retains responsibility for SHA verification and atomic promotion.

But it is not merge-ready:
- It pins a third-party mirror repository wuliao00/PriceLens, whose release describes itself as a mirror of upstream Unsloth Qwen3 weights, not a Qwen-maintained release. The source provenance and license chain were not independently verified.
- Its model asset is a different artifact from the currently installed Q4 file: 396,705,472 bytes / SHA ac2d9771..., versus the phone's verified 396,704,416-byte catalog model / SHA prefix b0638f08....
- The branch is 287 commits behind main and must not be merged wholesale.

Retain its transport/pinning implementation as a source reference. Rebase only the downloader and policy tests, then pin an owner-controlled or independently verified GitHub release asset with exact provenance, license, tag commit, asset ID, byte count, digest, GGUF metadata and chat-template fingerprint. Never commit the 400 MB model into Git history; use a GitHub Release asset. The existing phone model may remain installed, but all future downloads must respect the later GitHub-only boundary.


## 39. Current main CI failure — exact causes and candidate fix

The latest main build run in the Dec24 raw run inventory is #51285500300 for exact main SHA e82e437c. It failed after 836 seconds. JVM shards and aggregate JVM evidence passed, but:
- debug-apk failed at :mobile:app:checkDebugAarMetadata because Maven Central returned HTTP 429 while resolving com.github.Flyfish233:spake2-java:1.0.5. The retry loop repeated the same request; this is an external rate-limit failure, not proof the dependency coordinates are wrong.
- Disposable Android instrumentation failed at :mobile:app:mergeDebugJavaResource because four dependencies contribute META-INF/versions/9/OSGI-INF/MANIFEST.MF: jspecify 1.0.0 and three BouncyCastle 1.82 jars. Gradle requires a packaging exclusion/pickFirst for this JVM-only OSGi metadata.
- The signing gate failed and release workflow run #512880 was skipped as a consequence; no new signed candidate was produced from e82e437c.

PR #556's exact patch to mobile/app/build.gradle.kts adds:
resources.excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
and excludes the conflicting kotlin-stdlib-jdk7 bridge from two test dependencies. Its exact-head build run #51685192445 passed, so this is a credible candidate fix for the deterministic duplicate-resource failure. But PR #556 is draft and currently compares as 190 commits ahead / 8 behind main; its content diff is 30 files, and its history is not safe to merge wholesale. Extract the minimal packaging/dependency fix into a small rebased PR or rebase the full PR, then rerun exact-head build + instrumentation. Do not assume the successful older branch run proves the current main head.


## 40. Public raw device-evidence archives — removal candidate opened, checks red

PR #584 (security/remove-public-device-evidence-2026-12-25) removes exactly five binary files from the current main tree:
- Four ZIPs containing 239 raw screenshots, 74,676,569 bytes uncompressed according to their central directories.
- Friday_1_0_1463_Forensic_Report.zip, containing a report plus two screenshots and UI-hierarchy XML.

Only archive manifests and entry names were inspected, not screenshot pixels or extracted hierarchy content. The deletion is therefore a conservative exposure reduction, not a finding that specific secrets or personal data are present. The Git blobs remain in history; a coordinated history rewrite, fork/cache review and possible credential rotation require content inspection and owner-approved incident handling.

PR #584 is draft and unmerged. Its exact-head workflow run #51700640912 is red:
- JVM test shards, aggregate JVM evidence, source inventory and OmniRoute runtime preparation passed.
- debug-apk failed at :mobile:app:mergeDebugJavaResource.
- Disposable Android phone twin failed at the same task.
- The detailed conflict is not present in the filtered log excerpt captured; inspect the complete Gradle exception before calling the cause confirmed.
- Signing and APK publication checks were skipped.

This is the same task family as main run #51285500300 and the minimal exclusion proposed in PR #556, but the current PR #584 run confirms the repository still cannot build at this base. Do not claim PR #584 passes CI or merge it until the build blocker is diagnosed and the relevant check rerun. File removal itself does not require app compilation, but repository branch protection may.


## 41. Galaxy Tab control: security boundary is promising, but requested website workflow remains blocked

Deep review of PRs #563/#564/#568 and their exact production path confirms substantial work: owner-only wireless ADB PAKE pairing, TLS certificate pinning inside the handshake trust callback, Android Keystore-backed encrypted identity/pin storage, typed actions (no raw shell in Claude's contract), bounded sequential batches, tree-hash preconditions, postconditions, timeouts, password-field redaction/blocking, screenshot size bounds, and compact hierarchy projection. #563 and #568 have historical green CI runs (runs #51602811675 and #51677529776); these are CI evidence only, not current-head or physical Tab A7 evidence. #564's run #51520331187 also passed its disposable checks.

The critical scope mismatch is explicit in PR #563's own body and enforced by RemoteAdbBatchExecutor: browser operations are restricted to Chrome on aistudio.google.com. PR #563 further states no AI Studio prompt submission automation is enabled. Thus the current tablet candidate cannot yet execute a general website workflow or even complete an AI Studio prompt-to-output workflow. It provides a constrained device-control foundation, not the requested finished workflow. No physical pairing, certificate-mismatch handshake test, actual Claude call, or real end-to-end website workflow is verified.

Branch topology is stacked and should not be merged as if each PR were independent:
- #563 (remote ADB transport) is based on feature branch feat/business-site-artifacts-20261223.
- #564 (policy layer) is based on the same feature branch.
- #568 is based on #563 and integrates #564's policy layer; it is the candidate integrated runtime.
- The common base commit is 27230e6e, not current main. It includes an earlier website-artifact fixture commit. Rebase/merge ordering must preserve the dependency chain and avoid importing #556's 190-commit-ahead branch history wholesale.

The next engineering slice is not more abstraction: define the actual target website workflow, permit a narrowly allowlisted HTTPS origin set and required browser interactions, keep owner-controlled pairing/grants and typed safe actions, then add end-to-end workflow-specific success assertions and physically verify on the Tab A7. Until that is done, report the tablet feature as source/CI-only and workflow-incomplete.


## 42. b12971 native runtime is compiled but not the production inference backend

Rechecked current main and PR #566 exact head ee037ea6. The production InferenceService.kt is byte-identical on main and #566 (blob SHA 69269d8f...), and still declares/constructs NanoAwareAarch64AsmBackend around the existing AArch64 worker. ProcessIsolatedModelBackend remains the UI-process IPC proxy to that service. PR #566 adds CMake FetchContent pin b12971, llama_b12971_jni.cpp, the LlamaCppNative JNI declaration, mmap admission policy and tests, but it does not change InferenceService.kt, ProcessIsolatedModelBackend.kt or FridayEngine.kt and adds no production backend wrapper that calls LlamaCppNative. The new JNI declaration is therefore not reachable from the shipped inference construction path at this head.

This confirms the previously identified integration gap: successful CI proves the new native library compiles and tests pass, not that Friday actually uses b12971 for inference. The next required implementation is a production NativeLlamaModelBackend in the isolated :inference process, wiring it into InferenceService with lifecycle-safe model handles, streaming events, structured errors, cancellation, POINT embeddings and mmap-aware NAE admission. Preserve the current AArch64 worker as a verified fallback until parity and physical-phone acceptance pass. PR #566 remains draft and must not be called a completed model migration.

The #566 Gradle packaging patch also uses a broad META-INF/versions/**/OSGI-INF/MANIFEST.MF exclusion; this would cover the current duplicate resource failure, while PR #585 isolates the exact version-9 path. Reconcile these changes rather than stacking duplicate packaging policy.


## 43. NOCA evidence assessor remains a source prototype, not an active acceptance gate

PR #567 adds TaskOutcomeAssessor, a verifier interface and tests, but its own new architecture document explicitly marks it source-level prototype only: production reachability, capability opt-in and trusted verifier registration are not demonstrated. The diff adds TaskExecutor.verifyTaskEvidence as a mutable callback but does not add an app-side registration path for the trusted verifier set. Its tests inject a verifier directly, which validates the assessor contract but not that the real production capability path invokes it. The task runtime therefore cannot yet be described as independently evidence-verified in shipped Friday. Required next step: register trusted verifiers from production-owned capability adapters, make evidence references resolve to immutable local artifacts or trusted observations, and add an end-to-end test through the real task dispatch entry point proving missing/stale/forged evidence fails closed.


## 44. Fresh physical-phone evidence overturns several CI-only assumptions

A live, privacy-minimised inspection was obtained from the enrolled phone at 2026-12-25 (app 1.0.1590, versionCode 2590, Android API 34, source revision 1945e651b43ad4313b62819d86d6bab6286af1b9). The device was connected and snapshot-fresh. The snapshot source revision is not the inspected main SHA e82e437c; source/release provenance must be reconciled before attributing this device state to main.

### Model / brain
- Production backend reports aarch64.asm.nano, not b12971 JNI. This matches the source reachability finding above.
- Only provider available/active is HEURISTIC fallback; no resident or reasoning model is loaded; no active generation or point embeddings.
- One catalog Qwen3 0.6B file is checksum-verified in the pinned catalog (396,704,416 bytes, SHA prefix b0638f08417a). Two imported model files are present/size-matched but explicitly not checksum-verified in the runtime status.
- Qwen3 0.6B preflight is blocked: estimated resident 428 MiB, 512 MiB worker allowance and 1,536 MiB Android reserve; required 2,507 MiB versus 2,242 MiB system available. Qwen3.5-2B preflight is blocked: estimated resident 1,447 MiB, same worker/Android reserves; required 3,526 MiB versus 2,239 MiB system available.
- The phone reports 7,397 MiB total RAM, 2,170 MiB system available, but only 123 MiB effective model-admission headroom after Nano/learned reserves. No OOM kill in the last 15 minutes. This means the shipped Friday is currently operating on a heuristic, not its neural model. The correct fix is a measured admission/working-set improvement or smaller compatible model, never deleting the protected Android reserve by assumption.

### Voice
- Voice host/state READY and ping latency 6 ms; this is service readiness, not voice quality.
- Voice events: 115 total; 26 recognizer-created/session-started, 28 cancelled, 8 empty recognition, 5 final transcripts, 4 accepted turns, 7 TTS started/completed, 4 replies delivered.
- 13 STT failures; latest code PLATFORM_RECOGNIZER_ERROR. Speech recognition locale checks for en-US and ar-EG are still CHECK_PENDING. No Egyptian Arabic device-quality acceptance is proven.

### Builder / objectives
- Builder status: BLOCKED / WAITING_FOR_CLOUD_RESOURCE; no registered cloud resources, no local execution authorized, no local investigation/source synthesis. Worker scheduled is only a WorkManager schedule, not active work.
- Objective ledger has 7 objectives, 9 phases and 69 tasks. Objectives A–E are UNASSESSED; F and G are REASSESSMENT_REQUIRED. Phases 0–8 are REASSESSMENT_REQUIRED with zero evidence refs. Six objective parent assessments remain queued, no bounded child tasks exist. Earlier B/C/D/E decomposition attempts exhausted six retries under free Builder rate limits and now require owner action. Task history is stale because canonical plan changed.
- The ledger exists on-device and is integrity-verified, but this is not a GitHub-versioned objective ledger. The on-device source revision and plan SHA must be reconciled with the repository before treating its state as current.
- Packaged capability manifest explicitly says ChatGPT MCP task-proposal ingress and owner-gated external task intake are false/retired; cloud reasoning provider is not configured. Do not claim a ChatGPT-to-Friday task handoff is active.

### Failures / process exits
- `diagnostics.failures` returned one classified model-load RESOURCE_EXHAUSTION event, retryable, with retry action.
- Process-exit ledger returned five NATIVE_CRASH exits: one voice process and four OmniRoute process exits. This does not establish current crash loops, but it is a concrete historical native-crash surface needing stack-trace correlation.
- Shizuku, network, microphone permission, speech recognition and voice runtime reported ready in the snapshot; no claims about internet reachability or voice quality follow from those states.

This live evidence is more authoritative than green CI for actual user experience. It makes the first practical bottleneck clear: a neural model is not active because resource admission blocks every available candidate; Builder is simultaneously unable to decompose work because no permitted resource exists.


## 45. Physical phone is nine commits behind current main

The live phone reports source revision 1945e651b43ad4313b62819d86d6bab6286af1b9 (PR #548's merged commit). Comparing that exact revision to inspected main e82e437c7867b479433be587840aa7b950c5c8cd shows main is nine commits ahead and the phone revision is not behind main. Those nine main commits include the human-world/machine-world definition and delivery-plan updates, plus remote ADB implementation/security changes and related documentation. Therefore the physical phone does not yet contain those nine changes, including the newer remote tablet code path. App version 1.0.1590 / code 2590 is not proof that it runs the current main source. This is an update/provenance gap, not evidence of a broken installation. A new signed build and actual install/health verification are required before physical acceptance of the latest work.


## 46. Installed app and published release provenance are not aligned

The phone reports app 1.0.1590 / versionCode 2590 on source revision 1945e651 (PR #548). That source is nine commits behind current main e82e437c. The latest published GitHub release remains 1.0.1178 from 2026-12-07 with a 54.9 MB APK and metadata/checksum assets. Therefore the installed phone build is newer by version label than the latest published release but does not contain the latest main source. This strongly suggests a separate candidate/installation path; do not infer release provenance from versionName alone. The signed-release pipeline and on-device updater must surface exact source SHA, signing identity, artifact digest and install status together. A build should not be called delivered until the APK source revision is matched and the physical install is verified.


## 47. Mainline build has a second deterministic dependency-graph failure

The full PR #584 log confirms a second, separate instrumentation failure after APK merge: debugAndroidTestRuntimeClasspath cannot resolve kotlin-stdlib-jdk7 because MockWebServer 4.12.0 brings 1.8.21 while AndroidX Test's Kotlin 2.4.10 runtime strictly constrains 1.8.0 under Gradle consistent resolution. PR #556's patch excludes the obsolete jdk7 bridge from androidTest MockWebServer and okhttp-tls. PR #585 now carries the same narrow test-only exclusions alongside the exact OSGi metadata packaging exclusion. The updated PR #585 head is b063233950568bc6b6089d25befe1584568faff9; fresh run #51727944042 has started. The prior run #51727261125 was superseded and must not be used to certify this new head. The earlier Maven Central HTTP 429 for spake2-java remains a transient external-resolution risk and is not changed by this patch.


## 48. Dependency provenance and license inventory are incomplete

Main currently has only one tracked third_party license text (llm.asm-LICENSE.txt). The local sherpa-onnx Android AAR is a 56,655,608-byte binary under local-repo/com/k2fsa/.../1.13.2, with no accompanying POM, source archive, checksum manifest or license notice in that local repository tree. Main's recursive tree contains no Gradle dependency lockfiles, Gradle verification-metadata.xml, Maven dependency manifest or consolidated third-party notices. Android direct dependency versions are mostly pinned in build.gradle.kts; Node dependencies have package-lock.json. Settings include Google Maven, a Google-hosted Maven Central mirror, Maven Central and JitPack. PR #563 introduces a vendored Kadb module and a LICENSE file, but that code is not merged into main. This does not prove a license violation; it means reproducible provenance, transitive dependency integrity and license obligations are not fully evidenced. Before broad release, generate a complete resolved dependency/SBOM inventory for debug and release variants, verify all licenses including the local sherpa AAR and vendored Kadb, pin native FetchContent to an immutable commit SHA, and enable Gradle dependency verification/locking.


## 49. b12971 mmap alone will still not make the phone's Qwen3 0.6B load fit

Using the PR #566 mmap admission formula against the live phone's verified catalog model: GGUF file 396,704,416 bytes ≈379 MiB, auxiliary ≈6 MiB, minimum 512-token scratch ceil(512×0.06)=31 MiB, native runtime allowance 512 MiB, Android reserve at least 1,536 MiB. Conservative required total ≈2,464 MiB before any additional learned/HostStudy reserve. The model status reports only 2,242 MiB host available for admission, so it remains short by at least ~222 MiB even with mmap and minimum context. This means b12971's elimination of the second conversion arena is useful but not sufficient by itself on this phone snapshot. Do not merge the migration as a guaranteed fix for activation; the implementation must add an evidence-backed smaller/alternative model, a safe reduction in actual runtime overhead, or measured recovery of at least the missing headroom while preserving the protected Android reserve. The 2B model is substantially further out of budget.


## 50. Binary/repository footprint and provenance hotspots

Main's largest tracked blobs include: sherpa-onnx Android AAR 56.66 MB; ONNX Runtime ARM64 shared library 25.83 MB; Arabic_Language_Textbook_clean.pdf 21.42 MB; four raw screenshot ZIPs 74.68 MB compressed in total; Sherpa JNI/C API libraries another ~8.6 MB. The repository API reports ~237.9 MB. PR #584 removes the screenshot ZIPs from the current tree but does not purge their historical Git objects. The PDF and large model/runtime binaries need explicit provenance/license and usage review; no claim is made that they are unlicensed. Determine whether binary artifacts should be fetched from pinned GitHub Release assets or reproducible CI outputs rather than tracked directly in source history. Audit for duplicate/unreferenced native libraries and ensure the release APK includes only the ABI/runtime files required by the shipped device targets.


## 51. Current Live Control deployment violates the strict no-cloud constraint and consumes trial credits

The main service README and production code show that Live Control v2 requires Railway hosting plus Supabase Auth (`SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`) to authenticate ChatGPT/Claude MCP requests. The actual Railway account has one production project/service (friday-live-control-v2), online with one replica and a 500 MB persistent /data volume. The active deployment is SUCCESS from main commit e82e437c. Supabase project friday-auth is ACTIVE_HEALTHY. This confirms the phone's remote-control path depends on two hosted vendors; it is not on-device-only.

Railway billing inspection for the current trial period reports list-price resource usage $0.48, current bill $0.00, projected bill $0.00, trial plan, no paid plan/invoices, and $4.49 remaining credits. The $0 bill is because the workspace is within trial/free allowance/credits, not proof of a permanently zero-cost architecture. The service therefore currently works under trial credits, but it is not guaranteed to remain free. This conflicts with the strict project rule prohibiting vendor cloud APIs/accounts. Do not silently spend or disable the service: removing it breaks remote ChatGPT/Claude-to-phone control. The architectural decision is binary: explicitly accept a bounded free-tier/trial relay as an exception, or move the relay/auth to owner-controlled self-hosted infrastructure (which requires an always-on reachable host); without either, off-device remote control cannot function across NAT. The Android app and its local identity/memory/model must remain fully functional offline.

Railway service environment still contains legacy variable names CONTROL_PLANE_API_KEY and CONTROL_PLANE_TUNNEL_ID even though the service README says they are retired and server source has no references; confirm they are unused, then remove stale secrets/variables through a reviewed service change. No values were read or exposed.


## 52. Updater status can lag the installed package identity

PR #558 adds a small status projection that compares a persisted "up to date (version code X)" message with Android PackageManager's current installed version code, and adds BuildConfig.SOURCE_REVISION to the reported identity. This addresses stale status display, but the candidate is unmerged. The production update client already verifies release metadata, APK SHA-256, package/version identity and signing certificate before staging; it deliberately does not equate staged download with installation. Remaining acceptance still requires exact installed version/source revision/signing certificate to be correlated after PackageInstaller completion and the post-update health check. The physical phone's current app version/source mismatch demonstrates why this provenance must be part of the delivered status, not inferred from versionName.


## 53. Live Control state corruption can silently erase enrollment in memory

In services/friday-live-control-v2/src/server.js, loadState() wraps file read, JSON parse and shape validation in one broad catch and returns `{ devices: {}, pairing: null, consumedPairingCodes: [] }` for every failure. This conflates a genuinely absent first-run state file with malformed JSON, permission/I/O errors and other corruption. If the persisted /data/state.json becomes unreadable or damaged, the service can start with an empty in-memory identity/pairing state rather than fail closed and preserve the damaged bytes for recovery. That contradicts the README's instruction never to reset pairing as a connection-repair shortcut. persistState() uses a temp file plus rename but does not fsync the file/directory, so power-loss durability is not fully demonstrated. Add tests: missing file initializes empty; malformed existing file preserves bytes and refuses startup or enters explicit recovery; permission/I/O errors never reset; atomic write survives injected failures. This is a high-priority continuity/security fix because it can disconnect the enrolled phone and destroy server-side trust state.


## 54. CI's whole-repository audit artifacts examined — useful navigation, not proof of defects or coverage

On PR #585's current build run #51727944042, the whole-repository source audit completed successfully and its artifacts were downloaded and inspected. It inventoried 1,242 tracked code/config files and 225,905 lines; 646 production Kotlin files passed through the VISION Section 13 text audit, 43 Python files were syntax-compiled, and 8 shell scripts syntax-checked. The heuristic scanner reported 346 deviations (238 named-wire, 63 flat-threshold, 32 fixed-classification, 13 meaning-arbiter) and 629 observations (314 closed-type, 314 flat-threshold, 1 ownership-naming), with zero model calls and no patch. These are heuristic flags, not 346 confirmed defects: the tool explicitly cannot resolve call graphs/reachability and several flagged patterns (e.g. enums, constructor injection) may be legitimate contracts. It is not a semantic architecture audit.

The companion whole-app code-trace artifact covered 1,277 files / 244,248 lines / 10,278 symbols / 23,670 lexical call edges, with 11,944 ambiguous call sites. It found zero failure stack-frame occurrences because no failure log was supplied; that is not evidence of zero failures. The trace is a navigation aid only, not execution proof. CI warns that source-test mapping is not execution coverage and JaCoCo line/branch reports must be inspected separately. This is materially better source inventory coverage, but still does not replace per-component production-entry-point and test-assertion review.


## 55. CI source-to-test candidate map leaves 152 production Kotlin files unmapped

The downloaded source-test-map.tsv covers all 646 production Kotlin files with heuristic matches: 232 by filename, 262 by symbol reference, and 152 marked unmapped (23.5%). The unmapped list includes high-impact files such as ObjectiveExecutionWorker.kt, RemoteAndroidDeviceClient.kt, Aarch64AsmModelBackend.kt, UniversalGgufImporter.kt, FridayEngineeringInventoryStore.kt, and several HumanCore pipeline/state files. This is not proof that these files have no tests: the map is explicitly a candidate mapping and may miss indirect/integration coverage. But it identifies a concrete priority list for test inventory. The build itself warns that source-test mapping is not execution coverage; JaCoCo line/branch reports were not available in this artifact. We need inspect each unmapped file's actual assertions and reachability rather than equate file-name matches with coverage.


## 56. Fail-closed state recovery is now under PR #586, not deployed

PR #586 (fix/live-control-preserve-corrupt-state-2026-12-25) implements the first repair slice with test-first history. The loader now distinguishes first-run ENOENT from all other read errors, rejects malformed JSON and invalid top-level shapes, and refuses startup instead of returning an empty enrolled-device state. A durable `state.json.initialized` marker is created on first-run or migrated from a valid existing state; both marker file and parent directory are fsynced. A missing state file with an existing marker fails closed. Production first-run bootstrap defaults off and requires the explicit one-time FRIDAY_ALLOW_EMPTY_STATE_ON_FIRST_RUN=true flag; development/test can opt in via NODE_ENV. The existing MCP integration child test was updated to set NODE_ENV=test, matching its comment. Exact-head Node CI run #51730499498 is queued at the latest snapshot. No Railway deployment, restart, state-volume access or pairing reset has occurred. The atomic state-file persistence path itself still lacks fsync/fault-injection verification and remains a follow-up.


## 57. Current debug APK is 284.6 MB, with large bundled runtime and dual-ABI payload

Downloaded and inspected the debug APK artifact from PR #585 run #51727944042 (artifact 17827091338). The universal debug APK is 284,634,948 bytes (271.4 MiB); its artifact ZIP is 273,421,200 bytes. Largest APK entries include `assets/omniroute-runtime.zip` 124.93 MiB, `lib/arm64-v8a/libnode.so` 90.43 MiB, `lib/x86_64/libnode.so` 92.48 MiB, `lib/arm64-v8a/libonnxruntime.so` 24.63 MiB, `lib/x86_64/libonnxruntime.so` 29.87 MiB, and 16.95 MiB `classes.dex` plus multiple secondary dex files. The embedded runtime ZIP contains 13,135 entries, including a Next.js server build, Playwright Core, TypeScript, Monaco bundles, sql.js, tiktoken data and other Node modules. The universal APK carries both arm64 and x86_64 libraries, although the verified physical target is ARM64.

This is a debug artifact, not the signed release APK; release size/splits remain unverified. Still, the size exposes a major delivery and storage cost. The best reduction is to split the optional OmniRoute/website runtime from the core Friday install, package only the production runtime closure, exclude dev/test assets and unused architectures, and load the optional feature only after explicit owner enablement. Do not strip runtime components blindly: first trace which server modules and native libraries are actually invoked by the tablet workflow and test offline behavior.


## 58. PR #586 fail-closed state loader passes Node service CI

Latest PR #586 exact-head workflow run #51730794997 completed successfully. `npm run check` passed all configured JavaScript syntax checks; `npm test` executed 76 tests with 76 passed, 0 failed and 0 skipped. This includes the MCP Streamable HTTP integration runner under isolated test state, explicit first-run marker creation, deletion-after-initialization fail-closed behavior, malformed JSON/state/marker, EACCES, marker write failure and marker fsync failure. This verifies the loader/test slice in CI only. It is not deployed to Railway and does not prove the production volume's current state or full persistState power-loss durability.


The same debug artifact's `aapt dump badging` output reports package `ai.friday.assistant`, versionCode `1`, versionName `1.0.0-seed`, min SDK 26, target SDK 36, launcher activity MainActivity, and native ABIs arm64-v8a plus x86_64. It cannot update the installed phone app (versionCode 2590) and is signed as a debug build. It is a CI debug artifact only, not a candidate to install over the existing release.


## 59. Disposable Android emulator job has completed successfully; one ARM64-only path is still unverified on emulator

PR #585 run #51727944042 is completed with overall success. The debug APK job and Android Lint passed. The disposable x86_64 Android 15 emulator job completed successfully; Gradle reports `OK (137 tests)`. JUnit HTML/textproto evidence shows 136 passed, 0 failed and 1 ignored. The ignored test is exactly `Aarch64AsmWorkerLaunchInstrumentedTest.packagedWorkerSelectionExecutesInsideFridayAppSandbox`; its explicit assumption requires `Build.SUPPORTED_ABIS.firstOrNull() == arm64-v8a`, false on the x86_64 emulator. The companion package test passed and verifies both ARM64 worker ELF headers in the APK. This is an expected architecture gate, not a hidden test failure. Emulator logs also contain an intentional `VOICE_SUBSTRATE_DEMO_CRASH` from the voice isolation/recovery test, followed by service restart; it is not an unexpected crash. Initial ADB `device offline` and emulator console startup warnings were transient; the test suite subsequently completed. Emulator instrumentation is CI-only and does not replace physical Galaxy Tab A7 acceptance.

The current build workflow sets `FRIDAY_SKIP_WORKER_RUNTIME_TESTS=true` in `scripts/build_friday_asm_worker.sh`, leaving QEMU runtime/POINT protocol checks disabled even though the script implements them. PR #587 restores those checks by installing `qemu-user` and `python3-venv` while retaining the narrow Microsoft apt-feed workaround. It is draft and its CI is queued; do not claim QEMU verification until the exact-head workflow passes.


## 60. PR #586 full Android build exposed a dependency-on-PR-#585 issue; exact prerequisite copied and rerun

The Node-only service workflow for PR #586 passed 76/76 tests, but the repository-wide Android workflow run #51730794998 failed before the state-loader code could be integrated. Both Android jobs failed at `:mobile:app:mergeDebugJavaResource` due to the same duplicate OSGi manifest and strict Kotlin `kotlin-stdlib-jdk7` conflict already diagnosed in PR #585. This was not a state-store regression. The state-recovery branch originally did not contain PR #585's Gradle fix. To get meaningful full Android verification without merging anything, the exact `mobile/app/build.gradle.kts` contents from PR #585 were copied onto PR #586 branch in commit `bd1048af3216f88164e53097e5d14d8ab74b37d1`; a new exact-head full workflow run #51735128720 is queued. This duplicates one small prerequisite temporarily. Once PR #585 is merged, the duplicate will be identical to main and will disappear from PR #586's effective diff. No merge/deploy has occurred.


## 61. PR #587 first QEMU-enabled build failed before QEMU; packaging prerequisite copied and rerun queued

PR #587's first exact-head workflow #51734866391 failed in both Android build jobs at `:mobile:app:mergeDebugJavaResource`, before the worker QEMU script ran. The duplicate OSGi resource exclusion from PR #585 was missing because #587 branched directly from main. The QEMU installation/test logic was not reached; therefore this run says nothing about QEMU runtime correctness. I copied the exact reviewed `mobile/app/build.gradle.kts` from PR #585 onto #587 in commit `a945d85ce7876fc88a8cb9aea3fd5fd295e7ca81`. New exact-head workflow #51738704709 is queued. This avoids prematurely merging PR #585 or introducing unrelated branch history.

PR #586 full Android run #51735128720 has improved: debug APK job, source audit, runtime preparation, all six JVM shards and aggregation are now successful. The disposable Android emulator instrumentation job remains in progress. Node-only service CI #51735128724 passed. No production deployment occurred.


A regression test was added to PR #587's `tools/friday-builder/test_build_workflow_contract.py` to prevent recurrence: it asserts that the AArch64 CI step installs `qemu-user` and `python3-venv`, checks `qemu-aarch64`, invokes the worker build script, and does not set `FRIDAY_SKIP_WORKER_RUNTIME_TESTS=true`. The new test is on exact head `8d5e9aa0a4c1340fbebf388da6fbd38d4dc92f5b`; its workflow has not yet reported a completed result. The previous full run #51738704709 was running at the time of this update.


After adding the regression test, GitHub cancelled superseded PR #587 run #51738704709 (expected latest-ref cancellation) and started exact-head run #51739016892 for commit `8d5e9aa0a4c1340fbebf388da6fbd38d4dc92f5b`. Its preparation, source audit and JVM shards were running; the debug/QEMU job had not started at the time of this observation. This new run, not the cancelled predecessor, is the authoritative validation attempt.


## 62. Correction: QEMU runtime tests were already enabled in the Android emulator job

A subsequent full inspection of both repeated `Build the pinned ARMv8.0 AArch64 offline inference worker` steps in `.github/workflows/build.yml` corrected finding 61's initial interpretation. The first occurrence belongs to `debug-apk` and sets `FRIDAY_SKIP_WORKER_RUNTIME_TESTS=true` intentionally to avoid paying for the QEMU suite twice. The second occurrence belongs to `android-emulator`, installs `qemu-user` and `python3-venv`, and invokes `scripts/build_friday_asm_worker.sh` without the skip flag. Therefore main did not lack QEMU runtime coverage; the emulator job already executes it. PR #586 full run #51735128720 proves this: logs include both Qwen3.5 GGUF reference forward-pass fixtures, forced Q4 interleaved kernel, and `worker_test: all groups passed` for both portable and optimized binaries. The x86_64 Android emulator then completed 137 instrumentation tests with 136 passed, 0 failed and 1 ARM64-only test intentionally ignored. The new PR #587 would have removed the skip only from the debug-apk occurrence, duplicating QEMU work and increasing CI cost without improving coverage. PR #587 is closed unmerged; its Gradle copy and test remain isolated on the closed branch. This is a corrected false-positive audit finding, not a production defect.

PR #586 full workflow #51735128720 is completed successfully across all required jobs: embedded runtime prep, all six JVM shards, aggregate test evidence, full source/Kotlin audit, debug APK, Android Lint, and disposable Android emulator. Separate Node run #51735128724 passed 76/76 tests. No Railway deployment or physical Galaxy Tab A7 validation has been performed.


## 63. Live Control state writes now have an explicit durable atomic path (verification pending)

The earlier PR #586 scope hardened startup/load behavior but left `persistState()` as write-to-fixed-`.tmp` then rename, without fsync of the temp file or parent directory. This left a power-loss durability gap even though rename was atomic. I extended `services/friday-live-control-v2/src/state-store.js` with `persistStateFile()`: unique `randomUUID()` temp name, exclusive `wx` creation at mode 0600, write JSON, fsync temp file, close, atomic rename, then fsync parent directory before success. Failed pre-rename writes clean up the temp file; post-rename directory fsync failure is surfaced as durability-uncertain. `server.js` now routes serialized `persistState()` writes through this helper. Added regression tests for exact fsync/rename ordering, temp cleanup on file-fsync failure, reporting directory-fsync failure after rename, and real filesystem output/no leftover temp. README documents this contract. These changes are on PR #586 branch head `16d28b5c1fb586cb5d8341679066eee6fce3b246`; latest Node CI run #51739596220 is queued, so this extension is not yet verified. Earlier #586 full Android/Node results apply only to the earlier head before this persistence extension.


Latest PR #586 head `16d28b5c1fb586cb5d8341679066eee6fce3b246` Node workflow #51739596220 completed successfully after adding durable atomic writes: syntax checks passed and `npm test` ran 80 tests, 80 passed, 0 failed, 0 skipped. The full Android workflow #51739596207 is queued for this exact head. The earlier full Android run #51735128720 passed before the state writer extension and must not be conflated with latest-head verification.


## 64. Fresh physical-phone evidence: Builder is hard-blocked and no neural model is loaded

Live Control read-only inspection on 25 Dec 2026 returned the enrolled physical phone connected, fresh, not revoked, app version 1.0.1590 / versionCode 2590, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9` (9 commits behind main; comparison is ahead=9, behind=0). No phone state was modified.

- Builder status: `planning_ready=false`, `planning_mode=WAITING_FOR_CLOUD_RESOURCE`, zero registered Builder cloud resources, no local Builder execution, no local source synthesis, worker inactive, execution `BLOCKED`, blocker `no_cloud_builder_resource_available`. ChatGPT background consent/plan are both false. This is the direct, live reason autonomous decomposition/execution cannot proceed; CI green does not fix it.
- Objective ledger: 7 objectives and 9 phases; A–E mostly UNASSESSED/BLOCKED, F/G REASSESSMENT_REQUIRED, phase evidence refs zero. B/C/D/E had six decomposition attempts exhausted with the recorded error “Free Builder resources are rate-limited; the durable task will resume after cooldown.” Six parent tasks remain queued, zero child tasks. The plan/ledger state is not proof of work execution.
- Model status: only `HEURISTIC` provider active (explicitly deterministic fallback, not neural generation); resident/reasoning/voice/vision model handles all unloaded. The inference service is ready but has no active model. One resource-exhaustion model-load failure is recorded. Three GGUF files are present (one catalog model and two imported), but both imported Qwen3.5-2B and catalog Qwen3-0.6B are denied by NAE. The 0.6B profile is 428 MB resident; with 512 MB worker allowance, 1,536 MB Android reserve and minimum-context overhead, it needs 2,507 MB while measured host availability was about 2,326 MB. The 2B model needs 3,526 MB. No safe bypass is justified: the reserve was deliberately raised after earlier system-app kills. The device has 7,397 MB total RAM, ~2,345 MB Android available RAM and 432 MB low-memory threshold; NAE effective headroom after reserves was ~263 MB.
- Resource telemetry is incomplete: Shizuku memory telemetry unavailable; CPU `/proc/stat` sampling classified `proc_stat_unreadable_or_malformed`, so CPU load is not measured. No PSI/pressure sample is available. This is a real observability gap, not evidence of low CPU use.
- Voice: voice host/state are READY and ping latency 6 ms, but 13 STT failures are recorded with last code `PLATFORM_RECOGNIZER_ERROR`; English recognizer support check is pending, and Arabic/English quality has not been physically certified. Voice stage history contains recognizer creation/session starts, empty recognition results, accepted turns, TTS and delivery; counts alone do not establish quality.
- Process exits: 5 recorded native crashes (one `:voice`, four `:omniroute`, spanning 25 Nov and 13–14 Dec); the current privacy-bounded interface provides process-exit classifications but no tombstone stack traces. A separate recent model-load failure is classified RESOURCE_EXHAUSTION. Do not claim these older native exits are current crashes without stack traces and timestamp correlation.
- The app update channel reports phone up to date at versionCode 2590, no staged/pending candidate and no failed update artifacts.

This changes the leverage ranking: the largest current product blocker is not another model backend compile; it is Builder resource availability and safe model admission on the physical host. A smaller compatible model or measured runtime-footprint reduction is needed before neural inference can be truthfully claimed on this phone. Do not lower the Android reserve or bypass NAE without measured peak memory, system stability evidence and regression tests.


## 65. Latest-head Android CI exposed a Maven Central 429; repository routing corrected with a contract test

PR #586 latest-head full Android run #51739596207 encountered a real infrastructure failure in JVM shard 3 while resolving `com.github.Flyfish233:spake2-java:1.0.5`, a transitive dependency of `com.flyfishxu:kadb-android-debug:1.3.0`. Maven Central returned HTTP 429 Too Many Requests. This is a GitHub-hosted/JitPack artifact, not a Maven Central coordinate; the broad repository list caused Gradle to probe the wrong repository and treat the Central 429 as a resolution failure. I added a build-contract regression test requiring this group to be excluded from the Google Maven Central mirror and Maven Central and included only in JitPack. `settings.gradle.kts` now applies exactly those content filters. Changes are on PR #586 head `ad3e621e029997b59db15e7bf0485703e59cf604`; exact-head build run #51740917245 and Node run #51740917228 are queued. This is a narrowly scoped repository routing fix; no dependency versions or runtime code changed.


The physical phone's embedded plan is also behind current main: comparing installed source revision `1945e651b43ad4313b62819d86d6bab6286af1b9` to main `e82e437c7867b479433be587840aa7b950c5c8cd` yields 9 commits ahead and 0 behind, and the changed-file list explicitly includes both `.ralph/FRIDAY_DELIVERY_PLAN.md` and `mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md`. The live objective ledger's phase tasks are `STALE_PLAN_CHANGED` and its objective ledger plan hash is `507df873...`; this is consistent with the app correctly refusing to treat old decompositions as current. The phone needs a new verified APK carrying the synchronized plan before its ledger can be reassessed against current objectives. No plan migration was forced remotely.


## 66. Correction: PR #542 current head now wires the native ASMBIN path into production bootstrap

Re-inspection of the live PR #542 branch `work/brain-demand-paged-dense-weights-rebased` found that its older PR description is stale. The current code has progressed beyond the earlier “not production-wired” state:
- `FridayEngine` enqueues `ResidentModelBootstrapWorker` after the composition root is ready.
- The worker verifies the installed Qwen3 Q8_0 source, invokes `OfflineModelLibrary.ensureNativeArtifact`, verifies the native SHA/length/marker, constructs the proof-backed memory profile, calls Nano admission, then requests the shared resident model through `ModelManager`.
- `NanoAwareAarch64AsmBackend` independently obtains/verifies the native artifact and selects its exact path; `Aarch64AsmModelBackend` passes that path to the isolated worker process.
- The pinned build script applies the native `.asmbin` patch; raw GGUF Q8_0 rows are not accepted by this mmap path.

Thus production-source reachability is present on the PR #542 branch. It is not present on main until merged, and it is not physical-phone proof. The earlier claim that the converter is not invoked by the real production entry point is superseded by this inspection.

Memory accounting still requires physical acceptance. The proof-backed path subtracts the exact mapped tensor range from anonymous resident-weight charge while retaining auxiliary weights, context/KV, the 512 MiB worker allowance and 1,536 MiB Android reserve. The mapped file pages remain real, reclaimable file-backed RAM and must be observed under sustained generation; they are not zero RAM. The phone currently has only the older Q4_K_M source model and no `.asmbin` candidate installed.

Added a new policy regression test on PR #542 head `a353753f82bc28964dbf464cc1d2c4d8858f58c0`: with a sparse exact-length pinned artifact proof, the 600 MiB native mapped range is separately classified, only 12 MiB auxiliary anonymous weight remains, required memory is 2,172 MiB and admission fits the observed 2,326 MiB host snapshot; the identical working set without proof receives no mapped credit and is denied at 2,772 MiB. This preserves the 1,536 MiB reserve. Full exact-head CI run #51741632645 is in progress.

PR #542 is still 13 commits behind current main and 49 commits ahead. It remains draft; reconcile/rebase and full diff review are required before merge. Physical ARM64 inference, mapped-page RSS/PSS/fault/pressure/latency, and OOM/ANR acceptance remain not examined.


## 67. Tablet automation stack has passing CI, but remains a stacked, unshipped partial capability

PR #568 exact head `a6394d762c694958ae3cceb153d85a34fb1ff71c` passed full workflow #51677529776: six JVM shards, aggregate evidence, source/Kotlin audit, embedded runtime prep, debug APK/package verification, Android Lint, and Android 15 x86_64 emulator instrumentation. The virtual-phone artifact's `test-results.log` reports `OK (146 tests)`; one test `Aarch64AsmWorkerLaunchInstrumentedTest.packagedWorkerSelectionExecutesInsideFridayAppSandbox` is ignored by the explicit primary-ABI ARM64 assumption. The companion test verifies both ARM64 worker ELF headers. Both portable and optimized QEMU worker suites passed. This is CI evidence, not physical tablet acceptance.

PR #568 includes typed secure ADB transport, PAKE pairing and TLS pinning boundary, bounded hierarchy parsing/redaction, semantic target policy, sequential action batches, postconditions/fresh observation, and compact Claude projection. Screenshot export is explicitly blocked, so the user's requested screenshot-to-Claude workflow is not complete. The actual tablet has not been paired, TLS reconnect/certificate mismatch has not been tested, and no real Claude website workflow has been exercised. The phone source revision `1945e651...` predates the remote-ADB implementation; current physical phone capabilities do not advertise tablet remote control.

The PR stack is not directly mainline-ready: PR #568 targets PR #563's branch; PR #563 itself targets `feat/business-site-artifacts-20261223` rather than main and is currently `mergeable_state=dirty`. PRs #577–#579 also target that business base branch. The PR #568 branch's comparison against current main spans 116 changed files and 8 commits behind, with a large inherited history. Do not retarget/merge this stack until its business base and conflicts are reconciled. Keep the existing draft stack; no physical tablet changes or merges were performed.


The new PR #542 positive/negative memory-credit regression passed on exact-head run #51741632645 in JVM shard 3: `verified native mapped weights are credited only with pinned proof and still retain OS reserve`. The test demonstrates 600 MiB mapped range excluded only with the pinned token, 12 MiB anonymous auxiliary weight, 2,172 MiB required vs 2,326 MiB available; the identical unverified profile is denied at 2,772 MiB. The 1,536 MiB Android reserve remains. Full workflow still in progress; this is one passing test, not whole-run completion or physical device proof.


## 61. PR #586 hardening found two additional state-integrity defects; Node regression suite passes

A second code review of `services/friday-live-control-v2/src/state-store.js` found two bugs not covered by the first 76-test run:

1. A syntactically valid object without a `devices` property was accepted and normalized to `{ devices: {} }`, which could still silently discard device enrollment. The loader now requires an own `devices` property whose value is a plain record. A regression test checks that the original file bytes remain unchanged on rejection.
2. First-run initialization wrote the `.initialized` marker but did not persist the empty `state.json`. A restart before the first pairing/enrollment write would then interpret its own marker as evidence of lost state and refuse startup. Bootstrap now atomically writes and fsyncs the empty state file first, then writes/fsyncs the marker and directory. The regression test checks both file contents and a second successful load.

Test-first commits were made on PR #586 branch: `f209b016afbf1043fc455910f4a54dfab84dcad1` (tests), `edb87c69f65c358cab2c3747edd542473c7582e6` (implementation), `db003fa965951d753b727da2426ef6887cbf8f4a` (restart assertion). Exact-head Node run #51746930583 passed: 81 tests, 81 passed, 0 failed, 0 skipped. Full Android run #51746930543 was queued at the audit snapshot and remains required for the latest head.

## 62. QEMU AArch64 worker runtime coverage already runs in the emulator job; PR #587 correctly closed

PR #587's premise was wrong. `FRIDAY_SKIP_WORKER_RUNTIME_TESTS=true` is only used in the separate debug-APK job to avoid duplicate expensive inference tests. The `android-emulator` job already installs `qemu-user` and `python3-venv` and invokes `scripts/build_friday_asm_worker.sh` without the skip flag. PR #586's successful full workflow run #51735128720 proves both portable and optimized worker suites executed under `qemu-aarch64`: each reports `worker_test: all groups passed`, with POINT fixtures and logit comparisons passing. PR #587 was closed without merge after this evidence was found. Its branch-only Gradle prerequisite/workflow-test edits are not in main. This is QEMU emulation evidence, not physical Galaxy Tab A7 proof. QEMU officially supports AArch64 user-mode emulation; it does not turn x86 CI into physical ARM hardware.


## 63. Tablet screenshot capture exists, but prior MCP bridge returned opaque Base64 text; native image blocks now added

Inspection of PR #568's actual production path found that the Android ADB adapter already supported `screenshot`: it captures `exec-out:screencap -p`, bounds raw/compressed bytes, decodes/resizes/recompresses to JPEG, and the batch executor checks approved Chrome/AI Studio context, rejects password fields, and requires the UI hierarchy hash to remain unchanged across capture. The Android command adapter emitted `screenshot_base64` inside the JSON receipt. However, `server.js` returned every successful command as one MCP text content block containing `JSON.stringify(result)`. Thus the model received opaque Base64 text rather than a native, renderable image block. This made the screenshot requirement functionally incomplete even though capture code existed.

Added `services/friday-live-control-v2/src/remote-tablet-mcp-content.js` and tests on PR #568 branch. The transform removes Base64 from the JSON text receipt and emits native MCP `{type:"image",data,mimeType:"image/jpeg"}` content after validating canonical Base64, JPEG MIME type, dimensions and the existing 20 KiB image cap. Server command results now use this transform. Exact-head service workflow #51747590220 passed: 76 tests, 76 passed, 0 failed, 0 skipped. This verifies the transform and validation in CI; actual Claude-client rendering and physical Tab A7 capture remain untested.

PR #568 remains stacked on `feat/galaxy-tab-remote-adb-20261223`, not main. Its base SHA ebd821e9... is six commits behind PR #563's current head 77ffa8f... by GitHub compare; PR #563 itself is based on `feat/business-site-artifacts-20261223` and currently reports mergeable=false/dirty. This is an integration-chain blocker. Do not merge #568 as if it were an independent main-based patch.


## 64. Tablet implementation is a three-PR dependency stack; PR #563 base is stale relative to its prerequisite

The integration chain is not three independent changes:

- PR #556 (`feat/business-site-artifacts-20261223`) is the base business/GitHub operator branch, open draft, 30 files / 3,724 additions / 179 deletions, mergeable clean against main at its recorded base.
- PR #563 (`feat/galaxy-tab-remote-adb-20261223`) is based on PR #556's branch. Its recorded base SHA `27230e6e...` is 26 commits behind the current PR #556 head `7e4e550f...`; GitHub currently reports PR #563 `mergeable=false`, `mergeable_state=dirty`, 153 commits / 84 files / 8,602 additions. Compare shows the current PR #556 head is 26 commits ahead of PR #563's recorded base, so the base snapshot is stale and should be reconciled before merging.
- PR #564 (separate secure remote-control boundary) is also based on PR #556's branch and has green CI, but remains draft.
- PR #568 (perception/action runtime) is based on PR #563's branch. Its recorded base SHA `ebd821e9...` is six commits behind current PR #563 head `77ffa8f2...`; PR #568 itself is green on its earlier exact head but must be rebased/reconciled after #563.

Correct integration order is #556 → #563 (and #564 where its changes are required) → #568. Do not merge #568 directly into main or treat its CI pass as integration proof. Owner approval and physical Galaxy Tab A7 acceptance remain required before any consequential merge/release.


## 65. Production Live Control is healthy, but its only persistent identity volume has no backups

Read-only Railway inspection of project `Friday Live Inspection`, production environment:

- `friday-live-control-v2` is live/online, 1/1 replicas running, zero recent failures, zero active warnings/criticals, and no pending staged changes.
- Service source is `mhw77655-hue/Friday` main, root `/services/friday-live-control-v2`, start `npm start`, health `/health`, public domain `friday-inspection-production.up.railway.app`.
- The only service volume is `friday-inspection-state`, 500 MB, mounted at `/data`. The separate `friday-omniroute-data` volume is unmounted.
- Latest successful deployment is from 2026-12-23, commit `1945e651b43ad4313b62819d86d6bab6286af1b9`; later main commits have not been deployed.
- Railway backup inventory for the state volume is empty: **zero backups and zero schedules**. The available connector cannot inspect `/data/state.json` bytes or its current shape.
- Service variable names still include `CONTROL_PLANE_API_KEY` and `CONTROL_PLANE_TUNNEL_ID` alongside the current v2 variables. Values were not read. Source inspection indicates v2 does not reference these retired names; removal is still a production configuration change and was not attempted.

This changes the deployment decision for PR #586: do not deploy until a recovery copy of the current `/data` state exists and has been verified, or an owner-reviewed alternate recovery procedure is in place. A healthy Railway replica is not a backup. Manual Railway volume backups are a Pro feature; no paid operation was attempted under the zero-budget constraint. PR #586 remains draft/unmerged/undeployed. No production state was touched.


## 66. Physical phone snapshot confirms Friday currently has no neural model loaded and is serving heuristic fallback

A fresh Live Control v2 phone snapshot was captured at `1798184233989` ms from the enrolled physical phone. The device reports app version `1.0.1590`, versionCode `2590`, Android API 34, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`, live connection/enrollment valid, and no pending updater candidate. The phone is up to date with main's deployed source revision `1945e651...`; current GitHub main has advanced to `e82e437...` but the app version/source remain at the deployed revision.

The snapshot and read-only `models.status` command show:

- `inference_runtime_state=SERVICE_READY`, backend `aarch64.asm.nano`, active model count 0, active generation count 0, active POINT embedding count 0.
- Active provider is `HEURISTIC`; `active_provider_is_heuristic_fallback=true`; only available provider is `HEURISTIC`; resident/reasoning/voice/vision model handles are all unloaded.
- Native inference library is present, but the production backend identity is the legacy AArch64 Nano backend. This does not prove b12971 is packaged or selected.
- Imported Qwen3.5-2B file is present and size-matched (1,270,808,032 bytes) but not checksum-verified. Its current preflight reports 1,447 MB resident estimate, 4,096 requested context tokens, 3,526 MB required including 512 MB worker allowance and 1,536 MB Android reserve, versus 2,228 MB system-available RAM: blocked.
- Catalog Qwen3-0.6B GGUF is present and verified by catalog path/size/hash prefix, but current preflight still blocks it: 428 MB resident estimate, 2,507 MB required, versus 2,225 MB system-available RAM. Effective admission headroom after adaptive reserves is 170 MB. CPU load is not measured because `/proc/stat` was unreadable/malformed; thermal level 0 was measured; battery 65%, not charging.
- `diagnostics.failures` reports one recent classified `ModelManager` model-load failure: `RESOURCE_EXHAUSTION`, recoverability `RETRYABLE`, recovery action `RETRY`.
- Process-exit diagnostics report five retained process exits, all classified `NATIVE_CRASH`: one `:voice` and four `:omniroute`; none is classified as a low-memory kill. The separate bounded diagnostics snapshot reports ten crash records overall; only five are present in process-exit summary. No raw stack traces were exposed by this snapshot.
- Voice host/state report READY, but speech-recognition locale checks are `CHECK_ERROR`; 13 STT failures are retained, last code `PLATFORM_RECOGNIZER_ERROR`. Only 4 turns are marked accepted and 4 replies delivered in the bounded lifecycle counts; this is not a measured voice-quality benchmark.
- Engineering command queue ledger integrity is VERIFIED, 2,125 completed entries, zero pending, zero quarantined, capacity 32.

This is physical-device evidence, not CI inference. It establishes the current failure mode: Friday is not running a neural model; the safe admission policy refuses both installed candidates under current RAM headroom. Do not lower the protected reserve to force a load. The b12971 migration must be evaluated with a measured working-set model, correct backend reachability, and physical load/turn/restart/OOM acceptance. No model was loaded or changed during this inspection.


## 67. Phone updater's “up to date” state is not equivalent to latest published release or current main

The physical phone reports versionName `1.0.1590`, versionCode `2590`, source revision `1945e651...`, and updater status `Friday is up to date (version code 2590)`. However, the latest published GitHub release is still `friday-v1.0.1178`, published 2026-12-07, target commit `fae62552...`, with a 54,902,194-byte signed `app-release.apk`. Current main is `e82e437c...`; it is newer than the phone's source revision and newer than the latest published release. Therefore the updater's “up to date” status appears to mean no newer candidate is staged in its current update channel, not that the phone is on the latest main or latest published release. This is a delivery/provenance gap. Do not claim the phone has the latest GitHub main. Need trace the origin/signing/provenance of installed 1.0.1590 and reconcile the release metadata/version channel before issuing another update.


A GitHub commit comparison confirms current main is exactly nine commits ahead of the installed source revision, with no divergence. Those nine commits change the canonical vision/delivery plans, README, `docs/REMOTE_ANDROID_DEVICE.md`, the app manifest/build config, and the production `RemoteAndroidDeviceClient.kt` / `RemoteAndroidDeviceSettingsSection.kt` plus related tests. The phone therefore does not contain the current main's latest remote-ADB security/settings work either. This is another reason not to treat its updater status as source synchronization.


The screenshot image-block validator was tightened after the first pass: it now also checks JPEG SOI/EOI markers before forwarding image bytes. The test-first commit `315718fa...` adds a non-JPEG payload regression; implementation commit `948819c3...` enforces the marker check. Exact-head Node CI #51748559409 passed 76/76 tests (0 failed, 0 skipped). Actual Claude client rendering remains unverified.


## 68. Installed phone's live capability manifest does not expose remote-tablet operations

A fresh `friday_engineering_capabilities` call from the physical phone reports manifest v4 hash `663441ad...`, source revision `1945e651...`, and operations for memory, models, runtime, diagnostics, UI, Builder, device inventory, Obsidian and skills. It contains **no** `remote_tablet.status` / `remote_tablet.batch` operation and no tablet-control authorization class. `runtime_availability_verified=false` is also explicit. Therefore the remote ADB tablet implementation in draft PRs #563/#568 is not exposed by the installed app. Current phone cannot yet receive Claude tablet commands through the deployed MCP bridge. The branch-level CI pass does not change that. This is a hard ship/integration blocker in addition to physical Tab A7 pairing and workflow tests.


## 69. Physical phone's objective ledger and Builder prove autonomous development is currently blocked

Read-only `objectives.status` and `builder.status` commands were run against the enrolled phone at source revision `1945e651...`.

**Objective ledger:** plan SHA `507df873...`; 7 objectives; 9 phases; 69 tasks. Execution state is `OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION` and explicitly means plan/decomposition state, not task execution. All nine phases are `REASSESSMENT_REQUIRED`, have no `last_verified_at`, and have zero evidence references. Objectives A–E are `UNASSESSED`; F and G are `REASSESSMENT_REQUIRED`. Several phase-assessment tasks for A are `STALE_PLAN_CHANGED`, `NOT_ASSIGNED`, and have `dependency_state=NOT_EXTRACTED_FROM_CANONICAL_PLAN`. Objectives B, C, D and E each have a blocked assessment task after six decomposition attempts; the recorded reason is free Builder resources rate-limited, retry budget exhausted, and owner action required. The task listing is truncated, so not all 69 tasks were individually examined.

**Builder:** `planning_ready=false`, `execution_state=BLOCKED`, blocker `no_cloud_builder_resource_available`, zero registered cloud resources, no resident/reasoning/local model available, `local_execution_authorized=false`, `local_investigation_available=false`, `local_source_synthesis_enabled=false`, `cloud_execution_authorized=false`, and no active worker. A periodic WorkManager item is `ENQUEUED`, but no worker is active. GitHub repository credential is configured. ChatGPT background consent and ChatGPT plan connection are both false; the phone's own Builder contract says ChatGPT plan is optional and not a readiness requirement.

This is a direct product blocker for Friday's self-development objective. The design currently has no fallback execution resource when the no-additional-payment cloud pool is empty, and the local model is not loaded. The scheduled worker cannot make progress. The user has authorized zero additional spend; do not silently create paid resources or treat the current ChatGPT conversation as a callable phone-side API. Need a user-approved subscription-backed bridge with correct product/auth model, or an actually usable local execution engine with measured capability, before Builder can resume. Do not re-enable infinite retries; recover stale tasks after the canonical plan/source revision is reconciled.


The separate phone `tasks.list` operation returned five local inbox entries: four `COMPLETED`, one `FAILED`, all sourced from `chatgpt-cloud` with capability `review_external_agent_proposal`. The operation explicitly defines completion as inbox lifecycle completion, not proof of code/build/test/release/deployment. This inbox is not the Builder task queue and is not a working autonomous execution pipeline.


## 70. The installed 1.0.1590 matches a CI-generated signed-release artifact; that APK definitively does not contain b12971 JNI

A deeper provenance check corrected the earlier uncertainty around the phone build. Commit `1945e651...` has a successful `Friday signed release` workflow run #51220180431. Its non-expired artifact `friday-signed-release-1590` (artifact 17616825122) contains `app-release.apk`, release metadata and SHA-256 checksum. Metadata reports package `ai.friday.assistant`, versionCode 2590, versionName `1.0.1590`, exact commit `1945e651...`, certificate SHA-256 `FD84811F...6A6D1B8`, APK SHA-256 `2a26aa8593501e2609720f447d86af913c945de7086af0d10ffc3ff355e8da72`, update mode `same-signature-in-place`. The extracted APK hash exactly matches the metadata. The signing job log confirms `apksigner verify` succeeded with APK Signature Scheme v2 and the certificate fingerprint matches metadata. The physical phone reports the same versionName/versionCode/source revision. This is strong matching provenance; the installed certificate itself was not directly read from the device, so byte-for-byte installed APK identity is not claimed.

The signed APK is 201,822,121 bytes compressed and 317,769,265 bytes uncompressed. Its largest entries include `assets/omniroute-runtime.zip` 131,001,360 bytes, `lib/arm64-v8a/libnode.so` 94,827,640 bytes, and `lib/arm64-v8a/libonnxruntime.so` 25,831,632 bytes. It contains only arm64-v8a native libs. Crucially, APK inspection finds `libfriday_asm_worker.so` and `libfriday_asm_worker_fast.so`, but **no** `libfriday_llama_b12971.so`, no `llama`/`ggml` JNI library. Thus the installed signed build does not package the PR #566 b12971 JNI foundation. The app's live backend identity `aarch64.asm.nano` is consistent with this artifact.

The latest published GitHub release remains `friday-v1.0.1178` (2026-12-07, target `fae62552...`). The 1.0.1590 artifact is a signed workflow artifact, not a published GitHub release. Therefore the updater's “up to date” means current installed/candidate channel state, not latest published release or latest main. This is a delivery channel policy gap, not evidence that the installed APK is unsigned.


## 61. AArch64 QEMU runtime coverage was already in the emulator job; PR #587 closed without merge

The earlier conclusion that CI globally skipped AArch64 worker runtime tests was incorrect. The `FRIDAY_SKIP_WORKER_RUNTIME_TESTS=true` setting applies to the standalone debug-APK job only. The `Disposable Android phone twin (instrumented)` job installs `qemu-user`, invokes `scripts/build_friday_asm_worker.sh` without the skip flag, and runs both worker configurations. PR #586 full Android run #51735128720 shows GGUF reference fixtures (`gguf_ref: ok`) and POINT fixtures, followed by `worker_test: all groups passed` for both portable (12.0s) and optimized (8.3s) worker suites. Its subsequent latest-head run #51746930543 again passed both worker suites (13.4s and 8.2s). PR #587, opened to remove the debug-job skip, was closed without merge after this evidence was found. The PR #587 latest head also passed its own full workflow, but it is redundant and closed. No QEMU workflow change is required on main.

## 62. PR #586 now has a verified fail-recovering persistence queue regression test; latest full build is running

Inspection of `services/friday-live-control-v2/src/server.js` found a second state persistence defect: `persistChain = persistChain.then(...)` permanently retained a rejection. A single transient write failure would poison the chain and prevent every later save from running. The caller awaits `persistState()` at all five mutation call sites, so failed writes are surfaced; however, without a recovered internal tail, later valid writes could never recover. PR #586 now extracts `createSerialPersistenceQueue`, preserves each operation's own rejection for the caller, and absorbs failure only in the internal queue tail so subsequent saves can run. A test was added first proving the second queued save executes after the first fails. Node workflow run #51764216797 passed 82/82 tests, including the new regression. Full Android/build workflow #51764216805 is still running on exact head `0bde3651d30a1f4f1cbd65524d5f01a555486fc7`; do not mark this last queue repair fully verified until that broader run passes.

The state writer itself now uses unique O_EXCL temp files, fsyncs file contents before atomic rename, then fsyncs the parent directory. Tests cover temp cleanup on file-sync failure, failure reporting after rename when directory fsync fails, and real file persistence. These are deterministic tests, not power-loss testing on the production Railway volume. Production deployment remains unperformed.


## 63. Fresh connected-phone snapshot confirms the current model/Builder bottleneck is resource admission and missing Builder execution resources

A fresh Live Inspection snapshot at 2026-12-25 09:39 UTC reports the enrolled phone connected, not revoked, and snapshot-fresh. It is still app version 1.0.1590 / versionCode 2590 at source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`; it is not running any of the current candidate branches. Android API 34, 7,397 MB total RAM. A fresh `models.status` engineering command reports active provider `HEURISTIC`, no resident/reasoning/voice/vision backend handle loaded, and no active neural generation. The Qwen3 0.6B file is present and size-verified; two imported model files are present and size-matched but explicitly not checksum-verified. The 0.6B 4k-context load is blocked by its 2,507 MB admission requirement (512 MB worker allowance + 1,536 MB Android reserve) versus about 1.2 GB raw available RAM; the 2B model requires 3,526 MB. The current model admission headroom is 0 MB and thermal status is critical (level 2); battery was 43%, not charging. No recent OOM kill is recorded. No attempt was made to load a model or weaken reserves. This is correct fail-closed behavior, not a reason to bypass NAE.

The same fresh Builder status reports `WAITING_FOR_CLOUD_RESOURCE`, zero eligible Builder cloud resources, local Builder execution disabled, no local source synthesis, no active worker, and blocker `no_cloud_builder_resource_available`. Its objective ledger has seven objectives, nine phases, 69 tasks, zero decomposed child tasks, six queued parent tasks, and zero evidence refs on all phases; A–E remain UNASSESSED and F/G require reassessment. The phone's ledger source revision matches the installed app revision, not main. This makes the Builder resource policy the highest-impact execution bottleneck after safety/continuity; no subscription/API resource is assumed available and no cloud resource was fabricated.

The fresh snapshot also reports `shizuku=ready` at the app-level readiness field but Shizuku kernel telemetry unavailable, CPU `/proc/stat` unreadable/malformed, PSI unavailable, and 1,215 MB raw system available RAM. The separate `models.status` command confirms CPU load is not measured and resource admission headroom is zero. Voice state is READY and host BOUND, but STT failure count is 13 (last classified `PLATFORM_RECOGNIZER_ERROR`); 115 voice lifecycle events contain 5 final transcripts, 4 accepted turns and 4 delivered replies. Process-exit diagnostics show five historical native crashes (one voice process, four OmniRoute process exits); no tombstone stack traces are exposed by this privacy-bounded interface. No UI action, model load/unload, or state mutation was issued.


## 64. PR #589 repairs a missing application-context handoff in Shizuku background rebind

Source review traced a concrete background-binding gap: `ShizukuBridge.init(context)` stores `context.applicationContext`, and `scheduleUserServiceBind()` immediately returns if that field is null. The only production caller in `FridayApplication` used `ShizukuBridge.init()` with no argument. `MainActivity.onResume()` separately calls `ScreenBridge.bind(applicationContext)`, so foreground UI can mask the missing Application-level context; background restarts and Binder-received callbacks have no context to initiate the typed UserService bind. PR #589 passes `this@FridayApplication` into `ShizukuBridge.init` and adds a source-contract regression test first. This is a credible cause of missing background Shizuku telemetry, but not yet proven as the cause of the current phone's unavailable sample. CI is running; no phone installation or mutation has occurred. Physical proof requires the candidate app to be installed and a fresh snapshot to report Shizuku telemetry available.


## 65. ChatGPT/Claude collaboration PR #582's full CI failure was the same mainline Android packaging prerequisite

PR #582's initial run #51686801609 passed all JVM shards and whole-repository source audit, but debug APK and emulator builds failed before reaching the collaboration code. The exact errors were the duplicate `META-INF/versions/9/OSGI-INF/MANIFEST.MF` resource and the strict Kotlin `kotlin-stdlib-jdk7` test-runtime conflict. The same narrow Gradle fix already isolated in PR #585 was copied to PR #582 branch as commit `eead5b6d51a61377a4b610cfe2d02617c8a7286b`; new full Android run #51765500149 is queued. This avoids treating a known base-branch packaging defect as a collaboration regression. PR #582 remains unmerged; no identity or authority boundary was changed on main.


## 66. PR #586's final exact-head full verification passed; PR #589/#582 failures were packaging propagation and dependency rate-limit issues

PR #586 run #51764216805 completed successfully on exact head `0bde3651d30a1f4f1cbd65524d5f01a555486fc7`. All six JVM shards passed and aggregate evidence reports 2,655 tests, zero failures/errors/skips. Whole-repository source inventory/Kotlin vision audit, embedded OmniRoute runtime preparation, disposable Android phone twin instrumentation, debug APK, Android lint and verified debug test APK packaging all passed. Live Control Node run #51764216797 passed 82/82 tests. Signing was intentionally skipped; this is not a signed release or physical Galaxy Tab A7 acceptance. PR #586 remains draft/unmerged.

PR #589 run #51765187463 failed because its branch had not received the complete latest Gradle packaging prerequisite; `mergeDebugJavaResource` found duplicate `META-INF/versions/9/OSGI-INF/MANIFEST.MF` across jspecify and BouncyCastle jars. The source-level fix itself passed through the source inventory and test stages. The exact current Gradle file from PR #585 head `b063233950568bc6b6089d25befe1584568faff9` has now been copied onto PR #589 branch as `e504392d6d2ab09b995ab33c5ddd1aa05ae5fcc4`; exact-head run #51769373485 is queued.

PR #582 run #51765500149 had the same incomplete packaging prerequisite and additionally JVM shard 4 could not resolve `com.github.Flyfish233:spake2-java:1.0.5` because Maven Central returned HTTP 429 Too Many Requests. This means that shard did not run and the aggregate gate correctly failed. The exact complete Gradle file from PR #585 has now been copied to PR #582 as `990166d7b0dac5c0e56f09ea747f08180f965124`; exact-head run #51769380827 is queued. The 429 is external repository rate limiting, not a proven code defect; the rerun must demonstrate all shards actually pass.

Correction: earlier report incorrectly described the copied PR #585 Gradle file as the complete latest packaging fix. It was a stale partial file. The exact current PR #585 head was fetched and propagated after inspecting the precise CI logs. This mistake is recorded rather than hidden.


## 67. Hosted Builder inference violates the current zero-cloud policy; extracted the security fix from oversized PR #526 into focused PR #590

Main's `.github/workflows/opencode-builder.yml` installs OpenCode CLI, starts `tools/friday-builder/ovh_paced_proxy.py`, and forwards Builder task prompts and repository source to `https://oai.endpoints.kepler.ai.cloud.ovh.net/v1`. The proxy's loopback address does not make the model inference local. The workflow also has a separate `publish` job with contents/PR write permissions that automatically creates a candidate PR after agent output. This conflicts with the active project constraint: no paid/vendor inference accounts or hosted model APIs; use on-device/open-source inference and keep GitHub Actions for deterministic build/test.

PR #526 proposes disabling this hosted path, but it is not mergeable and is extremely broad: 60+ changed files spanning business workspace, Claude companion, MCP service, updater, Android instrumentation, Arabic textbook OCR and study materials, delivery plan, and Builder policy. It is unsafe to treat that entire branch as a narrow security fix. Extracted only the hosted Builder shutdown into focused draft PR #590: hard-disable the hosted agent job, preserve a visible policy notice, remove the OVH proxy and its tests, add a zero-cloud policy regression test, and execute that test in normal build CI. PR #590 changes only the workflow, build workflow, new policy test, and deletion of the proxy/test. Exact-head run #51769878205 is queued.

This removes only the separate GitHub Actions hosted-inference path. It does not unblock the in-app Builder: `ObjectiveExecutionWorker` and `ObjectiveCloudDecompositionWorker` in main remain cloud-only and wait for a configured OmniRoute route; local Builder synthesis is disabled. Current phone has no eligible cloud route and no neural model admitted. The in-app Builder policy must be reconciled separately; do not quietly substitute another hosted API or use consumer subscriptions as if they exposed an API endpoint.


## 68. Distribution/licensing blocker: Kadb pulls a GPL-3.0 runtime dependency into an unlicensed public app repository

Main `mobile/app/build.gradle.kts` declares `implementation("com.flyfishxu:kadb:1.3.0")` for Wireless Debugging TLS pairing. Sonatype's published `kadb-android-debug:1.3.0` POM shows a runtime dependency on `com.github.Flyfish233:spake2-java:1.0.5`; the same POM lists Kadb itself as Apache-2.0. I inspected the exact upstream `Flyfish233/spake2-java` tag `1.0.5`: its `LICENSE` is GNU GPL version 3 and its README explicitly credits some methods modified from Curve25519-java under GPL-3.0. The current upstream `master` branch has since changed its LICENSE/README to LGPL-3.0, but that does not change the license of the pinned 1.0.5 artifact. GitHub repository metadata for `mhw77655-hue/Friday` returns `license: null`; there is no declared root repository license. This is a release/distribution legal review blocker, not proof that Friday is automatically GPL-licensed or that distribution is unlawful; the exact combined-work implications require qualified review. Do not assume Kadb's Apache license covers its transitive dependency. Before broad distribution, either obtain a compatible explicit license/permission, replace the dependency with a reviewed permissively licensed implementation, or isolate/replace the affected ADB pairing capability. Do not copy GPL code into Friday. The full transitive dependency/license inventory remains incomplete.


## 69. Repeated JitPack-only SPAKE2 resolution hit Maven Central 429; isolated repository routing in PR #591

The latest PR #589 run #51769373485 failed JVM shard 2 again on HTTP 429 while Gradle queried Maven Central for `com.github.Flyfish233:spake2-java:1.0.5`. `settings.gradle.kts` already had JitPack as a generic fallback, but a Maven Central 429 aborted resolution before fallback. The artifact is a JitPack-only coordinate (JitPack metadata lists it as JitPack; the upstream source is `Flyfish233/spake2-java`). Created focused PR #591 to replace global JitPack fallback with Gradle `exclusiveContent` routing for only `com.github.Flyfish233`, plus a regression test. PR #591 exact-head run #51770397758 is queued. Carried the same settings/test change onto PR #582 and #589; their exact-head runs #51770449993 and #51770442542 are queued. This is a targeted repository-resolution change; it does not change the artifact version or license. Maven Central rate-limit failures were external, but the repository routing is being corrected to avoid querying the wrong host.


The current canonical plan on main (revision 2026-12-23) independently confirms this is a stale workflow, not a new policy invention: line 3755 says the Builder pool is intentionally empty and no third-party cloud inference provider is configured; line 5324 requires no Anthropic API calls, API keys, paid inference or new vendor and says Builder must remain honestly blocked when no eligible resource exists. Earlier plan history describing anonymous OVH inference is superseded by these later owner instructions. PR #590 restores the GitHub Actions workflow to the current canonical boundary; it does not enable local synthesis or claim Objective F acceptance.


## 70. Tablet control is not general-purpose or device-verified; production transport is ADB shell-driven and originally incurred per-chunk text round trips

Re-inspected the current tablet branch chain (#563 → #568) and production call path. PR #568 is stacked on PR #563, and PR #563 itself is stacked on PR #556; #556 is based on main. #568 CI had passed at its earlier head, but it does not prove physical Galaxy Tab acceptance. The live phone tunnel returned `Tunnel-client has not been seen for 300 seconds`, so the current phone and tablet could not be inspected or operated from this session.

Production `RemoteAdbKadbTransport` uses `adb.shell("input tap …")`, `adb.shell("input swipe …")`, and for text entry it previously looped in 120-character chunks, invoking a separate ADB shell stream/process for each chunk. It also obtains UI state through `uiautomator dump` plus file read/delete. The production `RemoteAdbBatchExecutor` requires Chrome at exactly `aistudio.google.com`, so despite typed tap/type/swipe code it is not general-purpose control of other apps or websites. The new transport-independent `RemoteTabletBatchExecutor` and perception policy are not the production transport executor. This is an architectural and product-scope gap, not just a performance tuning issue.

Applied a focused performance repair to PR #568: `RemoteAdbInputTextEncoder` now builds a shell-quoted sequence for the complete text and submits it with one `adb.shell()` call instead of one ADB stream per 120-character chunk. Literal `%s` handling is preserved. Added 7 unit cases including Arabic/emoji, metacharacter quoting, whitespace normalization, long text and single-command encoding. Added `elapsed_ms` to every action receipt to measure actual execution plus postcondition verification. The helper was compiled and exercised with local kotlinc: 7/7 checks passed. Exact PR build run #51776698673 and Live Control run #51776698560 are pending at head `98e630f354f49f61a0204a69e12f421232aa26e8`.

This does not establish device speed, Arabic keyboard acceptance or Layla/Jev parity. Next tablet work must: (1) replace the AI Studio-only context restriction with explicit owner-approved app/domain scopes, (2) provide semantic target selection and safe per-step snapshots, (3) evaluate a tablet-resident accessibility companion with event-driven UI state and direct `AccessibilityNodeInfo` actions to avoid repeated `uiautomator` dumps and shell process startup, and (4) run physical Tab A7 benchmarks with p50/p95, error rates and 100-action reliability. Until the enrolled tunnel reconnects, physical-device acceptance is blocked and must remain marked not examined.


## 71. Tablet PR merge-ref failure was caused by base-branch drift; resolved with a real two-parent merge and expanded hands contract

PR #568 was based on PR #563 at old base `ebd821e9`, while PR #563 had advanced to `77ffa8f2` (six commits ahead). The newer base added `TapLabel` and `TypeFocused` executor branches in `RemoteAdbBatchExecutor.kt`. The synthetic PR merge ref combined those new branches with the older PR #568 edits and left three `requireAiStudioContext` references, so every JVM shard failed `:mobile:app:compileDebugKotlin` with unresolved references at lines 220, 250 and 263. This is the captured cause; not a Maven issue or flaky test.

Resolved by incorporating the latest base's executor additions, replacing all inherited guards with the owner-approved app-scope policy, adding the semantic `Scroll` action, and creating a real two-parent merge commit `44d891629f72b09529bc8c530cc908741a4b055b` with parents PR head `a315571d` and base `77ffa8f2`. PR #568 now reports `mergeable=true` and `mergeable_state=unstable`; exact merge-head Android build #51778798696 and Live Control #51778798690 are in progress.

The actual tablet contract has also been expanded beyond the former AI Studio-only design: owner-approved foreground package scopes, generic HTTPS navigation in approved Chrome (AI Studio remains blocked pending terms authorization), exact-label tap, focused text entry, bounded semantic scroll, existing tap/swipe/back, action receipts with elapsed milliseconds, and one-shell text entry. Added unit coverage for app scopes, HTTPS policy, blocked AI Studio origin, scroll targets, label tap and focused text parsing/execution. Local Kotlin checks passed 7/7 for the encoder and 8/8 for scope/URL policy. These are source/unit-level checks only; no physical Galaxy Tab test or latency benchmark has occurred.
