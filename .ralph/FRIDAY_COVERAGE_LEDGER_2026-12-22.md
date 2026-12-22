# Friday live coverage ledger — 2026-12-22

**Audit branch:** `audit/2026-12-22-autonomous-completion`  
**Base:** `main` at `1af744f7a8d78e57e0fa2fc1586e59d821be9300`  
**Purpose:** record verified inspection coverage and evidence gaps. This is an audit artifact only; it does not change `main`, merge a PR, sign a release, or claim physical-phone acceptance.

## Status vocabulary

- **FOUND** — the repository/API exposes the item.
- **EXAMINED** — the relevant source/evidence was read and a conclusion is recorded.
- **NOT EXAMINED** — not inspected in this pass; reason is explicit.
- **SOURCE ONLY / CI ONLY / PHONE VERIFIED** are evidence grades, not synonyms.

## Live repository identity

| Item | Status | Evidence / note |
|---|---|---|
| Repository | FOUND, EXAMINED | Public repository `mhw77655-hue/Friday`; repository ID 1376526920; default branch `main`; repository API size 231220 KiB; not archived; connected identity has admin/maintain/push permissions. |
| Main head | FOUND, EXAMINED | `1af744f7a8d78e57e0fa2fc1586e59d821be9300` (latest commit API result at audit start). |
| Canonical plan | FOUND, EXAMINED | `.ralph/FRIDAY_DELIVERY_PLAN.md`, 5,376 lines / 757,952 characters; sections 1–51, including the current Claude integration and brain outcome requirements. |
| Vision | FOUND, EXAMINED | `.ralph/VISION.md`, 218 lines; latest section 17 says Claude is a first-class Friday client. |
| Owner source record | FOUND, EXAMINED | `.ralph/OWNER_WORDS.md`, 312 lines; curated excerpts with provenance. |
| Brain outcome brief | FOUND, EXAMINED | `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md`, 60 lines; requires real offline neural response, isolated worker, memory/resource accounting, cortex, memory, nervous system, sleep and learning. |
| Claude inspection objective | FOUND, EXAMINED | `.ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md`, 45 lines; implementation and phone verification explicitly incomplete. |
| Continuous completion directive | FOUND, EXAMINED | `.ralph/CONTINUOUS_COMPLETION_DIRECTIVE.md`, 39 lines; basic voice loop first, then repair active blockers, then neural inference. |
| Supporting docs and archive | FOUND, NOT EXAMINED | `.ralph/archive/`, `.ralph/incidents/`, `.ralph/audit.py`, `.ralph/code_trace.py`, `.ralph/REPO_FACTS.md`, physical acceptance dossier and other supporting files require individual review. |

## Current candidate / CI evidence

| Item | Status | Evidence / disposition |
|---|---|---|
| PR #548 Claude patch workflow | FOUND, EXAMINED | Open draft; head `6e05b65f9df469b1677781a7966c0867b2c1a370`; 12 files; 42 commits; base `main` was current at audit start. Build run 50986157791 passed. Live Control run 50986157789 failed. |
| #548 failure | EXAMINED | Job 157405537775 failed because the MCP tools/list test expected seven names but the actual server returned an additional `friday_connection_diagnostics` tool. This is a stale test expectation, not evidence that the new tool is broken. Regression expectation updated on candidate branch in commit `7acebf4567c93655c3e80e9297d22a79c79f49e5`; fresh CI pending. |
| PR #542 brain candidate | FOUND, EXAMINED | Open draft; head `fc8df4a93c108bd8f31929b2545d0209bdafd619`; 46 changed files; six commits; diverged from current main by 6 ahead / 3 behind at audit start. |
| #542 failure | EXAMINED | Run 50940649681: all six JVM shards and debug APK failed at test compilation because `GgufToAsmbinConverterGoldenTest.kt:39` used `sourceFile.length` instead of `sourceFile.length()`. The disposable Android phone-twin job completed successfully, but this does not override the compile failure. Corrected on candidate branch in commit `d7f826401d3ffa1b40e3c991dc467bce142d72f7`; fresh CI pending. |
| PR #523 | FOUND, EXAMINED | Open draft, 256 commits, 45 files; explicit owner prohibition remains. **DO NOT MERGE** while memory accounting under-count remains unresolved. |
| PR #540 storage accounting | FOUND, PARTIALLY EXAMINED | Open draft; exact-head build run 50928680651 passed; branch diverged from current main by 41 ahead / 3 behind. Physical storage after-change measurement is not available in this audit. |
| PR #541 OAuth diagnostics | FOUND, PARTIALLY EXAMINED | Open draft; service and full-repo build runs 50928557160 and 50928557091 passed on its head. Production log verification after deployment not performed here. |
| PR #546 skill bundles | FOUND, EXAMINED | Merged 2026-12-22; build run 50970973743 and Live Control run 50970973730 passed on merge head. Fresh Claude chat and installed-phone persistence acceptance not performed here. |
| PR #547 Business Workspace | FOUND, EXAMINED | Merged 2026-12-22; build run 50973406002 passed on merge head. Physical-phone workflow acceptance not performed here. |
| PR #536 full artifact inspection | FOUND, NOT EXAMINED | Open draft; stale/non-mergeable base; details and exact CI not inspected. |
| PR #529 business operator skill | FOUND, NOT EXAMINED | Open draft; source/CI/mergeability not inspected. |

