-- Authenticated read helpers for configuration that is not client-readable
-- through the underlying app_config or profiles tables.

create or replace function public.read_wallet_referral_config()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_config jsonb;
begin
  if (select auth.uid()) is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;

  select config_data into v_config
    from public.app_config
   where config_key = 'referral_config';
  v_config := coalesce(v_config, '{}'::jsonb);

  return pg_catalog.jsonb_build_object(
    'pointsPerReferral', coalesce(nullif(v_config ->> 'pointsPerReferral', '')::integer, 500),
    'refereeWelcomePoints', coalesce(nullif(v_config ->> 'refereeWelcomePoints', '')::integer, 100),
    'pointsPerUsd', coalesce(nullif(v_config ->> 'pointsPerUsd', '')::integer, 100),
    'minConvertPoints', coalesce(nullif(v_config ->> 'minConvertPoints', '')::integer, 100),
    'maxConvertPoints', coalesce(nullif(v_config ->> 'maxConvertPoints', '')::integer, 100000),
    'isEnabled', coalesce((v_config ->> 'enabled')::boolean, true)
  );
end;
$$;

create or replace function public.wallet_pin_is_configured()
returns boolean
language sql
stable
security definer
set search_path = ''
set row_security = off
as $$
  select exists (
    select 1
      from public.profiles
     where id = (select auth.uid())
       and pin_hash <> ''
       and pin_salt <> ''
  );
$$;

revoke all on function public.read_wallet_referral_config() from public, anon;
revoke all on function public.wallet_pin_is_configured() from public, anon;
grant execute on function public.read_wallet_referral_config() to authenticated;
grant execute on function public.wallet_pin_is_configured() to authenticated;
