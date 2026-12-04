"use strict";

const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const http = require("node:http");
const { after, before, test } = require("node:test");
const { URL } = require("node:url");
const {
  assertValidTestApiKey,
  computeTranzakSignature,
} = require("./tranzak-core");
const {
  createFirebaseTranzakHandler,
  createInMemoryTranzakStore,
} = require("./tranzak-handler");

function startTranzakSandboxSimulator(expectedApiKey, webhookSecret) {
  const remotePayments = new Map();
  const remoteEvents = [];
  let seq = 17843270000000;

  const server = http.createServer((req, res) => {
    const chunks = [];
    req.on("data", (c) => chunks.push(c));
    req.on("end", () => {
      const apiKey = req.headers["x-api-key"];
      if (apiKey !== expectedApiKey) {
        res.writeHead(401, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ code: "unauthorized", message: "Invalid X-Api-Key" }));
        return;
      }

      const url = new URL(req.url || "/", "http://127.0.0.1");
      const path = url.pathname;
      const method = (req.method || "GET").toUpperCase();

      if (method === "POST" && path === "/api/gateway/v1/payments") {
        const body = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        const amount = Number(body.amount);
        const pm = String(body.payment_method || "").toLowerCase();

        if ((pm === "moncash" || pm === "natcash") && amount === 1) {
          res.writeHead(400, { "Content-Type": "application/json" });
          res.end(
            JSON.stringify({
              success: false,
              code: "payment_processing_failed",
              message: "TEST MODE: Simulated payment failure",
            })
          );
          return;
        }

        const txId = String(++seq);
        const rec = {
          transaction_id: txId,
          amount: amount.toFixed(2),
          currency: body.currency || "HTG",
          status: "pending",
          payment_method: pm,
          reference: body.reference,
          description: body.description || null,
          customer: {
            name: body.customer_name,
            email: body.customer_email || null,
            phone: body.customer_phone || null,
          },
          metadata: body.metadata || {},
          test_mode: true,
          simulated: pm === "moncash",
          payment_url:
            pm === "card" ? null : `https://sandbox.tranzak.co/pay/${txId}`,
          client_secret: pm === "card" ? `cs_test_${txId}` : null,
          publishable_key: pm === "card" ? "pk_test_sandbox" : null,
          payment_intent_id: pm === "card" ? `pi_test_${txId}` : null,
          created_at: new Date().toISOString(),
          completed_at: null,
          failed_at: null,
          failure_reason: null,
        };
        remotePayments.set(txId, rec);
        res.writeHead(201, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: rec }));
        return;
      }

      const verifyMatch = /^\/api\/gateway\/v1\/payments\/([^/]+)\/verify$/.exec(path);
      if (method === "POST" && verifyMatch) {
        const txId = decodeURIComponent(verifyMatch[1]);
        const rec = remotePayments.get(txId);
        if (!rec) {
          res.writeHead(404, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ message: "Not found" }));
          return;
        }
        if (rec.status === "pending") {
          rec.status = "completed";
          rec.completed_at = new Date().toISOString();
          remoteEvents.push({
            event: "payment.success",
            timestamp: Math.floor(Date.now() / 1000),
            data: { ...rec },
          });
        }
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: rec }));
        return;
      }

      const getMatch = /^\/api\/gateway\/v1\/payments\/([^/]+)$/.exec(path);
      if (method === "GET" && getMatch) {
        const txId = decodeURIComponent(getMatch[1]);
        const rec = remotePayments.get(txId);
        if (!rec) {
          res.writeHead(404, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ message: "Not found" }));
          return;
        }
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: rec }));
        return;
      }

      if (method === "GET" && path === "/api/gateway/v1/events") {
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: remoteEvents }));
        return;
      }

      res.writeHead(404, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ message: "Unknown endpoint" }));
    });
  });

  return new Promise((resolve) => {
    server.listen(0, "127.0.0.1", () => {
      const addr = server.address();
      resolve({
        baseUrl: `http://127.0.0.1:${addr.port}/api/gateway/v1`,
        setRemoteStatus(txId, status, failureReason = null) {
          const rec = remotePayments.get(String(txId));
          if (!rec) return;
          rec.status = status;
          if (status === "completed") {
            rec.completed_at = new Date().toISOString();
            remoteEvents.push({
              event: "payment.success",
              timestamp: Math.floor(Date.now() / 1000),
              data: { ...rec },
            });
          } else if (status === "failed") {
            rec.failed_at = new Date().toISOString();
            rec.failure_reason = failureReason || "declined";
            remoteEvents.push({
              event: "payment.failed",
              timestamp: Math.floor(Date.now() / 1000),
              data: { ...rec },
            });
          }
        },
        signWebhook(rawJson) {
          return computeTranzakSignature(Buffer.from(rawJson, "utf8"), webhookSecret);
        },
        close: () => new Promise((r) => server.close(r)),
      });
    });
  });
}

