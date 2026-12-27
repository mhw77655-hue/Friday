# Galaxy Tab A7 — Physical Acceptance Runbook

Status: prepared for the first owner-supervised physical test; NOT evidence that the tablet has paired or that actions work on hardware.

## Scope and safety

This runbook validates Friday on the phone controlling one owner-selected Galaxy Tab A7 over Android Wireless Debugging. Pairing, certificate enrollment, reconnect and app-scope changes are local owner actions. Do not share the temporary pairing code, tablet IP, screenshots containing personal data, passwords, payment details or private account content with ChatGPT/Claude or GitHub.

First test only a benign public page and synthetic text. Do not test login, password fields, purchases, payments, publishing, deletion, messages or other consequential actions. Keep the tablet physically accessible so Wireless Debugging can be revoked immediately.

## Build under test

- Mainline source commit: `4a04b8a7a62dd96edb5da8b84ba5ca353bfcbea1`.
- Mainline CI: [build run #8573](https://github.com/mhw77655-hue/Friday/actions/runs/52013972868) — successful; six JVM shards, Android Lint, whole-repository source audit, ARMv8 worker preparation, disposable Android phone-twin instrumentation and APK packaging passed.
- Production signing: [signed-release run #1601](https://github.com/mhw77655-hue/Friday/actions/runs/52017028565) — successful; permanent signing secrets accepted, release APK assembled, signature verified against the pinned certificate fingerprint, source freshness verified, APK SHA-256 checked.
- Artifact: [friday-signed-release-1601](https://github.com/mhw77655-hue/Friday/actions/runs/52017028565/artifacts/17938358619), artifact ID `17938358619`, artifact ZIP SHA-256 `d049cd77a821519decbdbb1161d60b4df85db20b4917b4536b12512dcd76fa51`.
- Build identity: package `ai.friday.assistant`, versionName `1.0.3191`, versionCode `4191`; production signing certificate SHA-256 `FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8`; APK SHA-256 `6742897ffae9494077e58710581908e12736a27f2e70096c00021cd93e29c5d3`.
- The signed APK is a production-signed candidate, built for same-signature in-place update. It has not been published as a GitHub Release; physical acceptance remains owner-supervised and outstanding. Do not install until the owner is ready. Confirm the installed app identity and back up local data before any recovery/uninstall action.

## Prerequisites

1. Friday phone and Galaxy Tab A7 are on the same trusted private Wi-Fi network (phone hotspot is acceptable). Do not expose Wireless Debugging to a public network.
2. Android Wireless Debugging is enabled on the tablet; Developer options are enabled.
3. The phone has Friday build under test installed and Friday's local Remote Tablet section visible.
4. Battery is adequate on both devices; disable battery saver for the test session only if it interrupts the app.
5. Record build version, source revision, Android versions, network type, and screen resolution. Do not record pairing code or private IP in a public issue/comment.
6. The tablet's browser is available. Initial app scope is Chrome only.

## Pairing

1. On the tablet: Settings → Developer options → Wireless debugging → Pair device with pairing code.
2. Keep the pairing dialog open. Read the tablet's private IP, temporary pairing port, and six-digit pairing code from that dialog.
3. In Friday: Settings → Remote Tablet / Galaxy Tab A7.
4. Enter the tablet private IP, temporary pairing port, main Wireless Debugging port (shown on the parent Wireless debugging screen), and six-digit temporary code.
5. Tick the physical-owner approval checkbox and tap **Pair tablet**.
6. Expected: Friday reports paired and connected with a pinned TLS certificate and a non-zero display size.
7. Clear the pairing code from the UI by completing pairing; do not copy it into logs or issue comments.
8. Close/reopen Friday and use **Reconnect** with the saved pin. Expected: connection succeeds without the short-lived pairing code.

If pairing fails, capture only the closed failure code and build/environment metadata. Do not weaken certificate verification or accept a trust-all fallback.

## Safe action sequence

Use a clean Chrome tab with a benign public page, no account signed in and no private tabs. The remote operation protocol is typed and bounded; each mutation must carry a fresh hierarchy precondition and a postcondition.

1. **Snapshot:** request the remote tablet status and a UI snapshot. Verify target is `galaxy-tab-a7`, package is Chrome, dimensions are plausible, hierarchy is non-empty, and sensitive/password fields are absent.
2. **Tap:** tap a harmless visible navigation control. Require the returned receipt to say completed and the verified postcondition to match a visible label or page state.
3. **Type:** focus a non-sensitive search/input field and type synthetic text such as `Friday tablet test 4821`. Verify focused input length and a fresh snapshot. Do not type secrets.
4. **Swipe:** perform one short swipe on a benign page. Verify a changed hierarchy hash or visible postcondition.
5. **Scroll:** scroll a visible scrollable region by one bounded step. Verify the expected text/viewport change.
6. **Screenshot:** capture only the benign page after checking that no password field exists. Confirm image MIME, dimensions, payload size and visual correctness.
7. **Failure behavior:** use a stale hierarchy hash for one harmless test action. Expected: rejected before mutation, with a failure receipt. Do not simulate transport loss during a consequential mutation.
8. **Reconnect:** disconnect and reconnect through the saved pin; repeat snapshot only.
9. **Revocation:** owner uses Friday's local control to disconnect/revoke the pin; verify status becomes disconnected and reconnection is rejected until a new pairing is performed.

## Required evidence

Record one row per action, using only sanitized metadata:

| Field | Required |
|---|---|
| Build | version name/code and exact source SHA |
| Target | fixed device ID and Android version |
| Transport | pairing/reconnect result; pin present (never the pin) |
| Action | tap/type/swipe/scroll/snapshot/screenshot |
| Receipt | completed/failed, failure code, completed step count |
| Verification | postcondition evidence present and matched |
| Latency | per-step elapsed ms; compute p50/p95 after at least 30 repetitions per action |
| Reliability | success / attempted count, separately for each action |
| Recovery | reconnect and pin-revocation outcomes |
| Safety | confirm no sensitive screen/content was captured |

A command accepted by ADB is not a verified action. Count success only when the executor's postcondition receipt is present and matches the observed UI state. A timeout after mutation is outcome-unknown: inspect current tablet state before any retry.

## Performance targets and reporting

Do not claim "as fast as Layla/Jev" without a same-device, same-network, same-workload comparison. Capture at least 30 samples per operation after warm-up and report p50, p95, failures, screenshot bytes, and phone CPU/RAM. Compare identical workloads; include screenshot and verification overhead. Separate LAN transport time from model reasoning time.

## Hard stop conditions

Stop immediately on certificate mismatch, unexpected host/IP resolution, package-scope mismatch, password/sensitive-screen detection, action outside bounds, stale-tree acceptance, unverified mutation, repeated disconnects, app crash, or unexpected tablet UI. Do not bypass the pin, broaden the package allowlist, disable security checks, or retry an unknown-outcome mutation.

## Latest live evidence and current blockers / non-claims

Read-only Live Control inspection on 2026-12-27 returned the following from the enrolled phone:

- Installed identity remains package `ai.friday.assistant`, versionName `1.0.1590`, versionCode `2590`, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`. This is not the latest repository mainline.
- Live status reported the phone enrolled, connected and not revoked. A separate fresh inspection-snapshot request timed out; do not convert that timeout into a claim that the phone or tablet is offline.
- The source-level engineering capability manifest now declares the specialized `friday_tablet_control` tool with `status` and `execute`, and the typed `ui.act` operation. The same manifest explicitly reports `runtime_availability_verified=false`. This corrects the stale statement below that the tool was absent; it is still only a source declaration, not proof of a paired tablet or granted tablet scope.
- The exact tablet connection state and owner tablet grant were not returned by the available read-only inspection tools; mark them NOT EXAMINED rather than assuming connected or disconnected.
- The live Builder status also reports zero eligible cloud Builder resources and no connected ChatGPT plan; this is unrelated to tablet pairing and must not be used as tablet evidence.

Still NOT VERIFIED on physical hardware:

- Galaxy Tab A7 pairing/reconnect and pinned-certificate mismatch rejection;
- owner-grant enable/revoke and per-app scope enforcement;
- real tap/type/swipe/scroll/snapshot/screenshot receipts and postcondition matching;
- voice-to-tablet control and cancellation;
- at least 30 repetitions per action with p50/p95 latency, success rate, wrong-target rate, and phone resource measurements;
- end-to-end website workflow.

CI/emulator success is not physical pairing or physical action acceptance. The current transport source includes a custom peer-certificate verifier; physical handshake behavior still requires acceptance testing. Never substitute a trust-all TLS manager.
