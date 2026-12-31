# Friday Live Control Bridge v2 and Railway-independent execution

Status: the v2 Node/MCP service and Android client exist in source, but the Railway production service is offline because the trial expired. Do not describe the live MCP endpoint as operational. No replacement public MCP endpoint has passed deployment or physical acceptance.

## What remains useful without Railway

Friday's phone is the gateway and authoritative task/evidence store. The tablet is an external physical execution device; it does not need the Friday application installed.

The current zero-cost local path is:

1. Friday's Android app on the phone pairs with the Galaxy Tab A7 through Android Wireless Debugging using the ADB pairing code.
2. The phone reconnects only to the PAKE-discovered private-LAN host and current wireless-debugging port. The tablet authenticates Friday using the persistent client certificate enrolled during PAKE. AOSP ADB hosts deliberately accept the adbd server certificate; Friday therefore does not apply a server-certificate pin to this protocol.
3. Friday sends typed, bounded tablet actions through `RemoteAdbBatchExecutor`: observe UI, screenshot, launch an owner-approved app, tap, type, swipe, scroll, back and verify postconditions.
4. The local objective ledger records the task and action evidence. The tablet connection is optional; Friday's core conversation, local state and queued work must continue when it is unavailable.
5. The new `remote_tablet_packages` action returns a bounded, sorted list of third-party package identifiers only. It requires both the engineering-control grant and the dedicated tablet grant. It does not read app data, enumerate system packages, export APKs or grant app permissions.

The tablet is not a second Friday installation. Its role is the physical hands and eyes. Wireless Debugging is a one-time owner-approved pairing ceremony; the app cannot bypass Android's pairing ceremony or host-key authentication.

## External-agent handoff when the live server is unavailable

The merged GitHub task relay is an asynchronous, public-only, default-off mailbox. It can carry sanitized engineering task envelopes and results when enabled and authorized. It is not equivalent to the old private/live MCP session:
- it is asynchronous rather than a persistent bidirectional socket;
- public repository task content must not contain private Obsidian notes, credentials, personal data, private app artifacts or raw device screenshots;
- it cannot provide live access to the phone's local tools or vault;
- it is transport only; Friday's local task ledger and approval policy remain authoritative.

The app's typed `FridayEngineeringCommandBridge`, local vault operations, objective ledger, REA and Builder remain the intended execution authority. A remote agent may propose work; it cannot bypass Friday's task-scoped identity, consent, redaction, resource, package or verification gates.

## Why a complete live public MCP replacement is not claimed

A phone on ordinary Wi-Fi or mobile data is commonly behind NAT and may be asleep or offline. Software cannot create public inbound reachability, power, credentials or a continuously available host from nothing. A local Android server can serve trusted devices on the private LAN, but a cloud-hosted AI client cannot reach it directly without a reachable relay.

Under the zero-budget/no-vendor-hosting constraint, GitHub is an optional outbound asynchronous relay, not a hidden replacement public server. Do not deploy another free-tier host and call Friday self-contained. A future Friday-owned public gateway would still require an owner-controlled, reachable host or an explicitly accepted relay; the limitations must remain visible.

## Security boundaries

- Wireless Debugging pairing requires the owner and a short-lived pairing code.
- Owner-approved PAKE enrolls Friday's persistent client certificate in adbd; the tablet authenticates that host certificate during the ADB TLS handshake.
- Friday restricts the connection to the PAKE-discovered private-LAN address and current wireless-debugging port. The AOSP ADB host accepts the adbd server certificate without verifying it, so the host cannot cryptographically authenticate the tablet's server identity through this protocol. This is an AOSP protocol limitation, not a disabled Friday security check; use a trusted LAN and keep owner approval.
- Legacy ADB TCP port 5555 is rejected; only the current Wireless Debugging TLS connect port is accepted.
- Tablet actions are typed and allowlisted. Raw shell, arbitrary paths, arbitrary code execution, permission bypass and unrelated-app control are not exposed.
- Package inventory is third-party-only, bounded to 500 identifiers/128 KiB, rejects malformed/duplicate package names and is separately authorized.
- Launching or studying a package requires owner approval through the existing package-scope policy.
- App data, credentials and private runtime state are not read by package inventory. APK/split extraction, signer identity and immutable hashes are a separate not-yet-accepted REA intake objective; package names alone are not proof of the inspected binary.

## Acceptance still required

1. Pair the actual Galaxy Tab A7 from Friday's owner-only settings UI and verify authenticated reconnect after process restart.
2. Verify live tablet status, third-party package inventory, owner-selected app launch, screenshot/UI hierarchy, tap/type/scroll and postcondition receipts.
3. Verify package scope, revocation, blocked system surfaces, disconnection, timeout and unknown-outcome recovery.
4. Extend the selected-package path to APK/split extraction with signer/version/hash provenance and dispatch into universal REA without exporting private artifacts to a public repository.
5. Verify local task/evidence continuity when Railway and external models are unavailable.
6. Keep the GitHub relay optional and privacy-limited; do not claim it replaces private/live MCP.
7. Produce an integrated signed release and physically verify it on the phone and tablet.

Until these checks pass, the tablet path is source-implemented, not physically accepted; the Railway-backed live MCP service is unavailable.


Protocol reference: [AOSP ADB Wi-Fi design](https://android.googlesource.com/platform/packages/modules/adb/+/HEAD/docs/dev/adb_wifi.md) and [AOSP ADB TLS transport](https://android.googlesource.com/platform/system/core/+/refs/heads/main/adb/transport.cpp). The host-side transport explicitly allows the server certificate while adbd verifies the paired host key.
