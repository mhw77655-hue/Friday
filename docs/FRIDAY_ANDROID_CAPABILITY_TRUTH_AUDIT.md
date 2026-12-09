# Friday Android application capability truth audit

**Status:** first source-grounded inventory; runtime acceptance is incomplete  
**Baseline branch:** `main`  
**Baseline commit:** `384d05efe29f7d60bd7d97838e6677cd06cc9b41`  
**Authority:** `.ralph/FRIDAY_DELIVERY_PLAN.md`, `AGENTS.md`, and the latest owner corrections in `.ralph/VISION.md`  
**Scope:** production Android app under `mobile/app`

This document is an evidence ledger, not a second roadmap. It records what the source currently declares and what has or has not been proven. A composable, route, class, unit test, or CI build is not proof that an installed-phone workflow works.

## 1. Evidence rules

Every capability must be classified with both an implementation status and a runtime verification status:

- **VERIFIED_WORKING** — the actual production path completed the intended operation on the target environment, with retained evidence.
- **PARTIAL** — a real subset works, but the complete user outcome or required integration is not proven.
- **BROKEN** — a reproducible failure exists on the production path, with the failing boundary identified.
- **UNAVAILABLE_BY_DESIGN** — intentionally absent or explicitly developer-only; not presented as a live user capability.
- **UNVERIFIED** — source exists or is wired, but production execution evidence is insufficient.

Disposition is separate: **KEEP**, **REPAIR**, **REBUILD**, **REMOVE_FROM_PRODUCT_SURFACE**, or **DEFER**. Do not delete implementation merely because its runtime state is unverified; inspect dependencies, migration, persisted data, tests and rollback first.

## 2. Frozen source baseline

- Repository: `mhw77655-hue/Friday`, public, default branch `main`.
- GitHub repository connector reports read/write/admin permissions for this engineering session. This is not the Friday handset's credential or proof of its in-app GitHub link.
- Main commit at audit start: `384d05efe29f7d60bd7d97838e6677cd06cc9b41`.
- The Android app is under `mobile/app`; current package/application identity is `ai.friday.assistant`.
- The main navigation graph is declared in `mobile/app/src/main/java/ai/friday/assistant/ui/navigation/FridayNavHost.kt`.
- The graph does not render its normal destinations until `EngineAccess.readinessState` is `Ready`; otherwise it shows `WakingSurface`.
- The app manifest declares network, microphone, camera, notification, boot, foreground-service, install-package and write-settings permissions, plus voice interaction, accessibility, notification-listener, runtime, inference, Shizuku and WorkManager service/provider components. Each permission and component requires an owner/value/actual-use audit before removal.
- `SettingsScreen.kt` is 109,642 bytes at this baseline. It mixes multiple independent integration, account, runtime, update, permission and diagnostic concerns. This is a strong maintainability risk and a migration candidate, not permission to delete the working controls or stored preferences wholesale.
- `UnstartedScreens.kt` is 33,306 bytes and contains the composables `MissionsScreen`, `SandboxScreen` and `MemoryScreen`. The filename is not a reliable capability status; inspect each function and its backing implementation.

## 3. Navigation and product-surface inventory

The production navigation host declares 21 routes. The More sheet exposes 16 destinations; the bottom bar exposes Home, Talk, Individual and More. Source reachability and production behavior must be tested separately.

