package com.example.model

enum class TransactionType {
    SEND,
    RECEIVE,
    SWAP,
    BUY,
    STAKE,
    P2P_BUY,
    P2P_SELL,
    DEPOSIT,
    WITHDRAWAL,
    TRANSFER_SENT,
    TRANSFER_RECEIVED,
    EXCHANGE,
    MERCHANT_PAY,
    MERCHANT_RECEIVE,
    AFFILIATE_REWARD
}

/**
 * Types shown in the user's transaction history: deposits, withdrawals and
 * P2P transfers between ONE Wallet users. Everything else (crypto sends,
 * cashback conversions, legacy rows) is kept out of the history.
 */
val HISTORY_TRANSACTION_TYPES: Set<TransactionType> = setOf(
    TransactionType.DEPOSIT,
    TransactionType.WITHDRAWAL,
    TransactionType.TRANSFER_SENT,
    TransactionType.TRANSFER_RECEIVED
)

val TransactionType.isP2pTransfer: Boolean
    get() = this == TransactionType.TRANSFER_SENT || this == TransactionType.TRANSFER_RECEIVED

data class CryptoAsset(
    val id: String,
    val symbol: String,
    val name: String,
    val balance: Double,
    val currentPriceUsd: Double,
    val change24hPercent: Double,
    val sparkline: List<Double>,
    val network: String,
    val colorHex: Long,
    val iconBadge: String = symbol
) {
    val balanceUsd: Double
        get() = balance * currentPriceUsd

    val formattedPrice: String
        get() = if (currentPriceUsd >= 1.0) "$%,.2f".format(currentPriceUsd) else "$%,.4f".format(currentPriceUsd)

    val formattedBalance: String
        get() = if (balance % 1.0 == 0.0) "%,.0f".format(balance) else "%,.4f".format(balance).trimEnd('0').trimEnd('.')

    val formattedBalanceUsd: String
        get() = "$%,.2f".format(balanceUsd)

    val isPositive: Boolean
        get() = change24hPercent >= 0
}

data class TransactionItem(
    val id: String,
    val type: TransactionType,
    val title: String,
    val subtitle: String,
    val amountCrypto: String,
    val amountUsd: Double,
    val timestamp: Long,
    val status: String = "Confirmed",
    val txHash: String = "0x" + id.take(8) + "..." + id.takeLast(4),
    val network: String = "ONE WALLET",
    val feeUsd: Double = 0.0,
    val isPositive: Boolean = false,
    val currency: String = "USD",
    val nativeAmount: Double = amountUsd,
    val referenceCode: String = txHash,
    val userName: String = "",
    val paymentMethod: String = network
) {
    val formattedUsd: String
        get() = when {
            currency == "HTG" -> (if (isPositive) "+" else "-") + "%,.2f HTG".format(nativeAmount)
            currency == "USDT" -> (if (isPositive) "+" else "-") + "%,.2f USDT".format(nativeAmount)
            else -> (if (isPositive) "+$" else "-$") + "%,.2f".format(amountUsd)
        }
}

data class NetworkInfo(
    val id: String,
    val name: String,
    val symbol: String,
    val gasPriceGwei: String,
    val isMainnet: Boolean = true
)

data class TradingPair(
    val symbol: String, // e.g. "BTC/USDT"
    val baseAsset: String, // "BTC"
    val quoteAsset: String, // "USDT"
    val price: Double,
    val change24h: Double,
    val high24h: Double,
    val low24h: Double,
    val volume24hUsd: String,
    val sparkline: List<Double>
)

enum class AppScreen {
    // 4 Main Bottom Nav Tabs
    HOME,
    GIFT_CARDS,
    WALLET,
    ACTIVITY,
    PROFILE,
    // Primary Actions (Accueil)
    DEPOSIT,
    WITHDRAW,
    TRANSFER,
    QR_PAY,
    VIRTUAL_CARD,
    CRYPTO_WALLET,
    // Crypto Send / Receive & Utility Screens
    SEND,
    RECEIVE,
    ADMIN_DASHBOARD,
    NOTIFICATIONS,
    REFERRAL_CASHBACK
}
