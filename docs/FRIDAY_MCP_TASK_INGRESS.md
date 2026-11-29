# ChatGPT → Friday bounded task ingress

Status: implementation in PR #224; not yet merged or physically accepted.

## Purpose

Add an actual ChatGPT-to-Android task path to the existing Friday MCP integration. ChatGPT can submit a bounded engineering/research proposal; the authenticated Android process validates it against the installed source revision and persists it in Friday's canonical LocalTaskInbox. ChatGPT can then query the status of that same stable task ID.

This is not a second owner-facing conversation, a model-provider replacement, or a remote-control interface. Friday remains the owner-facing companion and the local authority.

## MCP tools

- `friday_capabilities`: read the current authenticated phone's packaged source declaration.
- `friday_submit_task`: submit a public, bounded proposal with a stable task key, goal, instructions, acceptance criteria and expiry.
- `friday_task_status`: read a closed allowlist of status and owner-review decision fields for a ChatGPT-originated proposal.
- `friday_live_status` and `friday_inspection_snapshot`: existing read-only device evidence.

## Device-side policy

1. The external inspection session is explicitly enabled by the owner and expires after 15 minutes.
2. A separate **Allow ChatGPT task proposals** switch is default-OFF and must be enabled during each inspection session. Pairing or inspection consent does not imply task-intake consent.
3. Android validates the exact envelope fields, identifier formats, task size, expiry, clock skew and exact installed `BuildConfig.SOURCE_REVISION`.
4. A stable task key is bound to the device identity and hashed into a stable task ID. The durable inbox arguments contain only stable task content and source revision, not per-delivery timestamps, so retrying the same proposal is idempotent; reusing the key with different content is rejected by the canonical local inbox. The expiry limits delivery acceptance; once imported, the task remains in the inbox for owner review.
5. Friday imports the task with source `chatgpt-cloud`, capability `review_external_agent_proposal`, and `requiresApproval=true`. It therefore enters `WAITING_APPROVAL`.
6. The proposal is not claimed, executed, approved, or converted into a privileged phone action. Existing owner review records acceptance for consideration only; a separate locally authored task is required for execution.
7. The status tool returns only task ID, source/capability, state, approval flag, timestamps, decision and the explicit `executed=false` marker. It never returns arbitrary task arguments or private result payloads.

## Data and trust boundaries

- Only public project engineering/research content is permitted in task proposals.
- The service rejects obvious bearer/API/GitHub tokens and PEM private-key material as defense in depth. This is not a complete PII detector; callers must not include personal or sensitive content.
- The MCP HTTP endpoint authenticates the owner; the phone WebSocket uses the enrolled device's P-256 signature challenge. A request is correlated to the exact authenticated device session.
- The server rejects pending requests on disconnect, session replacement or revocation and bounds concurrent pending task proposals.
- Android persists before acknowledging. If persistence fails, ChatGPT receives a rejection rather than a false success.
- The server is a transport adapter only. Task identity, policy, durable state and review remain on Friday.

## Important infrastructure truth

The current ChatGPT cloud MCP integration still uses the already-deployed private HTTPS/WebSocket relay as its network rendezvous. This PR adds no new hosted service and does not use GitHub Issues as a runtime mailbox, but it does **not** remove that existing relay. ChatGPT's cloud connector cannot open a connection to a phone behind carrier NAT/private addressing without some reachable endpoint or network rendezvous. A truly relay-free deployment would require the phone to expose a publicly reachable authenticated HTTPS endpoint (for example, globally routable IPv6 plus a stable DNS name and suitable inbound firewall/network policy) and must be proven on the owner's carrier. Do not describe this PR as having eliminated all intermediaries.

## Acceptance still required

- Green CI for the exact PR head.
- Verify MCP tool discovery and authenticated owner access.
- With the phone connected and both owner switches enabled, submit one public test proposal and prove it appears in Friday's Task Inbox as `WAITING_APPROVAL`.
- Query the same stable task ID through `friday_task_status`.
- Prove duplicate submission is idempotent, changed-content key reuse is rejected, expired/wrong-revision proposals are rejected, and disconnect/revocation fail closed.
- Confirm no proposal is executed without a separate local authorization path.
- Physical-device acceptance is still required; emulator CI alone is insufficient.
