# Friday Live Control Bridge v2

Status: implementation in PR #351; server tests have passed on the current implementation branch. Android build and physical-device acceptance are still pending. Production has not been switched.

## Actual migration design

V2 replaces the existing Friday inspection MCP server implementation while preserving the live endpoint and the phone's existing enrollment identity. It does not introduce a second pairing ceremony or a second public hostname.

It reuses the currently installed app's authenticated inspection device identity, but starts the new outbound WebSocket automatically from the already owner-enabled direct Friday tunnel lifecycle. It extends that Android relay client with a typed engineering-command message. This avoids requiring a second inspection-consent toggle, a second pairing ceremony, the old MCP task-proposal queue, or the old direct tunnel's command submission queue.

This is a new backend and command protocol, not a brand-new Android network lifecycle. If the direct tunnel is disabled, the app is force-stopped, the device has no existing inspection enrollment, or Android/OEM policy prevents the service from running, V2 cannot silently bypass those restrictions.

## Topology

- Android Friday app: when its already owner-enabled direct tunnel starts, it also starts the enrolled Live Control WSS client. The new channel stops when that direct tunnel is disabled, unless the owner separately enabled inspection sharing. No inbound phone port, port forwarding, or public device address.
- Cloud service: the replacement server keeps the existing Railway service identity, hostname, OAuth audience, environment variables and mounted /data volume. It preserves enrolled device keys and pairing records.
- ChatGPT: connects to the same /mcp endpoint through the existing authenticated MCP tunnel. No second ChatGPT connector URL is required.
- Phone executor: V2 sends typed, versioned command envelopes into Friday's existing private engineering-command inbox. The existing Android executor verifies source revision, manifest hash, expiry, idempotency and operation allowlist, then enforces the standing engineering-control grant for sensitive operations.

## Implemented in this branch

1. Replacement Node/MCP service under services/friday-live-control-v2.
2. Backward-compatible /device handshake and /mcp endpoint; same state file contract.
3. Snapshot validation for v1-v4, including strict nested allowlists and compatibility for the early v3-labelled extended payload.
4. Bounded 128 KiB WSS frames and server ping/pong liveness tracking.
5. MCP tools for live status, capability declaration, typed engineering commands and command status.
6. Android WSS handlers for command dispatch/status.
7. Android adapter that reuses the existing FridayEngineeringCommandBridge executor and result ledger, serialized by a mutex to avoid duplicate concurrent processing.
8. Command IDs, identity hashes, source binding, expiry, idempotency, bounded result validation and audit events. Command arguments are not written to the cloud audit log.

## Authorization boundary

Read-only operational commands use the existing owner-enabled connection. Memory reads/writes, model changes, inventory refresh, UI inspection/actions and Builder kick remain subject to the existing on-device engineering-control and package-scope checks. V2 does not expose shell access, arbitrary file paths, arbitrary code execution, generic reflection, unrelated-app control, or approval bypass.

## Deployment plan

After Android build validation and server tests pass, switch the existing Railway friday-inspection service root directory from /services/friday-inspection to /services/friday-live-control-v2. Preserve the existing hostname, environment variables, health check, and 500 MB /data volume. The old source directory remains available for rollback.

For this exact owner-requested bridge update, the signed-release workflow includes a one-time auto-publish condition tied to PR #351's exact merge SHA. It still requires the main build, release signing, certificate verification, metadata/SHA verification and source-freshness checks to pass. Friday's existing periodic updater will install the published release through Shizuku when its grant is available; otherwise Android's existing updater stages it and surfaces its normal owner notification. Future releases retain the normal owner-dispatch gate.

The Railway switch has not yet been applied. No production data, device pairing record, or existing connection has been changed.

## Acceptance still required

- CI passes for the Node service and Android build.
- Existing enrolled phone reconnects to the replacement server without re-pairing.
- A fresh privacy-minimised snapshot is accepted.
- A read-only typed command completes end-to-end and returns a correlated result.
- Sensitive operations are rejected unless the existing owner grant is enabled.
- Reconnect, queue saturation, timeout and command-result recovery are verified.
- Physical-device acceptance is required before claiming the bridge is fully operational.
