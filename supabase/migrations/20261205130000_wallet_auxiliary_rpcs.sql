-- Additive RPCs for auxiliary wallet workflows. Authenticated identities are
-- always taken from auth.uid(); there are no client-supplied user/role fields.

create extension if not exists pgcrypto with schema extensions;

-- A crypto send is first recorded as PENDING and debits the portfolio balance
-- atomically. A trusted chain worker must broadcast/verify it and call the
-- service-role-only resolver before the client may show it as completed.
-- Requests stay disabled until a trusted worker is deployed and service_role
-- explicitly sets app_config.crypto_send_config.config_data.enabled = true.
create table if not exists public.crypto_send_requests (
  id text primary key,
  user_id uuid not null references public.profiles (id) on delete cascade,
  idempotency_key text not null,
  asset_id text not null,
  symbol text not null,
  recipient text not null,
  amount numeric(30, 12) not null check (amount > 0),
  note text not null default '',
  network text not null default '',
  status text not null default 'PENDING' check (status in ('PENDING', 'COMPLETED', 'FAILED')),
  tx_hash text not null default '',
  failure_reason text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (user_id, idempotency_key)
);

create index if not exists crypto_send_requests_status_created_idx
  on public.crypto_send_requests (status, created_at);

alter table public.crypto_send_requests enable row level security;
create policy "Users read their crypto send requests"
  on public.crypto_send_requests for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));

revoke all privileges on table public.crypto_send_requests from public, anon, authenticated;
grant select on public.crypto_send_requests to authenticated;
grant all on public.crypto_send_requests to service_role;

-- Keep this identity synchronized with AdminConfig.ADMIN_EMAIL in
-- app/src/main/java/com/example/model/OneWalletModels.kt. Promotion uses only
-- the authenticated auth.users row and its confirmed-email timestamp.
create or replace function public.ensure_wallet_account()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_auth_user auth.users%rowtype;
  v_is_configured_admin boolean;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  select * into v_auth_user from auth.users where id = v_uid;
  if not found then
    raise exception using errcode = '42501', message = 'Authenticated account not found';
  end if;
  v_is_configured_admin :=
    pg_catalog.lower(pg_catalog.btrim(coalesce(v_auth_user.email, ''))) = 'ufast.js@gmail.com'
    and v_auth_user.email_confirmed_at is not null;

  perform public._ensure_wallet_rows(v_uid);
  update public.profiles
     set email_verified = (v_auth_user.email_confirmed_at is not null),
         role = case when v_is_configured_admin then 'admin' else 'user' end,
         last_login_at = pg_catalog.now(),
         updated_at = pg_catalog.now()
   where id = v_uid;

  return pg_catalog.jsonb_build_object(
    'ok', true,
    'admin_promoted', v_is_configured_admin
  );
end;
$$;

-- The admin predicate also checks the configured email against auth.users;
-- merely changing a profile role cannot grant admin access.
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
       and pg_catalog.lower(pg_catalog.btrim(coalesce(u.email, ''))) = 'ufast.js@gmail.com'
  );
$$;

revoke all on function public.ensure_wallet_account() from public, anon;
revoke all on function public.is_wallet_admin() from public, anon;
grant execute on function public.ensure_wallet_account() to authenticated;
grant execute on function public.is_wallet_admin() to authenticated, service_role;

