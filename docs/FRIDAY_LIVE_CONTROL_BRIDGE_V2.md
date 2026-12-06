# Friday Live Control Bridge v2

Status: implementation in PR #351; server tests have passed on the current implementation branch. Android build and physical-device acceptance are still pending. Production has not been switched.

## Actual migration design

V2 replaces the existing Friday inspection MCP server implementation while preserving the live endpoint and the phone's existing enrollment identity. It does not introduce a second pairing ceremony or a second public hostname.

The Android app uses a dedicated Live Control client (`ai.friday.assistant.livecontrol`): one outbound WebSocket to `/device`, authenticated with the phone's existing Android Keystore identity. It is gated by its own owner grant (`Enable Live Control`, default OFF, migrated once from the previous owner consent) and, separately, the engineering-control grant. It is hosted by the owner-visible foreground service and resumed on app start, boot and package replacement while authorized.

If Live Control is disabled, the app is force-stopped, the device has no enrollment, or Android/OEM policy prevents the service from running, the channel cannot silently bypass those restrictions. The phone records a redacted status code (for example `dns_failure`, `tls_failure`, `websocket_http_rejected`, `auth_rejected`, `manifest_rejected`, `connected`) instead of failing silently. The server pings device sockets every 30 seconds and terminates stale ones.

## Topology

- Android Friday app: when the owner enables Live Control, the dedicated client opens the enrolled WSS connection with bounded backoff and a 20 second heartbeat. No inbound phone port, port forwarding, or public device address.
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
