const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const ADMIN_UID = "admin_uid_999";
const ADMIN_EMAIL = "ufast.js@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 120000) {
  return new Date(Date.now() + offsetMs);
}

function buildUserProfilePayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    oneId: `ONE-${uid.slice(0, 6).toUpperCase()}`,
    firstName: "Alice",
    lastName: "Jean",
    displayName: "Alice Jean",
    email: "alice@example.com",
    emailLower: "alice@example.com",
    phoneNumber: "+50940885084",
    phoneNormalized: "50940885084",
    photoUrl: "",
    walletAddress: "0x1234567890abcdef1234567890abcdef12345678",
    role: "user",
    vipLevel: "Standard",
    accountStatus: "ACTIVE",
    active: true,
    emailVerified: true,
    kycStatus: "UNVERIFIED",
    hasPinConfigured: false,
    pinHash: "",
    pinSalt: "",
    pinFailedAttempts: 0,
    pinLockedUntil: 0,
    twoFactorEnabled: false,
    biometricEnabled: false,
    dailyLimitUsd: 5000.0,
    singleTxLimitUsd: 2500.0,
    referralCode: `REF-${uid.slice(0, 4).toUpperCase()}`,
    referredBy: "",
    createdAt: ts,
    lastLoginAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildDirectoryPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    oneId: `ONE-${uid.slice(0, 6).toUpperCase()}`,
    displayName: "Alice Jean",
    emailHash: "a".repeat(64),
    phoneHash: "b".repeat(64),
    photoUrl: "",
    accountStatus: "ACTIVE",
    active: true,
    referralCode: `REF-${uid.slice(0, 4).toUpperCase()}`,
    verified: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildFiatWalletPayload(uid, currency, availableBalance = 0.0, lockedBalance = 0.0, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    currency,
    availableBalance,
    lockedBalance,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildDepositPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    referenceCode: "DEP-A1B2C3D4",
    userId: uid,
    userName: "Alice Jean",
    method: "MONCASH",
    rawMethod: "MONCASH",
    currency: "HTG",
    amount: 1500.0,
    feeAmount: 0.0,
    netAmount: 1500.0,
    recipientNumber: "+50940885084",
    beneficiaryName: "ONE WALLET HAITI",
    transactionNumber: "MC99887766",
    normalizedTxKey: "MONCASH_MC99887766",
    proofImageData: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD",
    note: "Depot test",
    status: "PENDING_VERIFICATION",
    provider: "MANUAL",
    credited: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildWithdrawalPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    referenceCode: "WDR-11223344",
    userId: uid,
    userName: "Alice Jean",
    method: "NATCASH",
    rawMethod: "NATCASH",
    currency: "HTG",
    amount: 500.0,
    feeAmount: 25.0,
    netPayout: 475.0,
    destinationAccount: "+50940885084",
    status: "PENDING",
    pinVerified: true,
    provider: "MANUAL",
    beneficiaryName: "Alice Jean",
    idempotencyKey: "idem_wdr_1234567890",
    note: "Retrait test",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildKycPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    fullName: "Alice Jean",
    documentType: "CNI",
    documentNumber: "0012345678",
    country: "Haiti",
    documentPhotoUri: "content://media/picker/123",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("user_directory").get());
  await assertFails(unauthDb.collection("deposits").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("withdrawals").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("transfers").where("senderId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("transactions_log").where("utilisateur_id", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("app_config").doc("referral_config").get());
});

test("User profile & directory: owner CRUD, anti-role-escalation, PII isolation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("user_directory").doc(ALICE_UID).set(buildDirectoryPayload(ALICE_UID))
  );

  // Reject PII fields (email / phoneNumber) inside public user_directory
  await assertFails(
    bobDb.collection("user_directory").doc(BOB_UID).set({
      ...buildDirectoryPayload(BOB_UID),
      email: "bob@example.com",
    })
  );

  // Reject role / kycStatus self-escalation on create and update
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(buildUserProfilePayload(BOB_UID, { role: "admin" }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      kycStatus: "VERIFIED",
      updatedAt: pastDate(1000),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: futureDate(),
    })
  );

  // Reject tampered future lastLoginAt timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastLoginAt: futureDate(),
      updatedAt: pastDate(1000),
    })
  );

  // Allowed profile update (firstName, lastName, displayName, phoneNumber, phoneNormalized, lastLoginAt)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      firstName: "Alice M.",
      lastName: "Jean",
      displayName: "Alice M. Jean",
      phoneNumber: "+50940001122",
      phoneNormalized: "50940001122",
      lastLoginAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user isolation on users/{uid}, directory reads allowed for signed-in recipients
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastDate(500) }));
  await assertFails(aliceDb.collection("users").get());
  await assertSucceeds(bobDb.collection("user_directory").where("active", "==", true).get());
});

