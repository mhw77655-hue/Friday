# Remote UI perception accuracy contract

This document records the source-level patterns studied in itzmejanak/iCode and the independent implementation chosen for Friday. It is a design/implementation record, not a claim that remote control is already connected.

**2027-01-01 AOSP correction:** references below to a pinned ADB transport or certificate pinning are historical and superseded. Current AOSP Wireless Debugging enrolls Friday's client key on the tablet but does not provide server-certificate authentication to Friday. The current host restricts PAKE-discovered private host/current port; no tablet server-certificate pin or mutual TLS is claimed. See `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md`.

## Patterns worth adapting

iCode's Android phone-control implementation demonstrates useful reliability patterns:
- structured accessibility-tree reading rather than relying exclusively on screen coordinates;
- input delivery with verification and fallback paths;
- gesture dispatch with completion callbacks and bounded gesture durations;
- screenshot capture as a visual fallback;
- live Shizuku state and permission checks;
- command result objects preserving exit status, stdout and stderr.

Friday must adapt the algorithms to a remote ADB target. iCode's local AccessibilityService cannot inspect the Tab A7 without an installed target-side service, which the product requirement forbids. Friday therefore consumes ADB-provided UI hierarchy/screenshot observations and applies the same deterministic selection, staleness, privacy and verification principles locally.

## Implemented in this change

`RemoteTabletPerceptionPolicy` adds:
- bounded UI-tree size and field lengths;
- display dimension and node-bounds validation;
- short observation lifetime (5 seconds);
- unique exact selector matching (resource ID, exact text or exact content description);
- ambiguity rejection instead of taking the first match;
- exclusion of disabled and password nodes;
- coordinate targets bound to the exact observation ID;
- password-field text/description redaction.

This makes semantic targeting safer than raw coordinates alone. It is deliberately pure Kotlin and testable without a device.

## Next transport integration requirements

The future ADB adapter must:
1. acquire a fresh hierarchy and screenshot as one observation, with a shared observation ID and display dimensions;
2. parse Android UI hierarchy XML into bounded nodes, preserving resource IDs, class, text, content description, click/edit flags, password flag, enabled state and bounds;
3. run selectors through `resolveUniqueTarget`; if ambiguous or absent, request a new observation or stop;
4. execute a semantic accessibility action where ADB exposes one safely; otherwise use the resolved center coordinate from that same observation;
5. after each action, capture a new observation and verify a declared postcondition before continuing;
6. for text input, use a dedicated typed ADB text adapter with escaping/encoding tests; never concatenate model text into a general shell string;
7. capture screenshots only as visual fallback and ensure dimensions match the hierarchy snapshot;
8. redact password controls and sensitive UI before any observation is sent to Claude;
9. preserve command exit status, stderr, timeout and device disconnect as structured failures;
10. never inspect or automate ChatGPT's own app or website.

## Licensing

iCode is GPL-3.0. Friday should not copy its source files into the proprietary/other-licensed app without a deliberate licensing decision. This change is an independent implementation of general interaction patterns, with no copied iCode code.

## Status

The perception policy and JVM tests are committed. There is still no ADB transport, parser wired to a live tablet, remote action executor, Claude operation, pairing UI or physical-device verification. Do not advertise the feature as available until those are implemented and tested.


## 2026-12-24 implementation update

The follow-on branch `feat/tablet-agent-runtime-accuracy-token-efficiency` adds:
- `RemoteUiHierarchyParser`: bounded Android UIAutomator XML parsing with DOCTYPE/external-entity protections, display-bounds validation and password-node redaction before constructing an observation.
- `RemoteUiCompactView`: actionable-only compact rows with a hard character budget.
- `RemoteUiDeltaCache`: changed/removed semantic rows, intended only as a context optimization; callers must still acquire a fresh observation after every mutation and invalidate on navigation, reconnect, orientation or uncertainty.
- JVM regression tests for XML parsing, hostile XML, redaction, out-of-bounds nodes, compact budget and deltas.

This is still a parser and policy implementation, not a live tablet adapter. It does not acquire XML, take screenshots, or send any action over ADB. CI and actual Android runtime compatibility remain to be verified.


## 2026-12-25 production-path correction

The preceding 2026-12-24 status is historical and was superseded by the follow-on implementation on this branch. The branch now contains a real, source-connected remote ADB path:

`Claude Live Control → RemoteAdbClaudeOperations → RemoteAdbRuntime → RemoteAdbConnectionManager → RemoteAdbBatchExecutor → RemoteAdbKadbTransport`.

The transport acquires UIAutomator XML over the PAKE-enrolled ADB connection restricted to the private endpoint, captures bounded JPEG screenshots, and supports typed URL open, tap, semantic `tap_node`, text input, swipe and back. The batch executor serializes commands, requires a fresh tree hash before mutations, checks postconditions, stops on first failure, limits screenshots to one per batch, and blocks screenshot capture if password fields are present or the hierarchy changes during capture. The parser rejects DOCTYPE, bounds node count/fields/dimensions, and redacts editable/password content. Claude receives a compact actionable control projection.

A further integration defect was found: the Android side returned screenshot bytes as Base64 in the JSON receipt, while the MCP server wrapped all results in one text block. The model could not view that as an image. The current branch now emits a native MCP image content block, removes Base64 from the text summary, and validates JPEG MIME type, canonical Base64, dimensions and the 20 KiB cap. Service CI #51747590220 passed 76/76 tests for this transform.

**Evidence boundary:** Android source and CI are not proof of physical operation. The previous exact-head full Android run #51677529776 passed build, lint, JVM and disposable emulator instrumentation; both AArch64 QEMU worker suites passed. No physical Galaxy Tab A7 PAKE pairing/reconnect, screenshot render in Claude, or end-to-end Google AI Studio workflow has been performed. Tablet server-certificate pinning is not part of the current AOSP transport. The branch remains stacked on PR #563, not main, and must be rebased/reconciled before integration.
