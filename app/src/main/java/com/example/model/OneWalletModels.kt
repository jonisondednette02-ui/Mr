package com.example.model

object AdminConfig {
    const val ADMIN_EMAIL = "ufast.js@gmail.com"
}

enum class OneCurrency(val code: String, val displayName: String, val symbol: String) {
    USD("USD", "Dollar US", "$"),
    HTG("HTG", "Gourde Haïtienne", "G"),
    USDT("USDT", "Tether USDT", "₮");

    companion object {
        fun fromCode(raw: String?): OneCurrency {
            return entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: USD
        }
    }
}

enum class PaymentRail(
    val id: String,
    val displayName: String,
    val supportedCurrencies: List<OneCurrency>,
    val depositFeePercent: Double,
    val withdrawFeePercent: Double,
    val depositAccountNumber: String,
    val depositBeneficiary: String,
    val instructions: String
) {
    MONCASH(
        id = "MONCASH",
        displayName = "MonCash",
        supportedCurrencies = listOf(OneCurrency.HTG, OneCurrency.USD),
        depositFeePercent = 1.5,
        withdrawFeePercent = 2.0,
        depositAccountNumber = "3736 5699",
        depositBeneficiary = "ONE WALLET",
        instructions = "Envoyez le montant exact via MonCash au 3736 5699 (ONE WALLET), saisissez le numéro de transaction et joignez la capture d'écran du paiement. Le solde est crédité uniquement après validation."
    ),
    NATCASH(
        id = "NATCASH",
        displayName = "NatCash",
        supportedCurrencies = listOf(OneCurrency.HTG, OneCurrency.USD),
        depositFeePercent = 1.5,
        withdrawFeePercent = 2.0,
        depositAccountNumber = "4124 4387",
        depositBeneficiary = "ONE WALLET",
        instructions = "Envoyez le montant exact via NatCash au 4124 4387 (ONE WALLET), saisissez le numéro de transaction et joignez la capture d'écran du paiement. Le solde est crédité uniquement après validation."
    ),
    BANK_TRANSFER(
        id = "BANK_TRANSFER",
        displayName = "Virement bancaire",
        supportedCurrencies = listOf(OneCurrency.USD, OneCurrency.HTG),
        depositFeePercent = 1.0,
        withdrawFeePercent = 1.5,
        depositAccountNumber = "",
        depositBeneficiary = "ONE WALLET",
        instructions = "Effectuez le virement vers le compte séquestre bancaire ONE WALLET en indiquant la référence unique dans le motif."
    );

    companion object {
        val ACTIVE_FIAT_RAILS: List<PaymentRail> = listOf(MONCASH, NATCASH)

        fun fromId(raw: String?): PaymentRail {
            return entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MONCASH
        }
    }
}

enum class KycStatus(val label: String) {
    UNVERIFIED("Non vérifié"),
    PENDING("En cours de vérification"),
    VERIFIED("Vérifié"),
    REJECTED("Refusé");

    companion object {
        fun fromRaw(raw: String?): KycStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNVERIFIED
        }
    }
}

data class FiatWalletBalance(
    val currency: OneCurrency = OneCurrency.USD,
    val availableBalance: Double = 0.0,
    val lockedBalance: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun formattedAvailable(): String = when (currency) {
        OneCurrency.USD -> "$%,.2f".format(availableBalance)
        OneCurrency.HTG -> "%,.2f HTG".format(availableBalance)
        OneCurrency.USDT -> "%,.2f USDT".format(availableBalance)
    }

    fun formattedLocked(): String = when (currency) {
        OneCurrency.USD -> "$%,.2f".format(lockedBalance)
        OneCurrency.HTG -> "%,.2f HTG".format(lockedBalance)
        OneCurrency.USDT -> "%,.2f USDT".format(lockedBalance)
    }
}

data class OneUserProfile(
    val userId: String = "",
    val oneId: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val photoUrl: String = "",
    val walletAddress: String = "",
    val role: String = "user",
    val vipLevel: String = "Standard",
    val accountStatus: String = "ACTIVE",
    val isActive: Boolean = true,
    val emailVerified: Boolean = false,
    val kycStatus: KycStatus = KycStatus.UNVERIFIED,
    val hasPinConfigured: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val pinFailedAttempts: Int = 0,
    val pinLockedUntil: Long = 0L,
    val twoFactorEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val dailyLimitUsd: Double = 2000.0,
    val singleTxLimitUsd: Double = 500.0,
    val referralCode: String = "",
    val referredBy: String = "",
    val createdAt: Long = 0L,
    val lastLoginAt: Long = 0L
)