| Route | Screen | Source evidence / current finding | Runtime status | Initial disposition |
|---|---|---|---|---|
| `home` | HomeScreen | Reads local Individual/cognitive state and voice-output slot; offers navigation to Talk, Objectives, Tools and Individual. | UNVERIFIED on handset | KEEP / REPAIR from evidence |
| `conversation` | ConversationScreen | Uses ConversationViewModel and BodyCoordinator readiness; real conversation UI exists. | UNVERIFIED end-to-end, including offline and voice | KEEP / REPAIR |
| `missions` | MissionsScreen | Reads cognitive state and objective ledger; can persist a goal when no current goal exists. Goal presence is not execution. | PARTIAL source behavior; execution unverified | KEEP / REBUILD execution truth |
| `memory` | MemoryScreen | Reads local memory graph/history and invokes REA investigation coordinator. | PARTIAL source behavior; causal learning and durable user outcome unverified | KEEP / REPAIR |
| `tools` | ToolsScreen | Renders capability snapshot rows under ACTIVE / CANNOT YET; no direct tool execution is visible in this screen. | PARTIAL: status surface only | REBUILD as truthful capability/action surface |
| `system` | SystemScreen | Uses DiagnosticsViewModel StateFlows and exports incident evidence. | PARTIAL source wiring; signal accuracy and handset operation unverified | KEEP / REPAIR |
| `sandbox` | SandboxScreen | Explicitly says component-cycle preview is a developer test, not Friday's live presence; renders an empty state. Not exposed in current More sheet. | UNAVAILABLE_BY_DESIGN for product use | REMOVE_FROM_PRODUCT_SURFACE; retain dev test separately if needed |
| `settings` | SettingsScreen | 109,642-byte mixed settings screen; includes credential, provider, runtime, update and diagnostics controls. | PARTIAL; every control needs individual acceptance | REBUILD incrementally; preserve settings/data |
| `task_inbox` | TaskInboxScreen | Requires EngineAccess.taskInbox(); shows WakingSurface if manager absent. | UNVERIFIED on handset | KEEP / REPAIR |
| `approvals` | ApprovalsScreen | Requires EngineAccess.approvalQueue(); manager-gated. | UNVERIFIED; approval-to-single-use-execution must be separately proven | KEEP / REPAIR |
| `alerts` | AlertsScreen | Requires EngineAccess.alertStore(); manager-gated. | UNVERIFIED; dismissal repair is in PR #407 | KEEP / REPAIR |
| `sessions` | SessionsScreen | Requires EngineAccess.sessionManager(); manager-gated. | UNVERIFIED; history detail repair is in PR #405 | KEEP / REPAIR |
| `bootstrap` | BootstrapScreen | Requires EngineAccess.bootstrapManager(); manager-gated. | UNVERIFIED | KEEP / REPAIR |
| `environment` | EnvironmentScreen | Requires EngineAccess.environmentManager(); manager-gated. | UNVERIFIED; profile activation must remain fail-closed | KEEP / REPAIR |
| `model` | ModelScreen | Uses ModelManager, importer/library and provider lifecycle APIs. | PARTIAL source implementation; native generation is not proven | KEEP / REBUILD lifecycle truth |
| `model_simulation` | ModelSimulationScreen | Separate model-free device-lab screen exists. | UNVERIFIED; must not be confused with real model inference | DEFER or keep explicitly as test lab |
| `vision` | VisionScreen | Screen exists and is registered. | UNVERIFIED on handset | DEFER pending outcome test |
| `video_knowledge` | VideoKnowledgeScreen | Screen exists and is registered. | UNVERIFIED on handset | DEFER pending outcome test |
| `voice_studio` | VoiceStudioScreen | Screen exists and is registered. | UNVERIFIED on handset | KEEP / REPAIR; voice is a priority |
| `ai_table` | FridayTableScreen | Screen exists and is registered. | UNVERIFIED; connected account and real task outcome must be tested | DEFER pending outcome test |
| `individual` | IndividualScreen | Reads local Individual experience and association snapshots. | PARTIAL source behavior; continuity across process/reboot/provider changes unverified | KEEP / REPAIR |

### Navigation findings

1. A declared route is not necessarily reachable from a user-facing navigation surface. The `sandbox` route is registered but absent from the current More sheet and explicitly describes itself as a developer test.
2. `task_detail/{taskId}` is not in this baseline's navigation graph. PR #408 proposes the route; it is not yet integrated into this baseline.
3. Several routes gate on a typed EngineAccess manager and display WakingSurface when unavailable. The audit must distinguish a manager being non-null from the user's requested operation succeeding.
4. The navigation host's global readiness gate means a startup failure can prevent access to otherwise independent screens. Test recovery and diagnostic access when the engine fails to wake.