test("Fiat wallets: zero initialization, self-credit blocked, cross-user read blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner cannot create wallet with arbitrary non-zero balance
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG")
      .set(buildFiatWalletPayload(ALICE_UID, "HTG", 99999.0, 0.0))
  );

  // Valid zero-balance initialization
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG")
      .set(buildFiatWalletPayload(ALICE_UID, "HTG", 0.0, 0.0))
  );

  // Owner cannot self-credit out of thin air
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG").update({
      availableBalance: 5000.0,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG").update({
      availableBalance: 100.0,
      updatedAt: pastDate(1000),
    })
  );
});

test("Manual deposits & duplicate lock: owner submit PENDING_VERIFICATION, unfiltered query fails, verified admin approves", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminSeedDb = ctx.firestore();
    await adminSeedDb.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID));
    await adminSeedDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG")
      .set(buildFiatWalletPayload(ALICE_UID, "HTG", 0.0, 0.0));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Owner cannot submit pre-approved deposit
  await assertFails(
    aliceDb.collection("deposits").doc("dep_fake").set(
      buildDepositPayload(ALICE_UID, { status: "APPROVED", credited: true })
    )
  );

  // Owner submits valid manual deposit + lock
  const depPayload = buildDepositPayload(ALICE_UID);
  await assertSucceeds(aliceDb.collection("deposits").doc("dep_1").set(depPayload));
  await assertSucceeds(
    aliceDb.collection("deposit_tx_locks").doc("MONCASH_MC99887766").set({
      depositId: "dep_1",
      userId: ALICE_UID,
      rail: "MONCASH",
      normalizedTxNumber: "MC99887766",
      createdAt: pastDate(2000),
    })
  );

  // Duplicate tx lock fails even for same user
  await assertFails(
    aliceDb.collection("deposit_tx_locks").doc("MONCASH_MC99887766").set({
      depositId: "dep_2",
      userId: ALICE_UID,
      rail: "MONCASH",
      normalizedTxNumber: "MC99887766",
      createdAt: pastDate(1000),
    })
  );

  // Filtered query succeeds, unfiltered query and cross-user query fail
  await assertSucceeds(aliceDb.collection("deposits").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("deposits").get());
  await assertFails(bobDb.collection("deposits").doc("dep_1").get());

  // Spoofed admin (email_verified: false) cannot approve deposit
  await assertFails(
    spoofAdminDb.collection("deposits").doc("dep_1").update({
      status: "APPROVED",
      credited: true,
      adminNote: "Spoof",
      updatedAt: pastDate(1000),
    })
  );

  // Real verified admin atomically approves deposit and credits wallet
  const approveBatch = realAdminDb.batch();
  approveBatch.update(realAdminDb.collection("deposits").doc("dep_1"), {
    status: "APPROVED",
    credited: true,
    adminNote: "Verifie",
    updatedAt: pastDate(500),
  });
  approveBatch.update(realAdminDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG"), {
    availableBalance: 1500.0,
    lastCreditTxId: "dep_1",
    updatedAt: pastDate(500),
  });
  approveBatch.set(realAdminDb.collection("transactions_log").doc("tlog_dep_ok_dep_1"), {
    id_transaction: "dep_1",
    utilisateur_id: ALICE_UID,
    type: "DEPOT_APPROUVE",
    montant: 1500.0,
    devise: "HTG",
    statut: "APPROVED",
    timestamp: pastDate(500),
    reference_code: "DEP-A1B2C3D4",
    frais: 0.0,
    moyen_paiement: "MONCASH",
  });
  await assertSucceeds(approveBatch.commit());
});

