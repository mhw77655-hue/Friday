-- Fail closed for Gemini and Antigravity OAuth tokens when the subject claim is absent,
-- malformed, or has no active owner-approved consent.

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

    if requires_owner_consent then
      -- A missing or malformed subject is not evidence of owner approval.
      -- Leave has_owner_consent false unless an exact active row is found.
      if jsonb_typeof(claims->'sub') = 'string'
         and length(btrim(claims->>'sub')) > 0 then
        select exists (
          select 1
          from auth.oauth_consents as consent
          where consent.client_id = mapped_client_id
            and consent.user_id::text = claims->>'sub'
            and consent.revoked_at is null
        ) into has_owner_consent;
      end if;

      if not has_owner_consent then
        mapped_resource := null;
      end if;
    end if;

    claims := jsonb_set(
      claims,
      '{aud}',
      to_jsonb(coalesce(mapped_resource, 'https://friday-inspection-production.up.railway.app/invalid-client')),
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

-- Exercise the actual Auth hook against temporary rows. Every row is deleted
-- before the migration completes; this leaves no OAuth client or consent behind.
do $$
declare
  test_client_id uuid := gen_random_uuid();
  test_user_id uuid;
  test_consent_id uuid := gen_random_uuid();
  result_missing_subject jsonb;
  result_without_consent jsonb;
  result_with_consent jsonb;
  result_after_revoke jsonb;
  invalid_audience constant text := 'https://friday-inspection-production.up.railway.app/invalid-client';
  gemini_audience constant text := 'https://friday-inspection-production.up.railway.app/gemini/mcp';
begin
  select id into test_user_id from auth.users order by created_at limit 1;
  if test_user_id is null then
    raise exception 'A test Auth user is required to validate temporary owner consent';
  end if;

  insert into auth.oauth_clients (
    id, registration_type, redirect_uris, grant_types, client_name,
    client_type, token_endpoint_auth_method
  ) values (
    test_client_id, 'dynamic', 'http://localhost:7777/oauth/callback',
    'authorization_code,refresh_token', 'Gemini CLI MCP Client',
    'public', 'none'
  );

  result_missing_subject := public.friday_mcp_access_token_hook(jsonb_build_object(
    'authentication_method', 'oauth',
    'claims', jsonb_build_object('client_id', test_client_id::text)
  ));
  if result_missing_subject #>> '{claims,aud}' is distinct from invalid_audience then
    raise exception 'Gemini token without subject must fail closed';
  end if;

  result_without_consent := public.friday_mcp_access_token_hook(jsonb_build_object(
    'authentication_method', 'oauth',
    'claims', jsonb_build_object('client_id', test_client_id::text, 'sub', test_user_id::text)
  ));
  if result_without_consent #>> '{claims,aud}' is distinct from invalid_audience then
    raise exception 'Gemini token without active consent must fail closed';
  end if;

  insert into auth.oauth_consents (id, user_id, client_id, scopes)
  values (test_consent_id, test_user_id, test_client_id, 'openid');

  result_with_consent := public.friday_mcp_access_token_hook(jsonb_build_object(
    'authentication_method', 'oauth',
    'claims', jsonb_build_object('client_id', test_client_id::text, 'sub', test_user_id::text)
  ));
  if result_with_consent #>> '{claims,aud}' is distinct from gemini_audience then
    raise exception 'Gemini token with active matching consent must map to Gemini audience';
  end if;

  update auth.oauth_consents set revoked_at = now() where id = test_consent_id;

  result_after_revoke := public.friday_mcp_access_token_hook(jsonb_build_object(
    'authentication_method', 'oauth',
    'claims', jsonb_build_object('client_id', test_client_id::text, 'sub', test_user_id::text)
  ));
  if result_after_revoke #>> '{claims,aud}' is distinct from invalid_audience then
    raise exception 'Gemini token with revoked consent must fail closed';
  end if;

  delete from auth.oauth_consents where id = test_consent_id;
  delete from auth.oauth_clients where id = test_client_id;
end;
$$;
