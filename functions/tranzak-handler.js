"use strict";

const crypto = require("node:crypto");
const { URL } = require("node:url");
const {
  createTranzakClient,
  verifyTranzakSignature,
} = require("./tranzak-core");

const ALLOWED_CURRENCIES = new Set(["HTG", "USD"]);
const ALLOWED_METHODS = new Set(["moncash", "natcash", "card"]);
const FINAL_SUCCESS_STATUSES = new Set(["completed", "successful", "succeeded"]);
const FINAL_FAILED_STATUSES = new Set(["failed", "cancelled", "declined"]);

function roundTwo(value) {
  return Math.round(Number(value) * 100) / 100;
}

/**
 * Cloud Firestore store using atomic transactions so each confirmed Tranzak deposit
 * credits `users/{uid}/fiat_wallets/{currency}`, writes `wallet_transactions`,
 * and logs an immutable `transactions_log` entry exactly once.
 */
function createFirestoreTranzakStore(db, FieldValue) {
  function assertCurrencyAmountMatch(payment, remoteData) {
    if (
      remoteData?.currency &&
      String(remoteData.currency).toUpperCase() !== payment.currency
    ) {
      const err = new Error("Tranzak currency mismatch against server record.");
      err.statusCode = 409;
      throw err;
    }
    if (remoteData?.amount !== undefined && remoteData?.amount !== null) {
      const remoteAmount = Number(remoteData.amount);
      if (
        !Number.isFinite(remoteAmount) ||
        Math.abs(remoteAmount - payment.amount) > 0.01
      ) {
        const err = new Error("Tranzak amount mismatch against server record.");
        err.statusCode = 409;
        throw err;
      }
    }
  }

  return {
    async createPendingPayment(input) {
      const ref = db.collection("tranzak_payments").doc(input.transactionId);
      const now = FieldValue.serverTimestamp();
      const doc = {
        transactionId: input.transactionId,
        reference: input.reference,
        userId: input.userId,
        amount: roundTwo(input.amount),
        currency: input.currency,
        paymentMethod: input.paymentMethod,
        status: "pending",
        credited: false,
        confirmedBy: "",
        paymentUrl: input.paymentUrl || null,
        clientSecret: input.clientSecret || null,
        publishableKey: input.publishableKey || null,
        paymentIntentId: input.paymentIntentId || null,
        testMode: Boolean(input.testMode),
        simulated: Boolean(input.simulated),
        failureReason: "",
        createdAt: now,
        updatedAt: now,
      };
      await ref.set(doc);
      return {
        ...doc,
        createdAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
      };
    },

    async getPayment(transactionId) {
      const snap = await db.collection("tranzak_payments").doc(transactionId).get();
      return snap.exists ? snap.data() : null;
    },

    async listPaymentsForUser(userId) {
      const snap = await db
        .collection("tranzak_payments")
        .where("userId", "==", userId)
        .limit(50)
        .get();
      const rows = snap.docs.map((d) => d.data());
      rows.sort((a, b) => {
        const ta = a.updatedAt?.toMillis ? a.updatedAt.toMillis() : 0;
        const tb = b.updatedAt?.toMillis ? b.updatedAt.toMillis() : 0;
        return tb - ta;
      });
      return rows;
    },

    async getWalletBalance(userId, currency) {
      const snap = await db
        .collection("users")
        .doc(userId)
        .collection("fiat_wallets")
        .doc(currency)
        .get();
      return snap.exists ? Number(snap.data().availableBalance || 0) : 0;
    },

    async markWebhookEventIfNew(eventKey) {
      const safeId = eventKey.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120);
      const ref = db.collection("tranzak_webhook_events").doc(safeId);
      try {
        await ref.create({
          eventKey,
          createdAt: FieldValue.serverTimestamp(),
        });
        return true;
      } catch (err) {
        if (err && (err.code === 6 || String(err.message).includes("ALREADY_EXISTS"))) {
          return false;
        }
        throw err;
      }
    },

    async markPaymentFailed(transactionId, reason = "payment_failed") {
      const payRef = db.collection("tranzak_payments").doc(transactionId);
      return db.runTransaction(async (tx) => {
        const snap = await tx.get(payRef);
        if (!snap.exists) return null;
        const current = snap.data();
        if (current.credited || current.status === "completed") {
          return current;
        }
        tx.update(payRef, {
          status: "failed",
          failureReason: String(reason || "payment_failed").slice(0, 200),
          updatedAt: FieldValue.serverTimestamp(),
        });
        return {
          ...current,
          status: "failed",
          failureReason: String(reason || "payment_failed").slice(0, 200),
        };
      });
    },

    async confirmPaymentOnce(transactionId, source, remoteData = null) {
      const payRef = db.collection("tranzak_payments").doc(transactionId);

      return db.runTransaction(async (tx) => {
        const paySnap = await tx.get(payRef);
        if (!paySnap.exists) {
          const err = new Error("Payment not found");
          err.statusCode = 404;
          throw err;
        }
        const payment = paySnap.data();
        const walletRef = db
          .collection("users")
          .doc(payment.userId)
          .collection("fiat_wallets")
          .doc(payment.currency);
        const walletSnap = await tx.get(walletRef);
        const currentBal = walletSnap.exists
          ? Number(walletSnap.data().availableBalance || 0)
          : 0;
        const lockedBal = walletSnap.exists
          ? Number(walletSnap.data().lockedBalance || 0)
          : 0;

        if (payment.credited) {
          return {
            payment,
            alreadyProcessed: true,
            balance: currentBal,
          };
        }

        if (remoteData) {
          assertCurrencyAmountMatch(payment, remoteData);
        }

        const nextBal = roundTwo(currentBal + Number(payment.amount));
        const now = FieldValue.serverTimestamp();
        const methodLabel = String(payment.paymentMethod || "tranzak").toUpperCase();

        tx.update(payRef, {
          status: "completed",
          credited: true,
          confirmedBy: source,
          updatedAt: now,
        });

        if (walletSnap.exists) {
          tx.update(walletRef, {
            availableBalance: nextBal,
            lastCreditTxId: transactionId,
            updatedAt: now,
          });
        } else {
          tx.set(walletRef, {
            userId: payment.userId,
            currency: payment.currency,
            availableBalance: nextBal,
            lockedBalance: lockedBal,
            lastCreditTxId: transactionId,
            createdAt: now,
            updatedAt: now,
          });
        }

        const wtxRef = db
          .collection("users")
          .doc(payment.userId)
          .collection("wallet_transactions")
          .doc(`tz_${transactionId}`);
        tx.set(wtxRef, {
          userId: payment.userId,
          type: "DEPOSIT",
          title: `Dépôt ${methodLabel} (Tranzak)`,
          subtitle: `Réf ${payment.reference} • Confirmé serveur`,
          amountCrypto: `+${Number(payment.amount).toFixed(2)} ${payment.currency}`,
          amountUsd: payment.currency === "USD" ? Number(payment.amount) : 0,
          status: "COMPLETED",
          txHash: transactionId,
          network: `TRANZAK_${methodLabel}`,
          feeUsd: 0,
          positive: true,
          currency: payment.currency,
          nativeAmount: Number(payment.amount),
          referenceCode: payment.reference,
          paymentMethod: `TRANZAK_${methodLabel}`,
          createdAt: now,
        });

        const logRef = db
          .collection("transactions_log")
          .doc(`tlog_tz_${transactionId}`);
        tx.set(logRef, {
          id_transaction: transactionId,
          utilisateur_id: payment.userId,
          type: "DEPOT_TRANZAK",
          montant: Number(payment.amount),
          devise: payment.currency,
          statut: "COMPLETED",
          timestamp: now,
          reference_code: payment.reference,
          frais: 0,
          moyen_paiement: `TRANZAK_${methodLabel}`,
        });

        const depositRef = db.collection("deposits").doc(`tz_${transactionId}`);
        tx.set(depositRef, {
          referenceCode: payment.reference,
          userId: payment.userId,
          userName: payment.customerName || "Utilisateur ONE",
          method: methodLabel,
          rawMethod: methodLabel,
          currency: payment.currency,
          amount: Number(payment.amount),
          feeAmount: 0,
          netAmount: Number(payment.amount),
          recipientNumber: "TRANZAK",
          beneficiaryName: "ONE WALLET",
          transactionNumber: transactionId,
          normalizedTxKey: `TZ_${transactionId}`,
          note: "Dépôt confirmé serveur via Tranzak",
          status: "APPROVED",
          adminNote: `Confirmé automatiquement (${source})`,
          provider: "TRANZAK",
          credited: true,
          createdAt: now,
          updatedAt: now,
        });

        return {
          payment: {
            ...payment,
            status: "completed",
            credited: true,
            confirmedBy: source,
          },
          alreadyProcessed: false,
          balance: nextBal,
        };
      });
    },
  };
}

