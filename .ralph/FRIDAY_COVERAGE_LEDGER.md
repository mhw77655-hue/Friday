# Friday full-audit coverage ledger

**Audit branch only — do not merge this file to `main`.**
**Updated:** 2026-12-29
**Authoritative repository:** `mhw77655-hue/Friday`
**Canonical branch/head observed:** `main` / `bd506f7bc49ae48ede967908a5db7360c727f862`
**Application ID observed:** `ai.friday.assistant`

This ledger distinguishes direct live evidence from partial inspection and intentionally deferred physical acceptance. A green CI run is not phone acceptance.

## Repository and delivery control plane

| Area | Status | Evidence / limitation |
|---|---|---|
| Repository identity and default branch | FOUND / EXAMINED | Live GitHub repository is `mhw77655-hue/Friday`; canonical branch is `main`. |
| Current main commit | FOUND / EXAMINED | `bd506f7bc49ae48ede967908a5db7360c727f862` at audit start. Re-check before any merge or release. |
| Repository tree | FOUND / PARTIAL | Recursive main tree retrieved. Full per-directory and per-file purpose/reachability audit remains incomplete. |
| Open pull requests | FOUND / PARTIAL | 48 open PRs returned by the current search. Full review of all 48 is not complete. |
| Closed pull requests | NOT EXAMINED | Full closed-PR inventory and merge/revert lineage not yet paginated and reconciled. |
| Branches | FOUND / PARTIAL | Active branches for the current candidates were inspected. Full branch pagination and stale/orphan branch classification remain incomplete. |
| Issues | NOT EXAMINED | Full open/closed issue inventory and issue-comment reconciliation remain incomplete. |
| PR reviews and inline threads | PARTIAL | PR #659 review submissions and inline review threads were empty at the time checked. Other PRs not examined. |
| PR/issue comments | PARTIAL | PR #659 comments inspected; full comments inventory across all PRs/issues not examined. |
| Published releases | FOUND / PARTIAL | Latest published release observed in prior live repository check: `Friday 1.0.1178` (7 Dec 2026). Full release/tag/artifact history not examined. |
| Signed release candidate | FOUND / NOT RE-VERIFIED | Workflow run `52545883292` and candidate metadata were inspected. APK was not re-downloaded and independently re-hashed in this audit turn. Do not treat the earlier reported sandbox path as a current artifact path. |
| GitHub Actions workflows | FOUND / PARTIAL | Main build, signing/release, source inventory, formal-contract and phone-twin workflow paths observed. Full workflow-by-workflow policy and history audit remains incomplete. |
| Current candidate CI | FOUND / IN PROGRESS | PR #659 head `2aeaa9621653d779ca64098c501ba5ae81a339ec`, run `52553864339`: all six JVM shards, embedded-runtime preparation and debug APK passed; whole-repository source audit and disposable phone twin still running at last poll. |
| Current cognition CI | FOUND / IN PROGRESS | PR #674 head `6369220e7fd984b7e1c6dde74515d5f14e07aeef`, run `52555593840`: several JVM shards passed; remaining JVM shards, source audit, debug APK and disposable phone twin were still running at last poll. |
| Test-first failure evidence | FOUND / EXAMINED | Test-only commit `e9bdcb2ef084beb3832043f9ce0ea50319e2dee8` reproduced registered-interlocutor prediction failure: JVM shard 5 reported one failure after 473 tests. Fix is on PR #674 head; exact-head run remains required. |
| Protected PR #523 | FOUND / EXAMINED | Do not merge while Q8_0 memory accounting under-counts. |

## Product structure and runtime

| Area | Status | Evidence / limitation |
|---|---|---|
| Android app and package | FOUND / PARTIAL | Package ID `ai.friday.assistant`; current source includes app, voice, inference and voice-assistant components. Full module-by-module audit remains incomplete. |
| Production composition | FOUND / PARTIAL | `FridayApplication` / `FridayEngine` / `TurnPathAssembly` and the cognitive production turn path were inspected. Complete call-graph and reachability proof remains incomplete. |
| Memory and identity | FOUND / PARTIAL | Galaxy Memory graph, WorldModelService, IdentityContext, PersonRelationshipModel and ExpectationStateEngine paths inspected. Broader privacy, forgetting, consolidation and process-sharing audit remains incomplete. |
| REA research | FOUND / PARTIAL | UniversalResearchEngine and mechanism catalog/store changes in PR #659 reviewed. Durable store is not yet merged; production invocation from Builder/REA objective execution remains an explicit gap. |
| Builder | FOUND / PARTIAL | ObjectiveExecutionWorker inspected. It consumes candidate REA provenance but does not yet invoke UniversalResearchEngine for general capability-gap research. |
| Voice | FOUND / PARTIAL | Existing Arabic/English speech components and process boundary are known from source inspection. Full real-model voice E2E and physical microphone/speaker acceptance not examined. |
| Device control / virtual screens | FOUND / PARTIAL | Shizuku-backed virtual screen and semantic action code were previously inspected. Full runtime path, concurrency, permissions and phone acceptance not proven in this turn. |
| Business Workspace | FOUND / PARTIAL | Local ledger, site artifact store, preview/export, Claude business operations and separate read/write grants are present in main. Full end-to-end live Claude workflow not verified. |
| Business outbound consent | FOUND / PARTIAL | Mainline business operation tests and consent-gated draft behavior observed. Skill wording still needs reconciliation with the code-level prior-consent gate. |
| Business site integrity | FOUND / GAP IDENTIFIED | Mainline `BusinessSiteArtifactStore.hasPreview/openFile` checks file length but does not verify the stored SHA-256 before preview. Same-length tampering can therefore pass the current preview check. Test-first branch `fix/business-site-integrity-20261229`, commit `1864a45f926b2e0e33b318f845e64c6699414a9c`, contains a regression test; no PR/CI run yet. |
| Business static QA | FOUND / GAP IDENTIFIED | Static package QA candidate exists in stale PR #577; it has not been safely ported/rebased to current main. |
| Update and signing | FOUND / PARTIAL | A signed candidate was reported from run `52545883292`; a current post-integration signed APK has not been built. Public release publication remains withheld. |

## Plans, specifications, tests and dependencies

