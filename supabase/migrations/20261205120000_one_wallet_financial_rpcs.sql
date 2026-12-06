-- Authenticated RPCs for wallet writes. All identities come from auth.uid();
-- administrator actions use the verified role recorded in public.profiles.

create extension if not exists pgcrypto with schema extensions;

-- Clients may read through the existing RLS policies, but all table writes are
-- reserved for these RPCs or the service role. PIN material is never selectable.
revoke all privileges on table
  public.profiles,
  public.user_directory,
  public.fiat_wallets,
  public.crypto_assets,
  public.deposits,
  public.deposit_tx_locks,
  public.withdrawals,
  public.transfers,
  public.wallet_transactions,
  public.transactions_log,
  public.ledger_entries,
  public.notifications,
  public.security_logs,
  public.kyc_submissions,
  public.referral_wallets,
  public.referrals,
  public.referral_transactions,
  public.virtual_card_requests,
  public.tranzak_payments,
  public.tranzak_webhook_events,
  public.app_config
from anon, authenticated;

grant select (id, legacy_firebase_uid, email, display_name, first_name, last_name,
  phone_number, photo_url, one_id, role, account_status, active, email_verified,
  kyc_status, pin_failed_attempts, pin_locked_until, two_factor_enabled,
  biometric_enabled, single_tx_limit_usd, daily_limit_usd, referral_code,
  referred_by, created_at, last_login_at, updated_at)
on public.profiles to authenticated;

grant select on
  public.fiat_wallets,
  public.crypto_assets,
  public.deposits,
  public.deposit_tx_locks,
  public.withdrawals,
  public.transfers,
  public.wallet_transactions,
  public.transactions_log,
  public.ledger_entries,
  public.notifications,
  public.security_logs,
  public.kyc_submissions,
  public.referral_wallets,
  public.referrals,
  public.referral_transactions,
  public.virtual_card_requests,
  public.tranzak_payments,
  public.app_config
to authenticated;

create or replace function public.is_wallet_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
set row_security = off
as $$
  select exists (
    select 1
      from public.profiles p
      join auth.users u on u.id = p.id
     where p.id = (select auth.uid())
       and p.role = 'admin'
       and p.active
       and u.email_confirmed_at is not null
  );
$$;

revoke all on function public.is_wallet_admin() from public, anon;
grant execute on function public.is_wallet_admin() to authenticated, service_role;

