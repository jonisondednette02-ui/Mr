package com.example.data

import com.example.model.CryptoAsset
import com.example.model.DepositRecord
import com.example.model.FiatWalletBalance
import com.example.model.KycStatus
import com.example.model.KycSubmissionRecord
import com.example.model.OneCurrency
import com.example.model.OneUserProfile
import com.example.model.PaymentRail
import com.example.model.ReferralConfig
import com.example.model.ReferralRecord
import com.example.model.ReferralTransactionRecord
import com.example.model.ReferralWallet
import com.example.model.SecurityLogEntry
import com.example.model.TransactionItem
import com.example.model.TransactionType
import com.example.model.TransferRecord
import com.example.model.UserDirectoryEntry
import com.example.model.VirtualCardRequestRecord
import com.example.model.WalletNotification
import com.example.model.WithdrawalRecord
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal fun JSONObject.stringVal(field: String, default: String = ""): String {
    if (isNull(field)) return default
    return opt(field)?.toString() ?: default
}

internal fun JSONObject.doubleVal(field: String, default: Double = 0.0): Double =
    (opt(field) as? Number)?.toDouble() ?: stringVal(field).toDoubleOrNull() ?: default

internal fun JSONObject.longVal(field: String, default: Long = 0L): Long =
    (opt(field) as? Number)?.toLong() ?: stringVal(field).toLongOrNull() ?: default

internal fun JSONObject.intVal(field: String, default: Int = 0): Int =
    (opt(field) as? Number)?.toInt() ?: stringVal(field).toIntOrNull() ?: default

internal fun JSONObject.booleanVal(field: String, default: Boolean = false): Boolean =
    (opt(field) as? Boolean) ?: stringVal(field).toBooleanStrictOrNullCompat() ?: default

internal fun JSONObject.timestampVal(field: String): Long {
    val value = opt(field) ?: return 0L
    if (value is Number) return value.toLong()
    val raw = value.toString()
    raw.toLongOrNull()?.let { return it }
    val normalized = raw.replace(Regex("(\\.\\d{3})\\d+"), "$1")
        .replace(Regex("(\\d{2}:\\d{2}:\\d{2})([+-]\\d{2}:\\d{2}|Z)$"), "$1.000$2")
    return try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }.parse(normalized)?.time ?: 0L
    } catch (_: Exception) {
        0L
    }
}

internal fun JSONObject.toOneUserProfile(fallbackUid: String = ""): OneUserProfile {
    val role = stringVal("role", "user")
    return OneUserProfile(
        userId = stringVal("id", fallbackUid),
        oneId = stringVal("one_id"),
        firstName = stringVal("first_name"),
        lastName = stringVal("last_name"),
        displayName = stringVal("display_name"),
        phoneNumber = stringVal("phone_number"),
        photoUrl = stringVal("photo_url"),
        role = role,
        vipLevel = if (role.equals("admin", ignoreCase = true)) "Admin" else "Standard",
        accountStatus = stringVal("account_status", "ACTIVE"),
        isActive = booleanVal("active", true),
        emailVerified = booleanVal("email_verified"),
        kycStatus = KycStatus.fromRaw(stringVal("kyc_status")),
        // PIN hashes are deliberately excluded from authenticated profile reads.
        pinFailedAttempts = intVal("pin_failed_attempts"),
        pinLockedUntil = timestampVal("pin_locked_until"),
        twoFactorEnabled = booleanVal("two_factor_enabled"),
        biometricEnabled = booleanVal("biometric_enabled", true),
        dailyLimitUsd = doubleVal("daily_limit_usd", 2000.0),
        singleTxLimitUsd = doubleVal("single_tx_limit_usd", 500.0),
        referralCode = stringVal("referral_code"),
        referredBy = stringVal("referred_by"),
        createdAt = timestampVal("created_at"),
        lastLoginAt = timestampVal("last_login_at")
    )
}

internal fun JSONObject.toRecipientSearchEntry(): UserDirectoryEntry = UserDirectoryEntry(
    userId = stringVal("userId"),
    oneId = stringVal("oneId"),
    displayName = stringVal("displayName"),
    photoUrl = stringVal("photoUrl"),
    accountStatus = stringVal("accountStatus", "ACTIVE"),
    isActive = booleanVal("isActive", true),
    referralCode = stringVal("referralCode"),
    isVerified = booleanVal("isVerified")
)

internal fun JSONObject.toFiatWallet(): FiatWalletBalance = FiatWalletBalance(
    currency = OneCurrency.fromCode(stringVal("currency")),
    availableBalance = doubleVal("available_balance"),
    lockedBalance = doubleVal("locked_balance"),
    updatedAt = timestampVal("updated_at")
)

