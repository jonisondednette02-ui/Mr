import { createHmac } from "node:crypto";
import { strict as assert } from "node:assert";
import { test } from "node:test";
import { createTranzakHandler } from "./index.ts";

const payment = {
  transaction_id: "tz-test-1",
  reference: "ONE-TEST-1",
  user_id: "user-1",
  amount: "12.50",
  currency: "HTG",
  payment_method: "moncash",
  status: "pending",
  credited: false,
};

// Response shapes below mirror real Tranzak sandbox responses (docs.tranzak.co):
// create = fields at the root; GET = full payment under `data` with a string
// amount; POST /verify = only transaction_id + status under `data`.
function createHarness(overrides = {}, dbPayment = payment, remoteData = {
  transaction_id: "tz-test-1",
  reference: "ONE-TEST-1",
  amount: "12.50",
  currency: "HTG",
  status: "completed",
  payment_method: "moncash",
}, createResponse = null) {
  const calls = [];
  const env = {
    SUPABASE_URL: "https://wallet.supabase.co",
    SUPABASE_ANON_KEY: "anon-test",
    SUPABASE_SERVICE_ROLE_KEY: "service-test",
    TRANZAK_API_KEY: "tk_test_local",
    TRANZAK_WEBHOOK_SECRET: "webhook-secret",
    ...overrides,
  };
  const fetchImpl = async (input, init = {}) => {
    const url = String(input);
    calls.push({ url, init });
    if (url.includes("/auth/v1/user")) {
      return Response.json({ id: "user-1", email: "one@example.test" });
    }
    if (url.endsWith("/api/gateway/v1/payments/tz-test-1/verify")) {
      return Response.json({
        success: true,
        data: {
          transaction_id: "tz-test-1",
          status: "completed",
          verified_at: "2026-12-05T23:33:49.108963Z",
          provider_response: { success: true, status: "completed", reference: "tz-test-1" },
        },
      });
    }
    if (url.endsWith("/api/gateway/v1/payments/tz-test-1")) {
      return Response.json({ success: true, data: remoteData });
    }
    if (url.endsWith("/api/gateway/v1/payments") && init.method === "POST" && createResponse) {
      return Response.json(createResponse, { status: 201 });
    }
    if (url.endsWith("/rest/v1/tranzak_payments") && init.method === "POST") {
      return Response.json([{ ...JSON.parse(init.body), created_at: "now", updated_at: "now" }], { status: 201 });
    }
    if (url.includes("/rest/v1/tranzak_payments?")) {
      return Response.json([dbPayment]);
    }
    if (url.includes("/rest/v1/rpc/confirm_tranzak_payment_once")) {
      return Response.json({
        payment: { ...payment, status: "completed", credited: true },
        already_processed: false,
        balance: 12.5,
      });
    }
    if (url.includes("/rest/v1/")) return new Response(null, { status: 201 });
    throw new Error(`Unexpected request: ${url}`);
  };
  return {
    calls,
    handler: createTranzakHandler({ env: (name) => env[name] || "", fetchImpl }),
  };
}

test("webhook verifies exact raw bytes and re-fetches Tranzak before RPC credit", async () => {
  const { calls, handler } = createHarness();
  const raw = '{\n  "event": "payment.success",\n  "data": {"transaction_id":"tz-test-1"}\n}';
  const signature = createHmac("sha256", "webhook-secret").update(raw).digest("hex");
  const response = await handler(
    new Request("https://edge.test/api/tranzak/webhook", {
      method: "POST",
      headers: { "X-Tranzak-Signature": signature },
      body: raw,
    }),
  );
  assert.equal(response.status, 200);
  assert.equal((await response.json()).status, "completed");
  const remoteIndex = calls.findIndex((call) => call.url.includes("/payments/tz-test-1"));
  const rpcIndex = calls.findIndex((call) => call.url.includes("/rpc/confirm_tranzak_payment_once"));
  assert.ok(remoteIndex >= 0);
  assert.ok(rpcIndex > remoteIndex);
  const rpcBody = JSON.parse(calls[rpcIndex].init.body);
  assert.equal(rpcBody.p_remote_reference, payment.reference);
  assert.equal(rpcBody.p_remote_status, "completed");
  assert.ok(calls[remoteIndex].url.startsWith("https://api.tranzak.co/api/gateway/v1/"));
});

