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

## Additional CI artifacts examined

- Whole-app code trace artifact `friday-whole-app-code-trace` (artifact ID `17423443553`) was downloaded and inspected. It indexed 1,260 source files / 240,336 lines / 10,112 symbols / 11,423 unique lexical call edges, with 11,603 ambiguous call sites. It recorded zero failure-stack-frame occurrences because no failure log was supplied. Its own guardrail says it is a navigation aid, not proof of root cause; ambiguous calls remain candidate sets.
- Sentinel capability/persistence artifact `friday-sentinel-capability-inventory` (ID `17423702364`) was downloaded. Static counts: 637 production Kotlin files, 13 manifest permissions, 13 manifest components, 38 SharedPreferences stores, 0 Preferences DataStore, 0 Room databases, 2 SQLite databases, 116 app-private file path candidates, 10 WorkManager workers, 12 network hosts and 1 dynamic preference name. Static discovery does not establish runtime reachability or health.
- Python coverage artifact `friday-python-coverage` (ID `17424073786`) was downloaded. Across the measured Python files: 1,750 valid lines / 881 covered (**50.34% line coverage**) and 740 valid branches / 314 covered (**42.43% branch coverage**). Per-file line rates: `.ralph/audit.py` 41.26%, `.ralph/code_trace.py` 41.79%, `tools/friday-builder/apply_device_state_capsule.py` 53.10%, `install_apk_with_retry.py` 65.52%, `ovh_paced_proxy.py` 51.50%, `run_jvm_test_shard.py` 70.11%, `sentinel_inventory.py` 69.61%, `source_test_inventory.py` 98.15%, `wait_for_android_system.py` 64.52%. This is Python-tool coverage only, not Kotlin/Android app coverage.
- The code trace had no failure log input, so it did not trace the phone's recent ModelManager failure or native process exits. Those remain unexamined at stack/native-symbol level.

## Live read-only phone command results

The following read-only commands were run through the current installed app connection: `diagnostics.status`, `diagnostics.process_exits`, `diagnostics.failures`, `runtime.status`, `models.status`, `builder.status`, `objectives.status`, `system.graph`, `tasks.list`, and `events.observe`. The first nine returned completed responses; the event response was paginated/truncated at cursor 50 and requires continuation. Sensitive conversation, token, audio and memory content were not requested.

- `diagnostics.failures`: one recent failure: `ModelManager.load`, severity ERROR, cause `RESOURCE_EXHAUSTION`, recoverability RETRYABLE, recovery RETRY.
- `diagnostics.process_exits`: five recorded Friday process exits, all `NATIVE_CRASH`: one `:voice` and four `:omniroute`. The exit records do not include native tombstone/backtrace evidence. Do not attribute causes yet.
- `models.status`: legacy `active_provider` is `HEURISTIC` and explicitly a deterministic fallback, while the separate in-app tier projection says the resident backend handle is cached and available (`resident_loaded=true`, `loaded_semantics=backend_handle_loaded_and_available`); reasoning, voice and vision tiers are not loaded. The 0.6B catalog model is present/size-matched, but its fresh-load memory preflight is blocked. This is contradictory evidence about the active generation path; do not claim all responses are heuristic or that neural generation works until a real generated token is traced through the resident model.
- The imported Qwen3.5 2B preflight is blocked: estimated resident footprint 1,447 MB; total required memory 3,526 MB including worker allowance and Android reserve; host available memory about 2,202 MB. The 0.6B candidate is also blocked by the current 2,507 MB requirement versus about 2,181 MB host availability. The app reports 132 MB effective admission headroom after reserves. This supports the resource-exhaustion classification; it does not prove a particular low-level allocator failure.
- `runtime.status` lists no provider runtime connections; its response explicitly says it describes provider connections only, not the in-app inference backend.
- `builder.status`: planning mode `WAITING_FOR_CLOUD_RESOURCE`, zero eligible cloud resources, execution `BLOCKED`, blocker `no_cloud_builder_resource_available`. Local investigation is available but local source synthesis is disabled; no Builder work is executing.
- `objectives.status`: seven top-level objectives; A–E unassessed, F and G require reassessment. Nine milestones all require reassessment and have zero evidence refs. The assessment queue is stale-plan/blocked; B–E have retry exhaustion from rate-limited free Builder resources. This is a major delivery-system blockage, not a completed objective assessment.
- `system.graph`: 62 registered nodes, 91 edges, node list truncated; runtime availability is unverified and nodes are marked `NOT_MEASURED`. Registration is not evidence of production runtime.
- `diagnostics.status`: 10 crash records, 14 phone action trace events, 115 retained voice lifecycle events (only 40 returned), trace count unavailable, Shizuku telemetry unavailable, CPU sampling unreadable/malformed. Android ActivityManager memory reading is available; Friday PSS was 57 MB in this snapshot.
- Voice lifecycle history contains recognizer sessions, empty recognition results, some accepted turns and TTS completions; it is incomplete/truncated and does not establish audio quality. Snapshot's en-US and ar-EG recognizer checks both returned `CHECK_ERROR`; the 13 STT failures are not root-caused.
- `events.observe` returned a truncated page with `next_cursor=50`; remaining events have not yet been read. Continue with the returned cursor and preserve bounded pagination.

## PR #530 exact scope and follow-up

- PR #530 currently contains exactly 21 changed files (one app compile fix plus Claude GitHub inventory/status, privacy-safe updater state, manifest and tests, service implementation/tests, skill/docs/plan). No issue comments or submitted reviews were present at the time checked.
- PR #534 is an open follow-up stacked on PR #530, five documentation/objective files only, requiring runtime readiness cross-check and the consolidated report gate. It has a separate build run #50769959730 in progress. No comments/reviews were present at the time checked.
- Run #50767534706 remains in progress. Source inventory, embedded OmniRoute runtime preparation, all six JVM shards and aggregate JUnit evidence are complete; aggregate is **2,643 tests, 0 failures, 0 errors, 0 skipped**. `debug-apk` and disposable instrumented phone-twin remain in progress. No merge or signed update yet.

## Updated live phone / backend mismatch

- Phone snapshot is fresh and connected/enrolled; still app `1.0.1516`, versionCode `2516`, source `8d4d127ff443ea2ead08c17008d1226f9a953bfb`.
- Live app capability manifest remains v4, hash `f09c7e777a5147403fcad87f8889c28173655f8970218dd18d70da01cca3d2a3`, source revision still `8d4d127ff443ea2ead08c17008d1226f9a953bfb`; expected new Claude v5 inventory manifest has not reached the phone/backend.
- Live capability says `runtime_availability_verified=false`, while inspection snapshot reports `MODEL_READY` and `SERVICE_READY`; its own semantics say those indicate model-tier/activation availability, not proof of a loaded model. Treat this as unresolved; no end-to-end generation test was run.
- Snapshot newly confirms Android API 34, available memory 2,619,699,200 bytes and storage 3,114,295,296 bytes. Speech-recognition checks for en-US and ar-EG both return `CHECK_ERROR`; STT failure count is 13 with last code `PLATFORM_RECOGNIZER_ERROR`. This is a measured failure signal, not yet a diagnosed cause. Voice runtime reports host/state readiness only, not end-to-end audio quality.
- Snapshot says three GGUF files in the verified catalog-plus-private-vault inventory (one catalog and two imported files), but this does not prove model generation health.
- The live Railway production service is still on main with last observed successful deployment `3a42aa34-0cd7-4f84-8fe0-7669129a5048`; it has not deployed PR #530's v5 manifest.

## Full tree and public-data review