## 4. GitHub integration: implementation is real; handset connection is not proven

### Source evidence

The app contains a concrete GitHub implementation under `mobile/app/src/main/java/ai/friday/assistant/github/reporting/`:

- `GitHubCredentialStore.kt` stores a fine-grained token encrypted with an Android Keystore AES-GCM key, and supports local revocation.
- `GitHubDevelopmentRepositoryClient.kt` implements repository reads, isolated candidate branch/commit/PR creation and fixed workflow operations. Its class contract explicitly says it cannot merge, publish releases or access signing keys.
- `FridayAgentTaskRelay.kt` implements bounded, versioned, public-only task messages and task-thread coordination.
- `FridayAgentRelaySettingsSection.kt` exposes public task collaboration, trusted-actor allowlisting and explicit enablement.
- `SettingsScreen.kt` contains manual fine-grained token entry, encrypted save/remove, a repository-access verification action, and sanitized-report controls.
- `GitHubCredentialStoreInstrumentedTest.kt` covers Android Keystore round-trip and local revocation.
- `GitHubDevelopmentRepositoryClientTest.kt` covers candidate PR publication/recovery against MockWebServer test fixtures. These are not live GitHub tests.

### Critical distinction

This is **not a one-tap GitHub OAuth sign-in flow** in the inspected app source. The current flow is owner-supplied fine-grained personal access token (PAT) entered in Settings and encrypted locally. The manifest has no GitHub OAuth callback/deep-link intent filter.

The live Friday Builder inspection reports `github_repository_credential_missing`. Therefore the phone currently has no credential available to Builder. The source implementation is not fake, but the actual handset connection and Builder's use of it are **UNVERIFIED / BLOCKED**.

### Required end-to-end acceptance

1. On the installed app, verify credential is absent/present without exposing token text.
2. Confirm the owner can save a repository-limited fine-grained token and that it survives process death/restart.
3. Verify the app's `Verify Friday development repository access` action reads the intended repository and canonical plan.
4. Use a dedicated test branch or harmless reversible probe to prove Contents write and Pull requests write, then verify the created artifact from GitHub independently.
5. Prove Actions read/write only for the fixed allowed workflow path; prove unsupported scopes fail with a precise message.
6. Revoke the token in Settings and confirm subsequent app operations fail closed; verify local encrypted material is cleared.
7. Confirm no token or private device/user data appears in logs, reports, task bodies, APK resources or public artifacts.
8. Verify the Builder queue actually executes a task and records provenance. A WorkManager enqueue or a scheduled worker is not proof of an active worker or completed task.

Until these steps pass on the actual handset, do not call the Friday GitHub integration connected or Builder-ready.

## 5. Other high-risk integration boundaries to audit

| Boundary | Source evidence | Required proof before calling it working |
|---|---|---|
| Local inference | Inference service and native process declared in manifest; ModelScreen uses ModelManager/importer | Import → integrity → architecture/template admission → backend compatibility → load → first token → multi-turn → unload on target ARM64 phone |
| Voice | Microphone/TTS/voice services and voice screens exist | Actual speech capture, recognition, response, playback, interruption, lifecycle, offline operation and recovery |
| Live Control | Dedicated settings section and runtime enrollment/connection controls exist | Pairing, authenticated connection, typed operation authorization, foreground-service lifecycle, disconnect/revoke and actual operation result |
| Shizuku / device control | Shizuku provider and service code exist | Effective UID and per-operation capability probes; never infer root from binder availability |
| Accessibility / notification access | Manifest services are declared | Owner grant, least-privilege behavior, explicit data boundary and real permitted operation |
| APK update | Package installer and update classes are declared | Signed manifest, package identity, signer, digest, anti-replay, owner authorization, install outcome and rollback |
| Builder / REA | Objective workers, GitHub clients and task relay classes exist | Active worker, durable workspace, real source change, tests, review, provenance and no unauthorized merge/release |

