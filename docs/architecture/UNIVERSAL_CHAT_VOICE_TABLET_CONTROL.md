# Universal chat-and-voice tablet control

**Status:** provider-neutral implementation merged in PR #607; physical Galaxy Tab A7 acceptance remains outstanding.

**2027-01-01 AOSP correction:** this document's historical TLS-pinning statements are superseded. The current AOSP Wireless Debugging transport authenticates Friday's PAKE-enrolled client key on the tablet but does not authenticate the tablet's adbd server certificate to Friday. Friday restricts the PAKE-discovered private host/current TLS port. This is not mutual TLS or tablet server-certificate pinning; see `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md`.
**Owner outcome:** the Galaxy Tab A7 is a general-purpose, owner-authorized remote device that can be operated through natural-language chat or voice commands. It is not limited to Business Workspace or website automation.

## Product behaviour

The owner can say or type a goal in Friday, ChatGPT, or Claude, for example:
- "Open Settings and show me Wi-Fi."
- "Open the browser and search for …"
- "Scroll down and summarize what is visible."
- "Enter this non-sensitive text into the selected field."
- "Go back, open another app, and report what changed."

The assistant must be able to inspect the current screen, plan a bounded sequence, execute typed actions, observe the result, correct its plan, and report evidence. The user should be able to watch the tablet while it acts and interrupt/stop it.

## Device roles

- **Galaxy Tab A7:** controlled Android device.
- **Friday phone:** trusted ADB host, device identity owner, authorization/policy enforcement point, observation and action executor.
- **ChatGPT / Claude:** connected MCP clients use the same provider-neutral `friday_tablet_control` tool and typed Android executor, with separate owner-controlled grants.
- **Friday voice UI:** supports deterministic English and Arabic tablet commands through the shared typed action path; consequential actions and voice text entry require confirmation, and the local cancel command interrupts an active batch out-of-band.
- **Live Control:** authenticated transport/relay only. It must not become a second action executor or authorization authority.

No business-specific assumptions are allowed in the tablet core.

## Shared provider-neutral tool contract

The merged implementation exposes one MCP tool, `friday_tablet_control`, to both ChatGPT and Claude. It has two public actions:

1. `status` — read the owner-paired tablet connection and authorization state.
2. `execute` — submit 1–12 typed, bounded steps with a stable idempotency key. The Android executor checks the current UI tree and verifies receipts/postconditions after mutations.

Supported typed steps include fresh UI snapshot/screenshot, launch of an owner-approved app, semantic or coordinate tap, focused non-sensitive text entry, swipe, scroll, back, and approved HTTPS navigation. Exact argument schemas and current operation discovery are returned through `friday_tool_search`; the shared tool is not duplicated per provider.

`friday_engineering_batch` is a separate fastlane for up to eight allowlisted **read-only** engineering inspections. It rejects mutations and is not a tablet-action bypass.

The Android app still owns PAKE pairing, Friday client-key enrollment, private-endpoint policy, per-provider grants, and per-app scopes. Those are local owner actions, not remotely granted by a model. ChatGPT and Claude have independent default-off tablet grants but share the same executor and policy. Local Friday voice uses the same typed action path.

There is no separate remote `tablet.cancel` MCP action in the current contract. The local Friday voice command `tablet cancel` / `الغاء التابلت` cancels an active local batch out-of-band, without waiting for the voice command mutex. Do not claim remote cancellation parity beyond the implemented tool contract.

## Natural-language and voice task loop

1. Capture text or speech on the Friday phone. Voice recognition must return a transcript and confidence/locale metadata; low-confidence or ambiguous commands are clarified, not guessed.
2. Classify intent into inspect-only, reversible UI action, sensitive action, or consequential action.
3. Compile a bounded task with target device, approved package scope, deadline, maximum steps, expected result and cancellation token.
4. Observe the tablet before planning any coordinates or node selection.
5. Prefer unique semantic selectors from a fresh UI hierarchy; use screenshot/visual grounding only when hierarchy is insufficient.
6. Execute one bounded batch. Re-observe after every mutation and verify an independent postcondition.
7. Stop on first failure, stale observation, unexpected package, sensitive surface, deadline, transport loss or uncertain outcome. Never blindly replay a non-idempotent action.
8. Stream status/progress to the chat/voice client and return compact receipts plus evidence.
9. Speak the result through TTS when voice mode is active. The user can interrupt; stop must be immediate at the next safe cancellation boundary.

Voice is an input/output modality, not a separate automation stack. Typed chat, spoken commands and external MCP clients must converge on the same task broker and policy.

## General-purpose capability requirements

The tablet capability is not limited to websites. It should support owner-approved apps and safe system navigation, including:
- launch/switch approved apps;
- screenshot and bounded screen observation;
- tap, long-press, back, home and recents where policy permits;
- text entry into non-sensitive fields;
- swipe and scroll;
- wait-for-condition with explicit deadline;
- app-specific semantic actions where supported;
- task progress, cancellation and durable receipts;
- multi-step workflows with observe/act/verify loops.

Unsupported Android surfaces must return an explicit capability error. Do not promise unrestricted control of secure system dialogs, permission controllers, password managers, banking/payment apps, lock screen, or protected content.

## Security and owner control