create or replace function public._ensure_wallet_rows(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_profile public.profiles%rowtype;
  v_digest text;
begin
  select * into v_profile
    from public.profiles
   where id = p_user_id
   for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;

  v_digest := pg_catalog.upper(pg_catalog.substr(
    pg_catalog.encode(extensions.digest(
      pg_catalog.convert_to(p_user_id::text, 'UTF8'), 'sha256'
    ), 'hex'), 1, 8
  ));
  update public.profiles
     set one_id = coalesce(nullif(one_id, ''), 'ONE-' || v_digest),
         referral_code = coalesce(nullif(referral_code, ''), 'ONE' || pg_catalog.substr(v_digest, 1, 6)),
         updated_at = pg_catalog.now()
   where id = p_user_id
  returning * into v_profile;

  insert into public.user_directory (
    user_id, one_id, display_name, email_hash, photo_url, account_status,
    active, referral_code, verified, updated_at
  ) values (
    p_user_id, v_profile.one_id, v_profile.display_name,
    case when v_profile.email = '' then '' else pg_catalog.encode(
      extensions.digest(pg_catalog.convert_to(pg_catalog.lower(v_profile.email), 'UTF8'), 'sha256'),
      'hex'
    ) end,
    v_profile.photo_url, v_profile.account_status, v_profile.active,
    v_profile.referral_code, v_profile.kyc_status = 'VERIFIED', pg_catalog.now()
  )
  on conflict (user_id) do update set
    one_id = excluded.one_id,
    display_name = excluded.display_name,
    email_hash = excluded.email_hash,
    photo_url = excluded.photo_url,
    account_status = excluded.account_status,
    active = excluded.active,
    referral_code = excluded.referral_code,
    verified = excluded.verified,
    updated_at = excluded.updated_at;

  insert into public.fiat_wallets (user_id, currency)
  values (p_user_id, 'HTG'), (p_user_id, 'USD')
  on conflict (user_id, currency) do nothing;
  insert into public.referral_wallets (user_id)
  values (p_user_id)
  on conflict (user_id) do nothing;
end;
$$;

revoke all on function public._ensure_wallet_rows(uuid) from public, anon, authenticated;

create or replace function public.ensure_wallet_account()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  perform public._ensure_wallet_rows(v_uid);
  return pg_catalog.jsonb_build_object('ok', true);
end;
$$;

-- Verify the app's PBKDF2-HMAC-SHA256 PIN format and persist lockout state.
-- Returns false (rather than raising) so failed attempts commit with the RPC.
create or replace function public._wallet_verify_pin(p_pin text)
returns boolean
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_hash text;
  v_salt text;
  v_failures integer;
  v_locked_until timestamptz;
  v_key bytea;
  v_u bytea;
  v_t bytea;
  v_stored bytea;
  v_diff integer := 0;
  v_i integer;
  v_j integer;
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null then return false; end if;
  select pin_hash, pin_salt, pin_failed_attempts, pin_locked_until
    into v_hash, v_salt, v_failures, v_locked_until
    from public.profiles
   where id = v_uid
   for update;
  if not found or v_locked_until > v_now then return false; end if;

  if p_pin ~ '^[0-9]{4,6}$'
     and v_hash ~ '^[A-Za-z0-9+/]{43}=$'
     and v_salt ~ '^[A-Za-z0-9+/]{22}==$' then
    v_key := pg_catalog.convert_to(p_pin, 'UTF8');
    v_u := extensions.hmac(
      pg_catalog.decode(v_salt, 'base64') || pg_catalog.decode('00000001', 'hex'),
      v_key, 'sha256'
    );
    v_t := v_u;
    for v_i in 2..10000 loop
      v_u := extensions.hmac(v_u, v_key, 'sha256');
      for v_j in 0..31 loop
        v_t := pg_catalog.set_byte(v_t, v_j, pg_catalog.get_byte(v_t, v_j) # pg_catalog.get_byte(v_u, v_j));
      end loop;
    end loop;
    v_stored := pg_catalog.decode(v_hash, 'base64');
    if pg_catalog.octet_length(v_stored) = 32 then
      for v_i in 0..31 loop
        v_diff := v_diff | (pg_catalog.get_byte(v_t, v_i) # pg_catalog.get_byte(v_stored, v_i));
      end loop;
      if v_diff = 0 then
        update public.profiles
           set pin_failed_attempts = 0, pin_locked_until = null, updated_at = v_now
         where id = v_uid;
        return true;
      end if;
    end if;
  end if;

  if coalesce(v_failures, 0) + 1 >= 3 then
    update public.profiles
       set pin_failed_attempts = 0,
           pin_locked_until = v_now + interval '5 minutes',
           updated_at = v_now
     where id = v_uid;
  else
    update public.profiles
       set pin_failed_attempts = coalesce(v_failures, 0) + 1,
           pin_locked_until = null,
           updated_at = v_now
     where id = v_uid;
  end if;
  return false;
end;
$$;

revoke all on function public._wallet_verify_pin(text) from public, anon, authenticated;

create or replace function public.update_wallet_profile(
  p_display_name text,
  p_phone_number text,
  p_photo_url text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_name text := pg_catalog.btrim(coalesce(p_display_name, ''));
  v_phone text := pg_catalog.btrim(coalesce(p_phone_number, ''));
  v_photo text := coalesce(p_photo_url, '');
  v_digits text;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if pg_catalog.length(v_name) not between 2 and 100
     or pg_catalog.length(v_phone) > 32
     or pg_catalog.length(v_photo) > 2048 then
    raise exception using errcode = '22023', message = 'Invalid profile values';
  end if;
  v_digits := pg_catalog.regexp_replace(v_phone, '[^0-9]', '', 'g');
  if v_phone <> '' and pg_catalog.length(v_digits) not between 7 and 15 then
    raise exception using errcode = '22023', message = 'Invalid phone number';
  end if;

  update public.profiles
     set display_name = v_name,
         first_name = pg_catalog.split_part(v_name, ' ', 1),
         last_name = case when pg_catalog.strpos(v_name, ' ') > 0
           then pg_catalog.btrim(pg_catalog.substr(v_name, pg_catalog.strpos(v_name, ' ') + 1))
           else '' end,
         phone_number = v_phone,
         photo_url = v_photo,
         updated_at = pg_catalog.now()
   where id = v_uid;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;
  perform public._ensure_wallet_rows(v_uid);
  update public.user_directory
     set display_name = v_name,
         phone_hash = case when v_digits = '' then '' else pg_catalog.encode(
           extensions.digest(pg_catalog.convert_to(v_digits, 'UTF8'), 'sha256'), 'hex'
         ) end,
         photo_url = v_photo,
         updated_at = pg_catalog.now()
   where user_id = v_uid;
  return pg_catalog.jsonb_build_object('ok', true);
end;
$$;

create or replace function public.set_wallet_pin(p_pin_hash text, p_pin_salt text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_pin_hash is null or p_pin_salt is null
     or p_pin_hash !~ '^[A-Za-z0-9+/]{43}=$'
     or p_pin_salt !~ '^[A-Za-z0-9+/]{22}==$' then
    raise exception using errcode = '22023', message = 'Invalid PIN hash or salt';
  end if;
  update public.profiles
     set pin_hash = p_pin_hash, pin_salt = p_pin_salt,
         pin_failed_attempts = 0, pin_locked_until = null, updated_at = pg_catalog.now()
   where id = v_uid;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;
  insert into public.security_logs (id, user_id, event_type, description)
  values ('pin_' || pg_catalog.gen_random_uuid()::text, v_uid, 'PIN_UPDATED',
          'Transaction PIN configured or changed');
  return pg_catalog.jsonb_build_object('ok', true);
end;
$$;

create or replace function public.update_wallet_security_preference(p_field text, p_value boolean)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_field = 'twoFactorEnabled' then
    update public.profiles set two_factor_enabled = p_value, updated_at = pg_catalog.now()
     where id = v_uid;
  elsif p_field = 'biometricEnabled' then
    update public.profiles set biometric_enabled = p_value, updated_at = pg_catalog.now()
     where id = v_uid;
  else
    raise exception using errcode = '22023', message = 'Unsupported security preference';
  end if;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;
  insert into public.security_logs (id, user_id, event_type, description)
  values ('sec_' || pg_catalog.gen_random_uuid()::text, v_uid, 'SECURITY_PREF_CHANGED',
          p_field || ' updated');
  return pg_catalog.jsonb_build_object('ok', true);
end;
$$;

create or replace function public.update_wallet_transaction_limits(
  p_single_limit_usd numeric,
  p_daily_limit_usd numeric
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_profile public.profiles%rowtype;
  v_single_cap numeric(18,2);
  v_daily_cap numeric(18,2);
  v_single numeric(18,2) := pg_catalog.round(p_single_limit_usd, 2);
  v_daily numeric(18,2) := pg_catalog.round(p_daily_limit_usd, 2);
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  select * into v_profile from public.profiles where id = v_uid for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;
  v_single_cap := case when v_profile.kyc_status = 'VERIFIED' then 2000 else 500 end;
  v_daily_cap := case when v_profile.kyc_status = 'VERIFIED' then 10000 else 2000 end;
  if p_single_limit_usd is null or p_daily_limit_usd is null
     or v_single < 10 or v_daily < v_single
     or v_single > v_single_cap or v_daily > v_daily_cap then
    raise exception using errcode = '22023', message = 'Transaction limits exceed the account tier';
  end if;
  update public.profiles
     set single_tx_limit_usd = v_single, daily_limit_usd = v_daily, updated_at = pg_catalog.now()
   where id = v_uid;
  insert into public.security_logs (id, user_id, event_type, description)
  values ('limits_' || pg_catalog.gen_random_uuid()::text, v_uid, 'LIMITS_UPDATED',
    'Transaction limits updated');
  return pg_catalog.jsonb_build_object('ok', true, 'single_limit_usd', v_single, 'daily_limit_usd', v_daily);
end;
$$;

-- Submits a manual MonCash/NatCash deposit; the transaction number is locked
-- per payment rail so duplicate client retries cannot create another request.
create or replace function public.submit_wallet_deposit(
  p_method text,
  p_currency text,
  p_amount numeric,
  p_transaction_number text,
  p_proof_image_data text,
  p_note text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_profile public.profiles%rowtype;
  v_method text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_method, '')));
  v_currency text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_currency, '')));
  v_tx text := pg_catalog.btrim(coalesce(p_transaction_number, ''));
  v_normalized text;
  v_lock_key text;
  v_id text := pg_catalog.gen_random_uuid()::text;
  v_ref text := 'DEP-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', ''));
  v_fee numeric(20,2);
  v_net numeric(20,2);
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if v_method not in ('MONCASH', 'NATCASH') or v_currency not in ('HTG', 'USD')
     or p_amount is null or p_amount <= 0 or p_amount > 500000
     or p_amount <> pg_catalog.round(p_amount, 2)
     or (v_method = 'NATCASH' and v_currency = 'HTG' and p_amount < 20)
     or pg_catalog.length(pg_catalog.btrim(coalesce(p_proof_image_data, ''))) not between 20 and 250000
     or pg_catalog.length(coalesce(p_note, '')) > 500 then
    raise exception using errcode = '22023', message = 'Invalid deposit request';
  end if;
  v_normalized := pg_catalog.regexp_replace(pg_catalog.upper(v_tx), '[[:space:]-]+', '', 'g');
  if v_normalized !~ '^[A-Z0-9_]{4,64}$' then
    raise exception using errcode = '22023', message = 'Invalid payment transaction number';
  end if;
  select * into v_profile from public.profiles where id = v_uid for update;
  if not found or not v_profile.active or v_profile.account_status <> 'ACTIVE' then
    raise exception using errcode = '42501', message = 'Wallet account is inactive';
  end if;
  perform public._ensure_wallet_rows(v_uid);

  v_lock_key := v_method || '_' || v_normalized;
  insert into public.deposits (
    id, user_id, reference_code, user_name, method, raw_method, currency,
    amount, fee_amount, net_amount, recipient_number, beneficiary_name,
    transaction_number, normalized_tx_key, proof_image_data, note, status,
    provider, credited, created_at, updated_at
  ) values (
    v_id, v_uid, v_ref, v_profile.display_name, v_method, v_method, v_currency,
    p_amount, pg_catalog.round(p_amount * 0.015, 2),
    p_amount - pg_catalog.round(p_amount * 0.015, 2), '', 'ONE WALLET',
    v_tx, v_lock_key, pg_catalog.btrim(p_proof_image_data),
    pg_catalog.left(pg_catalog.btrim(coalesce(p_note, '')), 500),
    'PENDING_VERIFICATION', 'MANUAL', false, v_now, v_now
  );
  v_fee := pg_catalog.round(p_amount * 0.015, 2);
  v_net := p_amount - v_fee;
  insert into public.deposit_tx_locks (normalized_tx_key, deposit_id)
  values (v_lock_key, v_id);

  insert into public.wallet_transactions (
    id, user_id, type, title, subtitle, amount_crypto, amount_usd, status,
    tx_hash, network, fee_usd, positive, currency, native_amount,
    reference_code, user_name, payment_method, created_at
  ) values (
    'dep_' || v_id, v_uid, 'DEPOSIT', 'Dépôt ' || v_method,
    'Tx ' || v_tx || ' • En attente de validation',
    '+' || pg_catalog.to_char(v_net, 'FM999999999999990.00') || ' ' || v_currency,
    case when v_currency = 'USD' then v_net else 0 end,
    'PENDING', v_ref, v_method, v_fee, true, v_currency, v_net,
    v_ref, v_profile.display_name, v_method, v_now
  );
  insert into public.transactions_log (
    id, user_id, transaction_type, amount, currency, status, reference_code,
    payment_method, details, created_at
  ) values (
    'tlog_dep_req_' || v_id, v_uid, 'DEPOSIT', v_net, v_currency,
    'PENDING_VERIFICATION', v_ref, v_method,
    pg_catalog.jsonb_build_object('deposit_id', v_id, 'fee_amount', v_fee), v_now
  );
  insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
  values ('notif_dep_' || v_id, v_uid, 'Dépôt ' || v_method || ' enregistré',
          'Référence ' || v_ref || ' en cours de vérification manuelle.',
          'DEPOSIT', false, v_now, v_now);
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_dep_' || v_id, v_uid, 'DEPOSIT_SUBMITTED',
          'Manual deposit ' || v_ref || ' submitted', v_now);
  return pg_catalog.jsonb_build_object(
    'ok', true, 'deposit_id', v_id, 'reference_code', v_ref,
    'amount', p_amount, 'fee_amount', v_fee, 'net_amount', v_net,
    'status', 'PENDING_VERIFICATION'
  );
