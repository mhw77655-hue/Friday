# Friday Cross-Device Real-Time Agent
**Status:** proposed product/architecture specification; not an implementation or acceptance claim  
**Created:** 2026-12-25  
**Target repository:** `mhw77655-hue/Friday`  
**Canonical-plan relationship:** subordinate specification to `.ralph/FRIDAY_DELIVERY_PLAN.md`; it does not replace the unified vision or create a competing roadmap.

## 1. Owner outcome

The owner wants a Skydive-like interaction for Friday, adapted to Android and the devices actually available:

- Speak naturally to Friday from either the phone or the Galaxy tablet.
- The phone and tablet are interchangeable **command-origin devices**; the owner may switch between them without losing the active task.
- Friday can work with a selected **target device** (initially the tablet; optionally the phone itself), observe its current state, understand the visible interface, and help the owner carry out actions.
- The owner remains the source of voice direction and can interrupt, pause, redirect, approve or stop work at any time.
- Friday maintains one continuing task/session, shared context and evidence across the controller and target devices.
- Friday can prepare, route and compare work involving ChatGPT, Claude and Gemini without requiring API keys. This does not imply that consumer subscriptions provide a supported programmatic inference API.

The product goal is not merely opening apps and pasting text. It is a **voice-first, cross-device, human-directed, perception-and-action loop**.

## 2. Terminology and topology

Keep these roles separate:

- **Command origin:** the device whose microphone captures the owner's instruction (phone or tablet).
- **Friday session host:** the authenticated Friday session that owns task identity, context, policy, provenance and durable state.
- **Target device:** the Android device being observed or operated (tablet or, when selected, the phone).
- **External AI worker:** ChatGPT, Claude, Gemini or another replaceable resource. A worker is not Friday and does not own Friday's memory, authority or identity.

Conceptual flow:

```text
Owner speaks (phone OR tablet)
          |
          v
Friday shared voice/session ingress
          |
          v
Task understanding + policy + durable task journal
          |
          +------> External AI worker handoff (only through a supported route)
          |
          v
Selected target device (tablet OR phone)
          |
          +------> bounded screen/UI observations
          +------> authorized actions
          |
          v
Observed outcome + evidence + updated task context
          |
          v
Friday responds by voice and remains interruptible
```

The command origin and target may be the same physical device, but they are independent roles. Do not hard-code “phone speaks, tablet acts”.

## 3. Interaction contract

1. **Wake/listen:** a supported voice activation or explicit push-to-talk starts a session. Do not promise always-on wake-word operation until its battery, privacy, OEM and physical-device acceptance tests pass.
2. **Understand:** speech becomes a transcript with confidence and source-device/session identity. Ambiguous or consequential requests are clarified before action.
3. **Plan:** Friday creates a bounded task and chooses the target device and allowed capabilities. The owner can inspect or redirect the plan.
4. **Observe:** acquire a fresh, timestamped, privacy-minimised screen/UI observation from the target. Treat screenshots and accessibility hierarchy as untrusted, incomplete evidence; secure windows and inaccessible app surfaces may remain unavailable.
5. **Propose and act:** execute only typed, allowlisted actions. Re-resolve targets against the current UI immediately before action. Consequential actions (send, delete, pay, transfer, install, reset, security/account changes) require explicit owner confirmation.
6. **Verify:** obtain a new observation and check the expected postcondition. A successful ADB/accessibility call is not proof that the intended UI state changed.
7. **Speak and continue:** report what was actually observed. Keep the task resumable and accept “stop”, “pause”, “undo/back” where supported, or a new direction.
8. **Recover:** persist checkpoints and idempotency keys. After disconnect, process death or reboot, reconcile actual device state before retrying; never blindly replay a side effect.

## 4. Cross-device voice and session requirements

- A single durable session/task identity must be reachable from both enrolled devices.
- Voice input must identify the source device, session, utterance and final-transcript event; partial transcripts must not be executed.
- Duplicate, delayed or out-of-order events must be rejected or reconciled idempotently.
- Switching microphones must not create a second Friday identity or duplicate task.
- Audio transport should be local/private where practical; any remote relay must use authenticated encrypted transport, bounded retention and explicit disclosure.
- Voice capture must have visible/obvious user control, microphone permission and a reliable stop control. No hidden recording.
- Network loss must not turn into false success. Local simple commands may continue only where their execution and verification contracts are available.

## 5. Target-device perception and action requirements

### Perception
- Live or near-live screen frames with explicit frame timestamps, dimensions, rotation and stale-frame detection.
- Android accessibility/UI hierarchy where available, with bounds, roles, labels and stable identifiers.
- A compact semantic scene representation for the planner; do not send full screen contents to external workers by default.
- Redaction/exclusion of password fields, PINs, payment details, recovery secrets and other sensitive surfaces.
- Explicit “unknown / unavailable / secure surface / stale” states rather than guessed UI elements.