test("Manual withdrawals: owner debit + lock succeeds, cross-user approval blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG")
      .set(buildFiatWalletPayload(ALICE_UID, "HTG", 2000.0, 0.0));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const wdrBatch = aliceDb.batch();
  wdrBatch.update(aliceDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("HTG"), {
    availableBalance: 1500.0,
    lockedBalance: 500.0,
    updatedAt: pastDate(500),
  });
  wdrBatch.set(aliceDb.collection("withdrawals").doc("wdr_1"), buildWithdrawalPayload(ALICE_UID));
  await assertSucceeds(wdrBatch.commit());

  await assertSucceeds(aliceDb.collection("withdrawals").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("withdrawals").get());
  await assertFails(
    bobDb.collection("withdrawals").doc("wdr_1").update({
      status: "COMPLETED",
      adminNote: "Hacked",
      updatedAt: pastDate(200),
    })
  );
});

test("Atomic P2P transfer: sender debit + recipient credit + wallet_transactions + transactions_log succeed in batch, forged writes fail", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID));
    await db.collection("users").doc(BOB_UID).set(buildUserProfilePayload(BOB_UID, { oneId: "ONE-BOB202" }));
    await db.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("USD")
      .set(buildFiatWalletPayload(ALICE_UID, "USD", 500.0, 0.0));
    await db.collection("users").doc(BOB_UID).collection("fiat_wallets").doc("USD")
      .set(buildFiatWalletPayload(BOB_UID, "USD", 50.0, 0.0));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(500);
  const transferId = "trf_atomic_001";

  // 1. Atomic P2P transfer batch succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("transfer_locks").doc("idem_key_atomic_001"), {
    transferId,
    senderId: ALICE_UID,
    createdAt: ts,
  });
  batch.update(aliceDb.collection("users").doc(ALICE_UID).collection("fiat_wallets").doc("USD"), {
    availableBalance: 400.0,
    lockedBalance: 0.0,
    updatedAt: ts,
  });
  batch.update(aliceDb.collection("users").doc(BOB_UID).collection("fiat_wallets").doc("USD"), {
    availableBalance: 150.0,
    lastCreditTxId: transferId,
    updatedAt: ts,
  });
  batch.set(aliceDb.collection("transfers").doc(transferId), {
    referenceCode: "TRF-ATOMIC01",
    senderId: ALICE_UID,
    senderName: "Alice Jean",
    senderOneId: "ONE-ALICE1",
    senderPhotoUrl: "",
    recipientId: BOB_UID,
    recipientName: "Bob Pierre",
    recipientOneId: "ONE-BOB202",
    recipientPhone: "",
    recipientPhotoUrl: "",
    currency: "USD",
    amount: 100.0,
    feeAmount: 0.0,
    totalDebited: 100.0,
    note: "Loyer",
    authMethod: "PIN",
    idempotencyKey: "idem_key_atomic_001",
    status: "COMPLETED",
    createdAt: ts,
  });
  batch.set(
    aliceDb.collection("users").doc(BOB_UID).collection("wallet_transactions").doc(`trf_in_${transferId}`),
    {
      userId: BOB_UID,
      type: "TRANSFER_RECEIVED",
      title: "Transfert reçu",
      subtitle: "De Alice Jean",
      amountCrypto: "+100.00 USD",
      amountUsd: 100.0,
      status: "COMPLETED",
      txHash: "TRF-ATOMIC01",
      network: "ONE P2P",
      feeUsd: 0.0,
      positive: true,
      currency: "USD",
      nativeAmount: 100.0,
      referenceCode: "TRF-ATOMIC01",
      userName: "Bob Pierre",
      paymentMethod: "ONE P2P",
      sourceTransferId: transferId,
      createdAt: ts,
    }
  );
  batch.set(aliceDb.collection("transactions_log").doc(`tlog_trf_in_${transferId}`), {
    id_transaction: transferId,
    utilisateur_id: BOB_UID,
    type: "TRANSFERT_ENTRANT",
    montant: 100.0,
    devise: "USD",
    statut: "COMPLETED",
    timestamp: ts,
    reference_code: "TRF-ATOMIC01",
    frais: 0.0,
    moyen_paiement: "ONE P2P",
  });
  await assertSucceeds(batch.commit());

  // 2. Forged out-of-batch recipient credit, wallet_transactions, or transactions_log fails
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("fiat_wallets").doc("USD").update({
      availableBalance: 9999.0,
      lastCreditTxId: "forged_tx_id",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("wallet_transactions").doc("forged_wtx").set({
      userId: BOB_UID,
      type: "TRANSFER_RECEIVED",
      title: "Fake",
      amountUsd: 100.0,
      status: "COMPLETED",
      feeUsd: 0.0,
      positive: true,
      currency: "USD",
      nativeAmount: 100.0,
      sourceTransferId: "forged_transfer_id",
      createdAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("transactions_log").doc("forged_tlog").set({
      id_transaction: "forged_transfer_id",
      utilisateur_id: BOB_UID,
      type: "TRANSFERT_ENTRANT",
      montant: 100.0,
      devise: "USD",
      statut: "COMPLETED",
      timestamp: pastDate(100),
    })
  );

  // 3. Self-transfer blocked
  await assertFails(
    aliceDb.collection("transfers").doc("trf_self").set({
      referenceCode: "TRF-SELF0001",
      senderId: ALICE_UID,
      senderName: "Alice Jean",
      senderOneId: "ONE-ALICE1",
      recipientId: ALICE_UID,
      recipientName: "Alice Jean",
      recipientOneId: "ONE-ALICE1",
      currency: "USD",
      amount: 10.0,
      feeAmount: 0.0,
      totalDebited: 10.0,
      authMethod: "PIN",
      idempotencyKey: "idem_self_12345678",
      status: "COMPLETED",
      createdAt: pastDate(100),
    })
  );

  // 4. Filtered sender/recipient query succeeds, unfiltered query fails
  await assertSucceeds(aliceDb.collection("transfers").where("senderId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("transfers").get());
});

test("KYC submissions: owner submits PENDING, admin approves, cross-user & unfiltered queries fail", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(buildUserProfilePayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(
    aliceDb.collection("kyc_submissions").doc("kyc_bad").set(
      buildKycPayload(ALICE_UID, { status: "VERIFIED" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("kyc_submissions").doc("kyc_1").set(buildKycPayload(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("kyc_submissions").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("kyc_submissions").get());
  await assertFails(bobDb.collection("kyc_submissions").doc("kyc_1").get());

  await assertSucceeds(
    realAdminDb.collection("kyc_submissions").doc("kyc_1").update({
      status: "VERIFIED",
      adminNote: "Document valide",
      updatedAt: pastDate(200),
    })
  );
});

test("Tranzak payments: server-only writes, owner get & filtered list succeed, cross-user & unfiltered fail", async () => {
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("tranzak_payments").doc("tz_pay_1").set({
      transactionId: "tz_pay_1",
      reference: "ONE-TZ-001",
      userId: ALICE_UID,
      amount: 500,
      currency: "HTG",
      paymentMethod: "moncash",
      status: "pending",
      credited: false,
      testMode: true,
      simulated: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Unauthenticated denied
  await assertFails(unauthDb.collection("tranzak_payments").doc("tz_pay_1").get());

  // Clients (including owner & admin client) cannot create, update, or delete tranzak_payments directly
  await assertFails(
    aliceDb.collection("tranzak_payments").doc("tz_client_forged").set({
      transactionId: "tz_client_forged",
      reference: "FORGED-1",
      userId: ALICE_UID,
      amount: 10000,
      currency: "HTG",
      paymentMethod: "moncash",
      status: "completed",
      credited: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("tranzak_payments").doc("tz_pay_1").update({
      status: "completed",
      credited: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    realAdminDb.collection("tranzak_payments").doc("tz_pay_1").update({
      status: "completed",
      credited: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceDb.collection("tranzak_payments").doc("tz_pay_1").delete());

  // Cross-user and unfiltered queries fail
  await assertFails(bobDb.collection("tranzak_payments").doc("tz_pay_1").get());
  await assertFails(bobDb.collection("tranzak_payments").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("tranzak_payments").get());

  // Owner get by ID and filtered list succeed
  await assertSucceeds(aliceDb.collection("tranzak_payments").doc("tz_pay_1").get());
  await assertSucceeds(aliceDb.collection("tranzak_payments").where("userId", "==", ALICE_UID).get());

  // Webhook idempotency events are strictly Admin SDK only
  await assertFails(aliceDb.collection("tranzak_webhook_events").doc("ev_1").get());
  await assertFails(
    aliceDb.collection("tranzak_webhook_events").doc("ev_1").set({
      eventKey: "payment.success:tz_pay_1",
      createdAt: ts,
    })
  );
});