end;
$$;

create or replace function public.admin_resolve_wallet_deposit(
  p_deposit_id text,
  p_approve boolean,
  p_admin_note text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_dep public.deposits%rowtype;
  v_balance numeric(20,2);
  v_note text := pg_catalog.left(pg_catalog.btrim(coalesce(p_admin_note, '')), 500);
  v_now timestamptz := pg_catalog.now();
  v_status text;
begin
  if (select auth.uid()) is null or p_approve is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;
  select * into v_dep from public.deposits where id = p_deposit_id for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Deposit not found';
  end if;
  if v_dep.status not in ('PENDING', 'PENDING_VERIFICATION') or v_dep.credited then
    raise exception using errcode = '55000', message = 'Deposit already resolved';
  end if;
  perform public._ensure_wallet_rows(v_dep.user_id);

  if p_approve then
    update public.fiat_wallets
       set available_balance = available_balance + v_dep.net_amount,
           last_credit_tx_id = v_dep.id, updated_at = v_now
     where user_id = v_dep.user_id and currency = v_dep.currency
    returning available_balance into v_balance;
    v_status := 'APPROVED';
    update public.deposits
       set status = v_status, credited = true, admin_note = v_note, updated_at = v_now
     where id = v_dep.id;
    insert into public.ledger_entries (id, user_id, currency, amount, entry_type, reference_code, details, created_at)
    values ('ledger_dep_' || v_dep.id, v_dep.user_id, v_dep.currency, v_dep.net_amount,
      'DEPOSIT_CREDIT', v_dep.reference_code,
      pg_catalog.jsonb_build_object('fee_amount', v_dep.fee_amount, 'method', v_dep.method), v_now);
    insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
    values ('tlog_dep_ok_' || v_dep.id, v_dep.user_id, 'DEPOSIT', v_dep.net_amount, v_dep.currency,
      'APPROVED', v_dep.reference_code, v_dep.method,
      pg_catalog.jsonb_build_object('deposit_id', v_dep.id, 'fee_amount', v_dep.fee_amount), v_now);
    insert into public.wallet_transactions (
      id, user_id, type, title, subtitle, amount_crypto, amount_usd, status, tx_hash,
      network, fee_usd, positive, currency, native_amount, reference_code, user_name, payment_method, created_at
    ) values (
      'dep_' || v_dep.id, v_dep.user_id, 'DEPOSIT', 'Dépôt ' || v_dep.method,
      'Réf. ' || v_dep.reference_code || ' • Approuvé',
      '+' || pg_catalog.to_char(v_dep.net_amount, 'FM999999999999990.00') || ' ' || v_dep.currency,
      case when v_dep.currency = 'USD' then v_dep.net_amount else 0 end,
      'COMPLETED', v_dep.reference_code, v_dep.method, v_dep.fee_amount,
      true, v_dep.currency, v_dep.net_amount, v_dep.reference_code, v_dep.user_name, v_dep.method, v_now
    )
    on conflict (id) do update set status = excluded.status, subtitle = excluded.subtitle;
    insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
    values ('notif_dep_ok_' || v_dep.id, v_dep.user_id, 'Dépôt approuvé',
      '+' || pg_catalog.to_char(v_dep.net_amount, 'FM999999999999990.00') || ' ' || v_dep.currency || ' crédités.',
      'DEPOSIT', false, v_now, v_now);
  else
    v_status := 'REJECTED';
    update public.deposits set status = v_status, admin_note = v_note, updated_at = v_now where id = v_dep.id;
    insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
    values ('tlog_dep_no_' || v_dep.id, v_dep.user_id, 'DEPOSIT', v_dep.amount, v_dep.currency,
      'REJECTED', v_dep.reference_code, v_dep.method,
      pg_catalog.jsonb_build_object('deposit_id', v_dep.id, 'admin_note', v_note), v_now);
    update public.wallet_transactions
       set status = 'REJECTED', subtitle = 'Réf. ' || v_dep.reference_code || ' • Refusé',
           positive = false
     where id = 'dep_' || v_dep.id;
    insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
    values ('notif_dep_no_' || v_dep.id, v_dep.user_id, 'Dépôt refusé',
      coalesce(nullif(v_note, ''), 'Preuve non conforme'), 'DEPOSIT', false, v_now, v_now);
  end if;
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_dep_res_' || v_dep.id, v_dep.user_id,
    case when p_approve then 'DEPOSIT_APPROVED' else 'DEPOSIT_REJECTED' end,
    'Deposit ' || v_dep.reference_code || ' resolved by administrator', v_now);
  return pg_catalog.jsonb_build_object('ok', true, 'status', v_status, 'balance', v_balance);
end;
$$;