| Area | Status | Evidence / limitation |
|---|---|---|
| Canonical delivery plan | FOUND / PARTIAL | `.ralph/FRIDAY_DELIVERY_PLAN.md` retrieved; latest owner-priority and 29 Dec execution sections inspected. Full line-by-line reconciliation of every historical section remains incomplete. |
| Packaged delivery plan | FOUND / EXAMINED | `mobile/app/src/main/assets/friday/FRIDAY_DELIVERY_PLAN.md` checked against canonical plan during PR #659 preparation; candidate copies were made byte-identical. Re-check after merge. |
| Other plans/specs/objectives | FOUND / PARTIAL | Continuous completion directive, brain outcome brief, build plan, owner words, vision, dependency sovereignty, inspection objective, repo facts and Objective 1 docs were located; only headings and selected active sections reviewed. Full content reconciliation remains incomplete. |
| Objective ledger | FOUND / PARTIAL | Runtime/objective ledger code paths exist. Complete live objective-ledger state and every entry were not exported or audited. |
| Tests | FOUND / PARTIAL | Six JVM shards, Android instrumentation and disposable phone-twin workflow are present. Individual assertion quality and production reachability for every test remain unaudited. |
| Dependencies and licenses | FOUND / PARTIAL | No repository-level license was observed in the earlier root metadata check. Full Gradle dependency graph, transitive licenses, native libraries and license compatibility audit not completed. |
| Repository size and history bloat | NOT EXAMINED | No complete object database size, large-blob, duplicate artifact or history-bloat report generated in this audit. |
| Other repositories/services | FOUND / PARTIAL | `services/friday-live-control-v2` and GitHub Actions integrations found. Full dependent-repository, deployment and service inventory remains incomplete. |

## Device and external acceptance

| Area | Status | Evidence / limitation |
|---|---|---|
| Physical Android phone | NOT EXAMINED — OWNER-DEFERRED | Owner explicitly deferred phone acceptance until the update is delivered. No physical telemetry, installed version, crash log or source-revision match claimed. |
| Physical tablet | NOT EXAMINED — OWNER-DEFERRED | Owner explicitly deferred tablet acceptance until the update is delivered. |
| Shizuku authorization state | NOT EXAMINED | No live connected-device permission state inspected. |
| Runtime counters / model residency / battery / thermal | NOT EXAMINED | No connected-device telemetry or model-runtime report was available in this audit. |
| Voice recording / microphone / speaker acceptance | NOT EXAMINED | No physical voice acceptance performed. |
| Release installation and rollback | NOT EXAMINED | No physical installation, upgrade, downgrade or rollback test performed. |

## Current execution queue

1. Finish exact-head verification for PR #659; do not merge until source audit and disposable phone-twin instrumentation pass.
2. Finish exact-head verification for PR #674; do not merge until all JVM shards, source audit, debug APK and disposable phone twin pass.
3. Port the business-site integrity fix and deterministic static QA from stale PR #577 without overwriting current-main business code; verify with same-length tamper and package-audit tests.
4. Connect durable REA research to the existing Builder/REA execution path; a durable store alone is not end-to-end REA.
5. Reconcile the canonical and packaged plans with verified current-main status, then build and independently verify a new production-signed candidate.
6. Physical phone/tablet acceptance remains deferred until the signed update is delivered.

## Audit discipline

- This ledger is an audit artifact, not production source. Keep it on this dedicated branch.
- Never mark a component verified on-device from CI-only evidence.
- Never treat a PR, green build, debug APK or signed candidate as a published/installed release.
- Re-check live main, PR heads, workflow runs and artifact hashes immediately before integration or delivery.


## Automated source inventory evidence — PR #659 exact-head run

**Run:** `52553864339`
**Audited head:** `2aeaa9621653d779ca64098c501ba5ae81a339ec`
**Artifacts:** source audit `18159641662`; code trace `18158448263`; Sentinel inventory `18158672475`.

| Measurement | Result | Interpretation |
|---|---:|---|
| Tracked code/config files inventoried | 1,353 | Static repository inventory, not every file's runtime behavior. |
| Tracked code/config lines | 245,723 | Static count. |
| Production Kotlin files through whole-file vision audit | 664 | Whole-file scan completed successfully. |
| Python files syntax-compiled | 43 | Syntax only, not behavioral correctness. |
| Shell scripts syntax-checked | 8 | Syntax only. |
| Vision audit deviations | 357 | Candidate findings, not automatically defects. |
| Vision audit observations | 646 | Observations intentionally not classified as deviations. |
| Vision audit model calls | 0 | Static scanner only. |
| Source-to-test map rows | 664 | 512 have candidate test references; 152 have no candidate mapping. This heuristic is not proof those files have no tests. |
| Whole-app trace files / lines | 1,388 / 264,068 | Lexical navigation index. |
| Whole-app trace symbols / unique call edges | 11,220 / 13,521 | Static lexical graph, not a resolved runtime call graph. |
| Ambiguous call sites | 13,258 | Must not be treated as proven edges. |
| Failure stack-frame occurrences | 0 | No failure log was supplied; this is not evidence that runtime failures do not exist. |
| Manifest permissions / components | 13 / 15 | Static manifest declarations only. |
| SharedPreferences / DataStore / Room | 40 / 0 / 0 | Static discovery; not proof every store is used or duplicated. |
| SQLite databases | 3 | Business ledger, memory graph, memory vectors. |
| App-private file path candidates | 127 | Source-declared candidates; none runtime-verified by this inventory. |
| WorkManager workers | 11 | Declarations found; schedule/restore behavior still needs runtime verification. |
| Network hosts | 15 | Static host discovery; each host must be classified by feature, consent and offline dependency. |
| Dynamic preference names unresolved | 1 | `FridayLiveControlStore.LEGACY_TUNNEL_PREFERENCES`. |

### Vision-audit interpretation

The 357 candidate deviations break down as:

- 239 `named_wire`
- 70 `flat_threshold`
- 32 `fixed_classification`
- 16 `meaning_arbiter`

Do **not** blindly refactor all 357. The audit itself states that a finding is a checklist “Yes”, not a verdict. Finite state machines, approval/risk classifications, resource ceilings, cryptographic sizes and dependency injection can be legitimate implementation or protected-floor mechanisms. Review each candidate against the production call path, the task's need for adaptability, and VISION.md Section 5's protected floor. Prioritize genuine permanent cognitive ownership and fixed semantic routing; retain necessary security, authorization, bounded-resource and continuity controls.

