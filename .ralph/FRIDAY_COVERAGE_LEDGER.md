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