-- PIN is verified and the balance is reserved in this same transaction.
create or replace function public.request_wallet_withdrawal(
  p_method text,
  p_currency text,
  p_amount numeric,
  p_destination_account text,
  p_idempotency_key text,
  p_pin text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_profile public.profiles%rowtype;
  v_existing public.withdrawals%rowtype;
  v_method text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_method, '')));
  v_currency text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_currency, '')));
  v_destination text := pg_catalog.btrim(coalesce(p_destination_account, ''));
  v_digits text;
  v_fee numeric(20,2);
  v_net numeric(20,2);
  v_avail numeric(20,2);
  v_locked numeric(20,2);
  v_used_today numeric(20,2);
  v_id text := pg_catalog.gen_random_uuid()::text;
  v_ref text := 'WDR-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', ''));
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_idempotency_key is null or pg_catalog.length(p_idempotency_key) not between 16 and 128 then
    raise exception using errcode = '22023', message = 'Invalid idempotency key';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('withdrawal:' || p_idempotency_key, 0));
  select * into v_existing from public.withdrawals
   where idempotency_key = p_idempotency_key;
  if found then
    if v_existing.user_id <> v_uid then
      raise exception using errcode = '23505', message = 'Idempotency key already used';
    end if;
    if v_existing.method <> v_method or v_existing.currency <> v_currency
       or v_existing.amount is distinct from p_amount
       or v_existing.destination_account <> v_destination then
      raise exception using errcode = '22023', message = 'Idempotency key reused with different withdrawal details';
    end if;
    return pg_catalog.jsonb_build_object('ok', true, 'already_processed', true, 'withdrawal', pg_catalog.to_jsonb(v_existing));
  end if;
  if v_method not in ('MONCASH', 'NATCASH') or v_currency not in ('HTG', 'USD')
     or p_amount is null or p_amount <= 0 or p_amount > 500000
     or p_amount <> pg_catalog.round(p_amount, 2)
     or (v_method = 'NATCASH' and v_currency = 'HTG' and p_amount < 20)
     or pg_catalog.length(v_destination) > 100 then
    raise exception using errcode = '22023', message = 'Invalid withdrawal request';
  end if;
  v_digits := pg_catalog.regexp_replace(v_destination, '[^0-9]', '', 'g');
  if pg_catalog.length(v_digits) < 8 then
    raise exception using errcode = '22023', message = 'Invalid withdrawal destination';
  end if;
  select * into v_profile from public.profiles where id = v_uid for update;
  if not found or not v_profile.active or v_profile.account_status <> 'ACTIVE' then
    raise exception using errcode = '42501', message = 'Wallet account is inactive';
  end if;
  if not public._wallet_verify_pin(p_pin) then
    return pg_catalog.jsonb_build_object('ok', false, 'error', 'PIN_INVALID_OR_LOCKED');
  end if;
  perform public._ensure_wallet_rows(v_uid);

  -- No trusted FX-rate source exists in this schema; enforcing configured USD
  -- caps against nominal amounts is intentionally conservative for HTG.
  if p_amount > v_profile.single_tx_limit_usd then
    raise exception using errcode = '22023', message = 'Single-transaction limit exceeded';
  end if;
  select coalesce(sum(amount), 0) into v_used_today
    from public.withdrawals
   where user_id = v_uid
     and created_at >= pg_catalog.date_trunc('day', v_now)
     and status not in ('REJECTED', 'FAILED', 'CANCELLED');
  if v_used_today + p_amount > v_profile.daily_limit_usd then
    raise exception using errcode = '22023', message = 'Daily withdrawal limit exceeded';
  end if;
  select available_balance, locked_balance into v_avail, v_locked
    from public.fiat_wallets where user_id = v_uid and currency = v_currency for update;
  if not found or v_avail < p_amount then
    raise exception using errcode = '22023', message = 'Insufficient wallet balance';
  end if;
  v_fee := pg_catalog.round(p_amount * 0.02, 2);
  v_net := p_amount - v_fee;
  update public.fiat_wallets
     set available_balance = available_balance - p_amount,
         locked_balance = locked_balance + p_amount,
         updated_at = v_now
   where user_id = v_uid and currency = v_currency;
  insert into public.withdrawals (
    id, user_id, reference_code, user_name, method, raw_method, currency,
    amount, fee_amount, net_payout, destination_account, status, pin_verified,
    provider, idempotency_key, created_at, updated_at
  ) values (
    v_id, v_uid, v_ref, v_profile.display_name, v_method, v_method, v_currency,
    p_amount, v_fee, v_net, v_destination, 'PENDING', true, 'MANUAL',
    p_idempotency_key, v_now, v_now
  );
  insert into public.wallet_transactions (
    id, user_id, type, title, subtitle, amount_crypto, amount_usd, status, tx_hash,
    network, fee_usd, positive, currency, native_amount, reference_code, user_name, payment_method, created_at
  ) values (
    'wdr_' || v_id, v_uid, 'WITHDRAWAL', 'Retrait ' || v_method,
    'Vers ' || v_destination || ' • En attente',
    '-' || pg_catalog.to_char(p_amount, 'FM999999999999990.00') || ' ' || v_currency,
    case when v_currency = 'USD' then p_amount else 0 end, 'PENDING', v_ref,
    v_method, v_fee, false, v_currency, p_amount, v_ref, v_profile.display_name, v_method, v_now
  );
  insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
  values ('tlog_wdr_req_' || v_id, v_uid, 'WITHDRAWAL', p_amount, v_currency,
    'PENDING', v_ref, v_method, pg_catalog.jsonb_build_object('fee_amount', v_fee), v_now);
  insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
  values ('notif_wdr_' || v_id, v_uid, 'Demande de retrait enregistrée',
    'Retrait ' || v_ref || ' en attente de traitement.', 'WITHDRAWAL', false, v_now, v_now);
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_wdr_' || v_id, v_uid, 'WITHDRAWAL_REQUESTED',
    'Withdrawal ' || v_ref || ' requested', v_now);
  return pg_catalog.jsonb_build_object(
    'ok', true, 'withdrawal_id', v_id, 'reference_code', v_ref,
    'amount', p_amount, 'fee_amount', v_fee, 'net_payout', v_net, 'status', 'PENDING'
  );
end;
$$;

