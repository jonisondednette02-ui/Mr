package com.example.data

import com.example.model.DepositRecord
import com.example.model.KycStatus
import com.example.model.KycSubmissionRecord
import com.example.model.OneCurrency
import com.example.model.OneUserProfile
import com.example.model.PaymentRail
import com.example.model.ProviderConfig
import com.example.model.ReferralConfig
import com.example.model.ReferralRecord
import com.example.model.ReferralTransactionRecord
import com.example.model.ReferralWallet
import com.example.model.SecurityLogEntry
import com.example.model.TransferRecord
import com.example.model.UserDirectoryEntry
import com.example.model.VirtualCardRequestRecord
import com.example.model.WithdrawalRecord
import com.google.firebase.firestore.DocumentSnapshot

internal fun DocumentSnapshot.tsMillis(field: String): Long {
    return getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
        ?: (get(field) as? Number)?.toLong()
        ?: 0L
}

internal fun DocumentSnapshot.doubleVal(field: String, default: Double = 0.0): Double {
    return (get(field) as? Number)?.toDouble() ?: default
}

internal fun DocumentSnapshot.longVal(field: String, default: Long = 0L): Long {
    return (get(field) as? Number)?.toLong() ?: default
}

internal fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int {
    return (get(field) as? Number)?.toInt() ?: default
}

internal fun DocumentSnapshot.toOneUserProfile(fallbackUid: String = id): OneUserProfile = OneUserProfile(
    userId = getString("userId") ?: fallbackUid,
    oneId = getString("oneId") ?: "",
    firstName = getString("firstName") ?: "",
    lastName = getString("lastName") ?: "",
    displayName = getString("displayName") ?: "",
    email = getString("email") ?: "",
    phoneNumber = getString("phoneNumber") ?: "",
    photoUrl = getString("photoUrl") ?: "",
    walletAddress = getString("walletAddress") ?: "",
    role = getString("role") ?: "user",
    vipLevel = getString("vipLevel") ?: "Standard",
    accountStatus = getString("accountStatus") ?: "ACTIVE",
    isActive = getBoolean("active") ?: true,
    emailVerified = getBoolean("emailVerified") ?: false,
    kycStatus = KycStatus.fromRaw(getString("kycStatus")),
    hasPinConfigured = getBoolean("hasPinConfigured") ?: false,
    pinHash = getString("pinHash") ?: "",
    pinSalt = getString("pinSalt") ?: "",
    pinFailedAttempts = intVal("pinFailedAttempts"),
    pinLockedUntil = longVal("pinLockedUntil"),
    twoFactorEnabled = getBoolean("twoFactorEnabled") ?: false,
    biometricEnabled = getBoolean("biometricEnabled") ?: true,
    dailyLimitUsd = doubleVal("dailyLimitUsd", 2000.0),
    singleTxLimitUsd = doubleVal("singleTxLimitUsd", 500.0),
    referralCode = getString("referralCode") ?: "",
    referredBy = getString("referredBy") ?: "",
    createdAt = tsMillis("createdAt"),
    lastLoginAt = tsMillis("lastLoginAt")
)

internal fun DocumentSnapshot.toDirectoryEntry(): UserDirectoryEntry = UserDirectoryEntry(
    userId = getString("userId") ?: id,
    oneId = getString("oneId") ?: "",
    displayName = getString("displayName") ?: "",
    emailLower = getString("emailHash") ?: "",
    phoneNumber = "",
    phoneNormalized = getString("phoneHash") ?: "",
    photoUrl = getString("photoUrl") ?: "",
    accountStatus = getString("accountStatus") ?: "ACTIVE",
    isActive = getBoolean("active") ?: true,
    referralCode = getString("referralCode") ?: "",
    isVerified = getBoolean("verified") ?: false
)

internal fun DocumentSnapshot.toDepositRecord(): DepositRecord {
    val rawMethodStr = getString("rawMethod") ?: (getString("method") ?: "MONCASH")
    return DepositRecord(
        id = id,
        referenceCode = getString("referenceCode") ?: "",
        userId = getString("userId") ?: "",
        userName = getString("userName") ?: "",
        method = PaymentRail.fromId(getString("method")),
        currency = OneCurrency.fromCode(getString("currency")),
        amount = doubleVal("amount"),
        feeAmount = doubleVal("feeAmount"),
        netAmount = doubleVal("netAmount"),
        recipientNumber = getString("recipientNumber") ?: "",
        beneficiaryName = getString("beneficiaryName") ?: "ONE WALLET",
        transactionNumber = getString("transactionNumber") ?: "",
        normalizedTxKey = getString("normalizedTxKey") ?: "",
        proofImageData = getString("proofImageData") ?: "",
        note = getString("note") ?: "",
        status = getString("status") ?: "PENDING_VERIFICATION",
        adminNote = getString("adminNote") ?: "",
        provider = getString("provider") ?: "MANUAL",
        rawMethod = rawMethodStr,
        credited = getBoolean("credited") ?: false,
        createdAt = tsMillis("createdAt")
    )
}

internal fun DocumentSnapshot.toWithdrawalRecord(): WithdrawalRecord {
    val rawMethodStr = getString("rawMethod") ?: (getString("method") ?: "MONCASH")
    return WithdrawalRecord(
        id = id,
        referenceCode = getString("referenceCode") ?: "",
        userId = getString("userId") ?: "",
        userName = getString("userName") ?: "",
        method = PaymentRail.fromId(getString("method")),
        currency = OneCurrency.fromCode(getString("currency")),
        amount = doubleVal("amount"),
        feeAmount = doubleVal("feeAmount"),
        netPayout = doubleVal("netPayout"),
        destinationAccount = getString("destinationAccount") ?: "",
        status = getString("status") ?: "PENDING",
        pinVerified = getBoolean("pinVerified") ?: false,
        adminNote = getString("adminNote") ?: "",
        rawMethod = rawMethodStr,
        provider = getString("provider") ?: "MANUAL",
        beneficiaryName = getString("beneficiaryName") ?: "",
        idempotencyKey = getString("idempotencyKey") ?: "",
        note = getString("note") ?: "",
        createdAt = tsMillis("createdAt")
    )
}