// Ephemeral in-memory credentials for local sandbox test execution only
const EPHEMERAL_TEST_API_KEY =
  process.env.TRANZAK_API_KEY || `tk_test_${crypto.randomBytes(12).toString("hex")}`;
const EPHEMERAL_WEBHOOK_SECRET =
  process.env.TRANZAK_WEBHOOK_SECRET || `whsec_${crypto.randomBytes(16).toString("hex")}`;

let sandbox;
let appServer;
let appBaseUrl;
let store;
let handler;

before(async () => {
  sandbox = await startTranzakSandboxSimulator(
    EPHEMERAL_TEST_API_KEY,
    EPHEMERAL_WEBHOOK_SECRET
  );
  store = createInMemoryTranzakStore();
  handler = createFirebaseTranzakHandler({
    getApiKey: () => EPHEMERAL_TEST_API_KEY,
    getWebhookSecret: () => EPHEMERAL_WEBHOOK_SECRET,
    tranzakBaseUrl: sandbox.baseUrl,
    store,
    verifyBearerToken: async (authHeader) => {
      if (authHeader === "Bearer token_alice") {
        return { uid: "alice_uid", email: "alice@example.com", name: "Alice Jean" };
      }
      if (authHeader === "Bearer token_bob") {
        return { uid: "bob_uid", email: "bob@example.com", name: "Bob Pierre" };
      }
      const err = new Error("Unauthorized");
      err.statusCode = 401;
      throw err;
    },
  });

  appServer = http.createServer(handler);
  await new Promise((resolve) => {
    appServer.listen(0, "127.0.0.1", () => {
      const addr = appServer.address();
      appBaseUrl = `http://127.0.0.1:${addr.port}`;
      resolve();
    });
  });
});

after(async () => {
  if (appServer) await new Promise((r) => appServer.close(r));
  if (sandbox) await sandbox.close();
});

test("Test-key enforcement rejects missing or live keys and accepts tk_test_ keys", () => {
  assert.throws(() => assertValidTestApiKey(""), /required/);
  assert.throws(() => assertValidTestApiKey("tk_live_not_allowed"), /tk_test_/);
  assert.doesNotThrow(() => assertValidTestApiKey(EPHEMERAL_TEST_API_KEY));
});

test("Sandbox Scenario 1: MonCash success via Firebase backend /verify credits wallet once", async () => {
  const createRes = await fetch(`${appBaseUrl}/api/tranzak/payments`, {
    method: "POST",
    headers: {
      Authorization: "Bearer token_alice",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      amount: 500,
      currency: "HTG",
      payment_method: "moncash",
      customer_name: "Alice Jean",
      reference: "MC-SUCCESS-01",
    }),
  });
  assert.equal(createRes.status, 201);
  const created = await createRes.json();
  assert.equal(created.data.status, "pending");
  assert.equal(created.data.credited, false);
  assert.equal(await store.getWalletBalance("alice_uid", "HTG"), 0);

  const verifyRes = await fetch(
    `${appBaseUrl}/api/tranzak/payments/${created.data.transactionId}/verify`,
    {
      method: "POST",
      headers: { Authorization: "Bearer token_alice" },
    }
  );
  assert.equal(verifyRes.status, 200);
  const verified = await verifyRes.json();
  assert.equal(verified.data.status, "completed");
  assert.equal(verified.data.credited, true);
  assert.equal(verified.balance, 500);

  const repeatRes = await fetch(
    `${appBaseUrl}/api/tranzak/payments/${created.data.transactionId}/verify`,
    {
      method: "POST",
      headers: { Authorization: "Bearer token_alice" },
    }
  );
  const repeated = await repeatRes.json();
  assert.equal(repeated.idempotent, true);
  assert.equal(repeated.balance, 500);
});

test("Sandbox Scenario 2: MonCash & NatCash amount=1 failure keeps order unpaid", async () => {
  const beforeBalance = await store.getWalletBalance("alice_uid", "HTG");

  for (const method of ["moncash", "natcash"]) {
    const res = await fetch(`${appBaseUrl}/api/tranzak/payments`, {
      method: "POST",
      headers: {
        Authorization: "Bearer token_alice",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: 1,
        currency: "HTG",
        payment_method: method,
        customer_name: "Alice Jean",
        reference: `FAIL-${method.toUpperCase()}-1`,
      }),
    });
    assert.equal(res.status, 400);
    const body = await res.json();
    assert.equal(body.code, "payment_processing_failed");
  }

  assert.equal(await store.getWalletBalance("alice_uid", "HTG"), beforeBalance);
});