create or replace function public.initialize_wallet_crypto_assets()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_inserted integer := 0;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if not exists (
    select 1 from public.profiles
     where id = v_uid and active and account_status = 'ACTIVE'
  ) then
    raise exception using errcode = '42501', message = 'Active wallet account required';
  end if;

  insert into public.crypto_assets (
    user_id, asset_id, symbol, name, balance, current_price_usd,
    change_24h_percent, network, color_hex, updated_at
  )
  select v_uid, seed.asset_id, seed.symbol, seed.name, 0,
         seed.current_price_usd, 0, seed.network, seed.color_hex, pg_catalog.now()
    from (values
      ('btc',  'BTC',  'Bitcoin',    0::numeric, 'Bitcoin Mainnet', 4294415130::bigint),
      ('eth',  'ETH',  'Ethereum',   0::numeric, 'Ethereum Mainnet', 4284645098::bigint),
      ('usdt', 'USDT', 'Tether USD', 1::numeric, 'TRC20 / ERC20', 4280721787::bigint),
      ('sol',  'SOL',  'Solana',     0::numeric, 'Solana Mainnet', 4288235007::bigint),
      ('bnb',  'BNB',  'BNB',        0::numeric, 'BNB Smart Chain', 4294162991::bigint)
    ) as seed(asset_id, symbol, name, current_price_usd, network, color_hex)
  on conflict (user_id, asset_id) do nothing;
  get diagnostics v_inserted = row_count;
  return pg_catalog.jsonb_build_object('ok', true, 'assets_added', v_inserted);
end;
$$;

create or replace function public.request_wallet_crypto_send(
  p_asset_symbol text,
  p_recipient text,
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
  v_asset public.crypto_assets%rowtype;
  v_request public.crypto_send_requests%rowtype;
  v_asset_id text;
  v_symbol text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_asset_symbol, '')));
  v_recipient text := pg_catalog.btrim(coalesce(p_recipient, ''));
  v_note text := pg_catalog.btrim(coalesce(p_note, ''));
  v_request_id text := pg_catalog.gen_random_uuid()::text;
  v_tx_id text;
  v_reference text;
  v_now timestamptz := pg_catalog.now();
  v_usd_amount numeric;
  v_send_enabled boolean := false;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_idempotency_key is null or pg_catalog.length(p_idempotency_key) not between 16 and 128 then
    raise exception using errcode = '22023', message = 'Invalid idempotency key';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(
    'crypto-send:' || v_uid::text || ':' || p_idempotency_key, 0
  ));
  select * into v_request
    from public.crypto_send_requests
   where user_id = v_uid and idempotency_key = p_idempotency_key;
  if found then
    if v_request.symbol <> v_symbol or v_request.recipient <> v_recipient
       or v_request.amount is distinct from p_amount or v_request.note <> v_note then
      raise exception using errcode = '22023', message = 'Idempotency key reused with different crypto send details';
    end if;
    return pg_catalog.jsonb_build_object(
      'ok', true, 'already_processed', true, 'request', pg_catalog.to_jsonb(v_request)
    );
  end if;
  if v_symbol = '' or pg_catalog.length(v_recipient) not between 2 and 512
     or pg_catalog.length(v_note) > 200 or p_amount is null
     or p_amount <= 0 or p_amount <> pg_catalog.round(p_amount, 12) then
    raise exception using errcode = '22023', message = 'Invalid crypto send request';
  end if;
  if not exists (
    select 1 from public.profiles
     where id = v_uid and active and account_status = 'ACTIVE'
  ) then
    raise exception using errcode = '42501', message = 'Active wallet account required';
  end if;
  select coalesce((config_data ->> 'enabled')::boolean, false)
    into v_send_enabled from public.app_config
   where config_key = 'crypto_send_config';
  if not coalesce(v_send_enabled, false) then
    raise exception using errcode = '55000', message = 'Crypto sends are disabled until a trusted chain worker is configured';
  end if;
  if not public._wallet_verify_pin(p_pin) then
    return pg_catalog.jsonb_build_object('ok', false, 'error', 'PIN_INVALID_OR_LOCKED');
  end if;

  select * into v_asset
    from public.crypto_assets
   where user_id = v_uid and pg_catalog.upper(symbol) = v_symbol
   for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Crypto asset not found';
  end if;
  if p_amount > v_asset.balance then
    raise exception using errcode = '22023', message = 'Insufficient crypto balance';
  end if;
  if v_asset.current_price_usd < 0 then
    raise exception using errcode = '55000', message = 'Invalid server asset price';
  end if;
  v_usd_amount := pg_catalog.round(p_amount * v_asset.current_price_usd, 2);
  if v_usd_amount > 999999999999999999.99 then
    raise exception using errcode = '22003', message = 'Crypto amount exceeds transaction record capacity';
  end if;
  v_asset_id := v_asset.asset_id;
  v_tx_id := 'crypto_send_' || v_request_id;
  v_reference := 'CS-' || pg_catalog.upper(pg_catalog.replace(pg_catalog.gen_random_uuid()::text, '-', ''));

  update public.crypto_assets
     set balance = balance - p_amount, updated_at = v_now
   where user_id = v_uid and asset_id = v_asset_id;
  insert into public.crypto_send_requests (
    id, user_id, idempotency_key, asset_id, symbol, recipient, amount,
    note, network, status, created_at, updated_at
  ) values (
    v_request_id, v_uid, p_idempotency_key, v_asset_id, v_asset.symbol,
    v_recipient, p_amount, v_note, v_asset.network, 'PENDING', v_now, v_now
  );
  insert into public.wallet_transactions (
    id, user_id, type, title, subtitle, amount_crypto, amount_usd, status,
    tx_hash, network, fee_usd, positive, currency, native_amount,
    reference_code, user_name, payment_method, created_at
  ) values (
    v_tx_id, v_uid, 'SEND', 'Envoi ' || v_asset.symbol,
    case when v_note = '' then v_recipient else v_recipient || ' • ' || v_note end,
    '-' || pg_catalog.trim_scale(p_amount)::text || ' ' || v_asset.symbol,
    v_usd_amount, 'PENDING', '', v_asset.network, 0, false,
    v_asset.symbol, p_amount, v_reference, '', v_asset.network, v_now
  );
  return pg_catalog.jsonb_build_object(
    'ok', true, 'request_id', v_request_id, 'transaction_id', v_tx_id,
    'reference_code', v_reference, 'status', 'PENDING',
    'message', 'Awaiting trusted chain broadcast and confirmation'
  );
