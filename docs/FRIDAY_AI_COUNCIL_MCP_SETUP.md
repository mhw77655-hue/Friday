# Friday AI council MCP setup

Friday is the gateway and authority. The agents do not share private chat histories or provider credentials. They share only the owner-selected Obsidian vault through Friday's bounded MCP tools. Friday's local task ledger, approvals, execution and evidence remain authoritative.

## Provider surfaces

| Agent/client | MCP endpoint | Shared-vault scope |
|---|---|---|
| ChatGPT | `/mcp` | `vault.*`, using the ChatGPT/Friday grant |
| Claude | `/claude/mcp` | `claude.obsidian.*`, plus the separate Claude GitHub and companion grants |
| Google Antigravity | `/antigravity/mcp` | `friday_shared_vault_*`, using the separate Antigravity grant |
| Gemini CLI | `/gemini/mcp` | `friday_shared_vault_*`, using the separate Gemini grant |

The phone app displays the exact base URL and provider-specific endpoints in Settings > Live Control. Do not invent or hardcode a hostname from an old build.

## OAuth audience routing (required before provider sign-in)

The connected `friday-auth` Supabase project currently has OAuth 2.1 clients dynamically registered for ChatGPT and Claude only. The existing access-token hook maps Claude separately and must not let every unknown client inherit ChatGPT's `/mcp` audience. PR #650 adds a migration that explicitly maps known provider name/callback combinations and gives unknown clients a non-routable audience. It also requires an active owner-approved OAuth consent for Antigravity and Gemini.

After PR #650 passes CI and is merged, apply its migration to the `friday-auth` project before connecting the new providers. Dynamic Client Registration is already in use in this project; no service-role key belongs in any client config.

Expected registered client metadata:
- Antigravity App: client name `Google Antigravity`, redirect URI `https://antigravity.google/oauth-callback`.
- Antigravity Remote Agents: client name `Google Antigravity Remote`, redirect URI `https://antigravity.google.com/oauth/callback`.
- Gemini CLI: client name `Gemini CLI MCP Client`, loopback redirect URI `http://localhost:<random-port>/oauth/callback`.

Only approve the request when the client name and redirect URI match the provider you are actually connecting. The OAuth consent page identifies the owner and shows the requesting client/scopes; Friday's own read/write vault grants remain separate. Gemini CLI cloud-workstation callback URLs are not currently allowlisted; use a local CLI session unless that support is explicitly added and tested.

## Owner grants

1. Pair and enable Friday Live Control on the Friday phone.
2. Select the one Obsidian vault folder in Friday's Obsidian/Claude companion settings.
3. In Settings > Live Control, independently enable read access for each provider that should participate.
4. Enable write only when that provider needs to add/update Markdown handoffs. Write requires the standing engineering-control grant. It does not permit deletion, arbitrary files, tablet actions, model loading or task execution.
5. Keep unused providers disabled. Revoking Live Control clears the provider grants.

ChatGPT's grant is independent from Claude, Antigravity and Gemini. Claude's companion permissions remain independent from the shared-vault grants. No provider inherits another provider's OAuth token or permissions.

## Google Antigravity

Antigravity supports remote Streamable HTTP MCP and OAuth 2.0 PKCE. In Antigravity IDE, open the agent panel's MCP Servers menu, choose Manage MCP Servers, then View raw config. Add the following entry, replacing the URL with the exact Antigravity endpoint shown by Friday:

```json
{
  "mcpServers": {
    "friday": {
      "serverUrl": "https://YOUR-FRIDAY-HOST/antigravity/mcp"
    }
  }
}
```

Antigravity should discover the protected-resource metadata and authenticate through Friday's Supabase OAuth server. The OAuth server must have OAuth 2.1 and Dynamic Client Registration enabled, or a pre-registered client with the documented Antigravity redirect URI. Do not paste a Supabase service-role key, GitHub token, or another provider's token into this configuration.

Antigravity is a creative/proposal peer. Its vault write access is optional and separately gated. It cannot execute tasks or control the tablet through this MCP endpoint.

## Gemini CLI

Gemini CLI supports remote Streamable HTTP MCP and OAuth dynamic discovery. Add the endpoint shown by Friday:

```sh
gemini mcp add --transport http friday https://YOUR-FRIDAY-HOST/gemini/mcp
gemini mcp list
```

Complete the OAuth flow when prompted. If the client cannot discover or register, check that Supabase OAuth 2.1 and Dynamic Client Registration are enabled and that the consent screen is reachable. Do not work around OAuth by embedding a long-lived bearer token.

This is the Gemini CLI connection. Do not assume the Google AI Studio browser interface itself can attach an arbitrary remote MCP server.

## Claude and ChatGPT

- Claude: add the `/claude/mcp` endpoint as a custom remote connector on each Claude account/device that should participate. Each account must authorize separately. The endpoint exposes Claude's owner-granted Obsidian, Friday companion, and bounded GitHub operations.
- ChatGPT: add the `/mcp` endpoint as a custom MCP connector in ChatGPT where developer connectors are supported. ChatGPT's shared-vault read/write grants are separate from Claude's.

## Collaboration protocol

Every agent should:
1. Read the shared Current State, active task, relevant decisions and evidence before acting.
2. Treat the vault as shared project context, not as a source of truth for GitHub status or device state.
3. Propose changes with exact repository refs and test evidence.
4. Append a dated handoff with inspected files, exact commit/PR/run IDs, test outcomes, blockers and next step.
5. Preserve disagreements; do not overwrite another agent's findings.

Friday reconciles handoffs against GitHub, its local ledger and live-device evidence. A note in Obsidian is not approval, a passing CI job is not physical acceptance, and a proposal never authorizes an action.

## Verified versus pending

The service route, OAuth metadata and actor-specific allowlist are covered by automated tests. A successful sign-in from a real Antigravity client and Gemini CLI session, and real shared-vault read/write round trips, remain external acceptance tests. Do not mark either provider connected until those tests have actually been performed.