test("app verify button: /verify (status only) is followed by a full re-read, then credited", async () => {
  const { calls, handler } = createHarness({}, { ...payment, status: "processing" });
  const response = await handler(
    new Request("https://edge.test/api/tranzak/payments/tz-test-1/verify", {
      method: "POST",
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 200);
  const body = await response.json();
  assert.equal(body.data.credited, true);
  assert.equal(body.data.status, "completed");
  const verifyIndex = calls.findIndex((call) => call.url.endsWith("/payments/tz-test-1/verify"));
  const getIndex = calls.findIndex((call) => call.url.endsWith("/api/gateway/v1/payments/tz-test-1"));
  const rpcIndex = calls.findIndex((call) => call.url.includes("/rpc/confirm_tranzak_payment_once"));
  assert.ok(verifyIndex >= 0 && getIndex > verifyIndex && rpcIndex > getIndex);
  const rpcBody = JSON.parse(calls[rpcIndex].init.body);
  assert.equal(rpcBody.p_remote_reference, "ONE-TEST-1");
  assert.equal(rpcBody.p_remote_amount, 12.5);
  assert.equal(rpcBody.p_remote_currency, "HTG");
});

test("MonCash USD request is stored with the amount and currency Tranzak actually charges", async () => {
  const createResponse = {
    success: true,
    transaction_id: "tz-test-1",
    amount: "650.00",
    currency: "HTG",
    status: "processing",
    conversion: { original_amount: 5, original_currency: "USD", exchange_rate: 130, charged_amount: 650, charged_currency: "HTG" },
    payment_url: "https://sandbox.moncashbutton.digicelgroup.com/Moncash-middleware/Payment/Redirect?token=test",
    test_mode: true,
    simulated: true,
  };
  const { calls, handler } = createHarness({}, payment, undefined, createResponse);
  const response = await handler(
    new Request("https://edge.test/api/tranzak/payments", {
      method: "POST",
      headers: { Authorization: "Bearer user-access-token", "Content-Type": "application/json" },
      body: JSON.stringify({ amount: 5, currency: "USD", payment_method: "moncash", reference: "ONE-TEST-1" }),
    }),
  );
  assert.equal(response.status, 201);
  const body = await response.json();
  assert.equal(body.data.amount, 650);
  assert.equal(body.data.currency, "HTG");
  assert.equal(body.data.paymentUrl, createResponse.payment_url);
  const insert = calls.find((call) => call.url.endsWith("/rest/v1/tranzak_payments") && call.init.method === "POST");
  const row = JSON.parse(insert.init.body);
  assert.equal(row.amount, 650);
  assert.equal(row.currency, "HTG");
});

test("invalid webhook signatures never fetch or credit a payment", async () => {
  const { calls, handler } = createHarness();
  const response = await handler(
    new Request("https://edge.test/webhook", {
      method: "POST",
      headers: { "X-Tranzak-Signature": "0".repeat(64) },
      body: '{"event":"payment.success"}',
    }),
  );
  assert.equal(response.status, 403);
  assert.equal(calls.length, 0);
});

test("Supabase function-name prefixes still route public health and webhook endpoints", async () => {
  const { calls, handler } = createHarness();
  const healthResponse = await handler(
    new Request("https://edge.test/tranzak/api/tranzak/health"),
  );
  assert.equal(healthResponse.status, 200);

  const webhookResponse = await handler(
    new Request("https://edge.test/tranzak/api/tranzak/webhook", {
      method: "POST",
      body: '{"event":"payment.success"}',
    }),
  );
  assert.equal(webhookResponse.status, 403);
  assert.equal(calls.length, 0);
});

test("remote reference, currency, and amount mismatches cannot reach the credit RPC", async (t) => {
  const badRemotePayments = [
    { transaction_id: "tz-test-1", reference: "OTHER-REF", amount: 12.5, currency: "HTG", status: "SUCCESSFUL" },
    { transaction_id: "tz-test-1", reference: "ONE-TEST-1", amount: 12.5, currency: "USD", status: "SUCCESSFUL" },
    { transaction_id: "tz-test-1", reference: "ONE-TEST-1", amount: 12.51, currency: "HTG", status: "SUCCESSFUL" },
    { transaction_id: "another-tx", reference: "ONE-TEST-1", amount: 12.5, currency: "HTG", status: "SUCCESSFUL" },
  ];
  for (const remoteData of badRemotePayments) {
    await t.test(JSON.stringify(remoteData), async () => {
      const { calls, handler } = createHarness({}, payment, remoteData);
      const raw = '{"event":"payment.success","data":{"transaction_id":"tz-test-1"}}';
      const signature = createHmac("sha256", "webhook-secret").update(raw).digest("hex");
      const response = await handler(
        new Request("https://edge.test/webhook", {
          method: "POST",
          headers: { "X-Tranzak-Signature": signature },
          body: raw,
        }),
      );
      assert.equal(response.status, 409);
      assert.equal(calls.some((call) => call.url.includes("/rpc/confirm_tranzak_payment_once")), false);
    });
  }
});

test("browser return reflects persisted status but never acts as payment proof", async () => {
  const { calls, handler } = createHarness();
  const response = await handler(
    new Request("https://edge.test/return?transaction_id=tz-test-1&reference=ONE-TEST-1"),
  );
  assert.equal(response.status, 200);
  const body = await response.json();
  assert.equal(body.credited, false);
  assert.equal(body.confirmed_by, "pending_verification");
  assert.equal(calls.some((call) => call.url.includes("tranzak.co")), false);
  assert.equal(calls.some((call) => call.url.includes("/rpc/confirm_tranzak_payment_once")), false);
});

test("status routes hide payments not owned by the authenticated user", async () => {
  const { calls, handler } = createHarness({}, { ...payment, user_id: "another-user" });
  const response = await handler(
    new Request("https://edge.test/api/tranzak/status/tz-test-1", {
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 404);
  assert.ok(calls.some((call) => call.url.includes("/auth/v1/user")));
  assert.equal(calls.some((call) => call.url.includes("tranzak.co")), false);
});

test("live API key is used only when TRANZAK_ALLOW_LIVE=true", async () => {
  const { calls, handler } = createHarness({ TRANZAK_API_KEY: "tk_live_allowed", TRANZAK_ALLOW_LIVE: "true" }, { ...payment, status: "processing" });
  const response = await handler(
    new Request("https://edge.test/api/tranzak/payments/tz-test-1/verify", {
      method: "POST",
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 200);
  const remote = calls.find((call) => call.url.includes("tranzak.co"));
  assert.equal(remote.init.headers["X-Api-Key"], "tk_live_allowed");
});

test("live API keys are refused before any Tranzak request", async () => {
  const { calls, handler } = createHarness({ TRANZAK_API_KEY: "tk_live_not-allowed" });
  const response = await handler(
    new Request("https://edge.test/api/tranzak/status/tz-test-1", {
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 503);
  assert.match((await response.json()).error, /TRANZAK_ALLOW_LIVE/);
  assert.equal(calls.some((call) => call.url.includes("tranzak.co")), false);
});
