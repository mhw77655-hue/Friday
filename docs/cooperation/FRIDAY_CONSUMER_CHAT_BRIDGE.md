# Friday agent gateway and consumer-app handoff fallback

Status: design contract; provider-neutral gateway and Android client onboarding are not yet production-verified.
Date: 2026-12-28.

## 1. Primary path: Friday is the gateway

The intended collaboration path is not direct ChatGPT-to-Gemini or Claude-to-ChatGPT private chat access. Every participating agent connects to Friday through an authenticated, provider-neutral MCP gateway.

Supported agent identities:
- ChatGPT
- Claude
- Gemini
- Antigravity

AntiGem is retired.

Friday owns:
- durable task queue and canonical task IDs;
- per-agent identity, credentials, scopes and audit receipts;
- context retrieval, deduplication, summarization and token budgets;
- shared task state, disagreements and handoffs;
- verification, memory promotion and recovery.

Obsidian is the shared human-readable project memory behind Friday. Agents do not connect to the vault directly. Friday retrieves only relevant, bounded notes and excerpts and returns them to the requesting agent. Approved results and handoffs are written back through Friday's vault interface. GitHub remains the authority for code, branches, CI and releases, not the private agent mailbox.

The same task can be worked on by multiple agents without copying whole chat histories. Friday produces a compact task capsule containing the objective, relevant Obsidian excerpts, source hashes, constraints, token ceiling and required result format. Each agent returns a structured proposal through Friday. Friday reconciles the evidence and records one accepted outcome.

## 2. Antigravity's role

Antigravity should join as an MCP client using its officially supported remote MCP transport and a separate revocable Friday credential. It is a creative challenger: generate alternative architectures, unusual approaches and exploratory prototypes. Friday should allocate tasks to it when its observed quality and available quota justify it.

Its reported higher limits are not assumed to be guaranteed. Friday records actual availability, latency, limits and task quality. No unofficial OAuth extraction, consumer-app scraping or silent provider substitution is allowed. If the official connection is unavailable, the agent is marked unavailable for that task.

## 3. Token-saving contract

All context optimization happens inside Friday before any agent call:
- retrieve only the notes relevant to the task;
- deduplicate repeated requirements and decisions;
- use compact rolling summaries with note/source references;
- send a bounded task capsule rather than entire conversation histories;
- enforce per-agent input/output token ceilings;
- cache summaries until their source hashes change;
- use local deterministic tools for routine work;
- escalate only the unresolved portion to a larger model.

Provider completion is not evidence of correctness. Friday records the final output, model identity, tool/action receipts, timings and verifier outcome. Hidden chain-of-thought is not available and is not recorded. Only explicitly training-eligible, non-sensitive, independently verified examples may later be used for specialist distillation.

## 4. Fallback: manual consumer-app handoff

Some consumer chat apps may not support a usable MCP client or an authorized remote connector. In that case Friday may offer a manual handoff:
1. build a minimal task capsule using only owner-approved context;
2. show the exact prompt and privacy classification;
3. open the selected provider app or official website and copy/share the prompt;
4. the user sends it in that provider's own app;
5. the user shares the answer back to Friday;
6. Friday records the response as an external turn with provider and return provenance.

This is a fallback, not the primary council architecture. It is not automatic and does not grant Friday access to private provider chat history.

## 5. Hard product and security constraints

- Consumer chat products do not expose a common public API that lets one app read or continue another provider's private consumer session.
- Never scrape browser DOMs or app accessibility trees to extract responses.
- Never reuse cookies, session tokens or provider credentials.
- Never publish private Obsidian excerpts or personal memory through public shared-chat links.
- Never auto-send consumer-app messages. The user presses Send in the provider's own app.
- Never include secrets, device telemetry, credentials, private vault notes or personal data in a task capsule unless the user explicitly selects and approves those exact items.
- Agent credentials are separate, scoped, revocable and stored securely.
- Read and write access are separate. Device control, shell, signing and destructive file operations are not granted by ordinary memory access.
- Owner absence is not a failure signal. Queue the task as WAITING_FOR_OWNER where approval is required; do not retry or escalate because the owner is offline.

## 6. Acceptance tests

1. Each configured agent authenticates as its own identity through Friday.
2. Friday returns only the Obsidian excerpts authorized for the task.
3. The task capsule includes a context hash, token ceiling and data classification.
4. An agent can append a handoff through Friday without overwriting another agent's result.
5. Read-only credentials cannot write notes or invoke device actions.
6. Revoking one agent credential blocks only that agent and does not break the others.
7. Antigravity can connect using its supported MCP client transport and cannot spoof another actor.
8. Manual handoff fallback shows the exact prompt, requires explicit user send, and records returned content with provenance.
9. Offline Friday queues work locally and does not claim a provider message was sent.
10. No full-vault dump, unapproved private memory or hidden chain-of-thought is exposed.
11. Provider quota exhaustion never triggers a paid or unclassified fallback.
12. Restarting Friday preserves pending tasks and accepted handoffs.

## 7. Current implementation boundary

The existing Claude Obsidian/companion implementation is a candidate in PR #556, not a verified production capability. It is Claude-specific and its branch needs reconciliation with current main and exact-head CI. PR #595 now defines the Friday-owned gateway protocol. Antigravity's separate identity and scoped MCP connection are not implemented yet. The manual consumer-app relay remains a fallback design only.

This document defines the target and acceptance contract. It does not claim the gateway, Obsidian bridge, Antigravity connection or physical-device path is complete.
