# Friday coverage ledger — 2026-12-28

> **Checkpoint only; not a completed audit.** This ledger is on the dedicated audit branch `audit/coverage-2026-12-28` and must never be merged to main. FOUND does not mean examined or accepted.

## Repository
| Item | Status | Evidence |
|---|---|---|
| Repository/default branch | EXAMINED | `mhw77655-hue/Friday`, default `main`; connector has admin/push access. |
| Main HEAD | EXAMINED | `1089f2c649b0637c003c4c1fb4f480a6a27c7fe5` at checkpoint. |
| Repository size | FOUND | GitHub metadata: 235,393 KB; history bloat not examined. |
| Open PR inventory | FOUND / PARTIAL | Open PR list fetched; selected PRs inspected below. Full diffs/reviews/comments not examined. |
| Issues | FOUND / PARTIAL | Recent issue list fetched; #609, #611, #614, #616, #617 examined. Full issue/comment inventory not examined. |
| Branches | NOT EXAMINED | Full pagination and commit graph not completed. |
| Releases/assets/signatures | NOT EXAMINED | Full inventory, digests, signer and provenance not completed. |
| Workflows/runs/artifacts | PARTIAL | Main build, Live Control v2, REA and signing surfaced; all workflow files/history/artifacts not examined. |
| Directories/modules/packages | NOT EXAMINED | Recursive tree fetched for selected paths; no complete purpose/reachability audit. |
| Dependencies/licenses/SBOM | NOT EXAMINED | Full dependency, license and vulnerability inventory not completed. |
| Tests | PARTIAL | Selected JVM/instrumentation suites examined through exact run results; all assertions/mutation sensitivity not examined. |

## Selected PRs
| Item | Status | Evidence / limitation |
|---|---|---|
| #637 OmniRoute 3.8.56 | EXAMINED / MERGED | Merged 2026-12-28; exact-head build 52347040687 passed including instrumentation. Physical phone inference acceptance not done. |
| #644 ChatGPT Obsidian gateway | EXAMINED / MERGED | Merged 2026-12-28; Live Control and Android runs 52347887345 / 52347887335 passed. Permissions default OFF; installed-device vault acceptance not done. |
| #636 tablet apps as REA targets | EXAMINED / MERGED | Merged as `46c6e073b3fd1fbff762e0d7bcd686dda30fbfd0`; exact-head run 52266619190 passed. Plan clarification only, not physical acceptance. |
| #642 observable completion traces | EXAMINED / MERGED | Merged as `9f598c1171407ae5e34120691bd0d0a8682a355f`; exact-head CI 52342477165 passed. No hidden chain-of-thought or training-quality claim. |
| #640 first-tap diagnostics | EXAMINED / OPEN | Exact-head run 52325059543 passed; test-only diagnostics, not a production fix. |
| #643 integrated plan checkpoint | FOUND / OPEN | Exact-head run 52354028588 was still running at last inspection; post-merge reconciliation required. |
| #645 business policy/media path | FOUND / OPEN | Main-based candidate; exact-head run 52357252332 in progress at last inspection. |
| #579 outbound consent enforcement | FOUND / NOT INTEGRATED | Stacked on stale feature base; patch hunks do not apply to current main. Must be deliberately rebased, not wholesale copied. |
| #577 static-site QA | FOUND / NOT INTEGRATED | Candidate CI passed on feature branch; exact-main verification not established. |
| #556 Claude GitHub expansion | FOUND / NOT ACCEPTED | Diverged candidate; issue #615 scopes missing installed capabilities. Do not merge wholesale. |
| #523 Q8_0 memory accounting | FOUND / HARD HOLD | Do not merge until the undercount is corrected and independently verified. |