internal fun JSONObject.toDepositRecord(): DepositRecord {
    val rawMethod = stringVal("raw_method").ifBlank { stringVal("method", "MONCASH") }
    return DepositRecord(
        id = stringVal("id"),
        referenceCode = stringVal("reference_code"),
        userId = stringVal("user_id"),
        userName = stringVal("user_name"),
        method = PaymentRail.fromId(stringVal("method")),
        currency = OneCurrency.fromCode(stringVal("currency")),
        amount = doubleVal("amount"),
        feeAmount = doubleVal("fee_amount"),
        netAmount = doubleVal("net_amount"),
        recipientNumber = stringVal("recipient_number"),
        beneficiaryName = stringVal("beneficiary_name", "ONE WALLET"),
        transactionNumber = stringVal("transaction_number"),
        normalizedTxKey = stringVal("normalized_tx_key"),
        proofImageData = stringVal("proof_image_data"),
        note = stringVal("note"),
        status = stringVal("status", "PENDING_VERIFICATION"),
        adminNote = stringVal("admin_note"),
        provider = stringVal("provider", "MANUAL"),
        rawMethod = rawMethod,
        credited = booleanVal("credited"),
        createdAt = timestampVal("created_at")
    )
}

internal fun JSONObject.toWithdrawalRecord(): WithdrawalRecord {
    val rawMethod = stringVal("raw_method").ifBlank { stringVal("method", "MONCASH") }
    return WithdrawalRecord(
        id = stringVal("id"),
        referenceCode = stringVal("reference_code"),
        userId = stringVal("user_id"),
        userName = stringVal("user_name"),
        method = PaymentRail.fromId(stringVal("method")),
        currency = OneCurrency.fromCode(stringVal("currency")),
        amount = doubleVal("amount"),
        feeAmount = doubleVal("fee_amount"),
        netPayout = doubleVal("net_payout"),
        destinationAccount = stringVal("destination_account"),
        status = stringVal("status", "PENDING"),
        pinVerified = booleanVal("pin_verified"),
        adminNote = stringVal("admin_note"),
        rawMethod = rawMethod,
        provider = stringVal("provider", "MANUAL"),
        beneficiaryName = stringVal("beneficiary_name"),
        idempotencyKey = stringVal("idempotency_key"),
        note = stringVal("note"),
        createdAt = timestampVal("created_at")
    )
}

internal fun JSONObject.toTransferRecord(): TransferRecord = TransferRecord(
    id = stringVal("id"),
    referenceCode = stringVal("reference_code"),
    senderId = stringVal("sender_id"),
    senderName = stringVal("sender_name"),
    senderOneId = stringVal("sender_one_id"),
    senderPhotoUrl = stringVal("sender_photo_url"),
    recipientId = stringVal("recipient_id"),
    recipientName = stringVal("recipient_name"),
    recipientOneId = stringVal("recipient_one_id"),
    recipientPhone = stringVal("recipient_phone"),
    recipientPhotoUrl = stringVal("recipient_photo_url"),
    currency = OneCurrency.fromCode(stringVal("currency")),
    amount = doubleVal("amount"),
    feeAmount = doubleVal("fee_amount"),
    totalDebited = doubleVal("total_debited"),
    note = stringVal("note"),
    authMethod = stringVal("auth_method", "PIN"),
    idempotencyKey = stringVal("idempotency_key"),
    status = stringVal("status", "COMPLETED"),
    createdAt = timestampVal("created_at")
)

internal fun JSONObject.toVirtualCardRecord(): VirtualCardRequestRecord = VirtualCardRequestRecord(
    id = stringVal("id"),
    userId = stringVal("user_id"),
    holderName = stringVal("holder_name"),
    cardType = stringVal("card_type", "VISA_VIRTUAL"),
    providerStatus = stringVal("provider_status", "COMING_SOON"),
    status = stringVal("status", "WAITLISTED"),
    isFrozen = booleanVal("frozen"),
    createdAt = timestampVal("created_at")
)

internal fun JSONObject.toKycRecord(): KycSubmissionRecord = KycSubmissionRecord(
    id = stringVal("id"),
    userId = stringVal("user_id"),
    fullName = stringVal("full_name"),
    documentType = stringVal("document_type", "CNI"),
    documentNumber = stringVal("document_number"),
    country = stringVal("country", "Haïti"),
    documentPhotoUri = stringVal("document_photo_uri"),
    status = stringVal("status", "PENDING"),
    adminNote = stringVal("admin_note"),
    createdAt = timestampVal("created_at")
)

internal fun JSONObject.toSecurityLogEntry(): SecurityLogEntry = SecurityLogEntry(
    id = stringVal("id"),
    userId = stringVal("user_id"),
    eventType = stringVal("event_type"),
    description = stringVal("description"),
    timestamp = timestampVal("created_at")
)

