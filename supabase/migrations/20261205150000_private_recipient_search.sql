-- Recipient discovery returns only public wallet identifiers and display data.
-- Private email/phone hashes are never selectable by authenticated clients.

revoke all privileges on table public.user_directory from anon, authenticated;

create or replace function public.search_wallet_recipients(p_query text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_query text := pg_catalog.btrim(coalesce(p_query, ''));
  v_lower_query text;
  v_digits text;
  v_email_hash text := '';
  v_phone_hash text := '';
  v_results jsonb;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if pg_catalog.length(v_query) not between 3 and 100 then
    raise exception using errcode = '22023', message = 'Search query must contain 3 to 100 characters';
  end if;

  v_lower_query := pg_catalog.lower(v_query);
  v_digits := pg_catalog.regexp_replace(v_query, '[^0-9]', '', 'g');
  if pg_catalog.strpos(v_query, '@') > 1 then
    v_email_hash := pg_catalog.encode(
      extensions.digest(pg_catalog.convert_to(v_lower_query, 'UTF8'), 'sha256'),
      'hex'
    );
  end if;
  if pg_catalog.length(v_digits) between 7 and 15 then
    v_phone_hash := pg_catalog.encode(
      extensions.digest(pg_catalog.convert_to(v_digits, 'UTF8'), 'sha256'),
      'hex'
    );
  end if;

  select coalesce(
    pg_catalog.jsonb_agg(
      pg_catalog.jsonb_build_object(
        'userId', matches.user_id,
        'oneId', matches.one_id,
        'displayName', matches.display_name,
        'emailLower', '',
        'phoneNumber', '',
        'phoneNormalized', '',
        'photoUrl', matches.photo_url,
        'accountStatus', matches.account_status,
        'isActive', matches.active,
        'referralCode', matches.referral_code,
        'isVerified', matches.verified
      )
      order by matches.exact_match desc, matches.display_name
    ),
    '[]'::jsonb
  )
    into v_results
    from (
      select d.user_id, d.one_id, d.display_name, d.photo_url, d.account_status,
             d.active, d.referral_code, d.verified,
             (pg_catalog.upper(d.one_id) = pg_catalog.upper(v_query)
               or (v_email_hash <> '' and d.email_hash = v_email_hash)
               or (v_phone_hash <> '' and d.phone_hash = v_phone_hash)) as exact_match
        from public.user_directory d
       where d.active
         and d.account_status = 'ACTIVE'
         and d.user_id <> v_uid
         and (
           pg_catalog.upper(d.one_id) = pg_catalog.upper(v_query)
           or (v_email_hash <> '' and d.email_hash = v_email_hash)
           or (v_phone_hash <> '' and d.phone_hash = v_phone_hash)
           or pg_catalog.strpos(pg_catalog.lower(d.display_name), v_lower_query) > 0
         )
       order by (
         pg_catalog.upper(d.one_id) = pg_catalog.upper(v_query)
         or (v_email_hash <> '' and d.email_hash = v_email_hash)
         or (v_phone_hash <> '' and d.phone_hash = v_phone_hash)
       ) desc, d.display_name
       limit 20
    ) as matches;

  return pg_catalog.jsonb_build_object('results', v_results);
end;
$$;

revoke all on function public.search_wallet_recipients(text) from public, anon;
grant execute on function public.search_wallet_recipients(text) to authenticated;
