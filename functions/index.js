"use strict";

const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const {
  createFirestoreTranzakStore,
  createFirebaseTranzakHandler,
} = require("./tranzak-handler");

const FIRESTORE_DATABASE_ID =
  "ai-studio-android-onewalle-c4a5fc2f-0ace-4e00-a5a3-b3369cbe3d25";

const tranzakAppIdSecret = defineSecret("TRANZAK_APP_ID");
const tranzakAppKeySecret = defineSecret("TRANZAK_APP_KEY");

const firebaseApp = getApps().length ? getApps()[0] : initializeApp();
const firestoreDb = getFirestore(firebaseApp, FIRESTORE_DATABASE_ID);
const firebaseAuth = getAuth(firebaseApp);

function safeSecretValue(secretParam, envName) {
  try {
    const v = secretParam.value();
    if (typeof v === "string" && v.trim().length > 0) return v.trim();
  } catch {
    // Fallback to process.env when running locally or via .env
  }
  return (process.env[envName] || "").trim();
}

async function verifyFirebaseAuthHeader(authHeader) {
  if (typeof authHeader !== "string" || !authHeader.startsWith("Bearer ")) {
    const err = new Error("Missing Bearer authentication token.");
    err.statusCode = 401;
    throw err;
  }
  const idToken = authHeader.slice("Bearer ".length).trim();
  if (!idToken) {
    const err = new Error("Empty Bearer authentication token.");
    err.statusCode = 401;
    throw err;
  }
  try {
    const decoded = await firebaseAuth.verifyIdToken(idToken, true);
    return {
      uid: decoded.uid,
      email: decoded.email || "",
      name: decoded.name || "",
    };
  } catch {
    const err = new Error("Invalid or expired Firebase ID token.");
    err.statusCode = 401;
    throw err;
  }
}

const requestHandler = createFirebaseTranzakHandler({
  getApiKey: () => (process.env.TRANZAK_API_KEY || "").trim(),
  getAppId: () => safeSecretValue(tranzakAppIdSecret, "TRANZAK_APP_ID"),
  getAppKey: () => safeSecretValue(tranzakAppKeySecret, "TRANZAK_APP_KEY"),
  getWebhookSecret: () =>
    (process.env.TRANZAK_WEBHOOK_SECRET || "").trim() ||
    safeSecretValue(tranzakAppKeySecret, "TRANZAK_APP_KEY"),
  store: createFirestoreTranzakStore(firestoreDb, FieldValue),
  verifyBearerToken: verifyFirebaseAuthHeader,
});

exports.tranzakApi = onRequest(
  {
    region: "us-east1",
    invoker: "public",
    secrets: [tranzakAppIdSecret, tranzakAppKeySecret],
    maxInstances: 10,
  },
  requestHandler
);