create or replace function public.admin_resolve_wallet_withdrawal(
  p_withdrawal_id text,
  p_approve boolean,
  p_admin_note text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_w public.withdrawals%rowtype;
  v_note text := pg_catalog.left(pg_catalog.btrim(coalesce(p_admin_note, '')), 500);
  v_now timestamptz := pg_catalog.now();
  v_status text;
begin
  if (select auth.uid()) is null or p_approve is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;
  select * into v_w from public.withdrawals where id = p_withdrawal_id for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Withdrawal not found';
  end if;
  if v_w.status not in ('PENDING', 'RESERVED', 'PROCESSING') then
    raise exception using errcode = '55000', message = 'Withdrawal already resolved';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(
    'wallet:' || v_w.user_id::text || ':' || v_w.currency, 0
  ));
  perform 1 from public.fiat_wallets
   where user_id = v_w.user_id and currency = v_w.currency for update;
  if not found then
    raise exception using errcode = '55000', message = 'Withdrawal wallet not found';
  end if;
  if p_approve then
    update public.fiat_wallets
       set locked_balance = locked_balance - v_w.amount, updated_at = v_now
     where user_id = v_w.user_id and currency = v_w.currency
       and locked_balance >= v_w.amount;
    if not found then
      raise exception using errcode = '55000', message = 'Insufficient locked withdrawal balance';
    end if;
    v_status := 'COMPLETED';
    update public.withdrawals set status = v_status, admin_note = v_note, updated_at = v_now where id = v_w.id;
    insert into public.ledger_entries (id, user_id, currency, amount, entry_type, reference_code, details, created_at)
    values ('ledger_wdr_' || v_w.id, v_w.user_id, v_w.currency, v_w.amount, 'WITHDRAWAL_PAYOUT',
      v_w.reference_code, pg_catalog.jsonb_build_object('fee_amount', v_w.fee_amount, 'destination', v_w.destination_account), v_now);
    insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
    values ('tlog_wdr_ok_' || v_w.id, v_w.user_id, 'WITHDRAWAL', v_w.amount, v_w.currency,
      'COMPLETED', v_w.reference_code, v_w.method,
      pg_catalog.jsonb_build_object('fee_amount', v_w.fee_amount, 'admin_note', v_note), v_now);
    update public.wallet_transactions
       set status = 'COMPLETED', subtitle = 'Vers ' || v_w.destination_account || ' • Envoyé'
     where id = 'wdr_' || v_w.id;
    insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
    values ('notif_wdr_ok_' || v_w.id, v_w.user_id, 'Retrait envoyé',
      'Votre retrait ' || v_w.reference_code || ' a été exécuté.',
      'WITHDRAWAL', false, v_now, v_now);
  else
    update public.fiat_wallets
       set available_balance = available_balance + v_w.amount,
           locked_balance = locked_balance - v_w.amount, updated_at = v_now
     where user_id = v_w.user_id and currency = v_w.currency
       and locked_balance >= v_w.amount;
    if not found then
      raise exception using errcode = '55000', message = 'Insufficient locked withdrawal balance';
    end if;
    v_status := 'REJECTED';
    update public.withdrawals set status = v_status, admin_note = v_note, updated_at = v_now where id = v_w.id;
    insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
    values ('tlog_wdr_no_' || v_w.id, v_w.user_id, 'WITHDRAWAL', v_w.amount, v_w.currency,
      'REJECTED', v_w.reference_code, v_w.method,
      pg_catalog.jsonb_build_object('admin_note', v_note), v_now);
    update public.wallet_transactions
       set status = 'REJECTED', subtitle = 'Refusé • Fonds recrédités', positive = false
     where id = 'wdr_' || v_w.id;
    insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
    values ('notif_wdr_no_' || v_w.id, v_w.user_id, 'Retrait refusé',
      coalesce(nullif(v_note, ''), 'Les fonds ont été recrédités sur votre solde.'),
      'WITHDRAWAL', false, v_now, v_now);
  end if;
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_wdr_res_' || v_w.id, v_w.user_id,
    case when p_approve then 'WITHDRAWAL_COMPLETED' else 'WITHDRAWAL_REJECTED' end,
    'Withdrawal ' || v_w.reference_code || ' resolved by administrator', v_now);
  return pg_catalog.jsonb_build_object('ok', true, 'status', v_status);
end;
$$;

