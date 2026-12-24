# Remote UI perception accuracy contract

This document records the source-level patterns studied in itzmejanak/iCode and the independent implementation chosen for Friday. It is a design/implementation record, not a claim that remote control is already connected.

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