- GitHub's recursive tree for main commit `15ca9144cbbb8afe17be9e97252f87ea2e6a5ba0` returned `truncated=false`: 1,817 entries, 1,483 blobs and 334 directories. Top-level counts include `mobile/` 1,148 files, `docs/` 58, `.ralph/` 25, `services/` 20, `tools/` 38 and `vault/` 69. File contents remain largely unexamined.
- Extension distribution: 1,118 Kotlin, 177 Markdown, 43 Python, 24 JSON, 17 YAML, 13 JavaScript, 11 XML, 8 shell scripts, 7 C++, 7 MJS, 6 Java, 5 ZIP, 4 shared objects, 4 TTF, plus other formats.
- Heuristic path scan found 508 test/test-named candidates, 178 documentation candidates, 119 plan/objective/spec/ledger candidates and 35 build/config candidates. These are candidate counts, not individually reviewed test/doc counts; every candidate remains to be inspected.
- Five ZIP archives are tracked at repository root: `Friday_1_0_1463_Forensic_Report.zip` (476,146 bytes) and four generically named screenshot bundles (19,919,741; 20,007,039; 15,071,923; 19,677,866 bytes), totaling 75,152,715 bytes (~75.2 MB / 71.7 MiB). Central-directory metadata was inspected without opening images: `New Folder 1.zip` contains 57 JPGs, `New Folder 2.zip` 62 JPGs, `New Folder 3.zip` 49 JPGs, and `New folder.zip` 67 JPGs, all timestamped 2026-12-12. The forensic report ZIP contains JSON, Markdown, PNG and XML evidence. Image/report contents were not visually reviewed and their privacy classification remains unresolved. The root also contains a 21,418,918-byte PDF. This is a material repository-size/history-bloat and public screenshot-exposure lead, not yet a confirmed removable artifact.
- Four historical device diagnostic JSON exports were inspected for obvious credential patterns, emails, phone-number-like strings, and privacy flags. No credential/token pattern or email was found. The phone-number regex hits were storage-byte counters, not contact numbers. Their declared privacy flags say no location, unique device identifiers, accounts/contacts, messages/transcripts, notifications/screen content or credentials; the exports still disclose device model/code, Android release, app version, subsystem state and historical event/failure telemetry. Treat as public operational metadata exposure; no files were changed.
- The public `vault/` tree and other root diagnostic/report archives have only been inventoried by path/size, not content-reviewed. No claim is made that the public repository contains no personal or sensitive data.
- Issue #76 is still open and records that a prior private owner archive named `New folder.zip` was deleted from the current tree in commit `6919df8...`, but historical Git-object purge was not completed. A new, different blob at the same path was uploaded on 2026-12-11 (commit `755d7d87...`, blob SHA `e5afae1...`); its ZIP central directory shows 67 timestamped JPG screenshots, not the old archive bytes. The three `New Folder 1/2/3.zip` screenshot bundles were uploaded minutes earlier on 2026-12-11. This same-path reupload plus public screenshot bundles is a privacy review warning. The historical old blob remains a separately documented history-purge gap; no rewrite was attempted.

## Verified inventory counts and latest state (2026-12-21)