-- Executes an internal transfer by recipient ONE ID. Biometrics are not
-- accepted as a client assertion: every financial transfer requires the PIN.
create or replace function public.execute_wallet_transfer(
  p_recipient_one_id text,
  p_currency text,
  p_amount numeric,
  p_note text,
  p_idempotency_key text,
  p_pin text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_sender public.profiles%rowtype;
  v_recipient public.user_directory%rowtype;
  v_existing public.transfers%rowtype;
  v_currency text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_currency, '')));
  v_note text := pg_catalog.btrim(coalesce(p_note, ''));
  v_id text := pg_catalog.gen_random_uuid()::text;
  v_ref text := 'TRF-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', ''));
  v_fee numeric(20,2);
  v_total numeric(20,2);
  v_sender_balance numeric(20,2);
  v_recipient_balance numeric(20,2);
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_idempotency_key is null or pg_catalog.length(p_idempotency_key) not between 16 and 128 then
    raise exception using errcode = '22023', message = 'Invalid idempotency key';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('transfer:' || p_idempotency_key, 0));
  select * into v_existing from public.transfers where idempotency_key = p_idempotency_key;
  if found then
    if v_existing.sender_id <> v_uid then
      raise exception using errcode = '23505', message = 'Idempotency key already used';
    end if;
    if v_existing.recipient_one_id <> pg_catalog.upper(pg_catalog.btrim(coalesce(p_recipient_one_id, '')))
       or v_existing.currency <> v_currency or v_existing.amount is distinct from p_amount
       or v_existing.note <> v_note then
      raise exception using errcode = '22023', message = 'Idempotency key reused with different transfer details';
    end if;
    return pg_catalog.jsonb_build_object('ok', true, 'already_processed', true, 'transfer', pg_catalog.to_jsonb(v_existing));
  end if;
  if v_currency not in ('HTG', 'USD') or p_amount is null or p_amount <= 0
     or p_amount > 500000 or p_amount <> pg_catalog.round(p_amount, 2)
     or pg_catalog.length(v_note) > 200 then
    raise exception using errcode = '22023', message = 'Invalid transfer request';
  end if;
  select * into v_sender from public.profiles where id = v_uid for update;
  if not found or not v_sender.active or v_sender.account_status <> 'ACTIVE' then
    raise exception using errcode = '42501', message = 'Wallet account is inactive';
  end if;
  if not public._wallet_verify_pin(p_pin) then
    return pg_catalog.jsonb_build_object('ok', false, 'error', 'PIN_INVALID_OR_LOCKED');
  end if;
  perform public._ensure_wallet_rows(v_uid);
  select * into v_recipient from public.user_directory
   where one_id = pg_catalog.upper(pg_catalog.btrim(coalesce(p_recipient_one_id, '')))
     and active and account_status = 'ACTIVE';
  if not found or v_recipient.user_id = v_uid then
    raise exception using errcode = '22023', message = 'Active recipient not found';
  end if;
  if p_amount > v_sender.single_tx_limit_usd then
    raise exception using errcode = '22023', message = 'Single-transaction limit exceeded';
  end if;

  -- Serialize transfers touching the same pair of wallets, including reverse-direction calls.
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(
    'wallet-pair:' || least(v_uid::text, v_recipient.user_id::text) || ':' ||
    greatest(v_uid::text, v_recipient.user_id::text) || ':' || v_currency, 0
  ));
  if not exists (
    select 1 from public.profiles
     where id = v_recipient.user_id and active and account_status = 'ACTIVE'
  ) then
    raise exception using errcode = '22023', message = 'Active recipient not found';
  end if;
  insert into public.fiat_wallets (user_id, currency)
  values (v_recipient.user_id, 'HTG'), (v_recipient.user_id, 'USD')
  on conflict (user_id, currency) do nothing;
  select available_balance into v_sender_balance
    from public.fiat_wallets where user_id = v_uid and currency = v_currency for update;
  select available_balance into v_recipient_balance
    from public.fiat_wallets where user_id = v_recipient.user_id and currency = v_currency for update;
  v_fee := pg_catalog.round(p_amount * 0.005, 2);
  v_total := p_amount + v_fee;
  if v_sender_balance < v_total then
    raise exception using errcode = '22023', message = 'Insufficient wallet balance';
  end if;
  update public.fiat_wallets set available_balance = available_balance - v_total, updated_at = v_now
   where user_id = v_uid and currency = v_currency;
  update public.fiat_wallets set available_balance = available_balance + p_amount,
      last_credit_tx_id = v_id, updated_at = v_now
   where user_id = v_recipient.user_id and currency = v_currency;
  insert into public.transfers (
    id, reference_code, sender_id, sender_name, sender_one_id, sender_photo_url,
    recipient_id, recipient_name, recipient_one_id, recipient_phone, recipient_photo_url,
    currency, amount, fee_amount, total_debited, note, auth_method, idempotency_key, status, created_at
  ) values (
    v_id, v_ref, v_uid, v_sender.display_name, v_sender.one_id, v_sender.photo_url,
    v_recipient.user_id, v_recipient.display_name, v_recipient.one_id, '',
    v_recipient.photo_url, v_currency, p_amount, v_fee, v_total, v_note,
    'PIN', p_idempotency_key, 'COMPLETED', v_now
  );
  insert into public.wallet_transactions (
    id, user_id, type, title, subtitle, amount_crypto, amount_usd, status, tx_hash,
    network, fee_usd, positive, currency, native_amount, reference_code, user_name, payment_method, created_at
  ) values
    ('trf_out_' || v_id, v_uid, 'TRANSFER_SENT', 'Transfert à ' || v_recipient.display_name,
     coalesce(nullif(v_note, ''), v_recipient.one_id),
     '-' || pg_catalog.to_char(v_total, 'FM999999999999990.00') || ' ' || v_currency,
     case when v_currency = 'USD' then v_total else 0 end, 'COMPLETED', v_ref,
     'ONE Transfer', v_fee, false, v_currency, v_total, v_ref, v_sender.display_name, 'ONE WALLET', v_now),
    ('trf_in_' || v_id, v_recipient.user_id, 'TRANSFER_RECEIVED', 'Reçu de ' || v_sender.display_name,
     coalesce(nullif(v_note, ''), v_sender.one_id),
     '+' || pg_catalog.to_char(p_amount, 'FM999999999999990.00') || ' ' || v_currency,
     case when v_currency = 'USD' then p_amount else 0 end, 'COMPLETED', v_ref,
     'ONE Transfer', 0, true, v_currency, p_amount, v_ref, v_recipient.display_name, 'ONE WALLET', v_now);
  insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
  values
    ('tlog_trf_out_' || v_id, v_uid, 'TRANSFER_SENT', v_total, v_currency, 'COMPLETED', v_ref, 'ONE_TRANSFER',
     pg_catalog.jsonb_build_object('fee_amount', v_fee, 'counterparty_id', v_recipient.user_id), v_now),
    ('tlog_trf_in_' || v_id, v_recipient.user_id, 'TRANSFER_RECEIVED', p_amount, v_currency, 'COMPLETED', v_ref, 'ONE_TRANSFER',
     pg_catalog.jsonb_build_object('counterparty_id', v_uid), v_now);
  insert into public.ledger_entries (id, user_id, currency, amount, entry_type, reference_code, details, created_at)
  values
    ('ledger_trf_out_' || v_id, v_uid, v_currency, v_total, 'TRANSFER_DEBIT', v_ref,
     pg_catalog.jsonb_build_object('fee_amount', v_fee, 'recipient_id', v_recipient.user_id), v_now),
    ('ledger_trf_in_' || v_id, v_recipient.user_id, v_currency, p_amount, 'TRANSFER_CREDIT', v_ref,
     pg_catalog.jsonb_build_object('sender_id', v_uid), v_now);
  insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
  values
    ('notif_trf_out_' || v_id, v_uid, 'Transfert envoyé',
     'Vous avez envoyé ' || pg_catalog.to_char(p_amount, 'FM999999999999990.00') || ' ' || v_currency || ' à ' || v_recipient.display_name,
     'TRANSFER', false, v_now, v_now),
    ('notif_trf_in_' || v_id, v_recipient.user_id, 'Fonds reçus',
     v_sender.display_name || ' vous a envoyé ' || pg_catalog.to_char(p_amount, 'FM999999999999990.00') || ' ' || v_currency,
     'TRANSFER', false, v_now, v_now);
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_trf_' || v_id, v_uid, 'TRANSFER_EXECUTED', 'Transfer ' || v_ref || ' completed', v_now);
  return pg_catalog.jsonb_build_object(
    'ok', true, 'transfer_id', v_id, 'reference_code', v_ref,
    'amount', p_amount, 'fee_amount', v_fee, 'total_debited', v_total, 'status', 'COMPLETED'
  );
end;
$$;

create or replace function public.apply_wallet_referral(p_referral_code text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_me public.profiles%rowtype;
  v_sponsor public.profiles%rowtype;
  v_code text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_referral_code, '')));
  v_cfg jsonb;
  v_id text;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if v_code !~ '^[A-Z0-9-]{5,24}$' then
    raise exception using errcode = '22023', message = 'Invalid referral code';
  end if;
  select * into v_me from public.profiles where id = v_uid for update;
  if not found or coalesce(v_me.referred_by, '') <> '' then
    raise exception using errcode = '55000', message = 'Referral already used or profile missing';
  end if;
  select * into v_sponsor from public.profiles
   where referral_code = v_code and active and account_status = 'ACTIVE';
  if not found or v_sponsor.id = v_uid then
    raise exception using errcode = '22023', message = 'Active referral owner not found';
  end if;
  perform public._ensure_wallet_rows(v_uid);
  select * into v_me from public.profiles where id = v_uid;
  select config_data into v_cfg from public.app_config where config_key = 'referral_config';
  v_cfg := coalesce(v_cfg, '{}'::jsonb);
  v_id := v_uid::text;
  update public.profiles set referred_by = v_sponsor.id::text, updated_at = pg_catalog.now() where id = v_uid;
  insert into public.referrals (
    id, referrer_id, referrer_code, referrer_name, referred_user_id,
    referred_user_name, referred_user_one_id, status, points_awarded,
    points_amount, welcome_points_amount, created_at
  ) values (
    v_id, v_sponsor.id, v_code, v_sponsor.display_name, v_uid,
    v_me.display_name, v_me.one_id, 'REGISTERED', false,
    greatest(0, least(2000, coalesce((v_cfg ->> 'pointsPerReferral')::integer, 500))),
    greatest(0, least(2000, coalesce((v_cfg ->> 'refereeWelcomePoints')::integer, 100))),
    pg_catalog.now()
  );
  return pg_catalog.jsonb_build_object('ok', true, 'referral_id', v_id);
end;
$$;

