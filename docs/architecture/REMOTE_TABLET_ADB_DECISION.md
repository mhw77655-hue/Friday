# Remote Galaxy Tab A7 control — transport decision and security gate

Date: 2026-12-23
Base: PR #556 head `27230e6e87bcb00966f92aeaaa6e3cac8d74b832`

## Product contract

Claude submits one bounded list of typed actions to Friday. Friday executes them sequentially on the paired external Android tablet and returns a receipt for each step. The batch stops at the first failed precondition, transport error, action error, timeout, or failed postcondition. A batch is never reported successful merely because commands were sent.

Allowed action vocabulary:
- Observe: snapshot, UI tree, screenshot.
- Interact: tap, type, swipe, back.
- Navigate: open an explicitly approved package.
- Synchronize: bounded wait for a declared condition.

No raw shell, arbitrary service string, package wildcard, unrestricted ADB command, or generic code execution is exposed to Claude. The policy foundation is `RemoteTabletActionPolicy`; it is not yet wired to a live transport.

## Transport comparison

| Candidate | Advantages | Blocking issues | Decision |
|---|---|---|---|
| ADB over Android 11+ Wireless debugging using Kadb | Already present as `com.flyfishxu:kadb:1.3.0`; pure Kotlin client; SPAKE2 pairing; mDNS support; Apache-2.0; no app installed on tablet | Current upstream `SslUtils` installs an all-accepting `X509TrustManager` for TLS contexts. That defeats certificate identity verification. Its public API does not expose a per-device trust/pin policy. | Best protocol/library starting point, but **do not ship unmodified**. Vendor a narrowly scoped maintained fork/patch or contribute upstream pin-aware trust configuration, then test. |
| libadb-android | Existing Android ADB client and wireless debugging support | Project explicitly says it has never been security audited; uses broad ADB services; TLS trust behavior must be independently reviewed. | Reject as default. |
| adb-kt | Pure Kotlin/coroutine-native protocol, TLS pairing support advertised | Less established adoption and maintenance evidence than Kadb; must inspect exact TLS verifier and license/dependency chain before adoption. | Keep as fallback for a source-level security audit, not selected yet. |
| scrcpy | Mature screen/control UX and no persistent tablet app | Desktop-oriented host; not a practical embedded Android-host library for Friday phone. | Useful reference, not the embedded transport. |
| OmniShizuku | Already present on the Friday phone; standard Shizuku privilege bridge | Does not create a remote ADB connection to the tablet. | Optional local-host capability only; not the transport. |

## TLS pinning design

Pairing and ordinary reconnect are separate trust phases.

1. Pair only after the owner explicitly enters the tablet's short-lived Android wireless-debugging pairing code.
2. Complete ADB's SPAKE2 pairing exchange; do not replace or weaken it.
3. Capture the tablet TLS leaf-certificate SHA-256 fingerprint only from the authenticated pairing session and display it for owner confirmation.
4. Persist the confirmed fingerprint in Friday app-private storage, bound to the paired device identity. Store the ADB host private key in Android Keystore where the selected transport supports it.
5. Every subsequent TLS connect must validate the certificate chain/identity against the stored pin before ADB authentication or any action is accepted.
6. Any mismatch, certificate rotation, malformed certificate, missing pin or identity ambiguity fails closed and requires owner re-pairing. Never silently learn a replacement pin.
7. Test a valid pin, wrong pin, changed certificate, expired/malformed certificate, reconnect, revoked authorization and pairing interruption.

**Important source-of-truth correction (2026-12-24): the current `mobile/app/build.gradle.kts` does **not** declare `com.flyfishxu:kadb` or any ADB client dependency. An earlier statement in this document that Kadb 1.3.0 was already present was incorrect and is superseded. Kadb's upstream source was audited as a candidate, not as a dependency resolved by this branch. Its `SslUtils.createSslContext` configures an all-accepting trust manager whose `checkServerTrusted` is a no-op; that defeats certificate identity verification. Do not add or use it unchanged. No ADB library is currently integrated. The selected transport must verify the stored pin inside the TLS trust decision itself; checking the certificate only after the handshake is too late.

## Execution and privacy design

- Friday phone is the ADB host; Tab A7 remains unmodified (no Friday APK or helper app).
- Require same trusted LAN and Android wireless debugging pairing; never expose ADB to public networks.
- Use mDNS only for discovery hints. Treat discovered host/port as untrusted until TLS pin validation succeeds.
- Prefer UI hierarchy and semantic selectors for controls. Use screenshots for visual fallback and verification. Use coordinates only against a fresh screenshot with matching dimensions and a short-lived observation ID.
- Never inspect or automate ChatGPT's own app or website.
- Exclude password fields and sensitive screens from captured UI/screenshot output. Redact clipboard, notifications and personal data by default.
- Restrict package launches to a separately owner-approved package list.
- One batch has at most 32 steps, bounded text and wait durations, a global deadline, and per-step preconditions/postconditions. Stop on first failure; do not retry a non-idempotent tap/type automatically.
- High-impact operations (merge, install, send, pay, delete, permission/security changes) require an owner tap outside the model-generated batch.
- Do not expose ADB shell to Claude. The transport implementation may use a fixed internal set of ADB service primitives, each constructed from validated typed arguments.