/**
 * In-memory atomic store for unit/sandbox test harness execution without network.
 */
function createInMemoryTranzakStore() {
  const payments = new Map();
  const walletBalances = new Map();
  const processedEvents = new Set();

  function balanceKey(userId, currency) {
    return `${userId}::${currency}`;
  }

  return {
    async createPendingPayment(input) {
      const now = new Date().toISOString();
      const record = {
        transactionId: input.transactionId,
        reference: input.reference,
        userId: input.userId,
        amount: roundTwo(input.amount),
        currency: input.currency,
        paymentMethod: input.paymentMethod,
        status: "pending",
        credited: false,
        confirmedBy: null,
        paymentUrl: input.paymentUrl || null,
        clientSecret: input.clientSecret || null,
        publishableKey: input.publishableKey || null,
        paymentIntentId: input.paymentIntentId || null,
        testMode: Boolean(input.testMode),
        simulated: Boolean(input.simulated),
        failureReason: null,
        createdAt: now,
        updatedAt: now,
      };
      payments.set(record.transactionId, record);
      return { ...record };
    },

    async getPayment(transactionId) {
      const rec = payments.get(transactionId);
      return rec ? { ...rec } : null;
    },

    async listPaymentsForUser(userId) {
      return Array.from(payments.values())
        .filter((p) => p.userId === userId)
        .map((p) => ({ ...p }));
    },

    async getWalletBalance(userId, currency) {
      return walletBalances.get(balanceKey(userId, currency)) || 0;
    },

    async markWebhookEventIfNew(eventKey) {
      if (processedEvents.has(eventKey)) {
        return false;
      }
      processedEvents.add(eventKey);
      return true;
    },

    async markPaymentFailed(transactionId, reason = "payment_failed") {
      const rec = payments.get(transactionId);
      if (!rec) return null;
      if (rec.credited || rec.status === "completed") {
        return { ...rec };
      }
      rec.status = "failed";
      rec.failureReason = reason;
      rec.updatedAt = new Date().toISOString();
      return { ...rec };
    },

    async confirmPaymentOnce(transactionId, source, remoteData = null) {
      const rec = payments.get(transactionId);
      if (!rec) {
        const err = new Error("Payment not found");
        err.statusCode = 404;
        throw err;
      }
      if (rec.credited) {
        return {
          payment: { ...rec },
          alreadyProcessed: true,
          balance: walletBalances.get(balanceKey(rec.userId, rec.currency)) || 0,
        };
      }
      if (remoteData) {
        if (
          remoteData.currency &&
          String(remoteData.currency).toUpperCase() !== rec.currency
        ) {
          const err = new Error("Tranzak currency mismatch against server record.");
          err.statusCode = 409;
          throw err;
        }
        if (remoteData.amount !== undefined && remoteData.amount !== null) {
          const remoteAmount = Number(remoteData.amount);
          if (
            !Number.isFinite(remoteAmount) ||
            Math.abs(remoteAmount - rec.amount) > 0.01
          ) {
            const err = new Error("Tranzak amount mismatch against server record.");
            err.statusCode = 409;
            throw err;
          }
        }
      }

      const key = balanceKey(rec.userId, rec.currency);
      const current = walletBalances.get(key) || 0;
      const nextBalance = roundTwo(current + rec.amount);
      walletBalances.set(key, nextBalance);

      rec.status = "completed";
      rec.credited = true;
      rec.confirmedBy = source;
      rec.updatedAt = new Date().toISOString();

      return {
        payment: { ...rec },
        alreadyProcessed: false,
        balance: nextBalance,
      };
    },
  };
}

