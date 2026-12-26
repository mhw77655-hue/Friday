# Galaxy Tab A7 — Physical Acceptance Runbook

Status: prepared for the first owner-supervised physical test; NOT evidence that the tablet has paired or that actions work on hardware.

## Scope and safety

This runbook validates Friday on the phone controlling one owner-selected Galaxy Tab A7 over Android Wireless Debugging. Pairing, certificate enrollment, reconnect and app-scope changes are local owner actions. Do not share the temporary pairing code, tablet IP, screenshots containing personal data, passwords, payment details or private account content with ChatGPT/Claude or GitHub.

First test only a benign public page and synthetic text. Do not test login, password fields, purchases, payments, publishing, deletion, messages or other consequential actions. Keep the tablet physically accessible so Wireless Debugging can be revoked immediately.

## Build under test

- PR: [#597](https://github.com/mhw77655-hue/Friday/pull/597), branch `integrate/galaxy-tab-secure-control-mainline-2026-12-26`
- Verified source commit: `09e7bfbb46482ff24a6c948b7e4cbb19f0c39b7e`
- CI run: [#51975668553](https://github.com/mhw77655-hue/Friday/actions/runs/51975668553) — successful.
- Android instrumentation: 149 tests, 0 failures, 1 skipped; all six JVM shards passed; Android Lint passed; pinned ARMv8 worker built.
- Artifact: [friday-verified-debug-test-apk](https://github.com/mhw77655-hue/Friday/actions/runs/51975668553/artifacts/17924297823) (artifact ID `17924297823`, ZIP SHA-256 `f02651d90bb422f0963a814eed0e070ea0a4a47ea88b5a8d4b2afceac639f824`, expires 2027-01-25).
- Build identity: package `ai.friday.assistant`, versionName `1.0.1463`, versionCode `2463`.
- This is a CI debug/test APK artifact, not a production-signed release. It cannot be assumed update-compatible with the installed production-signed app. Confirm signing identity and back up local data before any uninstall/replacement. Physical tablet acceptance remains outstanding.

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

## Current blockers / non-claims

- CI/emulator success is not physical pairing or physical action acceptance.
- The installed phone observed during the audit was still version 1.0.1590 / versionCode 2590 / source `1945e651...`; it predates this tablet runtime.
- The current live-control operation manifest observed on that installed app did not expose remote-tablet operations.
- Physical Galaxy Tab A7 pairing, TLS pin-mismatch rejection on hardware, action receipts, p50/p95 latency, and end-to-end website workflow remain NOT VERIFIED.
- The current transport source includes a custom peer-certificate verifier; physical handshake behavior still requires acceptance testing. Never substitute a trust-all TLS manager.
