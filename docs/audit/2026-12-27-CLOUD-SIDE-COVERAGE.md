# Friday cloud-side coverage ledger — 2026-12-27

Scope: GitHub-hosted build/release automation, Railway Live Control v2, cloud-side Builder/supervisor infrastructure, repository hygiene, and release provenance. This is a bounded cloud-side audit, not the complete repository or physical-device audit.

## Repository baseline

- Default branch: `main`.
- Inspected main source commit: `4a04b8a7a62dd96edb5da8b84ba5ca353bfcbea1`.
- PR search returned 51 open PRs and issue search returned 48 open issues at the time of inspection; pagination and full discussion history remain incomplete.
- First page of branch search returned 100 branch names; additional pages remain unexamined.
- Canonical plan: `.ralph/FRIDAY_DELIVERY_PLAN.md` retrieved and structurally inspected (532 headings reported by the prior audit; not every paragraph re-read during this cloud-only pass).
- The objective ledger is served from the enrolled phone runtime; current runtime reports stale task state and zero evidence references. Full source/ledger reconciliation remains open.

## Cloud delivery state

| Area | Status | Evidence |
|---|---|---|
| Mainline Android CI | Found / examined | Build #8573 passed on source `4a04b8a7`: https://github.com/mhw77655-hue/Friday/actions/runs/52013972868 |
| Production signing | Found / examined | Signed release run #1601 passed signature, pinned certificate and checksum checks: https://github.com/mhw77655-hue/Friday/actions/runs/52017028565 |
| Release artifact | Found / examined | Artifact `friday-signed-release-1601`, ID `17938358619`; APK SHA-256 `6742897ffae9494077e58710581908e12736a27f2e70096c00021cd93e29c5d3`; versionName `1.0.3191`, versionCode `4191` |
| GitHub Release publication | Found / examined | Not published. Workflow default `PUBLISH_RELEASE=false`; one-time auto-publish path requires approved Live Control recovery source `b6645516...`, which target `4a04b8a7` does not contain. This is a deliberate safety gate, not a build failure. |
| Railway Live Control v2 | Found / examined | Production deployment SUCCESS from source `6096c183`; latest deployment #3000b462-06e4-41b6-8660-59958e464af8; 500 MB volume mounted at `/data`; no staged changes or pending work. |
| Railway state backups | Found / examined | Zero backups and zero backup schedules. Railway backup/schedule tools document these as Pro features; no paid operation attempted. |
| Railway environment variables | Names examined only | Variables include legacy `CONTROL_PLANE_API_KEY` and `CONTROL_PLANE_TUNNEL_ID`; values withheld. Do not delete without verifying all live consumers and deployment config. |
| Builder hosted inference | Found / examined | PR #590 explicitly disables obsolete OVH/OpenCode hosted inference to honor zero-cloud policy; its exact-head build failed on debug APK/emulator jobs. Not merged. |
| Builder local execution | Found / examined via live status | No eligible cloud Builder resource; local Builder execution/source synthesis disabled; no active worker. Zero-budget constraint prevents claiming an unattended coding worker exists. |
| Supervisor consultation | Found / examined | PR #581 adds durable bounded ChatGPT/Claude consultations tied to exact repair SHA; its CI and Live Control service tests passed on its candidate head, but it remains unmerged and requires refreshed integration/review. |
| Cloud state integrity | Found / actively repairing | Current main server had fail-open state loading and a poisonable persistence chain. Mainline port PR #600 adds fail-closed loading, durable marker, exclusive temp file + fsync + atomic rename + directory fsync, queue recovery and tests. Live Control v2 CI passed 92/92 tests; full Android/repository CI was still running at ledger creation. |
| Public raw evidence archives | Found / actively repairing | Five ZIPs (about 74.7 MB) existed in current public tree. PR #601 removes them from current tree; history/forks/caches remain and are not erased. Exact-head CI was running at ledger creation. |
| Tablet acceptance runbook | Found / actively updating | PR #599 updates the exact production candidate identity/checksums; full CI was still running. It does not claim physical acceptance. |
| Duplicate release-brief PR | Examined / closed | PR #593 closed as superseded because canonical and bundled brief have identical blob SHA `7609144b...` on main. |

