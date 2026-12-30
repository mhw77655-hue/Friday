# Friday Live Control v2

This is Friday's public MCP ingress and authenticated message relay. It exposes `/mcp` for the ChatGPT connector and `/claude/mcp` for Claude, then forwards approved device commands over the phone's outbound authenticated `/device` WebSocket. Android actions, model execution, local memory and device-side operations run on Friday's phone; this service provides public reachability, OAuth, command routing and durable pairing state. It is not Friday's brain or Android execution runtime.

## Production invariants

- The repository retains a Railway deployment target and a previously configured public hostname. Its current availability is **not verified**; the latest canonical delivery-plan note (2026-12-29) records that the Railway trial expired. Do not treat this as a live, working replacement until its health and reconnect path are verified.
- Friday's on-device operations execute in the Android app. This service is the remote MCP ingress/OAuth/message relay. The saved URL in Friday Settings may still contain the legacy Railway hostname; changing it requires a replacement public HTTPS ingress. The GitHub task relay is asynchronous and public-only, so it is not a replacement for private/live MCP or device control.
- Keep `FRIDAY_STATE_PATH` pointed at the existing persisted state file. This preserves the enrolled device public key and pairing record; never reset pairing as a connection-repair shortcut.
- Keep the Android `/device` WebSocket path and signed challenge format compatible with the installed client.
- Keep the existing MCP endpoint at `/mcp` so the authenticated ChatGPT connector does not need a new URL. The separate `/claude/mcp` resource must not change its resource audience or command actor.
- Preserve only variables used by this service: `PUBLIC_HOST`, `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, `FRIDAY_OWNER_EMAIL`, `FRIDAY_STATE_PATH`, `PORT`, and `NODE_ENV`.
- Do not copy or restore the retired bridge's `CONTROL_PLANE_API_KEY` or `CONTROL_PLANE_TUNNEL_ID`. The v2 server has no references to either variable.
- Do not recreate `friday-openai-tunnel`, its tunnel client, or its command relay.

## Live Control v2 capabilities

- Strictly validates the privacy-minimised operational snapshot and capability manifest.
- Uses typed, allowlisted engineering commands with owner-grant enforcement and correlated execution evidence.
- Keeps the legacy, v3 and existing ChatGPT v4 command manifest hashes byte-for-byte stable. Claude's dedicated endpoint uses a separate actor-bound v5 manifest.
- Exposes Claude companion operations through `/claude/mcp`: selected-vault Markdown list/search/read/create/update, persistent GitHub `SKILL.md` import/read, the typed Friday command surface, and bounded access to the Friday GitHub repository and CI evidence.
- Enforces a separate Claude Companion master grant and independent grants for Obsidian read/write, skill import, Friday memory, Friday UI, device inventory, model control, Builder kick, GitHub read, candidate PR writes and workflow edits. Claude mutations do not inherit the ChatGPT engineering grant.
- Uses Friday's Android Keystore-backed GitHub credential for the fixed Friday repository. The credential is never returned through MCP. Claude can create bounded candidate branches/PRs but cannot merge, publish releases or access signing material. Workflow changes require a separate high-impact grant. Arbitrary repository code is never executed.
- Includes a read-only pinned-catalog and imported-GGUF inventory in `models.status` without returning private file paths, plus the live RAM, CPU, thermal, battery, PSI, and recent-OOM values used by the admission governor.
- Loads a pinned catalog model by its allowlisted catalog ID or an imported model by its registered UUID through `models.load_model` with `provider_type=LOCAL_GGUF`; callers cannot supply arbitrary paths.
- Runs a fixed, bounded local inference self-test through `models.refresh_health` with `self_test=true`; callers cannot inject arbitrary prompts through this diagnostic operation.
- Retains OAuth owner validation, P-256 device proof, one-time pairing, revocation, audit events, bounded request timeouts, WebSocket ping/pong liveness detection, and privacy-minimised snapshots.
- Provides owner-authorized `device.packages.scan` and bounded `device.packages.page` commands. Android obtains the complete installed-package metadata through the verified Shizuku PackageManager Binder, persists the snapshot locally, and serves pages over Live Control. This path does not use AccessibilityService, `rootInActiveWindow`, or require Friday to be the foreground app.

## Security boundary

This service does not provide shell access, arbitrary code execution, unrestricted Android UI automation, or bypass Android owner-consent requirements. Mutating ChatGPT engineering commands remain behind Friday's standing engineering-control grant. Claude commands use a separate actor-bound permission model and the same typed Android allowlist; high-impact capabilities require their own on-device grants. Imported model activation resolves only an allowlisted pinned-catalog ID or registered private-vault UUID and verifies the file before loading. Explicit reasoning-model activation fails closed on a resource downgrade; it never silently loads a requested 2B model into the resident tier.

## Local checks

```sh
npm ci --ignore-scripts --no-audit --no-fund
npm run check
npm test
```

## Deployment

The repository's Railway deployment target uses root directory `/services/friday-live-control-v2`, start command `npm start`, health check `/health`, and a `/data` volume. Deployment status is not established by this repository file. Preserve the existing state volume and OAuth resource URL if the service is intentionally restored; do not create a second service or reset pairing. Removing the external relay entirely requires another publicly reachable HTTPS endpoint; a phone behind ordinary NAT/firewalls cannot directly receive Claude's remote MCP requests without such an ingress path.


### Persisted enrollment recovery

The production server fails closed if `/data/state.json` is missing, unreadable, malformed or structurally invalid. A valid state file is accompanied by `/data/state.json.initialized`; the marker prevents a later missing state file from being mistaken for a fresh install. For a genuinely new production volume only, set `FRIDAY_ALLOW_EMPTY_STATE_ON_FIRST_RUN=true` for the first successful initialization, then remove the flag. Never remove the state file or marker as a connection-repair shortcut. If either is damaged, preserve both and perform an owner-reviewed recovery from a known-good volume backup.


State updates are persisted through a unique, exclusive temporary file. Friday fsyncs the temporary file before atomically renaming it over `state.json`, then fsyncs the parent directory before reporting the save as durable. A write/fsync/rename failure is surfaced; a directory-fsync failure after rename is reported as durability-uncertain rather than silently treated as success.
