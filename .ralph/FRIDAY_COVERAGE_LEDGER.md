# Friday full coverage ledger

**Audit branch:** `audit/friday-full-coverage-20261221`  
**Baseline date:** 2026-12-21  
**Status:** PARTIAL — this is an initial evidence ledger, not a completed whole-repository audit. Do not report Friday as fully audited.

## Authoritative baseline

- Repository: `mhw77655-hue/Friday`
- Current `main` SHA at ledger creation: `f76a0fb2691575b0096259492c15f3cb9f031407`
- Active release candidate: [PR #530](https://github.com/mhw77655-hue/Friday/pull/530), head `f0c88a147fac19a558c35f5c85f5272db455b490`, 21 changed files, open and not merged.
- Stacked implementation PRs #531, #532 and #533 were merged into PR #530's feature branch; they are not mainline releases.
- Separate business-skill PR #529 remains open/draft with exactly one changed file. It is deferred until the signed app update is installed; its byte-for-byte source/target comparison and phone import tests are not yet complete.
- PR #523 remains open/draft and must not be merged while its memory accounting under-counts.
- Live phone: version `1.0.1516`, versionCode `2516`, source revision `8d4d127ff443ea2ead08c17008d1226f9a953bfb`. Its current app capability manifest is version 4, hash `f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3`; `runtime_availability_verified=false`. It has not received the current release candidate.
- Live Control v2 Railway service: `friday-live-control-v2`, production environment, source `main`; latest observed successful deployment `3a42aa34-0cd7-4f84-8fe0-7669129a5048` at `2026-12-21T04:02:50Z`. The PR service changes are not deployed yet; the existing service watches `services/friday-live-control-v2/**` on main.
- Expected Claude v5 MCP manifest hash in PR #530: `8b20ec6e2e82402b7b6d104bef3c0f5e6d44ffde784e63d03ef66c076bbdf59b` (argument-contract version 3). It is covered by matching service and Android policy tests, but the live backend manifest has not yet been verified against it.
- No signed candidate from PR #530 has been produced or installed. `release.yml` automatically builds a production-signed candidate after a successful mainline `build` workflow, but keeps `publish_release=false`; publishing to GitHub Releases is owner-dispatched. The connected GitHub tools do not expose workflow dispatch, so publication cannot be triggered from this session. Do not bypass signing or install a debug APK.

## CI inventory artifact examined (run #50767534706)

The source-audit artifact was downloaded and inspected, not merely inventoried:
- Artifact `friday-whole-repository-source-audit`, artifact ID `17423023793`, 123,190 compressed bytes; archive contains seven files: main audit JSON/Markdown, self-audit JSON/Markdown, source inventory TSV, source-test map TSV and summary.
- Tracked code/config inventory: **1,225 files / 221,993 lines**.
- Production Kotlin whole-file vision scan: **637 files**.
- Python syntax compile: **43 files**; shell syntax checks: **8 scripts**.
- Main vision report: **342 deviations / 616 observations / 0 model calls**. Breakdown: 238 `named_wire`, 60 `flat_threshold`, 32 `fixed_classification`, 12 `meaning_arbiter`.
- Auditor self-audit: **7 deviations / 6 observations** in `.ralph/audit.py`; it flags fixed numeric checks (six uses of 2 and one of 8). The report itself says it is a text scan, not semantic/call-graph proof.
- The source-test candidate map lists 637 production Kotlin files: 260 `symbol-reference`, 230 `filename`, **147 unmapped**. It explicitly warns candidate mapping is not execution coverage. No execution coverage can be inferred from this table.
- The 342 main-report deviations are heuristic findings against `VISION.md` Section 13, not verified defects. They include dependency-injection names, constants/limits and enum classifications; each must be reviewed against Section 4 and actual production call paths before changing code. The report says Section 12 (known deviations) was not read by the scan; no automatic remediation is justified.
- This artifact proves the CI inventory and scan ran, but does not mean all 1,225 files, tests, build modules, dependencies, plans or runtime call paths have been manually audited.

## Updated live phone / backend mismatch

- Phone snapshot is fresh and connected/enrolled; still app `1.0.1516`, versionCode `2516`, source `8d4d127ff443ea2ead08c17008d1226f9a953bfb`.
- Live app capability manifest remains v4, hash `f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3`, source revision still `8d4d127ff443ea2ead08c17008d1226f9a953bfb`; expected new Claude v5 inventory manifest has not reached the phone/backend.
- Live capability says `runtime_availability_verified=false`, while inspection snapshot reports `MODEL_READY` and `SERVICE_READY`; its own semantics say those indicate model-tier/activation availability, not proof of a loaded model. Treat this as unresolved; no end-to-end generation test was run.
- Snapshot newly confirms Android API 34, available memory 2,619,699,200 bytes and storage 3,114,295,296 bytes. Speech-recognition checks for en-US and ar-EG both return `CHECK_ERROR`; STT failure count is 13 with last code `PLATFORM_RECOGNIZER_ERROR`. This is a measured failure signal, not yet a diagnosed cause. Voice runtime reports host/state readiness only, not end-to-end audio quality.
- Snapshot says three GGUF files in the verified catalog-plus-private-vault inventory (one catalog and two imported files), but this does not prove model generation health.
- The live Railway production service is still on main with last observed successful deployment `3a42aa34-0cd7-4f84-8fe0-7669129a5048`; it has not deployed PR #530's v5 manifest.

## Updates after baseline

- PR #534 (head `af0ea22fe51799420906e2057850e204c6b5765d`, five files) was opened as a documentation/objective-only follow-up stacked on PR #530. It requires Claude to flag the live runtime evidence mismatch (`MODEL_READY`/`SERVICE_READY` versus `runtime_availability_verified=false`) and require a real generation test before claiming end-to-end runtime health. It is not merged or CI-verified.
- The final expanded Android run #50767534706 has all six JVM shards and aggregate JVM evidence passing; the embedded runtime preparation and whole-repository source inventory jobs are still running. The final v3 Live Control v2 service run #50767534698 passed 60 tests.

## Verified evidence so far

| Area | Evidence | Current result |
|---|---|---|
| Initial Claude screen compile repair | [PR #530 run #50758855786](https://github.com/mhw77655-hue/Friday/actions/runs/50758855786) | Passed: six JVM shards, source audit, debug APK, instrumented phone-twin and aggregate gates. |
| Combined inventory v2 service tests | [Run #50763733453](https://github.com/mhw77655-hue/Friday/actions/runs/50763733453) | Passed: `npm run check`, 60 tests, 0 failures. This run predates the v3 commit-history extension. |
| Combined inventory v2 Android verification | [Run #50763733398](https://github.com/mhw77655-hue/Friday/actions/runs/50763733398) | Passed: six JVM shards, source audit, debug APK and instrumented phone-twin. This run predates PR #533's updater-state and repository-metadata additions. |
| Final expanded v3 service tests | [Run #50767534698](https://github.com/mhw77655-hue/Friday/actions/runs/50767534698) | Passed: `npm run check`, 60 tests, 0 failures. Includes v3 inventory contract/hash tests. Node dependency deprecation warnings were emitted; they were not test failures. |
| Final expanded v3 Android verification | [Run #50767534706](https://github.com/mhw77655-hue/Friday/actions/runs/50767534706) | In progress at ledger creation; inspect the final conclusion before changing this entry. |
| Phone inspection snapshot | Live `friday_inspection_snapshot` | Captured app identity, readiness and privacy-minimised counters; no conversation content, tokens, memory, screen contents, transcripts or raw failure messages were returned. |
| Repository delivery plan | `.ralph/FRIDAY_DELIVERY_PLAN.md` and APK-bundled copy | Relevant sections inspected and a new section 51 added on the feature branch. Both copies were synchronized byte-for-byte. The entire 5,335-line plan has not been manually reviewed in full in this session. |
| Build plan | `.ralph/FRIDAY_BUILD_PLAN.md` | Read; it points to the canonical delivery plan. |
| Existing objective ledger | Repository tree search for ledger/objective filenames | No pre-existing objective-ledger file was found. A new focused objective exists at `.ralph/CLAUDE_FULL_INSPECTION_OBJECTIVE.md`; do not treat it as a complete repo-wide ledger. |

## CI maintenance finding

- The current Android workflow logs emit GitHub runner warnings that several pinned actions target Node.js 20 and are being forced to run on Node.js 24 (`actions/checkout@v4`, `actions/setup-node@v4`, `actions/upload-artifact@v4`, and in other jobs `actions/cache@v4`, `actions/download-artifact@v4`, `actions/setup-go@v5`, `actions/setup-java@v4`, `actions/setup-python@v5`). These are warnings, not the cause of a test failure. The action-version migration has not been executed; include it in the full audit's CI maintenance findings.

## Phone baseline observations

These are indicators, not diagnosed root causes:

- Network, battery, Shizuku, microphone permission, speech-recognition service, voice host and inference runtime reported ready in the snapshot.
- The inspection snapshot reported `MODEL_READY` / `SERVICE_READY`, with one active model and the native inference library present; however, the separate app capability response reports `runtime_availability_verified=false`. Treat this as an unresolved evidence mismatch, not proof of runtime health.
- Snapshot counters: 144 general events, 15 failures, 115 voice-turn events and 13 STT failures. Last STT failure code: `PLATFORM_RECOGNIZER_ERROR`.
- Voice-turn stage counters include 8 empty recognition results, 5 final transcripts, 4 accepted turns, 7 TTS starts/completions and 4 delivered replies.
- These counters require the full diagnostics/failure/event surfaces to be inspected before attributing a cause. No raw transcripts or failure messages were exposed by the snapshot.
- The command queue reported 0 pending, 1,904 completed, 0 quarantined, and ledger integrity `VERIFIED`.

## Coverage ledger

Legend: **FOUND** = existence verified; **EXAMINED** = evidence reviewed to the stated extent; **NOT EXAMINED** = no complete evidence yet. Partial review is explicitly labelled.

| Inventory area | Status | Evidence / gap |
|---|---|---|
| Main branch | FOUND / PARTIAL | Current SHA recorded above; all branches have not been enumerated. |
| All branches | NOT EXAMINED | Full paginated inventory has not yet been run through the installed Claude connection. |
| PRs #523, #529, #530, #531, #532, #533 | FOUND / PARTIAL | States and changed-file counts checked. All other open/closed PRs and discussions remain unexamined. |
| All issues (open and closed) | NOT EXAMINED | No exhaustive paginated inventory yet. |
| Issue comments, PR conversation comments, reviews and inline review comments | NOT EXAMINED | No exhaustive per-issue/per-PR pagination yet. |
| Commit comments | NOT EXAMINED | No exhaustive inventory yet. |
| Full repository commit history | NOT EXAMINED | New paginated `commits` resource is in PR #530 but has not yet been exercised with the live Friday credential. |
| Releases and release assets | NOT EXAMINED | No complete release inventory or signature verification yet. |
| Workflows | FOUND / PARTIAL | `.github/workflows/build.yml`, `release.yml` and `friday-live-control-v2.yml` inspected. All workflow files have not been enumerated. |
| Workflow runs, jobs, steps and logs | FOUND / PARTIAL | Relevant PR #530 runs inspected; all recent runs for every workflow have not been enumerated. |
| Workflow artifacts | FOUND / PARTIAL | Build workflow artifact behavior inspected. Complete artifact inventory and run/head-SHA matching remain pending. |
| Artifact ZIP contents | NOT EXAMINED / UNSUPPORTED | Claude's current GitHub surface inventories artifact metadata but does not download artifact ZIP contents. Mark contents not examined unless a supported text report is available. |
| Repository tree and every directory/file | NOT EXAMINED | Only relevant paths have been inspected. The full paginated tree and all files remain to be covered. |
| Repository size, license and lifecycle metadata | FOUND / NOT LIVE-VERIFIED | New `claude.github.status` fields are implemented and tested, but not yet exercised on the phone with Friday's actual credential. |
| Dependency versions and licenses | NOT EXAMINED | No complete Gradle/npm/native dependency and license inventory yet. |
| Other repositories, Spaces and services | FOUND / PARTIAL | Existing Railway Live Control v2 service identified. Other referenced services/repositories have not been enumerated or checked. |
| Canonical delivery plan | FOUND / PARTIAL | Relevant sections 12, 50 and new 51 reviewed; entire plan not manually reviewed. APK-bundled copy synchronized on PR branch. |
| Other plans/specs/objectives | NOT EXAMINED | Only the build-plan pointer and focused inspection objective reviewed. |
| Existing objective ledger | NOT FOUND | No existing ledger file found by filename search; the new objective file is not a substitute for the coverage ledger. |
| Production modules/packages/native/build files | NOT EXAMINED | Full module-by-module inventory and production call-graph review pending. |
| Tests and test quality | FOUND / PARTIAL | Relevant forget, GitHub client, Claude policy, manifest and updater tests reviewed/added. All tests have not been enumerated or assessed for failure sensitivity/reachability. |
| Production reachability | NOT EXAMINED | No complete trace from shipped app entry points through every subsystem. |
| Live phone identity and telemetry | FOUND / PARTIAL | Version/revision/readiness/counters recorded above; detailed failure logs, process exits and event stream remain to be examined. |
| Updater state on the installed phone | NOT EXAMINED | Privacy-safe `update_channel` diagnostics are implemented in PR #533 but not installed or phone-verified. |
| Model runtime | FOUND / PARTIAL | Snapshot reports ready/loaded; end-to-end model quality, memory and battery measurements not examined. |
| Voice/STT/TTS | FOUND / PARTIAL | Readiness and aggregate counters recorded; 13 STT failures are not root-caused; end-to-end Arabic/English audio quality not verified. |
| Memory content/history | NOT EXAMINED | Intentionally not read; requires separate owner grant and explicit intent. |
| Device package inventory | NOT EXAMINED | Requires separate device-inspection grant. |
| UI snapshots/actions | NOT EXAMINED | Requires separate Friday UI grant and Android Accessibility. |
| Builder, Obsidian and other integrations | NOT EXAMINED | No complete live integration audit yet. |
| Claude OAuth/DCR handshake and actual GitHub token scopes | NOT EXAMINED | New v3 operation/resource families must be exercised on the installed phone. 401/403/404/rate-limit results must be recorded exactly. |
| Backend live manifest parity | NOT EXAMINED | New MCP manifest is not deployed to main yet; compare live manifest hash/operation list after Railway auto-deploy. |
| Signed release and in-place update | NOT EXAMINED | Release workflow not dispatched; no signed artifact or installation verified. |
| Business-operator skill | FOUND / DEFERRED | PR #529 has one changed file; source/target byte equality and phone import/list/read/replace tests are intentionally deferred until the signed update is installed. |

## Next audit actions after release installation

1. Wait for PR #530's final Android run #50767534706 to complete; inspect every job and log.
2. Merge PR #530 only if the final Android and Live Control v2 service workflows pass. Do not merge PR #523.
3. Verify Railway's existing main-branch auto-deployment succeeds and the live MCP manifest hash/operation list matches the merged source.
4. Produce a signed release only through the existing release-signing workflow. If workflow dispatch remains unavailable through the connected tools, mark the exact blocker and do not bypass it.
5. Install only as an in-place update with the existing signing certificate; never uninstall Friday or install a debug APK over the production build.
6. After installation, re-import `skills/friday-engineering/SKILL.md`, establish the Claude DCR connection and exercise every GitHub inventory resource with the actual encrypted credential.
7. Run the full Claude inspection, append all found/examined/not-examined entries to this ledger on this audit branch, and update evidence links. Keep this ledger off `main`.
8. Only after the signed update is installed, resume the separate one-file business-operator skill task and its phone tests.

**Do not mark this ledger complete until every supported page, file, test, workflow, artifact metadata record and permitted phone surface is examined or explicitly marked not examined with a reason.**