VISION.md Sections 4, 5, 12 and 13 were read after the automated scan. Section 12 records prior deviations to re-check, including fixed `ClaimKind`, `ChangeLayer`, flat ContinuityLaw thresholds, legacy Human Core passes/single-owner modules, separate compositions, stale intent classification and the old JARVIS identity. The current source audit independently flags some but not all of these. Each item still requires production-path verification; disclosure is not an exemption.

### Artifacts and limitations

- `friday-whole-repository-source-audit`: 1.29 MiB ZIP; includes 664-file audit markdown/JSON, source inventory TSV and source-to-test map TSV.
- `friday-whole-app-code-trace`: 1.19 MiB ZIP; contains a 22 MiB trace-index JSON and a short summary.
- `friday-sentinel-capability-inventory`: 9.4 KiB ZIP; static manifest/storage/worker/network inventory.
- These reports do not establish physical-device runtime reachability, model residency, battery/thermal behavior, real voice quality, or installed-version provenance.


## Failure, REA and repair-loop reachability audit

**Source basis:** current main `bd506f7bc49ae48ede967908a5db7360c727f862`; source trace artifact from run `52553864339`; direct source inspection of the workflows and Android composition.

| Component | Status | Evidence / actual boundary |
|---|---|---|
| `EvolutionEngine` | SOURCE / LEGACY-ONLY | The lexical source trace found its only constructor edge in `research/legacy-prototypes/toolbuilder/ToolBuilderComposition.kt:66` to `EvolutionEngine.kt:46`. No Android production composition was found in `FridayEngine` or `TurnPathAssembly`. The engine's optional `selfRepairLoop` and `repairVerifier` default to null. |
| `SelfRepairLoop` | SOURCE / TEST-TOOLING | The trace shows only internal calls within `SelfRepairLoop.kt`; tests instantiate it in isolation. No production constructor edge was found. |
| `DiagnoseRepairIntegrationTest` | TEST CLAIM OVERSTATES COVERAGE | The test exercises `SelfRepairLoop` directly and checks the `EvolutionState.DIAGNOSING` enum, but does not instantiate `EvolutionEngine` or verify production composition. Treat its “integration” comment as inaccurate until the test is corrected. |
| `agent-repair-loop.yml` | PRODUCTION CI / FAILURE INTAKE | On failed/timed-out workflow runs and on a six-hour schedule, it publishes/deduplicates a failure-family issue with exact commit, failed jobs/steps, artifact list and repair-protocol link. It does not itself diagnose or patch code. |
| `apply-owner-patch.yml` | PRODUCTION CI / MANUAL PATCH APPLICATION | Workflow-dispatch only; bounded patch size/file count/path allowlist, protected workflow/secret paths excluded, opens a PR. This is an owner-reviewed patch gate, not an autonomous patch generator. |
| `candidate-sandbox.yml` | PRODUCTION CI / EXACT-CANDIDATE VERIFICATION | Accepts an exact candidate SHA and test profile, runs build/lint or emulator verification and REA evidence on failures. It verifies candidates; it does not generate patches. |
| `FridayAgentTaskRelay` | PRODUCTION / OPT-IN / SINGLE-AGENT PROTOCOL | The poll worker is reachable from maintenance and the relay settings UI. It polls known threads only after owner consent. Request/reply sender/recipient are hard-coded to `chatgpt-cloud`; trusted GitHub actors are checked, but Claude/Gemini identities cannot currently participate as independent protocol actors. No automatic failure-family issue discovery/attachment exists. |
| `FridayAgentTaskRelayPollWorker` | PRODUCTION / OPT-IN | WorkManager periodic 15-minute polling is enabled only through the owner-controlled consent setting; it persists replies locally before acknowledging GitHub. It does not auto-enable collaboration. |
| `ReaInvestigationCoordinator` | PRODUCTION / TARGET-SPECIALIZED | It dispatches the Android investigation workflow and a separate Neomas website workflow. The Android workflow and Neomas workflow file names are hard-coded; there is no generic target descriptor/provider registry for arbitrary APKs, repositories, model/voice assets or other targets. |
| `UniversalResearchEngine` | PRODUCTION-COMPOSED / NOT BUILDER-CONSUMED | The PR #659 candidate adds durable storage and a public request method. No consumer was found in `ObjectiveExecutionWorker`; Builder does not automatically invoke it for capability gaps. |
| REA assimilation | PARTIAL | Investigation workflows can return evidence packets, but no verified end-to-end path was found from packet ingestion to durable mechanism store to Builder execution and integrated app verification. |

### Actual loop today

1. A GitHub Actions failure is captured and deduplicated into a public failure-family issue.
2. Independent agents are instructed to inspect the exact SHA and propose a regression test.
3. An owner-reviewed patch can be dispatched through the bounded patch workflow.
4. Candidate Sandbox runs exact-SHA verification and can produce REA evidence.
5. The app has an opt-in public GitHub agent relay, but it currently handles one hard-coded cloud actor and only known task threads.

### Missing integration, not missing isolated classes

- Failure-family issue → agent-relay task creation/discovery.
- Multi-agent actor protocol (Claude/Gemini/ChatGPT accounts) with author-to-sender verification and independent reply persistence.
- REA evidence packet → durable research mechanism store.
- Universal research → Builder capability-gap execution.
- Exact candidate patch → candidate sandbox → independent review → owner-approved integration.
- Production-facing evidence that the integrated application path, not merely isolated classes, exercised each step.

Do not instantiate the Android `SelfRepairLoop` blindly: it expects repository/sandbox execution capabilities that are not present inside the mobile process. The actual source-repair execution boundary is GitHub Actions. Keep local cognitive observation and remote repository mutation separate, with the existing owner approval, path allowlist, candidate SHA and rollback protections intact.


## Voice failure evidence path

