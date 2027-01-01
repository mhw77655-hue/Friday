# Galaxy Tab A7 — Physical Acceptance Runbook

Status: prepared for the first owner-supervised physical test; NOT evidence that the tablet has paired or that actions work on hardware.

## Scope and safety

This runbook validates Friday on the phone controlling one owner-selected Galaxy Tab A7 over Android Wireless Debugging. Pairing, enrollment of Friday's persistent ADB client key on the tablet, reconnect and app-scope changes are local owner actions. Do not share the temporary pairing code, tablet IP, screenshots containing personal data, passwords, payment details or private account content with ChatGPT/Claude or GitHub.

**Transport trust boundary (current AOSP Wireless Debugging behavior):** manual six-digit PAKE or QR PAKE enrolls Friday's persistent Keystore-backed ADB client key on the tablet. The tablet authenticates Friday's client certificate. AOSP adbd does not provide Friday with cryptographic server-certificate authentication of the tablet; the current Kadb verifier checks the expected private host and current connect port, not the tablet's TLS public key. `host_identity_paired=true` therefore proves Friday's host key was enrolled, not that the tablet server identity was cryptographically authenticated. This is weaker than mutual TLS with a pinned server identity and remains vulnerable to an active attacker on an untrusted LAN. Only proceed on a trusted private LAN with the tablet physically present; never use public Wi-Fi or a network you do not control. Do not describe this transport as TLS-pinned. If cryptographic tablet-server authentication is a hard requirement, stop before pairing and treat the transport as not accepted until a verifiable server-identity mechanism exists.

First test only a benign public page and synthetic text. Do not test login, password fields, purchases, payments, publishing, deletion, messages or other consequential actions. Keep the tablet physically accessible so Wireless Debugging can be revoked immediately.

## Build under test

- Current candidate under review: PR #701, branch `fix/tablet-capability-fabric-20270101`, head `dc5e7d44660dd03322adb242831aada7337b12dd`. Its full CI run `53071310863` is still in progress; this is not yet a verified installable release.
- Historical build `4a04b8a7a62dd96edb5da8b84ba5ca353bfcbea1` and build run #8573 are not the current candidate and must not be used as proof for PR #701.
- The older 1.0.3191 / versionCode 4191 artifact below is historical only. It is not the PR #701 candidate and must not be installed for this acceptance run.
- Wait for PR #701's CI and signed-release pipeline to produce an exact artifact. Record its verified versionName, versionCode, signing identity and SHA-256 here before owner installation. Do not install an unverified debug APK as a production update. Confirm the installed app identity and back up local data before any recovery/uninstall action.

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
6. Expected: Friday reports paired and connected, `host_identity_paired=true`, and a non-zero display size. This means the tablet accepted Friday's persistent client key through PAKE; it does **not** mean Friday authenticated the tablet's server certificate.
7. Clear the pairing code from the UI by completing pairing; do not copy it into logs or issue comments.
8. Close/reopen Friday and use **Reconnect** with the saved endpoint and enrolled host identity. Expected: connection succeeds without the short-lived pairing code. Reconnect still does not authenticate the tablet's server identity.

If pairing fails, capture only the closed failure code and build/environment metadata. Do not weaken the expected host/port checks or introduce a trust-all TLS fallback.

## Safe action sequence

Use a clean Chrome tab with a benign public page, no account signed in and no private tabs. The remote operation protocol is typed and bounded; each mutation must carry a fresh hierarchy precondition and a postcondition.

1. **Snapshot:** request the remote tablet status and a UI snapshot. Verify target is `galaxy-tab-a7`, package is Chrome, dimensions are plausible, hierarchy is non-empty, and sensitive/password fields are absent.
2. **Tap:** tap a harmless visible navigation control. Require the returned receipt to say completed and the verified postcondition to match a visible label or page state.
3. **Type:** focus a non-sensitive search/input field and type synthetic text such as `Friday tablet test 4821`. Verify focused input length and a fresh snapshot. Do not type secrets.
4. **Swipe:** perform one short swipe on a benign page. Verify a changed hierarchy hash or visible postcondition.
5. **Scroll:** scroll a visible scrollable region by one bounded step. Verify the expected text/viewport change.
6. **Screenshot:** NOT EXPOSED by PR #701's `android.remote_tablet` capability. The underlying ADB transport can capture a bounded screenshot, but the CapabilityFabric adapter deliberately does not export image bytes. Do not count screenshot transfer as passed; it remains a separately gated follow-up requiring explicit privacy controls.
7. **Failure behavior:** use a stale hierarchy hash for one harmless test action. Expected: rejected before mutation, with a failure receipt. Do not simulate transport loss during a consequential mutation.
8. **Reconnect:** disconnect and reconnect through the saved endpoint and enrolled host identity; repeat snapshot only.
9. **Revocation:** owner uses Friday's local control to disconnect/revoke Friday's enrolled host identity; verify status becomes disconnected and reconnection is rejected until a new pairing is performed.