end;
$$;

-- Only a service-role chain worker can settle the pending crypto outbox item.
-- On failure the reserved asset balance is refunded exactly once.
create or replace function public.resolve_wallet_crypto_send(
  p_request_id text,
  p_success boolean,
  p_tx_hash text default '',
  p_failure_reason text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_request public.crypto_send_requests%rowtype;
  v_status text;
  v_tx_updated integer;
  v_now timestamptz := pg_catalog.now();
begin
  if coalesce((select auth.role()), '') <> 'service_role' or p_success is null then
    raise exception using errcode = '42501', message = 'Service-role chain worker required';
  end if;
  if p_success and pg_catalog.length(pg_catalog.btrim(coalesce(p_tx_hash, ''))) not between 8 and 512 then
    raise exception using errcode = '22023', message = 'A verified transaction hash is required';
  end if;
  if pg_catalog.length(coalesce(p_failure_reason, '')) > 500 then
    raise exception using errcode = '22023', message = 'Failure reason is too long';
  end if;

  select * into v_request from public.crypto_send_requests where id = p_request_id for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Crypto send request not found';
  end if;
  if v_request.status <> 'PENDING' then
    return pg_catalog.jsonb_build_object(
      'ok', true, 'already_processed', true, 'status', v_request.status,
      'tx_hash', v_request.tx_hash
    );
  end if;
  if p_success then
    v_status := 'COMPLETED';
  else
    v_status := 'FAILED';
    update public.crypto_assets
       set balance = balance + v_request.amount, updated_at = v_now
     where user_id = v_request.user_id and asset_id = v_request.asset_id;
    if not found then
      raise exception using errcode = '55000', message = 'Crypto asset missing; refusing an untracked refund';
    end if;
  end if;

  update public.crypto_send_requests
     set status = v_status,
         tx_hash = case when p_success then pg_catalog.btrim(p_tx_hash) else '' end,
         failure_reason = case when p_success then '' else pg_catalog.left(pg_catalog.btrim(coalesce(p_failure_reason, '')), 500) end,
         updated_at = v_now
   where id = v_request.id;
  update public.wallet_transactions
     set status = v_status,
         tx_hash = case when p_success then pg_catalog.btrim(p_tx_hash) else '' end,
         subtitle = case when p_success then 'Broadcast confirmed: ' || pg_catalog.btrim(p_tx_hash)
                         else 'Send failed; asset balance refunded' end
   where id = 'crypto_send_' || v_request.id and user_id = v_request.user_id;
  get diagnostics v_tx_updated = row_count;
  if v_tx_updated <> 1 then
    raise exception using errcode = '55000', message = 'Crypto send transaction record is missing';
  end if;
  return pg_catalog.jsonb_build_object(
    'ok', true, 'status', v_status, 'tx_hash', case when p_success then pg_catalog.btrim(p_tx_hash) else '' end
  );
end;
$$;

create or replace function public.register_wallet_card_waitlist(p_holder_name text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_name text := pg_catalog.btrim(coalesce(p_holder_name, ''));
  v_now timestamptz := pg_catalog.now();
  v_request public.virtual_card_requests%rowtype;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if pg_catalog.length(v_name) not between 2 and 100 then
    raise exception using errcode = '22023', message = 'Invalid cardholder name';
  end if;
  if not exists (select 1 from public.profiles where id = v_uid and active and account_status = 'ACTIVE') then
    raise exception using errcode = '42501', message = 'Active wallet account required';
  end if;
  insert into public.virtual_card_requests (
    id, user_id, holder_name, card_type, provider_status, status, frozen, created_at
  ) values (
    'card_wait_' || v_uid::text, v_uid, v_name, 'VISA_VIRTUAL', 'COMING_SOON',
    'WAITLISTED', false, v_now
  )
  on conflict (user_id) do update set
    holder_name = excluded.holder_name,
    card_type = excluded.card_type,
    provider_status = excluded.provider_status,
    status = excluded.status,
    frozen = false,
    created_at = excluded.created_at
  returning * into v_request;

  insert into public.notifications (id, user_id, title, body, type, is_read, created_at, updated_at)
  values (
    'notif_card_' || v_uid::text, v_uid, 'Pré-inscription ONE Card enregistrée',
    'Vous êtes inscrit sur la liste d’attente ONE Card (' || v_name || ').',
    'CARD', false, v_now, v_now
  )
  on conflict (id) do update set
    title = excluded.title, body = excluded.body, is_read = false, updated_at = excluded.updated_at;
  return pg_catalog.jsonb_build_object('ok', true, 'request', pg_catalog.to_jsonb(v_request));
end;
$$;

create or replace function public.mark_wallet_notification_read(p_notification_id text)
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
  update public.notifications
     set is_read = true, updated_at = pg_catalog.now()
   where id = p_notification_id and user_id = v_uid;
  return pg_catalog.jsonb_build_object('ok', true, 'updated', found);
end;
$$;

create or replace function public.mark_all_wallet_notifications_read()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_count integer;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  update public.notifications
     set is_read = true, updated_at = pg_catalog.now()
   where user_id = v_uid and not is_read;
  get diagnostics v_count = row_count;
  return pg_catalog.jsonb_build_object('ok', true, 'updated_count', v_count);
end;
$$;

create or replace function public.delete_wallet_notification(p_notification_id text)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_count integer;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  delete from public.notifications where id = p_notification_id and user_id = v_uid;
  get diagnostics v_count = row_count;
  return pg_catalog.jsonb_build_object('ok', true, 'deleted', v_count = 1);
end;
$$;

create or replace function public.delete_read_wallet_notifications()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_count integer;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  delete from public.notifications where user_id = v_uid and is_read;
  get diagnostics v_count = row_count;
  return pg_catalog.jsonb_build_object('ok', true, 'deleted_count', v_count);
end;
$$;

create or replace function public.read_wallet_provider_config()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_data jsonb;
begin
  if (select auth.uid()) is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  select config_data into v_data from public.app_config where config_key = 'provider_config';
  return pg_catalog.jsonb_build_object(
    'oneCardEnabled', coalesce((v_data ->> 'oneCardEnabled')::boolean, false),
    'providerName', coalesce(v_data ->> 'providerName', '')
  );
end;
$$;

create or replace function public.admin_update_wallet_provider_config(
  p_one_card_enabled boolean,
  p_provider_name text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_name text := pg_catalog.btrim(coalesce(p_provider_name, ''));
  v_now timestamptz := pg_catalog.now();
begin
  if v_uid is null or p_one_card_enabled is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;
  if pg_catalog.length(v_name) > 80 then
    raise exception using errcode = '22023', message = 'Provider name is too long';
  end if;
  insert into public.app_config (config_key, config_data, updated_at)
  values ('provider_config', pg_catalog.jsonb_build_object(
    'oneCardEnabled', p_one_card_enabled, 'providerName', v_name
  ), v_now)
  on conflict (config_key) do update
    set config_data = excluded.config_data, updated_at = excluded.updated_at;
  insert into public.security_logs (id, user_id, event_type, description, created_at)
  values ('provider_cfg_' || pg_catalog.gen_random_uuid()::text, v_uid,
    'PROVIDER_CONFIG_UPDATED', 'Wallet provider configuration changed', v_now);
  return pg_catalog.jsonb_build_object('ok', true);
end;
$$;

-- Read-only financial audit mirrors the app's expected-balance calculation.
-- Reconciliation is deliberately omitted because these legacy summary tables
-- are not a complete double-entry ledger and must not overwrite live balances.
create or replace function public.admin_audit_fiat_wallet_balances()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_report jsonb;
begin
  if (select auth.uid()) is null or not public.is_wallet_admin() then
    raise exception using errcode = '42501', message = 'Verified wallet administrator required';
  end if;

  with movements as (
    select d.user_id, d.currency,
           case when d.net_amount > 0 then d.net_amount else d.amount end as delta
      from public.deposits d
     where upper(d.status) in ('APPROVED', 'COMPLETED', 'CONFIRMED', 'CREDITED') or d.credited
    union all
    select w.user_id, w.currency, -w.amount
      from public.withdrawals w
     where upper(w.status) in ('COMPLETED', 'CONFIRMED', 'APPROVED', 'SENT',
                               'PENDING', 'RESERVED', 'PROCESSING')
    union all
    select t.sender_id, t.currency,
           -case when t.total_debited > 0 then t.total_debited else t.amount end
      from public.transfers t
     where upper(t.status) in ('COMPLETED', 'CONFIRMED', 'APPROVED')
    union all
    select t.recipient_id, t.currency, t.amount
      from public.transfers t
     where upper(t.status) in ('COMPLETED', 'CONFIRMED', 'APPROVED')
    union all
    select r.user_id, 'USD'::text, r.usd_credited
      from public.referral_transactions r
     where r.type = 'CASHBACK_CONVERTED'
  ), expected as (
    select user_id, currency, greatest(sum(delta), 0)::numeric(20,2) as expected_balance
      from movements
     group by user_id, currency
  ), keys as (
    select user_id, currency from expected
    union
    select user_id, currency from public.fiat_wallets
  ), comparison as (
    select k.user_id, k.currency,
           coalesce(e.expected_balance, 0)::numeric(20,2) as expected_balance,
           coalesce(w.available_balance, 0)::numeric(20,2) as actual_balance
      from keys k
      left join expected e using (user_id, currency)
      left join public.fiat_wallets w using (user_id, currency)
  ), anomalies as (
    select user_id, currency, expected_balance, actual_balance,
           (actual_balance - expected_balance)::numeric(20,2) as discrepancy
      from comparison
     where abs(actual_balance - expected_balance) > 0.01
  ), summary as (
    select
      (select count(*) from public.profiles) as users_audited,
      (select count(*) from public.deposits
        where upper(status) in ('APPROVED', 'COMPLETED', 'CONFIRMED', 'CREDITED') or credited)
      + (select count(*) from public.withdrawals
          where upper(status) in ('COMPLETED', 'CONFIRMED', 'APPROVED', 'SENT',
                                  'PENDING', 'RESERVED', 'PROCESSING'))
      + (select count(*) from public.transfers
          where upper(status) in ('COMPLETED', 'CONFIRMED', 'APPROVED')) as checked_transactions,
      coalesce(sum(expected_balance) filter (where currency = 'HTG'), 0) as htg_expected,
      coalesce(sum(actual_balance) filter (where currency = 'HTG'), 0) as htg_actual,
      coalesce(sum(expected_balance) filter (where currency = 'USD'), 0) as usd_expected,
      coalesce(sum(actual_balance) filter (where currency = 'USD'), 0) as usd_actual
    from comparison
  )
  select pg_catalog.jsonb_build_object(
    'audited_at', pg_catalog.now(),
    'users_audited', summary.users_audited,
    'approved_transactions_checked', summary.checked_transactions,
    'htg_expected_net_total', summary.htg_expected,
    'htg_actual_wallet_total', summary.htg_actual,
    'usd_expected_net_total', summary.usd_expected,
    'usd_actual_wallet_total', summary.usd_actual,
    'anomaly_count', (select count(*) from anomalies),
    'anomalies_truncated', (select count(*) from anomalies) > 1000,
    'anomalies', coalesce((
      select pg_catalog.jsonb_agg(pg_catalog.jsonb_build_object(
        'user_id', a.user_id, 'currency', a.currency,
        'expected_amount', a.expected_balance, 'actual_amount', a.actual_balance,
        'discrepancy', a.discrepancy,
        'type', case when a.discrepancy > 0 then 'SURPLUS_DETECTE' else 'DEFICIT_DETECTE' end
      ) order by abs(a.discrepancy) desc)
      from (select * from anomalies order by abs(discrepancy) desc limit 1000) a
    ), '[]'::jsonb)
  )
    into v_report
    from summary;
  return v_report;
end;
$$;

revoke all on function public.initialize_wallet_crypto_assets() from public, anon;
revoke all on function public.request_wallet_crypto_send(text, text, numeric, text, text, text) from public, anon;
revoke all on function public.resolve_wallet_crypto_send(text, boolean, text, text) from public, anon, authenticated;
revoke all on function public.register_wallet_card_waitlist(text) from public, anon;
revoke all on function public.mark_wallet_notification_read(text) from public, anon;
revoke all on function public.mark_all_wallet_notifications_read() from public, anon;
revoke all on function public.delete_wallet_notification(text) from public, anon;
revoke all on function public.delete_read_wallet_notifications() from public, anon;
revoke all on function public.read_wallet_provider_config() from public, anon;
revoke all on function public.admin_update_wallet_provider_config(boolean, text) from public, anon;
revoke all on function public.admin_audit_fiat_wallet_balances() from public, anon;

grant execute on function public.initialize_wallet_crypto_assets() to authenticated;
grant execute on function public.request_wallet_crypto_send(text, text, numeric, text, text, text) to authenticated;
grant execute on function public.resolve_wallet_crypto_send(text, boolean, text, text) to service_role;
grant execute on function public.register_wallet_card_waitlist(text) to authenticated;
grant execute on function public.mark_wallet_notification_read(text) to authenticated;
grant execute on function public.mark_all_wallet_notifications_read() to authenticated;
grant execute on function public.delete_wallet_notification(text) to authenticated;
grant execute on function public.delete_read_wallet_notifications() to authenticated;
grant execute on function public.read_wallet_provider_config() to authenticated;
grant execute on function public.admin_update_wallet_provider_config(boolean, text) to authenticated;
grant execute on function public.admin_audit_fiat_wallet_balances() to authenticated;
