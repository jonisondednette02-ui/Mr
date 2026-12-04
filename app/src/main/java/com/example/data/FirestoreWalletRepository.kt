package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminConfig
import com.example.model.CryptoAsset
import com.example.model.NetworkInfo
import com.example.model.TradingPair
import com.example.model.TransactionItem
import com.example.model.TransactionType
import com.example.model.WalletNotification
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreWalletRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    val alchemyClient = AlchemyWeb3Client()

    val networks: List<NetworkInfo> = listOf(
        NetworkInfo("multi", "Multi-Chain", "ALL", "18 Gwei", true),
        NetworkInfo("eth", "Ethereum Mainnet", "ETH", "18 Gwei", true),
        NetworkInfo("btc", "Bitcoin Mainnet", "BTC", "14 sat/vB", true),
        NetworkInfo("sol", "Solana Mainnet", "SOL", "0.000005 SOL", true),
        NetworkInfo("bnb", "BNB Smart Chain", "BNB", "3 Gwei", true)
    )

    val tradingPairs: List<TradingPair> = emptyList()

    private fun requireUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Session Google requise pour accéder au portefeuille.")
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.guardFirestore(
        op: OperationType,
        path: String,
        expectedUid: String? = null
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        val sameUser = expectedUid == null || auth.currentUser?.uid == expectedUid
        if (toLog != null && sameUser && auth.currentUser != null) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }

    private data class SeedAsset(
        val id: String,
        val symbol: String,
        val name: String,
        val defaultPriceUsd: Double,
        val network: String,
        val colorHex: Long
    )

    private val defaultCryptoAssets = listOf(
        SeedAsset("btc", "BTC", "Bitcoin", 0.0, "Bitcoin Mainnet", 0xFFF7931A),
        SeedAsset("eth", "ETH", "Ethereum", 0.0, "Ethereum Mainnet", 0xFF627EEA),
        SeedAsset("usdt", "USDT", "Tether USD", 1.0, "TRC20 / ERC20", 0xFF26A17B),
        SeedAsset("sol", "SOL", "Solana", 0.0, "Solana Mainnet", 0xFF9945FF),
        SeedAsset("bnb", "BNB", "BNB", 0.0, "BNB Smart Chain", 0xFFF3BA2F)
    )

    suspend fun initializeUserIfNeeded(uid: String, displayName: String, email: String) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return
        val path = "users/$uid/crypto_assets"
        try {
            val assetsRef = db.collection("users").document(uid).collection("crypto_assets")
            val existingSnap = assetsRef.get().await()
            val existingIds = existingSnap.documents.map { it.id }.toSet()
            val missing = defaultCryptoAssets.filter { it.id !in existingIds }
            if (missing.isEmpty()) return

            val batch = db.batch()
            missing.forEach { asset ->
                batch.set(
                    assetsRef.document(asset.id),
                    mapOf(
                        "userId" to uid,
                        "symbol" to asset.symbol,
                        "name" to asset.name,
                        "balance" to 0.0,
                        "currentPriceUsd" to asset.defaultPriceUsd,
                        "change24hPercent" to 0.0,
                        "network" to asset.network,
                        "colorHex" to asset.colorHex,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    fun observeAssets(uid: String): Flow<List<CryptoAsset>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "users/$uid/crypto_assets"
        return flow {
            emitAll(
                db.collection("users").document(uid).collection("crypto_assets")
                    .snapshots()
                    .map { snap ->
                        snap.documents.map { doc ->
                            CryptoAsset(
                                id = doc.id,
                                symbol = doc.getString("symbol") ?: doc.id.uppercase(),
                                name = doc.getString("name") ?: doc.id.uppercase(),
                                balance = doc.doubleVal("balance"),
                                currentPriceUsd = doc.doubleVal("currentPriceUsd"),
                                change24hPercent = doc.doubleVal("change24hPercent"),
                                sparkline = emptyList(),
                                network = doc.getString("network") ?: "Multi-Chain",
                                colorHex = doc.longVal("colorHex", 0xFF00F0FF)
                            )
                        }
                    }
                    .guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeTransactions(uid: String): Flow<List<TransactionItem>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "users/$uid/wallet_transactions"
        return flow {
            emitAll(
                db.collection("users").document(uid).collection("wallet_transactions")
                    .snapshots()
                    .map { snap ->
                        snap.documents.map { doc ->
                            val rawType = doc.getString("type") ?: TransactionType.DEPOSIT.name
                            val parsedType = TransactionType.entries.firstOrNull {
                                it.name.equals(rawType, ignoreCase = true)
                            } ?: TransactionType.DEPOSIT
                            TransactionItem(
                                id = doc.id,
                                type = parsedType,
                                title = doc.getString("title") ?: "",
                                subtitle = doc.getString("subtitle") ?: "",
                                amountCrypto = doc.getString("amountCrypto") ?: "",
                                amountUsd = doc.doubleVal("amountUsd"),
                                timestamp = doc.tsMillis("createdAt"),
                                status = doc.getString("status") ?: "Confirmed",
                                txHash = doc.getString("txHash") ?: doc.id,
                                network = doc.getString("network") ?: "ONE WALLET",
                                feeUsd = doc.doubleVal("feeUsd"),
                                isPositive = doc.getBoolean("positive") ?: false,
                                currency = doc.getString("currency") ?: "USD",
                                nativeAmount = doc.doubleVal("nativeAmount"),
                                referenceCode = doc.getString("referenceCode") ?: "",
                                userName = doc.getString("userName") ?: "",
                                paymentMethod = doc.getString("paymentMethod") ?: "ONE WALLET"
                            )
                        }.sortedByDescending { it.timestamp }
                    }
                    .guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeUserNotifications(uid: String): Flow<List<WalletNotification>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "users/$uid/notifications"
        return flow {
            emitAll(
                db.collection("users").document(uid).collection("notifications")
                    .snapshots()
                    .map { snap ->
                        snap.documents.map { doc ->
                            WalletNotification(
                                id = doc.id,
                                userId = doc.getString("userId") ?: uid,
                                title = doc.getString("title") ?: "",
                                body = doc.getString("body") ?: "",
                                type = doc.getString("type") ?: "GENERAL",
                                isRead = doc.getBoolean("read") ?: false,
                                timestamp = doc.tsMillis("createdAt")
                            )
                        }.sortedByDescending { it.timestamp }
                    }
                    .guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeAllUsers(): Flow<List<Map<String, Any>>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        val path = "users"
        return flow {
            emitAll(
                db.collection(path).snapshots().map { snap ->
                    snap.documents.map { doc ->
                        mapOf<String, Any>(
                            "userId" to doc.id,
                            "displayName" to (doc.getString("displayName") ?: "Utilisateur"),
                            "email" to (doc.getString("email") ?: ""),
                            "role" to (doc.getString("role") ?: "user"),
                            "oneId" to (doc.getString("oneId") ?: "—"),
                            "kycStatus" to (doc.getString("kycStatus") ?: "UNVERIFIED"),
                            "accountStatus" to (doc.getString("accountStatus") ?: "ACTIVE")
                        )
                    }
                }.guardFirestore(OperationType.LIST, path)
            )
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
        val assetId = assetSymbol.trim().lowercase()
        val path = "users/$uid/crypto_assets/$assetId"
        return try {
            val activeUid = requireUid()
            if (activeUid != uid) return false
            val assetRef = db.collection("users").document(uid).collection("crypto_assets").document(assetId)
            val txId = "send_${UUID.randomUUID().toString().take(12)}"
            val txRef = db.collection("users").document(uid).collection("wallet_transactions").document(txId)
            val cleanRecipient = recipient.trim()
            val cleanNote = note.trim()

            db.runTransaction { tx ->
                val snap = tx.get(assetRef)
                if (!snap.exists()) throw IllegalStateException("Actif introuvable.")
                val bal = snap.doubleVal("balance")
                val price = snap.doubleVal("currentPriceUsd")
                if (amount <= 0.0 || bal < amount) {
                    throw IllegalStateException("Solde $assetSymbol insuffisant.")
                }
                tx.update(
                    assetRef,
                    mapOf(
                        "balance" to (bal - amount).coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.SEND.name,
                        "title" to "Envoi $assetSymbol",
                        "subtitle" to if (cleanNote.isNotBlank()) "$cleanRecipient • $cleanNote" else cleanRecipient,
                        "amountCrypto" to "-${"%.4f".format(amount)} $assetSymbol",
                        "amountUsd" to amount * price,
                        "status" to "Confirmed",
                        "txHash" to "0x${txId.removePrefix("send_")}",
                        "network" to network,
                        "feeUsd" to feeUsd,
                        "positive" to false,
                        "currency" to assetSymbol,
                        "nativeAmount" to amount,
                        "referenceCode" to txId.uppercase(),
                        "userName" to "",
                        "paymentMethod" to network,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            false
        }
    }

    suspend fun markNotificationAsRead(uid: String, id: String) {
        if (uid.isBlank() || id.isBlank() || auth.currentUser?.uid != uid) return
        val path = "users/$uid/notifications/$id"
        try {
            db.document(path).update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun markAllNotificationsAsRead(uid: String) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return
        val path = "users/$uid/notifications"
        try {
            val snap = db.collection("users").document(uid).collection("notifications").get().await()
            val unread = snap.documents.filter { !(it.getBoolean("read") ?: false) }
            if (unread.isEmpty()) return
            val batch = db.batch()
            unread.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun deleteNotification(uid: String, id: String) {
        if (uid.isBlank() || id.isBlank() || auth.currentUser?.uid != uid) return
        val path = "users/$uid/notifications/$id"
        try {
            db.document(path).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun deleteReadNotifications(uid: String) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return
        val path = "users/$uid/notifications"
        try {
            val snap = db.collection("users").document(uid).collection("notifications").get().await()
            val readDocs = snap.documents.filter { it.getBoolean("read") == true }
            if (readDocs.isEmpty()) return
            val batch = db.batch()
            readDocs.forEach { doc -> batch.delete(doc.reference) }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }
}
