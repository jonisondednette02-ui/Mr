"use strict";

const crypto = require("node:crypto");

const DEFAULT_TRANZAK_BASE_URL = "https://api.tranzak.co/api/gateway/v1";
const DEFAULT_TRANZAK_DSAPI_URL = "https://dsapi.tranzak.me";

/**
 * Validates that a Tranzak API key is configured and strictly uses a test key (`tk_test_`).
 * Never logs or exposes the key value.
 */
function assertValidTestApiKey(apiKey) {
  if (typeof apiKey !== "string" || apiKey.trim().length === 0) {
    throw new Error("TRANZAK_API_KEY secret/environment variable is required.");
  }
  const trimmed = apiKey.trim();
  if (!trimmed.startsWith("tk_test_")) {
    throw new Error(
      "Invalid TRANZAK_API_KEY: test-only mode requires a key starting with 'tk_test_'."
    );
  }
  return trimmed;
}

/**
 * Validates a runtime Gateway v1 key (supports `tk_test_` and `tk_live_`).
 */
function assertValidRuntimeApiKey(apiKey) {
  if (typeof apiKey !== "string" || apiKey.trim().length === 0) {
    throw new Error("TRANZAK_API_KEY secret/environment variable is required.");
  }
  const trimmed = apiKey.trim();
  if (!trimmed.startsWith("tk_test_") && !trimmed.startsWith("tk_live_")) {
    throw new Error("Invalid TRANZAK_API_KEY format.");
  }
  return trimmed;
}

/**
 * Validates that TRANZAK_WEBHOOK_SECRET is configured.
 * Never logs or exposes the secret value.
 */
function assertValidWebhookSecret(secret) {
  if (typeof secret !== "string" || secret.trim().length === 0) {
    throw new Error("TRANZAK_WEBHOOK_SECRET secret/environment variable is required.");
  }
  return secret.trim();
}

/**
 * Computes lowercase hex HMAC-SHA256 over raw body bytes using TRANZAK_WEBHOOK_SECRET.
 */
function computeTranzakSignature(rawBody, webhookSecret) {
  const secret = assertValidWebhookSecret(webhookSecret);
  const buffer = Buffer.isBuffer(rawBody)
    ? rawBody
    : Buffer.from(String(rawBody ?? ""), "utf8");
  return crypto.createHmac("sha256", secret).update(buffer).digest("hex");
}

/**
 * Verifies Tranzak `X-Tranzak-Signature` in constant time using `crypto.timingSafeEqual`.
 * Computes HMAC-SHA256 strictly over the raw request body bytes.
 */
