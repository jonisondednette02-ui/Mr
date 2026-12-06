-- Additive Supabase schema foundation for ONE Wallet.
-- Client roles can read authorized rows only. Financial writes are reserved
-- for trusted Edge Functions / server-side procedures.

create table if not exists public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  legacy_firebase_uid text unique,
  email text not null default '',
  display_name text not null default '',
  first_name text not null default '',
  last_name text not null default '',
  phone_number text not null default '',
  photo_url text not null default '',
  one_id text unique,
  role text not null default 'user' check (role in ('user', 'admin')),
  account_status text not null default 'ACTIVE',
  active boolean not null default true,
  email_verified boolean not null default false,
  kyc_status text not null default 'UNVERIFIED',
  pin_hash text not null default '',
  pin_salt text not null default '',
  pin_failed_attempts integer not null default 0,
  pin_locked_until timestamptz,
  two_factor_enabled boolean not null default false,
  biometric_enabled boolean not null default true,
  single_tx_limit_usd numeric(18, 2) not null default 500,
  daily_limit_usd numeric(18, 2) not null default 2000,
  referral_code text unique,
  referred_by text not null default '',
  profile_data jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  last_login_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.user_directory (
  user_id uuid primary key references public.profiles (id) on delete cascade,
  one_id text not null unique,
  display_name text not null default '',
  email_hash text not null default '',
  phone_hash text not null default '',
  photo_url text not null default '',
  account_status text not null default 'ACTIVE',
  active boolean not null default true,
  referral_code text not null default '',
  verified boolean not null default false,
  updated_at timestamptz not null default now()
);

create table if not exists public.fiat_wallets (
  user_id uuid not null references public.profiles (id) on delete cascade,
  currency text not null check (currency in ('HTG', 'USD')),
  available_balance numeric(20, 2) not null default 0 check (available_balance >= 0),
  locked_balance numeric(20, 2) not null default 0 check (locked_balance >= 0),
  last_credit_tx_id text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  primary key (user_id, currency)
);

create table if not exists public.crypto_assets (
  user_id uuid not null references public.profiles (id) on delete cascade,
  asset_id text not null,
  symbol text not null,
  name text not null,
  balance numeric(30, 12) not null default 0 check (balance >= 0),
  current_price_usd numeric(20, 8) not null default 0,
  change_24h_percent numeric(12, 6) not null default 0,
  network text not null default '',
  color_hex bigint not null default 0,
  updated_at timestamptz not null default now(),
  primary key (user_id, asset_id)
);

