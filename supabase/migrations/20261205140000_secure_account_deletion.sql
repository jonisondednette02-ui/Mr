-- Account deletion intentionally removes the user's complete wallet history.
-- Cascades are scoped to one profile and are initiated only by an authenticated,
-- recently re-authenticated user through the delete-account Edge Function.

alter table public.deposits
  drop constraint if exists deposits_user_id_fkey;
alter table public.deposits
  add constraint deposits_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.deposit_tx_locks
  drop constraint if exists deposit_tx_locks_deposit_id_fkey;
alter table public.deposit_tx_locks
  add constraint deposit_tx_locks_deposit_id_fkey
  foreign key (deposit_id) references public.deposits (id) on delete cascade;

alter table public.withdrawals
  drop constraint if exists withdrawals_user_id_fkey;
alter table public.withdrawals
  add constraint withdrawals_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.transfers
  drop constraint if exists transfers_sender_id_fkey;
alter table public.transfers
  add constraint transfers_sender_id_fkey
  foreign key (sender_id) references public.profiles (id) on delete cascade;
alter table public.transfers
  drop constraint if exists transfers_recipient_id_fkey;
alter table public.transfers
  add constraint transfers_recipient_id_fkey
  foreign key (recipient_id) references public.profiles (id) on delete cascade;

alter table public.wallet_transactions
  drop constraint if exists wallet_transactions_user_id_fkey;
alter table public.wallet_transactions
  add constraint wallet_transactions_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.transactions_log
  drop constraint if exists transactions_log_user_id_fkey;
alter table public.transactions_log
  add constraint transactions_log_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.ledger_entries
  drop constraint if exists ledger_entries_user_id_fkey;
alter table public.ledger_entries
  add constraint ledger_entries_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.kyc_submissions
  drop constraint if exists kyc_submissions_user_id_fkey;
alter table public.kyc_submissions
  add constraint kyc_submissions_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.referrals
  drop constraint if exists referrals_referrer_id_fkey;
alter table public.referrals
  add constraint referrals_referrer_id_fkey
  foreign key (referrer_id) references public.profiles (id) on delete cascade;
alter table public.referrals
  drop constraint if exists referrals_referred_user_id_fkey;
alter table public.referrals
  add constraint referrals_referred_user_id_fkey
  foreign key (referred_user_id) references public.profiles (id) on delete cascade;

alter table public.referral_transactions
  drop constraint if exists referral_transactions_user_id_fkey;
alter table public.referral_transactions
  add constraint referral_transactions_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;
alter table public.referral_transactions
  drop constraint if exists referral_transactions_referral_id_fkey;
alter table public.referral_transactions
  add constraint referral_transactions_referral_id_fkey
  foreign key (referral_id) references public.referrals (id) on delete cascade;

alter table public.virtual_card_requests
  drop constraint if exists virtual_card_requests_user_id_fkey;
alter table public.virtual_card_requests
  add constraint virtual_card_requests_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.tranzak_payments
  drop constraint if exists tranzak_payments_user_id_fkey;
alter table public.tranzak_payments
  add constraint tranzak_payments_user_id_fkey
  foreign key (user_id) references public.profiles (id) on delete cascade;

alter table public.tranzak_webhook_events
  drop constraint if exists tranzak_webhook_events_transaction_id_fkey;
alter table public.tranzak_webhook_events
  add constraint tranzak_webhook_events_transaction_id_fkey
  foreign key (transaction_id) references public.tranzak_payments (transaction_id) on delete cascade;

create or replace function public.anonymize_wallet_counterparty_records()
returns trigger
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
begin
  update public.wallet_transactions wt
     set title = 'Transfert ONE WALLET',
         subtitle = 'Contrepartie supprimée',
         user_name = '',
         payment_method = 'ONE WALLET'
   where wt.user_id <> old.id
     and wt.id in (
       select 'trf_out_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
       union all
       select 'trf_in_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
     );

  update public.transactions_log tl
     set details = pg_catalog.jsonb_build_object('counterparty', 'deleted')
   where tl.user_id <> old.id
     and tl.id in (
       select 'tlog_trf_out_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
       union all
       select 'tlog_trf_in_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
     );

  update public.ledger_entries le
     set details = '{}'::jsonb
   where le.user_id <> old.id
     and le.id in (
       select 'ledger_trf_out_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
       union all
       select 'ledger_trf_in_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
     );

  update public.notifications n
     set title = 'Transfert ONE WALLET',
         body = 'Une opération de transfert a été effectuée.',
         is_read = true,
         updated_at = pg_catalog.now()
   where n.user_id <> old.id
     and n.id in (
       select 'notif_trf_out_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
       union all
       select 'notif_trf_in_' || t.id from public.transfers t
        where t.sender_id = old.id or t.recipient_id = old.id
     );

  update public.referral_transactions rt
     set counterparty_name = 'Utilisateur supprimé',
         counterparty_one_id = '',
         referral_id = null
   where rt.user_id <> old.id
     and rt.referral_id in (
       select r.id from public.referrals r
        where r.referrer_id = old.id or r.referred_user_id = old.id
     );

  return old;
end;
$$;

create trigger anonymize_wallet_counterparty_before_profile_delete
  before delete on public.profiles
  for each row execute function public.anonymize_wallet_counterparty_records();

revoke all on function public.anonymize_wallet_counterparty_records() from public, anon, authenticated;

create or replace function public.prepare_wallet_account_deletion()
returns jsonb
language plpgsql
security definer
set search_path = ''
set row_security = off
as $$
declare
  v_uid uuid := (select auth.uid());
  v_last_sign_in_at timestamptz;
begin
  if v_uid is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;

  perform 1 from public.profiles where id = v_uid for update;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;

  select last_sign_in_at into v_last_sign_in_at from auth.users where id = v_uid;
  if v_last_sign_in_at is null
     or v_last_sign_in_at < pg_catalog.now() - interval '5 minutes' then
    raise exception using errcode = '42501', message = 'Sign in again before deleting your account';
  end if;

  if exists (
    select 1 from public.deposits
     where user_id = v_uid and upper(status) in ('PENDING', 'PENDING_VERIFICATION')
  ) or exists (
    select 1 from public.withdrawals
     where user_id = v_uid and upper(status) in ('PENDING', 'RESERVED', 'PROCESSING')
  ) or exists (
    select 1 from public.tranzak_payments
     where user_id = v_uid and lower(status) = 'pending' and not credited
  ) or exists (
    select 1 from public.crypto_send_requests
     where user_id = v_uid and status = 'PENDING'
  ) then
    raise exception using errcode = '55000',
      message = 'Resolve pending payments, withdrawals, and crypto sends before deleting your account';
  end if;

  update public.profiles
     set active = false, account_status = 'DELETION_PENDING',
         updated_at = pg_catalog.now()
   where id = v_uid;
  if not found then
    raise exception using errcode = 'P0002', message = 'Wallet profile not found';
  end if;
  update public.user_directory
     set active = false, account_status = 'DELETION_PENDING',
         updated_at = pg_catalog.now()
   where user_id = v_uid;

  return pg_catalog.jsonb_build_object('ok', true, 'deletion_prepared', true);
end;
$$;

revoke all on function public.prepare_wallet_account_deletion() from public, anon;
grant execute on function public.prepare_wallet_account_deletion() to authenticated;