## Live phone
| Item | Status | Evidence |
|---|---|---|
| Live Control | EXAMINED | Connected, enrolled, not revoked; fresh snapshot. |
| Installed app | EXAMINED | 1.0.1590 / versionCode 2590; source `1945e651b43ad4313b62819d86d6bab6286af1b9`, behind main. |
| Current main installed | NOT ACCEPTED | No current-main installation verified; no install performed in this audit. |
| Model runtime | EXAMINED | Active provider HEURISTIC; no neural model handle loaded. |
| Model admission | EXAMINED | Qwen3 0.6B: resident estimate 428 MB / required 2,507 MB. Qwen3.5 2B: 1,447 MB / required 3,526 MB. Both blocked. |
| Resources | EXAMINED | ActivityManager available ~1,907 MB; Shizuku/kernel MemAvailable ~1,342 MB; thermal level 2; CPU ~57.5%; battery 61%, charging; no recent OOM kills. |
| Voice | EXAMINED | Voice host BOUND/state READY; English and Arabic recognizer checks CHECK_ERROR; STT failure count 13. Egyptian Arabic quality not verified. |
| Process exits | EXAMINED | Five historical NATIVE_CRASH records (voice 1, OmniRoute 4); PSS/RSS zero; no tombstones/backtraces/historical source SHA. |
| Builder | EXAMINED | BLOCKED; no eligible no-additional-payment cloud resource; six queued parent objectives. |
| Objective ledger | EXAMINED | 7 objectives, 9 phases, 71 tasks; multiple stale/blocked tasks; end-to-end repair not proven. |
| Tablet physical status | NOT EXAMINED | Installed phone predates remote-tablet handler (#611). No tablet mutation or repeated failed status call; pairing/cert pin/app scopes/Tab A7 acceptance unknown. |

## Issue evidence updated
- #609: fresh resource/model admission evidence.
- #611: installed phone still predates tablet handler; no tablet mutation attempted.
- #614: fresh process-exit and voice lifecycle evidence; no root cause asserted.
- #616: trace/learning boundary; specialist training and held-out evaluation remain unproven.
- #617: integration checkpoint with merged PRs #636, #637, #642, #644 and candidate #645.

## Remaining NOT EXAMINED
1. Every branch; full issue/PR/comment/review inventory; all commit history.
2. Every release, artifact, signature, checksum, SBOM and expiry.
3. Every workflow file, enablement state, run/job/step history, flakiness, durations and artifacts.
4. Every source module/package, production entry point and reachability graph.
5. Every test's assertions and mutation sensitivity; full licenses/dependency/security audit.
6. Builder/REA injected-failure lifecycle and actual authorized worker resources.
7. Claude/Gemini/Antigravity onboarding and actor-specific OAuth/permission isolation.
8. Business end-to-end client delivery, hosting/domain deployment and maintenance.
9. Physical phone install, voice, memory, crash-free lifecycle, model load and rollback.
10. Physical Tab A7 pairing, observation, Shizuku scope, action receipts, postconditions, latency, wrong-target rate and recovery.

## Continuation rule
Update only with exact refs, SHAs, run IDs and observed outcomes. Never promote FOUND to EXAMINED without reading evidence; never promote CI-only to physical acceptance; never mark completion because a PR exists.


## 18:40 UTC continuation — 2026-12-28

| Item | Status | Evidence |
|---|---|---|
| PR #645 | CLOSED / SUPERSEDED | Closed after identical two-file change was recreated on current main as PR #648. |
| PR #646 | FOUND / OPEN | Main-based synchronized plan checkpoint, exact-head run 52359184229; JVM shards passed, source audit/runtime prep still in progress at last poll. |
| PR #647 | FOUND / OPEN | Main-based app-enforced business consent gate, exact-head run 52360102596; all six JVM shards and source audit/runtime preparation still in progress at last poll. |
| PR #648 | FOUND / OPEN | Main-based business operator consent/preview and absolute media-path fix, exact-head run 52360209318 queued/in progress at last poll. |
| Main push after #636 | FOUND / PARTIAL | Main SHA `46c6e073b3fd1fbff762e0d7bcd686dda30fbfd0`; run 52358128464 had all six JVM shards, source audit and runtime preparation passed; debug APK and instrumented phone twin queued. |
| PR #579 | FOUND / SUPERSEDED CANDIDATE | Its old feature-base patch did not apply cleanly to current main. New focused implementation in #647 is the current candidate; do not merge #579 wholesale. |

### Additional implementation evidence

- PR #647 adds SQLite schema v3 contact authorization, prior-consent timestamp, evidence references, owner attestation, per-channel allowlist, revocation, database-level draft denial, recheck before external-app opening, UI controls and Claude snapshot reporting. Instrumentation covers denial, revocation, migration and Claude path. No CI result yet.
- PR #648 is based on main SHA `46c6e073b3fd1fbff762e0d7bcd686dda30fbfd0`; it carries the business operator policy and media path fix after #636 advanced main.
- The previous #645 branch is closed to avoid duplicate stale-base changes.

All these PRs remain source candidates until exact-head CI is green and review is complete. No physical phone/tablet acceptance or signed production release has been established.
