"use strict";

const assert = require("node:assert/strict");
const http = require("node:http");
const {
  assertValidTestApiKey,
  assertValidWebhookSecret,
  computeTranzakSignature,
  createTranzakClient,
} = require("./tranzak-core");
const {
  createFirebaseTranzakHandler,
  createInMemoryTranzakStore,
} = require("./tranzak-handler");

const apiKey = assertValidTestApiKey(process.env.TRANZAK_API_KEY);
const webhookSecret = assertValidWebhookSecret(process.env.TRANZAK_WEBHOOK_SECRET);
const client = createTranzakClient({ apiKey: () => apiKey });
const store = createInMemoryTranzakStore();

const handler = createFirebaseTranzakHandler({
  getApiKey: () => apiKey,
  getWebhookSecret: () => webhookSecret,
  store,
  tranzakClient: client,
  verifyBearerToken: async () => ({
    uid: "live_sandbox_user",
    email: "sandbox@onewallet.test",
    name: "Sandbox Tester",
  }),
});

(async () => {
  const server = http.createServer(handler);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const localBase = `http://127.0.0.1:${port}`;

  try {
    console.log("1. Scenario MonCash checkout + server /verify...");
    const mcCreateRes = await fetch(`${localBase}/api/tranzak/payments`, {
      method: "POST",
      headers: {
        Authorization: "Bearer sandbox",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: 150,
        currency: "HTG",
        payment_method: "moncash",
        customer_name: "Sandbox Tester",
        reference: `LIVE-MC-${Date.now()}`,
      }),
    });
    assert.equal(mcCreateRes.status, 201);
    const mcCreated = await mcCreateRes.json();

    const mcVerifyRes = await fetch(
      `${localBase}/api/tranzak/payments/${encodeURIComponent(mcCreated.data.transactionId)}/verify`,
      {
        method: "POST",
        headers: { Authorization: "Bearer sandbox" },
      }
    );
    assert.equal(mcVerifyRes.status, 200);
    const mcVerified = await mcVerifyRes.json();
    console.log(`   MonCash status=${mcVerified.data.status}, credited=${mcVerified.data.credited}`);

    console.log("2. Scenario MonCash & NatCash amount=1 failure...");
    for (const pm of ["moncash", "natcash"]) {
      const failRes = await fetch(`${localBase}/api/tranzak/payments`, {
        method: "POST",
        headers: {
          Authorization: "Bearer sandbox",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          amount: 1,
          currency: "HTG",
          payment_method: pm,
          customer_name: "Sandbox Tester",
          reference: `LIVE-FAIL-${pm.toUpperCase()}-${Date.now()}`,
        }),
      });
      assert.equal(failRes.status, 400);
    }

    console.log("3. Scenario NatCash 250 HTG checkout...");
    const ncCreateRes = await fetch(`${localBase}/api/tranzak/payments`, {
      method: "POST",
      headers: {
        Authorization: "Bearer sandbox",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: 250,
        currency: "HTG",
        payment_method: "natcash",
        customer_name: "Sandbox Tester",
        reference: `LIVE-NC-${Date.now()}`,
      }),
    });
    assert.equal(ncCreateRes.status, 201);

    console.log("4. Scenario Card checkout...");
    const cardRes = await fetch(`${localBase}/api/tranzak/payments`, {
      method: "POST",
      headers: {
        Authorization: "Bearer sandbox",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: 25,
        currency: "USD",
        payment_method: "card",
        customer_name: "Sandbox Tester",
        reference: `LIVE-CARD-${Date.now()}`,
      }),
    });
    assert.equal(cardRes.status, 201);
    const cardBody = await cardRes.json();

    console.log("5. Scenario GET /events & HMAC-SHA256 webhook verification...");
    await client.listEvents();
    const sampleWebhook = JSON.stringify({
      event: "payment.success",
      timestamp: Math.floor(Date.now() / 1000),
      data: {
        transaction_id: cardBody.data.transactionId,
        amount: "25.00",
        currency: "USD",
        status: "completed",
        payment_method: "card",
        reference: cardBody.data.reference,
      },
    });
    const validSig = computeTranzakSignature(Buffer.from(sampleWebhook, "utf8"), webhookSecret);

    const badSigRes = await fetch(`${localBase}/api/tranzak/webhook`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Tranzak-Signature": validSig,
      },
      body: sampleWebhook.replace('"25.00"', '"9999.00"'),
    });
    assert.equal(badSigRes.status, 403);

    const okSigRes = await fetch(`${localBase}/api/tranzak/webhook`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Tranzak-Signature": validSig,
      },
      body: sampleWebhook,
    });
    assert.equal(okSigRes.status, 200);
    console.log("ALL LIVE SANDBOX SCENARIOS PASSED.");
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
})();
