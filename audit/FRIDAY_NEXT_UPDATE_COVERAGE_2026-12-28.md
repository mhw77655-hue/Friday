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
