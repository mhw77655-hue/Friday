# Universal chat-and-voice tablet control

**Status:** implementation contract; not runtime proof.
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
- **ChatGPT / Claude:** optional reasoning clients that submit goals and receive observations/receipts through the same documented MCP contract.
- **Friday voice UI:** captures the owner's spoken intent, obtains a transcript, routes it through the same task broker and speaks concise progress/results.
- **Live Control:** authenticated transport/relay only. It must not become a second action executor or authorization authority.

No business-specific assumptions are allowed in the tablet core.

## Shared provider-neutral tool contract

Expose one versioned MCP tool family, with identical semantics regardless of caller:
1. `tablet.status` — connection, stable device alias, foreground package, display dimensions and grant status.
2. `tablet.observe` — fresh bounded accessibility/UIAutomator hierarchy, optional screenshot, observation ID, timestamp and redaction summary.
3. `tablet.execute` — bounded typed action batch referencing fresh observation IDs.
4. `tablet.cancel` — cancel a running task/batch where safe; return whether cancellation occurred before or after a mutation.
5. `tablet.task.get` — retrieve durable task state and receipts after timeout/reconnect.
6. `tablet.apps.list` — list visible/owner-approved app targets; never infer permission to control all apps.
7. `tablet.scope.list`, `tablet.scope.grant`, `tablet.scope.revoke` — owner-controlled app scopes. Grant/revoke actions themselves require local owner approval on Friday's phone.

Provider identity is metadata for audit/rate-limits, not a separate policy. Claude must not receive more authority than ChatGPT, and vice versa. Each provider call is authenticated, scoped, rate-limited, and recorded. Unknown callers are denied.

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

- Pairing and TLS certificate enrollment happen locally with explicit owner confirmation.
- Reconnect uses the previously pinned certificate; no silent trust-on-first-use after enrollment.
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
- Pair and reconnect with pinned TLS identity.
- Wrong-certificate rejection during handshake.
- Owner grants/revokes app scope.
- Chat-driven and voice-driven app launch, observation, tap, text, swipe, scroll and back.
- User interrupts voice task; execution stops safely.
- A multi-step task adapts after an unexpected screen rather than blindly continuing.
- Receipts match visible postconditions.
- Test at least 30 samples/action; report p50/p95, task success, false success, wrong target, recovery, phone CPU/RAM, battery and data transfer.
- Test with Chrome and at least two additional owner-selected ordinary apps. Do not claim universal app support from Chrome-only evidence.

### Release
The signed APK is produced by GitHub CI with versionCode and source SHA. Hardware acceptance is recorded separately. No physical success claim from emulator or CI alone.

## Current implementation gap discovered in main

The merged PR #597 supplies a strong ADB host, TLS pinning, owner-controlled pairing, typed batch executor, compact UI projection and a Claude-specific adapter. However:
- The production tablet adapter is named and routed as `RemoteAdbClaudeOperations`; there is no demonstrated provider-neutral ChatGPT/Claude MCP surface for tablet tools.
- The physical acceptance runbook explicitly says the installed phone's Live Control manifest did not expose remote-tablet operations.
- The runbook limits initial app scope to Chrome; broader app control is not physically accepted.
- Voice command -> tablet task routing, progress streaming, interruption and TTS result delivery are not proven.
- Physical Tab A7 pairing, certificate mismatch rejection, screenshots, actions, reconnection and latency remain unverified.

Therefore PR #597 is the secure transport/executor foundation, not completion of the requested chat-and-voice tablet product.

## Implementation sequence

1. Trace the production command registration and authorization path from app manifest through Live Control/MCP tool manifest to `RemoteAdbClaudeOperations`.
2. Extract provider-neutral tablet operation contract and policy; keep backward compatibility for existing Claude clients.
3. Register the same tablet tools for every explicitly connected MCP client, including ChatGPT only where its supported connector/client configuration permits it. Do not claim this chat can call Friday until the connector is actually connected and tested.
4. Route Friday voice transcripts into the same task broker; add confidence gating, progress events, cancellation and TTS response.
5. Add generic approved-app scope management and safe navigation/actions; maintain strict deny rules for protected/sensitive surfaces.
6. Add end-to-end emulator tests and provider-parity authorization tests.
7. Build signed APK and run the physical acceptance procedure on the Tab A7.
8. Record p50/p95 and reliability; fix every observed failure before marking complete.

## Non-goals

- Not a Skydive subscription or a dependency on OpenAI's proprietary Skydive service.
- Not unrestricted or stealth control of Android.
- Not a second agent, second ADB host, or parallel executor.
- Not a business-only website automation feature.
- Not a promise that ChatGPT or Claude consumer subscriptions expose APIs they do not provide.
