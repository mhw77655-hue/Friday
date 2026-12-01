# ChatGPT ↔ Friday engineering control and task ingress

**Status:** proposal ingress merged in PR #224. The typed engineering-command bridge is implemented in main and has been exercised against the connected Android phone. Builder readiness and queue-trigger operations are being added in PR #257.

## Purpose

Give the connected external engineer a bounded, auditable way to inspect Friday-owned systems and invoke explicitly allowlisted operations, while keeping Friday as the local authority and the owner-facing individual.

This is not arbitrary remote control, shell access, or a replacement conversation. The external engineer can inspect, reason, and perform narrow typed operations; Friday's own policies, consent checks, local stores and execution workers remain authoritative.

## MCP surface and Temporal Loom

The Android server registers a stable set of tools:

- `friday_bridge_health`
- `friday_capabilities`
- `friday_engineering_inventory`
- `friday_engineering_command`
- `friday_engineering_command_status`
- `friday_inspection_snapshot`
- `friday_submit_task`
- `friday_task_status`

Do not add one MCP tool for every new Friday capability. The typed engineering command is the stable generic dispatcher; Friday owns the growing operation allowlist and argument validation. This avoids the static tool-catalogue problem where new internal capabilities do not automatically increase the number of tools exposed to ChatGPT.

Some connected ChatGPT sessions may retain a frozen subset of the server's tool catalogue. For compatibility, `friday_submit_task` accepts a typed-command envelope when `task_key` is exactly `engineering-command-v1`, `goal` is the allowlisted operation, `instructions` is a JSON arguments object, and `acceptance_criteria` is empty. Ordinary task keys remain proposal-only. This compatibility path uses the same Android command queue, source binding, owner authorization, expiry, idempotency and audit checks as `friday_engineering_command`.

## Current typed operations

The allowlist is deliberately narrow and versioned. It includes:

- Memory: `memory.query`, `memory.history`, `memory.add_fact`
- Tasks and objectives: `tasks.list`, `objectives.status`
- Models: `models.status`, `models.set_active_provider`, `models.load_model`, `models.unload_model`, `models.refresh_health`
- Runtime and diagnostics: `runtime.status`, `runtime.refresh_inventory`, `diagnostics.status`, `diagnostics.failures`
- Architecture: `system.graph`
- Builder (PR #257): `builder.status`, `builder.kick`

`builder.status` exposes only explicit background-consent/connection/credential/model-readiness booleans, bounded WorkManager states and a bounded objective-ledger summary. `builder.kick` schedules the existing constrained objective worker only when a local or explicitly consented cloud execution model is available. It does not enable consent, create credentials, bypass WorkManager battery/storage constraints, or override worker policy.

## Authorization and execution boundaries

1. The owner must enable **Allow ChatGPT engineering control** in Friday. Every typed command re-checks that standing authorization on Android.
2. Each command is bound to the exact installed `BuildConfig.SOURCE_REVISION`, has a short expiry, a stable idempotency key, a canonical cross-runtime identity digest and an append-only local audit result.
3. The Android process validates the closed operation and per-operation argument allowlist. Unknown operations, extra fields, stale revisions, expired requests, reused idempotency keys with changed content and disabled owner authorization fail closed.
4. The command transport is private to Friday's app storage. Responses are bounded and classified; raw credentials, tokens, arbitrary files, shell, reflection, unrelated Android apps and generic RPC are not exposed.
5. Mutating memory operations are audited. Model selection/loading/unloading and Builder queue scheduling are typed operations, not arbitrary device control.
6. The Builder worker separately checks ChatGPT background-use consent and GitHub repository credentials. Engineering-control authorization does not imply cloud-use consent, and neither implies permission to publish or merge code.

## Ordinary task proposals are different

A normal `friday_submit_task` proposal is untrusted input. It is imported into Friday's canonical LocalTaskInbox as `WAITING_APPROVAL` with `requiresApproval=true`. It is not claimed or executed merely because ChatGPT submitted it. `friday_task_status` returns only a bounded status projection. A task proposal does not grant the typed engineering-control scope.

## Physical-phone evidence

The connected Android bridge has returned fresh health and inspection snapshots. On installed source revision `a987530245215e2122ff894cfe752ff955fca8b3`, typed read commands for objective status, task listing, model status, runtime status, diagnostics, failure summaries and the system graph completed successfully. That proves the existing command path is callable on the phone; it does not prove the newer Builder operations in PR #257 until an APK containing them is installed and checked.

The latest inspected phone is on app version `1.0.892`. Do not infer the status of newer source code from this older installed build.

## Network architecture

The current cloud MCP connection still uses the existing private HTTPS/WebSocket relay as its network rendezvous. This work adds no new hosted service and does not claim to remove that relay. A relay-free deployment would require a publicly reachable authenticated phone endpoint and carrier/firewall validation; it is a separate project and must not be assumed.

## Acceptance gates

- Exact-head JVM, Android build, source/vision audit and disposable-device instrumentation pass.
- The installed phone reports the exact source revision and fresh bridge state.
- Read-only typed commands return bounded, source-bound results.
- Builder status distinguishes local inference, explicitly consented ChatGPT execution and GitHub publication as separate readiness gates.
- Builder kick schedules only the existing constrained worker and cannot bypass consent or owner authorization.
- Ordinary proposals remain approval-gated and cannot be mistaken for executable commands.
- Physical-phone behavior is never inferred from emulator CI alone.