## New cloud-side work opened in this pass

- PR #600 — fail-closed and durable Live Control state persistence: https://github.com/mhw77655-hue/Friday/pull/600
  - Live Control v2 workflow #775 passed; 92 Node tests passed, 0 failed.
  - Full Android/repository build #8575 was in progress at ledger creation.
  - Not merged or deployed.
- PR #601 — remove raw public device-evidence ZIPs from current tree: https://github.com/mhw77655-hue/Friday/pull/601
  - Exact-head full CI was in progress at ledger creation.
  - Not merged; no history rewrite.
- PR #599 — update physical acceptance runbook to signed candidate: https://github.com/mhw77655-hue/Friday/pull/599
  - Exact-head full CI was in progress at ledger creation.
  - Not merged; documentation only.

## Not examined / blocked

- Full branch pagination and classification.
- All closed PRs, reviews, comments, and issue timelines.
- Every GitHub Actions workflow/job log and artifact contents.
- Full source-level audit of all cloud services, all environment configuration, and every connected external service.
- Railway volume contents, backup restore, and historical service state (not exposed by read-only metadata).
- Pro-only Railway volume backups/schedules: unavailable under the zero-budget constraint.
- Physical phone/tablet install, pairing, and action acceptance: not part of this cloud-only pass.
- Full dependency/SBOM/license and Git-history secret scan.
- Full VisionQuest council consumer-app relay implementation.

## Safety invariants

- Do not publish the signed candidate automatically; release publication remains owner-dispatched.
- Do not deploy PR #600 to Railway until exact-head tests pass, merge is reviewed, and the existing `/data/state.json` continuity behavior is confirmed.
- Do not weaken memory reserves or enable hosted inference to make Builder appear operational.
- Do not rewrite public Git history without explicit owner approval and a coordinated clone/fork/cache plan.
- Do not claim physical acceptance from CI.

- PR #602 — disable prohibited hosted OpenCode/OVH Builder inference on current main: https://github.com/mhw77655-hue/Friday/pull/602
  - Removes the 939-line hosted inference workflow/proxy path, adds a zero-cloud policy regression test and removes its obsolete tests.
  - Exact-head build was queued at ledger update; no merge.
- Release publication gate diagnosis: run #1601 had `PUBLISH_RELEASE=false`; the one-time auto-publish path also requires the approved recovery commit `b6645516...` to be an ancestor of the target. Main source `4a04b8a7` does not include it, so the artifact was intentionally retained as an Actions artifact and not published. This is expected policy, not a broken signing step.

## Post-merge verification — PR #600

- PR #600 merged as `c90885fc75269e0151b8e20807eceeaf95c11ae4`.
- Dedicated Live Control v2 workflow #775 passed: `npm ci`, critical npm audit gate, `npm run check`, and `npm test`; 92 tests passed, 0 failed.
- Railway auto-deployed the merged mainline source to production as deployment `72b72e5a-5009-4b8a-839c-caad49f339f7`; deployment status SUCCESS.
- Post-deploy live connector verification: phone remains connected/enrolled/not revoked; a fresh inspection snapshot returned with no snapshot error. Installed app is still `1.0.1590`, source revision `1945e651...`; no phone update was performed.
- Full Android/repository build #8575 was still in progress at the time of this post-merge check. It is not evidence against the service-only merge; its Android runtime-preparation gate is independent of the Node service suite.

- Railway deployment log check for `72b72e5a-5009-4b8a-839c-caad49f339f7`: server started and logged `Friday Live Control v2 listening on port 8080`; query for deployment-scoped error logs returned zero rows. Older deployment SIGTERM lines were from the prior container being retired during rollout, not a new deployment failure.

## Post-merge verification — PR #601