create table if not exists public.deposits (
  id text primary key,
  user_id uuid not null references public.profiles (id),
  reference_code text not null unique,
  user_name text not null default '',
  method text not null,
  raw_method text not null default '',
  currency text not null check (currency in ('HTG', 'USD')),
  amount numeric(20, 2) not null check (amount > 0),
  fee_amount numeric(20, 2) not null default 0,
  net_amount numeric(20, 2) not null default 0,
  recipient_number text not null default '',
  beneficiary_name text not null default '',
  transaction_number text not null default '',
  normalized_tx_key text not null default '',
  proof_image_data text not null default '',
  note text not null default '',
  status text not null default 'PENDING_VERIFICATION',
  admin_note text not null default '',
  provider text not null default 'MANUAL',
  credited boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.deposit_tx_locks (
  normalized_tx_key text primary key,
  deposit_id text not null references public.deposits (id),
  created_at timestamptz not null default now()
);

create table if not exists public.withdrawals (
  id text primary key,
  user_id uuid not null references public.profiles (id),
  reference_code text not null unique,
  user_name text not null default '',
  method text not null,
  raw_method text not null default '',
  currency text not null check (currency in ('HTG', 'USD')),
  amount numeric(20, 2) not null check (amount > 0),
  fee_amount numeric(20, 2) not null default 0,
  net_payout numeric(20, 2) not null default 0,
  destination_account text not null default '',
  status text not null default 'PENDING',
  pin_verified boolean not null default false,
  admin_note text not null default '',
  provider text not null default 'MANUAL',
  beneficiary_name text not null default '',
  idempotency_key text not null unique,
  note text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.transfers (
  id text primary key,
  reference_code text not null unique,
  sender_id uuid not null references public.profiles (id),
  sender_name text not null default '',
  sender_one_id text not null default '',
  sender_photo_url text not null default '',
  recipient_id uuid not null references public.profiles (id),
  recipient_name text not null default '',
  recipient_one_id text not null default '',
  recipient_phone text not null default '',
  recipient_photo_url text not null default '',
  currency text not null check (currency in ('HTG', 'USD')),
  amount numeric(20, 2) not null check (amount > 0),
  fee_amount numeric(20, 2) not null default 0,
  total_debited numeric(20, 2) not null,
  note text not null default '',
  auth_method text not null default 'PIN',
  idempotency_key text not null unique,
  status text not null default 'COMPLETED',
  created_at timestamptz not null default now()
);

create table if not exists public.wallet_transactions (
  id text primary key,
  user_id uuid not null references public.profiles (id),
  type text not null,
  title text not null default '',
  subtitle text not null default '',
  amount_crypto text not null default '',
  amount_usd numeric(20, 2) not null default 0,
  status text not null default 'PENDING',
  tx_hash text not null default '',
  network text not null default '',
  fee_usd numeric(20, 2) not null default 0,
  positive boolean not null default false,
  currency text not null default '',
  native_amount numeric(30, 12) not null default 0,
  reference_code text not null default '',
  user_name text not null default '',
  payment_method text not null default '',
  created_at timestamptz not null default now()
);

create table if not exists public.transactions_log (
  id text primary key,
  user_id uuid references public.profiles (id),
  transaction_type text not null,
  amount numeric(20, 2) not null default 0,
  currency text not null default '',
  status text not null default '',
  reference_code text not null default '',
  payment_method text not null default '',
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create table if not exists public.ledger_entries (
  id text primary key,
  user_id uuid references public.profiles (id),
  currency text not null,
  amount numeric(20, 2) not null,
  entry_type text not null,
  reference_code text not null,
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create table if not exists public.notifications (
  id text primary key,
  user_id uuid not null references public.profiles (id) on delete cascade,
  title text not null default '',
  body text not null default '',
  type text not null default 'GENERAL',
  is_read boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.security_logs (
  id text primary key,
  user_id uuid not null references public.profiles (id) on delete cascade,
  event_type text not null,
  description text not null default '',
  created_at timestamptz not null default now()
);

create table if not exists public.kyc_submissions (
  id text primary key,
  user_id uuid not null references public.profiles (id),
  full_name text not null default '',
  document_type text not null default 'CNI',
  document_number text not null default '',
  country text not null default 'Haiti',
  document_photo_uri text not null default '',
  status text not null default 'PENDING',
  admin_note text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.referral_wallets (
  user_id uuid primary key references public.profiles (id) on delete cascade,
  points_balance bigint not null default 0 check (points_balance >= 0),
  total_points_earned bigint not null default 0,
  total_points_converted bigint not null default 0,
  total_cashback_usd numeric(20, 2) not null default 0,
  updated_at timestamptz not null default now()
);

create table if not exists public.referrals (
  id text primary key,
  referrer_id uuid not null references public.profiles (id),
  referrer_code text not null,
  referrer_name text not null default '',
  referred_user_id uuid not null unique references public.profiles (id),
  referred_user_name text not null default '',
  referred_user_one_id text not null default '',
  status text not null default 'REGISTERED',
  points_awarded boolean not null default false,
  points_amount integer not null default 0,
  welcome_points_amount integer not null default 0,
  created_at timestamptz not null default now(),
  validated_at timestamptz
);

create table if not exists public.referral_transactions (
  id text primary key,
  reference_code text not null unique,
  user_id uuid not null references public.profiles (id),
  type text not null,
  referral_id text references public.referrals (id),
  counterparty_name text not null default '',
  counterparty_one_id text not null default '',
  points_received integer not null default 0,
  points_converted integer not null default 0,
  usd_credited numeric(20, 2) not null default 0,
  status text not null default 'CREDITED',
  created_at timestamptz not null default now()
);

create table if not exists public.virtual_card_requests (
  id text primary key,
  user_id uuid not null unique references public.profiles (id),
  holder_name text not null default '',
  card_type text not null default 'VISA_VIRTUAL',
  provider_status text not null default 'COMING_SOON',
  status text not null default 'WAITLISTED',
  frozen boolean not null default false,
  created_at timestamptz not null default now()
);

create table if not exists public.tranzak_payments (
  transaction_id text primary key,
  reference text not null unique,
  user_id uuid not null references public.profiles (id),
  amount numeric(20, 2) not null check (amount > 0),
  currency text not null check (currency in ('HTG', 'USD')),
  payment_method text not null check (payment_method in ('moncash', 'natcash', 'card')),
  status text not null default 'pending',
  credited boolean not null default false,
  confirmed_by text not null default '',
  payment_url text,
  payment_intent_id text,
  test_mode boolean not null default true,
  simulated boolean not null default false,
  failure_reason text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.tranzak_webhook_events (
  event_key text primary key,
  transaction_id text not null references public.tranzak_payments (transaction_id),
  event_name text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.app_config (
  config_key text primary key,
  config_data jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

create index if not exists deposits_user_created_idx on public.deposits (user_id, created_at desc);
create index if not exists withdrawals_user_created_idx on public.withdrawals (user_id, created_at desc);
create index if not exists transfers_sender_created_idx on public.transfers (sender_id, created_at desc);
create index if not exists transfers_recipient_created_idx on public.transfers (recipient_id, created_at desc);
create index if not exists wallet_transactions_user_created_idx on public.wallet_transactions (user_id, created_at desc);
create index if not exists notifications_user_created_idx on public.notifications (user_id, created_at desc);
create index if not exists security_logs_user_created_idx on public.security_logs (user_id, created_at desc);
create index if not exists tranzak_payments_user_created_idx on public.tranzak_payments (user_id, created_at desc);
create index if not exists referrals_referrer_created_idx on public.referrals (referrer_id, created_at desc);
create index if not exists referral_transactions_user_created_idx on public.referral_transactions (user_id, created_at desc);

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
    where p.id = (select auth.uid())
      and p.role = 'admin'
      and p.active
      and p.email_verified
  );
$$;

revoke all on function public.is_wallet_admin() from public, anon;
grant execute on function public.is_wallet_admin() to authenticated, service_role;

create or replace function public.create_wallet_profile()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id, email, display_name, email_verified)
  values (
    new.id,
    coalesce(new.email, ''),
    coalesce(new.raw_user_meta_data ->> 'full_name', new.raw_user_meta_data ->> 'name', ''),
    coalesce(new.email_confirmed_at is not null, false)
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

create trigger on_auth_user_created_wallet_profile
  after insert on auth.users
  for each row execute function public.create_wallet_profile();

alter table public.profiles enable row level security;
alter table public.user_directory enable row level security;
alter table public.fiat_wallets enable row level security;
alter table public.crypto_assets enable row level security;
alter table public.deposits enable row level security;
alter table public.deposit_tx_locks enable row level security;
alter table public.withdrawals enable row level security;
alter table public.transfers enable row level security;
alter table public.wallet_transactions enable row level security;
alter table public.transactions_log enable row level security;
alter table public.ledger_entries enable row level security;
alter table public.notifications enable row level security;
alter table public.security_logs enable row level security;
alter table public.kyc_submissions enable row level security;
alter table public.referral_wallets enable row level security;
alter table public.referrals enable row level security;
alter table public.referral_transactions enable row level security;
alter table public.virtual_card_requests enable row level security;
alter table public.tranzak_payments enable row level security;
alter table public.tranzak_webhook_events enable row level security;
alter table public.app_config enable row level security;

create policy "Profiles are visible to their owner or admins"
  on public.profiles for select to authenticated
  using (id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Directory is visible to authenticated users"
  on public.user_directory for select to authenticated
  using (active or user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their fiat wallets"
  on public.fiat_wallets for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their crypto assets"
  on public.crypto_assets for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their deposits"
  on public.deposits for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Admins read deposit transaction locks"
  on public.deposit_tx_locks for select to authenticated
  using ((select public.is_wallet_admin()));
create policy "Users read their withdrawals"
  on public.withdrawals for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Transfer participants and admins can read transfers"
  on public.transfers for select to authenticated
  using (sender_id = (select auth.uid()) or recipient_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their wallet transactions"
  on public.wallet_transactions for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Admins read transaction logs"
  on public.transactions_log for select to authenticated
  using ((select public.is_wallet_admin()));
create policy "Admins read ledger entries"
  on public.ledger_entries for select to authenticated
  using ((select public.is_wallet_admin()));
create policy "Users read their notifications"
  on public.notifications for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their security logs"
  on public.security_logs for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their KYC submissions"
  on public.kyc_submissions for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their referral wallet"
  on public.referral_wallets for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Referral participants and admins can read referrals"
  on public.referrals for select to authenticated
  using (referrer_id = (select auth.uid()) or referred_user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their referral transactions"
  on public.referral_transactions for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their virtual card request"
  on public.virtual_card_requests for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Users read their Tranzak payments"
  on public.tranzak_payments for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_wallet_admin()));
create policy "Admins read app configuration"
  on public.app_config for select to authenticated
  using ((select public.is_wallet_admin()));

grant select on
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
  public.app_config
to authenticated;

grant all on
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
to service_role;
