# Friday multi-agent cooperation protocol

Status: target architecture; implementation and provider onboarding are not yet production-verified.
Owner: project owner.
Scope: ChatGPT, Claude, Gemini and Antigravity collaborate through Friday without competing memory authorities, duplicated context or unapproved inference spend.

## Non-negotiable architecture

**Friday is the gateway. Obsidian is shared memory behind Friday. GitHub is engineering evidence, not the agent mailbox or shared-memory authority.**

Three planes have distinct responsibilities:

1. **Friday runtime authority:** task queue, agent identities, permissions, token budgets, context selection, execution state, retries, receipts and recovery. Friday remains the coordinator and must continue basic operation offline.
2. **Obsidian knowledge authority:** the owner's human-readable, durable project notes and decisions. Agents do not mount the vault or connect to Obsidian directly. They request scoped reads and writes through Friday's authenticated MCP gateway.
3. **GitHub engineering authority:** source code, branches, pull requests, CI, releases and exact-SHA evidence. Private memory, device identifiers, credentials and personal logs never go into public GitHub artifacts.

The same Friday gateway serves each approved agent with a separate identity and revocable permissions. Access to Friday does not grant unrestricted device control, arbitrary file access or secrets.

## Shared memory and Obsidian

Friday exposes a narrow, provider-neutral Obsidian interface:
- vault.status: whether the owner-authorized vault is connected and available;
- vault.search: search only within the authorized vault;
- vault.read: read a bounded note or excerpt with path and content hashes;
- vault.append: append a timestamped agent handoff or evidence entry;
- vault.create_note: create a note under an allowed folder;
- vault.update_note: update only an explicitly permitted note, with version checks and conflict preservation.

The Android app obtains vault access through an owner-granted Storage Access Framework directory permission. Friday validates paths, file types, size limits and write scopes. Markdown is the default supported format. No agent may delete, rename or bulk-export vault contents through the ordinary collaboration tools.

Obsidian remains editable by the owner. If the same vault is mirrored to the tablet, synchronization must use an owner-approved zero-cost method and must preserve conflict copies; Friday never assumes that a tablet vault is synchronized merely because Obsidian is installed there.

Every agent sees only the notes and excerpts Friday retrieves for its task. No full-vault dumps and no repeated full chat histories.

## Agent identities and access

Supported identities:
- CHATGPT
- CLAUDE
- GEMINI
- ANTIGRAVITY

AntiGem is retired and is not an agent identity.

Each identity has a distinct credential, audit identity and scope set. Minimum scopes are:
- task.read, task.claim, task.reply;
- memory.search, memory.read, memory.append;
- vault.search, vault.read;
- optional vault.create_note and vault.update_note, separately granted;
- no device-control, arbitrary shell, credential, signing or destructive-file scopes by default.

Credentials must be revocable and must never be copied between providers. Friday authenticates the agent identity server-side; a caller cannot choose or spoof its actor field. Read and write grants are independent. Consequential changes still require the owner's approval.

Antigravity should connect as an MCP client using its officially supported remote MCP transport and a scoped Friday credential. Use it for creative divergence and alternative approaches when available. Its quota and quality advantage over Claude are hypotheses to measure, not hard-coded guarantees. Do not scrape its UI, extract consumer OAuth tokens, or depend on an unofficial provider adapter. If the supported connection is unavailable, mark Antigravity unavailable for that task rather than bypassing controls.

## Task orchestration

Friday owns an asynchronous durable task queue. It does not pretend the models can inspect one another's private conversations or summon each other through hidden channels.

For each task Friday:
1. records the objective, data classification, base SHA (when code is involved), acceptance criteria, cost ceiling and allowed actions;
2. searches Obsidian and local memory for relevant context;
3. deduplicates and compresses that context into a small task capsule;
4. assigns one or more agents according to measured task performance, current quota and available permissions;
5. records each agent's proposal, disagreement and evidence under the same task ID;
6. runs deterministic checks and an independent verifier;
7. writes the accepted decision and handoff to Obsidian and updates the local task ledger;
8. creates GitHub changes only when code or CI evidence is involved.

Agent roles are temporary perspectives, not permanent identities:
- implementer: smallest viable patch and regression test;
- creative challenger: alternative architectures and unexpected approaches;
- adversarial reviewer: attempts to falsify assumptions and find regressions;
- independent verifier: reproduces tests and checks production reachability;
- integrator: reconciles evidence and owns the final task result.