## Required evidence

Record one row per action, using only sanitized metadata:

| Field | Required |
|---|---|
| Build | version name/code and exact source SHA |
| Target | fixed device ID and Android version |
| Transport | pairing/reconnect result; `host_identity_paired` state (never export the key or fingerprint) |
| Action | tap/type/swipe/scroll/snapshot/screenshot |
| Receipt | completed/failed, failure code, completed step count |
| Verification | postcondition evidence present and matched |
| Latency | per-step elapsed ms; compute p50/p95 after at least 30 repetitions per action |
| Reliability | success / attempted count, separately for each action |
| Recovery | reconnect and owner-approved host-identity revocation outcomes |
| Safety | confirm no sensitive screen/content was captured |

A command accepted by ADB is not a verified action. Count success only when the executor's postcondition receipt is present and matches the observed UI state. A timeout after mutation is outcome-unknown: inspect current tablet state before any retry.

## Performance targets and reporting

Do not claim "as fast as Layla/Jev" without a same-device, same-network, same-workload comparison. Capture at least 30 samples per operation after warm-up and report p50, p95, failures, screenshot bytes, and phone CPU/RAM. Compare identical workloads; include screenshot and verification overhead. Separate LAN transport time from model reasoning time.

## Hard stop conditions

Stop immediately on unexpected host/IP/port resolution, owner-identity mismatch, package-scope mismatch, password/sensitive-screen detection, action outside bounds, stale-tree acceptance, unverified mutation, repeated disconnects, app crash, or unexpected tablet UI. Do not broaden the package allowlist, disable checks, treat the enrolled client key as tablet-server authentication, or retry an unknown-outcome mutation.

## Latest live evidence and current blockers / non-claims

Read-only Live Control inspection on 2026-12-27 returned the following from the enrolled phone:

- Installed identity remains package `ai.friday.assistant`, versionName `1.0.1590`, versionCode `2590`, source revision `1945e651b43ad4313b62819d86d6bab6286af1b9`. This is not the latest repository mainline.
- Live status reported the phone enrolled, connected and not revoked. A separate fresh inspection-snapshot request timed out; do not convert that timeout into a claim that the phone or tablet is offline.
- The source-level engineering capability manifest now declares the specialized `friday_tablet_control` tool with `status` and `execute`, and the typed `ui.act` operation. The same manifest explicitly reports `runtime_availability_verified=false`. This corrects the stale statement below that the tool was absent; it is still only a source declaration, not proof of a paired tablet or granted tablet scope.
- On 2027-01-01 the live bridge was unavailable: the Friday bridge reported that its tunnel client had not been seen for 300 seconds, while Live Control v2 returned HTTP 404 from the Railway endpoint. No fresh phone snapshot or tablet connection state was obtained; both are NOT EXAMINED.
- The live Builder status also reports zero eligible cloud Builder resources and no connected ChatGPT plan; this is unrelated to tablet pairing and must not be used as tablet evidence.

Still NOT VERIFIED on physical hardware:

- Galaxy Tab A7 manual/QR PAKE pairing and reconnect, including rejection of unexpected host/port destinations;
- owner-grant enable/revoke and per-app scope enforcement;
- real tap/type/swipe/scroll/snapshot/screenshot receipts and postcondition matching;
- voice-to-tablet control and cancellation;
- at least 30 repetitions per action with p50/p95 latency, success rate, wrong-target rate, and phone resource measurements;
- end-to-end website workflow.

PR #701 adds `android.remote_tablet` to the production Android CapabilityFabric through `AndroidPlatformPorts`, reusing the existing phone-owned ADB runtime and typed batch executor. This is source-level integration only until CI and device acceptance pass. CI/emulator success is not physical pairing or physical action acceptance. The current verifier enforces the expected private endpoint, but it does not pin or authenticate the AOSP tablet server certificate. Never substitute a trust-all TLS manager or claim stronger transport security than the implementation provides.
