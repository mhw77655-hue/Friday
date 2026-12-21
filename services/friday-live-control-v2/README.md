# Friday Live Control v2

This is the sole production command-and-inspection server for the Friday Android application. It communicates with the Android Live Control v2 client over the authenticated `/device` WebSocket and exposes the owner-authenticated MCP endpoint at `/mcp`.

## Production invariants

- Use the existing Railway service `friday-live-control-v2`, its public hostname, OAuth resource URL, and mounted `/data` volume.
- Keep `FRIDAY_STATE_PATH` pointed at the existing persisted state file. This preserves the enrolled device public key and pairing record; never reset pairing as a connection-repair shortcut.
- Keep the Android `/device` WebSocket path and signed challenge format compatible with the installed client.
- Keep the MCP endpoint at `/mcp` so the authenticated ChatGPT connector does not need a new URL.
- Preserve only variables used by this service: `PUBLIC_HOST`, `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, `FRIDAY_OWNER_EMAIL`, `FRIDAY_STATE_PATH`, `PORT`, and `NODE_ENV`.
- Do not copy or restore the retired bridge's `CONTROL_PLANE_API_KEY` or `CONTROL_PLANE_TUNNEL_ID`. The v2 server has no references to either variable.
- Do not recreate `friday-openai-tunnel`, its tunnel client, or its command relay.

## Live Control v2 capabilities

- Strictly validates the privacy-minimised operational snapshot and capability manifest.
- Uses typed, allowlisted engineering commands with owner-grant enforcement and correlated execution evidence.
- Keeps the legacy and v3 command manifest hashes byte-for-byte stable for existing installations. New Claude companion operations use a separate v4 manifest so older model activation and diagnostic commands remain compatible.
- Exposes Claude companion operations through the existing owner-authenticated MCP endpoint: selected-vault Markdown list/search/read/create/update and a persistent local skill library with GitHub `SKILL.md` import/read operations.
- Enforces a separate Claude Companion master grant, separate Obsidian read/write grants, and a separate skill-import grant on Android. Mutations and imports also require the existing standing engineering-control grant. Arbitrary repository code is never executed.
- Includes a read-only pinned-catalog and imported-GGUF inventory in `models.status` without returning private file paths, plus the live RAM, CPU, thermal, battery, PSI, and recent-OOM values used by the admission governor.
- Loads a pinned catalog model by its allowlisted catalog ID or an imported model by its registered UUID through `models.load_model` with `provider_type=LOCAL_GGUF`; callers cannot supply arbitrary paths.
- Runs a fixed, bounded local inference self-test through `models.refresh_health` with `self_test=true`; callers cannot inject arbitrary prompts through this diagnostic operation.
- Retains OAuth owner validation, P-256 device proof, one-time pairing, revocation, audit events, bounded request timeouts, WebSocket ping/pong liveness detection, and privacy-minimised snapshots.
- Provides owner-authorized `device.packages.scan` and bounded `device.packages.page` commands. Android obtains the complete installed-package metadata through the verified Shizuku PackageManager Binder, persists the snapshot locally, and serves pages over Live Control. This path does not use AccessibilityService, `rootInActiveWindow`, or require Friday to be the foreground app.

## Security boundary

This service does not provide shell access, arbitrary code execution, unrestricted Android UI automation, or bypass Android owner-consent requirements. Mutating engineering commands, including imported-model activation and inference self-tests, remain behind Friday's separate standing engineering-control grant and the typed Android command allowlist. Imported model activation resolves only an allowlisted pinned-catalog ID or registered private-vault UUID and verifies the file before loading. Explicit reasoning-model activation fails closed on a resource downgrade; it never silently loads a requested 2B model into the resident tier.

## Local checks

```sh
npm ci --ignore-scripts --no-audit --no-fund
npm run check
npm test
```

## Deployment

The existing Railway service is `friday-live-control-v2`, with root directory `/services/friday-live-control-v2`, start command `npm start`, health check `/health`, and the existing `/data` volume. Deploy only after the service checks pass. Preserve the existing state volume and OAuth resource URL; do not create a second service or reset pairing.