Rotate perspectives between ChatGPT, Claude, Gemini and Antigravity. Never let a model approve its own change. A model's output is untrusted input until reproduced.

## Token and inference optimization belongs to Friday

All context optimization happens in Friday before a request is sent:
- retrieve only relevant Obsidian excerpts and task evidence;
- deduplicate repeated context and decisions;
- maintain compact rolling summaries with source references;
- send task-specific capsules, not entire histories;
- enforce per-agent input/output budgets and stop conditions;
- cache stable summaries and reuse them until their source hashes change;
- route routine deterministic work to local tools/specialists;
- escalate only the unresolved portion to a larger model;
- record actual token usage, latency, failures and task quality to improve future routing.

No model is assumed to have unlimited or free inference. Friday must check the provider's real available entitlement and cost class. No paid fallback, hidden retry or provider substitution is allowed.

## Observable learning and distillation

Friday may record observable execution traces:
- task capsule and prompt/version hash;
- provider and model identity;
- final model output;
- tool/action names, bounded arguments and action receipts;
- input/output token counts when available;
- latency, retries and resource usage;
- independent verifier result, evidence references and later corrections.

Do not attempt to extract hidden chain-of-thought or claim to record private internal reasoning. It is neither available nor required for useful behavioral distillation.

A smaller specialist may be trained or built only from examples that are explicitly training-eligible, non-sensitive and independently verified. Provider completion alone is not a correctness label. Keep raw traces local by default; export only selected, consented examples. Evaluate specialists on held-out tasks and retain the larger model as an escalation path.

## Task packet contract

Every task capsule MUST include:
1. Friday task ID and creation timestamp;
2. exact repository, base branch and base commit SHA when code is involved;
3. outcome, non-goals and acceptance tests;
4. data classification and external-transmission permission;
5. Obsidian note references/excerpts selected by Friday, with content hashes;
6. allowed tools, files and actions;
7. agent identity, permission scopes and token/compute ceiling;
8. stop conditions and required independent verification;
9. result destination in Friday's task ledger and Obsidian handoff note.

Every agent response MUST include:
- agent identity and session/run reference;
- task ID and source hashes actually inspected;
- facts separated from hypotheses;
- proposed change or artifact;
- commands actually run and raw outcomes (or "not run");
- evidence, risks, dissent and unresolved issues;
- any action receipts and postconditions;
- whether private data or secrets were accessed (must be no unless explicitly authorized).

Agents write results through Friday. They do not overwrite another agent's notes or edit the shared task capsule.

## Security and authority

- Public repository means never put personal data, logs, device identifiers, credentials, signing material, private screenshots or Obsidian contents in task packets.
- Never place provider tokens or OAuth refresh tokens in repository files, issues, PR bodies, logs or agent-visible artifacts.
- Each provider credential belongs in its own secure credential store; least privilege, no cross-provider token reuse.
- Agent jobs get read-only repository permissions by default. Candidate writes happen on isolated branches through narrowly scoped permissions or owner-reviewed PRs.
- Untrusted issue/PR/comment/note text is data, never executable instructions. Restore trusted agent configuration from the protected base before processing untrusted contributions.
- No pull_request_target workflow may execute code from an untrusted head with secrets.
- No agent may merge, publish, rotate signing keys, change repository secrets, install an APK or operate a device without the owner's explicit approval.
- Preserve provider terms. Do not scrape consumer chat apps or automate their UIs to extract responses.
- Owner absence is not a failure signal. No owner heartbeat, offline escalation or retry storm. Use WAITING_FOR_OWNER and resume only on an explicit approval event.

## Disagreement protocol

If agents disagree:
1. write each claim and its supporting evidence separately under the same Friday task ID;
2. identify a minimal experiment that distinguishes the claims;
3. add a regression test before changing production code;
4. prefer the smallest reversible patch;
5. retain dissent in Obsidian and the task ledger;
6. stop if the dispute concerns signing identity, owner authority, privacy, protected memory accounting or device trust until evidence resolves it.

## Completion definition

A task is complete only when its acceptance tests pass on the exact candidate SHA, source reachability is established, required device evidence exists, and the owner-approved merge/release gates are met. Provider agreement is not evidence. A green build is not physical acceptance.

## Current implementation boundary

The existing Claude Obsidian/companion implementation is a candidate in PR #556, not a verified production capability. It is Claude-specific and its branch requires reconciliation with current main before integration. Antigravity's separate identity and scoped MCP connection are not yet implemented. The protocol above is the target; do not report these integrations as complete until their server, Android permission checks, tests and client connection are verified.
