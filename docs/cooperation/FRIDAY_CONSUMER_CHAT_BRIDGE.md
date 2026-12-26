# Friday Consumer Chat Bridge — Design and Acceptance Contract

**Status:** design contract; no provider integration or Android runtime implementation is claimed yet.  
**Date:** 2026-12-26  
**Scope:** the consumer ChatGPT, Claude, and Gemini chat apps/websites — not Codex, Claude Code, Gemini CLI, or coding agents.

## 1. User outcome

A user can keep one discussion in Friday and explicitly hand a turn to ChatGPT, Claude, or Gemini. The selected consumer chat opens with the prepared context. The user sends it in that provider's own app, then returns the answer to Friday. Friday records the assistant turn in the shared conversation and can prepare the next handoff to another provider.

Example:
1. User: "Ask Gemini to critique this."
2. Friday creates a provider-specific prompt containing the selected conversation context and the exact question.
3. Friday opens Gemini and copies the prompt to the clipboard. The user pastes and presses Send.
4. The user shares/copies Gemini's response back to Friday.
5. Friday appends it as a Gemini-authored turn, with provenance and timestamp.
6. User says "Ask ChatGPT to challenge Gemini's answer"; Friday prepares the next handoff with both relevant turns.

This is a real conversational relay, not a claim that the providers have a native cross-provider protocol.

## 2. Hard product constraints discovered

- Consumer chat products do not expose a common public API for one consumer chat session to send messages into another provider's private chat session.
- ChatGPT shared links are conversation snapshots. Continuing a shared conversation creates a separate private conversation; it does not grant another app access to the original account's conversation or memory.
- Google documents that Gemini public shared chats can be continued by an eligible signed-in user. The link is public to anyone who has it, so confidential Friday memory must never be included in such a link.
- OpenAI's Sign in with ChatGPT / plan usage integration does not grant access to ChatGPT conversations or memories and does not provide an OpenAI API key.
- Anthropic's linked-billing feature excludes Claude subscription plans; it is not a mechanism for turning a Claude Pro/Max subscription into arbitrary third-party chat access.
- Therefore a zero-cost, fully automatic, account-preserving bridge among all three consumer chat apps cannot honestly be promised using their consumer subscriptions alone.

## 3. Two operating modes

### Mode A — Consumer-app relay (zero API spend; human-in-the-loop)

This is the baseline deliverable:
- Friday owns a unified conversation timeline.
- Per-provider handoff packet: conversation summary, selected verbatim turns, task, response format, privacy classification, and a short return token.
- Android opens the chosen installed app or web destination and copies the prompt. Do not assume undocumented prompt-prefill URL parameters.
- User explicitly sends the prompt in the provider app.
- User returns the answer using Android Share, paste, or copy-back into Friday.
- Friday validates the return token if present, stores the response as an attributed external turn, and prepares the next handoff.
- Obsidian receives approved memory records through the existing memory/sync boundary; do not make the vault or cloud a prerequisite for the live relay.

Provider destinations are ordinary supported app/web launches. Prompt transfer must use Android's clipboard/share mechanisms with a visible user action. The system must not scrape private app databases, intercept credentials/cookies, defeat app protections, or silently automate consumer UIs.

### Mode B — Direct provider transport (optional; not assumed free)

A provider adapter can send and receive messages automatically only when the user configures a supported official API, approved account-plan integration, or provider-authorized connector. Each adapter must declare:
- auth mechanism and exact entitlement;
- whether billing is API, linked billing, or plan allowance;
- data retention/training controls;
- supported models and limits;
- whether it can continue an existing consumer conversation (default: no);
- explicit per-provider enablement and budget cap.

A provider adapter must never imply that a consumer subscription's web/app history is accessible when it is not.

## 4. Friday conversation model

A shared relay conversation is an append-only event stream:
- `ConversationCreated`
- `UserTurn`
- `HandoffPrepared(provider, packetId, contextDigest)`
- `HandoffOpened(provider)`
- `ExternalTurnReturned(provider, content, returnMethod)`
- `HandoffAbandoned(provider, reason)`
- `MemoryCandidateProposed(sourceTurnIds)`
- `MemoryCandidateApproved`

Every external turn records provider, provider-session URL only if the user explicitly supplies it, timestamp, return method, packet digest, and whether content was manually returned or obtained through an authorized adapter. Never fabricate a provider message ID.

The canonical timeline lives in Friday's local durable store. Obsidian is a synchronized human-readable projection / shared knowledge surface, not a competing write authority. Sync conflicts are append-only and reconciled; no assistant may silently rewrite identity or delete history.

## 5. Android interaction contract

- Use Android Sharesheet / ACTION_SEND for outbound prompt handoff and inbound text sharing.
- Use explicit app selection when the user chooses a provider; if its app is absent, open its official web app.
- Copy-to-clipboard fallback is required because provider apps do not document a universal prefilled-prompt deep link.
- Show the exact prompt and privacy classification before leaving Friday.
- Return-to-Friday share target accepts plain text only initially; attachments are deferred.
- Do not request Accessibility Service permission for scraping or controlling third-party AI chat apps.
- Do not auto-send messages. The user presses Send in the provider's own app.
- Never include secrets, device telemetry, credentials, private vault notes, or personal data unless the user explicitly selects and approves those exact items.

## 6. UX acceptance tests

1. From a Friday conversation, choose ChatGPT, Claude, or Gemini.
2. Review the generated prompt and included context.
3. Tap Open provider; selected app/web destination opens and prompt is copied.
4. User pastes and sends prompt.
5. User shares/copies provider response back to Friday.
6. Friday appends a correctly attributed external turn without replacing prior turns.
7. Choose another provider; its prompt includes the relevant prior provider answer and the original question.
8. Restart Friday; the relay timeline and pending handoffs persist.
9. Offline: create and queue a handoff packet; do not claim it was sent.
10. Privacy test: unapproved sensitive memory is excluded from every handoff.
11. Missing provider app: browser fallback works.
12. Malformed/empty return: reject it without corrupting the timeline.

## 7. Non-goals and prohibited shortcuts

- No claims that ChatGPT, Claude, and Gemini are directly connected to each other's private consumer chat sessions.
- No scraping browser DOMs or app accessibility trees to extract assistant responses.
- No cookie/session-token reuse or credential sharing.
- No public shared-chat links for private Friday memory.
- No background sending without the user's explicit action.
- No dependency on paid API usage for Mode A.

## 8. Implementation sequence

1. Add pure Kotlin relay domain types and deterministic packet builder.
2. Add repository-backed append-only timeline and persistence tests.
3. Add Android outbound chooser/clipboard handoff and inbound ACTION_SEND receiver.
4. Add provider app/web launch resolution and no-prefill fallback.
5. Add privacy filter and user review screen.
6. Add Obsidian projection/sync only after the native timeline is reliable.
7. Add official API adapters independently, each behind explicit opt-in and budget controls.

## 9. Evidence boundary

This document records verified provider product constraints and an implementable Android design. It does **not** claim that the Android bridge has been coded, built, installed, or tested. Those remain implementation tasks.