- Repository metadata: 236,024 KiB GitHub-reported repository size; default branch `main`; public, unarchived; `open_issues_count=59` (GitHub's repository counter includes open PRs); issue search returned 46 open issues and 11 closed issues; PR search returned 13 open and 465 closed PRs; created 2026-09-18.
- Branches: 337 branch records enumerated across six API pages. Branch names/heads were returned; individual branch histories and protection/CI status have not all been examined.
- Pull requests: 478 all-state PR records enumerated across five pages. Only the explicitly listed recent PRs were examined in detail; the other PR bodies, diffs, comments, reviews and merge checks remain unexamined.
- Issues: GitHub issue search returned 57 issue records (57 items fetched). Issue bodies/comments were not all read.
- Releases: 89 release records fetched; each visible release had three assets named `app-release.apk`, `friday-release-metadata.json` and `friday.apk.sha256`. APK bytes/signatures/metadata for all releases have not been verified.
- Workflows: 17 workflow files found in `.github/workflows`; only the build, release, Live Control v2 and Arabic-textbook workflows were examined in detail.
- Actions artifacts: GitHub reports 11,087 artifacts. First 100 metadata records fetched; remaining 10,987 metadata records not examined. Artifact ZIP contents are unsupported by the current connector and remain not examined.
- Commit history: first 100 commit records fetched; older history not enumerated.
- Source audit from run #50767534706: 637 production Kotlin files were processed by the automated whole-file audit; 342 deviations and 616 observations were reported for the app audit, plus 7 deviations and 6 observations for the audit script itself. The audit reported **0 model calls**, so this is a static/heuristic scan, not semantic review by an AI or proof every finding is a bug. The report ZIP is artifact ID `17423023793` (123,190 bytes); contents are not accessible through this GitHub connector. The output log also reported 8 shell scripts syntax-checked. Tracked code/config file and line totals were generated into the artifact but not visible in the retrieved log.
- PR #530 merged to main as `15ca9144cbbb8afe17be9e97252f87ea2e6a5ba0` after its Android run #50767534706 and service run #50767534698 both succeeded. Android run included six JVM shards, embedded OmniRoute runtime preparation, source audit, debug APK and instrumented disposable phone twin.
- PR #534 was closed without merge because retargeting its stacked branch to main made it include the already-merged PR #530 diff. Clean five-file replacement PR #535 is open, head `97c816b820c661097459f271f781a0a710a4dc67`; its build run #50781230797 is in progress.
- Mainline build run #50781102184 is in progress on the merge commit. Live Control v2 workflow run #50781102191 succeeded. Railway deployment `4b23ee26-5218-4d18-9d92-35805cded431` is SUCCESS and environment health reports 1/1 replica online, zero warnings/criticals and zero recent deployment failures. Logs confirm the process started and listened on port 8080. HTTP telemetry shows recent MCP POSTs to `/mcp` with 200/202 responses and some 400 responses; request bodies are not exposed, so the 400s are not diagnosed. Live manifest hash/operation parity remains unverified.
- Phone: latest `friday_live_status` reports `connected=false`, `enrolled=true`, `revoked=false`. A read-only engineering command returned “Friday is not connected to Live Control v2. No command was sent.” A later snapshot request returned “No enrolled Friday device is available.” Thus current phone diagnostics, update state, and runtime generation checks are **not run**. Earlier status had been connected, so connectivity is intermittent; do not assume the phone is currently reachable.
- Signed release: `release.yml` automatically runs after a successful main-branch build, checks the five permanent `FRIDAY_RELEASE_*` secrets, and builds a production-signed candidate with publication disabled by default. No signed candidate for this merge has yet been observed; wait for the current mainline build and its downstream release workflow. Never promote a debug APK.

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

## Additional phone inspection pagination gap

- The existing `tasks.list` implementation silently returns only `takeLast(MAX_TASK_RESULTS)` (25) inbox entries and does not return the full inbox count or continuation cursor. It labels scope as local inbox entries only, but cannot prove all entries were inspected. Extend it with bounded offset/page pagination and explicit `total_count`/`has_more`, or report the omitted count as not examined.
- `system.graph` caps at 100 nodes/edges and explicitly reports truncation; the current phone reports 62 nodes and 91 edges, so the current snapshot fits, but future larger graphs would need continuation.
- `diagnostics.trace` exports at most 32 recent spans per request from a per-process ring; it is privacy-safe but not a full history export. Use repeated process-specific reads only if a cursor is added; otherwise record that only the most recent 32 per process were examined.
- `diagnostics.failures` is intentionally restricted to the bounded in-memory recent-failure ring and omits free-form exception text because it can contain prompts, paths or personal data. Keep that boundary; use the safe runtime trace for source locations/stack frames instead.

## New inspection-surface gaps found during PR review

- The phone already implements a bounded, privacy-minimised `diagnostics.trace` operation. It exports operation/component IDs, outcomes, duration, process/thread, validated Friday source locations, up to four Friday stack frames, and optional memory samples; prompts, conversation content, model outputs, exception messages, credentials and personal memory are explicitly excluded. It is in the phone's read-only allowlist, but is **missing from Claude's operation map and Claude v5 manifest**. This prevents Claude from obtaining the strongest existing failure-to-source evidence. Add `claude.friday.diagnostics.trace` as a read-only operation, with the existing bounded `limit` and `process` arguments, then test the independent grant path.
- Claude's current GitHub job reader is not exhaustive: `readRepositoryWorkflowJobs(runId)` hard-codes `per_page=8`, returns at most 8 jobs and at most 12 steps per job, with no page/continuation metadata. Runs with more jobs/steps are silently incomplete.
- Claude's current workflow log reader decompresses at most 512 KiB and returns only the last 48 KiB of the concatenated log archive. It has only a `truncated` flag and no line-range cursor; Claude cannot read earlier portions of long logs. The archive is capped at 4 MiB. Add bounded line pagination and explicit archive-limit metadata.
- Comment and PR patch inventory bodies are truncated to 1,000/2,000 characters without body/patch length or truncation flags. Claude can miss text without knowing it. Add explicit `body_length`/`body_truncated` and `patch_length`/`patch_truncated` metadata, and mark truncated material not examined until retrieved by a supported follow-up read.
- These gaps are source-confirmed by PR #530 review, not hypothetical. They must be fixed before claiming that Claude can inspect every workflow job, step, log and comment. The current PR's passing tests do not cover these omitted surfaces.

## Android instrumented evidence artifact examined (run #50767534706)

- Instrumented phone-twin job completed successfully: **127 tests started, 1 skipped, 0 failed**. The Gradle summary says 126 tests in the emulator, with one skipped; the runner reports 127 including the skipped assumption. The AArch64 worker launch test `packagedWorkerSelectionExecutesInsideFridayAppSandbox` was skipped by an explicit assumption on the x86_64 emulator. The companion packaging test `packagedArm64WorkersArePresentInBaseApkOnEveryAbi` passed. This is not ARM64 execution evidence; physical ARM64 phone verification remains required.
- The only app-originated fatal crash in emulator logcat was the deliberate `VOICE_SUBSTRATE_DEMO_CRASH` from `VoiceService.kt:424`, exercised by the voice crash-isolation test. The code trace classifies it as `expected_test_crash`, not a product failure.
- Code-trace artifact #17424124867: 20 failure stack-frame occurrences, 7 unique locations; 1 expected test-crash location. Six remaining locations are hidden Android framework stub source locations from the presence-navigation instrumentation test, not app source failures. The code trace is navigation evidence only.
- Emulator logcat also records a non-fatal ONNX Runtime telemetry initialization error: `UnsatisfiedLinkError` for `ai.onnxruntime.telemetry.HttpClient.setCacheFilePath(String)` while `libonnxruntime.so` successfully loads. The process continued and the instrumented suite passed. This is an unresolved JNI/telemetry version-compatibility warning, not yet evidence that core ONNX inference fails. Compare Java artifacts and packaged native library versions, then run a real ONNX inference test before disposition.
- The disposable emulator ran x86_64/API 35; this does not verify the installed Android 14/API 34 ARM64 handset, Shizuku behavior, actual model generation, speech recognition or TTS quality.
- Artifacts downloaded and inspected: `friday-failure-to-source-traces` ID `17424124867` and `friday-virtual-phone-evidence` ID `17425621119`. The latter contains emulator logcat and system snapshots. These are CI artifacts, not physical phone evidence.

## OmniRoute/cloud-provider decision reconciliation

- PR #528's owner-stated rationale is removal of the OpenAI Plan Seat external reasoning UI, Anthropic API-key reasoning UI, OmniRoute subscription-provider gateway and auto-starting Android service, Jev remote phone-action decision support, cloud provider pools and the embedded Node/OmniRoute runtime. It explicitly preserves local model import/inference, GitHub CI/delivery and deterministic local phone-action policy.
- The upstream packaging script `scripts/prepare_omniroute_android.sh` downloads a pinned Node Mobile Android SDK, clones `cheaper-inference/OmniRoute` at a pinned release commit and packages the gateway. This is not the same thing as the in-app local llama.cpp model backend. The more recent zero-budget/no-vendor/no-cloud constraint takes precedence over the earlier request to embed the subscription gateway. Do not reintroduce subscription/cloud provider routes while completing the local-only brain.
- The removal is directionally consistent with the current owner constraints, but its 73-file / 9,502-line deletion must be audited for dead code versus shared production dependencies. The compile failures and stale build workflow contract listed below remain blockers; preserve all local model, voice, memory, GitHub and safety functionality.

## Open PR portfolio triage

All 14 open PR records were enumerated. Key open candidates and latest exact-head verification evidence:

| PR | Scope | Latest known CI | Current assessment |
|---|---|---|---|
| #534 | Claude inspection report gate/runtime evidence docs; stacked on #530 | Run #50769959730: six JVM shards, source audit, embedded runtime and debug APK pass; emulator boot step still in progress | Do not merge until run concludes; merge into #530 branch before any additional code changes. |
| #530 | Claude screen compile fix + GitHub repository inventory/status + updater diagnostics | Run #50767534706: all jobs pass, including 2,643 JVM tests (0 fail/error/skip), actionlint, debug APK, lint and emulator instrumented tests (127 started, 1 skipped, 0 failed) | CI-green, but code review found missing diagnostics.trace, unpaginated workflow jobs/logs, 20-task/50-node system graph caps, and comment truncation metadata. Do not merge until these are fixed and exact-head CI reruns. |
| #529 | Separate business-operator skill | No relevant Android run; draft, one file | Deferred until signed update is installed. |
| #528 | Remove all in-app cloud providers and embedded OmniRoute runtime (73 files, 9,502 deletions) | Run #50446889702 failed all JVM shards, debug APK and emulator | High-risk policy candidate, not mergeable. Confirmed Kotlin compile errors: unresolved `ChatGPTPlanAuth` and `ChatGPTPlanBackgroundConsentStore` in `FridayEngineeringCommandBridge.kt`; `PhoneCommandOrchestrator.kt:151` missing required `utterance`. Its build contract also still expects `scripts/prepare_omniroute_android.sh` after the PR removes it. This PR needs coordinated source, workflow and regression-test repairs; no blanket merge. |
| #527 | Remove unreachable proprietary ML Kit vision prototype (5 files) | Run #50441563877 success | Promising APK/dependency cleanup; verify no production route references and inspect actual after-build artifact before merging. |
| #526 | Disable hosted Builder inference (11 files) | Run #50444999141 failed source audit and debug APK | Safety intent is correct, but source-audit test regex fails to match the job because comments intervene after `agent:`. The build also rejects remaining in-app OmniRoute references that #528 is intended to remove. Treat as stacked policy sequence, not a standalone release yet. |
| #525 | Production memory-forget wiring (15 files) | Run #50445273912 success | High-priority privacy/continuity fix; still needs review of production reachability and physical persistence/forget behavior. |
| #524 | Disable implicit Android backup (4 files) | Run #50440628835 success | Security boundary; review compatibility with the owner's future encrypted backup/restore objective and verify instrumentation. |
| #523 | Demand-page dense model weights (45 files) | Run #50447622042 failed all six JVM shards, emulator and debug APK | Keep draft/unmerged. Exact compiler errors in `GgufToAsmbinConverter.kt`: line 85:41 Int passed where Long required; line 388:50 too many arguments to `ByteArray.indexOf(Byte)`. Independently, memory-accounting undercount remains the owner's explicit no-merge gate. |
| #502 | Replace stale Shizuku UserService before rebinding (37 files) | Run #49639481373 failed debug APK harness | Build guard reports production source still references retired Railway OmniRoute gateway, Friday Settings still requests remote OmniRoute URL, and APK-bundled delivery plan diverges from canonical plan. Physical PID/PPID/RSS verification also remains required. |
| #277 / #276 / #116 / #115 | Approval consumption, Sentinel/recovery tests, Friday Table spec, Objective 1 Builder spec | Not yet inspected in this continuation | Found/open; full diff, latest CI and comments/reviews not examined. |

The 14 open PRs have no submitted review comments or issue comments in the PR API snapshot at the time checked; this does not establish that every historical thread/review was read. PR #523 remains a draft and must not be merged while its memory accounting under-counts.

## Failed service CI triage (seven recent failures)

All seven failed Live Control v2 runs in the latest-100 Actions sample were examined at their failed test job:
- #50763244463, #50763274506, #50763286643, #50763303112 and #50763410572 failed test 35, `Claude endpoint emits an actor-bound v5 command identity without changing the ChatGPT command contract`, because the expected v5 manifest hash lagged the service's actual manifest hash. Logs show the expected hash was `72c248ac55fe5e880775f38ebcf1c5398e374e80d6c59b67d5f2579670478630` while the actual was `c2ce76e25c6d1599be0ecb7d42830bce509097e8492d1a3f5f1fb99dc0dbfc9c`.
- #50764972317 and #50765036181 failed two tests: the same actor-bound manifest test and `Claude v5 GitHub inventory is paginated, read-only and covers all audit resources`. Their expected hash was still `c2ce76e25c6d1599be0ecb7d42830bce509097e8492d1a3f5f1fb99dc0dbfc9c`, while actual had advanced to `8b20ec6e2e82402b7b6d104bef3c0f5e6d44ffde784e63d03ef66c076bbdf59b`.
- The failure is confirmed as stale test expectations after manifest contract changes, not a service runtime crash. Subsequent exact-head service run #50767534698 passed 60/60 tests on the updated source. PR #532's manifest/chunk fallback corrections are in the final feature stack. No test was bypassed.

## Complete collection counts from paginated GitHub inventory

- Branches: **536** (six pages; page 7 empty). All branch names/head SHAs captured in `.ralph/audit/branches-20261221.tsv`.
- Pull requests: **477** (five pages; page 6 not needed because page 5 contained 77). Open PR count: **14**. Every PR record was listed, but only the current Claude PRs and selected blockers were deeply examined.
- Issues API records (including PR records): **534** (six pages; page 6 contained 34). Open records: **60**. Issue/PR bodies and comment threads are not all read.
- Published GitHub releases: **89** (page 1; page 2 empty). Latest listed published tag `friday-v1.0.1178`, 2026-12-07; no signed release corresponding to the current Claude candidate.
- Actions run history: GitHub API reports **10,828** workflow runs. The latest 100 were sampled; the complete 10,828 run/job/log histories are not examined. Multiple superseded PR-head build runs were cancelled during rapid documentation edits on PR #534's branch; the latest exact-head run #50769959730 is the one to use for acceptance. This created avoidable CI churn; freeze edits while exact-head CI runs.
- Workflow definitions: **17** YAML files under `.github/workflows`. All 17 paths are listed in the tree/contents inventory; four definitions reviewed in detail to date. Per-workflow run history and every job/step/artifact remain incomplete.

## Authority documents reviewed

- `.ralph/VISION.md`: all 218 lines were read. It confirms one continuing digital individual, causal development, liquid cognition outside the protected floor, network-independent human-side operation, voice-first priority, Builder as replaceable capability, falsifiable production-path evidence and the 2026-12-21 direction that Claude is a first-class Friday client.
- `.ralph/FRIDAY_BUILD_PLAN.md`: all 17 lines read; it is explicitly a superseded pointer to the canonical delivery plan.
- `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md`: all 60 lines read. The controlling brain sequence remains Qwen3 0.6B resident model → Cortex → memory → nervous system → sleep → learning, with physical-phone neural generation and protected-memory-reserve acceptance. HEURISTIC is explicitly emergency fallback, not neural output.
- `.ralph/CONTINUOUS_COMPLETION_DIRECTIVE.md`: all 39 lines read. It prioritizes the basic physical voice loop, repairs of current blockers, then real neural inference; it requires implementation/verification rather than status-only work.
- `.ralph/OWNER_WORDS.md`: file found (312 lines) and current owner direction sections reviewed; full file not yet read end-to-end.
- `.ralph/REPO_FACTS.md`: all 17 lines read; confirms Android module, app ID, canonical plan, build/test commands and evidence distinctions.
- `AGENTS.md`: all 47 lines reviewed. It states direct-main changes and no feature branches, alongside the one-mainline policy and device/permission/security constraints. This is in tension with the current PR-based release candidate; record the governance conflict and resolve before further branch proliferation. The separate audit ledger remains on its explicitly required audit branch.
- `CLAUDE.md`: read; it points to `AGENTS.md`.
- Canonical delivery plan: all 5,335 lines / 749,916 bytes inventoried; core Sections 1–13, Section 50 and active execution instruction read in chunks. Historical log Sections 14–48.25.52 has not yet been read line-by-line end-to-end. Do not claim the entire plan was fully reviewed.
- Vision Section 12 known deviations were read after the CI audit artifact. This is important because the CI scanner intentionally did not read it. The disclosed historical findings include closed ClaimKind/ChangeLayer taxonomies, flat continuity thresholds, legacy Human Core passes/rule-table learning, separate Android/Termux compositions and old intent/identity claims. Each must be compared with current source before disposition; the 342 scan deviations are not automatically new defects.
- Latest Vision Section 17 and Delivery Plan Section 50 confirm Friday itself is the Claude app integration, using the dedicated Claude MCP route and Friday's Keystore-backed GitHub credential, independent Claude grants, bounded repository/CI operations, no direct GitHub account link in Claude, no Anthropic API key or unrestricted shell.

## Other plan/spec/objective file inventory

A name/path inventory found 46 Markdown candidates across `.ralph`, `docs`, the APK-bundled plan and `vault`, including the archived pre-reform delivery plan, REA/architecture/control-plane specs, six Objective 1 plans/reports, brain brief, continuous directive, vision and Companion Core/JARVIS specs. These have been found by path, but only the authority documents above and selected Claude/REA/update docs have been read. The remaining 46-file set is not yet fully content-examined. The archived plan is historical only, not an active roadmap. The canonical build plan is only a pointer. The runtime objective ledger is available on phone but its full persisted record is paginated/truncated and not yet completely enumerated.

## Repository size and large-file leads

- GitHub reports repository size **234,673 KB**; recursive tree has 1,482 blobs. The largest tracked blobs are:
  - local Sherpa ONNX AAR: 56,655,608 bytes (54.03 MiB)
  - root `jniLibs/arm64-v8a/libonnxruntime.so`: 25,831,632 bytes (24.63 MiB)
  - Arabic textbook PDF: 21,418,918 bytes (20.43 MiB)
  - four root ZIP files named `New Folder 1/2/3.zip` and `New folder.zip`: about 14.37–19.08 MiB each
  - root Sherpa JNI/C API libraries: about 4.1–4.4 MiB each
- The Sherpa AAR is referenced by the local Maven repository and appears production-required. The root `jniLibs` directory is separate from `mobile/app/src/main/jniLibs`; its packaging reachability has not yet been proved. The PDF and four ZIP archives have not been opened or classified, and their production reachability is not examined. Do not delete or rewrite history until exact file contents and production references are verified.
- The repo contains historical forensic reports, generated device-report JSON files, archived plans and a 223 KB repair-progress document. These are potential history/repository bloat, but some may be owner evidence; classify before cleanup. A current tree size is not Git history packfile size, so historical blob duplication remains unmeasured.

## Expanded GitHub/repository inventory

- Recursive Git tree for baseline `main=f76a0fb2691575b0096259492c15f3cb9f031407`: **1,816 tree entries, 1,482 tracked blobs**, not truncated. Top-level blob counts: mobile 1,148; vault 69; docs 58; tools 38; .ralph 24; services 20; .github 18; runtime 15; research 11; remaining files across other roots. Extension counts include 1,118 Kotlin files, 176 Markdown, 43 Python, 24 JSON, 17 YAML, 13 JavaScript, 11 XML and 8 shell scripts. This is a file inventory, not a content audit.
- GitHub repository metadata: default branch `main`, repository size 234,673 KB, not archived/disabled; GitHub API returned no license object (license/SPDX therefore not established).
- Branch inventory: **536 branches** across six pages. Every branch name and head SHA was saved to `.ralph/audit/branches-20261221.tsv` on this audit branch. Branches have been inventoried, but their individual diffs/ancestry/PR linkage have not been examined.
- Pull-request inventory: 477 PR records across five pages (latest page contains #534 down through older PRs). Open PRs seen in those pages: 14 (10 + 0 + 2 + 2 + 0). Only PRs #523, #529–#534 and selected earlier PRs are examined in detail; all remaining PR diffs, comments and reviews are not examined.
- Issue inventory: the all-state Issues API returned at least five pages of 100 items; page 6 was not yet checked. Page 1 includes recent PR-linked issues and issue #505, while pages 2–4 were also enumerated. Issue comment bodies and all standalone issue histories are not examined.
- Published releases: **89** records returned on page 1; page 2 empty. Release assets/metadata were inventoried but not all artifacts/signatures were verified. Latest listed published release tag is `friday-v1.0.1178` (2026-12-07), which is older than the currently installed phone version 1.0.1516; the phone may have received an unpublished/sideloaded signed candidate. Do not infer its provenance from the tag list.
- Workflow definitions: `.github/workflows` contains **17 YAML workflows**. Names and blob SHAs were enumerated; only `build.yml`, `release.yml`, `friday-live-control-v2.yml` and `extract-arabic-textbook.yml` have been examined in this continuation. The remaining 13 definitions and complete recent run histories remain not examined.
- Current exact-head run #50767534706: source inventory, embedded runtime preparation, six JVM shards, aggregate JUnit (2,643 tests; 0 failures/errors/skips) and debug-apk have passed. Instrumented phone twin remains in progress.
- PR #534 exact-head run #50769959730: source audit, embedded runtime preparation, six JVM shards and aggregate JVM evidence have passed; debug APK and instrumented phone twin remain in progress.
- The full 536-branch name/SHA listing is in the adjacent TSV evidence file. It is not a substitute for reviewing each branch's changes or stale/deleted work.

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

## 2026-12-22 live reconciliation — continuation

This section supersedes older live-state values above where the exact source/revision is newer. Historical entries are retained as dated evidence, not current truth.

### Current repository and PR evidence

- Current main SHA observed: `0b79f77d0b89bbcbe1c7abcf989bd692e6ca180d`.
- PR #540 is open/draft, base main, current head `510d135fa94f16eaee1b5366f04d6d46eb603fb2`, 11 changed files. It adds duplicate-import prevention, bounded stale-partial cleanup, aggregate-only app storage accounting, and CI runtime size instrumentation. It remains unmerged.
- Earlier PR #540 run #50919502041 passed, but it tested older head `aa68f34a65e21731d6203c788e0c4355516c8d6d`; it is not evidence for the current head.
- Current exact-head run #50926628680 is in progress on `510d135f...`. The latest source audit, six JVM shards and runtime preparation are still running; no final conclusion is established yet.
- PR #523 remains open/draft, current API head `42cfd452aba840d99093894b35237de34ad9af3e`, mergeable=false. Its body contains stale candidate-head/run references. Do not merge it. The explicit under-counting gate remains unresolved until current source and memory accounting are independently proven.
- Issue #501 remains open and records Stage 1 first-neural-response as active. Its 2026-12-19 live-memory figures are historical; refresh before use.

### Current physical phone evidence

- Live phone remains connected and snapshot fresh.
- Installed package: `ai.friday.assistant`, versionName `1.0.1586`, versionCode `2586`, source revision `1ebd2dad98c6048010a3131dd045d860634641d5`.
- This installed source is older than current main `0b79f77d...`.
- Latest snapshot reports inference service `SERVICE_READY`, backend `aarch64.asm.nano`, zero active models, bootstrap `WAITING_FOR_HOST_CAPACITY`, and model runtime `degraded`.
- Latest model status reports only provider `HEURISTIC`; no resident or reasoning handle is loaded. HEURISTIC is not neural generation.
- Three GGUF files remain: one catalog model and two imported files. Imported file sizes total about 1.667 GB; catalog plus imported total about 2.064 GB. A 396.7 MB imported model has the same size and 12-character SHA-256 prefix as the catalog model, but full digest identity has not been established. Do not delete it.
- Latest available storage snapshots were 4,224,942,080 bytes and then 4,100,493,312 bytes. These are time-separated whole-volume observations, not a folder-level attribution.
- Voice telemetry: 13 STT failures, 8 empty recognition results, 5 final transcripts, 4 accepted turns and 4 delivered replies. End-to-end voice quality is not established.
- Diagnostics show one classified ModelManager `RESOURCE_EXHAUSTION` failure and five process exits classified `NATIVE_CRASH`: four OmniRoute and one voice. Native tombstones/backtraces were not retrieved; causes remain unexamined.

### Memory admission evidence — do not weaken the reserve

- Current source `.ralph/FRIDAY_BRAIN_OUTCOME_BRIEF.md` fixes the Stage 1 order: pinned Qwen3 0.6B resident model, isolated inference service, verified AArch64 worker, then physical demand-paging/memory measurements. It explicitly preserves the 1,536 MiB Android reserve and 512 MiB worker allowance; HEURISTIC is emergency fallback only.
- Current `NanoSymbioticPolicy.kt` uses the maximum of 1,536 MiB, 20% of physical RAM, Android low-memory threshold + 512 MiB, and adaptive/learned reserves; the worker allowance is separate.
- `NanoSymbioticPolicyTest` explicitly denies the 396.7 MB Qwen3 model at 1,860 MiB and 2,322 MiB available on the 7,397 MiB handset. The source comments record prior system-app kills with a smaller reserve. This is a deliberate fail-closed policy, not a proven defect.
- No model-load attempt was made during the current inspection. The prior snapshot reported thermal level 2 and 10% battery/not charging; current snapshot does not expose a valid battery/thermal reading. Treat those prior values as historical.

### Builder and objective state

- Live `builder.status`: zero eligible no-additional-payment Builder resources, planning `WAITING_FOR_CLOUD_RESOURCE`, execution `BLOCKED`, blocker `no_cloud_builder_resource_available`; worker scheduled but inactive.
- `cloud_execution_authorized=false`, `local_execution_authorized=false`. No Builder task was dispatched.
- The phone objective ledger reports seven objectives: A–E `UNASSESSED`, F–G `REASSESSMENT_REQUIRED`; overall state `OBJECTIVE_ASSESSMENTS_QUEUED_AWAITING_DECOMPOSITION`.
- Free-resource rate-limit/retry exhaustion remains in the task ledger. The current evidence does not establish a new cloud resource or a working local source-synthesis path.

### Release identity and publication boundary

- Release workflow run [50793451257](https://github.com/mhw77655-hue/Friday/actions/runs/50793451257) completed successfully for source `1ebd2dad98c6048010a3131dd045d860634641d5`; versionCode `2586`.
- It preserved artifact `friday-signed-release-1586` (~184.4 MB artifact archive). Logs identify it as a production-signed candidate with verified signature/certificate, commit metadata and checksum.
- The candidate was not published. The default workflow keeps publication owner-dispatched; its special one-time auto-publish path rejected the build because Android product source changed after the approved Live Control recovery source.
- No new signed release has been produced for PR #540. Do not publish a release or bypass the established signing workflow without the owner's explicit authorization.

### Storage size measurement correction

- CI artifact `friday-omniroute-android-runtime` (~351.8 MB) is an outer preparation archive containing JNI libraries for both ABIs, Node headers and the 125 MB compressed Android asset `omniroute-runtime.zip`. It is not a measured uncompressed extracted-runtime size.
- Debug APK artifact was 268,683,978 bytes (~256.2 MiB) and included emulator x86_64 support; production packaging is configured ARM64-only. Do not use the debug artifact size as production installed size.
- PR #540 now adds build-time reporting of uncompressed staged runtime, node_modules, largest files and ABI/header sizes. The measurement is pending the current runtime-preparation job.
- No device-side `storage_usage` result from the new inspector exists yet; the phone is still running versionCode 2586 from the older source.

### Coverage update and remaining gaps

| Area | Current status | Evidence / remaining gap |
|---|---|---|
| Main and PR #540 | FOUND / PARTIAL | Current main and PR head recorded; current exact-head CI pending. |
| PR #523 / issue #501 | FOUND / PARTIAL | State/head and issue body read; full branch diff, fresh CI and memory under-count proof not complete. |
| Phone identity/model state | FOUND / PARTIAL | Fresh snapshot/status; no neural generation or new storage breakdown. |
| Voice diagnostics | FOUND / PARTIAL | Aggregate counts; native traces and real spoken acceptance not examined. |
| Builder/objectives | FOUND / PARTIAL | Live status read; no free Builder resource, no task execution. |
| Release pipeline | FOUND / PARTIAL | Signed candidate artifact metadata/logs read; no PR #540 release or install. |
| OmniRoute runtime size | FOUND / PARTIAL | 125 MB compressed asset and 351.8 MB outer archive; uncompressed staging pending. |
| Full repository inventory | NOT COMPLETE | Existing historical counts are retained; current main has moved. Branch diffs, every PR/comment/review, all runs/logs/artifacts and full source/test reachability remain incomplete. |
| Artifact ZIP contents | NOT EXAMINED | Current GitHub connector returns artifact metadata; no supported artifact ZIP content reader was used. |
| Memory content, other-app packages, UI actions | NOT EXAMINED | Not requested; separate owner grants remain required. |
| Full delivery-plan historical log | PARTIAL | Core sections and current sections 49–51 read; historical sections 14–48.25.52 not read line-by-line in this continuation. |
| Other plans/specs | PARTIAL | Brain brief, vision, continuous directive, Claude inspection objective and repository facts read; remaining 46-plan/spec candidate set not all read. |

### Next execution order

1. Finish and inspect exact-head PR #540 CI; repair any real failure and rerun on the latest SHA.
2. Capture uncompressed OmniRoute staging sizes from CI and use them to identify only proven removable payloads.
3. After PR #540's CI passes, keep it unmerged until code review and exact storage accounting semantics are accepted; then produce a signed candidate through the existing workflow and install only in-place when authorized.
4. Resume the brain Stage 1 path without weakening reserves: reconcile PR #523's current head/base and memory accounting, then implement bounded-RAM GGUF-to-native conversion, verify its digest, run the real QEMU llama.cpp golden, and measure on the physical RMX3472.
5. Do not claim the full project audit, phone acceptance, neural response, voice acceptance, Builder readiness or storage reduction until the corresponding production-path evidence exists.

### Additional 2026-12-22 brain-candidate repair

- Re-read PR #523's actual current head and exact-head CI rather than trusting its old description.
- Current PR #523 head was `42cfd452...`; exact-head run #50447622042 failed because `GgufToAsmbinConverter.kt` passed an Int where Long was required and used a nonexistent two-argument `ByteArray.indexOf`.
- Fixed those two compile errors and added a regression test for the additional tokenizer-merge separator scan. Fix commits are `09c138edafb19be0efffbf37ef996717ab4ad830` and `e123e0fc480b3d52adc4d5ba0e95141aecf820f7`.
- Updated PR #523 description to say DO NOT MERGE, disclose the prior exact-head failure, current branch divergence (254 ahead / 116 behind main), and the fact that the new fixes have no Actions run yet. PR remains draft and unmerged.
- This repair is source-only and unverified; no claim that the converter compiles or that Q8 memory accounting is correct.

### PR #540 current-head CI progress

- PR #540 current head is `510d135fa94f16eaee1b5366f04d6d46eb603fb2`.
- Exact-head run [#50926628680](https://github.com/mhw77655-hue/Friday/actions/runs/50926628680) is in progress. All six JVM shards and aggregate JVM evidence have passed; whole-repository source audit and OmniRoute runtime-preparation jobs are still running. No final conclusion yet.
- PR #540 remains draft/unmerged. The new storage scanner and runtime size instrumentation are not yet phone-verified.

### 2026-12-22 Railway / Claude MCP verification and follow-up

- Read-only Railway status: latest production deployment `32df71fe-dd53-46c1-9c67-c93bc8dc81b7` succeeded from main `0b79f77d...`; one replica online, zero health warnings and zero deployment failures in the inspected 24-hour window.
- HTTP logs from 20:00Z–21:10:13Z show 102 HTTP 401 responses for `/claude/mcp` before the diagnostic deployment. After deployment, `/claude/mcp` shows 22 HTTP 200, 2 HTTP 202, 5 HTTP 400 and 3 HTTP 401; protected-resource metadata returned HTTP 200 once.
- Server audit events named `claude_mcp_request` are emitted only after `ownerOnly` passes. There are 29 such events after deployment, so 29 authenticated Claude MCP requests reached the MCP layer. HTTP logs do not include JSON-RPC bodies; do not claim each individual method/tool name from those edge rows.
- Main contains `claude-mcp-streamable-http.test.js`, which asserts initialize, initialized notification, tools/list and exactly seven expected tools. The test was added after the earlier PR #530 test run, so that old run does not verify it.
- Confirmed diagnostic defect: Railway log ingestion drops the second object argument to `console.warn(message, object)`; the queried logs showed the first string only and empty structured attributes.
- PR #541 adds a single JSON-string log record with the already privacy-safe projection and a redaction test. Service CI run #50928557160 passed: 64 tests, 0 failures, including the new structured-log test. Full repo run #50928557091 still pending; PR #541 remains draft/unmerged, and no new Railway deployment has occurred.

### 2026-12-22 measured OmniRoute staging payload

- Exact-head run [#50928680651](https://github.com/mhw77655-hue/Friday/actions/runs/50928680651) runtime-preparation logs report uncompressed staged runtime **471 MiB**: `.build` 272 MiB, `node_modules` 186 MiB, other staged files about 13 MiB.
- Native library directories: ARM64 114 MiB, x86_64 112 MiB, Node headers 1.7 MiB. The production APK is ARM64-only; x86_64 is not installed production payload.
- Embedded compressed `omniroute-runtime.zip` asset: 125 MiB. Outer CI prep archive: 352 MiB, includes both ABI libraries, headers and the compressed asset.
- Largest staged files include 16.2 MB Next server chunk, 9.7 MB ARM64 networking addon, 9.1 MB TypeScript, 8.5 MB OmniGlyph, sql.js debug assets, tiktoken WASM, gpt-tokenizer data, Playwright bundles and Monaco assets. None is declared removable without dependency and route tests.
- The Android app's `OmniRouteEmbeddedBrowser` opens `/dashboard/providers`; a backend-only build would remove an existing provider-management UI path unless replaced and tested.
- The initial measurement run failed after printing measurements due `sort | head` SIGPIPE under `pipefail`; the report now uses `sed -n`, and the fresh runtime job passed.
- Latest PR #540 run #50928680651 has passed source audit, runtime preparation and all six JVM shards; disposable phone-twin instrumentation is still running and debug APK is queued.

### 2026-12-22 exact-head verification refresh

- Main remains `0b79f77d0b89bbcbe1c7abcf989bd692e6ca180d`.
- PR #542 exact-head run [#50929794689](https://github.com/mhw77655-hue/Friday/actions/runs/50929794689) completed SUCCESS: all six JVM shards, aggregate JVM evidence, source inventory/audit, runtime preparation, debug APK build/package and disposable emulator instrumentation passed.
- Emulator instrumentation reports 128 tests, 1 skipped, 0 failed. This is not physical-phone verification.
- Real pinned Qwen3 Q8_0 golden test skipped because the model artifact was not configured. Aarch64 worker launch instrumentation test also skipped. Neither is counted as examined/pass for production runtime acceptance.
- Release-signing gate was skipped. Debug APK is not signed with the production certificate and cannot update the installed app in place. No signed candidate or phone installation.
- Production reachability finding remains: bootstrap calls `manager.request` using raw verified GGUF; `NanoAwareAarch64AsmBackend` inspects and passes raw GGUF; no converter call or verified `.asmbin` selection occurs. `GgufRuntimeMemoryProfile` still enforces zero file-backed bytes. The native mmap branch is therefore not production-reachable.
- PR #540 run [#50928680651](https://github.com/mhw77655-hue/Friday/actions/runs/50928680651) completed SUCCESS, including all six JVM shards, source audit, runtime preparation, emulator instrumentation and debug APK packaging. Physical phone storage verification remains not examined/not run.
- PR #541 service run #50928557160 and full repository run #50928557091 both completed SUCCESS. The follow-up Railway deployment and visibility of JSON rejection diagnostics remain not examined.
- PRs #540/#541/#542 and original PR #523 remain open/draft; no merges were performed.

### 2026-12-22 fresh phone and real-model QEMU evidence

- Fresh connected phone is enrolled/online, app 1.0.1586 / versionCode 2586 / source `1ebd2dad98c6048010a3131dd045d860634641d5`; current main is `0b79f77d...`. Phone is stale relative to all open candidate PRs.
- Fresh snapshot: model runtime DEGRADED, inference service SERVICE_READY, zero active models/generations, active provider HEURISTIC fallback, bootstrap WAITING_FOR_HOST_CAPACITY.
- Catalog Qwen3 0.6B Q4_K_M is installed/verified at 396,704,416 bytes. Two imported files are present at 1,270,808,032 and 396,704,416 bytes; full digest equality of the same-size duplicate is not established.
- Safe `models.load_model` probe for catalog `qwen3-0.6b` was rejected by resource governor: 2,507 MB minimum required vs 2,365 MB available (142 MB shortfall). No model loaded and no protected reserve was weakened.
- The 2B imported model is preflight-blocked (3,526 MB required vs 2,931 MB host); imported 0.6B size-matched model was preflight-admitted at 1,536 context in a separate sample, but this is not proof the catalog resident load can currently be admitted.
- Phone: 1 classified resource-exhaustion failure; 5 native crash records (4 OmniRoute, 1 voice); 13 STT failures, 8 empty recognition results, 4 reply-delivered voice turns. CPU metric unreadable; PSI unavailable; thermal normal; battery 11% charging; 4,012,969,984 bytes available storage. Voice remains frozen during the current brain stage unless it blocks the integrated turn.
- Correction to PR #542 CI evidence: the separate `debug-apk` job #157226259940 did run the real pinned Qwen3 Q8_0 golden with `FRIDAY_LLAMA_CPP_GOLDEN=true`. Model size 639,446,688 bytes at pinned revision; SHA verified. Actual tensor Q8 row/dequantization tests passed; raw GGUF mapping rejected; QEMU first-token top-1 matched llama.cpp (151667), relative-spread error 0.013591271 < 0.05.
- Python reference `.asmbin` was 643,469,504 bytes; its real-model golden passed with the same logits result. This is not proof of Kotlin converter parity: Android Kotlin converter remains covered only by synthetic fixture tests. Android worker launch instrumentation remains skipped; physical phone load remains not examined/not run.

### 2026-12-22 Android Kotlin converter parity test added

- Added `GgufToAsmbinConverterGoldenTest` to compare Android's production Kotlin streaming converter output with the independently generated Python `.asmbin` reference from the pinned real Qwen3 Q8_0 model. It checks exact output byte length and SHA-256 using streaming I/O.
- Wired the test into the `FRIDAY_LLAMA_CPP_GOLDEN=true` AArch64 build job with required environment flags. Missing model/reference inputs in that job now fail instead of silently skipping.
- Ordinary JVM shards can skip this model-bound test when the large model is absent; the dedicated real-model job must execute it.
- PR #542 exact-head run #50937350521 is pending/in progress; parity remains NOT VERIFIED until that run's Kotlin test result is observed.


## 2026-12-22 continuation update — Claude, business workspace and phone acceptance

This section supersedes earlier statements in this ledger that there was no signed candidate or phone installation.

### Physical phone and model state (observed live)

- Phone now reports app `1.0.1587`, versionCode `2587`, source `59e96b609255d27d54fd0849f6f0772ee28e0c04`; live snapshot was fresh. The signed baseline candidate was installed successfully.
- Android API 34; network, battery, Shizuku, microphone permission, speech recognition and voice runtime report ready.
- Model runtime remains unavailable, inference service is service-ready with zero active models/generations, and active provider is not proven neural. Available memory 2,306,031,616 bytes; available storage 4,545,003,520 bytes.
- Installed GGUF count is 3 (1 catalogue entry + 2 imported files). No model is currently loaded. This remains the highest-priority brain blocker.
- Voice counters remain 13 STT failures, 8 empty recognition results and 4 delivered replies in the snapshot; this is not an end-to-end Arabic voice acceptance.

### Merged and deployed (observed)

- PR #546 complete Claude skill-bundle persistence was CI-verified (six JVM shards, source audit, runtime preparation, disposable Android instrumentation, debug APK) and squash-merged as `1f240662d00e42d34ad534cff7512c43fff1dee0`.
- PR #547 local-first Business Workspace was CI-verified (six JVM shards, source audit, runtime preparation, disposable Android instrumentation, debug APK) and squash-merged as `1af744f7a8d78e57e0fa2fc1586e59d821be9300`.
- Main now points to `1af744f7a8d78e57e0fa2fc1586e59d821be9300`. The mainline build run #50978916094 had all six JVM shards, source audit and aggregate JVM evidence pass; embedded runtime preparation was still in progress at last check. No post-merge signed APK is yet verified.
- Railway production service `friday-live-control-v2` deployed commit `1f240662d00e42d34ad534cff7512c43fff1dee0` successfully (deployment `0525e069-1e71-4891-af77-d3359101bf04`). The later Business Workspace commit was skipped by the service path filter. Production had no pending changes.
- Railway HTTP query for 5xx responses in 04:17–05:18 UTC returned no rows. One POST to `/claude/mcp` returned 400 on old deployment `32df71fe-dd53-46c1-9c67-c93bc8dc81b7`; no matching app log or response details were available, and no post-deployment Claude MCP request was observed. Cause remains unknown.
- The installed phone source is still the pre-merge baseline; server manifest declarations are not proof that the phone supports the new bundle operations. A new production-signed APK and fresh Claude/phone acceptance are still required.

### GitHub patch workflow integration (in progress)

- Original PR #543 became dirty after PR #546 modified shared Claude files. It was closed as superseded; its changes were carried forward onto current main in PR #548.
- PR #548 is draft, head `31575ef8e54ff8dc4ae054a3b60d7079d72adc29` at last checked commit, and mergeable. Its dedicated service CI passed on earlier contract-correction commits; latest service CI and Android CI are pending/running.
- The patch workflow uses a fixed GitHub Actions workflow dispatch, non-main base branch, isolated `claude-patch/*` target, 32 KiB decoded patch cap, task metadata forwarding, path allowlists, size/count limits, and no direct merge/release. It rejects `.github/workflows/**`; those files use the separate direct candidate-write path.
- GitHub docs confirm fine-grained tokens need Actions:write for workflow dispatch. Direct workflow-file edits require the separate Workflows permission. The UI now states these exact requirements and does not claim its repository push check verifies Actions:write.
- Added secret-safe Claude MCP diagnostics for allowlisted RPC stage, HTTP method/status and closed pre-transport error codes. No tokens, OAuth claims, email, request bodies or tool arguments are logged.
- Security limitation: the patch workflow blocks credential/signing file paths and binaries, but does not comprehensively scan ordinary source text for embedded secrets. PR review remains mandatory.
- Manual workflow-dispatch acceptance on a disposable non-main branch remains untested. No PR #548 merge, Railway deployment or new signed release is claimed.

### Current superseded PR state

- PR #546: merged.
- PR #547: merged.
- PR #543: closed as superseded by #548.
- PR #548: open, draft, verification pending.
- PR #523: still draft; do not merge while memory accounting under-counts.


### 2026-12-22 Claude OAuth / MCP live evidence update

- Supabase live SQL confirms the access-token hook recognizes Claude OAuth clients by client name and exact Claude redirect URI, then writes the exact resource `https://friday-inspection-production.up.railway.app/claude/mcp` into `claims.aud`. Non-Claude OAuth clients receive `https://friday-inspection-production.up.railway.app/mcp`. The validator accepts string or array aud and exact-matches the resource.
- Supabase auth logs show Claude authorization-code and refresh-token activity with successful hook execution. This proves the hook is running, not that every issued token passed Railway's owner check.
- Railway observed five successful GETs to Claude protected-resource metadata (HTTP 200). In the last 24h, `POST /claude/mcp` counts were HTTP 200: 38, 202: 6, 400: 13, 401: 105, 403: 0. Some MCP requests therefore completed, but this does not prove `tools/list` returned the expected tool names because old logs lacked JSON-RPC stage.
- Historical `ownerOnly` rejection logs were truncated to the first console argument by Railway; the reason/aud/iss object was discarded. PR #548 changes logging to one JSON-serialized string, and adds safe stage/status logs for `initialize`, `notifications/initialized`, `tools/list` and `tools/call`. The next post-deploy request will be diagnosable without logging secrets.
- One latest POST at 04:33 UTC returned 400. Since ownerOnly returns only 401/403, this 400 occurred after owner authorization; it may be pre-transport invalid JSON or an MCP transport 400. Exact stage is unknown until new diagnostics deploy.
- Railway lists `FRIDAY_OWNER_EMAIL` as configured but redacts its value to this OAuth-connected tool. Exact comparison with the consent email is not verified.
- PR #548 latest diagnostic code is draft and CI pending; no new service deployment or Claude tool-list acceptance yet.


### Additional discovered integration gap

- The merged Business Workspace database exposes leads, sites, inbox, message drafts, payments, follow-ups and site-content drafts locally.
- The live Claude operation allowlist contains no `claude.business.*` operations. Claude therefore cannot yet read/write the Business Workspace through MCP. This is a separate next objective after the patch-workflow PR and signed Android release.
- Plan: add explicit business-read and business-write grants; expose bounded sanitized reads (never raw media paths); gate record/draft mutations; keep actual message sending, payment movement and website publishing behind separate explicit actions.


### 2026-12-22 mainline build correction and current patch PR verification

- Mainline build run #50978916094 for merged PRs #546/#547 completed FAILURE, not success. The disposable Android emulator ran 137 tests; 135 passed, 1 was skipped (AArch64-only worker launch on x86), and 1 failed: `SettingsScreenInteractionInstrumentedTest.settingsGitHubCredentialEntryEncryptsAndPersistsWithoutEchoingToken` timed out after 5 seconds while waiting for both encrypted credential persistence and the Builder wake callback. The same test passed in PR #546's earlier full emulator run.
- This failure correctly caused signed-release workflow run #50979034415 to be skipped; no post-merge signed APK exists yet.
- PR #548 now carries a test-only reliability correction: split the credential-store and wake-callback waits and raise each bounded timeout to 15 seconds. This preserves both assertions and makes the failure stage identifiable.
- PR #548 also includes the patch workflow, OAuth discovery/401/400 diagnostics, and production-route test for 401 + WWW-Authenticate resource metadata, matching metadata GET 200 and mismatched Host 421.
- Latest PR #548 head at this update: `15d18b3893541d516c82fcc82bd4c03947a7617f`. Dedicated service CI #50984051252 passed; Android build #50984051235 is in progress. No merge, Railway deployment or signed release yet.


### Claude 401 diagnosis refinement

- Railway's 105 `/claude/mcp` HTTP 401 rows split by user agent and response bytes: 78 Claude-User responses were 32 bytes, 22 were 26 bytes; node probes 3×26 bytes and python-httpx 2×26 bytes.
- The live route emits a 32-byte `{"error":"invalid_access_token"}` body when a bearer token fails Supabase claims/owner-claim validation, and a 26-byte `{"error":"oauth_required"}` body when no bearer token is present. Thus 78 Claude requests had invalid tokens and 22 were unauthenticated challenge probes. This is byte-for-byte consistent with the source response bodies.
- Zero 403 responses means no observed owner-email mismatch; some requests passed ownerOnly (38×200, 6×202). Exact failed claim among Supabase signature/issuer/audience/role/client_id/expiry remains unknown because old logs dropped structured diagnostics.
- The 13 HTTP 400 responses were 198 bytes each, not the route's 26-byte invalid-request body, consistent with MCP transport-level errors. The new PR #548 request-stage log will identify their RPC method/status.


### Claude traffic detail and last-hour check

- The 105 MCP 401s split by response body length: 78 Claude-User responses were 32 bytes (`invalid_access_token`); 22 were 26 bytes (`oauth_required`); 3 node and 2 python-httpx probes were also 26 bytes. This maps directly to the two 401 bodies in `server.js`.
- 78 invalid-token responses mean bearer tokens were supplied but failed Supabase `getClaims` or one of the preserved claim checks. Exact claim remains unknown until the new single-string JSON diagnostic deploys.
- There were 0 HTTP 403, so no observed owner-email mismatch; 38×200 and 6×202 show some Claude requests passed owner authorization.
- Last-hour window 04:50–05:50 UTC: no Railway requests to `/claude/mcp`, no protected-resource metadata requests, no 421 host rejections, and no Supabase auth events for the three active Claude OAuth clients. No new Claude reconnect/verification occurred during that window.