data class UserDirectoryEntry(
    val userId: String = "",
    val oneId: String = "",
    val displayName: String = "",
    val emailLower: String = "",
    val phoneNumber: String = "",
    val phoneNormalized: String = "",
    val photoUrl: String = "",
    val accountStatus: String = "ACTIVE",
    val isActive: Boolean = true,
    val referralCode: String = "",
    val isVerified: Boolean = false
) {
    val isEligibleRecipient: Boolean
        get() = isActive && accountStatus.equals("ACTIVE", ignoreCase = true) && userId.isNotBlank()
}

data class DepositRecord(
    val id: String = "",
    val referenceCode: String = "",
    val userId: String = "",
    val userName: String = "",
    val method: PaymentRail = PaymentRail.MONCASH,
    val currency: OneCurrency = OneCurrency.HTG,
    val amount: Double = 0.0,
    val feeAmount: Double = 0.0,
    val netAmount: Double = 0.0,
    val recipientNumber: String = "",
    val beneficiaryName: String = "ONE WALLET",
    val transactionNumber: String = "",
    val normalizedTxKey: String = "",
    val proofImageData: String = "",
    val note: String = "",
    val status: String = "PENDING_VERIFICATION",
    val adminNote: String = "",
    val provider: String = "MANUAL",
    val rawMethod: String = method.id,
    val credited: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isHistoricalUsdt: Boolean
        get() = rawMethod.equals("USDT", ignoreCase = true) || currency == OneCurrency.USDT

    val displayMethodName: String
        get() = if (rawMethod.equals("USDT", ignoreCase = true)) "USDT (Historique)" else method.displayName
}

data class WithdrawalRecord(
    val id: String = "",
    val referenceCode: String = "",
    val userId: String = "",
    val userName: String = "",
    val method: PaymentRail = PaymentRail.MONCASH,
    val currency: OneCurrency = OneCurrency.HTG,
    val amount: Double = 0.0,
    val feeAmount: Double = 0.0,
    val netPayout: Double = 0.0,
    val destinationAccount: String = "",
    val status: String = "PENDING",
    val pinVerified: Boolean = false,
    val adminNote: String = "",
    val rawMethod: String = method.id,
    val provider: String = "MANUAL",
    val beneficiaryName: String = "",
    val idempotencyKey: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val isHistoricalUsdt: Boolean
        get() = rawMethod.equals("USDT", ignoreCase = true) || currency == OneCurrency.USDT

    val displayMethodName: String
        get() = if (rawMethod.equals("USDT", ignoreCase = true)) "USDT (Historique)" else method.displayName
}

data class TransferRecord(
    val id: String = "",
    val referenceCode: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderOneId: String = "",
    val senderPhotoUrl: String = "",
    val recipientId: String = "",
    val recipientName: String = "",
    val recipientOneId: String = "",
    val recipientPhone: String = "",
    val recipientPhotoUrl: String = "",
    val currency: OneCurrency = OneCurrency.USD,
    val amount: Double = 0.0,
    val feeAmount: Double = 0.0,
    val totalDebited: Double = 0.0,
    val note: String = "",
    val authMethod: String = "PIN",
    val idempotencyKey: String = "",
    val status: String = "COMPLETED",
    val createdAt: Long = System.currentTimeMillis()
)

