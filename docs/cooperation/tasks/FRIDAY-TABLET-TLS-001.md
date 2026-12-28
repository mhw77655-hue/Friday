# Task FRIDAY-TABLET-TLS-001 — independent tablet transport security review

- Task ID: FRIDAY-TABLET-TLS-001
- Created at (UTC): 2026-12-26
- Repository: mhw77655-hue/Friday
- Base branch: main
- Exact base commit SHA: 0c7c9510023103dce10309d2ce49c29f7f40f884
- Outcome: determine the smallest correct way to authenticate the Galaxy Tab A7 ADB-over-Wi-Fi peer against the identity captured during pairing, and specify regression tests.
- Non-goals: no broad tablet rewrite, no trust-all fallback, no bypass of Android pairing, no real device operation.
- Allowed paths: read-only review of tablet implementation; proposed patch may touch only tablet transport/security and its tests on an isolated branch.
- Protected constraints: owner authority, TLS peer identity, pairing provenance, replay resistance, no secrets in public repository, no change to unrelated branch history.
- Acceptance tests: certificate pinned peer accepted; different CA/self-signed peer rejected unless exact pairing identity; certificate rotation handled only through explicit re-pair; stale/replayed pairing state rejected; reconnect verifies peer again; hostname/endpoint changes do not bypass identity; action execution blocked before authenticated transport.
- Physical/device evidence required: later test on actual Galaxy Tab A7; not part of this review task.
- Data classification: public source only.
- External transmission allowed? YES, public source and this task packet only. No personal logs, screenshots or device identifiers.
- Compute / cost ceiling: use already-authorized provider entitlements or free/local mode only; no API spend or new subscriptions.
- Stop conditions: any need for private data, provider credential, production signing material or device-control access.
- Friday result: task FRIDAY-TABLET-TLS-001 / Obsidian handoff (created by Friday after verification)
- Claude result: task FRIDAY-TABLET-TLS-001 / Obsidian handoff (created by Friday after verification)
- Gemini result: task FRIDAY-TABLET-TLS-001 / Obsidian handoff (created by Friday after verification)
- Integrator: Friday owner / ChatGPT session; no self-approval.

## Agent instructions

Independently inspect PR #568 and current main tablet transport implementation. Do not merge PR #568. Do not assume its TLS code is safe. Trace the actual production connection path and pairing persistence. Return a source-grounded review with exact paths and line references, a proposed minimal patch, and tests. If unable to inspect a path, state that explicitly.

Use the result format in docs/cooperation/TASK_PACKET_TEMPLATE.md. Submit findings through Friday's task gateway; do not edit production files for this review-only task.