## Workflows and release surface

| Item | Status | Evidence / note |
|---|---|---|
| Workflow inventory | FOUND, NOT EXAMINED | 17 workflow files discovered under `.github/workflows`: analyze-device-logs, antigem-bridge-regression, build, candidate-sandbox-contract, candidate-sandbox, device-report, extract-1463-forensic-report, extract-arabic-textbook, formal, friday-identity-migration, friday-live-control-v2, inspect-uploaded-screenshots, opencode-builder, rea-assimilation-contract, rea-investigation, rea-neomas-investigation, release. Each workflow's triggers, permissions, jobs and recent runs still require inspection. |
| Latest published release | FOUND, EXAMINED | Latest release API result is `Friday 1.0.1178`, tag `friday-v1.0.1178`, published 2026-12-07, target commit `fae62552bdaca55cbbda3a2bf7c7e058fab1b8c8`; APK asset 54,902,194 bytes; SHA-256 metadata asset present. This is older than current main. |
| Newer signed candidate | NOT EXAMINED | No current-main signed release/artifact was proven in this pass. |
| All releases/assets | NOT EXAMINED | Only the first ten release records were requested; full release/artifact history and asset digests are not yet inventoried. |

## Branches, issues, code, dependencies and device

| Area | Status | Reason |
|---|---|---|
| Branch inventory | FOUND, NOT EXAMINED | First 100 branch-search results include many old audit/build/feature branches. Pagination and per-branch age/head/PR association/cleanup risk remain. |
| All open/closed PRs, comments and reviews | FOUND, NOT EXAMINED | Recent issue listing and selected PRs were inspected; complete paginated PR/issue/comment/review inventory remains. |
| Source tree and packages | FOUND, NOT EXAMINED | Root and `.ralph` directory listings were discovered. Every directory/module/package/file and production reachability has not been audited. |
| Tests | FOUND, NOT EXAMINED | Relevant #548 and #542 regressions were examined; complete test inventory, assertion quality, fake/stub classification and production-entry reachability remain. |
| Dependencies and licences | NOT EXAMINED | No full Gradle/npm/Python/native dependency and licence audit yet. |
| Repo history, LFS and bloat | PARTIALLY EXAMINED | API repository size 231220 KiB; commit history, large blobs, generated artifacts and LFS usage not measured. |
| External services | PARTIALLY EXAMINED | GitHub, Railway and Supabase appear in the inspected project context; current deployment/runtime state and all dependent repos/services not freshly verified. |
| Connected phone | NOT EXAMINED | No fresh handset snapshot, installed package/versionCode/source SHA, crash/ANR telemetry, model load/generation, voice, Shizuku, storage or updater postcondition evidence was available in this audit pass. |
| Signed installable build | NOT EXAMINED | No current-main signed APK was produced or installed in this pass. |

## Immediate verified repairs applied (candidate branches only)

1. PR #548: align the MCP tools/list integration test with the actual eighth registered tool, `friday_connection_diagnostics`. Commit: `7acebf4567c93655c3e80e9297d22a79c79f49e5`.
2. PR #542: correct the Kotlin `File.length()` call in the golden test. Commit: `d7f826401d3ffa1b40e3c991dc467bce142d72f7`.

Both changes are source edits only until exact-head CI reruns and passes. No PR was merged. No release was published. PR #523 was not modified.

## Next inspection / execution gates

1. Verify CI on both repair commits; diagnose any new exact-head failures from job logs, not from the prior run.
2. Read the remainder of the current plan and every objective/spec/ledger document; inspect all current open PRs and their comments/reviews, then inspect relevant closed/superseded work.
3. Inspect the full build/release pipeline, branch/workflow permissions, signed artifacts, versionCode, APK contents and provenance.
4. Audit production entry points and reachability for brain, voice, memory, Builder, business workspace, Claude MCP, Shizuku and update paths.
5. Obtain fresh physical-phone evidence through the authorized inspection bridge; until then phone acceptance remains NOT EXAMINED.
6. Rank remaining issues against the canonical objectives and implement the highest-leverage safe repairs. Do not merge #523.
