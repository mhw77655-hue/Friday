# Friday Project Fastlane

## Purpose

Reduce model round-trips, tool-schema context, duplicated repository inspection and unverified implementation churn. The fast lane is provider-neutral: ChatGPT and Claude use the same Live Control command broker and the same owner authorization boundaries.

## Available MCP tools

- `friday_tool_search`: progressively discover operation IDs, argument contracts, read-only status and authorization requirements. Search narrowly (for example `tablet`, `github`, `builder`, `memory`).
- `skill:friday-project-fastlane`: stored Superpowers-inspired workflow at `skills/friday-project-fastlane/SKILL.md`; discovery does not automatically import or execute it.
- `friday_engineering_batch`: execute 1–8 allowlisted read-only operations sequentially inside the server, compacting results into one response. It rejects every mutation.
- `friday_engineering_command`: execute one operation. Use for mutations and any operation that needs its own receipt or owner grant.
- `friday_tablet_control`: shared Galaxy Tab A7 status and typed action interface for ChatGPT and Claude.

The generic engineering command accepts an operation string rather than publishing the entire operation enum in its schema. The server still checks the actor-specific allowlist and Android independently validates the operation, arguments, grant and command receipt. Use `friday_tool_search` to discover valid operation names.

## Recommended engineering loop

1. Search the repository and objective ledger before asking for information already recorded.
2. Inspect the exact production entry point and current runtime path. Source files or tests unreachable from the shipped app do not count as working.
3. For non-trivial work, record the design, acceptance criteria, constraints and affected files.
4. Add a regression test that fails on the current behavior.
5. Implement the smallest safe change. Keep independent read-only inspection and test shards parallel; serialize mutations against a shared branch, device or task broker.
6. Run the narrow test first, then relevant module tests, then the full CI matrix.
7. Review the diff for security, scope, compatibility, dead code and missing tests.
8. Verify the exact commit and exact workflow run. Do not infer success from an earlier commit or another branch.
9. Record evidence separately for source, CI, deployment, installed build and physical acceptance.
10. Update the objective ledger and next action.

## Context and token efficiency

- Use tool search instead of loading every tool's full description.
- Use read-only batches for independent status, diagnostics, inventory and repository reads.
- Filter, aggregate and truncate results inside the server; never return screenshots or unbounded raw content in a text batch.
- Use dedicated specialized tools for high-value workflows such as tablet control and device intelligence.
- Keep mutation commands individually auditable. Do not batch mutations merely to reduce round-trips.
- Imported skills and scripts are instructions/data only; Friday must never execute imported hooks or scripts automatically.

## Security boundaries

- No arbitrary shell or unrestricted ADB.
- No credential, cookie or token extraction.
- Tablet pairing, TLS pinning and app-scope grants remain owner actions on the phone.
- ChatGPT, Claude and Friday voice have separate owner grants.
- Read-only batches reject mutations before any command is sent.
- The phone independently checks package scope, sensitive fields, fresh UI state, bounded step count and action receipts.

## Tablet command surface

Chat tools use `friday_tablet_control`:
- `action=status`
- `action=execute` with 1–12 typed steps: `snapshot`, `screenshot`, `launch_app`, `tap`, `tap_node`, `tap_label`, `type`, `type_focused`, `scroll`, `scroll_auto`, `swipe`, `swipe_auto`, `back`, and approved HTTPS `open_url`.

Local Friday voice commands (after pairing and the separate voice grant) include:
- `tablet status`
- `tablet open package com.example.app`
- `tablet tap Continue`
- `tablet type Hello world`
- `tablet scroll up/down`
- `tablet swipe left/right/up/down`
- `tablet back`
- `tablet cancel` (out-of-band cancellation of an active local voice batch)

Arabic equivalents include:
- `حالة التابلت`
- `افتح على التابلت package com.example.app`
- `اضغط على التابلت استمرار`
- `اكتب على التابلت مرحبا`
- `اسكرول التابلت لفوق/لتحت`
- `اسحب التابلت شمال/يمين/فوق/تحت`
- `ارجع في التابلت`
- `الغاء التابلت` (cancel an active local voice batch)

Chat-side cancellation is not yet exposed; local voice `tablet cancel` can cancel an active tablet batch out of band. Typing and consequential taps require confirmation. App launch requires a separately owner-approved package. Scroll auto fails closed if the UI has zero or multiple scrollable targets. Every gesture requires a verified UI-tree change or explicit postcondition.

## Completion evidence

A feature is not complete merely because code exists or CI is green. Track these independently:

- `source_only`
- `ci_verified`
- `deployed`
- `phone_installed`
- `physical_acceptance_verified`

For tablet control, physical acceptance must cover pairing, certificate mismatch rejection, app-scope grant/revoke, at least three distinct apps, all supported actions, voice confirmations, interruption/reconnect and p50/p95 latency. Until those tests are run on the real Tab A7, the feature remains unverified on hardware.
