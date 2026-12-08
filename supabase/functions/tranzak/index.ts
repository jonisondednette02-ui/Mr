// Documented base URL: https://docs.tranzak.co/getting-started/conventions
const GATEWAY_BASE_URL = "https://api.tranzak.co/api/gateway/v1";
const ALLOWED_CURRENCIES = new Set(["HTG", "USD"]);
const ALLOWED_METHODS = new Set(["moncash", "natcash", "card"]);
const SUCCESS_STATUSES = new Set(["completed", "successful", "succeeded"]);
const FAILED_STATUSES = new Set(["failed", "cancelled", "declined", "expired"]);
const MAX_BODY_BYTES = 512 * 1024;

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers":
    "Content-Type, Authorization, X-Tranzak-Signature, X-Tranzak-Event",
  "Cache-Control": "no-store",
};

function jsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
  });
}

function errorResponse(error: unknown): Response {
  const err = error as Error & { statusCode?: number; code?: string };
  const status = Number.isInteger(err?.statusCode) ? err.statusCode! : 500;
  // Errors thrown here with an explicit statusCode carry our own messages
  // (configuration problems, Tranzak HTTP status) and never secrets, so they
  // are shown; unexpected exceptions stay masked.
  const expose = status < 500 || Number.isInteger(err?.statusCode);
  return jsonResponse(status, {
    error: expose ? err.message : "Internal server error",
    ...(err?.code ? { code: err.code } : {}),
  });
}

function envValue(name: string): string {
  return typeof Deno !== "undefined" ? Deno.env.get(name) || "" : "";
}

function normalizePathname(url: URL): string {
  let pathname = url.pathname || "/";
  const functionPrefix = "/functions/v1/tranzak";
  if (pathname === functionPrefix) pathname = "/";
  else if (pathname.startsWith(`${functionPrefix}/`)) {
    pathname = pathname.slice(functionPrefix.length);
  }
  if (pathname === "/tranzakApi") pathname = "/";
  else if (pathname.startsWith("/tranzakApi/")) {
    pathname = pathname.slice("/tranzakApi".length);
  }
  if (pathname === "/tranzak") pathname = "/";
  else if (pathname.startsWith("/tranzak/")) {
    pathname = pathname.slice("/tranzak".length);
  }
  if (pathname.length > 1 && pathname.endsWith("/")) pathname = pathname.slice(0, -1);
  return pathname;
}

