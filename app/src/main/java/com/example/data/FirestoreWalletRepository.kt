package com.example.data

import com.example.model.AdminConfig
import com.example.model.CryptoAsset
import com.example.model.HISTORY_TRANSACTION_TYPES
import com.example.model.NetworkInfo
import com.example.model.TradingPair
import com.example.model.TransactionItem
import com.example.model.WalletNotification
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class FirestoreWalletRepository(private val backend: SupabaseBackend) {
    val alchemyClient = AlchemyWeb3Client()

    val networks: List<NetworkInfo> = listOf(
        NetworkInfo("multi", "Multi-Chain", "ALL", "18 Gwei", true),
        NetworkInfo("eth", "Ethereum Mainnet", "ETH", "18 Gwei", true),
        NetworkInfo("btc", "Bitcoin Mainnet", "BTC", "14 sat/vB", true),
        NetworkInfo("sol", "Solana Mainnet", "SOL", "0.000005 SOL", true),
        NetworkInfo("bnb", "BNB Smart Chain", "BNB", "3 Gwei", true)
    )

    val tradingPairs: List<TradingPair> = emptyList()

    private fun currentUid(): String? = backend.currentUser.value?.id

    private fun requireUser(uid: String) {
        if (uid.isBlank() || currentUid() != uid) {
            throw IllegalStateException("La session Supabase ne correspond pas à cet utilisateur.")
        }
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = backend.currentUser.value ?: return false
        return user.email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true) && user.emailVerified
    }

    private fun query(vararg values: Pair<String, String>): String = backend.query(*values)

    private fun args(vararg values: Pair<String, Any?>): JSONObject =
        JSONObject().also { json -> values.forEach { (key, value) -> json.put(key, value) } }

    private suspend fun call(name: String, vararg values: Pair<String, Any?>): JSONObject {
        val result = backend.rpc(name, args(*values))
        if (!result.isNull("ok") && !result.optBoolean("ok")) {
            val reason = result.stringVal("error").ifBlank { result.stringVal("message") }
            throw IllegalStateException(reason.ifBlank { "L’opération Supabase a été refusée." })
        }
        return result
    }

    private fun jsonArrayFlow(table: String, vararg filters: Pair<String, String>): Flow<JSONArray> =
        backend.observe(table, query("select" to "*", *filters))

    suspend fun initializeUserIfNeeded(uid: String, displayName: String, email: String) {
        requireUser(uid)
        call("ensure_wallet_account")
        call("initialize_wallet_crypto_assets")
    }

    fun observeAssets(uid: String): Flow<List<CryptoAsset>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow("crypto_assets", "user_id" to "eq.$uid")
            .map { rows -> rows.toObjects { it.toCryptoAsset() } }
    }

    fun observeTransactions(uid: String): Flow<List<TransactionItem>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "wallet_transactions",
            "user_id" to "eq.$uid",
            "type" to "in.(${HISTORY_TRANSACTION_TYPES.joinToString(",") { it.name }})",
            "order" to "created_at.desc"
        ).map { rows ->
            rows.toObjects { it.toTransactionItem() }
                .filterNotNull()
                .filter { it.type in HISTORY_TRANSACTION_TYPES }
        }
    }

    fun observeUserNotifications(uid: String): Flow<List<WalletNotification>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "notifications",
            "user_id" to "eq.$uid",
            "order" to "created_at.desc"
        ).map { rows -> rows.toObjects { it.toWalletNotification(uid) } }
    }

    fun observeAllUsers(): Flow<List<Map<String, Any>>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        return backend.observe(
            "profiles",
            query(
                "select" to "id,display_name,role,one_id,kyc_status,account_status",
                "order" to "created_at.desc"
            )
        ).map { rows ->
            rows.toObjects { row ->
                val uid = row.stringVal("id")
                val identity = backend.currentUser.value
                mapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to row.stringVal("display_name", "Utilisateur"),
                    "email" to if (uid == identity?.id) identity.email else "",
                    "role" to row.stringVal("role", "user"),
                    "oneId" to row.stringVal("one_id", "—"),
                    "kycStatus" to row.stringVal("kyc_status", "UNVERIFIED"),
                    "accountStatus" to row.stringVal("account_status", "ACTIVE")
                )
            }
        }
    }

    suspend fun sendCrypto(
        uid: String,
        assetSymbol: String,
        recipient: String,
        amount: Double,
        note: String,
        network: String,
        feeUsd: Double
    ): Boolean {
        requireUser(uid)
        // The RPC requires a PIN and a configured chain worker; this API supplies neither.
        return false
    }

    suspend fun markNotificationAsRead(uid: String, id: String) {
        if (uid.isBlank() || id.isBlank()) return
        requireUser(uid)
        call("mark_wallet_notification_read", "p_notification_id" to id)
    }

    suspend fun markAllNotificationsAsRead(uid: String) {
        if (uid.isBlank()) return
        requireUser(uid)
        call("mark_all_wallet_notifications_read")
    }

    suspend fun deleteNotification(uid: String, id: String) {
        if (uid.isBlank() || id.isBlank()) return
        requireUser(uid)
        call("delete_wallet_notification", "p_notification_id" to id)
    }

    suspend fun deleteReadNotifications(uid: String) {
        if (uid.isBlank()) return
        requireUser(uid)
        call("delete_read_wallet_notifications")
    }

    private fun <T> JSONArray.toObjects(mapper: (JSONObject) -> T): List<T> =
        (0 until length()).map { mapper(getJSONObject(it)) }
}
