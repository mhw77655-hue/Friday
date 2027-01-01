# Claude remote tablet integration

Status: historical design snapshot (2026-12-25). The provider-neutral tool contract later merged in PR #607; PR #701 adds a local CapabilityFabric adapter. Physical Galaxy Tab A7 acceptance remains pending.

## 2027-01-01 AOSP Wireless Debugging correction — supersedes pinning claims below

The TLS peer-certificate pinning design and acceptance language in this historical document are superseded. Current AOSP Wireless Debugging authenticates Friday's persistent client key on the tablet, but Friday accepts the adbd server certificate without verifying tablet server identity. The current host restricts connections to the PAKE-discovered private host/current Wireless Debugging port and rejects legacy TCP 5555. This is not mutual TLS and not server-certificate pinning. See `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` and current `RemoteAdbConnectionManager.kt`. Do not use the old pin/mismatch language below as current acceptance criteria.

## Ownership and trust boundary

- Friday runs on the phone and is the ADB host.
- The Galaxy Tab A7 remains unmodified.
- Pairing is performed only in Friday's local owner-facing Remote ADB settings.
- ADB PAKE pairing enrolls Friday's persistent client key on the tablet.
- The tablet authenticates Friday's client key during ADB TLS; Friday does not authenticate the tablet's server certificate.
- Claude cannot pair a device, provide a pairing code, replace the enrolled Friday client key, or revoke the owner pairing.
- Claude's remote-tablet permission is a separate owner grant, default off. It does not inherit the Friday UI, device-inspection, model-control, or general engineering grants.
- The tablet session must already be owner-paired and connected to the PAKE-discovered private endpoint before Claude can issue operations.

## Claude command surface

The existing actor-bound `claude.friday.ui.act` command envelope carries two additional typed actions:

- `remote_tablet_status`: no arguments; returns connection state, stable device ID and display dimensions.
- `remote_tablet_batch`: carries a bounded `steps` array.

The batch vocabulary is limited to `snapshot`, `screenshot`, `open_url`, `tap`, `tap_node`, `tap_label`, `type`, `type_focused`, `swipe`, `scroll`, and `back`. `tap_label` resolves one exact unique actionable label from a fresh observation; `type_focused` resolves one fresh focused non-password input. These semantic actions avoid requiring the model to predict a future tree hash after an earlier action in the same batch. Scroll targets must be fresh, enabled, scrollable, non-password hierarchy nodes; the executor derives a bounded gesture inside the node bounds. Raw shell, arbitrary ADB service strings and generic code execution are not representable.

The service validates exact object keys, step kinds, coordinates, SHA-256 tree preconditions, expected postconditions, HTTPS navigation policy, total text size, step count and screenshot count. The Android side parses the typed steps again and independently enforces the same action executor's policy.

## Execution and evidence

1. Claude checks remote tablet status.
2. Friday rejects the request if the tablet is not already connected.
3. Friday validates the bounded batch.
4. The transport obtains a fresh hierarchy observation.
5. Mutations require a matching tree hash and explicit postcondition.
6. The executor stops on the first failed precondition, transport operation or postcondition.
7. Each step returns a receipt; only a completed batch is reported completed.

The production transport now scopes actions to exact foreground package names explicitly approved by the owner in the phone settings. Chrome is the default approved package; other apps must be inspected on the tablet and individually approved. Chrome navigation accepts HTTPS URLs only. AI Studio and its subdomains remain blocked from automation until the current service terms and explicit authorization are verified. System UI and Android permission/package-installer surfaces cannot be approved. This is bounded multi-app control, not unrestricted Android shell access.

## Password-field protections

The UI parser preserves the Android password classification while redacting both text and content description. It scans password markers even after the exported-node cap is reached, so a password node beyond the bounded 80-node list still sets a separate sensitive-field flag. Typed input is rejected when the focused editable node is a password field. Taps into password nodes are rejected. Screenshots are refused when a password field is present in the hierarchy; the hierarchy is checked both before and after capture, and a changed tree invalidates the screenshot result.

These checks reduce accidental credential disclosure but do not prove that every possible sensitive surface is represented in Android's UI hierarchy. Screenshot export and UI-tree projection are restricted to owner-approved foreground packages; password fields are blocked and common email/phone patterns are redacted. The owner must approve each additional package locally before Claude can operate it.

## Token and payload bounds

- At most 12 actions per batch.
- At most 24,000 characters of typed input per batch.
- At most one screenshot per batch.
- Screenshot output is compressed and bounded by the existing transport limit.
- UI hierarchy output is bounded by the existing node and field limits.
- Every mutation is followed by a fresh observation and postcondition check. Screenshot and hierarchy payloads are not duplicated within one batch: if a screenshot is present, the batch omits hierarchy arrays, so Claude should request the screenshot and semantic hierarchy in separate calls when both are needed.