internal fun JSONObject.toReferralConfig(): ReferralConfig {
    val data = optJSONObject("config_data") ?: this
    return ReferralConfig(
        pointsPerReferral = data.intVal("pointsPerReferral", 500),
        refereeWelcomePoints = data.intVal("refereeWelcomePoints", 100),
        pointsPerUsd = data.intVal("pointsPerUsd", 100),
        minConvertPoints = data.intVal("minConvertPoints", 100),
        maxConvertPoints = data.intVal("maxConvertPoints", 100_000),
        isEnabled = data.booleanVal("isEnabled", data.booleanVal("enabled", true))
    )
}

internal fun JSONObject.toReferralWallet(fallbackUid: String): ReferralWallet = ReferralWallet(
    userId = stringVal("user_id", fallbackUid),
    pointsBalance = intVal("points_balance"),
    totalPointsEarned = intVal("total_points_earned"),
    totalPointsConverted = intVal("total_points_converted"),
    totalCashbackUsd = doubleVal("total_cashback_usd"),
    updatedAt = timestampVal("updated_at")
)

internal fun JSONObject.toReferralRecord(): ReferralRecord = ReferralRecord(
    id = stringVal("id"),
    referrerId = stringVal("referrer_id"),
    referrerCode = stringVal("referrer_code"),
    referrerName = stringVal("referrer_name"),
    referredUserId = stringVal("referred_user_id"),
    referredUserName = stringVal("referred_user_name"),
    referredUserOneId = stringVal("referred_user_one_id"),
    status = stringVal("status", "REGISTERED"),
    pointsAwarded = booleanVal("points_awarded"),
    pointsAmount = intVal("points_amount"),
    welcomePointsAmount = intVal("welcome_points_amount"),
    createdAt = timestampVal("created_at"),
    validatedAt = timestampVal("validated_at")
)

internal fun JSONObject.toReferralTransactionRecord(): ReferralTransactionRecord = ReferralTransactionRecord(
    id = stringVal("id"),
    referenceCode = stringVal("reference_code"),
    userId = stringVal("user_id"),
    type = stringVal("type", "POINTS_EARNED"),
    referralId = stringVal("referral_id"),
    counterpartyName = stringVal("counterparty_name"),
    counterpartyOneId = stringVal("counterparty_one_id"),
    pointsReceived = intVal("points_received"),
    pointsConverted = intVal("points_converted"),
    usdCredited = doubleVal("usd_credited"),
    status = stringVal("status", "CREDITED"),
    createdAt = timestampVal("created_at")
)

internal fun JSONObject.toCryptoAsset(): CryptoAsset {
    val id = stringVal("asset_id")
    return CryptoAsset(
        id = id,
        symbol = stringVal("symbol", id.uppercase(Locale.ROOT)),
        name = stringVal("name", id.uppercase(Locale.ROOT)),
        balance = doubleVal("balance"),
        currentPriceUsd = doubleVal("current_price_usd"),
        change24hPercent = doubleVal("change_24h_percent"),
        sparkline = emptyList(),
        network = stringVal("network", "Multi-Chain"),
        colorHex = longVal("color_hex", 0xFF00F0FF)
    )
}

/** Returns null for an unknown `type` rather than passing it off as a deposit. */
internal fun JSONObject.toTransactionItem(): TransactionItem? {
    val id = stringVal("id")
    val rawType = stringVal("type")
    val type = TransactionType.entries.firstOrNull { it.name.equals(rawType, ignoreCase = true) }
        ?: return null
    return TransactionItem(
        id = id,
        type = type,
        title = stringVal("title"),
        subtitle = stringVal("subtitle"),
        amountCrypto = stringVal("amount_crypto"),
        amountUsd = doubleVal("amount_usd"),
        timestamp = timestampVal("created_at"),
        status = stringVal("status", "Confirmed"),
        txHash = stringVal("tx_hash", id),
        network = stringVal("network", "ONE WALLET"),
        feeUsd = doubleVal("fee_usd"),
        isPositive = booleanVal("positive"),
        currency = stringVal("currency", "USD"),
        nativeAmount = doubleVal("native_amount"),
        referenceCode = stringVal("reference_code", id),
        userName = stringVal("user_name"),
        paymentMethod = stringVal("payment_method", "ONE WALLET")
    )
}

internal fun JSONObject.toWalletNotification(fallbackUid: String): WalletNotification = WalletNotification(
    id = stringVal("id"),
    userId = stringVal("user_id", fallbackUid),
    title = stringVal("title"),
    body = stringVal("body"),
    type = stringVal("type", "GENERAL"),
    isRead = booleanVal("is_read"),
    timestamp = timestampVal("created_at")
)

private fun String.toBooleanStrictOrNullCompat(): Boolean? = when (lowercase(Locale.ROOT)) {
    "true" -> true
    "false" -> false
    else -> null
}