## Current code status — historical snapshot (2026-12-24)

Implemented in this branch:
- Pure Kotlin bounded action vocabulary and validation.
- SHA-256 certificate fingerprint format validation and exact-match policy.
- Unit tests for batch bounds, disallowed shell vocabulary, malformed coordinates/package names, text/wait bounds and pin mismatch.

Not implemented or verified yet:
- ADB transport dependency/fork with TLS trust-manager pinning.
- SPAKE2 pairing UI and authenticated pin enrollment.
- Keystore-backed host identity integration.
- Device persistence/reconnect lifecycle.
- UI tree/screenshot/tap/type/swipe/back adapters.
- Claude MCP operation and one-batch executor integration.
- Physical Tab A7 pairing and end-to-end tests.
- Chrome DOM/DevTools bridge.

No tablet control capability should be advertised as available until the missing transport, command bridge and physical-device acceptance tests are complete.

## Website workflow — current Google policy check (2026-12-24)

Sources reviewed:
- Google Terms of Service, effective 2026-07-30: https://policies.google.com/terms
- Google AI Studio Build mode documentation: https://ai.google.dev/gemini-api/docs/aistudio-build-mode
- Gemini API Additional Terms: https://ai.google.dev/gemini-api/terms

Google's general Terms prohibit automated means of accessing Google service content when that access violates machine-readable instructions (including robots.txt), and prohibit bypassing service protections. The public AI Studio Build documentation describes supported user-facing workflows including GitHub sync, ZIP download and Cloud Run deployment; it does not grant blanket permission for third-party agents to automate the interactive AI Studio web UI.

The AI Studio robots.txt endpoint could not be retrieved during this check, and no explicit AI Studio-specific authorization for third-party UI automation was found. Therefore the safe engineering decision is **do not automate prompt entry/submission in AI Studio's web UI** until its current machine-readable instructions and written permission are confirmed. A person may use the UI manually; Friday can then handle local artifact validation, branch creation, static HTML checks and GitHub commit after the user provides or exports the generated content.

The supported automation route is the Gemini API under its API terms, but it is a separate service with separate quota/billing and data-use rules. Google's current terms distinguish unpaid AI Studio/API use, where submitted content and responses may be used to improve Google products and human review may occur; sensitive, confidential or personal data must not be submitted to unpaid services. Paid services have different data handling terms. Do not assume a Google AI subscription grants API quota or paid-service privacy.

The AI Studio Build product commonly generates full-stack app projects, not necessarily one self-contained static `index.html`. Friday must not silently convert or discard project files. A static `docs/sites/<slug>/index.html` deliverable must be explicitly requested and validated, with external assets/dependencies reported.

**Decision:** no automated AI Studio UI control in the first release. Keep the tablet's general remote UI control separate and require explicit user initiation for any future website-generation workflow. Prefer API-based generation only if the user explicitly configures an API key and accepts the applicable separate quota/data terms.

## Website workflow

Do not make unattended AI Studio UI automation the foundation. First verify current Google AI Studio terms and machine-readable access policy. If permission is unclear, keep generation user-initiated and let Friday handle artifact validation, branch creation, file writes and GitHub commits. A static `docs/sites/<slug>/index.html` must be explicitly validated as a single static deliverable; do not silently accept Build mode's default React/Node project output.

## Codex

Codex Cloud entitlement is not required for this architecture. On a Free plan, assume Codex Cloud is unavailable unless the user interface or account documentation proves otherwise. Friday can still create/comment on PRs and run its own GitHub Actions. Do not pretend an `@codex` comment launches a cloud coding task unless GitHub confirms the Codex app/bot is installed and authorized.


## 2026-12-24 follow-on implementation status

See [REMOTE_TABLET_AGENT_RUNTIME_PLAN.md](REMOTE_TABLET_AGENT_RUNTIME_PLAN.md) for the canonical integrated research, design, acceptance criteria and implementation ledger.

The follow-on branch adds a transport-independent sequential batch coordinator with:
- the existing bounded typed action vocabulary;
- per-step execution and independent postcondition callback;
- a global deadline;
- forced observation callback after mutating actions;
- stop-on-first-failure receipts; and
- no automatic mutation retry.

It also adds bounded XML hierarchy parsing, password redaction, compact actionable-control rendering and observation deltas. These are independently testable components, not a claim that the tablet transport is functional.

**The Kadb TLS trust-all blocker remains unresolved and release-blocking.** No new code in the follow-on branch opens a live ADB connection or changes the TLS trust decision. Pairing still must distinguish Friday's host identity from the tablet's peer certificate. Physical Galaxy Tab A7 testing remains not performed.


## Follow-up source audit — adb-kt upstream master (2026-12-24)

Audited upstream tree commit `394dea235b4bfb2ebbfba5a821bbe4f6cd59e460`, not only its README:

