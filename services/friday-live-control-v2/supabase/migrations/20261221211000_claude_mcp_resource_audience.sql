-- Give dynamically registered Claude MCP clients the Claude-specific resource audience.
-- ChatGPT and other OAuth clients keep the existing /mcp audience.
-- Match both the registered client identity and Claude's fixed callback URI;
-- never trust the mutable client_name alone.
create or replace function public.friday_mcp_access_token_hook(event jsonb)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  claims jsonb := coalesce(event->'claims', '{}'::jsonb);
  auth_method text := event->>'authentication_method';
  is_claude_mcp_client boolean := false;
begin
  if auth_method in ('oauth', 'oauth_provider/authorization_code', 'token_refresh')
     and jsonb_typeof(claims->'client_id') = 'string'
     and length(claims->>'client_id') > 0 then
    select exists (
      select 1
      from auth.oauth_clients as client
      where client.id::text = claims->>'client_id'
        and client.client_name = 'Claude'
        and client.redirect_uris = 'https://claude.ai/api/mcp/auth_callback'
        and client.deleted_at is null
    ) into is_claude_mcp_client;

    claims := jsonb_set(
      claims,
      '{aud}',
      to_jsonb(
        case when is_claude_mcp_client
          then 'https://friday-inspection-production.up.railway.app/claude/mcp'
          else 'https://friday-inspection-production.up.railway.app/mcp'
        end
      ),
      true
    );
  end if;

  return jsonb_build_object('claims', claims);
end;
$$;

revoke all on function public.friday_mcp_access_token_hook(jsonb) from public;
revoke all on function public.friday_mcp_access_token_hook(jsonb) from anon, authenticated;
grant usage on schema public to supabase_auth_admin;
grant execute on function public.friday_mcp_access_token_hook(jsonb) to supabase_auth_admin;