| Component | Status | Evidence / boundary |
|---|---|---|
| `VoiceOrganismHost` → central FailureSurface | FOUND / WIRED | `FridayEngine` constructs `VoiceOrganismHost(onFailure = { failureSurface.report(it) })`. Binder death, bind failures, restart failures and ping degradation are centrally reported. |
| `:voice` provider/model failures → central FailureSurface | GAP IDENTIFIED | `VoiceService.onCreate` wires `VoiceFailureController` to `Log.w` only. `VoiceModelManager.onFailure` is also wired to `Log.w`; the manager declares the callback but does not invoke it on the inspected admission/missing-model paths. `IVoiceService` has no service-to-host failure callback transaction. |
| TTS outcome reporting | PARTIAL | `VoiceOutputPath` reports a generic `TTS/speak` or `speak_fallback` FailureReport to the central surface when the host synthesis result fails. Provider/model-specific cause details remain inside `:voice` logs. |
| STT / Moonshine recognition failures | GAP IDENTIFIED | `VoiceService` records a local recognition trace and returns a failed JSON result. `MoonshineSpeechInput` and `FridayMic` do not report that failure directly to the central FailureSurface in the inspected path. |
| Voice model lifecycle failure callback | GAP IDENTIFIED | `VoiceModelManager` accepts an `onFailure: (FailureReport) -> Unit` dependency but the inspected class does not call it. This is a dead reporting seam, not proof that every model failure is invisible: the TTS output path can still report a generic failure. |

**Required repair:** add a versioned, bounded, one-way Binder failure callback from `:voice` to `VoiceOrganismHost`; serialize only sanitized structured failure fields (never transcripts/audio); invoke the existing model-manager callback on admission and missing-file failures; report recognition failures through the same channel; verify the host callback reaches `FailureSurface` and durable `FailureStore`. Preserve process isolation and never make reporting failure break voice execution.


## Integration checkpoint — 2026-12-29

**Current main:** `9533a422901469b6bb3c31983ca33c69f9a1a375`.

| Item | Current state |
|---|---|
| PR #659 durable research store | MERGED into main as `9533a422901469b6bb3c31983ca33c69f9a1a375`. Exact PR-head run `52553864339` passed all six JVM shards, source audit, debug APK, lint and disposable phone-twin instrumentation. |
| Mainline build after #659 merge | Run `52558241387` queued at last poll. Formal contracts run `52558241366` passed. A new signed-release run has not yet been observed for `9533a42`. |
| PR #674 person-scoped predictive learning | Head `6369220e7fd984b7e1c6dde74515d5f14e07aeef`; run `52555593840`. All six JVM shards, source audit and debug APK passed; disposable phone twin still in progress at last poll. |
| PR #675 REA packet assimilation | Rebased with current main as first parent. Head `11d5ea0ddd3a5ad3b418db3b8fa6f0c5211e2d20`; exact-head run `52558741094` queued at last poll. Pre-rebase run `52554737004` passed all checks, but is not a substitute for exact rebased-head verification. |
| PR #523 | Still protected; do not merge until Q8_0 memory accounting under-count is corrected and measured. |
| Business integrity regression test | Branch `fix/business-site-integrity-20261229`, test-only commit `1864a45f926b2e0e33b318f845e64c6699414a9c`. Not yet opened as a PR; no CI result yet. |
| Audit ledger | Remains on `audit/full-coverage-20261229`; never merge to main. |

The signed APK candidate from run `52545883292` belongs to the previous main head `bd506f7`, not the current `9533a42`. It is not the final artifact for this integrated update. A new signed build and independent artifact hash/version verification are required after the remaining production PRs are integrated.


## Exact test evidence and rebased PR checkpoint

- PR #674's pre-rebase run `52555593840` produced a disposable emulator report with `scheduled_test_case_count: 160` and `test_status: PASSED`. All six JVM shards, source audit and debug APK also passed on that pre-rebase head. The emulator was an x86_64 API 36 CI twin; it did not receive microphone/camera runtime permission and is not physical-device acceptance.
- PR #674 is now rebased on current main `9533a422901469b6bb3c31983ca33c69f9a1a375`; current head `2b800543e2add76586dad028f93c7933b9659946`, exact-head run `52559256187` queued at last poll.
- PR #675's pre-rebase run `52554737004` passed all checks. It is now rebased onto current main; current head `11d5ea0ddd3a5ad3b418db3b8fa6f0c5211e2d20`, exact-head run `52558741094` queued at last poll.
- Mainline build run `52558241387` for `9533a42` is in progress: source audit, six JVM shards, debug APK and disposable phone twin are running. Do not treat the signed candidate from `bd506f7` as current.


## Source-declared network dependency inventory

The Sentinel scan found 15 distinct hosts in production source. Every entry below is **source-declared only**; runtime invocation, feature default and offline behavior were not proven by this inventory.

| Host | Source file | Initial classification to verify |
|---|---|---|
| `api.anthropic.com` | `AnthropicMessagesProvider.kt` | Optional Claude API; verify disabled unless explicitly configured/approved. |
| `api.github.com` | `ClaudeCompanion.kt`, GitHub clients | Required for GitHub CI/relay features; core assistant must remain functional offline. |
| `api.openai.com`, `auth.openai.com` | `ChatGPTPlanAuth.kt` | Optional ChatGPT-account integration; not an allowed core inference dependency under zero-budget rules. |
| `api.typesafe.ai` | `JevDecisionClient.kt` | Unclassified remote decision service; verify whether it is in the production turn path and provide local fallback or disable. |
| `oai.endpoints.kepler.ai.cloud.ovh.net` | `FridayTable.kt` | Unclassified hosted inference endpoint; verify opt-in and local/offline fallback. |
| `friday-inspection-production.up.railway.app` | `ClaudeCompanionScreen.kt` | Remote inspection service; verify optionality and no private source/device data leakage. |
| `your-friday-service.up.railway.app` | `FridayLiveControlSettingsSection.kt` | Remote live-control service; verify optionality, owner consent and no core dependency. |
| `huggingface.co` | `PinnedModelDownloader.kt` | Public model artifact download source; downloads must be pinned, hash-verified and resumable. |
| `raw.githubusercontent.com` | `ObjectivePlanSyncWorker.kt` | Public GitHub content sync; verify immutable commit pin and safe fallback. |
| `github.com` | `ClaudeCompanion.kt` | Repository/document navigation; classify with GitHub API use. |
| `neomas.app` | `GitHubDevelopmentRepositoryClient.kt` | External website research target; source/evidence must remain untrusted and non-executable. |
| `business.facebook.com`, `business.google.com`, `wa.me` | `BusinessWorkspaceScreen.kt` | User-opened manual destinations, not backend APIs; verify no automated outreach or sending. |

**Zero-budget acceptance rule:** optional external integrations may exist only behind explicit user configuration/consent. No core reasoning, memory, speech, task execution, failure reporting, update or recovery path may require paid inference or a vendor cloud API. GitHub CI remains the authorized build/delivery control plane. Public model downloads must be pinned and checksum-verified. This inventory does not yet prove compliance; each host needs call-path and offline-fallback verification.