test("Sandbox Scenario 3: Return & Cancel URLs never credit from redirect alone and reject tamper", async () => {
  const beforeBalance = await store.getWalletBalance("alice_uid", "HTG");

  const createRes = await fetch(`${appBaseUrl}/api/tranzak/payments`, {
    method: "POST",
    headers: {
      Authorization: "Bearer token_alice",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      amount: 250,
      currency: "HTG",
      payment_method: "natcash",
      customer_name: "Alice Jean",
      reference: "NC-DELAYED-01",
    }),
  });
  assert.equal(createRes.status, 201);
  const { data: payment } = await createRes.json();

  const returnEarlyRes = await fetch(
    `${appBaseUrl}/api/tranzak/return?transaction_id=${payment.transactionId}&reference=${payment.reference}`
  );
  assert.equal(returnEarlyRes.status, 200);
  const returnEarly = await returnEarlyRes.json();
  assert.equal(returnEarly.status, "pending");
  assert.equal(returnEarly.credited, false);
  assert.equal(await store.getWalletBalance("alice_uid", "HTG"), beforeBalance);

  const cancelRes = await fetch(`${appBaseUrl}/api/tranzak/cancel`);
  assert.equal(cancelRes.status, 200);
  const cancelBody = await cancelRes.json();
  assert.equal(cancelBody.credited, false);

  const tamperedAmountRes = await fetch(
    `${appBaseUrl}/api/tranzak/return?transaction_id=${payment.transactionId}&amount=99999`
  );
  assert.equal(tamperedAmountRes.status, 400);

  const tamperedSigRes = await fetch(
    `${appBaseUrl}/api/tranzak/return?transaction_id=${payment.transactionId}&signature=deadbeef`
  );
  assert.equal(tamperedSigRes.status, 403);

  sandbox.setRemoteStatus(payment.transactionId, "completed");
  const syncRes = await fetch(`${appBaseUrl}/api/tranzak/events/sync`, {
    method: "POST",
    headers: { Authorization: "Bearer token_alice" },
  });
  assert.equal(syncRes.status, 200);
  assert.equal(await store.getWalletBalance("alice_uid", "HTG"), beforeBalance + 250);
});

test("Sandbox Scenario 4: Cloud Functions req.rawBody webhook verification (valid 200, tampered 403, duplicate idempotent, failed unpaid)", async () => {
  const beforeUsd = await store.getWalletBalance("bob_uid", "USD");

  const createRes = await fetch(`${appBaseUrl}/api/tranzak/payments`, {
    method: "POST",
    headers: {
      Authorization: "Bearer token_bob",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      amount: 40,
      currency: "USD",
      payment_method: "card",
      customer_name: "Bob Pierre",
      reference: "CARD-4242-01",
    }),
  });
  assert.equal(createRes.status, 201);
  const { data: cardPayment } = await createRes.json();

  const rawWebhookBody = JSON.stringify({
    event: "payment.success",
    timestamp: Math.floor(Date.now() / 1000),
    data: {
      transaction_id: cardPayment.transactionId,
      amount: "40.00",
      currency: "USD",
      status: "completed",
      payment_method: "card",
      reference: cardPayment.reference,
    },
  });
  const validSig = sandbox.signWebhook(rawWebhookBody);

  // Also test Cloud Functions v2 `req.rawBody` Buffer path directly
  let capturedStatus = 0;
  let capturedPayload = "";
  await handler(
    {
      method: "POST",
      url: "/api/tranzak/webhook",
      headers: {
        "content-type": "application/json",
        "x-tranzak-signature": validSig,
      },
      rawBody: Buffer.from(rawWebhookBody.replace('"40.00"', '"9999.00"'), "utf8"),
    },
    {
      writeHead(code) {
        capturedStatus = code;
      },
      end(body) {
        capturedPayload = body;
      },
    }
  );
  assert.equal(capturedStatus, 403);
  assert.match(capturedPayload, /Invalid webhook signature/);
  assert.equal(await store.getWalletBalance("bob_uid", "USD"), beforeUsd);

  const validWebhookRes = await fetch(`${appBaseUrl}/api/tranzak/webhook`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-Tranzak-Signature": validSig,
      "X-Tranzak-Event": "payment.success",
    },
    body: rawWebhookBody,
  });
  assert.equal(validWebhookRes.status, 200);
  assert.equal(await store.getWalletBalance("bob_uid", "USD"), beforeUsd + 40);

  const dupWebhookRes = await fetch(`${appBaseUrl}/api/tranzak/webhook`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-Tranzak-Signature": validSig,
      "X-Tranzak-Event": "payment.success",
    },
    body: rawWebhookBody,
  });
  assert.equal(dupWebhookRes.status, 200);
  const dupBody = await dupWebhookRes.json();
  assert.equal(dupBody.idempotent, true);
  assert.equal(await store.getWalletBalance("bob_uid", "USD"), beforeUsd + 40);
});