function verifyTranzakSignature(rawBody, signatureHeader, webhookSecret) {
  if (typeof signatureHeader !== "string" || signatureHeader.trim().length === 0) {
    return false;
  }
  if (typeof webhookSecret !== "string" || webhookSecret.trim().length === 0) {
    return false;
  }

  let normalizedHeader = signatureHeader.trim().toLowerCase();
  if (normalizedHeader.startsWith("sha256=")) {
    normalizedHeader = normalizedHeader.slice("sha256=".length);
  }
  if (!/^[0-9a-f]{64}$/.test(normalizedHeader)) {
    return false;
  }

  const expectedHex = computeTranzakSignature(rawBody, webhookSecret);
  const sigBuf = Buffer.from(normalizedHeader, "utf8");
  const expBuf = Buffer.from(expectedHex, "utf8");
  if (sigBuf.length !== expBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(sigBuf, expBuf);
}

function normalizeDsapiStatus(rawStatus) {
  const upper = String(rawStatus || "").trim().toUpperCase();
  if (upper === "SUCCESSFUL" || upper === "COMPLETED" || upper === "SUCCEEDED") {
    return "completed";
  }
  if (upper === "FAILED" || upper === "CANCELLED" || upper === "DECLINED" || upper === "EXPIRED") {
    return "failed";
  }
  return "pending";
}

/**
 * Dual-compatible Tranzak REST client:
 * 1) Gateway v1 (`TRANZAK_API_KEY` -> `X-Api-Key` on `api.tranzak.co/api/gateway/v1`)
 * 2) Developer API (`TRANZAK_APP_ID` + `TRANZAK_APP_KEY` -> `/xp021/v1/...` on `dsapi.tranzak.me`)
 */
function createTranzakClient({
  apiKey,
  appId,
  appKey,
  baseUrl = process.env.TRANZAK_BASE_URL || DEFAULT_TRANZAK_BASE_URL,
  dsapiBaseUrl = process.env.TRANZAK_DSAPI_URL || DEFAULT_TRANZAK_DSAPI_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (typeof fetchImpl !== "function") {
    throw new Error("A fetch implementation is required.");
  }

  const cleanBaseUrl = String(baseUrl).replace(/\/+$/, "");
  const cleanDsapiBaseUrl = String(dsapiBaseUrl).replace(/\/+$/, "");
  let cachedDsapiToken = null;
  let cachedDsapiTokenExpiresAt = 0;

  function resolveValue(maybeFn, envName) {
    const val = typeof maybeFn === "function" ? maybeFn() : maybeFn;
    if (typeof val === "string" && val.trim().length > 0) return val.trim();
    const envVal = process.env[envName];
    return typeof envVal === "string" && envVal.trim().length > 0 ? envVal.trim() : "";
  }

  async function requestGatewayV1(method, path, body = undefined) {
    const resolvedKey = resolveValue(apiKey, "TRANZAK_API_KEY");
    const validKey = assertValidRuntimeApiKey(resolvedKey);
    const headers = {
      "X-Api-Key": validKey,
      "Content-Type": "application/json",
    };

    const init = { method, headers };
    if (body !== undefined) {
      init.body = JSON.stringify(body);
    }

    const res = await fetchImpl(`${cleanBaseUrl}${path}`, init);
    const rawText = await res.text();
    let parsed = null;
    try {
      parsed = rawText ? JSON.parse(rawText) : {};
    } catch {
      parsed = { raw: rawText };
    }

    if (!res.ok) {
      const err = new Error(
        parsed?.message ||
          parsed?.error?.message ||
          `Tranzak API error (${res.status})`
      );
      err.statusCode = res.status;
      err.code = parsed?.code || parsed?.error?.code || "tranzak_api_error";
      err.payload = parsed;
      throw err;
    }

    return parsed;
  }

  async function getDsapiBearerToken(resolvedAppId, resolvedAppKey) {
    if (cachedDsapiToken && Date.now() < cachedDsapiTokenExpiresAt - 60_000) {
      return cachedDsapiToken;
    }
    const tokenRes = await fetchImpl(`${cleanDsapiBaseUrl}/xp021/v1/token/create`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        appId: resolvedAppId,
        appKey: resolvedAppKey,
      }),
    });
    const rawText = await tokenRes.text();
    let parsed = null;
    try {
      parsed = rawText ? JSON.parse(rawText) : {};
    } catch {
      parsed = { raw: rawText };
    }
    if (!tokenRes.ok || parsed?.success === false) {
      const err = new Error(
        parsed?.errorMsg || parsed?.message || `Tranzak token error (${tokenRes.status})`
      );
      err.statusCode = tokenRes.status >= 400 ? tokenRes.status : 502;
      err.code = "tranzak_auth_error";
      throw err;
    }
    const token = parsed?.data?.token;
    if (!token) {
      const err = new Error("Tranzak did not return an authentication token.");
      err.statusCode = 502;
      err.code = "tranzak_auth_error";
      throw err;
    }
    const expiresInSec = Number(parsed?.data?.expiresIn || 3600);
    cachedDsapiToken = token;
    cachedDsapiTokenExpiresAt = Date.now() + expiresInSec * 1000;
    return token;
  }

  async function requestDsapi(path, body) {
    const resolvedAppId = resolveValue(appId, "TRANZAK_APP_ID");
    const resolvedAppKey = resolveValue(appKey, "TRANZAK_APP_KEY");
    const token = await getDsapiBearerToken(resolvedAppId, resolvedAppKey);

    const res = await fetchImpl(`${cleanDsapiBaseUrl}${path}`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
        "X-App-Id": resolvedAppId,
      },
      body: JSON.stringify(body),
    });
    const rawText = await res.text();
    let parsed = null;
    try {
      parsed = rawText ? JSON.parse(rawText) : {};
    } catch {
      parsed = { raw: rawText };
    }
    if (!res.ok || parsed?.success === false) {
      const err = new Error(
        parsed?.errorMsg || parsed?.message || `Tranzak DSAPI error (${res.status})`
      );
      err.statusCode = res.status >= 400 ? res.status : 502;
      err.code = parsed?.errorCode || parsed?.code || "tranzak_api_error";
      err.payload = parsed;
      throw err;
    }
    return parsed;
  }

  function hasAppCredentials() {
    return (
      resolveValue(appId, "TRANZAK_APP_ID").length > 0 &&
      resolveValue(appKey, "TRANZAK_APP_KEY").length > 0
    );
  }

  function hasGatewayKey() {
    return resolveValue(apiKey, "TRANZAK_API_KEY").length > 0;
  }

  function resolveMode() {
    if (hasGatewayKey()) return "gateway_v1";
    if (hasAppCredentials()) return "dsapi";
    const err = new Error(
      "Configuration Tranzak manquante : définissez TRANZAK_APP_ID et TRANZAK_APP_KEY (ou TRANZAK_API_KEY) dans Firebase Secret Manager."
    );
    err.statusCode = 500;
    err.code = "tranzak_not_configured";
    throw err;
  }

  return {
    async createPayment({
      amount,
      currency = "HTG",
      payment_method,
      customer_name,
      customer_email,
      customer_phone,
      reference,
      description,
      metadata,
      return_url,
      cancel_url,
    }) {
      if (resolveMode() === "dsapi") {
        const dsapiPayload = {
          amount: Number(amount),
          currencyCode: String(currency || "HTG").toUpperCase(),
          description: description || `Dépôt ONE WALLET ${reference}`,
          mchTransactionRef: reference,
          returnUrl: return_url || undefined,
          cancelUrl: cancel_url || undefined,
        };
        const resp = await requestDsapi("/xp021/v1/request/create", dsapiPayload);
        const d = resp?.data || {};
        const reqId = String(d.requestId || d.transaction_id || "");
        const payUrl =
          d?.links?.paymentAuthUrl || d?.paymentAuthUrl || d?.payment_url || null;
        return {
          success: true,
          data: {
            transaction_id: reqId,
            request_id: reqId,
            amount: d.amount ?? amount,
            currency: d.currencyCode || currency,
            status: normalizeDsapiStatus(d.status || "PENDING"),
            payment_method,
            reference: d.mchTransactionRef || reference,
            payment_url: payUrl,
            test_mode: cleanDsapiBaseUrl.includes("sandbox"),
            simulated: false,
          },
        };
      }

      const payload = {
        amount,
        currency,
        payment_method,
        customer_name,
        reference,
      };
      if (customer_email) payload.customer_email = customer_email;
      if (customer_phone) payload.customer_phone = customer_phone;
      if (description) payload.description = description;
      if (metadata && typeof metadata === "object") payload.metadata = metadata;

      return requestGatewayV1("POST", "/payments", payload);
    },

    async getPayment(transactionId) {
      if (resolveMode() === "dsapi") {
        const resp = await requestDsapi("/xp021/v1/request/details", {
          requestId: String(transactionId),
        });
        const d = resp?.data || {};
        return {
          success: true,
          data: {
            transaction_id: String(d.requestId || transactionId),
            amount: d.amount,
            currency: d.currencyCode || d.currency,
            status: normalizeDsapiStatus(d.status),
            reference: d.mchTransactionRef || d.reference,
            failure_reason: d.errorMessage || null,
          },
        };
      }
      return requestGatewayV1("GET", `/payments/${encodeURIComponent(transactionId)}`);
    },

    async verifyPayment(transactionId) {
      if (resolveMode() === "dsapi") {
        return this.getPayment(transactionId);
      }
      return requestGatewayV1(
        "POST",
        `/payments/${encodeURIComponent(transactionId)}/verify`
      );
    },

    async listPayments({ status, per_page = 20 } = {}) {
      if (resolveMode() === "dsapi") {
        return { success: true, data: [] };
      }
      const qs = new URLSearchParams();
      if (status) qs.set("status", status);
      if (per_page) qs.set("per_page", String(per_page));
      const suffix = qs.toString() ? `?${qs.toString()}` : "";
      return requestGatewayV1("GET", `/payments${suffix}`);
    },

    async listEvents() {
      if (resolveMode() === "dsapi") {
        return { success: true, data: [] };
      }
      return requestGatewayV1("GET", "/events");
    },
  };
}

module.exports = {
  DEFAULT_TRANZAK_BASE_URL,
  DEFAULT_TRANZAK_DSAPI_URL,
  assertValidTestApiKey,
  assertValidRuntimeApiKey,
  assertValidWebhookSecret,
  computeTranzakSignature,
  verifyTranzakSignature,
  createTranzakClient,
};