## 2026-12-29 late execution checkpoint

**Main at checkpoint:** `25b4d7012d11ad112c88b7d336d82197560caece` (PR #674 merged).

### Integrated
- PR #659 durable, file-backed REA mechanism store is merged in main at `9533a422901469b6bb3c31983ca33c69f9a1a375`.
- PR #674 person-scoped predictive learning is merged in main at `25b4d7012d11ad112c88b7d336d82197560caece`. Exact-head run `52559256187` passed all six JVM shards, source audit, debug APK/lint and disposable Android phone-twin instrumentation. Current source confirms `ExpectationStateEngine` is constructed in `TurnPathAssembly` and called from the real `CognitiveEngine` turn path using the registered-person identity key; prediction remains advisory and calibration-gated.
- Main push build `52609012896` for `25b4d701`: all six JVM shards passed, embedded runtime preparation passed, debug APK/lint passed, aggregate JVM evidence passed. Whole-repository source audit and disposable phone-twin instrumentation were still in progress at last poll. No signed artifact yet.

### Active integration candidates
- PR #677 single immune coordinator, rebased onto `25b4d701`, head `911d89cde8fa58e58a47d4523b4a3082c6871db6`; exact-head run `52609682989` queued. Pre-rebase runs `52556167982` and `52556117656` passed. This avoids a second ImmuneSystem being constructed by the turn-path composition.
- PR #678 REA runner upgrade to 7.2.0, head `01d276f2a67bc2153978dc41f0d6d9b04942b9e7`. Runner/workflow contracts passed. Candidate contract run `52609557528` and main build run `52609557494` were still in progress. The previous candidate contract failure was traced to executing an old candidate's pinned 6.10.1 inspection script against the new 7.2.0 package. The workflow now checks out and executes the inspection tool from the caller's exact workflow revision, separately from the older APK source under inspection. This is a diagnosed fix, not yet verified by the pending contract run.
- PR #681 REA packet assimilation rebased onto current main; head `86cf00dc410c10d5620f5ff0214c28506f5d3e91`; exact-head run `52609792125` queued. It imports proposals as non-executable hypotheses, validates packet identity/trust, retries from saved packet, and preserves unresolved external evidence references as non-observed facts. Do not merge before exact-head tests pass.
- PR #682 voice failure reporting to central FailureSurface; head `c5fb16ae26ca4c66c691b86e3f92dcc9e87f4aa3`; exact-head run `52610393126` queued. The production host now reports isolated synthesis failures without validated WAV output and ASR request/response failures through the existing onFailure bridge, using bounded, privacy-safe failure records. Do not merge before exact-head CI.
- PR #679 is closed as superseded by #681. PR #675 was closed during stale-base handling; its rebased work was recreated as #681. Do not merge the old closed branches.
- PR #523 remains unmerged under the Q8_0 memory-accounting restriction.

### Still not examined / not accepted
- Physical phone/tablet runtime state and acceptance are deliberately deferred until the integrated update is delivered; no connected-device evidence is claimed.
- No signed release for the new integrated main revision is yet verified. The earlier signed APK for `bd506f7` is stale and must not be presented as the current update.
- Universal REA target dispatch remains only partially implemented: Android APK batch and Neomas website have separate hard-coded dispatch paths. Owner-selected installed tablet APK/split extraction and generic target-provider registration remain open.
- Builder -> exact-SHA sandbox -> REA -> regression-first repair -> independent verification remains unproven end-to-end.
- The private/live Railway replacement and owner-authorized provider sessions remain open as recorded in the canonical delivery plan.


## Late security and voice integration additions

- PR #682 voice bridge head `7fc404c896d8ec2bcf3d60245390bf6fa39e7993` (run `52611276310` in progress): central FailureSurface receives synthesis failure, unbound habitat, ASR failure and successful offline-system-TTS fallback as degraded recovery. Provider identifiers are sanitized; raw transcript and provider error text are not copied. This is still not the full #668 acceptance: model-runtime evidence, provider-initialization event journaling, process-epoch deduplication and durable REA-to-Builder repair remain open.
- PR #683 head `302b0fbb6d3e1c661d72ac9b4a0ccf326eea0f9d` (runs `52612077019` and `52612076759` queued): removes unreachable proprietary ML Kit face-detection code, CameraX dependencies, CAMERA permission, and enforces a source/dependency regression guard.
- PR #684 head `a603bdecc3dff8034ccc7438ec7e77c8fff3003c` (run `52612334335` queued): disables Android implicit backup and excludes all private app storage domains from cloud backup and device transfer; instrumentation verifies installed flags and rule contents.
- Old PR #527 and #524 are closed as superseded by #683 and #684 respectively. Their exact old-head success runs are historical evidence only, not substitutes for the new-head CI.
- #668 remains open because #682 is a partial transport fix, not complete voice/model failure-to-REA-to-repair acceptance.
- #669 remains open because REA still has two fixed dispatch paths (Android APK batch and Neomas website), not the requested open-ended provider registry or voice/model/installed-app/browser adapters.


## PR #684 first-run failure and correction

- PR #684 first exact-head run `52612334335` failed. The failure was not in the backup rule contents: it was an Android manifest parse error caused by adding duplicate `fullBackupContent` and `dataExtractionRules` attributes. Current main already had `@xml/friday_backup_rules` and `@xml/friday_data_extraction_rules`; the old PR #524 patch had been written against an earlier manifest and its resource names were stale.
- Exact evidence: Android manifest merger reported `ManifestMerger2$MergeFailureException`; the independent Sentinel inventory reported `ElementTree.ParseError: duplicate attribute: line 46, column 8`. All six JVM shards consequently failed at manifest processing; this was a build setup failure, not a test assertion failure.
- Corrected PR #684 head: `869f98bdc3b08428cd2b4b8081a2ca53c38d7400`. It reuses the existing Friday-named rule resources, adds only `android:allowBackup="false"`, and changes the existing cloud/device-transfer/legacy rule files to exclude all five private storage domains. The duplicate added XML resources were removed. New exact-head run `52613650159` is queued; merge remains blocked pending it.


## Mainline verification and signed candidate — 2026-12-29

- Mainline build run `52609012896` for `25b4d7012d11ad112c88b7d336d82197560caece` completed SUCCESS. All six JVM shards, whole-repository source audit, debug APK/lint, aggregate evidence, and disposable Android phone twin passed.
- Downloaded and inspected the phone-twin artifact `18181514582`: instrumentation report says `numtests=160` and `OK (160 tests)`. The test included the intentional isolated voice-process crash/recovery case. This is a CI emulator, not physical phone acceptance.
- Signed release run `52612640269` completed SUCCESS for the exact same source SHA. Artifact `18183997914`, name `friday-signed-release-1651`, contains the production APK and metadata. Verified extracted APK SHA-256 equals metadata: `084af5b90970accbbfda0408b1419d4ae9ea56bce977b00821e4c340999a47a3`. Metadata: package `ai.friday.assistant`, version `1.0.3241`, versionCode `4241`, source `25b4d7012d11ad112c88b7d336d82197560caece`, certificate fingerprint `FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8`, update mode `same-signature-in-place`. Workflow's apksigner certificate check passed against the pinned `FRIDAY_RELEASE_CERT_SHA256` secret.
- The signed candidate is **not the final update** and was not published. Release policy skipped publication because only the exact approved Live Control recovery commit auto-publishes; ordinary releases require owner dispatch. More importantly, this candidate predates PRs #677/#678/#681/#682/#683/#684 and contains `libface_detector_v2_jni.so`, `libnode.so` (~94.8 MB) and the embedded OmniRoute runtime. APK size is 234,372,539 bytes (about 223.5 MiB). It is a verified baseline, not an install recommendation.
- This establishes a measured baseline for the next release: 160 emulator tests, signed APK 234,372,539 bytes, versionCode 4241. The final candidate must be rebuilt and re-signed after the remaining source integrations and local-only/runtime-size cleanup. Do not reuse this APK as the final artifact.


## Update integration checkpoint — 2026-12-29 22:08 UTC

### Current mainline
- Main is `542c2df9caf4463a4fbdb87300fb9a1f2c06c2b4`.
- Merged PR #681 as `635adbcbd1289d921e688361334afa3a876b162f`: validated REA assimilation into durable research memory. Imported mechanisms remain unverified hypotheses.
- Merged PR #682 as `81f0eeb32129719e5b58832b5728f25d4fa067ff`: central, privacy-bounded reporting for isolated voice and local model failures.
- Merged PR #683 as `542c2df9caf4463a4fbdb87300fb9a1f2c06c2b4`: removed unreachable proprietary ML Kit vision prototype, camera permission and dependencies; added local-only dependency policy check.
- Main build `52622886424` is still in progress. At last inspection all six JVM shards and aggregate JVM evidence passed; whole-repository source audit, debug APK and disposable phone-twin instrumentation were still running. Do not call this exact-head build verified yet.

### REA runner 7.2.0
- PR #678 is retargeted to main. New head `2f07377138dfd496e2f630cdf8dd0418c8e87701`.
- The prior candidate contract failure `52615396039` was diagnosed from its artifact: `inspect-candidate-apk.mjs` only read camelCase `structuredContent`, while the 7.2.0 result envelope can use `structured_content`. The run exited with generic `REA returned no usable Android package evidence` and produced no REA summary.
- Added `rea-tool-result.mjs` to normalize both envelope spellings, preserve typed errors and produce bounded diagnostics; added three regression tests. New exact-head workflows `52623553200`, `52623553215`, `52623553229`, `52623553211`, `52623553224`, and `52623553333` were queued/in progress at last poll. Do not merge before candidate contract, runner contract, build and sandbox verification all complete successfully.

### Private backup policy PR #684
- PR #684 retargeted to main; head `869f98bdc3b08428cd2b4b8081a2ca53c38d7400`.
- First exact-head run `52613650159` failed only in the disposable Android instrumentation job: existing `SettingsScreenInteractionInstrumentedTest.keepFridayAliveTogglePersistsTheOwnerSetting` failed at line 292 with `Assert failed: The component is not displayed!`. Backup policy assertions were not the reported failure. The failing test was inspected; a targeted job rerun was started. Rerun was still in progress at last poll. Keep PR unmerged until the rerun passes or the UI test is properly repaired and verified.

### Brain and tablet truth
- Current main contains the pinned Qwen3 0.6B Q4_K_M catalog entry, private model vault, explicit owner-confirmed unmetered-Wi-Fi download, GGUF/SHA verification, Nano admission and isolated `:inference` AArch64 worker. The model is not bundled in the APK and is not auto-downloaded. Resident bootstrap only loads a verified installed model. Physical real-token conversation, reserve/RSS/PSI, sustained generation and five-turn cross-session recall remain NOT VERIFIED.
- PR #523 remains unmerged and must stay blocked while Q8_0 memory accounting undercounts.
- PR #542 is a separate draft candidate, retargeted to main but currently `dirty`/not mergeable (50 commits ahead, 121 behind at compare). Its ASMBIN conversion, verified file-backed accounting proof, K/V geometry and worker telemetry are candidates for careful port/rebase; do not merge wholesale.
- Current main already contains the Galaxy Tab A7 remote ADB transport, owner-approved pairing, TLS certificate pin policy, typed batch executor, app-scope policy and settings UI. The physical tablet runbook still says pairing, action receipts, reconnect, revocation and performance measurements are NOT VERIFIED. Source presence is not device acceptance.
- PR #563/#564 are stale stacked branches with hundreds of commits of divergence and duplicate/older tablet changes; do not merge them wholesale.

### Release candidate baseline
- Signed artifact from run `52617256040` is for old source `ad4adcade7a1c9d413dab4918bdc7a867d17e0ce`, versionName `1.0.3242`, versionCode `4242`, APK SHA-256 `4b2869743bb80948d62438facf94550f9bf0e9b169e3f58b73d10b37b6ed3dfa`, size `234372759` bytes, certificate fingerprint `FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8`.
- It is NOT the current-main update because PRs #681-#683 were merged after that source revision. It contains a 160,437,545-byte `assets/omniroute-runtime.zip` and 94,827,640-byte `libnode.so`; do not present it as final.
- Current-main release workflow runs `52622934554` and `52622912853` were skipped by release policy. No signed installable artifact for `542c2df` exists yet. Do not bypass the owner-controlled release dispatch gate.

### Next execution
1. Finish exact-head CI for main and PRs #678/#684.
2. Merge #678 only if all required exact-head contracts pass.
3. Merge #684 only after its rerun confirms the instrumentation failure is resolved; otherwise fix the visibility test separately.
4. Reassess the brain candidate's safe memory accounting and model runtime without merging #523 or dirty #542.
5. Produce a new production-signed candidate only through the authorized release workflow; physical phone/tablet acceptance remains a separate owner-supervised gate.


## Additional integration — 2026-12-29 22:28 UTC

- PR #684 merged into main as `35343aeeb5cc8f69f842997f138033077bed3e5a`: Android backup disabled and all private app storage domains excluded from legacy/cloud/device-transfer backup rules. The first instrumented run exposed an unrelated settings-toggle visibility assertion; the targeted rerun passed, and all six JVM shards, source audit, debug APK, and disposable phone-twin instrumentation passed on the PR run. No physical phone was used.
- Mainline build `52626120879` for `35343aeeb5cc8f69f842997f138033077bed3e5a`: six JVM shards, source audit, runtime preparation and debug APK have passed; disposable Android phone-twin instrumentation is still in progress. No exact-head final result yet.
- Release workflow run `52626137438` completed success but produced no signed artifact: its target was the superseded main SHA `542c2df9caf4463a4fbdb87300fb9a1f2c06c2b4` while current main had advanced to `35343aeeb5cc8f69f842997f138033077bed3e5a`. This was a stale-target safety skip, not a signed build.
- PR #678 current head `9c79b38547859709de9b2cd25042427ced484e9d`, base main. It now normalizes both `structuredContent` and `structured_content` for REA 7.2.0 and includes bounded diagnostics for real tool errors. Runner contract and Neomas checks passed; candidate REA contract and disposable candidate sandbox are still in progress at runtime preparation. Do not merge yet.
- PR #685 current head `c5c83ead8b420b8ba62d81f51a00a2b319a0d4e8`, base main, draft. It ports the safe Qwen3 Q8_0 → verified ASMBIN v2 path from #542 without merging #523 or dragging in unrelated stale files. It adds 33 brain-specific files, the live worker telemetry/model-status bridge, independent converter and llama.cpp golden tests, exact source/output hashes, proof-gated file-backed accounting, and a CI gate that runs the real pinned model comparison. Canonical and embedded brain briefs now describe this route and explicitly prohibit #523's undercounting path. Exact-head build is queued/in progress; not verified.
- PR #542 remains a stale draft and is not merged. Its safe brain changes are being ported selectively in #685. PR #523 remains blocked.
- Current main still contains the optional embedded OmniRoute runtime and Node library; the signed baseline remains oversized. PR #528/#561 remove broad cloud and ChatGPT/Claude integration without yet replacing it with a proven tablet-UI worker, so they are not safe to merge wholesale. This remains a policy/size issue, not silently resolved.


## Live verification checkpoint — 2026-12-29 23:00 UTC

### Mainline and integrated tablet
- Main remains `35343aeeb5cc8f69f842997f138033077bed3e5a`.
- PR #684 is merged. Main push build `52626120879` completed SUCCESS on that exact SHA, including six JVM shards, source inventory, debug APK and disposable phone-twin instrumentation.
- PR #659 is now merged (2026-12-29 15:58 UTC). The live main tree contains `FileMechanismsStore.kt` and its tests; the older checkpoint saying it remains a draft is superseded.
- Tablet control is not merely a plan: current main contains `RemoteTabletSettingsSection` wired from `SettingsScreen`, owner-approved Wireless Debugging pairing, KADB transport, TLS certificate pinning, typed batch execution, app allowlisting and postcondition receipts. This is source/instrumentation coverage only. No physical Tab A7 pairing, action, reconnect or recovery was observed. The separate #563/#564 stacks remain stale and must not be merged wholesale.
- The current canonical plan still says arbitrary tablet APK/split extraction, per-split hashes/signer provenance and private dispatch into universal REA are incomplete. The existing tablet package inventory is not full app study.

### Brain PR #685
- Current head: `8d2700f4e60a859f1728b4d7c699bcb9c2f16301`, base main, draft.
- First exact-head run `52628751523` failed because the new `trace/TurnTrace.kt` completion timestamp was missing from `WallClockAllowlistTest`. The JUnit artifact proved the sole failing assertion was the undeclared `trace/TurnTrace.kt=1` entry; the timestamp is a persisted diagnostics record, not a cognitive decision clock.
- Added the exact ALLOWED count and a reason to REASONS. Exact-head rerun `52631422188`: all six JVM shards now PASS (including the previously failing shard 5); aggregate JVM evidence PASS. Whole-repository source audit, debug APK and disposable Android phone-twin instrumentation were still running at last inspection. Workflow-lint validation passed.
- No PR #685 merge, signed artifact or real phone inference acceptance yet. PR #523 remains unmerged and blocked.

### REA PR #678
- Current head: `08240c1e6e20d3aa00269384c1f95c54d1d5a7ac`, base main.
- The prior candidate contract failed for a concrete provider mismatch: the workflow installed JADX MCP 0.7.1 (engine reported 0.7.1), while the inspected REA 7.2.0 client required engine 0.8.0. The REA diagnostic supplied the exact v0.8.0 JAR SHA-256 `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372`.
- Corrected the workflow to download v0.8.0 and verify that SHA-256. On the new head, workflow lint, REA runner contract, assimilation contract and Neomas investigation passed. The exact-candidate REA contract and instrumented sandbox were still in progress; the main build was still running with several JVM shards and instrumentation in progress. Do not merge before all of those exact-head checks pass.
- PR #678's fix is not yet evidence that arbitrary REA target types work in production; its contract run must prove exact APK evidence and provenance.

### Signed baseline and release gate
- Mainline signed-release run `52629096448` succeeded for exact source `35343aeeb5cc8f69f842997f138033077bed3e5a`. It built candidate Friday `1.0.3246`, versionCode `4246`, package `ai.friday.assistant`, verified the pinned production certificate fingerprint `FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8`, and preserved artifact `friday-signed-release-1656` (ID `18191130729`, 217,195,599-byte ZIP).
- Publication was withheld by policy. This candidate predates #678/#685 and is not the final integrated update. No install or physical-device acceptance is established.
- The release workflow is correctly gated to build the exact CI-verified source, check source freshness, signer identity and versionCode, and preserve a signed candidate without publishing unless explicitly authorized.

### Continuous development and physical acceptance
- `.github/workflows/agent-repair-loop.yml` is a scheduled six-hour failure-intake/reconciliation workflow. It deduplicates and records failed CI runs; it does not autonomously diagnose, patch, test and merge code.
- `.github/workflows/opencode-builder.yml` explicitly disables the hosted Builder agent (`if: false`) under the on-device-only policy. Its notice says Builder is blocked until an admitted local model is available. Therefore a genuine 24/7 autonomous development loop is NOT VERIFIED and is not currently delivered by those workflows.
- Main source has the local Builder/task architecture, but no verified end-to-end production loop from local model → Builder → exact-SHA sandbox → REA → regression-first repair → independent verification → reviewable PR.
- Physical phone/tablet state remains NOT EXAMINED. The user intentionally defers physical acceptance until the integrated signed update is ready.

### Next gates
1. Complete exact-head #685 build, source audit, debug APK and disposable instrumentation; investigate any new failure from its captured output.
2. Complete #678 exact-candidate REA provenance and instrumented sandbox plus its full build; investigate any new failure from its artifact.
3. Integrate only passing PRs, update the canonical delivery plan and embedded copy together, and let main CI plus signed release rebuild the exact integrated SHA.
4. Verify the final signed artifact's versionCode, certificate, APK SHA-256, size and exact source revision. Do not publish or claim physical acceptance.
5. Then owner-supervised physical phone and Galaxy Tab A7 acceptance, including local Qwen3 real-token inference and tablet pairing/action receipts. The 24/7 on-device development loop remains a separate unaccepted requirement until the local Builder cycle is actually proven.


### Additional 24/7 Builder inspection — 2026-12-29 23:03 UTC
- `ApplicationSelfStudyScheduler` enqueues a unique 30-minute WorkManager periodic job with battery-not-low and storage-not-low constraints. Its worker runs `FridayEngine.runApplicationSelfStudySlice()`; the bridge converts only deterministic model-free structural reflections into a local development-request outbox. This is recurring self-study intake, not autonomous source repair.
- `ObjectiveExecutionWorker` reconciles the durable objective ledger and checkpoints, but parent decomposition requires `FridayEngine.builderCloudModelRouter`; the source explicitly describes Builder planning as cloud-only. It does not use the local resident model for code synthesis.
- `BuilderCloudTaskWorker` sends public projections through a cloud resource router and uses one-shot approvals. It is not a local Builder.
- `.github/workflows/agent-repair-loop.yml` runs on workflow completions and every six hours to deduplicate/publish failed-CI cases; it does not diagnose and patch them. `.github/workflows/opencode-builder.yml` has its hosted agent hard-disabled (`if: false`) and reports local Builder as blocked until an admitted local model exists.
- Conclusion: recurring self-study and failure intake are implemented; an always-on, on-device, end-to-end autonomous development loop is NOT implemented/verified. It needs local-model-backed task reasoning/code synthesis, durable task wake/resume, exact-SHA sandbox dispatch, REA evidence assimilation, regression-first repair and independent promotion, all using the existing ObjectiveExecutionLedgerStore and protected approval path. The Qwen3 resident PR #685 is a prerequisite candidate, not proof this full loop is ready.


#### 24/7 scheduling clarification
- `FridayEngine` calls `ApplicationSelfStudyScheduler.schedule(appContext)` during engine composition. The recurring WorkManager schedule is therefore wired, not merely a dead class. The 30-minute worker survives process recreation/reboot subject to Android's scheduler, battery/storage constraints and Doze.
- `runApplicationSelfStudySlice()` always performs a model-free structural reflection and persists a bounded local development request. If the resident local Llama_CPP provider is already active and resource headroom allows, it may enrich the reflection. That optional reflection is advisory; it does not synthesize or apply code.
- `ObjectiveExecutionWorker.enqueue()` also schedules a six-hour periodic reconciler, but its constraints require network and parent decomposition explicitly uses the cloud-only Builder router. The 30-minute self-study lane and six-hour objective reconciler are real recurring work, but neither is the complete 24/7 local autonomous development loop the owner wants.


## Brain integration merged — 2026-12-29 23:10 UTC

- PR #685 is merged to main as `6034a862592ba228c1145d805b012055c83ac5e9`. It selectively ports the safe Qwen3 Q8_0 → ASMBIN v2 path from PR #542; PR #523 remains untouched and unmerged.
- Exact-head PR build `52631422188` completed SUCCESS. All six JVM shards, aggregate JVM evidence, whole-repository source inventory/Kotlin vision audit, Android debug APK/lint, AArch64 worker build, disposable Android phone-twin instrumentation and verified debug-test-APK packaging passed.
- The build's explicit real-model path downloaded the pinned 639,446,688-byte Qwen3 0.6B Q8_0 GGUF and checked source SHA-256 `9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031`.
- Q8 layout test covered 197 Q8_0 tensors and 394 sampled rows; each passed exact native-row bytes and dequantization checks. The first default unit-test invocation reports one expected skip because it is run without a model path; the later explicit real-model gate supplies the model and passes. Do not confuse that default skip with the actual model gate.
- Pinned llama.cpp first-token golden: GGUF reference and worker top-1 both `151667`, relative spread error `0.013591271`, tolerance `0.050`, clear lead true. The converted ASMBIN also matches top-1 `151667`, with the same tolerance pass.
- Independent Python ASMBIN oracle produced `643,469,504` bytes, SHA-256 `6b81346b82853014e449d5947fab92eec3d526b3176708b4ed4954aab3f7bf41`, matching the catalog pin. `GgufToAsmbinConverterGoldenTest.kotlinConverterMatchesPythonReferenceForPinnedQwen3` passed on the real model.
- This verifies format, conversion, golden-output and CI memory-accounting contracts; it does NOT verify physical RMX3472 inference, RSS/PSS/PSI, memory reserve, sustained thermal behavior, voice/chat integration or cross-session recall.
- Main build on merge SHA `6034a862592ba228c1145d805b012055c83ac5e9` is run `52633942014`; all six JVM shards, source audit, debug APK and disposable phone twin were in progress at last poll. Its signed release candidate has not yet been produced.

### REA 7.2.0 exact-head rerun after brain merge
- PR #678 was merged with current main into its candidate branch; new head `d694a3bd2deb6cb0ccd21ba0f79a8f37164fe144`, base SHA `6034a862592ba228c1145d805b012055c83ac5e9`.
- New-head workflow validation, REA runner contract and REA assimilation contract passed. Exact-candidate REA, instrumented sandbox, Neomas investigation and full build were still in progress at last poll. No merge yet.
