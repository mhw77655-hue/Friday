# Friday Live Control Bridge v2

Status: PR #351 is merged. The replacement Railway service is deployed and healthy. The enrolled handset is still disconnected from V2; the Android build, signed release and end-to-end handset reconnection remain pending. The bridge is not yet accepted as operational.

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

Completed 2026-12-06: switched the existing Railway friday-inspection service root directory to /services/friday-live-control-v2 and deployed commit fd56a40fe0a8e9726753d3b018c993ef97d64f8b. Railway deployment bac2c914-4833-406a-a362-610cc217167c reached SUCCESS; /health passed. The existing friday-inspection-production.up.railway.app hostname, environment configuration, OAuth audience and live 500 MB /data volume remain attached. The old source directory remains available for rollback.

For this exact owner-requested bridge update, the signed-release workflow includes a one-time auto-publish condition tied to PR #351's exact merge SHA. It still requires the main build, release signing, certificate verification, metadata/SHA verification and source-freshness checks to pass. Friday's existing periodic updater will install the published release through Shizuku when its grant is available; otherwise Android's existing updater stages it and surfaces its normal owner notification. Future releases retain the normal owner-dispatch gate.

Post-deploy verification: V2 reports enrolled=true, revoked=false, connected=false. The persisted enrollment survived the switch, but the handset has not yet opened the V2 WebSocket. The separate existing direct tunnel reports connected. The main-branch Android build and signed-release workflow must finish before expecting the new package-replacement startup path to establish the V2 relay.

## Acceptance still required

- PR #351 Node-service and Android validation passed; the production main build is still running.
- Existing enrolled phone reconnects to the replacement server without re-pairing (not yet passed).
- A fresh privacy-minimised snapshot is accepted.
- A read-only typed command completes end-to-end and returns a correlated result.
- Sensitive operations are rejected unless the existing owner grant is enabled.
- Reconnect, queue saturation, timeout and command-result recovery are verified.
- Physical-device acceptance is required before claiming the bridge is fully operational.
