# Friday Android screen acceptance matrix

**Source baseline:** PR #431 code at `2e6aa27613477aa0ae23098033a19cdc0e7f3466` (2026-12-10).  
**Production route count:** 15, taken from `FridayNavHost.kt`.  
**Purpose:** distinguish route registration from actual interaction and physical-device acceptance. This is an evidence inventory, not a claim that every listed screen works.

## Acceptance levels

| Level | Meaning | What it does not prove |
|---|---|---|
| R — Registered | A production route is declared in `FridayNavHost`. | That the destination renders or works. |
| I — Interaction tested | A direct Compose instrumentation test exercises the screen or a meaningful control. | That all underlying operations complete correctly. |
| F — Feature verified | The user-visible operation reaches its real backend/store and verifies its postcondition. | Physical-device behavior unless tested on the owner's phone. |
| P — Physical accepted | The current candidate is installed on the owner's phone and the feature's acceptance scenario passes there. | Other features or other Android versions. |

A route must not be marked WORKING merely because it is registered, renders, or has a click callback.

## Production routes

The user-facing Sessions, Session Detail, and chat-style Conversation destinations have been deliberately removed under delivery-plan §48.24. Internal continuity storage remains private to Friday and is not a navigation destination.

| # | Route | Screen | Direct screen instrumentation | Current acceptance state | Next meaningful test |
|---:|---|---|---|---|---|
| 1 | `home` | Home | `HomeScreenInteractionInstrumentedTest` | R + I | Verify maintenance lane durable outcomes; queued work is not completion. |
| 2 | `presence` | Presence | `PresenceScreenInteractionInstrumentedTest` + `PresenceNavigationInstrumentedTest` (added in PR #431) | R + I (surface and action wiring only) | On-device microphone permission, real ASR, start/stop, barge-in, streamed speech, background/foreground and voice failure recovery. |
| 3 | `missions` | Objectives | None found | R only | Plan sync, objective state, task dependency display and stale-plan handling. |
| 4 | `memory` | Memory | None found | R only | Query/add/update behavior, persistence, privacy controls and restart recovery. |
| 5 | `tools` | Capabilities | None found | R only | Distinguish declarations, runtime availability, granted permissions and accepted features; test every action. |
| 6 | `system` | System | `SystemScreenInteractionInstrumentedTest` | R + I | Verify each live diagnostic control against its real result and failure state. |
| 7 | `settings` | Settings | `SettingsScreenInteractionInstrumentedTest` | R + I | Exercise save/remove/permission flows and verify GitHub read/write boundaries. |
| 8 | `task_inbox` | Task Inbox | `TaskInboxInteractionInstrumentedTest` | R + I | Verify durable transitions and owner decisions; approval must not imply execution. |
| 9 | `task_detail/{taskId}` | Task Detail | `TaskDetailNavigationInstrumentedTest` | R + I | Verify exact task binding, refresh, durable outcome and replay/mismatch rejection. |
| 10 | `alerts` | Alerts | `AlertsScreenInstrumentedTest` | R + I | Verify dismiss persists and restart does not resurrect dismissed items. |
| 11 | `environment` | Environment | None found | R only | Switch execution profile, persist selection, validate capability changes and safe rollback. |
| 12 | `model` | Model Manager | `ModelScreenInteractionInstrumentedTest` + model lifecycle/stream regression tests | R + I | CI now rejects non-success terminal reasons, proves failed streams cannot update neural identity, and tests private-vault path containment; next prove pinned resident download, safe admission, real offline tokens and unload/reload on the owner's phone. |
| 13 | `voice_studio` | Voice Studio | None found | R only | Permission lifecycle, recognition/synthesis, interruption, audio routing and target-device quality. |
| 14 | `individual` | Individual | `IndividualScreenPersonaInstrumentedTest` | R + I | Verify preference persistence, identity continuity and observable behavior changes across experiences. |
| 15 | `bootstrap` | First-run / Bootstrap | None found | R only | Fresh install, interrupted setup, restart/resume, permission denial and completion idempotency. |

## Supporting tests that are not production-route acceptance

- `MoreSheetNavigationInstrumentedTest` checks menu destination callbacks and asserts that chat/session and experimental labels remain absent. It does not prove destination feature behavior.
- `SessionManager` remains internal continuity storage. Its user-interface LiveData observer methods have been removed; its durable records are not exposed as a session picker or history screen.
- `FridayActionLayoutInstrumentedTest` covers action layout, not a route's complete operation.
- `ModelSimulationScreenInteractionInstrumentedTest` remains in the test tree, but `model_simulation` is not a production route. It must not be counted as acceptance of Model Manager.
- The route list is source-derived. The exact mainline workflow and owner-phone tests must be checked independently for each candidate.

## Physical-device baseline

Fresh read-only phone evidence on 2026-12-10 reports Friday 1.0.1261 (version code 2261), source `59a8fbae7302b3cc7b04fe8f64346ed9603c2942`, Android API 34. Microphone permission, speech recognition, voice host and Shizuku report ready. Inference service is ready but has no loaded neural model; `models.status` reports HEURISTIC fallback only. One imported Qwen3.5 2B file is present but blocked by its 1,447 MiB estimated resident footprint, 2,438 MiB required memory including reserve, 707 MiB effective admission headroom and thermal level 2. The pinned Qwen3 0.6B resident artifact is absent. This snapshot is not acceptance of PR #431 or proof of neural generation.

## Rules for changing this matrix

1. Keep the 15 accepted product destinations represented. Chat/session UI stays removed; preserve internal continuity records and never expose a session picker/history route.
2. Add a direct instrumentation test for every production screen. Test meaningful actions, not just labels or rendering.
3. For each action, trace the callback through its store/service/backend and assert the postcondition. A button that only updates local UI state is not feature acceptance.
4. Mark physical acceptance only after installing the exact candidate on the owner's phone, recording source revision/version and verifying the scenario there.
5. Keep experimental destinations hidden until they meet the same gates. Preserve their source and data only when there is a concrete reconstruction plan.
6. Never report a capability as working from a source manifest, emulator pass, scheduled worker, green skipped release workflow, or queued task alone.