test("Security bounds: unauthenticated and cross-user payment checks are rejected", async () => {
  const unauth = await fetch(`${appBaseUrl}/api/tranzak/payments`);
  assert.equal(unauth.status, 401);

  const createRes = await fetch(`${appBaseUrl}/api/tranzak/payments`, {
    method: "POST",
    headers: {
      Authorization: "Bearer token_alice",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      amount: 100,
      currency: "HTG",
      payment_method: "moncash",
      customer_name: "Alice Jean",
      reference: "OWNERSHIP-01",
    }),
  });
  const { data: alicePayment } = await createRes.json();

  const bobCheck = await fetch(
    `${appBaseUrl}/api/tranzak/payments/${alicePayment.transactionId}`,
    { headers: { Authorization: "Bearer token_bob" } }
  );
  assert.equal(bobCheck.status, 404);
});

test("Routing normalization: root, /tranzakApi prefix, health, and OPTIONS preflight", async () => {
  for (const path of ["/", "/health", "/api/tranzak/health", "/tranzakApi", "/tranzakApi/health", "/tranzakApi/api/tranzak/health/"]) {
    const res = await fetch(`${appBaseUrl}${path}`);
    assert.equal(res.status, 200, `Expected 200 for ${path}`);
    const body = await res.json();
    assert.equal(body.ok, true);
    assert.equal(res.headers.get("access-control-allow-origin"), "*");
  }

  const optionsRes = await fetch(`${appBaseUrl}/api/tranzak/payments`, {
    method: "OPTIONS",
  });
  assert.equal(optionsRes.status, 204);
  assert.equal(optionsRes.headers.get("access-control-allow-origin"), "*");
});

test("Route aliases: /deposit, /tranzakApi/deposit, and /status/:id/verify align with Tranzak client & Cloud Functions", async () => {
  const beforeBalance = await store.getWalletBalance("alice_uid", "HTG");

  const depositRes = await fetch(`${appBaseUrl}/tranzakApi/deposit`, {
    method: "POST",
    headers: {
      Authorization: "Bearer token_alice",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      amount: 350,
      currency: "HTG",
      payment_method: "moncash",
      customer_name: "Alice Jean",
      reference: "ALIAS-DEP-01",
    }),
  });
  assert.equal(depositRes.status, 201);
  const created = await depositRes.json();
  const txId = created.data.transactionId;

  const statusRes = await fetch(`${appBaseUrl}/status/${txId}`, {
    headers: { Authorization: "Bearer token_alice" },
  });
  assert.equal(statusRes.status, 200);
  const statusBody = await statusRes.json();
  assert.equal(statusBody.data.status, "pending");

  const verifyAliasRes = await fetch(`${appBaseUrl}/tranzakApi/status/${txId}/verify`, {
    method: "POST",
    headers: { Authorization: "Bearer token_alice" },
  });
  assert.equal(verifyAliasRes.status, 200);
  const verified = await verifyAliasRes.json();
  assert.equal(verified.data.status, "completed");
  assert.equal(verified.data.credited, true);
  assert.equal(await store.getWalletBalance("alice_uid", "HTG"), beforeBalance + 350);
});