## Current implementation status

Implemented in this candidate:
- Kadb host-side ADB pairing and connection using PAKE-enrolled Friday client-key authentication and private endpoint restrictions.
- Android Keystore-backed Friday host private-key storage and host identity record.
- Owner-only pairing and client-key revocation UI; no tablet server-certificate pin is implemented.
- Typed ADB transport for screenshot, UI hierarchy, open URL, tap, type, swipe and Back.
- Claude Live Control adapter for remote tablet status and bounded action batches.
- Separate Claude remote-tablet permission, default off.
- Independent service-side and Android-side authorization checks.
- Password-node classification and redaction, password interaction blocks, and screenshot rejection on password-bearing screens.
- Regression tests for password-field actions, screenshots, policy separation and service-side action validation.

Not yet verified:
- Latest candidate CI after the current commits.
- Successful pairing with the actual Galaxy Tab A7.
- Actual reconnect after process restart and private-endpoint rejection on that tablet; server-certificate mismatch rejection is not implemented by the current AOSP protocol path.
- Actual Claude MCP call from a connected Claude client.
- End-to-end website task completion on the tablet.
- Real-device latency, screenshot payload size and token savings.

## Acceptance gates

Do not advertise this as working tablet control until all of the following pass:

1. CI passes service tests, JVM tests, Android packaging and instrumentation.
2. Owner pairing succeeds on the physical Tab A7.
3. Reconnect using the enrolled Friday client key and PAKE-discovered private endpoint succeeds.
4. Unexpected host/port and legacy TCP 5555 fail closed. Tablet server-certificate mismatch is not an implemented gate; if cryptographic tablet-server identity is required, the transport is not accepted.
5. Claude can read tablet status only with the remote-tablet grant.
6. Claude can execute a bounded batch only with the remote-tablet grant.
7. Disabling the grant blocks the next command.
8. Screenshot, hierarchy, tap, type, swipe and Back work on the physical device.
9. Password fields cannot be typed into, tapped or exported in screenshots.
10. Every mutation is independently verified against its postcondition.
11. The task can be completed without claiming success from command dispatch alone.


## Production integration update — 2026-12-24

The perception/runtime branch is integrated with owner-only PAKE client-key enrollment and private endpoint restriction. The current AOSP transport does not pin the tablet server certificate. The existing production Live Control path remains `RemoteAdbClaudeOperations` → `RemoteAdbRuntime` → `RemoteAdbConnectionManager` → `RemoteAdbBatchExecutor` → `RemoteAdbKadbTransport`; the newer transport-independent `RemoteTabletBatchExecutor` remains a policy/test abstraction and is not the production executor. The real transport executor retains fresh SHA-256 hierarchy preconditions, postcondition checks, password protections, stop-on-first-failure and bounded action vocabulary.

The Claude response now projects the locally retained bounded hierarchy to actionable/scrollable controls only (`ui_tree_mode=actionable_compact`) instead of serializing every node and every nullable field. Password nodes are excluded. The output reports source-node and omitted-control counts so truncation is explicit. A JVM test compares full-hierarchy JSON against compact output on a 60-node fixture; this is a fixture-level payload test, not a measured provider-token benchmark. Physical Tab A7 latency and token savings remain unmeasured.


## 2026-12-25 owner-scoped app control and latency repair

- Chrome remains the default approved app. The owner can inspect the current foreground package and approve/revoke that exact package from the phone's Remote Tablet settings.
- The app-scope update is serialized against active action batches so a revoke cannot race a currently executing batch.
- Arbitrary shell is still never exposed to Claude. Actions remain a fixed typed vocabulary with fresh hierarchy preconditions, password protection and postcondition receipts.
- HTTPS navigation is generic for Chrome, but AI Studio and subdomains are explicitly blocked pending terms/authorization review.
- Text entry is encoded into one bounded shell command and one ADB shell service instead of one service per 120-character chunk. Per-action elapsed time is now included in receipts.
- This remains ADB shell/process-based and has not been physically accepted on the Galaxy Tab A7. A tablet-resident AccessibilityService/event-driven companion remains a candidate for the higher speed tier, subject to owner consent and explicit installation.


## 2026-12-25 execution-contract extension

- Added `tap_label` and `type_focused` so a sequential batch can resolve a fresh UI state after each mutation without the model inventing a future SHA-256 tree hash.
- Added `scroll` as a semantic action that requires one unique enabled, scrollable, non-password node and derives a bounded vertical gesture within its bounds.
- The Android app and Live Control service validate the same exact-key action contract; arbitrary shell remains unrepresentable.
- Reconciled the executor with the latest base-branch additions for `tap_label` and `type_focused`; the earlier CI merge commit exposed three stale `requireAiStudioContext` references in those inherited branches. They have been replaced with the owner-scope policy. A fresh full build on the latest merged head is still required.