## 6. Strip-down candidates — no destructive deletion authorized by this inventory

1. Remove the Sandbox route from the product navigation; preserve its developer-only test separately if still useful.
2. Replace the Tools screen's generic ACTIVE/CANNOT YET list with operation-level capability truth and working entry points; do not display a capability as active solely because a registry flag is true.
3. Reduce the Settings surface only after each setting has an owner, destination, data migration and acceptance test. Preserve all credentials, preferences, consents and recovery controls until safely migrated.
4. Retire stale or duplicate destinations only after reachability, references, deep links, tests and user-data dependencies are mapped.
5. Keep the protected trust floor: identity/continuity, owner authorization, privacy, permissions, signing/provenance, process isolation, recovery and rollback.
6. Do not mass-delete source, wipe app data, rewrite history, or split Gradle modules during the initial truth-inventory wave.

## 7. Required next audit work

- Enumerate every screen control, click handler, settings control, permission request, service, receiver, worker, repository, data store and feature flag.
- Trace each control to the production implementation and record the first failing boundary.
- Reconcile each declared capability against `LiveCapabilityInventory`, diagnostics and actual phone outcomes; registry evidence alone is not end-to-end proof.
- Review the complete manifest and all permission/service declarations for actual usage and user value.
- Build a dependency/data migration map before hiding or removing any settings or screens.
- Test the GitHub PAT flow from the actual handset, including read, harmless write, PR creation and revocation.
- Keep each result tied to the exact source commit, APK digest, device/API, operation, outcome and test evidence.
- Map retained/rebuilt functionality to the canonical end-of-year Objectives A–G without creating a second plan.

## 8. Baseline disposition summary

- **Keep and repair first:** Home, Talk, Individual/continuity, voice, local memory, diagnostics, model lifecycle, owner controls and recovery.
- **Rebuild truthfully:** Tools/capability surface, Settings organization, Builder execution/status and objective/task execution.
- **Repair with focused evidence:** Task Inbox, Approvals, Alerts, Sessions, Environment and Model Manager.
- **Remove from ordinary product surface:** Sandbox developer-only empty state.
- **Defer until a verified user outcome exists:** model simulation, vision, video knowledge and AI Table product exposure; preserve research/source until dependencies and value are adjudicated.
- **Do not classify as working yet:** Friday's in-app GitHub connection, active Builder execution, local neural inference, or any feature validated only by source presence/CI.

This is the initial baseline inventory. It intentionally leaves untested features UNVERIFIED instead of inventing green status. Update it with evidence as each exact-head repair and handset test completes.


## 10. Live Control snapshot contract — exact root cause and recovery (2026-12-09)

The online device's `friday-live-inspection-v5` envelope was rejected with `snapshot_fields_mismatch`. Direct comparison of the Android serializer with the server allowlist showed seven missing top-level v5 keys: `network_semantics`, `voice_runtime_semantics`, `model_runtime_semantics`, `inference_readiness`, `installed_gguf_count_semantics`, `installed_catalog_gguf_count`, and `imported_gguf_file_count`. The Android serializer had already emitted them; the service's exact-key allowlist was stale.

The service now accepts only the exact expanded v5 shape, validates semantic labels against closed constants, validates nullable GGUF counts and aggregate consistency, and checks inference-readiness consistency against runtime/model/generation counts. Privacy exclusions remain strict and unknown fields remain rejected. Test-first commit `ba012f14` failed for the expected allowlist mismatch (46/47 passing); implementation `43485527` and negative tests `6632cb32` passed exact workflow #114 (47/47). Railway production deployment `4f11e194` for `6632cb32` reached SUCCESS.

A subsequent live phone inspection succeeded: app `1.0.1216`, source `b7d9a258`, fresh v5 snapshot, connected=true, snapshot_fresh=true, last_snapshot_error_code=null. The server/client contract mismatch is resolved.

