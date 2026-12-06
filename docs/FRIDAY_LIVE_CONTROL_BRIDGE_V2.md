# Friday Live Control Bridge v2

Status: implementation branch; not connected or device-accepted.

This is a new transport path. It does not depend on the legacy Friday Inspection relay, its task-proposal queue, its snapshot schema, or the existing Android-hosted OpenAI tunnel.

## Topology

- Android Friday app: an owner-enabled, lifecycle-supervised foreground agent maintains an outbound authenticated WebSocket to the control service. No inbound phone port, port forwarding, or public device address.
- Cloud control service: a separately deployed service owns device pairing, connection leases, bounded request correlation, durable command receipts, rate limits, audit events, and the remote MCP endpoint.
- ChatGPT: connects to the cloud service using MCP Streamable HTTP over HTTPS and owner authentication.
- Phone-side executor: receives only versioned, typed operations implemented by Friday itself. It does not expose a shell, arbitrary file access, generic RPC, or unrestricted Android control.

## Why this is separate

The existing live paths have independent failures (inspection relay disconnected, direct tunnel not currently connected, and legacy queue/snapshot incompatibilities). V2 must not call into those transports or reuse their queues and parsers. The old path remains available for rollback until V2 passes device acceptance.

## Required protocol properties

1. Device-initiated WSS connection with per-install identity, challenge-response authentication, rotation and revocation.
2. Heartbeats, reconnect with bounded exponential backoff, foreground-service lifecycle ownership and explicit owner enable/disable.
3. MCP Streamable HTTP endpoint at `POST /mcp`; strict Origin validation, HTTPS-only production, owner authentication and request-size limits.
4. Typed operation envelope: protocol version, operation ID, request ID, source revision, expiry, idempotency key, bounded arguments and expected result schema.
5. Server-side bounded concurrency and queue depth with backpressure. Never silently drop a command or report it accepted before the phone acknowledges durable receipt.
6. Phone-side operation allowlist, owner-controlled scopes, confirmation for sensitive mutations, audit trail, timeout and cancellation semantics.
7. End-to-end evidence: ChatGPT tool call -> cloud request -> Android receipt -> Friday operation -> correlated result -> ChatGPT response.
8. No transcript, audio, personal files, credentials, arbitrary memory contents or unrelated-app screen data exported by default.

## Initial operation families

Read-only first:
- connection.health
- app.identity
- runtime.status
- models.status
- diagnostics.summary
- ui.snapshot (Friday app only)

Owner-authorized bounded actions after read-only acceptance:
- models.load / models.unload / models.select
- voice.restart
- app.restart
- Friday-owned UI actions with expected-state checks

No shell, arbitrary file paths, arbitrary code execution, generic method invocation, or remote approval bypass.

## Release gates

- Cloud unit and security tests pass.
- Android protocol and lifecycle instrumentation tests pass.
- Pairing, key rotation, revoke and reconnect pass.
- Queue saturation returns explicit backpressure and never corrupts results.
- A physical Android device remains connected over Wi-Fi and mobile data with screen off under the owner-enabled foreground service.
- A real ChatGPT MCP call is observed end-to-end against the installed build revision.
- Existing bridge and app data remain untouched until V2 is proven.

## Current state

Only the isolated Git branch and this contract have been created. No new service has been deployed, no Android build has been produced, and no ChatGPT connection has been attached yet.