### Actions
- Typed operations such as launch package, tap a resolved node/bounds, type bounded text into a verified focused field, scroll, press Back/Home, and wait for a named postcondition.
- No arbitrary shell, arbitrary code execution, unrestricted filesystem access or public ADB exposure.
- Per-action deadline, cancellation, idempotency classification and audit record.
- Revalidate target bounds and UI state immediately before gestures; coordinates alone are fragile.
- Explicit confirmation gates for consequential actions and permission boundaries enforced on the target device.
- After every action, collect a fresh observation and report success only when the postcondition is independently observed.

### Performance and resource control
- Adaptive frame rate/resolution and event-driven capture; do not stream full-resolution video continuously when a compact diff or accessibility event is sufficient.
- Bound CPU, RAM, thermal load, network use, battery drain, frame queue depth and task duration.
- Prioritise speech interruption and stop events over perception/planning.
- Keep local deterministic navigation and safety checks independent of cloud model availability.

## 6. External model collaboration without API keys

The owner explicitly requires no API keys and no additional paid/vendor service.

The architecture must distinguish three different things:

1. **Friday calling a model programmatically:** allowed only when the provider documents and supports a suitable account-authorised interface for this use. A consumer subscription login is not, by itself, proof of programmatic model access.
2. **A model calling Friday tools:** for example, Claude connecting to Friday through the existing MCP connector. This is the reverse direction; it does not automatically let Friday send prompts to Claude.
3. **Owner-mediated official-app workflow:** Friday prepares a bounded context/task packet, the owner uses the official ChatGPT/Claude/Gemini app (including voice activation on either device), and the result is deliberately returned to Friday through a supported share/import route. This is useful but is not autonomous background fan-out.

No cookie/session-token extraction, private endpoint impersonation, reverse engineering of undocumented consumer APIs, account-sharing workaround, paywall circumvention or unattended UI scraping. Those routes are insecure, brittle and can violate provider terms.

For every provider, record: direction of connection, official authorization method, whether the route is documented, user interaction required, rate/plan constraints, data sent, revocation path and verified end-to-end evidence. If no supported no-key outbound route exists, mark it **unavailable** and use owner-mediated handoff rather than pretending it works.

## 7. Security, consent and privacy

- Preserve the protected trunk defined in the canonical delivery plan: identity, owner authority, privacy, provenance, integrity, permissions, isolation, recovery and rollback.
- Phone/tablet pairing must authenticate and pin the target identity. The existing remote-ADB document identifies missing tablet-certificate pinning as a blocker for broad unattended use; close that before sensitive payloads or unattended operation.
- Use private/link-local network paths only for ADB; never expose ADB ports to the public internet.
- Separate read-only observation consent from action consent and from external-AI data-sharing consent.
- Public GitHub issues/comments may contain only public project-engineering information. Never put screenshots, private phone state, transcripts, personal memory, notifications, contacts, location, credentials or private task context there.
- External model workers receive minimum necessary, redacted task context. Their output is untrusted proposal data, never authority.
- Permission revocation, target disconnect, stale observation, policy mismatch or uncertain identity must fail closed.
- Owner can pause/revoke a device, session, provider route or capability independently.

## 8. Existing repository foundations and verified gaps

The following are source-document facts from the current `main` snapshot, not proof of physical-device acceptance:

| Area | Existing foundation | Explicit gap / qualification |
|---|---|---|
| Canonical vision | `.ralph/FRIDAY_DELIVERY_PLAN.md` defines one continuing Friday, protected trunk/liquid branches, owner authority and evidence-led capability growth | This document is subordinate; reconcile into the canonical plan through its existing plan-reconciliation work |
| Phone ↔ ChatGPT Live Control | `docs/FRIDAY_LIVE_CONTROL_BRIDGE_V2.md` describes an authenticated outbound phone WebSocket, typed command inbox and MCP endpoint | That document itself says Android build/physical acceptance remain pending for its described branch/status; re-check live PR/CI before relying on it |
| Claude ↔ Friday | `docs/CLAUDE_COMPANION.md` describes Claude as a remote MCP client of Friday | This is Claude-to-Friday tool access, not Friday-to-Claude model invocation |
| Phone ↔ tablet transport | `docs/REMOTE_ANDROID_DEVICE.md` describes Wireless Debugging ADB pairing, encrypted host key storage and bounded identity inspection/app launch | It explicitly says screenshot streaming, semantic hierarchy, tap/type gestures, reconnect, mDNS and Claude MCP exposure are not in that increment; tablet server certificate pinning is a security blocker |
| Voice control | `docs/JEV_PHONE_CONTROL.md` describes speech-to-command planning, accessibility actions and confirmation policy | Jev is a hosted service requiring a user-configured API key; it is not suitable as a required dependency for this zero-API-key objective |
| GitHub task relay | `docs/FRIDAY_AGENT_TASK_RELAY.md` defines durable public project task records and trusted-actor/consent checks | Public GitHub is not a private live conversation or device telemetry channel |
| Tablet runtime candidate | Open PR #568 is titled “feat(tablet): add compact perception and verified batch runtime” | Draft PR; do not treat as merged or production accepted |
| Tablet ADB candidate | Open PR #563 adds pinned-device trust and typed batch execution; open PR #564 establishes a secure Galaxy Tab action boundary | Draft PRs; inspect diffs and exact-head CI before integration |
| Plan reconciliation | Open PR #583 is a draft reconciliation of Friday's complete development programme | Coordinate this spec with that work; do not create a competing roadmap |

