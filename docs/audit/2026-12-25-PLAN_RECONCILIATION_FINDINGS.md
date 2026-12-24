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