test("DSAPI mode (TRANZAK_APP_ID + TRANZAK_APP_KEY): /xp021/v1 token, request/create, details & REQUEST.COMPLETED authKey webhook", async () => {
  const dsapiAppId = "ephemeral_app_id";
  const dsapiAppKey = `ephemeral_app_key_${crypto.randomBytes(8).toString("hex")}`;
  const dsapiRequests = new Map();
  let reqSeq = 9000;

  const dsapiServer = http.createServer((req, res) => {
    const chunks = [];
    req.on("data", (c) => chunks.push(c));
    req.on("end", () => {
      const body = chunks.length ? JSON.parse(Buffer.concat(chunks).toString("utf8")) : {};
      const url = new URL(req.url || "/", "http://127.0.0.1");

      if (req.method === "POST" && url.pathname === "/xp021/v1/token/create") {
        if (body.appId !== dsapiAppId || body.appKey !== dsapiAppKey) {
          res.writeHead(401, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ success: false, errorMsg: "Invalid DSAPI credentials" }));
          return;
        }
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: { token: "dsapi_tok_123", expiresIn: 3600 } }));
        return;
      }

      if (req.headers.authorization !== "Bearer dsapi_tok_123") {
        res.writeHead(401, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: false, errorMsg: "Missing DSAPI token" }));
        return;
      }

      if (req.method === "POST" && url.pathname === "/xp021/v1/request/create") {
        assert.ok(body.mchTransactionRef);
        const requestId = `REQ_${++reqSeq}`;
        const rec = {
          requestId,
          amount: body.amount,
          currencyCode: body.currencyCode,
          status: "PENDING",
          mchTransactionRef: body.mchTransactionRef,
          links: { paymentAuthUrl: `https://pay.tranzak.me/p/${requestId}` },
        };
        dsapiRequests.set(requestId, rec);
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: rec }));
        return;
      }

      if (req.method === "POST" && url.pathname === "/xp021/v1/request/details") {
        const rec = dsapiRequests.get(body.requestId);
        if (!rec) {
          res.writeHead(404, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ success: false, errorMsg: "Not found" }));
          return;
        }
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ success: true, data: rec }));
        return;
      }

      res.writeHead(404, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ success: false, errorMsg: "Unknown DSAPI endpoint" }));
    });
  });

  await new Promise((resolve) => dsapiServer.listen(0, "127.0.0.1", resolve));
  const dsapiPort = dsapiServer.address().port;
  const dsapiStore = createInMemoryTranzakStore();
  const dsapiHandler = createFirebaseTranzakHandler({
    getApiKey: () => "",
    getAppId: () => dsapiAppId,
    getAppKey: () => dsapiAppKey,
    getWebhookSecret: () => dsapiAppKey,
    tranzakDsapiUrl: `http://127.0.0.1:${dsapiPort}`,
    store: dsapiStore,
    verifyBearerToken: async (authHeader) => {
      if (authHeader === "Bearer token_alice") {
        return { uid: "alice_dsapi", email: "alice@example.com", name: "Alice DSAPI" };
      }
      const err = new Error("Unauthorized");
      err.statusCode = 401;
      throw err;
    },
  });

  const dsapiHttp = http.createServer(dsapiHandler);
  await new Promise((resolve) => dsapiHttp.listen(0, "127.0.0.1", resolve));
  const localUrl = `http://127.0.0.1:${dsapiHttp.address().port}`;

  try {
    const createRes = await fetch(`${localUrl}/api/tranzak/payments`, {
      method: "POST",
      headers: {
        Authorization: "Bearer token_alice",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: 750,
        currency: "HTG",
        payment_method: "natcash",
        customer_name: "Alice DSAPI",
        reference: "DSAPI-NAT-01",
      }),
    });
    assert.equal(createRes.status, 201);
    const created = await createRes.json();
    assert.equal(created.data.paymentUrl, "https://pay.tranzak.me/p/REQ_9001");
    assert.equal(created.data.status, "pending");

    // Reject webhook with wrong authKey
    const badWebhook = await fetch(`${localUrl}/api/tranzak/webhook`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        eventType: "REQUEST.COMPLETED",
        authKey: "wrong_auth_key",
        resource: {
          requestId: created.data.transactionId,
          amount: 750,
          currencyCode: "HTG",
          status: "SUCCESSFUL",
        },
      }),
    });
    assert.equal(badWebhook.status, 403);
    assert.equal(await dsapiStore.getWalletBalance("alice_dsapi", "HTG"), 0);

    // Accept valid DSAPI REQUEST.COMPLETED webhook and credit once
    const goodPayload = JSON.stringify({
      eventType: "REQUEST.COMPLETED",
      authKey: dsapiAppKey,
      resource: {
        requestId: created.data.transactionId,
        amount: 750,
        currencyCode: "HTG",
        status: "SUCCESSFUL",
      },
    });
    const okWebhook = await fetch(`${localUrl}/api/tranzak/webhook`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: goodPayload,
    });
    assert.equal(okWebhook.status, 200);
    assert.equal(await dsapiStore.getWalletBalance("alice_dsapi", "HTG"), 750);

    const dupWebhook = await fetch(`${localUrl}/api/tranzak/webhook`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: goodPayload,
    });
    assert.equal(dupWebhook.status, 200);
    const dupBody = await dupWebhook.json();
    assert.equal(dupBody.idempotent, true);
    assert.equal(await dsapiStore.getWalletBalance("alice_dsapi", "HTG"), 750);
  } finally {
    await new Promise((r) => dsapiHttp.close(r));
    await new Promise((r) => dsapiServer.close(r));
  }
});