function paymentView(row: Record<string, unknown>): Record<string, unknown> {
  return {
    transactionId: row.transaction_id,
    reference: row.reference,
    userId: row.user_id,
    amount: Number(row.amount),
    currency: row.currency,
    paymentMethod: row.payment_method,
    status: row.status,
    credited: row.credited,
    confirmedBy: row.confirmed_by,
    paymentUrl: row.payment_url,
    paymentIntentId: row.payment_intent_id,
    testMode: row.test_mode,
    simulated: row.simulated,
    failureReason: row.failure_reason,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function extractPaymentData(response: any): Record<string, any> {
  return response?.data && typeof response.data === "object"
    ? response.data
    : response || {};
}

function getRemoteTransactionId(data: Record<string, any>): string {
  return String(data.transaction_id || data.request_id || data.requestId || data.id || "");
}

function getRemoteReference(data: Record<string, any>): string {
  return String(
    data.reference ||
      data.mchTransactionRef ||
      data.mch_transaction_ref ||
      data.merchant_reference ||
      "",
  );
}

function getRemoteCurrency(data: Record<string, any>): string {
  return String(data.currency || data.currencyCode || data.currency_code || "").toUpperCase();
}

function assertRemotePaymentMatches(payment: Record<string, any>, data: Record<string, any>) {
  const remoteId = getRemoteTransactionId(data);
  const remoteReference = getRemoteReference(data);
  const remoteCurrency = getRemoteCurrency(data);
  const remoteAmount = Number(data.amount);
  if (remoteId !== String(payment.transaction_id)) {
    throw Object.assign(new Error("Tranzak transaction ID mismatch."), { statusCode: 409 });
  }
  if (!remoteReference || remoteReference !== payment.reference) {
    throw Object.assign(new Error("Tranzak reference mismatch."), { statusCode: 409 });
  }
  if (!remoteCurrency || remoteCurrency !== payment.currency) {
    throw Object.assign(new Error("Tranzak currency mismatch."), { statusCode: 409 });
  }
  if (
    !Number.isFinite(remoteAmount) ||
    Math.round(remoteAmount * 100) !== Math.round(Number(payment.amount) * 100)
  ) {
    throw Object.assign(new Error("Tranzak amount mismatch."), { statusCode: 409 });
  }
}

function normalizeStatus(data: Record<string, any>): string {
  return String(data.status || "").trim().toLowerCase();
}

// Live keys move real money, so they are only accepted when the operator has
// explicitly set TRANZAK_ALLOW_LIVE=true next to the tk_live_ key.
function createTranzakClient(apiKey: string, fetchImpl: typeof fetch, allowLive = false) {
  const key = apiKey.trim();
  const isTest = key.startsWith("tk_test_");
  const isLive = key.startsWith("tk_live_");
  if (!isTest && !(isLive && allowLive)) {
    throw Object.assign(
      new Error(
        isLive
          ? "TRANZAK_API_KEY is a live key: set TRANZAK_ALLOW_LIVE=true to enable real payments."
          : "TRANZAK_API_KEY must start with 'tk_test_' or 'tk_live_'.",
      ),
      { statusCode: 503 },
    );
  }
  async function request(method: string, path: string, body?: unknown) {
    const response = await fetchImpl(`${GATEWAY_BASE_URL}${path}`, {
      method,
      headers: { "X-Api-Key": key, "Content-Type": "application/json" },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
    const text = await response.text();
    let payload: any = {};
    try {
      payload = text ? JSON.parse(text) : {};
    } catch {
      payload = {};
    }
    if (!response.ok) {
      throw Object.assign(new Error(`Tranzak API error (${response.status}).`), {
        statusCode: response.status >= 500 ? 503 : 502,
        code: payload?.code || payload?.error?.code || "tranzak_api_error",
      });
    }
    return payload;
  }
  return {
    createPayment: (body: unknown) => request("POST", "/payments", body),
    getPayment: (id: string) => request("GET", `/payments/${encodeURIComponent(id)}`),
    verifyPayment: (id: string) =>
      request("POST", `/payments/${encodeURIComponent(id)}/verify`),
    listEvents: () => request("GET", "/events"),
  };
}

function toHex(bytes: Uint8Array): string {
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

async function verifyWebhookSignature(
  rawBody: Uint8Array,
  header: string | null,
  secret: string,
): Promise<boolean> {
  if (!header || !secret) return false;
  let signature = header.trim().toLowerCase();
  if (signature.startsWith("sha256=")) signature = signature.slice(7);
  if (!/^[0-9a-f]{64}$/.test(signature)) return false;
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const expected = toHex(new Uint8Array(await crypto.subtle.sign("HMAC", key, rawBody)));
  let diff = 0;
  for (let i = 0; i < expected.length; i += 1) {
    diff |= expected.charCodeAt(i) ^ signature.charCodeAt(i);
  }
  return diff === 0;
}

export function createTranzakHandler(options: {
  env?: (name: string) => string;
  fetchImpl?: typeof fetch;
} = {}) {
  const getEnv = options.env || envValue;
  const fetchImpl = options.fetchImpl || fetch;

  const liveAllowed = () => getEnv("TRANZAK_ALLOW_LIVE").trim().toLowerCase() === "true";

  function requiredEnv(name: string): string {
    const value = getEnv(name).trim();
    if (!value) {
      throw Object.assign(new Error(`Missing server configuration: ${name}.`), {
        statusCode: 503,
      });
    }
    return value;
  }

  function supabaseConfig() {
    const url = requiredEnv("SUPABASE_URL").replace(/\/+$/, "");
    const serviceKey = requiredEnv("SUPABASE_SERVICE_ROLE_KEY");
    return { url, serviceKey };
  }

  async function dbRequest(path: string, init: RequestInit = {}) {
    const { url, serviceKey } = supabaseConfig();
    const headers = new Headers(init.headers);
    headers.set("apikey", serviceKey);
    headers.set("Authorization", `Bearer ${serviceKey}`);
    if (init.body !== undefined) headers.set("Content-Type", "application/json");
    const response = await fetchImpl(`${url}/rest/v1/${path}`, { ...init, headers });
    const text = await response.text();
    if (!response.ok) {
      throw Object.assign(new Error("Supabase database request failed."), {
        statusCode: 502,
        code: "supabase_request_failed",
      });
    }
    if (!text) return null;
    try {
      return JSON.parse(text);
    } catch {
      return text;
    }
  }

  async function verifyUser(request: Request) {
    const authorization = request.headers.get("authorization") || "";
    const match = /^Bearer\s+(.+)$/i.exec(authorization);
    if (!match) {
      throw Object.assign(new Error("Missing Bearer authentication token."), {
        statusCode: 401,
      });
    }
    const token = match[1].trim();
    if (!token) {
      throw Object.assign(new Error("Missing Bearer authentication token."), {
        statusCode: 401,
      });
    }
    const { url } = supabaseConfig();
    const anonKey = requiredEnv("SUPABASE_ANON_KEY");
    const response = await fetchImpl(`${url}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: `Bearer ${token}` },
    });
    if (!response.ok) {
      throw Object.assign(new Error("Invalid or expired Supabase access token."), {
        statusCode: 401,
      });
    }
    const user = await response.json();
    if (!user?.id) {
      throw Object.assign(new Error("Invalid Supabase user."), { statusCode: 401 });
    }
    return { id: String(user.id), email: String(user.email || ""), name: String(user.user_metadata?.full_name || user.user_metadata?.name || "") };
  }

  async function getPayment(transactionId: string) {
    const rows = await dbRequest(
      `tranzak_payments?transaction_id=eq.${encodeURIComponent(transactionId)}&select=*`,
    );
    return Array.isArray(rows) && rows.length ? rows[0] : null;
  }

  async function getBalance(userId: string, currency: string): Promise<number> {
    const rows = await dbRequest(
      `fiat_wallets?user_id=eq.${encodeURIComponent(userId)}&currency=eq.${encodeURIComponent(currency)}&select=available_balance`,
    );
    return Array.isArray(rows) && rows.length ? Number(rows[0].available_balance || 0) : 0;
  }

  async function markFailed(payment: Record<string, any>, reason: string) {
    const updated = await dbRequest(
      `tranzak_payments?transaction_id=eq.${encodeURIComponent(payment.transaction_id)}&credited=eq.false`,
      {
        method: "PATCH",
        headers: { Prefer: "return=representation" },
        body: JSON.stringify({
          status: "failed",
          failure_reason: String(reason || "payment_failed").slice(0, 200),
          updated_at: new Date().toISOString(),
        }),
      },
    );
    if (Array.isArray(updated) && updated.length) return updated[0];
    return (await getPayment(String(payment.transaction_id))) || payment;
  }

  async function confirmOnce(
    payment: Record<string, any>,
    source: string,
    remoteData: Record<string, any>,
  ) {
    assertRemotePaymentMatches(payment, remoteData);
    const result = await dbRequest("rpc/confirm_tranzak_payment_once", {
      method: "POST",
      body: JSON.stringify({
        p_transaction_id: payment.transaction_id,
        p_source: source,
        p_remote_transaction_id: getRemoteTransactionId(remoteData),
        p_remote_reference: getRemoteReference(remoteData),
        p_remote_amount: Number(remoteData.amount),
        p_remote_currency: getRemoteCurrency(remoteData),
        p_remote_status: normalizeStatus(remoteData),
      }),
    });
    return {
      payment: result?.payment || payment,
      balance: Number(result?.balance || 0),
      alreadyProcessed: Boolean(result?.already_processed),
    };
  }

  async function reconcile(payment: Record<string, any>, data: Record<string, any>, source: string) {
    assertRemotePaymentMatches(payment, data);
    const status = normalizeStatus(data);
    if (SUCCESS_STATUSES.has(status)) return confirmOnce(payment, source, data);
    if (FAILED_STATUSES.has(status)) {
      const failed = await markFailed(payment, data.failure_reason || status);
      return {
        payment: failed,
        balance: await getBalance(String(payment.user_id), String(payment.currency)),
        alreadyProcessed: false,
      };
    }
    return {
      payment,
      balance: await getBalance(String(payment.user_id), String(payment.currency)),
      alreadyProcessed: false,
    };
  }

  async function fetchRemotePayment(transactionId: string, verify = false) {
    const client = createTranzakClient(requiredEnv("TRANZAK_API_KEY"), fetchImpl, liveAllowed());
    if (verify) {
      // /verify refreshes the status with the provider but returns only
      // transaction_id + status (no reference/amount/currency), so the full
      // payment is re-read afterwards and only that record is reconciled.
      await client.verifyPayment(transactionId);
    }
    return extractPaymentData(await client.getPayment(transactionId));
  }

  return async function handle(request: Request): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    const url = new URL(request.url);
    const pathname = normalizePathname(url);
    const method = request.method.toUpperCase();

    try {
      if (
        method === "GET" &&
        (pathname === "/" || pathname === "/health" || pathname === "/api/tranzak/health")
      ) {
        return jsonResponse(200, {
          ok: true,
          service: "tranzakApi",
          backend: "supabase_edge_function",
        });
      }

      if (
        method === "POST" &&
        (pathname === "/api/tranzak/webhook" || pathname === "/webhook")
      ) {
        const rawBody = new Uint8Array(await request.arrayBuffer());
        if (rawBody.byteLength > MAX_BODY_BYTES) {
          return jsonResponse(413, { error: "Payload too large" });
        }
        const signatureValid = await verifyWebhookSignature(
          rawBody,
          request.headers.get("x-tranzak-signature"),
          requiredEnv("TRANZAK_WEBHOOK_SECRET"),
        );
        if (!signatureValid) return jsonResponse(403, { error: "Invalid webhook signature" });
        let event: any;
        try {
          event = JSON.parse(new TextDecoder().decode(rawBody));
        } catch {
          return jsonResponse(400, { error: "Malformed JSON payload" });
        }
        const eventName = String(
          event?.event || event?.eventType || request.headers.get("x-tranzak-event") || "",
        ).toLowerCase();
        const eventData = event?.data || event?.resource || {};
        const transactionId = String(
          eventData.transaction_id || eventData.requestId || eventData.request_id || "",
        );
        if (!transactionId) return jsonResponse(400, { error: "Missing transaction_id in webhook" });
        const payment = await getPayment(transactionId);
        if (!payment) {
          return jsonResponse(200, { received: true, ignored: true, reason: "unknown_transaction" });
        }
        const remoteData = await fetchRemotePayment(transactionId);
        const reconciled = await reconcile(payment, remoteData, "signed_webhook");
        const eventKey = `${transactionId}:${eventName || "unknown"}`;
        await dbRequest("tranzak_webhook_events?on_conflict=event_key", {
          method: "POST",
          headers: { Prefer: "resolution=ignore-duplicates,return=minimal" },
          body: JSON.stringify({
            event_key: eventKey,
            transaction_id: transactionId,
            event_name: eventName || "unknown",
          }),
        });
        return jsonResponse(200, {
          received: true,
          idempotent: reconciled.alreadyProcessed || Boolean(payment.credited),
          status: (reconciled.payment as any)?.status || payment.status,
        });
      }

      if (
        method === "GET" &&
        ["/api/tranzak/return", "/return", "/api/tranzak/cancel", "/cancel"].includes(pathname)
      ) {
        if (pathname.endsWith("/cancel")) {
          return jsonResponse(200, {
            status: "cancelled",
            credited: false,
            message: "Paiement annulé. Aucun montant n'a été crédité.",
          });
        }
        const transactionId = url.searchParams.get("transaction_id") || "";
        if (!transactionId) return jsonResponse(400, { error: "Missing transaction_id" });
        const payment = await getPayment(transactionId);
        if (!payment) return jsonResponse(404, { error: "Payment not found" });
        const reference = url.searchParams.get("reference");
        const amount = url.searchParams.get("amount");
        const currency = url.searchParams.get("currency");
        if (reference && reference !== payment.reference) {
          return jsonResponse(400, { error: "Return reference mismatch" });
        }
        if (amount !== null && (!Number.isFinite(Number(amount)) || Math.abs(Number(amount) - Number(payment.amount)) > 0.01)) {
          return jsonResponse(400, { error: "Return amount tampered or invalid" });
        }
        if (currency && currency.toUpperCase() !== payment.currency) {
          return jsonResponse(400, { error: "Return currency mismatch" });
        }
        const status = String(payment.status);
        return jsonResponse(200, {
          transaction_id: payment.transaction_id,
          reference: payment.reference,
          status,
          credited: Boolean(payment.credited),
          confirmed_by: payment.credited ? "server_api" : "pending_verification",
          message: payment.credited
            ? "Paiement confirmé par le serveur Tranzak."
            : status === "failed"
            ? "Le paiement a échoué."
            : "Vérification en cours auprès du serveur...",
        });
      }

      const user = await verifyUser(request);
      const client = () => createTranzakClient(requiredEnv("TRANZAK_API_KEY"), fetchImpl, liveAllowed());

      if (
        method === "POST" &&
        ["/api/tranzak/payments", "/api/tranzak/deposit", "/payments", "/deposit"].includes(pathname)
      ) {
        const rawBody = new Uint8Array(await request.arrayBuffer());
        if (rawBody.byteLength > MAX_BODY_BYTES) return jsonResponse(413, { error: "Payload too large" });
        let body: any;
        try {
          body = rawBody.byteLength ? JSON.parse(new TextDecoder().decode(rawBody)) : {};
        } catch {
          return jsonResponse(400, { error: "Invalid JSON body" });
        }
        const requestedAmount = Number(body?.amount);
        const amount = Math.round(requestedAmount * 100) / 100;
        const currency = String(body?.currency || "HTG").toUpperCase();
        const paymentMethod = String(body?.payment_method || "moncash").toLowerCase();
        const reference = String(
          body?.reference || `ONE-${crypto.randomUUID().slice(0, 8).toUpperCase()}`,
        ).trim();
        if (!Number.isFinite(requestedAmount) || amount <= 0 || amount > 500000) {
          return jsonResponse(400, { error: "Invalid payment amount." });
        }
        if (!ALLOWED_CURRENCIES.has(currency)) return jsonResponse(400, { error: "Unsupported currency." });
        if (!ALLOWED_METHODS.has(paymentMethod)) {
          return jsonResponse(400, { error: "Unsupported payment_method." });
        }
        if (!/^[a-zA-Z0-9_-]{4,64}$/.test(reference)) {
          return jsonResponse(400, { error: "Invalid payment reference format." });
        }
        const { url: supabaseUrl } = supabaseConfig();
        const returnBase = `${supabaseUrl}/functions/v1/tranzak/api/tranzak`;
        const tranzakResponse = await client().createPayment({
          amount,
          currency,
          payment_method: paymentMethod,
          customer_name: String(body?.customer_name || user.name || "Utilisateur ONE").trim(),
          ...(body?.customer_email || user.email
            ? { customer_email: String(body?.customer_email || user.email).trim() }
            : {}),
          ...(body?.customer_phone ? { customer_phone: String(body.customer_phone).trim() } : {}),
          reference,
          description: String(body?.description || `Dépôt ONE WALLET ${reference}`).trim(),
          return_url: `${returnBase}/return?reference=${encodeURIComponent(reference)}`,
          cancel_url: `${returnBase}/cancel`,
          metadata: { user_id: user.id, reference },
        });
        const data = extractPaymentData(tranzakResponse);
        const transactionId = getRemoteTransactionId(data);
        if (!transactionId) {
          return jsonResponse(502, { error: "Tranzak did not return transaction_id." });
        }
        // Tranzak charges MonCash/NatCash in HTG and converts USD requests, so
        // the record must hold what is actually charged (e.g. 5 USD -> 650 HTG).
        const chargedAmount = data.amount === undefined
          ? amount
          : Math.round(Number(data.amount) * 100) / 100;
        const chargedCurrency = data.currency === undefined
          ? currency
          : String(data.currency).toUpperCase();
        if (!Number.isFinite(chargedAmount) || chargedAmount <= 0 || !ALLOWED_CURRENCIES.has(chargedCurrency)) {
          return jsonResponse(502, { error: "Tranzak returned an invalid charged amount or currency." });
        }
        const savedRows = await dbRequest("tranzak_payments", {
          method: "POST",
          headers: { Prefer: "return=representation" },
          body: JSON.stringify({
            transaction_id: transactionId,
            reference,
            user_id: user.id,
            amount: chargedAmount,
            currency: chargedCurrency,
            payment_method: paymentMethod,
            status: "pending",
            credited: false,
            payment_url: data.payment_url || data.links?.paymentAuthUrl || data.paymentAuthUrl || null,
            payment_intent_id: data.payment_intent_id || null,
            test_mode: typeof data.test_mode === "boolean"
              ? data.test_mode
              : !requiredEnv("TRANZAK_API_KEY").startsWith("tk_live_"),
            simulated: Boolean(data.simulated),
          }),
        });
        const saved = Array.isArray(savedRows) ? savedRows[0] : null;
        if (!saved) throw Object.assign(new Error("Unable to save pending Tranzak payment."), { statusCode: 502 });
        return jsonResponse(201, { success: true, data: paymentView(saved) });
      }

      if (method === "GET" && ["/api/tranzak/payments", "/payments"].includes(pathname)) {
        const rows = await dbRequest(
          `tranzak_payments?user_id=eq.${encodeURIComponent(user.id)}&select=*&order=updated_at.desc&limit=50`,
        );
        return jsonResponse(200, {
          success: true,
          data: (Array.isArray(rows) ? rows : []).map(paymentView),
          balances: {
            HTG: await getBalance(user.id, "HTG"),
            USD: await getBalance(user.id, "USD"),
          },
        });
      }

      const verifyMatch = /^\/(?:api\/tranzak\/)?(?:payments|status)\/([^/]+)(\/verify)?$/.exec(pathname);
      if (verifyMatch && (method === "GET" || (method === "POST" && verifyMatch[2]))) {
        let transactionId: string;
        try {
          transactionId = decodeURIComponent(verifyMatch[1]);
        } catch {
          return jsonResponse(400, { error: "Invalid transaction ID." });
        }
        const payment = await getPayment(transactionId);
        if (!payment || payment.user_id !== user.id) return jsonResponse(404, { error: "Payment not found" });
        const remoteData = await fetchRemotePayment(transactionId, method === "POST");
        const reconciled = await reconcile(payment, remoteData, method === "POST" ? "api_verify" : "api_get");
        return jsonResponse(200, {
          success: true,
          data: paymentView(reconciled.payment as Record<string, unknown>),
          balance: reconciled.balance,
          ...(method === "POST" ? { idempotent: reconciled.alreadyProcessed } : {}),
        });
      }

      if (method === "POST" && pathname === "/api/tranzak/events/sync") {
        const feed = await client().listEvents();
        const events = Array.isArray(feed?.data) ? feed.data : [];
        let processedCount = 0;
        for (const event of events) {
          const eventData = event?.data || {};
          const transactionId = String(
            eventData.transaction_id || eventData.requestId || eventData.request_id || "",
          );
          if (!transactionId) continue;
          const payment = await getPayment(transactionId);
          if (!payment || payment.user_id !== user.id) continue;
          const remoteData = await fetchRemotePayment(transactionId);
          const before = Boolean(payment.credited);
          const reconciled = await reconcile(payment, remoteData, "sandbox_events_feed");
          if (!before && (reconciled.payment as any)?.credited) processedCount += 1;
        }
        return jsonResponse(200, { success: true, processedCount });
      }

      return jsonResponse(404, { error: "Route not found" });
    } catch (error) {
      return errorResponse(error);
    }
  };
}

if (import.meta.main) {
  Deno.serve(createTranzakHandler());
}