create or replace function public.award_wallet_referral(p_referral_id text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_ref public.referrals%rowtype;
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if not exists (
    select 1 from auth.users u where u.id = v_uid and u.email_confirmed_at is not null
  ) then
    raise exception using errcode = '42501', message = 'Verified email required';
  end if;
  select * into v_ref from public.referrals
   where id = p_referral_id and referred_user_id = v_uid for update;
  if not found or v_ref.status <> 'REGISTERED' or v_ref.points_awarded then
    raise exception using errcode = '55000', message = 'Referral is not awardable';
  end if;
  insert into public.referral_wallets (user_id)
  values (v_ref.referrer_id), (v_ref.referred_user_id)
  on conflict (user_id) do nothing;
  perform 1 from public.referral_wallets
   where user_id in (v_ref.referrer_id, v_ref.referred_user_id)
   order by user_id for update;
  update public.referrals
     set status = 'VALIDATED', points_awarded = true, validated_at = v_now
   where id = v_ref.id;
  update public.referral_wallets
     set points_balance = points_balance + v_ref.points_amount,
         total_points_earned = total_points_earned + v_ref.points_amount,
         updated_at = v_now
   where user_id = v_ref.referrer_id;
  update public.referral_wallets
     set points_balance = points_balance + v_ref.welcome_points_amount,
         total_points_earned = total_points_earned + v_ref.welcome_points_amount,
         updated_at = v_now
   where user_id = v_ref.referred_user_id;
  insert into public.referral_transactions (
    id, reference_code, user_id, type, referral_id, counterparty_name,
    counterparty_one_id, points_received, status, created_at
  ) values
    ('ref_sp_' || v_ref.id, 'REF-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', '')),
     v_ref.referrer_id, 'POINTS_EARNED', v_ref.id, v_ref.referred_user_name,
     v_ref.referred_user_one_id, v_ref.points_amount, 'CREDITED', v_now),
    ('ref_rf_' || v_ref.id, 'REF-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', '')),
     v_ref.referred_user_id, 'WELCOME_BONUS', v_ref.id, v_ref.referrer_name,
     v_ref.referrer_code, v_ref.welcome_points_amount, 'CREDITED', v_now);
  insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
  values ('notif_ref_' || v_ref.id, v_ref.referrer_id,
    'Referral bonus credited', v_ref.points_amount || ' points awarded.', 'REFERRAL', false, v_now, v_now);
  return pg_catalog.jsonb_build_object('ok', true, 'status', 'VALIDATED');
end;
$$;

create or replace function public.convert_wallet_referral_points(p_points integer)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_cfg jsonb;
  v_wallet public.referral_wallets%rowtype;
  v_rate integer;
  v_min integer;
  v_max integer;
  v_usd numeric(20,2);
  v_now timestamptz := pg_catalog.now();
  v_id text := pg_catalog.gen_random_uuid()::text;
  v_ref text := 'CBK-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', ''));
  v_one_id text;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_points is null or p_points <= 0 then
    raise exception using errcode = '22023', message = 'Invalid points amount';
  end if;
  perform public._ensure_wallet_rows(v_uid);
  select config_data into v_cfg from public.app_config where config_key = 'referral_config';
  v_cfg := coalesce(v_cfg, '{}'::jsonb);
  if coalesce((v_cfg ->> 'enabled')::boolean, true) is false then
    raise exception using errcode = '55000', message = 'Referral cashback is disabled';
  end if;
  v_rate := coalesce((v_cfg ->> 'pointsPerUsd')::integer, 100);
  v_min := coalesce((v_cfg ->> 'minConvertPoints')::integer, 100);
  v_max := coalesce((v_cfg ->> 'maxConvertPoints')::integer, 100000);
  if v_rate <= 0 or p_points < v_min or p_points > v_max then
    raise exception using errcode = '22023', message = 'Points conversion amount is outside configured limits';
  end if;
  select * into v_wallet from public.referral_wallets where user_id = v_uid for update;
  if not found or p_points > v_wallet.points_balance then
    raise exception using errcode = '22023', message = 'Insufficient referral points';
  end if;
  v_usd := pg_catalog.round(p_points::numeric / v_rate, 2);
  if v_usd <= 0 then
    raise exception using errcode = '22023', message = 'Cashback amount is too small';
  end if;
  select one_id into v_one_id from public.profiles where id = v_uid;
  update public.fiat_wallets
     set available_balance = available_balance + v_usd,
         last_credit_tx_id = 'refcb_' || v_id, updated_at = v_now
   where user_id = v_uid and currency = 'USD';
  update public.referral_wallets
     set points_balance = points_balance - p_points,
         total_points_converted = total_points_converted + p_points,
         total_cashback_usd = total_cashback_usd + v_usd,
         updated_at = v_now
   where user_id = v_uid;
  insert into public.referral_transactions (
    id, reference_code, user_id, type, counterparty_name, counterparty_one_id,
    points_converted, usd_credited, status, created_at
  ) values (
    'refcb_' || v_id, v_ref, v_uid, 'CASHBACK_CONVERTED',
    'Portefeuille USD', coalesce(v_one_id, ''), p_points, v_usd, 'CREDITED', v_now
  );
  insert into public.wallet_transactions (
    id, user_id, type, title, subtitle, amount_crypto, amount_usd, status, tx_hash,
    network, fee_usd, positive, currency, native_amount, reference_code, user_name, payment_method, created_at
  ) values (
    'cbk_' || v_id, v_uid, 'AFFILIATE_REWARD', 'Conversion Cashback Points',
    p_points || ' points -> $' || pg_catalog.to_char(v_usd, 'FM999999999999990.00') || ' USD',
    '+$' || pg_catalog.to_char(v_usd, 'FM999999999999990.00') || ' USD', v_usd,
    'COMPLETED', v_ref, 'ONE Cashback', 0, true, 'USD', v_usd, v_ref,
    coalesce(v_one_id, ''), 'CASHBACK', v_now
  );
  insert into public.transactions_log (id, user_id, transaction_type, amount, currency, status, reference_code, payment_method, details, created_at)
  values ('tlog_cbk_' || v_id, v_uid, 'CASHBACK', v_usd, 'USD', 'CREDITED', v_ref,
    'POINTS_CASHBACK', pg_catalog.jsonb_build_object('points_converted', p_points), v_now);
  insert into public.ledger_entries (id, user_id, currency, amount, entry_type, reference_code, details, created_at)
  values ('ledger_cbk_' || v_id, v_uid, 'USD', v_usd, 'CASHBACK_CONVERSION', v_ref,
    pg_catalog.jsonb_build_object('points_converted', p_points, 'points_per_usd', v_rate), v_now);
  return pg_catalog.jsonb_build_object('ok', true, 'points_converted', p_points, 'usd_credited', v_usd, 'reference_code', v_ref);
end;
$$;