- PR #601 merged as `76daf0320976b6486c7ce960146d572c80762493`.
- Five raw ZIP archives are removed from the current main tree (about 74.7 MB of compressed working-tree content).
- Whole-repository source audit and all six JVM shards passed on the PR head. The separate OmniRoute runtime-preparation job was still running when merged; no Android source changed.
- Historical Git blobs, public forks, and caches remain. No history rewrite or erasure is claimed.

## Post-merge verification — PR #599

- PR #599 merged as `3b62ae99b3fd85b13515318dfacd0ddb6e8c3fc1`.
- The physical acceptance runbook now points to the production-signed candidate from source `4a04b8a7`, versionName `1.0.3191`, versionCode `4191`, APK SHA-256 `6742897f...`.
- The runbook explicitly says this candidate has not been published as a GitHub Release and that physical tablet acceptance remains outstanding.
- Source audit, all JVM shards, runtime preparation and debug APK passed on the documentation PR; disposable emulator instrumentation was still running when merged. No Android source changed.

## Builder zero-cloud policy port refreshed

- PR #602 was closed as stale-base superseded.
- PR #603 is the current-main port after PRs #599–#601: https://github.com/mhw77655-hue/Friday/pull/603
- Exact-head build #52024101589 was queued at ledger update. No merge yet.

- PR #603's new zero-cloud regression test was also executed in an isolated local Python unittest harness: 3 tests passed, 0 failed. Exact-head GitHub CI remains the required repository verification.

- Post-merge `fetch_file` checks for all five removed archive paths on `main` returned 404; confirmed absent from current tree. Historical blobs remain as stated.

- Final exact-head build run #8574 for PR #599 completed SUCCESS after merge; the disposable Android phone-twin instrumentation and debug APK packaging both passed. This remains CI-only evidence and does not replace physical tablet acceptance.

- Post-deploy `diagnostics.status` engineering command completed successfully through the existing Live Control connector. The update channel still reports installed versionCode 2590 and no staged candidate; no install or device mutation was performed.

## Additional dependency security finding

- Live Control v2's CI log showed one low advisory: `hono@4.13.23`, fixed in `4.13.26` (GHSA-fchq-xxfc-3c5m / CVE-2026-154431). It affects AWS Lambda adapter Host/path construction; this service does not use that adapter, so direct exposure is limited, but the known vulnerable transitive package is unnecessary.
- PR #604 pins the sole locked Hono copy to 4.13.26, updates the verified package integrity, and raises the audit threshold from critical to low: https://github.com/mhw77655-hue/Friday/pull/604
- Exact-head Live Control v2 workflow #777 and full build #8579 were queued/running at ledger update. No merge or deploy yet.
- Sources: Hono 4.13.26 release note and GHSA/CVE details: https://github.com/honojs/hono/releases/tag/v4.13.26 and https://github.com/advisories/GHSA-fchq-xxfc-3c5m

- PR #604 service workflow #777 reached `npm audit --audit-level=low`: `found 0 vulnerabilities`; `npm ci` and `npm run check` passed. `npm test` was still running at this ledger update.

## Post-merge verification — PR #604 dependency security

- PR #604 merged as `eb6ac19e722c21a3fe0e3af86d0fb8a4e5deade7`.
- Exact-head Live Control v2 workflow #777 passed: `npm ci`, `npm audit --audit-level=low` reported **0 vulnerabilities**, syntax check passed, and all 92 Node tests passed, 0 failed, 0 skipped.
- Railway deployment `aa6c2f6a-1fe0-47a5-b68e-fe5cacc07103` was BUILDING at this ledger update; production verification remains pending.

- Railway Hono-patched deployment `aa6c2f6a-1fe0-47a5-b68e-fe5cacc07103` reached SUCCESS; startup logged `Friday Live Control v2 listening on port 8080`; deployment-scoped error log query returned zero rows. Post-deploy live phone status remains connected/enrolled/not revoked with a fresh snapshot, and `diagnostics.status` completed through the existing connector. Phone remains at 1.0.1590; no device install performed.