data class VirtualCardRequestRecord(
    val id: String = "",
    val userId: String = "",
    val holderName: String = "",
    val cardType: String = "VISA_VIRTUAL",
    val providerStatus: String = "COMING_SOON",
    val status: String = "WAITLISTED",
    val isFrozen: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class KycSubmissionRecord(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val documentType: String = "CNI",
    val documentNumber: String = "",
    val country: String = "Haïti",
    val documentPhotoUri: String = "",
    val status: String = "PENDING",
    val adminNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class WalletNotification(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "GENERAL",
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class SecurityLogEntry(
    val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class DoubleEntryLedgerRecord(
    val id: String = "",
    val referenceId: String = "",
    val idempotencyKey: String = "",
    val operationType: String = "",
    val debitAccount: String = "",
    val creditAccount: String = "",
    val userId: String = "",
    val counterpartyId: String = "",
    val currency: String = "USD",
    val amount: Double = 0.0,
    val feeAmount: Double = 0.0,
    val status: String = "RECORDED",
    val hash: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class ReferralConfig(
    val pointsPerReferral: Int = 500,
    val refereeWelcomePoints: Int = 100,
    val pointsPerUsd: Int = 100,
    val minConvertPoints: Int = 100,
    val maxConvertPoints: Int = 100_000,
    val isEnabled: Boolean = true
) {
    val usdPerPoint: Double
        get() = if (pointsPerUsd > 0) 1.0 / pointsPerUsd.toDouble() else 0.01
}

data class ReferralWallet(
    val userId: String = "",
    val pointsBalance: Int = 0,
    val totalPointsEarned: Int = 0,
    val totalPointsConverted: Int = 0,
    val totalCashbackUsd: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class ReferralRecord(
    val id: String = "",
    val referrerId: String = "",
    val referrerCode: String = "",
    val referrerName: String = "",
    val referredUserId: String = "",
    val referredUserName: String = "",
    val referredUserOneId: String = "",
    val status: String = "REGISTERED",
    val pointsAwarded: Boolean = false,
    val pointsAmount: Int = 0,
    val welcomePointsAmount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val validatedAt: Long = 0L
)

data class ReferralTransactionRecord(
    val id: String = "",
    val referenceCode: String = "",
    val userId: String = "",
    val type: String = "POINTS_EARNED",
    val referralId: String = "",
    val counterpartyName: String = "",
    val counterpartyOneId: String = "",
    val pointsReceived: Int = 0,
    val pointsConverted: Int = 0,
    val usdCredited: Double = 0.0,
    val status: String = "CREDITED",
    val createdAt: Long = System.currentTimeMillis()
)

data class ProviderConfig(
    val oneCardEnabled: Boolean = false,
    val providerName: String = ""
)

data class CurrencyWalletSummary(
    val currency: OneCurrency,
    val availableBalance: Double,
    val lockedBalance: Double,
    val pendingDepositAmount: Double,
    val pendingWithdrawalAmount: Double,
    val confirmedDepositsTotal: Double = 0.0,
    val confirmedWithdrawalsTotal: Double = 0.0
) {
    val totalPendingOrLocked: Double
        get() = lockedBalance + pendingDepositAmount
}

data class CurrencyFinancialTotals(
    val currency: OneCurrency,
    val totalApprovedDeposits: Double = 0.0,
    val totalApprovedWithdrawals: Double = 0.0,
    val totalIncomingTransfers: Double = 0.0,
    val totalOutgoingTransfers: Double = 0.0,
    val approvedTransactionsCount: Int = 0,
    val totalFeesCollected: Double = 0.0,
    val totalVolume: Double = 0.0
)

data class FinancialDashboardMetrics(
    val htg: CurrencyFinancialTotals = CurrencyFinancialTotals(OneCurrency.HTG),
    val usd: CurrencyFinancialTotals = CurrencyFinancialTotals(OneCurrency.USD),
    val totalApprovedCount: Int = 0,
    val pendingExcludedCount: Int = 0,
    val rejectedExcludedCount: Int = 0
)

data class FinancialAnomaly(
    val userId: String,
    val currency: OneCurrency,
    val type: String,
    val expectedAmount: Double,
    val actualAmount: Double,
    val discrepancy: Double,
    val description: String
)

data class FinancialAuditReport(
    val auditedAt: Long = System.currentTimeMillis(),
    val usersAudited: Int = 0,
    val approvedTransactionsChecked: Int = 0,
    val htgExpectedNetTotal: Double = 0.0,
    val htgActualWalletTotal: Double = 0.0,
    val usdExpectedNetTotal: Double = 0.0,
    val usdActualWalletTotal: Double = 0.0,
    val anomalies: List<FinancialAnomaly> = emptyList(),
    val summaryMessage: String = ""
) {
    val hasDiscrepancies: Boolean
        get() = anomalies.isNotEmpty()
}



