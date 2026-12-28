-- Route only recognized Friday MCP OAuth clients to their own resource audience.
-- Unknown OAuth clients are deliberately denied rather than inheriting ChatGPT access.
-- Antigravity/Gemini additionally require an active owner-approved OAuth consent row.

create or replace function public.friday_mcp_resource_audience(
  p_client_name text,
  p_redirect_uri text
)
returns text
language sql
immutable
set search_path = ''
as $$
  select case
    when p_client_name = 'ChatGPT'
      and p_redirect_uri = 'https://chatgpt.com/connector/oauth/uNBRQZe0g3qJ'
      then 'https://friday-inspection-production.up.railway.app/mcp'
    when p_client_name = 'Claude'
      and p_redirect_uri = 'https://claude.ai/api/mcp/auth_callback'
      then 'https://friday-inspection-production.up.railway.app/claude/mcp'
    when p_client_name = 'Google Antigravity'
      and p_redirect_uri = 'https://antigravity.google/oauth-callback'
      then 'https://friday-inspection-production.up.railway.app/antigravity/mcp'
    when p_client_name = 'Google Antigravity Remote'
      and p_redirect_uri = 'https://antigravity.google.com/oauth/callback'
      then 'https://friday-inspection-production.up.railway.app/antigravity/mcp'
    when p_client_name = 'Gemini CLI MCP Client'
      and p_redirect_uri ~ '^http://localhost:[0-9]{1,5}/oauth/callback$'
      then 'https://friday-inspection-production.up.railway.app/gemini/mcp'
    else null
  end;
$$;

revoke all on function public.friday_mcp_resource_audience(text, text) from public;
revoke all on function public.friday_mcp_resource_audience(text, text) from anon, authenticated;
grant usage on schema public to supabase_auth_admin;
grant execute on function public.friday_mcp_resource_audience(text, text) to supabase_auth_admin;
grant select on auth.oauth_clients, auth.oauth_consents to supabase_auth_admin;

create or replace function public.friday_mcp_access_token_hook(event jsonb)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  claims jsonb := coalesce(event->'claims', '{}'::jsonb);
  auth_method text := event->>'authentication_method';
  mapped_resource text;
  mapped_client_id uuid;
  requires_owner_consent boolean := false;
  has_owner_consent boolean := false;
begin
  if auth_method in ('oauth', 'oauth_provider/authorization_code', 'token_refresh')
     and jsonb_typeof(claims->'client_id') = 'string'
     and length(claims->>'client_id') > 0 then
    select
      client.id,
      public.friday_mcp_resource_audience(client.client_name, client.redirect_uris)
    into mapped_client_id, mapped_resource
    from auth.oauth_clients as client
    where client.id::text = claims->>'client_id'
      and client.deleted_at is null;

    requires_owner_consent := mapped_resource in (
      'https://friday-inspection-production.up.railway.app/antigravity/mcp',
      'https://friday-inspection-production.up.railway.app/gemini/mcp'
    );

    if requires_owner_consent
       and jsonb_typeof(claims->'sub') = 'string'
       and length(claims->>'sub') > 0 then
      select exists (
        select 1
        from auth.oauth_consents as consent
        where consent.client_id = mapped_client_id
          and consent.user_id::text = claims->>'sub'
          and consent.revoked_at is null
      ) into has_owner_consent;

      if not has_owner_consent then
        mapped_resource := null;
      end if;
    end if;

    -- Unknown, malformed, deleted, or unconsented clients get a non-routable audience.
    claims := jsonb_set(
      claims,
      '{aud}',
      to_jsonb(coalesce(
        mapped_resource,
        'https://friday-inspection-production.up.railway.app/invalid-client'
      )),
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

-- Fail the migration if the route map ever regresses.
do $$
begin
  if public.friday_mcp_resource_audience(
    'ChatGPT', 'https://chatgpt.com/connector/oauth/uNBRQZe0g3qJ'
  ) is distinct from 'https://friday-inspection-production.up.railway.app/mcp' then
    raise exception 'ChatGPT resource mapping regression';
  end if;
  if public.friday_mcp_resource_audience(
    'Claude', 'https://claude.ai/api/mcp/auth_callback'
  ) is distinct from 'https://friday-inspection-production.up.railway.app/claude/mcp' then
    raise exception 'Claude resource mapping regression';
  end if;
  if public.friday_mcp_resource_audience(
    'Google Antigravity', 'https://antigravity.google/oauth-callback'
  ) is distinct from 'https://friday-inspection-production.up.railway.app/antigravity/mcp' then
    raise exception 'Antigravity local resource mapping regression';
  end if;
  if public.friday_mcp_resource_audience(
    'Google Antigravity Remote', 'https://antigravity.google.com/oauth/callback'
  ) is distinct from 'https://friday-inspection-production.up.railway.app/antigravity/mcp' then
    raise exception 'Antigravity Remote resource mapping regression';
  end if;
  if public.friday_mcp_resource_audience(
    'Gemini CLI MCP Client', 'http://localhost:7777/oauth/callback'
  ) is distinct from 'https://friday-inspection-production.up.railway.app/gemini/mcp' then
    raise exception 'Gemini CLI resource mapping regression';
  end if;
  if public.friday_mcp_resource_audience(
    'Gemini CLI MCP Client', 'http://attacker.example/oauth/callback'
  ) is not null then
    raise exception 'Gemini redirect allowlist regression';
  end if;
  if public.friday_mcp_resource_audience(
    'Unrecognized OAuth client', 'https://attacker.example/callback'
  ) is not null then
    raise exception 'Unknown OAuth client must not receive ChatGPT audience';
  end if;
end;
$$;