- Re-read all 18 current `.github/workflows/*.yml` files for hosted inference/provider endpoints. Only `opencode-builder.yml` contains the OVH/OpenCode hosted inference route; PR #603 removes it. Other matches were identifiers/docs about model inference, not network calls to a hosted model provider. This is a workflow-directory scan, not a whole-repository secret scan.

- PR #603 candidate was re-read on its exact branch: hosted agent has `if: ${{ false }}`, `policy_notice` remains, no OVH endpoint/proxy strings remain, and both obsolete proxy files are absent. This structural check and the isolated 3/3 Python regression harness pass; exact-head source-audit CI is still running.

## Post-merge verification — PR #603 zero-cloud Builder policy

- PR #603 merged as `387b79cafa4fa18b6aa4a1fda0f32f6ef208981e`.
- Main no longer contains the OVH/OpenCode hosted inference workflow or proxy. GitHub Actions remains available for source validation/build/test execution only; it is not an LLM inference provider.
- Exact-head run #8578: all six JVM shards passed, embedded runtime preparation passed, and the debug job's all-workflow lint passed. The whole-repository source audit, debug APK build and disposable instrumentation were still in progress at merge; do not claim those finished.
- The zero-cloud policy test passed in the isolated local harness (3/3) and exact branch structure was checked. Post-merge mainline build is required for final verification.
- Builder remains honestly BLOCKED until an admitted on-device model/execution path exists; disabling hosted inference is policy enforcement, not an autonomous Builder implementation.

## CI completion follow-up

- PR #600 full build run #8575 completed SUCCESS after merge.
- PR #601 full build run #8576 completed SUCCESS after merge.
- PR #599 full build run #8574 completed SUCCESS.
- PR #603 exact-head run #8578 remained in progress after merge; mainline build run #8581 was queued on commit `387b79ca`.
- PR #604's mainline build run #8580 was still in progress; its Live Control service-specific workflow and Railway deployment were already verified successful.

- Post-merge main verification for PR #603: `opencode-builder.yml` has the hosted agent hard-disabled, the OVH endpoint and proxy references are absent, and both old proxy files are absent from main.

- PR #581 supervisor consultation candidate is stacked on base branch `feat/business-site-artifacts-20261223`, not main, and remains draft. It implements bounded ChatGPT/Claude consultation but is not an independently mergeable council implementation; Gemini consumer-app participation is not implemented. The underlying business-artifact base PR #556 is also unmerged. This remains outside the completed cloud hardening slice.

- PR #603 exact-head run #8578 source-audit job completed SUCCESS. The new zero-cloud Builder policy regression suite ran 3 tests, all passed; existing source-trace suite ran 10 tests, all passed. All six JVM shards, runtime preparation and aggregate JVM evidence passed. Only disposable Android instrumentation and debug APK build remained in progress; no Android source changed.

- PR #603 run #8578 debug job has now completed the debug APK build and `Lint all GitHub Actions workflows` successfully; Android Lint and focused regression tests were still running. Disposable phone-twin app/instrumentation APKs built; the AArch64 worker build was in progress before emulator boot. Mainline build #8581 is running for merged commit `387b79ca`.

## Live capability declaration after cloud deployments

The packaged capability manifest received from the connected phone still declares:
- `cloud_reasoning_provider_configured=false`.
- `offline_model_installed_and_loaded=false`.
- `chatgpt_mcp_task_proposal_ingress=false` and `chatgpt_mcp_task_status_query=false`.
- `physical_device_install_verified=false`.
- `claude_companion_mcp_tools=true`, but this does not prove Claude OAuth/consumer-chat acceptance.
- `arbitrary_android_source_rebuild=false` and `autonomous_native_apk_replacement=false`.

This is a packaged source declaration, not runtime proof. It confirms the cloud service fixes did not magically activate cloud reasoning, consumer ChatGPT/Claude relay, local inference, or physical install acceptance. The objective ledger remains runtime-owned; no safe typed operation to rewrite its objective/evidence records was exposed in the read-only capability/status interface.