All PR states above are a snapshot taken 2026-12-25 and must be rechecked before implementation decisions.

## 9. Delivery sequence and acceptance gates

### Stage A — shared session and voice ingress
- Define a versioned session/event contract shared by phone and tablet.
- Support phone-origin and tablet-origin voice input into one task session.
- Prove switching source devices without duplicate final transcripts or lost context.
- Acceptance: repeated handoff tests across process death/network interruption; clear stop/pause behavior; no hidden capture.

### Stage B — trusted target connection
- Reconcile PR #563/#564 with `docs/REMOTE_ANDROID_DEVICE.md`.
- Complete tablet certificate pinning, identity rotation/revocation and reconnect behavior.
- Acceptance: reject wrong target identity, stale pairing, untrusted network and revoked key; no public ADB exposure.

### Stage C — perception
- Reconcile PR #568 and add bounded screenshot/frame capture plus accessibility hierarchy.
- Add redaction, stale-frame detection and compact semantic representation.
- Acceptance: identify visible controls in a fixture matrix; correctly mark secure/unavailable/ambiguous surfaces; measure frame latency, memory, thermal and battery cost.

### Stage D — verified action loop
- Add typed, one-step actions with current-target re-resolution and postcondition verification.
- Add cancellation, deadlines, idempotency and consequential-action confirmation.
- Acceptance: tap/type/scroll/back/app-launch tests on emulator and actual tablet; injected disconnects, stale frames, UI shifts and permission revocation must fail safely.

### Stage E — cross-device task continuity
- Share task state, checkpoints and evidence between phone and tablet.
- Acceptance: move voice control between devices mid-task, resume after Friday process death and network loss, and prove no duplicate side effects.

### Stage F — external AI collaboration
- Reconcile existing ChatGPT Live Control, Claude MCP and GitHub task-relay channels under one Friday-owned task fabric.
- Add only provider routes that are officially supported and demonstrably no-key; otherwise retain owner-mediated official-app handoff.
- Acceptance: direction-of-connection tests, consent/data-minimisation tests, provenance and independent review. No API-key field may become a hidden prerequisite.

### Stage G — real-device release
- Build through GitHub CI with monotonic versionCode and the existing production signing lineage.
- Install as a same-signer update without uninstalling or clearing data.
- Acceptance must include actual phone and tablet tests. CI/emulator/source wiring alone is insufficient.

## 10. Non-goals and claims we must not make

- This is not a claim that OpenAI Skydive is available as an Android SDK or that its internal implementation can be copied.
- This is not a claim that Friday can already stream/control the tablet end-to-end.
- This is not a claim that ChatGPT, Claude and Gemini consumer subscriptions expose supported outbound APIs to Friday.
- This does not authorize unattended sends, purchases, deletion, account/security changes or other consequential actions.
- This does not require always-on microphone recording, arbitrary remote shell, root, public ADB or paid cloud infrastructure.
- Do not claim “real-time”, “autonomous”, “secure”, “works on device” or “100% verified” without measured acceptance evidence.

## 11. First implementation priority

Do not start by adding another model or another generic agent framework. First establish one thin vertical slice:

**Speak from the phone → Friday routes the utterance to the shared session → Friday obtains a fresh tablet observation → owner approves one harmless typed action → tablet executes → fresh observation verifies the postcondition → Friday responds on the phone.**

Then repeat with the tablet as the voice origin and the phone as the target. This proves the architecture before expanding to continuous perception, multi-step tasks or model councils.

Record every stage in the canonical objective ledger with source revision, exact tests, device model/Android version, latency/resource measurements, permissions, failures and owner acceptance. A green build is necessary but not sufficient.