- `TlsPacketTransport.connect` performs the A_STLS upgrade and TLS 1.3 handshake, but its `notifyServerCertificate` callback is empty and explicitly accepts the self-signed server certificate. This is not certificate pinning.
- The transport class KDoc claims it pins the pairing-learned certificate, but the executable callback does not implement that claim. Treat code as authoritative over comments.
- `AdbClient` exposes `shell(cmd)` and `open(service)` as broad escape hatches. Friday must not pass model-controlled strings to these APIs. If the library is ever adopted, place a fixed typed-service adapter above it and reject raw shell/service inputs.
- Pairing and transport APIs can be studied as protocol references, but no production adoption is approved until a real in-handshake peer identity verifier exists and is covered by positive and negative integration tests.

This confirms the earlier rejection. No new ADB dependency has been added.


## 2026-12-26 implementation supersession — PR #597

The 2026-12-23/24 transport and implementation-status sections above are historical research snapshots. They are superseded by the implementation integrated in PR #597:

- `mobile/adb-host` vendors the Apache-2.0 Kadb host implementation with a mandatory `AdbPeerCertificateVerifier` inside the TLS trust-manager callback for both pairing and normal ADB connections. A missing verifier fails closed; the upstream trust-all behavior is not retained.
- Friday performs owner-approved Wireless Debugging SPAKE2 pairing, verifies the expected peer host/port, and saves the SHA-256 certificate fingerprint only after PAKE pairing succeeds.
- The ADB host identity is stored using Android Keystore; the tablet certificate pin is encrypted with AES-GCM under a Keystore key. Reconnect requires the saved pin and cannot silently rotate it.
- The phone's Settings screen exposes explicit pair/reconnect/disconnect/revoke controls. Claude's tablet-control grant is separate from its general UI grant.
- Production actions use the typed `RemoteAdbBatchExecutor` path: bounded snapshots, screenshot, tap, type, swipe, scroll, back and HTTPS navigation; no raw shell operation is exposed to Claude. Fresh hierarchy preconditions, postcondition receipts, stop-on-first-failure, package scope and password/sensitive-screen checks are enforced.
- The old unpinned `RemoteAndroidDeviceClient` path and old settings UI are removed. The Android phone remains the ADB host; the Galaxy Tab A7 does not need a Friday helper APK.

The complete CI run on the previous code revision passed 149 Android instrumentation tests (zero failures, one skipped), six JVM shards, Android Lint and the pinned ARMv8 worker build. The current PR adds a regression-tested privacy fix that writes the temporary UI hierarchy dump under `/data/local/tmp` and removes it even when the dump/cat command fails; that current head is undergoing a fresh CI run.

**Not accepted yet:** no physical Galaxy Tab A7 pairing, real wrong-certificate handshake rejection, reconnect, screenshot, tap/type/swipe/scroll or latency result has been recorded. The debug artifact is not production-signing-compatible. A signed mainline candidate is required before installation over the existing Friday app. The 2026-12-24 statements saying no ADB dependency was integrated or that the Kadb trust-all blocker remained unresolved must not be treated as current status.


## 2027-01-01 AOSP Wireless Debugging correction — current transport authority

The 2026-12-26 PR #597 section above incorrectly states that the production transport pins the tablet's ADB server certificate. Main commit `db133f600ff80a4d539409d7423698fe7d66eaae` corrected that design after tracing AOSP Wireless Debugging behavior. The owner-facing current explanation is `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md`; the current implementation is in `RemoteAdbConnectionManager.kt` and `RemoteTabletSettingsSection.kt`.

- Manual six-digit PAKE and QR PAKE enroll Friday's persistent Keystore-backed ADB **client** key on the tablet. The tablet authenticates Friday's client certificate during the ADB TLS handshake.
- AOSP adbd accepts the host's connection without cryptographically authenticating its own server certificate to Friday. Friday therefore does **not** pin or authenticate the tablet's server certificate. Do not describe this as TLS-pinned or mutual TLS.
- Friday restricts the ADB connection to the PAKE-discovered private-LAN host and current Wireless Debugging TLS port; legacy TCP 5555 and unexpected endpoints are rejected. The owner must pair on a trusted private LAN with the tablet physically present.
- The old TLS pinning design and the PR #597 bullet claiming a saved tablet certificate pin are historical proposals/claims and are superseded by this section. If the product threat model requires cryptographic server identity, the current AOSP transport is insufficient and must not be accepted until a different verified protocol is implemented.
- PR #701 adds `android.remote_tablet` CapabilityFabric adapter on branch `fix/tablet-capability-fabric-20270101`. It exposes status, bounded third-party package inventory and typed action batches. Screenshot bytes are deliberately not exported by that capability; screenshot transfer remains a separate privacy-gated item.
- Physical Tab A7 pairing, reconnect, app-scope, action receipts and latency remain unverified. On 2027-01-01 the Live Control bridge was unreachable (tunnel client unseen for 300 seconds; Railway endpoint returned 404), so no fresh phone/tablet telemetry was available.