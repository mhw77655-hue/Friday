# Friday Live Control v2

This is the replacement server implementation for the existing Friday Android live-inspection connection.

## Migration invariants

- Keep the existing Railway service identity, public hostname, environment variables, OAuth resource URL, and mounted `/data` volume.
- Keep `FRIDAY_STATE_PATH` pointed at the existing persisted state file. This preserves the enrolled device public key and pairing record; do not reset pairing.
- Keep the Android `/device` WebSocket path and the signed challenge format compatible with the currently installed app.
- Keep the MCP endpoint at `/mcp` so the authenticated ChatGPT connector does not need a new URL.
- Deploy by changing the existing Railway service root directory to this folder only after CI passes. Rollback is changing the root directory back to `/services/friday-inspection`; the original folder and volume remain intact.

## Improvements over the previous service

- Strictly validates the current privacy-minimised operational snapshot, including v1-v4 contracts.
- Accepts the exact legacy v3 envelope shape emitted by early clients that had the v4 projection fields before the schema label was incremented.
- Supports up to 128 KiB WebSocket frames for the bounded capability inventory while retaining strict field and nested-object allowlists.
- Adds server-side WebSocket ping/pong liveness detection.
- Retains OAuth owner validation, P-256 device proof, one-time pairing, revocation, audit events, bounded request timeouts, typed engineering command authorization, and privacy-minimised snapshots.

## Security boundary

This service does not provide shell access, arbitrary code execution, unrestricted Android UI automation, or bypass Android owner-consent requirements. Mutating engineering commands remain behind Friday's separate standing engineering-control grant and the existing typed command allowlist.

## Local checks

```sh
npm ci --ignore-scripts --no-audit --no-fund
npm run check
npm test
```

## Deployment

Use the existing Railway service `friday-inspection` rather than creating a second service. This preserves its public hostname and attached state volume. Set the service root directory to `/services/friday-live-control-v2`, retain `npm start`, health check `/health`, and all existing environment variables and volume mounts.