## Updated mainline baseline

- Current main after the cloud hardening merges: `387b79cafa4fa18b6aa4a1fda0f32f6ef208981e` (PR #603). Earlier source commit `4a04b8a7...` remains the signed APK candidate's Android source baseline.
- Latest production Live Control service commit: `eb6ac19e722c21a3fe0e3af86d0fb8a4e5deade7` (PR #604), deployed successfully as `aa6c2f6a-1fe0-47a5-b68e-fe5cacc07103`.

- Mainline build #8580 (PR #604 merge) was automatically cancelled by the repository's stale-run control when the newer main commit from PR #603 arrived. Mainline build #8581 is the current combined verification run for all cloud-side merges.

## Whole-repository audit artifact interpretation — run #8578

Downloaded and inspected artifact `friday-whole-repository-source-audit` (ID `17942880051`):
- 1,325 tracked code/config files and 237,386 lines inventoried.
- 660 production Kotlin files passed through the whole-file static vision audit.
- 42 Python files syntax-compiled; 8 shell scripts syntax-checked.
- Main heuristic report: 353 deviations, 639 observations, **0 model calls**.
- Self-audit of `.ralph/audit.py`: 7 deviations, 6 observations, **0 model calls**.
- Test mapping: 242 filename-matched sources, 264 lexical references, 154 with no candidate test mapping. This is explicitly heuristic, not executed coverage.

These 353 findings are NOT 353 confirmed bugs. Breakdown: 238 `named_wire` (mostly constructor dependency injection), 67 `flat_threshold` (includes intentional security/format bounds such as AES-GCM IV size), 32 `fixed_classification` (many finite state enums), and 16 `meaning_arbiter` (named planners/policies/resolvers). The scanner itself states it cannot resolve imports, call graphs or reachability and cannot distinguish appropriate fixed security contracts from undesirable hard-coded behavior. Treat them as a triage backlog, not a pass/fail defect count. Do not mass-edit them.

- PR #603 exact-head run #8578 `debug-apk` job completed SUCCESS, including all-workflow lint, debug APK packaging, Android Lint, focused regression suites, authorization mutant test, and disposable CI release-variant verification. Disposable Android phone-twin instrumentation remained in progress; mainline run #8581 is the combined post-merge build.

- Mainline build #8581 on commit `387b79ca`: all six JVM shards have completed SUCCESS; aggregate JVM evidence is queued; runtime preparation and whole-repository audit are still running. This is the post-merge combined build for the cloud-side changes.

## Claude GitHub capability gap — implementation candidate

- Confirmed source limitation: Claude's typed GitHub tool set exposed selected operations only; the on-device client had no generic repository REST operation.
- Added `claude.github.api` to PR #556. It executes relative GitHub REST endpoints beneath an owner-approved repository, using the encrypted on-device credential. The credential is not returned to Claude.
- Added method/path/query/body validation, path traversal and encoded-path rejection, bounded request/response sizes, independent read/write consent, and a separate workflow-write grant for Actions, Git database and workflow-file mutations.
- Direct PR merges and release publication remain owner-controlled. Account/org-wide GitHub APIs and GraphQL are not yet included.
- Added Android policy tests and Node MCP contract tests. **Not yet CI-verified:** the latest PR head is `7d63dede6e40d5e12ce97e12052adb8a7bf51ea8`; no Actions run was returned for that head. The latest branch Actions records are still from 2026-12-24. No live Claude `tools/list` or `tools/call` verification has been performed.
- Current mainline build #8581: six JVM shards and aggregate JVM evidence passed; embedded runtime preparation and whole-repository audit remain in progress at latest check. This run predates the Claude GitHub gateway changes and cannot verify them.
- Implementation spec: `docs/FRIDAY_CLAUDE_GITHUB_CAPABILITY_GATEWAY.md` on the PR #556 branch.