The live device still has no loaded neural model: its active provider is HEURISTIC fallback; one imported Qwen3.5-2B GGUF is present but preflight blocks it (estimated 1,447 MB resident, 2,438 MB required including reserve, 935 MB effective admission headroom). Inference runtime is SERVICE_READY with zero active models/generations. Voice host/state report BOUND/READY. Latest recent diagnostic failure is a retryable ModelManager dependency failure.

Builder remains blocked by missing Friday-owned GitHub repository credential. The phone reports one registered no-additional-payment cloud resource, but cloud execution authorization is false until repository visibility can be verified. Local source synthesis is explicitly disabled and the source-synthesis environment is CLOUD_ONLY. The objective ledger is stale against the canonical plan (stored digest `a91fca26...`, source revision `b7d9a258`); do not dispatch stale tasks.

Signed candidate #1227 (1.0.1227, code 2227) was built from the accepted Android mainline and its APK SHA-256/signature/certificate were verified, but it was not published and is superseded by the plan mirror update. Do not install that superseded candidate. The next signed candidate must be built from the new exact mainline head. Public publication remains closed until private physical-device acceptance and the separate owner-authorized release step.


## 11. Revision-aware canonical plan import — 2026-12-09

The previous one-time plan sync used a fixed WorkManager unique name with `ExistingWorkPolicy.KEEP`. A previously SUCCEEDED worker could therefore suppress a fresh run after app update. It also preserved any valid local plan without comparing the source revision that installed it with the current APK. This explains how an old but internally valid plan and stale task packets could survive app updates.

Mainline commit `a9d60326989133d86e7d015db987655f4a2ec73d` adds a pure tested policy for source-revision-scoped one-time work identities and bundled-plan reseeding. The worker checks local plan integrity and `source_revision_at_install`; a new app revision or invalid metadata imports the new APK plan, then refreshes from the public canonical GitHub source when validated internet is available. After a content/source revision change it wakes the existing append-or-replace objective execution worker to reconcile tasks. Historical execution ledger data remains separate and is not overwritten; changed tasks become stale and require reassessment.

The red-first test-only commit `764aa6bceff5a4b1b548704e9c5a932c33e5ccf5` failed on the expected unresolved policy reference. Exact implementation-head run #6051 is pending; this change is not accepted until its complete Android suite passes.

Release correction: workflow #1227 had explicit `PUBLISH_RELEASE=false` and `FORCE_RELEASE=false`, built signed candidate 1.0.1227, and did not publish. It did not report a publication-policy failure. That candidate is superseded and must not be installed. A fresh candidate will be built after the current revision-aware plan-sync code and synchronized plan mirror pass acceptance.


## 12. Stale-plan execution barrier and build-pipeline bottleneck (2026-12-09)

A startup race remained after revision-scoped plan synchronization: the objective execution worker could start before the plan sync worker. The previous readiness check validated A–G presence and content hash but not the source revision that installed the plan. Mainline commit `66aea503e3d010b6f06a46612649183f2514ba44` now uses `ObjectivePlanSyncPolicy.isCurrentPlan` in `ObjectiveExecutionWorker.hasVerifiedCanonicalPlan`; it requires the metadata source revision to equal the current APK source revision. A stale plan causes the worker to enqueue/await sync and return RETRY before ledger reconciliation, decomposition or dispatch. The plan sync worker then wakes execution after import/refresh, preserving the separate durable execution ledger and staling changed tasks by content hash.

Red-first test commit `92a9fb0b` failed in all six JVM shards on the unresolved `isCurrentPlan` symbol. Exact-head run #6054 has all six JVM shards green; debug/lint, source audit and disposable-device instrumentation are still running. Full acceptance is pending.

The native worker build is duplicated: both debug APK and disposable-device jobs build the same pinned portable/optimized AArch64 binaries independently. This is a CI acceleration bottleneck. Next pipeline change should build once and share verified worker artifacts or use a content-addressed cache while retaining the QEMU/reference tests.
