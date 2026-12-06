-- Resolve existing counterparty IDs without granting direct access to
-- user_directory or exposing its private contact hashes.

create or replace function public.search_wallet_recipients_by_ids(p_user_ids uuid[])
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_results jsonb;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_user_ids is null or pg_catalog.cardinality(p_user_ids) not between 1 and 50 then
    raise exception using errcode = '22023', message = 'Provide between 1 and 50 recipient IDs';
  end if;

  select coalesce(
    pg_catalog.jsonb_agg(
      pg_catalog.jsonb_build_object(
        'userId', d.user_id,
        'oneId', d.one_id,
        'displayName', d.display_name,
        'emailLower', '',
        'phoneNumber', '',
        'phoneNormalized', '',
        'photoUrl', d.photo_url,
        'accountStatus', d.account_status,
        'isActive', d.active,
        'referralCode', d.referral_code,
        'isVerified', d.verified
      )
      order by requested.ordinal
    ),
    '[]'::jsonb
  )
    into v_results
    from (
      select distinct on (requested.user_id)
             requested.user_id, requested.ordinal
        from unnest(p_user_ids) with ordinality as requested(user_id, ordinal)
       order by requested.user_id, requested.ordinal
    ) as requested
    join public.user_directory d on d.user_id = requested.user_id
   where d.user_id <> v_uid
     and d.active
     and d.account_status = 'ACTIVE';

  return pg_catalog.jsonb_build_object('results', v_results);
end;
$$;

revoke all on function public.search_wallet_recipients_by_ids(uuid[]) from public, anon;
grant execute on function public.search_wallet_recipients_by_ids(uuid[]) to authenticated;