- Pairing and Friday client-key enrollment happen locally with explicit owner confirmation.
- Reconnect uses the previously enrolled Friday client key and PAKE-discovered private endpoint; no silent host-key rotation. The tablet server certificate is not pinned by the current AOSP protocol.
- Per-app grants are local, explicit, revocable, and default-deny.
- Sensitive fields are classified and redacted before data leaves the phone.
- Password, OTP, payment, banking, credential, private messaging, destructive, publishing and purchase flows require explicit owner confirmation or are blocked according to policy.
- No arbitrary shell, arbitrary code, raw ADB service, cookie extraction, credential scraping, hidden screen capture, or accessibility-based secret extraction.
- Screenshot capture/export is separately permissioned and redacted; no screenshot is attached by default.
- Every task has a unique ID, deadline, step budget, idempotency key, caller identity and append-only audit record.
- A command timeout returns `outcome_unknown` if a mutation may have occurred. Re-observe before retry.
- Revoking the remote-tablet grant cancels future commands and terminates active sessions at a safe boundary.

## Acceptance gates

### CI / emulator
- Shared MCP schemas validate exact keys, types, size limits and unknown operations.
- All provider identities exercise the same policy matrix.
- Unauthorized provider, missing grant, revoked grant, wrong device, wrong app and stale observation are rejected.
- Voice and text route into the same task broker.
- Cancellation, deadlines, task recovery and idempotency are tested.
- Sensitive fields/screens are not exported.
- Batches stop on first failed precondition/postcondition.
- Fuzz malformed JSON, oversized payloads, Unicode text and malicious labels.

### Physical Galaxy Tab A7
- Pair and reconnect with owner-approved PAKE and private-endpoint restrictions.
- Reject unexpected host/port and legacy TCP 5555; tablet server-certificate mismatch rejection is not implemented by this AOSP transport.
- Owner grants/revokes app scope.
- Chat-driven and voice-driven app launch, observation, tap, text, swipe, scroll and back.
- User interrupts voice task; execution stops safely.
- A multi-step task adapts after an unexpected screen rather than blindly continuing.
- Receipts match visible postconditions.
- Test at least 30 samples/action; report p50/p95, task success, false success, wrong target, recovery, phone CPU/RAM, battery and data transfer.
- Test with Chrome and at least two additional owner-selected ordinary apps. Do not claim universal app support from Chrome-only evidence.

### Release
The signed APK is produced by GitHub CI with versionCode and source SHA. Hardware acceptance is recorded separately. No physical success claim from emulator or CI alone.

## Current implementation status and remaining evidence

PR #607 is merged into main and supplies the provider-neutral runtime foundation:

- `friday_tablet_control` is registered for both ChatGPT and Claude; PR #607's MCP integration tests verify that both clients receive the shared tool and same typed command contract.
- The Android path uses the existing ADB host, PAKE-enrolled Friday client key, private-endpoint restriction, owner-controlled grants, per-app scope checks and bounded typed batch executor; it does not pin the tablet server certificate.
- `RemoteAdbClaudeOperations` remains the Android adapter's historical class name. It is invoked through the shared provider-neutral `ui.act` operation; the name does **not** mean the tablet capability is Claude-only.
- Project Fastlane adds progressive tool discovery (`friday_tool_search`) and bounded read-only batch inspection (`friday_engineering_batch`).
- Friday voice includes deterministic English and Arabic tablet commands. Consequential voice taps and voice text entry require confirmation; local cancellation is out-of-band.
- PR #607's exact-head CI reported 101 Live Control v2 tests, 2,732 Android JVM tests, lint, debug APK packaging and disposable-emulator instrumentation passing. Those are CI/emulator results, not physical-device acceptance.

### Still not physically accepted

The actual Galaxy Tab A7 has not been paired or exercised in this environment. The following remain unverified on hardware:

- pairing and reconnect with PAKE-enrolled Friday client key and private-endpoint checks (not tablet server-certificate pinning);
- owner grant/revoke for ChatGPT, Claude and local voice;
- app launch, snapshot/screenshot, tap, focused text entry, swipe, scroll and back on at least three ordinary approved apps;
- English and Arabic voice recognition, confirmation, interruption and cancellation;
- multi-step recovery after an unexpected screen and verification against visible postconditions;
- at least 30 samples per action with p50/p95 latency, task success, wrong-target/false-success rate, phone CPU/RAM, battery and data transfer.

The enrolled phone is still on an older installed source revision, so repository implementation and the physical tablet are not yet the same tested system. No physical success is claimed from CI or emulator evidence.

## Implementation sequence

1. Keep the merged PR #607 provider-neutral MCP contract, shared typed executor, actor grants and fastlane as the single implementation; do not create a second tablet executor.
2. Ship the integrated signed phone update through GitHub CI and verify the installed source revision and Live Control manifest against main.
3. Pair the physical Galaxy Tab A7 with owner-approved PAKE, then verify reconnect and rejection of unexpected host/port.
4. Exercise the complete action set and voice/cancellation flows on Chrome plus at least two additional ordinary owner-approved apps.
5. Record the specified 30-sample p50/p95 and reliability/resource measurements.
6. Fix every physical failure, rerun regression CI and repeat the failed hardware cases before marking tablet acceptance complete.

## Non-goals

- Not a Skydive subscription or a dependency on OpenAI's proprietary Skydive service.
- Not unrestricted or stealth control of Android.
- Not a second agent, second ADB host, or parallel executor.
- Not a business-only website automation feature.
- Not a promise that ChatGPT or Claude consumer subscriptions expose APIs they do not provide.