internal fun DocumentSnapshot.toTransferRecord(): TransferRecord = TransferRecord(
    id = id,
    referenceCode = getString("referenceCode") ?: "",
    senderId = getString("senderId") ?: "",
    senderName = getString("senderName") ?: "",
    senderOneId = getString("senderOneId") ?: "",
    senderPhotoUrl = getString("senderPhotoUrl") ?: "",
    recipientId = getString("recipientId") ?: "",
    recipientName = getString("recipientName") ?: "",
    recipientOneId = getString("recipientOneId") ?: "",
    recipientPhone = getString("recipientPhone") ?: "",
    recipientPhotoUrl = getString("recipientPhotoUrl") ?: "",
    currency = OneCurrency.fromCode(getString("currency")),
    amount = doubleVal("amount"),
    feeAmount = doubleVal("feeAmount"),
    totalDebited = doubleVal("totalDebited"),
    note = getString("note") ?: "",
    authMethod = getString("authMethod") ?: "PIN",
    idempotencyKey = getString("idempotencyKey") ?: "",
    status = getString("status") ?: "COMPLETED",
    createdAt = tsMillis("createdAt")
)

internal fun DocumentSnapshot.toVirtualCardRecord(): VirtualCardRequestRecord = VirtualCardRequestRecord(
    id = id,
    userId = getString("userId") ?: "",
    holderName = getString("holderName") ?: "",
    cardType = getString("cardType") ?: "VISA_VIRTUAL",
    providerStatus = getString("providerStatus") ?: "COMING_SOON",
    status = getString("status") ?: "WAITLISTED",
    isFrozen = getBoolean("frozen") ?: false,
    createdAt = tsMillis("createdAt")
)

internal fun DocumentSnapshot.toKycRecord(): KycSubmissionRecord = KycSubmissionRecord(
    id = id,
    userId = getString("userId") ?: "",
    fullName = getString("fullName") ?: "",
    documentType = getString("documentType") ?: "CNI",
    documentNumber = getString("documentNumber") ?: "",
    country = getString("country") ?: "Haïti",
    documentPhotoUri = getString("documentPhotoUri") ?: "",
    status = getString("status") ?: "PENDING",
    adminNote = getString("adminNote") ?: "",
    createdAt = tsMillis("createdAt")
)

internal fun DocumentSnapshot.toSecurityLogEntry(): SecurityLogEntry = SecurityLogEntry(
    id = id,
    userId = getString("userId") ?: "",
    eventType = getString("eventType") ?: "",
    description = getString("description") ?: "",
    timestamp = tsMillis("createdAt")
)

internal fun DocumentSnapshot.toReferralConfig(): ReferralConfig = ReferralConfig(
    pointsPerReferral = intVal("pointsPerReferral", 500),
    refereeWelcomePoints = intVal("refereeWelcomePoints", 100),
    pointsPerUsd = intVal("pointsPerUsd", 100),
    minConvertPoints = intVal("minConvertPoints", 100),
    maxConvertPoints = intVal("maxConvertPoints", 100_000),
    isEnabled = getBoolean("enabled") ?: true
)

internal fun DocumentSnapshot.toProviderConfig(): ProviderConfig = ProviderConfig(
    oneCardEnabled = getBoolean("oneCardEnabled") ?: false,
    providerName = getString("providerName") ?: ""
)

internal fun DocumentSnapshot.toReferralWallet(fallbackUid: String): ReferralWallet = ReferralWallet(
    userId = getString("userId") ?: fallbackUid,
    pointsBalance = intVal("pointsBalance"),
    totalPointsEarned = intVal("totalPointsEarned"),
    totalPointsConverted = intVal("totalPointsConverted"),
    totalCashbackUsd = doubleVal("totalCashbackUsd"),
    updatedAt = tsMillis("updatedAt")
)

internal fun DocumentSnapshot.toReferralRecord(): ReferralRecord = ReferralRecord(
    id = id,
    referrerId = getString("referrerId") ?: "",
    referrerCode = getString("referrerCode") ?: "",
    referrerName = getString("referrerName") ?: "",
    referredUserId = getString("referredUserId") ?: "",
    referredUserName = getString("referredUserName") ?: "",
    referredUserOneId = getString("referredUserOneId") ?: "",
    status = getString("status") ?: "REGISTERED",
    pointsAwarded = getBoolean("pointsAwarded") ?: false,
    pointsAmount = intVal("pointsAmount"),
    welcomePointsAmount = intVal("welcomePointsAmount"),
    createdAt = tsMillis("createdAt"),
    validatedAt = tsMillis("updatedAt")
)

internal fun DocumentSnapshot.toReferralTransactionRecord(): ReferralTransactionRecord = ReferralTransactionRecord(
    id = id,
    referenceCode = getString("referenceCode") ?: "",
    userId = getString("userId") ?: "",
    type = getString("type") ?: "POINTS_EARNED",
    referralId = getString("referralId") ?: "",
    counterpartyName = getString("counterpartyName") ?: "",
    counterpartyOneId = getString("counterpartyOneId") ?: "",
    pointsReceived = intVal("pointsReceived"),
    pointsConverted = intVal("pointsConverted"),
    usdCredited = doubleVal("usdCredited"),
    status = getString("status") ?: "CREDITED",
    createdAt = tsMillis("createdAt")
)
