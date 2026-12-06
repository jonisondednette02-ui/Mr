-- Atomically mark a verified Tranzak payment complete and credit every wallet
-- ledger projection exactly once. Only the server-side service role may call it.
create or replace function public.confirm_tranzak_payment_once(
  p_transaction_id text,
  p_source text,
  p_remote_transaction_id text,
  p_remote_reference text,
  p_remote_amount numeric,
  p_remote_currency text,
  p_remote_status text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_payment public.tranzak_payments%rowtype;
  v_balance numeric(20, 2);
  v_method text;
  v_now timestamptz := pg_catalog.now();
begin
  if p_transaction_id is null or p_transaction_id = ''
     or p_remote_transaction_id is distinct from p_transaction_id
     or p_remote_reference is null
     or p_remote_amount is null
     or p_remote_currency is null
     or pg_catalog.lower(coalesce(p_remote_status, '')) not in ('completed', 'successful', 'succeeded') then
    raise exception using errcode = '22023', message = 'Incomplete Tranzak verification data';
  end if;

  select *
    into v_payment
    from public.tranzak_payments
   where transaction_id = p_transaction_id
   for update;

  if not found then
    raise exception using errcode = 'P0002', message = 'Tranzak payment not found';
  end if;

  if p_remote_reference is distinct from v_payment.reference
     or pg_catalog.upper(p_remote_currency) is distinct from v_payment.currency
     or pg_catalog.round(p_remote_amount, 2) is distinct from v_payment.amount then
    raise exception using errcode = '22023', message = 'Tranzak payment details do not match';
  end if;

  if v_payment.credited then
    select available_balance
      into v_balance
      from public.fiat_wallets
     where user_id = v_payment.user_id
       and currency = v_payment.currency;
    return pg_catalog.jsonb_build_object(
      'payment', pg_catalog.to_jsonb(v_payment),
      'already_processed', true,
      'balance', coalesce(v_balance, 0)
    );
  end if;

  v_method := pg_catalog.upper(v_payment.payment_method);

  insert into public.fiat_wallets (user_id, currency, available_balance, locked_balance)
  values (v_payment.user_id, v_payment.currency, 0, 0)
  on conflict (user_id, currency) do nothing;

  update public.fiat_wallets
     set available_balance = available_balance + v_payment.amount,
         last_credit_tx_id = v_payment.transaction_id,
         updated_at = v_now
   where user_id = v_payment.user_id
     and currency = v_payment.currency
  returning available_balance into v_balance;

  update public.tranzak_payments
     set status = 'completed',
         credited = true,
         confirmed_by = pg_catalog.left(coalesce(nullif(p_source, ''), 'tranzak'), 80),
         failure_reason = '',
         updated_at = v_now
   where transaction_id = v_payment.transaction_id
  returning * into v_payment;

  insert into public.wallet_transactions (
    id, user_id, type, title, subtitle, amount_crypto, amount_usd, status,
    tx_hash, network, fee_usd, positive, currency, native_amount,
    reference_code, payment_method, created_at
  ) values (
    'tz_' || v_payment.transaction_id,
    v_payment.user_id,
    'DEPOSIT',
    'Dépôt ' || v_method || ' (Tranzak)',
    'Réf ' || v_payment.reference || ' • Confirmé serveur',
    '+' || pg_catalog.to_char(v_payment.amount, 'FM999999999999990.00') || ' ' || v_payment.currency,
    case when v_payment.currency = 'USD' then v_payment.amount else 0 end,
    'COMPLETED',
    v_payment.transaction_id,
    'TRANZAK_' || v_method,
    0,
    true,
    v_payment.currency,
    v_payment.amount,
    v_payment.reference,
    'TRANZAK_' || v_method,
    v_now
  );

  insert into public.transactions_log (
    id, user_id, transaction_type, amount, currency, status, reference_code,
    payment_method, details, created_at
  ) values (
    'tlog_tz_' || v_payment.transaction_id,
    v_payment.user_id,
    'DEPOT_TRANZAK',
    v_payment.amount,
    v_payment.currency,
    'COMPLETED',
    v_payment.reference,
    'TRANZAK_' || v_method,
    pg_catalog.jsonb_build_object(
      'transaction_id', v_payment.transaction_id,
      'confirmed_by', v_payment.confirmed_by
    ),
    v_now
  );

  insert into public.ledger_entries (
    id, user_id, currency, amount, entry_type, reference_code, details, created_at
  ) values (
    'ledger_tz_' || v_payment.transaction_id,
    v_payment.user_id,
    v_payment.currency,
    v_payment.amount,
    'DEPOSIT',
    v_payment.reference,
    pg_catalog.jsonb_build_object(
      'provider', 'TRANZAK',
      'transaction_id', v_payment.transaction_id,
      'payment_method', v_payment.payment_method
    ),
    v_now
  );

  insert into public.deposits (
    id, user_id, reference_code, user_name, method, raw_method, currency,
    amount, fee_amount, net_amount, recipient_number, beneficiary_name,
    transaction_number, normalized_tx_key, note, status, admin_note,
    provider, credited, created_at, updated_at
  ) values (
    'tz_' || v_payment.transaction_id,
    v_payment.user_id,
    v_payment.reference,
    '',
    v_method,
    v_method,
    v_payment.currency,
    v_payment.amount,
    0,
    v_payment.amount,
    'TRANZAK',
    'ONE WALLET',
    v_payment.transaction_id,
    'TZ_' || v_payment.transaction_id,
    'Dépôt confirmé serveur via Tranzak',
    'APPROVED',
    'Confirmé automatiquement (' || coalesce(p_source, 'tranzak') || ')',
    'TRANZAK',
    true,
    v_now,
    v_now
  );

  return pg_catalog.jsonb_build_object(
    'payment', pg_catalog.to_jsonb(v_payment),
    'already_processed', false,
    'balance', v_balance
  );
end;
$$;

revoke all on function public.confirm_tranzak_payment_once(text, text, text, text, numeric, text, text)
  from public, anon, authenticated;
grant execute on function public.confirm_tranzak_payment_once(text, text, text, text, numeric, text, text)
  to service_role;