function readRawBodyBuffer(req, maxBytes = 512 * 1024) {
  if (Buffer.isBuffer(req.rawBody)) {
    return Promise.resolve(req.rawBody);
  }
  if (typeof req.rawBody === "string") {
    return Promise.resolve(Buffer.from(req.rawBody, "utf8"));
  }
  if (req.body && Buffer.isBuffer(req.body)) {
    return Promise.resolve(req.body);
  }
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(Object.assign(new Error("Payload too large"), { statusCode: 413 }));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => resolve(Buffer.concat(chunks)));
    req.on("error", reject);
  });
}

async function readJsonBody(req) {
  if (
    req.body &&
    typeof req.body === "object" &&
    !Buffer.isBuffer(req.body)
  ) {
    return req.body;
  }
  const raw = await readRawBodyBuffer(req);
  if (!raw || raw.length === 0) return {};
  return JSON.parse(raw.toString("utf8"));
}

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers":
    "Content-Type, Authorization, X-Tranzak-Signature, X-Tranzak-Event",
};

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    ...CORS_HEADERS,
  });
  res.end(body);
}

function normalizePathname(rawUrl) {
  const parsedUrl = new URL(rawUrl || "/", "http://localhost");
  let pathname = parsedUrl.pathname || "/";
  // Support direct Cloud Function paths (`/api/tranzak/...`), `/tranzakApi`, and `/tranzakApi/api/tranzak/...`
  if (pathname === "/tranzakApi") {
    pathname = "/";
  } else if (pathname.startsWith("/tranzakApi/")) {
    pathname = pathname.slice("/tranzakApi".length);
  }
  if (pathname.length > 1 && pathname.endsWith("/")) {
    pathname = pathname.slice(0, -1);
  }
  return { parsedUrl, pathname };
}

function constantTimeStringEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || !a || !b) return false;
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function extractPaymentData(tranzakResponse) {
  return tranzakResponse?.data || tranzakResponse || {};
}

async function reconcilePaymentFromTranzak(store, payment, rawData, source) {
  const remoteStatus = String(rawData?.status || "").toLowerCase();
  if (FINAL_SUCCESS_STATUSES.has(remoteStatus)) {
    const confirmed = await store.confirmPaymentOnce(
      payment.transactionId,
      source,
      rawData
    );
    return {
      payment: confirmed.payment,
      balance: confirmed.balance,
      alreadyProcessed: confirmed.alreadyProcessed,
    };
  }
  if (FINAL_FAILED_STATUSES.has(remoteStatus)) {
    const failed = await store.markPaymentFailed(
      payment.transactionId,
      rawData?.failure_reason || remoteStatus
    );
    return {
      payment: failed,
      balance: await store.getWalletBalance(payment.userId, payment.currency),
      alreadyProcessed: false,
    };
  }
  return {
    payment,
    balance: await store.getWalletBalance(payment.userId, payment.currency),
    alreadyProcessed: false,
  };
}

function createFirebaseTranzakHandler({
  getApiKey = () => process.env.TRANZAK_API_KEY,
  getAppId = () => process.env.TRANZAK_APP_ID,
  getAppKey = () => process.env.TRANZAK_APP_KEY,
  getWebhookSecret = () => process.env.TRANZAK_WEBHOOK_SECRET,
  tranzakBaseUrl = process.env.TRANZAK_BASE_URL,
  tranzakDsapiUrl = process.env.TRANZAK_DSAPI_URL,
  fetchImpl = globalThis.fetch,
  store,
  verifyBearerToken,
  tranzakClient = createTranzakClient({
    apiKey: getApiKey,
    appId: getAppId,
    appKey: getAppKey,
    baseUrl: tranzakBaseUrl,
    dsapiBaseUrl: tranzakDsapiUrl,
    fetchImpl,
  }),
} = {}) {
  if (!store) {
    throw new Error("A Tranzak store implementation is required.");
  }
  if (typeof verifyBearerToken !== "function") {
    throw new Error("verifyBearerToken implementation is required.");
  }

  return async function handleTranzakRequest(req, res) {
    try {
      const { parsedUrl, pathname } = normalizePathname(req.originalUrl || req.url);
      const method = (req.method || "GET").toUpperCase();

      if (method === "OPTIONS") {
        res.writeHead(204, {
          ...CORS_HEADERS,
          "Cache-Control": "no-store",
        });
        res.end();
        return;
      }

      if (
        method === "GET" &&
        (pathname === "/" ||
          pathname === "/health" ||
          pathname === "/api/tranzak/health")
      ) {
        return sendJson(res, 200, {
          ok: true,
          service: "tranzakApi",
          backend: "firebase_cloud_functions",
          region: "us-east1",
        });
      }

      // 1. Signed Tranzak Webhook (HMAC-SHA256 over raw body OR DSAPI authKey)
      if (method === "POST" && (pathname === "/api/tranzak/webhook" || pathname === "/webhook")) {
        const rawBody = await readRawBodyBuffer(req);
        const signature = req.headers["x-tranzak-signature"];
        const resolvedSecret = getWebhookSecret();

        let eventPayload;
        try {
          eventPayload = JSON.parse(rawBody.toString("utf8"));
        } catch {
          return sendJson(res, 400, { error: "Malformed JSON payload" });
        }

        const hasHmacHeader = typeof signature === "string" && signature.trim().length > 0;
        const dsapiAuthKey = typeof eventPayload?.authKey === "string" ? eventPayload.authKey.trim() : "";

        if (hasHmacHeader) {
          if (!verifyTranzakSignature(rawBody, signature, resolvedSecret)) {
            return sendJson(res, 403, { error: "Invalid webhook signature" });
          }
        } else if (dsapiAuthKey) {
          if (!constantTimeStringEqual(dsapiAuthKey, String(resolvedSecret || "").trim())) {
            return sendJson(res, 403, { error: "Invalid webhook authKey" });
          }
        } else {
          return sendJson(res, 403, { error: "Invalid webhook signature" });
        }

        const eventName = String(
          eventPayload?.event ||
            eventPayload?.eventType ||
            req.headers["x-tranzak-event"] ||
            ""
        ).toLowerCase();
        const rawEventData = eventPayload?.data || eventPayload?.resource || {};
        const eventData = {
          ...rawEventData,
          currency: rawEventData?.currency || rawEventData?.currencyCode,
        };
        const txId = String(
          eventData?.transaction_id || eventData?.requestId || ""
        );
        if (!txId) {
          return sendJson(res, 400, { error: "Missing transaction_id in webhook" });
        }

        const eventKey = `${eventName}:${txId}`;
        const isFirstDelivery = await store.markWebhookEventIfNew(eventKey);
        const existing = await store.getPayment(txId);
        if (!existing) {
          return sendJson(res, 200, {
            received: true,
            ignored: true,
            reason: "unknown_transaction",
          });
        }

        if (!isFirstDelivery || existing.credited) {
          return sendJson(res, 200, {
            received: true,
            idempotent: true,
            status: existing.status,
          });
        }

        const remoteStatus = String(eventData?.status || "").toLowerCase();
        const isSuccessEvent =
          eventName === "payment.success" ||
          eventName === "payment.completed" ||
          (eventName === "request.completed" &&
            (remoteStatus === "successful" || remoteStatus === "completed" || !remoteStatus));
        const isFailedEvent =
          eventName === "payment.failed" ||
          eventName === "payment.declined" ||
          eventName === "request.failed" ||
          eventName === "request.cancelled" ||
          FINAL_FAILED_STATUSES.has(remoteStatus);

        if (isSuccessEvent) {
          const confirmed = await store.confirmPaymentOnce(
            txId,
            "webhook",
            eventData
          );
          return sendJson(res, 200, {
            received: true,
            idempotent: confirmed.alreadyProcessed,
            status: confirmed.payment.status,
            balance: confirmed.balance,
          });
        }

        if (isFailedEvent) {
          const failed = await store.markPaymentFailed(
            txId,
            eventData?.failure_reason || eventData?.errorMessage || eventName
          );
          return sendJson(res, 200, {
            received: true,
            idempotent: false,
            status: failed.status,
          });
        }

        return sendJson(res, 200, { received: true, event: eventName });
      }

      // 2. Return & Cancel URL Handlers (NEVER trust URL query params alone)
      if (
        method === "GET" &&
        (pathname === "/api/tranzak/return" ||
          pathname === "/return" ||
          pathname === "/api/tranzak/cancel" ||
          pathname === "/cancel")
      ) {
        if (pathname.endsWith("/cancel")) {
          return sendJson(res, 200, {
            status: "cancelled",
            credited: false,
            message: "Paiement annulé. Aucun montant n'a été crédité.",
          });
        }

        const txId = parsedUrl.searchParams.get("transaction_id") || "";
        const refParam = parsedUrl.searchParams.get("reference") || "";
        const queryAmount = parsedUrl.searchParams.get("amount");
        const queryCurrency = parsedUrl.searchParams.get("currency");
        const returnSig = parsedUrl.searchParams.get("signature");

        if (!txId) {
          return sendJson(res, 400, { error: "Missing transaction_id" });
        }

        const payment = await store.getPayment(txId);
        if (!payment) {
          return sendJson(res, 404, { error: "Payment not found" });
        }

        if (refParam && refParam !== payment.reference) {
          return sendJson(res, 400, { error: "Return reference mismatch" });
        }
        if (
          queryAmount !== null &&
          Math.abs(Number(queryAmount) - payment.amount) > 0.01
        ) {
          return sendJson(res, 400, { error: "Return amount tampered or invalid" });
        }
        if (
          queryCurrency !== null &&
          queryCurrency.toUpperCase() !== payment.currency
        ) {
          return sendJson(res, 400, { error: "Return currency mismatch" });
        }
        if (returnSig !== null) {
          const resolvedSecret = getWebhookSecret();
          const expectedReturnPayload = `${payment.transactionId}:${payment.reference}:${payment.amount}`;
          if (!verifyTranzakSignature(expectedReturnPayload, returnSig, resolvedSecret)) {
            return sendJson(res, 403, { error: "Invalid return signature" });
          }
        }

        try {
          const remote = await tranzakClient.getPayment(txId);
          const remoteData = extractPaymentData(remote);
          const reconciled = await reconcilePaymentFromTranzak(
            store,
            payment,
            remoteData,
            "api_return_check"
          );
          const status = reconciled.payment.status;
          return sendJson(res, 200, {
            transaction_id: payment.transactionId,
            reference: payment.reference,
            status,
            credited: reconciled.payment.credited,
            confirmed_by: status === "completed" ? "server_api" : "pending_verification",
            message:
              status === "completed"
                ? "Paiement confirmé par le serveur Tranzak."
                : status === "failed"
                ? "Le paiement a échoué."
                : "Vérification en cours auprès du serveur...",
          });
        } catch {
          return sendJson(res, 200, {
            transaction_id: payment.transactionId,
            reference: payment.reference,
            status: payment.status,
            credited: payment.credited,
            confirmed_by: "pending_verification",
            message: "Vérification en cours auprès du serveur...",
          });
        }
      }

      // Firebase Auth Bearer verification for all user endpoints
      const authUser = await verifyBearerToken(req.headers.authorization);

      // 3. Create Tranzak Payment (supports /api/tranzak/payments, /api/tranzak/deposit, /payments, /deposit)
      if (
        method === "POST" &&
        (pathname === "/api/tranzak/payments" ||
          pathname === "/api/tranzak/deposit" ||
          pathname === "/payments" ||
          pathname === "/deposit")
      ) {
        let body;
        try {
          body = await readJsonBody(req);
        } catch {
          return sendJson(res, 400, { error: "Invalid JSON body" });
        }

        const amount = Number(body?.amount);
        const currency = String(body?.currency || "HTG").toUpperCase();
        const paymentMethod = String(body?.payment_method || "moncash").toLowerCase();
        const customerName = String(
          body?.customer_name || authUser.name || "Utilisateur ONE"
        ).trim();
        const customerEmail = String(body?.customer_email || authUser.email || "").trim();
        const customerPhone = String(body?.customer_phone || "").trim();
        const reference = String(
          body?.reference || `ONE-${crypto.randomUUID().slice(0, 8).toUpperCase()}`
        ).trim();
        const description = body?.description ? String(body.description).trim() : undefined;

        if (!Number.isFinite(amount) || amount <= 0 || amount > 500000) {
          return sendJson(res, 400, { error: "Invalid payment amount." });
        }
        if (!ALLOWED_CURRENCIES.has(currency)) {
          return sendJson(res, 400, { error: "Unsupported currency." });
        }
        if (!ALLOWED_METHODS.has(paymentMethod)) {
          return sendJson(res, 400, { error: "Unsupported payment_method." });
        }
        if (!/^[a-zA-Z0-9_-]{4,64}$/.test(reference)) {
          return sendJson(res, 400, { error: "Invalid payment reference format." });
        }

        const returnBase =
          "https://us-east1-mrjs-9a105.cloudfunctions.net/tranzakApi/api/tranzak";
        const tranzakResponse = await tranzakClient.createPayment({
          amount,
          currency,
          payment_method: paymentMethod,
          customer_name: customerName,
          customer_email: customerEmail || undefined,
          customer_phone: customerPhone || undefined,
          reference,
          description: description || `Dépôt ONE WALLET ${reference}`,
          return_url: `${returnBase}/return?reference=${encodeURIComponent(reference)}`,
          cancel_url: `${returnBase}/cancel`,
          metadata: {
            user_id: authUser.uid,
            reference,
          },
        });

        const data = extractPaymentData(tranzakResponse);
        const txId = String(
          data?.transaction_id || data?.request_id || data?.requestId || ""
        );
        if (!txId) {
          return sendJson(res, 502, { error: "Tranzak did not return transaction_id." });
        }

        const saved = await store.createPendingPayment({
          transactionId: txId,
          reference,
          userId: authUser.uid,
          amount,
          currency,
          paymentMethod,
          paymentUrl:
            data?.payment_url ||
            data?.links?.paymentAuthUrl ||
            data?.paymentAuthUrl ||
            null,
          clientSecret: data?.client_secret || null,
          publishableKey: data?.publishable_key || null,
          paymentIntentId: data?.payment_intent_id || null,
          testMode: Boolean(data?.test_mode),
          simulated: Boolean(data?.simulated),
        });

        return sendJson(res, 201, {
          success: true,
          data: saved,
        });
      }

      // 4. List User's Tranzak Payments
      if (
        method === "GET" &&
        (pathname === "/api/tranzak/payments" || pathname === "/payments")
      ) {
        const list = await store.listPaymentsForUser(authUser.uid);
        return sendJson(res, 200, {
          success: true,
          data: list,
          balances: {
            HTG: await store.getWalletBalance(authUser.uid, "HTG"),
            USD: await store.getWalletBalance(authUser.uid, "USD"),
          },
        });
      }

      // 5. Read Single Payment Status (/api/tranzak/payments/:id, /api/tranzak/status/:id, /payments/:id, /status/:id)
      const getMatch =
        /^\/(?:api\/tranzak\/)?(?:payments|status)\/([^/]+)$/.exec(pathname);
      if (method === "GET" && getMatch) {
        const txId = decodeURIComponent(getMatch[1]);
        const payment = await store.getPayment(txId);
        if (!payment || payment.userId !== authUser.uid) {
          return sendJson(res, 404, { error: "Payment not found" });
        }

        const remote = await tranzakClient.getPayment(txId);
        const remoteData = extractPaymentData(remote);
        const reconciled = await reconcilePaymentFromTranzak(
          store,
          payment,
          remoteData,
          "api_get"
        );
        return sendJson(res, 200, {
          success: true,
          data: reconciled.payment,
          balance: reconciled.balance,
        });
      }

      // 6. Force Real-Time Verification
      const verifyMatch =
        /^\/(?:api\/tranzak\/)?(?:payments|status)\/([^/]+)\/verify$/.exec(pathname);
      if (method === "POST" && verifyMatch) {
        const txId = decodeURIComponent(verifyMatch[1]);
        const payment = await store.getPayment(txId);
        if (!payment || payment.userId !== authUser.uid) {
          return sendJson(res, 404, { error: "Payment not found" });
        }

        const remote = await tranzakClient.verifyPayment(txId);
        const remoteData = extractPaymentData(remote);
        const reconciled = await reconcilePaymentFromTranzak(
          store,
          payment,
          remoteData,
          "api_verify"
        );
        return sendJson(res, 200, {
          success: true,
          data: reconciled.payment,
          balance: reconciled.balance,
          idempotent: reconciled.alreadyProcessed,
        });
      }

      // 7. Sandbox Events Feed Sync
      if (method === "POST" && pathname === "/api/tranzak/events/sync") {
        const feed = await tranzakClient.listEvents();
        const events = Array.isArray(feed?.data) ? feed.data : [];
        let processedCount = 0;

        for (const ev of events) {
          const evType = String(ev?.event || "").toLowerCase();
          const txId = String(ev?.data?.transaction_id || "");
          if (!txId) continue;
          const payment = await store.getPayment(txId);
          if (!payment || payment.userId !== authUser.uid) continue;

          if (evType === "payment.success" || evType === "payment.completed") {
            const resConfirm = await store.confirmPaymentOnce(
              txId,
              "sandbox_events_feed",
              ev.data
            );
            if (!resConfirm.alreadyProcessed) processedCount += 1;
          } else if (evType === "payment.failed" || evType === "payment.declined") {
            await store.markPaymentFailed(txId, ev?.data?.failure_reason || "payment.failed");
            processedCount += 1;
          }
        }

        return sendJson(res, 200, {
          success: true,
          processedCount,
        });
      }

      return sendJson(res, 404, { error: "Route not found" });
    } catch (err) {
      const status = err?.statusCode || 500;
      return sendJson(res, status, {
        error: err?.message || "Internal server error",
        code: err?.code || undefined,
      });
    }
  };
}

module.exports = {
  createFirestoreTranzakStore,
  createInMemoryTranzakStore,
  createFirebaseTranzakHandler,
};
