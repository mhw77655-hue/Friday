# Friday Android screen acceptance matrix

**Source baseline:** `main` at `cc383508ff6c293e3aec8af375912377a4268425` (2026-12-09).  
**Production route count:** 17, taken from `FridayNavHost.kt`.  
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

| # | Route | Screen | Direct screen instrumentation at baseline | Current acceptance state | Next meaningful test |
|---:|---|---|---|---|---|
| 1 | `home` | Home | `HomeScreenInteractionInstrumentedTest` (merged PR #411; exact-head CI #6083 passed) | R + I | Verify four navigation callbacks and BUILD / REPAIR invocation; then verify each queued maintenance lane's durable result. |
| 2 | `conversation` | Talk / Conversation | `TypedConversationInstrumentedTest` (end-to-end typed send/receive path; not a full direct screen suite) | R + partial I | Streaming, cancellation, error recovery, and session continuity across process restart.
| 3 | `missions` | Objectives / Missions | None found | R only | Plan sync, objective state, task dependency display and stale-plan handling. |
| 4 | `memory` | Memory | None found | R only | Query/add/update behavior, persistence, privacy controls and restart recovery. |
| 5 | `tools` | Capabilities | None found | R only | Every listed capability must be labeled as declaration, runtime available, permission granted, or feature accepted; test each actionable control. |
| 6 | `system` | System | `SystemScreenInteractionInstrumentedTest` | R + I | Verify each live runtime/diagnostic control against its real result and failure state. |
| 7 | `settings` | Settings | `SettingsScreenInteractionInstrumentedTest` | R + I | Exercise save/remove/permission flows and independently verify GitHub read/write permission boundaries. |
| 8 | `task_inbox` | Task Inbox | `TaskInboxInteractionInstrumentedTest` | R + I | Verify durable state transitions and owner decisions; approval must not imply execution. |
| 9 | `task_detail/{taskId}` | Task Detail | `TaskDetailNavigationInstrumentedTest` | R + I | Verify exact task binding, refresh, durable outcome and replay/mismatch rejection. |
| 10 | `alerts` | Alerts | `AlertsScreenInstrumentedTest` | R + I | Verify dismiss persists, alert state changes and restart does not resurrect dismissed items. |
| 11 | `sessions` | Sessions list | `SessionsScreenInteractionInstrumentedTest` (PR #416 exact-head CI #48396227124 passed) | R + I + F (tested list navigation and durable deletion only) | Add creation/reopening, active-session process-death continuity, archive semantics and empty/error states. |
| 12 | `session_detail/{sessionId}` | Session Detail / History | `SessionDetailScreenInstrumentedTest` | R + I | Verify read-only history, ordering, pagination/empty state and session identity after restart. |
| 13 | `bootstrap` | First-run / Bootstrap | None found | R only | Fresh install, interrupted setup, restart/resume, permission denial and completion idempotency. |
| 14 | `environment` | Environment | None found | R only | Switch execution profile, persist selection, validate capability changes and safe rollback. |
| 15 | `model` | Model Manager | `ModelScreenInteractionInstrumentedTest` (PR #414 exact-head CI #6093 passed) | R + I | Import, fingerprint, memory admission, load/unload, truthful provider state and real generated tokens. |
| 16 | `voice_studio` | Voice Studio | None found | R only | Permission lifecycle, recognition/synthesis, interruption, audio routing and target-device quality. |
| 17 | `individual` | Individual | `IndividualScreenPersonaInstrumentedTest` | R + I | Verify preference persistence, identity continuity and observable behavior changes across sessions. |

## Supporting tests that are not production-route acceptance

- `MoreSheetNavigationInstrumentedTest` checks menu destination callbacks. It does not prove destination feature behavior.
- `FridayActionLayoutInstrumentedTest` covers action layout, not a route's complete operation.
- `ModelSimulationScreenInteractionInstrumentedTest` remains in the test tree, but `model_simulation` is not a production route. It must not be counted as acceptance of Model Manager.
- The route list is source-derived. The exact mainline workflow and owner-phone tests must be checked independently for each candidate.

## Physical-device baseline

At the time this matrix was created, the owner's phone returned a fresh read-only snapshot but still ran Friday 1.0.1216 from source `b7d9a258`, not current main. Therefore **no current-main screen has physical-device acceptance yet**. Voice host and Shizuku were reported ready; neural inference was unavailable and Builder was blocked by a missing repository credential. See delivery plan §48.14 for the complete snapshot and Builder truth.

## Rules for changing this matrix

1. Keep all 17 production routes represented. Retire a route only after its user value is deliberately moved or removed and its stored data/preferences are handled.
2. Add a direct instrumentation test for every production screen. Test meaningful actions, not just labels or rendering.
3. For each action, trace the callback through its store/service/backend and assert the postcondition. A button that only updates local UI state is not feature acceptance.
4. Mark physical acceptance only after installing the exact candidate on the owner's phone, recording source revision/version and verifying the scenario there.
5. Keep experimental destinations hidden until they meet the same gates. Preserve their source and data only when there is a concrete reconstruction plan.
6. Never report a capability as working from a source manifest, emulator pass, scheduled worker, green skipped release workflow, or queued task alone.