create or replace function public.admin_reject_wallet_referral(p_referral_id text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
begin
  if (select auth.uid()) is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;
  update public.referrals
     set status = 'REJECTED'
   where id = p_referral_id and status = 'REGISTERED' and not points_awarded;
  if not found then
    raise exception using errcode = '55000', message = 'Referral cannot be rejected';
  end if;
  return pg_catalog.jsonb_build_object('ok', true, 'status', 'REJECTED');
end;
$$;

create or replace function public.admin_update_wallet_referral_config(
  p_points_per_referral integer,
  p_referee_welcome_points integer,
  p_points_per_usd integer,
  p_min_convert_points integer,
  p_max_convert_points integer,
  p_enabled boolean
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
begin
  if (select auth.uid()) is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;
  if p_points_per_referral is null or p_referee_welcome_points is null
     or p_points_per_usd is null or p_min_convert_points is null
     or p_max_convert_points is null
     or p_points_per_referral not between 0 and 2000
     or p_referee_welcome_points not between 0 and 2000
     or p_points_per_usd not between 10 and 100000
     or p_min_convert_points not between 10 and 100000
     or p_max_convert_points < p_min_convert_points
     or p_max_convert_points > 1000000
     or p_enabled is null then
    raise exception using errcode = '22023', message = 'Invalid referral configuration';
  end if;
  insert into public.app_config (config_key, config_data, updated_at)
  values ('referral_config', pg_catalog.jsonb_build_object(
    'pointsPerReferral', p_points_per_referral,
    'refereeWelcomePoints', p_referee_welcome_points,
    'pointsPerUsd', p_points_per_usd,
    'minConvertPoints', p_min_convert_points,
    'maxConvertPoints', p_max_convert_points,
    'enabled', p_enabled
  ), pg_catalog.now())
  on conflict (config_key) do update
    set config_data = excluded.config_data, updated_at = excluded.updated_at;
  return pg_catalog.jsonb_build_object('ok', true);
end;
$$;

create or replace function public.submit_wallet_kyc(
  p_full_name text,
  p_document_type text,
  p_document_number text,
  p_country text,
  p_document_photo_uri text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_id text := pg_catalog.gen_random_uuid()::text;
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('kyc:' || v_uid::text, 0));
  if pg_catalog.length(pg_catalog.btrim(coalesce(p_full_name, ''))) < 2
     or pg_catalog.length(pg_catalog.btrim(coalesce(p_document_number, ''))) < 4
     or pg_catalog.length(coalesce(p_document_type, '')) not between 2 and 40
     or pg_catalog.length(coalesce(p_country, '')) not between 2 and 80
     or pg_catalog.length(coalesce(p_document_photo_uri, '')) > 4096 then
    raise exception using errcode = '22023', message = 'Invalid KYC submission';
  end if;
  if exists (select 1 from public.kyc_submissions where user_id = v_uid and status = 'PENDING') then
    raise exception using errcode = '55000', message = 'A KYC submission is already pending';
  end if;
  insert into public.kyc_submissions (
    id, user_id, full_name, document_type, document_number, country,
    document_photo_uri, status, created_at, updated_at
  ) values (
    v_id, v_uid, pg_catalog.btrim(p_full_name), pg_catalog.btrim(p_document_type),
    pg_catalog.btrim(p_document_number), pg_catalog.btrim(p_country),
    pg_catalog.btrim(coalesce(p_document_photo_uri, '')), 'PENDING', v_now, v_now
  );
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_kyc_' || v_id, v_uid, 'KYC_SUBMITTED', 'KYC documents submitted', v_now);
  return pg_catalog.jsonb_build_object('ok', true, 'submission_id', v_id, 'status', 'PENDING');
end;
$$;

create or replace function public.admin_resolve_wallet_kyc(
  p_submission_id text,
  p_approve boolean,
  p_admin_note text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_sub public.kyc_submissions%rowtype;
  v_status text := case when p_approve then 'VERIFIED' else 'REJECTED' end;
  v_now timestamptz := pg_catalog.now();
  v_note text := pg_catalog.left(pg_catalog.btrim(coalesce(p_admin_note, '')), 500);
begin
  if (select auth.uid()) is null or p_approve is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;
  select * into v_sub from public.kyc_submissions where id = p_submission_id for update;
  if not found or v_sub.status <> 'PENDING' then
    raise exception using errcode = '55000', message = 'KYC submission not pending';
  end if;
  update public.kyc_submissions set status = v_status, admin_note = v_note, updated_at = v_now where id = v_sub.id;
  update public.profiles
     set kyc_status = v_status,
         single_tx_limit_usd = case when p_approve then 2000 else single_tx_limit_usd end,
         daily_limit_usd = case when p_approve then 10000 else daily_limit_usd end,
         updated_at = v_now
   where id = v_sub.user_id;
  update public.user_directory
     set verified = p_approve, updated_at = v_now
   where user_id = v_sub.user_id;
  insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
  values ('notif_kyc_' || v_sub.id, v_sub.user_id,
    case when p_approve then 'Identité vérifiée (KYC)' else 'Dossier KYC refusé' end,
    case when p_approve then 'Vos plafonds ONE WALLET ont été augmentés.' else coalesce(nullif(v_note, ''), 'Dossier KYC refusé') end,
    'KYC', false, v_now, v_now);
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('sec_kyc_res_' || v_sub.id, v_sub.user_id,
    case when p_approve then 'KYC_APPROVED' else 'KYC_REJECTED' end,
    'KYC resolved by administrator', v_now);
  return pg_catalog.jsonb_build_object('ok', true, 'status', v_status);
end;
$$;

revoke all on function public.ensure_wallet_account() from public, anon;
revoke all on function public.update_wallet_profile(text, text, text) from public, anon;
revoke all on function public.set_wallet_pin(text, text) from public, anon;
revoke all on function public.update_wallet_security_preference(text, boolean) from public, anon;
revoke all on function public.update_wallet_transaction_limits(numeric, numeric) from public, anon;
revoke all on function public.submit_wallet_deposit(text, text, numeric, text, text, text) from public, anon;
revoke all on function public.admin_resolve_wallet_deposit(text, boolean, text) from public, anon;
revoke all on function public.request_wallet_withdrawal(text, text, numeric, text, text, text) from public, anon;
revoke all on function public.admin_resolve_wallet_withdrawal(text, boolean, text) from public, anon;
revoke all on function public.execute_wallet_transfer(text, text, numeric, text, text, text) from public, anon;
revoke all on function public.apply_wallet_referral(text) from public, anon;
revoke all on function public.award_wallet_referral(text) from public, anon;
revoke all on function public.convert_wallet_referral_points(integer) from public, anon;
revoke all on function public.admin_reject_wallet_referral(text) from public, anon;
revoke all on function public.admin_update_wallet_referral_config(integer, integer, integer, integer, integer, boolean) from public, anon;
revoke all on function public.submit_wallet_kyc(text, text, text, text, text) from public, anon;
revoke all on function public.admin_resolve_wallet_kyc(text, boolean, text) from public, anon;

grant execute on function public.ensure_wallet_account() to authenticated;
grant execute on function public.update_wallet_profile(text, text, text) to authenticated;
grant execute on function public.set_wallet_pin(text, text) to authenticated;
grant execute on function public.update_wallet_security_preference(text, boolean) to authenticated;
grant execute on function public.update_wallet_transaction_limits(numeric, numeric) to authenticated;
grant execute on function public.submit_wallet_deposit(text, text, numeric, text, text, text) to authenticated;
grant execute on function public.admin_resolve_wallet_deposit(text, boolean, text) to authenticated;
grant execute on function public.request_wallet_withdrawal(text, text, numeric, text, text, text) to authenticated;
grant execute on function public.admin_resolve_wallet_withdrawal(text, boolean, text) to authenticated;
grant execute on function public.execute_wallet_transfer(text, text, numeric, text, text, text) to authenticated;
grant execute on function public.apply_wallet_referral(text) to authenticated;
grant execute on function public.award_wallet_referral(text) to authenticated;
grant execute on function public.convert_wallet_referral_points(integer) to authenticated;
grant execute on function public.admin_reject_wallet_referral(text) to authenticated;
grant execute on function public.admin_update_wallet_referral_config(integer, integer, integer, integer, integer, boolean) to authenticated;
grant execute on function public.submit_wallet_kyc(text, text, text, text, text) to authenticated;
grant execute on function public.admin_resolve_wallet_kyc(text, boolean, text) to authenticated;
