package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminConfig
import com.example.model.DepositRecord
import com.example.model.FiatWalletBalance
import com.example.model.FinancialAnomaly
import com.example.model.FinancialAuditReport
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
import com.example.model.TransactionType
import com.example.model.TransferRecord
import com.example.model.UserDirectoryEntry
import com.example.model.VirtualCardRequestRecord
import com.example.model.WithdrawalRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.UUID
import kotlin.math.abs

class OneFinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        fun create(context: Context): OneFinanceRepository = OneFinanceRepository(context)
    }

    private val APPROVED_DEPOSIT_STATUSES = setOf("APPROVED", "COMPLETED", "CONFIRMED", "CREDITED")
    private val APPROVED_WITHDRAWAL_STATUSES = setOf("COMPLETED", "CONFIRMED", "APPROVED", "SENT")
    private val INFLIGHT_WITHDRAWAL_STATUSES = setOf("PENDING", "RESERVED", "PROCESSING")
    private val COMPLETED_TRANSFER_STATUSES = setOf("COMPLETED", "CONFIRMED", "APPROVED")

    private fun requireUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Session Google requise pour effectuer cette opération.")
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.guardFirestore(op: OperationType, path: String, expectedUid: String? = null): Flow<T> {
        return catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            val stillValidUser = expectedUid == null || auth.currentUser?.uid == expectedUid
            if (toLog != null && stillValidUser && auth.currentUser != null) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }
    }

    // =========================================================================
    // CONFIG & PROVIDER READINESS
    // =========================================================================
    fun observeProviderConfig(): Flow<ProviderConfig> {
        if (auth.currentUser == null) return flowOf(ProviderConfig())
        val path = "app_config/provider_config"
        return db.document(path).snapshots().map { doc ->
            if (doc.exists()) doc.toProviderConfig() else ProviderConfig()
        }.guardFirestore(OperationType.GET, path)
    }

    fun observeReferralConfig(): Flow<ReferralConfig> {
        if (auth.currentUser == null) return flowOf(ReferralConfig())
        val path = "app_config/referral_config"
        return db.document(path).snapshots().map { doc ->
            if (doc.exists()) doc.toReferralConfig() else ReferralConfig()
        }.guardFirestore(OperationType.GET, path)
    }

    // =========================================================================
    // WALLETS & ACCOUNT INITIALIZATION
    // =========================================================================
    suspend fun refreshFiatWallets(uid: String): List<FiatWalletBalance> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            return OneCurrency.entries.map { FiatWalletBalance(currency = it) }
        }
        val path = "users/$uid/fiat_wallets"
        return try {
            val snap = db.collection("users").document(uid).collection("fiat_wallets").get().await()
            val byCode = snap.documents.associateBy { it.getString("currency") ?: it.id }
            OneCurrency.entries.map { cur ->
                val doc = byCode[cur.code]
                FiatWalletBalance(
                    currency = cur,
                    availableBalance = doc?.doubleVal("availableBalance") ?: 0.0,
                    lockedBalance = doc?.doubleVal("lockedBalance") ?: 0.0,
                    updatedAt = doc?.tsMillis("updatedAt") ?: System.currentTimeMillis()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            OneCurrency.entries.map { FiatWalletBalance(currency = it) }
        }
    }

    suspend fun ensureOneAccountInitialized(
        uid: String,
        displayName: String,
        email: String,
        emailVerified: Boolean,
        phoneNumber: String = "",
        photoUrl: String = "",
        firstName: String = "",
        lastName: String = ""
    ): Boolean {
        if (uid.isBlank()) return false
        val path = "users/$uid"
        return try {
            val currentUser = auth.currentUser ?: return false
            if (currentUser.uid != uid) return false

            val cleanEmail = email.trim().ifBlank { currentUser.email ?: "" }
            val emailLower = cleanEmail.lowercase()
            val isAdmin = emailLower == AdminConfig.ADMIN_EMAIL.lowercase() && currentUser.isEmailVerified

            val cleanFirstInput = firstName.trim()
            val cleanLastInput = lastName.trim()
            val combinedInputName = listOf(cleanFirstInput, cleanLastInput)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            val safeName = combinedInputName.ifBlank {
                displayName.trim().ifBlank { currentUser.displayName ?: "Utilisateur ONE" }
            }
            val (derivedFirst, derivedLast) = com.example.ui.auth.AuthFormValidator.deriveFirstAndLastName(safeName)
            val safeFirst = cleanFirstInput.ifBlank { derivedFirst }
            val safeLast = cleanLastInput.ifBlank { derivedLast }

            val safePhoto = photoUrl.trim().ifBlank { currentUser.photoUrl?.toString() ?: "" }
            val safePhone = phoneNumber.trim()
            val phoneNorm = PhoneNumberHelper.normalize(safePhone)
            val oneId = FinancialCalculator.deriveOneId(uid)
            val referralCode = ReferralCodeHelper.deriveReferralCode(uid)

            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("user_directory").document(uid)
            val refWalletRef = userRef.collection("referral_wallet").document("summary")
            val walletRefs = OneCurrency.entries.associateWith { cur ->
                userRef.collection("fiat_wallets").document(cur.code)
            }

            // Read all documents before writing to prevent duplicates or overwrites
            val userSnap = userRef.get().await()
            val dirSnap = dirRef.get().await()
            val refWalletSnap = refWalletRef.get().await()
            val existingWallets = walletRefs.mapValues { (_, ref) -> ref.get().await() }

            val batch = db.batch()
            var hasWrites = false
            val isNewAccount = !userSnap.exists()

            if (isNewAccount) {
                hasWrites = true
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "oneId" to oneId,
                        "firstName" to safeFirst,
                        "lastName" to safeLast,
                        "displayName" to safeName,
                        "email" to cleanEmail,
                        "emailLower" to emailLower,
                        "phoneNumber" to safePhone,
                        "phoneNormalized" to phoneNorm,
                        "photoUrl" to safePhoto,
                        "walletAddress" to FinancialCalculator.deriveEvmAddress(uid),
                        "role" to if (isAdmin) "admin" else "user",
                        "vipLevel" to if (isAdmin) "Admin" else "Standard",
                        "accountStatus" to "ACTIVE",
                        "active" to true,
                        "emailVerified" to (emailVerified || currentUser.isEmailVerified),
                        "kycStatus" to "UNVERIFIED",
                        "hasPinConfigured" to false,
                        "pinHash" to "",
                        "pinSalt" to "",
                        "pinFailedAttempts" to 0,
                        "pinLockedUntil" to 0L,
                        "twoFactorEnabled" to false,
                        "biometricEnabled" to true,
                        "dailyLimitUsd" to 2000.0,
                        "singleTxLimitUsd" to 500.0,
                        "referralCode" to referralCode,
                        "referredBy" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "lastLoginAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>()
                val existingVerified = userSnap.getBoolean("emailVerified") ?: false
                if (!existingVerified && (emailVerified || currentUser.isEmailVerified)) {
                    updates["emailVerified"] = true
                }
                if ((userSnap.getString("photoUrl") ?: "").isBlank() && safePhoto.isNotBlank()) {
                    updates["photoUrl"] = safePhoto
                }
                if ((userSnap.getString("displayName") ?: "").isBlank() && safeName.isNotBlank()) {
                    updates["displayName"] = safeName
                }
                if ((userSnap.getString("firstName") ?: "").isBlank() && safeFirst.isNotBlank()) {
                    updates["firstName"] = safeFirst
                }
                if ((userSnap.getString("lastName") ?: "").isBlank() && safeLast.isNotBlank()) {
                    updates["lastName"] = safeLast
                }
                if ((userSnap.getString("phoneNumber") ?: "").isBlank() &&
                    safePhone.isNotBlank() &&
                    PhoneNumberHelper.isValidPhone(safePhone)
                ) {
                    updates["phoneNumber"] = safePhone
                    updates["phoneNormalized"] = phoneNorm
                }
                if (isAdmin && userSnap.getString("role") != "admin") {
                    updates["role"] = "admin"
                    updates["vipLevel"] = "Admin"
                }
                updates["lastLoginAt"] = FieldValue.serverTimestamp()
                updates["updatedAt"] = FieldValue.serverTimestamp()
                batch.update(userRef, updates)
                hasWrites = true
            }

            if (!dirSnap.exists()) {
                hasWrites = true
                batch.set(
                    dirRef,
                    mapOf(
                        "userId" to uid,
                        "oneId" to oneId,
                        "displayName" to safeName,
                        "emailHash" to if (emailLower.isNotBlank()) sha256Hex(emailLower) else "",
                        "phoneHash" to if (phoneNorm.isNotBlank()) sha256Hex(phoneNorm) else "",
                        "photoUrl" to safePhoto,
                        "accountStatus" to "ACTIVE",
                        "active" to true,
                        "referralCode" to referralCode,
                        "verified" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if ((dirSnap.getString("phoneHash") ?: "").isBlank() && phoneNorm.isNotBlank()) {
                hasWrites = true
                batch.update(
                    dirRef,
                    mapOf(
                        "phoneHash" to sha256Hex(phoneNorm),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            existingWallets.forEach { (cur, snap) ->
                if (!snap.exists()) {
                    hasWrites = true
                    batch.set(
                        walletRefs.getValue(cur),
                        mapOf(
                            "userId" to uid,
                            "currency" to cur.code,
                            "availableBalance" to 0.0,
                            "lockedBalance" to 0.0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (!refWalletSnap.exists()) {
                hasWrites = true
                batch.set(
                    refWalletRef,
                    mapOf(
                        "userId" to uid,
                        "pointsBalance" to 0,
                        "totalPointsEarned" to 0,
                        "totalPointsConverted" to 0,
                        "totalCashbackUsd" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (hasWrites) {
                batch.commit().await()
            }
            isNewAccount
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            false
        }
    }

    suspend fun updateContactAndPhoto(
        uid: String,
        phoneNumber: String,
        photoDataUrl: String?,
        displayName: String?
    ): Result<Unit> {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isNotBlank() && !PhoneNumberHelper.isValidPhone(cleanPhone)) {
            return Result.failure(IllegalArgumentException("Numéro de téléphone invalide (7 à 15 chiffres)."))
        }
        val path = "users/$uid"
        return try {
            requireUid()
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("user_directory").document(uid)
            val existing = userRef.get().await()
            if (!existing.exists()) {
                return Result.failure(IllegalStateException("Profil introuvable."))
            }
            val newName = displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: (existing.getString("displayName") ?: "Utilisateur ONE")
            val (derivedFirst, derivedLast) = com.example.ui.auth.AuthFormValidator.deriveFirstAndLastName(newName)
            val newPhoto = photoDataUrl ?: (existing.getString("photoUrl") ?: "")
            val phoneNorm = PhoneNumberHelper.normalize(cleanPhone)

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "firstName" to derivedFirst,
                    "lastName" to derivedLast,
                    "displayName" to newName,
                    "phoneNumber" to cleanPhone,
                    "phoneNormalized" to phoneNorm,
                    "photoUrl" to newPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                dirRef,
                mapOf(
                    "displayName" to newName,
                    "phoneHash" to if (phoneNorm.isNotBlank()) sha256Hex(phoneNorm) else "",
                    "photoUrl" to newPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<OneUserProfile> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(OneUserProfile(userId = uid))
        val path = "users/$uid"
        return flow {
            emitAll(
                db.document(path).snapshots().map { doc ->
                    if (doc.exists()) doc.toOneUserProfile(uid) else OneUserProfile(userId = uid)
                }.guardFirestore(OperationType.GET, path, uid)
            )
        }
    }

    fun observeFiatWallets(uid: String): Flow<List<FiatWalletBalance>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            return flowOf(OneCurrency.entries.map { FiatWalletBalance(currency = it) })
        }
        val path = "users/$uid/fiat_wallets"
        return flow {
            emitAll(
                db.collection("users").document(uid).collection("fiat_wallets").snapshots().map { snap ->
                    val map = snap.documents.associateBy { it.getString("currency") ?: it.id }
                    OneCurrency.entries.map { cur ->
                        val doc = map[cur.code]
                        FiatWalletBalance(
                            currency = cur,
                            availableBalance = doc?.doubleVal("availableBalance") ?: 0.0,
                            lockedBalance = doc?.doubleVal("lockedBalance") ?: 0.0,
                            updatedAt = doc?.tsMillis("updatedAt") ?: System.currentTimeMillis()
                        )
                    }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    // =========================================================================
    // MANUAL DEPOSITS (MONCASH / NATCASH ONLY)
    // =========================================================================
    fun observeUserDeposits(uid: String): Flow<List<DepositRecord>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "deposits"
        return flow {
            emitAll(
                db.collection(path).whereEqualTo("userId", uid).snapshots().map { snap ->
                    snap.documents.map { it.toDepositRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeAllDepositsForAdmin(): Flow<List<DepositRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        val path = "deposits"
        return flow {
            emitAll(
                db.collection(path).snapshots().map { snap ->
                    snap.documents.map { it.toDepositRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path)
            )
        }
    }

    suspend fun submitManualDeposit(
        uid: String,
        userName: String,
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        transactionNumber: String,
        proofImageData: String,
        note: String
    ): Result<DepositRecord> {
        val validation = ManualDepositValidator.validate(
            rail = rail,
            currency = currency,
            amount = amount,
            rawTransactionNumber = transactionNumber,
            proofImageData = proofImageData
        )
        val normalizedTx = validation.getOrElse { return Result.failure(it) }
        val cleanAmount = FinancialCalculator.roundTwo(amount)
        val fee = FinancialCalculator.calculateDepositFee(cleanAmount, rail)
        val netAmount = FinancialCalculator.roundTwo((cleanAmount - fee).coerceAtLeast(0.0))
        val depositId = UUID.randomUUID().toString()
        val refCode = LedgerHashUtils.newReferenceCode("DEP")
        val lockKey = ManualDepositValidator.buildDuplicateLockKey(rail, normalizedTx)
        val safeName = userName.ifBlank { "Utilisateur ONE" }
        val cleanProof = proofImageData.trim()
        val cleanNote = note.trim()
        val path = "deposits/$depositId"

        return try {
            requireUid()
            val lockRef = db.collection("deposit_tx_locks").document(lockKey)
            val depositRef = db.collection("deposits").document(depositId)
            val walletTxRef = db.collection("users").document(uid).collection("wallet_transactions").document("dep_$depositId")
            val tlogRef = db.collection("transactions_log").document("tlog_dep_req_${depositId.take(16)}")
            val notifRef = db.collection("users").document(uid).collection("notifications").document("notif_dep_$depositId")
            val secRef = db.collection("users").document(uid).collection("security_logs").document("sec_dep_$depositId")

            db.runTransaction { tx ->
                val lockSnap = tx.get(lockRef)
                if (lockSnap.exists()) {
                    throw IllegalStateException("Ce numéro de transaction (${transactionNumber.trim()}) a déjà été soumis.")
                }

                tx.set(
                    lockRef,
                    mapOf(
                        "depositId" to depositId,
                        "userId" to uid,
                        "rail" to rail.id,
                        "normalizedTxNumber" to normalizedTx,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    depositRef,
                    mapOf(
                        "referenceCode" to refCode,
                        "userId" to uid,
                        "userName" to safeName,
                        "method" to rail.id,
                        "rawMethod" to rail.id,
                        "currency" to currency.code,
                        "amount" to cleanAmount,
                        "feeAmount" to fee,
                        "netAmount" to netAmount,
                        "recipientNumber" to rail.depositAccountNumber,
                        "beneficiaryName" to rail.depositBeneficiary,
                        "transactionNumber" to transactionNumber.trim(),
                        "normalizedTxKey" to normalizedTx,
                        "proofImageData" to cleanProof,
                        "note" to cleanNote,
                        "status" to "PENDING_VERIFICATION",
                        "adminNote" to "",
                        "provider" to "MANUAL",
                        "credited" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    walletTxRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.DEPOSIT.name,
                        "title" to "Dépôt ${rail.displayName}",
                        "subtitle" to "Tx ${transactionNumber.trim()} • En attente de validation",
                        "amountCrypto" to "+${"%.2f".format(netAmount)} ${currency.code}",
                        "amountUsd" to if (currency == OneCurrency.USD) netAmount else 0.0,
                        "status" to "Pending",
                        "txHash" to refCode,
                        "network" to rail.displayName,
                        "feeUsd" to fee,
                        "positive" to true,
                        "currency" to currency.code,
                        "nativeAmount" to netAmount,
                        "referenceCode" to refCode,
                        "userName" to safeName,
                        "paymentMethod" to rail.displayName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    tlogRef,
                    mapOf(
                        "id_transaction" to depositId,
                        "utilisateur_id" to uid,
                        "type" to "DEPOT",
                        "montant" to netAmount,
                        "devise" to currency.code,
                        "statut" to "EN_ATTENTE",
                        "timestamp" to FieldValue.serverTimestamp(),
                        "reference_code" to refCode,
                        "frais" to fee,
                        "moyen_paiement" to rail.id
                    )
                )
                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to "Dépôt ${rail.displayName} enregistré",
                        "body" to "Demande $refCode (${"%.2f".format(cleanAmount)} ${currency.code}) en cours de vérification manuelle.",
                        "type" to "DEPOSIT",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    secRef,
                    mapOf(
                        "userId" to uid,
                        "eventType" to "DEPOSIT_SUBMITTED",
                        "description" to "Dépôt manuel ${rail.displayName} $refCode (${"%.2f".format(cleanAmount)} ${currency.code})",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()

            Result.success(
                DepositRecord(
                    id = depositId,
                    referenceCode = refCode,
                    userId = uid,
                    userName = safeName,
                    method = rail,
                    currency = currency,
                    amount = cleanAmount,
                    feeAmount = fee,
                    netAmount = netAmount,
                    recipientNumber = rail.depositAccountNumber,
                    beneficiaryName = rail.depositBeneficiary,
                    transactionNumber = transactionNumber.trim(),
                    normalizedTxKey = normalizedTx,
                    proofImageData = cleanProof,
                    note = cleanNote,
                    status = "PENDING_VERIFICATION",
                    adminNote = "",
                    provider = "MANUAL",
                    rawMethod = rail.id,
                    credited = false,
                    createdAt = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveDeposit(depositId: String, approve: Boolean, adminNote: String): Result<Unit> {
        val path = "deposits/$depositId"
        return try {
            requireUid()
            val depositRef = db.collection("deposits").document(depositId)
            val nowMs = System.currentTimeMillis()

            db.runTransaction { tx ->
                val depSnap = tx.get(depositRef)
                if (!depSnap.exists()) throw IllegalStateException("Dépôt introuvable.")

                val dep = depSnap.toDepositRecord()
                val upperStatus = dep.status.uppercase()
                if (upperStatus != "PENDING_VERIFICATION" && upperStatus != "PENDING") {
                    throw IllegalStateException("Ce dépôt a déjà été traité (${dep.status}).")
                }

                val walletRef = db.collection("users").document(dep.userId)
                    .collection("fiat_wallets").document(dep.currency.code)
                val walletSnap = tx.get(walletRef)

                val railName = dep.method.displayName
                val walletTxRef = db.collection("users").document(dep.userId)
                    .collection("wallet_transactions").document("dep_${dep.id}")

                if (approve) {
                    if (dep.credited) {
                        throw IllegalStateException("Ce dépôt a déjà été crédité.")
                    }
                    val creditAmount = FinancialCalculator.roundTwo(dep.netAmount.takeIf { it > 0.0 } ?: dep.amount)
                    if (creditAmount <= 0.0) {
                        throw IllegalStateException("Montant de dépôt invalide.")
                    }
                    val currentAvail = walletSnap.doubleVal("availableBalance")
                    if (walletSnap.exists()) {
                        tx.update(
                            walletRef,
                            mapOf(
                                "availableBalance" to FinancialCalculator.roundTwo(currentAvail + creditAmount),
                                "lastCreditTxId" to dep.id,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            walletRef,
                            mapOf(
                                "userId" to dep.userId,
                                "currency" to dep.currency.code,
                                "availableBalance" to creditAmount,
                                "lockedBalance" to 0.0,
                                "lastCreditTxId" to dep.id,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    tx.update(
                        depositRef,
                        mapOf(
                            "status" to "APPROVED",
                            "credited" to true,
                            "adminNote" to adminNote.trim(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        walletTxRef,
                        mapOf(
                            "userId" to dep.userId,
                            "type" to TransactionType.DEPOSIT.name,
                            "title" to "Dépôt $railName",
                            "subtitle" to "Réf. ${dep.referenceCode} • Approuvé",
                            "amountCrypto" to "+${"%.2f".format(creditAmount)} ${dep.currency.code}",
                            "amountUsd" to if (dep.currency == OneCurrency.USD) creditAmount else 0.0,
                            "status" to "Confirmed",
                            "txHash" to dep.referenceCode,
                            "network" to railName,
                            "feeUsd" to dep.feeAmount,
                            "positive" to true,
                            "currency" to dep.currency.code,
                            "nativeAmount" to creditAmount,
                            "referenceCode" to dep.referenceCode,
                            "userName" to dep.userName,
                            "paymentMethod" to railName,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("transactions_log").document("tlog_dep_ok_${dep.id.take(16)}"),
                        mapOf(
                            "id_transaction" to dep.id,
                            "utilisateur_id" to dep.userId,
                            "type" to "DEPOT",
                            "montant" to creditAmount,
                            "devise" to dep.currency.code,
                            "statut" to "APPROUVE",
                            "timestamp" to FieldValue.serverTimestamp(),
                            "reference_code" to dep.referenceCode,
                            "frais" to dep.feeAmount,
                            "moyen_paiement" to dep.method.id
                        )
                    )
                    val debitAcct = "ESCROW_${dep.method.id}"
                    val creditAcct = "USER_${dep.userId}_${dep.currency.code}"
                    tx.set(
                        db.collection("ledger_entries").document("ldg_dep_${dep.id.take(16)}"),
                        mapOf(
                            "referenceId" to dep.referenceCode,
                            "idempotencyKey" to "dep_credit_${dep.id}",
                            "operationType" to "DEPOSIT_CREDIT",
                            "debitAccount" to debitAcct,
                            "creditAccount" to creditAcct,
                            "userId" to dep.userId,
                            "counterpartyId" to "ONE_TREASURY",
                            "currency" to dep.currency.code,
                            "amount" to creditAmount,
                            "feeAmount" to dep.feeAmount,
                            "status" to "RECORDED",
                            "hash" to LedgerHashUtils.computeEntryHash(
                                dep.referenceCode,
                                debitAcct,
                                creditAcct,
                                creditAmount,
                                dep.currency.code,
                                nowMs
                            ),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("users").document(dep.userId)
                            .collection("notifications").document("notif_dep_ok_${dep.id}"),
                        mapOf(
                            "userId" to dep.userId,
                            "title" to "Dépôt approuvé (${dep.referenceCode})",
                            "body" to "+${"%.2f".format(creditAmount)} ${dep.currency.code} crédités sur votre portefeuille ONE WALLET.",
                            "type" to "DEPOSIT",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("users").document(dep.userId)
                            .collection("security_logs").document("sec_dep_ok_${dep.id}"),
                        mapOf(
                            "userId" to dep.userId,
                            "eventType" to "DEPOSIT_APPROVED",
                            "description" to "Dépôt ${dep.referenceCode} approuvé (+${"%.2f".format(creditAmount)} ${dep.currency.code})",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        depositRef,
                        mapOf(
                            "status" to "REJECTED",
                            "credited" to false,
                            "adminNote" to adminNote.trim(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        walletTxRef,
                        mapOf(
                            "userId" to dep.userId,
                            "type" to TransactionType.DEPOSIT.name,
                            "title" to "Dépôt $railName",
                            "subtitle" to "Réf. ${dep.referenceCode} • Refusé",
                            "amountCrypto" to "${"%.2f".format(dep.amount)} ${dep.currency.code}",
                            "amountUsd" to 0.0,
                            "status" to "Rejected",
                            "txHash" to dep.referenceCode,
                            "network" to railName,
                            "feeUsd" to dep.feeAmount,
                            "positive" to false,
                            "currency" to dep.currency.code,
                            "nativeAmount" to dep.amount,
                            "referenceCode" to dep.referenceCode,
                            "userName" to dep.userName,
                            "paymentMethod" to dep.method.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("transactions_log").document("tlog_dep_no_${dep.id.take(16)}"),
                        mapOf(
                            "id_transaction" to dep.id,
                            "utilisateur_id" to dep.userId,
                            "type" to "DEPOT",
                            "montant" to dep.amount,
                            "devise" to dep.currency.code,
                            "statut" to "REFUSE",
                            "timestamp" to FieldValue.serverTimestamp(),
                            "reference_code" to dep.referenceCode,
                            "frais" to dep.feeAmount,
                            "moyen_paiement" to dep.method.id
                        )
                    )
                    tx.set(
                        db.collection("users").document(dep.userId)
                            .collection("notifications").document("notif_dep_no_${dep.id}"),
                        mapOf(
                            "userId" to dep.userId,
                            "title" to "Dépôt refusé (${dep.referenceCode})",
                            "body" to "Motif : ${adminNote.trim().ifBlank { "Preuve non conforme" }}.",
                            "type" to "DEPOSIT",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // AUDIT & RECONCILIATION
    // =========================================================================
    suspend fun auditFinancialConsistencyReport(): Result<FinancialAuditReport> {
        return try {
            requireUid()
            val usersSnap = db.collection("users").get().await()
            val deposits = db.collection("deposits").get().await().documents.map { it.toDepositRecord() }
            val withdrawals = db.collection("withdrawals").get().await().documents.map { it.toWithdrawalRecord() }
            val transfers = db.collection("transfers").get().await().documents.map { it.toTransferRecord() }
            val cashbacks = db.collection("referral_transactions")
                .whereEqualTo("type", "CASHBACK_CONVERTED")
                .get().await().documents.map { it.toReferralTransactionRecord() }

            val actualMap = mutableMapOf<Pair<String, String>, Double>()
            for (uDoc in usersSnap.documents) {
                val wSnap = db.collection("users").document(uDoc.id).collection("fiat_wallets").get().await()
                for (w in wSnap.documents) {
                    val code = w.getString("currency") ?: w.id
                    actualMap[uDoc.id to code] = w.doubleVal("availableBalance")
                }
            }

            val expectedMap = computeExpectedBalances(deposits, withdrawals, transfers, cashbacks)
            val allKeys = (expectedMap.keys + actualMap.keys).distinct()
            val anomalies = mutableListOf<FinancialAnomaly>()
            var htgExpected = 0.0
            var htgActual = 0.0
            var usdExpected = 0.0
            var usdActual = 0.0

            for (key in allKeys) {
                val (uid, code) = key
                val currency = OneCurrency.fromCode(code)
                val exp = FinancialCalculator.roundTwo((expectedMap[key] ?: 0.0).coerceAtLeast(0.0))
                val act = FinancialCalculator.roundTwo(actualMap[key] ?: 0.0)
                if (currency == OneCurrency.HTG) {
                    htgExpected += exp
                    htgActual += act
                } else if (currency == OneCurrency.USD) {
                    usdExpected += exp
                    usdActual += act
                }
                val diff = FinancialCalculator.roundTwo(act - exp)
                if (abs(diff) > 0.01) {
                    anomalies += FinancialAnomaly(
                        userId = uid,
                        currency = currency,
                        type = if (diff > 0) "SURPLUS_DETECTE" else "DEFICIT_DETECTE",
                        expectedAmount = exp,
                        actualAmount = act,
                        discrepancy = diff,
                        description = "Écart $code sur $uid : attendu ${"%.2f".format(exp)}, réel ${"%.2f".format(act)}"
                    )
                }
            }

            val approvedCount = deposits.count { it.status.uppercase() in APPROVED_DEPOSIT_STATUSES } +
                withdrawals.count { it.status.uppercase() in APPROVED_WITHDRAWAL_STATUSES } +
                transfers.count { it.status.uppercase() in COMPLETED_TRANSFER_STATUSES }

            val summary = if (anomalies.isEmpty()) {
                "Audit OK : ${usersSnap.size()} compte(s), $approvedCount opération(s) validée(s), aucune anomalie détectée."
            } else {
                "Audit terminé : ${anomalies.size} écart(s) détecté(s) sur ${usersSnap.size()} compte(s)."
            }

            Result.success(
                FinancialAuditReport(
                    auditedAt = System.currentTimeMillis(),
                    usersAudited = usersSnap.size(),
                    approvedTransactionsChecked = approvedCount,
                    htgExpectedNetTotal = FinancialCalculator.roundTwo(htgExpected),
                    htgActualWalletTotal = FinancialCalculator.roundTwo(htgActual),
                    usdExpectedNetTotal = FinancialCalculator.roundTwo(usdExpected),
                    usdActualWalletTotal = FinancialCalculator.roundTwo(usdActual),
                    anomalies = anomalies,
                    summaryMessage = summary
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "audit")
            Result.failure(e)
        }
    }

    suspend fun adminAuditAndReconcileBalances(): Result<String> {
        return try {
            requireUid()
            val usersSnap = db.collection("users").get().await()
            val deposits = db.collection("deposits").get().await().documents.map { it.toDepositRecord() }
            val withdrawals = db.collection("withdrawals").get().await().documents.map { it.toWithdrawalRecord() }
            val transfers = db.collection("transfers").get().await().documents.map { it.toTransferRecord() }
            val cashbacks = db.collection("referral_transactions")
                .whereEqualTo("type", "CASHBACK_CONVERTED")
                .get().await().documents.map { it.toReferralTransactionRecord() }

            val expectedMap = computeExpectedBalances(deposits, withdrawals, transfers, cashbacks)
            val actualDocs = mutableMapOf<Pair<String, String>, DocumentSnapshot>()
            for (uDoc in usersSnap.documents) {
                val wSnap = db.collection("users").document(uDoc.id).collection("fiat_wallets").get().await()
                for (w in wSnap.documents) {
                    val code = w.getString("currency") ?: w.id
                    actualDocs[uDoc.id to code] = w
                }
            }

            val allKeys = (expectedMap.keys + actualDocs.keys).distinct()
            val batch = db.batch()
            var reconciledCount = 0

            for (key in allKeys) {
                val (uid, currencyCode) = key
                val expected = FinancialCalculator.roundTwo((expectedMap[key] ?: 0.0).coerceAtLeast(0.0))
                val existingDoc = actualDocs[key]
                val actual = FinancialCalculator.roundTwo(existingDoc?.doubleVal("availableBalance") ?: 0.0)
                if (abs(actual - expected) > 0.01) {
                    val ref = db.collection("users").document(uid)
                        .collection("fiat_wallets").document(currencyCode)
                    if (existingDoc != null && existingDoc.exists()) {
                        batch.update(
                            ref,
                            mapOf(
                                "availableBalance" to expected,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "currency" to currencyCode,
                                "availableBalance" to expected,
                                "lockedBalance" to 0.0,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    reconciledCount++
                }
            }

            if (reconciledCount > 0) {
                batch.commit().await()
            }

            Result.success(
                if (reconciledCount == 0) {
                    "Réconciliation terminée : tous les soldes Firestore sont parfaitement synchronisés."
                } else {
                    "Réconciliation terminée : $reconciledCount portefeuille(s) réaligné(s) avec le grand livre."
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "reconciliation")
            Result.failure(e)
        }
    }

    private fun computeExpectedBalances(
        deposits: List<DepositRecord>,
        withdrawals: List<WithdrawalRecord>,
        transfers: List<TransferRecord>,
        cashbacks: List<ReferralTransactionRecord>
    ): Map<Pair<String, String>, Double> {
        val map = mutableMapOf<Pair<String, String>, Double>()
        fun add(uid: String, currency: String, delta: Double) {
            if (uid.isBlank() || currency.isBlank()) return
            val key = uid to currency
            map[key] = (map[key] ?: 0.0) + delta
        }

        deposits.filter { it.status.uppercase() in APPROVED_DEPOSIT_STATUSES || it.credited }.forEach { dep ->
            val net = dep.netAmount.takeIf { it > 0.0 } ?: dep.amount
            add(dep.userId, dep.currency.code, net)
        }
        withdrawals.filter {
            it.status.uppercase() in APPROVED_WITHDRAWAL_STATUSES || it.status.uppercase() in INFLIGHT_WITHDRAWAL_STATUSES
        }.forEach { w ->
            add(w.userId, w.currency.code, -w.amount)
        }
        transfers.filter { it.status.uppercase() in COMPLETED_TRANSFER_STATUSES }.forEach { tr ->
            val debited = tr.totalDebited.takeIf { it > 0.0 } ?: tr.amount
            add(tr.senderId, tr.currency.code, -debited)
            add(tr.recipientId, tr.currency.code, tr.amount)
        }
        cashbacks.forEach { cb ->
            add(cb.userId, OneCurrency.USD.code, cb.usdCredited)
        }
        return map
    }

    // =========================================================================
    // MANUAL WITHDRAWALS (MONCASH / NATCASH ONLY)
    // =========================================================================
    fun observeUserWithdrawals(uid: String): Flow<List<WithdrawalRecord>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "withdrawals"
        return flow {
            emitAll(
                db.collection(path).whereEqualTo("userId", uid).snapshots().map { snap ->
                    snap.documents.map { it.toWithdrawalRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeAllWithdrawalsForAdmin(): Flow<List<WithdrawalRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        val path = "withdrawals"
        return flow {
            emitAll(
                db.collection(path).snapshots().map { snap ->
                    snap.documents.map { it.toWithdrawalRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path)
            )
        }
    }

    suspend fun submitWithdrawalRequest(
        uid: String,
        userProfile: OneUserProfile,
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        destinationAccount: String,
        pin: String,
        usdToHtgRate: Double?,
        usdtToUsdRate: Double?
    ): Result<WithdrawalRecord> {
        val cleanAmount = FinancialCalculator.roundTwo(amount)
        val approxUsd = FinancialCalculator.convertToUsdApprox(cleanAmount, currency, usdToHtgRate, usdtToUsdRate)
        FinancialCalculator.validateLimit(approxUsd, userProfile.singleTxLimitUsd)?.let {
            return Result.failure(IllegalStateException(it))
        }

        val now = System.currentTimeMillis()
        val withdrawalId = UUID.randomUUID().toString()
        val refCode = LedgerHashUtils.newReferenceCode("WDR")
        val path = "withdrawals/$withdrawalId"

        return try {
            requireUid()
            val userRef = db.collection("users").document(uid)
            val preUserSnap = userRef.get().await()
            if (!preUserSnap.exists()) {
                return Result.failure(IllegalStateException("Compte utilisateur introuvable."))
            }
            val dbUser = preUserSnap.toOneUserProfile(uid)
            if (!dbUser.hasPinConfigured) {
                return Result.failure(IllegalStateException("Veuillez configurer votre code PIN dans Profil avant de retirer."))
            }
            if (PinBruteForceGuard.isLocked(dbUser.pinLockedUntil, now)) {
                val secs = PinBruteForceGuard.remainingLockSeconds(dbUser.pinLockedUntil, now)
                return Result.failure(IllegalStateException("Code PIN temporairement verrouillé (${secs}s restantes)."))
            }
            if (!PinSecurityHelper.verifyPin(pin, dbUser.pinHash, dbUser.pinSalt)) {
                val failure = PinBruteForceGuard.nextFailureState(dbUser.pinFailedAttempts, now)
                userRef.update(
                    mapOf(
                        "pinFailedAttempts" to failure.newFailureCount,
                        "pinLockedUntil" to failure.lockedUntilMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val msg = if (failure.triggeredLockout) {
                    "Code PIN incorrect. Compte verrouillé pendant 5 minutes."
                } else {
                    "Code PIN incorrect (${failure.remainingAttempts} essai(s) restant(s))."
                }
                return Result.failure(IllegalArgumentException(msg))
            }
            if (dbUser.pinFailedAttempts > 0 || dbUser.pinLockedUntil > 0L) {
                userRef.update(
                    mapOf(
                        "pinFailedAttempts" to 0,
                        "pinLockedUntil" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val startOfDay = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val todayWithdrawals = db.collection("withdrawals")
                .whereEqualTo("userId", uid)
                .get()
                .await()
                .documents
                .map { it.toWithdrawalRecord() }
                .filter {
                    it.createdAt >= startOfDay &&
                        it.status.uppercase() !in setOf("REJECTED", "FAILED", "CANCELLED")
                }

            val usedTodayUsd = todayWithdrawals.sumOf { w ->
                FinancialCalculator.convertToUsdApprox(w.amount, w.currency, usdToHtgRate, usdtToUsdRate)
            }
            if (approxUsd > 0.0 && usedTodayUsd + approxUsd > dbUser.dailyLimitUsd) {
                return Result.failure(
                    IllegalStateException("Plafond journalier de retrait dépassé ($%,.2f USD/jour).".format(dbUser.dailyLimitUsd))
                )
            }

            val walletRef = userRef.collection("fiat_wallets").document(currency.code)
            val withdrawalRef = db.collection("withdrawals").document(withdrawalId)
            val walletTxRef = userRef.collection("wallet_transactions").document("wdr_$withdrawalId")
            val tlogRef = db.collection("transactions_log").document("tlog_wdr_req_${withdrawalId.take(16)}")
            val notifRef = userRef.collection("notifications").document("notif_wdr_$withdrawalId")
            val secRef = userRef.collection("security_logs").document("sec_wdr_$withdrawalId")
            val idemKey = LedgerHashUtils.newIdempotencyKey()
            val fee = FinancialCalculator.calculateWithdrawFee(cleanAmount, rail)
            val netPayout = FinancialCalculator.roundTwo((cleanAmount - fee).coerceAtLeast(0.0))

            var finalPhone = ""
            db.runTransaction { tx ->
                val walletSnap = tx.get(walletRef)
                val available = walletSnap.doubleVal("availableBalance")
                val locked = walletSnap.doubleVal("lockedBalance")

                val validatedPhone = WithdrawalInputValidator.validate(
                    rail = rail,
                    currency = currency,
                    amount = cleanAmount,
                    availableBalance = available,
                    rawDestinationPhone = destinationAccount
                ).getOrThrow()
                finalPhone = validatedPhone

                if (!walletSnap.exists()) {
                    throw IllegalStateException("Portefeuille ${currency.code} introuvable.")
                }

                tx.update(
                    walletRef,
                    mapOf(
                        "availableBalance" to FinancialCalculator.roundTwo((available - cleanAmount).coerceAtLeast(0.0)),
                        "lockedBalance" to FinancialCalculator.roundTwo(locked + cleanAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    withdrawalRef,
                    mapOf(
                        "referenceCode" to refCode,
                        "userId" to uid,
                        "userName" to dbUser.displayName,
                        "method" to rail.id,
                        "rawMethod" to rail.id,
                        "currency" to currency.code,
                        "amount" to cleanAmount,
                        "feeAmount" to fee,
                        "netPayout" to netPayout,
                        "destinationAccount" to validatedPhone,
                        "status" to "PENDING",
                        "pinVerified" to true,
                        "adminNote" to "",
                        "provider" to "MANUAL",
                        "beneficiaryName" to "",
                        "idempotencyKey" to idemKey,
                        "note" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    walletTxRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.WITHDRAWAL.name,
                        "title" to "Retrait ${rail.displayName}",
                        "subtitle" to "Vers $validatedPhone • En attente",
                        "amountCrypto" to "-${"%.2f".format(cleanAmount)} ${currency.code}",
                        "amountUsd" to if (currency == OneCurrency.USD) cleanAmount else 0.0,
                        "status" to "Pending",
                        "txHash" to refCode,
                        "network" to rail.displayName,
                        "feeUsd" to fee,
                        "positive" to false,
                        "currency" to currency.code,
                        "nativeAmount" to cleanAmount,
                        "referenceCode" to refCode,
                        "userName" to dbUser.displayName,
                        "paymentMethod" to rail.displayName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    tlogRef,
                    mapOf(
                        "id_transaction" to withdrawalId,
                        "utilisateur_id" to uid,
                        "type" to "RETRAIT",
                        "montant" to cleanAmount,
                        "devise" to currency.code,
                        "statut" to "EN_ATTENTE",
                        "timestamp" to FieldValue.serverTimestamp(),
                        "reference_code" to refCode,
                        "frais" to fee,
                        "moyen_paiement" to rail.id
                    )
                )
                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to "Demande de retrait enregistrée",
                        "body" to "Retrait ${rail.displayName} de ${"%.2f".format(cleanAmount)} ${currency.code} vers $validatedPhone ($refCode).",
                        "type" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    secRef,
                    mapOf(
                        "userId" to uid,
                        "eventType" to "WITHDRAWAL_REQUESTED",
                        "description" to "Retrait manuel ${rail.displayName} $refCode (${"%.2f".format(cleanAmount)} ${currency.code})",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()

            Result.success(
                WithdrawalRecord(
                    id = withdrawalId,
                    referenceCode = refCode,
                    userId = uid,
                    userName = dbUser.displayName,
                    method = rail,
                    currency = currency,
                    amount = cleanAmount,
                    feeAmount = fee,
                    netPayout = netPayout,
                    destinationAccount = finalPhone,
                    status = "PENDING",
                    pinVerified = true,
                    adminNote = "",
                    rawMethod = rail.id,
                    provider = "MANUAL",
                    beneficiaryName = "",
                    idempotencyKey = idemKey,
                    note = "",
                    createdAt = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveWithdrawal(withdrawalId: String, approve: Boolean, adminNote: String): Result<Unit> {
        val path = "withdrawals/$withdrawalId"
        return try {
            requireUid()
            val wRef = db.collection("withdrawals").document(withdrawalId)
            val nowMs = System.currentTimeMillis()

            db.runTransaction { tx ->
                val wSnap = tx.get(wRef)
                if (!wSnap.exists()) throw IllegalStateException("Retrait introuvable.")
                val w = wSnap.toWithdrawalRecord()
                val upperStatus = w.status.uppercase()
                if (upperStatus !in INFLIGHT_WITHDRAWAL_STATUSES) {
                    throw IllegalStateException("Ce retrait a déjà été traité (${w.status}).")
                }

                val walletRef = db.collection("users").document(w.userId)
                    .collection("fiat_wallets").document(w.currency.code)
                val walletSnap = tx.get(walletRef)
                val avail = walletSnap.doubleVal("availableBalance")
                val locked = walletSnap.doubleVal("lockedBalance")
                val railName = w.method.displayName
                val walletTxRef = db.collection("users").document(w.userId)
                    .collection("wallet_transactions").document("wdr_${w.id}")

                if (approve) {
                    if (walletSnap.exists()) {
                        tx.update(
                            walletRef,
                            mapOf(
                                "lockedBalance" to FinancialCalculator.roundTwo((locked - w.amount).coerceAtLeast(0.0)),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    tx.update(
                        wRef,
                        mapOf(
                            "status" to "COMPLETED",
                            "adminNote" to adminNote.trim(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        walletTxRef,
                        mapOf(
                            "userId" to w.userId,
                            "type" to TransactionType.WITHDRAWAL.name,
                            "title" to "Retrait $railName",
                            "subtitle" to "Vers ${w.destinationAccount} • Envoyé",
                            "amountCrypto" to "-${"%.2f".format(w.amount)} ${w.currency.code}",
                            "amountUsd" to if (w.currency == OneCurrency.USD) w.amount else 0.0,
                            "status" to "Confirmed",
                            "txHash" to w.referenceCode,
                            "network" to railName,
                            "feeUsd" to w.feeAmount,
                            "positive" to false,
                            "currency" to w.currency.code,
                            "nativeAmount" to w.amount,
                            "referenceCode" to w.referenceCode,
                            "userName" to w.userName,
                            "paymentMethod" to railName,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("transactions_log").document("tlog_wdr_ok_${w.id.take(16)}"),
                        mapOf(
                            "id_transaction" to w.id,
                            "utilisateur_id" to w.userId,
                            "type" to "RETRAIT",
                            "montant" to w.amount,
                            "devise" to w.currency.code,
                            "statut" to "CONFIRME",
                            "timestamp" to FieldValue.serverTimestamp(),
                            "reference_code" to w.referenceCode,
                            "frais" to w.feeAmount,
                            "moyen_paiement" to w.method.id
                        )
                    )
                    val debitAcct = "USER_${w.userId}_${w.currency.code}_LOCKED"
                    val creditAcct = "EXTERNAL_${w.method.id}"
                    tx.set(
                        db.collection("ledger_entries").document("ldg_wdr_${w.id.take(16)}"),
                        mapOf(
                            "referenceId" to w.referenceCode,
                            "idempotencyKey" to "wdr_ok_${w.id}",
                            "operationType" to "WITHDRAWAL_PAYOUT",
                            "debitAccount" to debitAcct,
                            "creditAccount" to creditAcct,
                            "userId" to w.userId,
                            "counterpartyId" to w.destinationAccount,
                            "currency" to w.currency.code,
                            "amount" to w.amount,
                            "feeAmount" to w.feeAmount,
                            "status" to "RECORDED",
                            "hash" to LedgerHashUtils.computeEntryHash(
                                w.referenceCode,
                                debitAcct,
                                creditAcct,
                                w.amount,
                                w.currency.code,
                                nowMs
                            ),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("users").document(w.userId)
                            .collection("notifications").document("notif_wdr_ok_${w.id}"),
                        mapOf(
                            "userId" to w.userId,
                            "title" to "Retrait envoyé (${w.referenceCode})",
                            "body" to "Votre retrait $railName de ${"%.2f".format(w.netPayout)} ${w.currency.code} net vers ${w.destinationAccount} a été exécuté.",
                            "type" to "WITHDRAWAL",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    if (walletSnap.exists()) {
                        tx.update(
                            walletRef,
                            mapOf(
                                "availableBalance" to FinancialCalculator.roundTwo(avail + w.amount),
                                "lockedBalance" to FinancialCalculator.roundTwo((locked - w.amount).coerceAtLeast(0.0)),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            walletRef,
                            mapOf(
                                "userId" to w.userId,
                                "currency" to w.currency.code,
                                "availableBalance" to w.amount,
                                "lockedBalance" to 0.0,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    tx.update(
                        wRef,
                        mapOf(
                            "status" to "REJECTED",
                            "adminNote" to adminNote.trim(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        walletTxRef,
                        mapOf(
                            "userId" to w.userId,
                            "type" to TransactionType.WITHDRAWAL.name,
                            "title" to "Retrait $railName",
                            "subtitle" to "Refusé • Fonds recrédités",
                            "amountCrypto" to "${"%.2f".format(w.amount)} ${w.currency.code}",
                            "amountUsd" to 0.0,
                            "status" to "Rejected",
                            "txHash" to w.referenceCode,
                            "network" to railName,
                            "feeUsd" to 0.0,
                            "positive" to false,
                            "currency" to w.currency.code,
                            "nativeAmount" to w.amount,
                            "referenceCode" to w.referenceCode,
                            "userName" to w.userName,
                            "paymentMethod" to railName,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("transactions_log").document("tlog_wdr_no_${w.id.take(16)}"),
                        mapOf(
                            "id_transaction" to w.id,
                            "utilisateur_id" to w.userId,
                            "type" to "RETRAIT",
                            "montant" to w.amount,
                            "devise" to w.currency.code,
                            "statut" to "REFUSE",
                            "timestamp" to FieldValue.serverTimestamp(),
                            "reference_code" to w.referenceCode,
                            "frais" to 0.0,
                            "moyen_paiement" to w.method.id
                        )
                    )
                    tx.set(
                        db.collection("users").document(w.userId)
                            .collection("notifications").document("notif_wdr_no_${w.id}"),
                        mapOf(
                            "userId" to w.userId,
                            "title" to "Retrait annulé (${w.referenceCode})",
                            "body" to "${"%.2f".format(w.amount)} ${w.currency.code} ont été recrédités sur votre solde disponible. Motif : ${adminNote.trim().ifBlank { "Refusé" }}",
                            "type" to "WITHDRAWAL",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // VIRTUAL CARD WAITLIST (ONE CARD)
    // =========================================================================
    fun observeVirtualCardRequest(uid: String): Flow<VirtualCardRequestRecord?> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(null)
        val path = "users/$uid/virtual_cards/card_wait_$uid"
        return flow {
            emitAll(
                db.document(path).snapshots().map { doc ->
                    if (doc.exists()) doc.toVirtualCardRecord() else null
                }.guardFirestore(OperationType.GET, path, uid)
            )
        }
    }

    suspend fun registerVirtualCardWaitlist(uid: String, holderName: String): Result<Unit> {
        val cleanName = holderName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Veuillez saisir le nom complet du titulaire."))
        }
        val path = "users/$uid/virtual_cards/card_wait_$uid"
        return try {
            requireUid()
            val batch = db.batch()
            batch.set(
                db.document(path),
                mapOf(
                    "userId" to uid,
                    "holderName" to cleanName,
                    "cardType" to "VISA_VIRTUAL",
                    "providerStatus" to "COMING_SOON",
                    "status" to "WAITLISTED",
                    "frozen" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("notifications").document("notif_card_$uid"),
                mapOf(
                    "userId" to uid,
                    "title" to "Pré-inscription ONE Card enregistrée",
                    "body" to "Vous êtes inscrit sur la liste d'attente prioritaire ONE Card ($cleanName).",
                    "type" to "CARD",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // P2P TRANSFERS (ATOMIC FIRESTORE LEDGER + DIRECTORY LOOKUP)
    // =========================================================================
    suspend fun searchRecipient(query: String, currentUid: String): Result<List<UserDirectoryEntry>> {
        val q = query.trim()
        val qLower = q.lowercase()
        val qDigits = PhoneNumberHelper.normalize(q)
        val emailHashQuery = if (qLower.contains("@")) sha256Hex(qLower) else ""
        val phoneHashes = buildSet {
            if (qDigits.length >= 7) {
                add(sha256Hex(qDigits))
                if (qDigits.length == 8) add(sha256Hex("509$qDigits"))
            }
        }
        val path = "user_directory"
        return try {
            requireUid()
            val snap = db.collection(path).whereEqualTo("active", true).get().await()
            val matches = snap.documents
                .map { it.toDirectoryEntry() }
                .filter { u ->
                    u.userId != currentUid &&
                        u.isEligibleRecipient &&
                        (
                            u.oneId.equals(q, ignoreCase = true) ||
                                u.oneId.lowercase().contains(qLower) ||
                                u.displayName.lowercase().contains(qLower) ||
                                (emailHashQuery.isNotBlank() && u.emailLower == emailHashQuery) ||
                                (phoneHashes.isNotEmpty() && u.phoneNormalized in phoneHashes)
                            )
                }
                .take(12)
            Result.success(matches)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun verifyRecipientActive(recipientUid: String): Result<UserDirectoryEntry> {
        val path = "user_directory/$recipientUid"
        return try {
            requireUid()
            val snap = db.document(path).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Compte destinataire introuvable."))
            }
            val entry = snap.toDirectoryEntry()
            if (!entry.isEligibleRecipient) {
                return Result.failure(IllegalStateException("Le compte destinataire est inactif ou suspendu."))
            }
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun verifyActiveRecipientByOneId(oneId: String, currentUid: String): Result<UserDirectoryEntry> {
        val cleanId = oneId.trim().uppercase()
        val path = "user_directory"
        return try {
            requireUid()
            val snap = db.collection(path)
                .whereEqualTo("active", true)
                .whereEqualTo("oneId", cleanId)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("Aucun compte ONE WALLET trouvé pour $cleanId."))
            val entry = doc.toDirectoryEntry()
            if (entry.userId == currentUid) {
                return Result.failure(IllegalArgumentException("Impossible de scanner votre propre QR Code pour vous envoyer des fonds."))
            }
            if (!entry.isEligibleRecipient) {
                return Result.failure(IllegalStateException("Ce compte ONE WALLET est actuellement suspendu."))
            }
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchDirectoryEntriesByIds(uids: List<String>): Map<String, UserDirectoryEntry> {
        val cleanIds = uids.filter { it.isNotBlank() }.distinct().take(15)
        if (cleanIds.isEmpty()) return emptyMap()
        return try {
            requireUid()
            val result = mutableMapOf<String, UserDirectoryEntry>()
            for (uid in cleanIds) {
                val doc = db.collection("user_directory").document(uid).get().await()
                if (doc.exists()) {
                    result[uid] = doc.toDirectoryEntry()
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun observeUserTransfers(uid: String): Flow<List<TransferRecord>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val sentFlow = db.collection("transfers")
            .whereEqualTo("senderId", uid)
            .snapshots()
            .map { snap -> snap.documents.map { it.toTransferRecord() } }
            .guardFirestore(OperationType.LIST, "transfers/sender", uid)

        val receivedFlow = db.collection("transfers")
            .whereEqualTo("recipientId", uid)
            .snapshots()
            .map { snap -> snap.documents.map { it.toTransferRecord() } }
            .guardFirestore(OperationType.LIST, "transfers/recipient", uid)

        return flow {
            emitAll(
                combine(sentFlow, receivedFlow) { sent, received ->
                    (sent + received).distinctBy { it.id }.sortedByDescending { it.createdAt }
                }
            )
        }
    }

    suspend fun executeOneTransfer(
        senderProfile: OneUserProfile,
        recipient: UserDirectoryEntry,
        currency: OneCurrency,
        amount: Double,
        note: String,
        pin: String,
        biometricVerified: Boolean,
        idempotencyKey: String,
        recentOutgoingTimestamps: List<Long>,
        usdToHtgRate: Double?,
        usdtToUsdRate: Double?
    ): Result<TransferRecord> {
        val senderUid = senderProfile.userId
        val cleanAmount = FinancialCalculator.roundTwo(amount)
        val approxUsd = FinancialCalculator.convertToUsdApprox(cleanAmount, currency, usdToHtgRate, usdtToUsdRate)
        val now = System.currentTimeMillis()
        val transferId = UUID.randomUUID().toString()
        val refCode = LedgerHashUtils.newReferenceCode("TRF")
        val cleanNote = note.trim()
        val path = "transfers/$transferId"

        return try {
            requireUid()
            val senderRef = db.collection("users").document(senderUid)
            val preSenderSnap = senderRef.get().await()
            if (!preSenderSnap.exists()) {
                return Result.failure(IllegalStateException("Compte expéditeur introuvable."))
            }
            val preSender = preSenderSnap.toOneUserProfile(senderUid)

            if (!biometricVerified) {
                if (!preSender.hasPinConfigured) {
                    return Result.failure(IllegalStateException("Veuillez configurer votre code PIN dans Profil."))
                }
                if (PinBruteForceGuard.isLocked(preSender.pinLockedUntil, now)) {
                    val secs = PinBruteForceGuard.remainingLockSeconds(preSender.pinLockedUntil, now)
                    return Result.failure(IllegalStateException("Code PIN temporairement verrouillé (${secs}s restantes)."))
                }
                if (!PinSecurityHelper.verifyPin(pin, preSender.pinHash, preSender.pinSalt)) {
                    val failure = PinBruteForceGuard.nextFailureState(preSender.pinFailedAttempts, now)
                    senderRef.update(
                        mapOf(
                            "pinFailedAttempts" to failure.newFailureCount,
                            "pinLockedUntil" to failure.lockedUntilMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    val msg = if (failure.triggeredLockout) {
                        "Code PIN incorrect. Verrouillage sécurité 5 minutes."
                    } else {
                        "Code PIN incorrect (${failure.remainingAttempts} essai(s) restant(s))."
                    }
                    return Result.failure(IllegalArgumentException(msg))
                }
                if (preSender.pinFailedAttempts > 0 || preSender.pinLockedUntil > 0L) {
                    senderRef.update(
                        mapOf(
                            "pinFailedAttempts" to 0,
                            "pinLockedUntil" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val lockRef = db.collection("transfer_locks").document(idempotencyKey)
            val recipientDirRef = db.collection("user_directory").document(recipient.userId)
            val senderWalletRef = senderRef.collection("fiat_wallets").document(currency.code)
            val recipientWalletRef = db.collection("users").document(recipient.userId)
                .collection("fiat_wallets").document(currency.code)
            val transferRef = db.collection("transfers").document(transferId)

            val fee = FinancialCalculator.calculateTransferFee(cleanAmount)
            val totalDebited = FinancialCalculator.roundTwo(cleanAmount + fee)
            val authMethod = if (biometricVerified) "BIOMETRIC" else "PIN"

            val record = db.runTransaction { tx ->
                // ALL reads MUST execute before ANY writes
                val lockSnap = tx.get(lockRef)
                val senderSnap = tx.get(senderRef)
                val recDirSnap = tx.get(recipientDirRef)
                val senderWalletSnap = tx.get(senderWalletRef)
                val recipientWalletSnap = tx.get(recipientWalletRef)

                if (lockSnap.exists()) {
                    throw IllegalStateException("Ce transfert a déjà été exécuté (protection doublon).")
                }
                if (!senderSnap.exists()) {
                    throw IllegalStateException("Compte expéditeur introuvable.")
                }
                if (!recDirSnap.exists()) {
                    throw IllegalStateException("Compte destinataire introuvable.")
                }

                val sender = senderSnap.toOneUserProfile(senderUid)
                val verifiedRecipient = recDirSnap.toDirectoryEntry()
                val senderAvail = senderWalletSnap.doubleVal("availableBalance")
                val recipientAvail = recipientWalletSnap.doubleVal("availableBalance")

                TransferValidator.validatePreFlight(
                    senderUid = senderUid,
                    recipient = verifiedRecipient,
                    amount = cleanAmount,
                    availableBalance = senderAvail,
                    note = cleanNote,
                    singleLimitUsd = sender.singleTxLimitUsd,
                    approxUsd = approxUsd
                ).getOrThrow()

                if (!senderWalletSnap.exists()) {
                    throw IllegalStateException("Portefeuille ${currency.code} introuvable.")
                }
                if (!recipientWalletSnap.exists()) {
                    throw IllegalStateException("Le portefeuille ${currency.code} du destinataire n'est pas encore initialisé.")
                }

                tx.set(
                    lockRef,
                    mapOf(
                        "transferId" to transferId,
                        "senderId" to senderUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    senderWalletRef,
                    mapOf(
                        "availableBalance" to FinancialCalculator.roundTwo((senderAvail - totalDebited).coerceAtLeast(0.0)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    recipientWalletRef,
                    mapOf(
                        "availableBalance" to FinancialCalculator.roundTwo(recipientAvail + cleanAmount),
                        "lastCreditTxId" to transferId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    transferRef,
                    mapOf(
                        "referenceCode" to refCode,
                        "senderId" to senderUid,
                        "senderName" to sender.displayName,
                        "senderOneId" to sender.oneId,
                        "senderPhotoUrl" to sender.photoUrl,
                        "recipientId" to verifiedRecipient.userId,
                        "recipientName" to verifiedRecipient.displayName,
                        "recipientOneId" to verifiedRecipient.oneId,
                        "recipientPhone" to "",
                        "recipientPhotoUrl" to verifiedRecipient.photoUrl,
                        "currency" to currency.code,
                        "amount" to cleanAmount,
                        "feeAmount" to fee,
                        "totalDebited" to totalDebited,
                        "note" to cleanNote,
                        "authMethod" to authMethod,
                        "idempotencyKey" to idempotencyKey,
                        "status" to "COMPLETED",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    senderRef.collection("wallet_transactions").document("trf_out_$transferId"),
                    mapOf(
                        "userId" to senderUid,
                        "type" to TransactionType.TRANSFER_SENT.name,
                        "title" to "Transfert à ${verifiedRecipient.displayName}",
                        "subtitle" to if (cleanNote.isNotBlank()) cleanNote else verifiedRecipient.oneId,
                        "amountCrypto" to "-${"%.2f".format(totalDebited)} ${currency.code}",
                        "amountUsd" to if (currency == OneCurrency.USD) totalDebited else approxUsd,
                        "status" to "Confirmed",
                        "txHash" to refCode,
                        "network" to "ONE Transfer",
                        "feeUsd" to fee,
                        "positive" to false,
                        "currency" to currency.code,
                        "nativeAmount" to totalDebited,
                        "referenceCode" to refCode,
                        "userName" to sender.displayName,
                        "paymentMethod" to "ONE WALLET",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("users").document(verifiedRecipient.userId)
                        .collection("wallet_transactions").document("trf_in_$transferId"),
                    mapOf(
                        "userId" to verifiedRecipient.userId,
                        "type" to TransactionType.TRANSFER_RECEIVED.name,
                        "title" to "Reçu de ${sender.displayName}",
                        "subtitle" to if (cleanNote.isNotBlank()) cleanNote else sender.oneId,
                        "amountCrypto" to "+${"%.2f".format(cleanAmount)} ${currency.code}",
                        "amountUsd" to if (currency == OneCurrency.USD) cleanAmount else approxUsd,
                        "status" to "Confirmed",
                        "txHash" to refCode,
                        "network" to "ONE Transfer",
                        "feeUsd" to 0.0,
                        "positive" to true,
                        "currency" to currency.code,
                        "nativeAmount" to cleanAmount,
                        "referenceCode" to refCode,
                        "userName" to verifiedRecipient.displayName,
                        "paymentMethod" to "ONE WALLET",
                        "sourceTransferId" to transferId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("transactions_log").document("tlog_trf_out_${transferId.take(16)}"),
                    mapOf(
                        "id_transaction" to transferId,
                        "utilisateur_id" to senderUid,
                        "type" to "TRANSFERT_SORTANT",
                        "montant" to totalDebited,
                        "devise" to currency.code,
                        "statut" to "TERMINE",
                        "timestamp" to FieldValue.serverTimestamp(),
                        "reference_code" to refCode,
                        "frais" to fee,
                        "moyen_paiement" to "ONE_TRANSFER"
                    )
                )
                tx.set(
                    db.collection("transactions_log").document("tlog_trf_in_${transferId.take(16)}"),
                    mapOf(
                        "id_transaction" to transferId,
                        "utilisateur_id" to verifiedRecipient.userId,
                        "type" to "TRANSFERT_ENTRANT",
                        "montant" to cleanAmount,
                        "devise" to currency.code,
                        "statut" to "TERMINE",
                        "timestamp" to FieldValue.serverTimestamp(),
                        "reference_code" to refCode,
                        "frais" to 0.0,
                        "moyen_paiement" to "ONE_TRANSFER"
                    )
                )

                val debitAcct = "USER_${senderUid}_${currency.code}"
                val creditAcct = "USER_${verifiedRecipient.userId}_${currency.code}"
                tx.set(
                    db.collection("ledger_entries").document("ldg_trf_${transferId.take(16)}"),
                    mapOf(
                        "referenceId" to refCode,
                        "idempotencyKey" to idempotencyKey,
                        "operationType" to "P2P_TRANSFER",
                        "debitAccount" to debitAcct,
                        "creditAccount" to creditAcct,
                        "userId" to senderUid,
                        "counterpartyId" to verifiedRecipient.userId,
                        "currency" to currency.code,
                        "amount" to cleanAmount,
                        "feeAmount" to fee,
                        "status" to "RECORDED",
                        "hash" to LedgerHashUtils.computeEntryHash(
                            refCode,
                            debitAcct,
                            creditAcct,
                            cleanAmount,
                            currency.code,
                            now
                        ),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    senderRef.collection("notifications").document("notif_trf_out_$transferId"),
                    mapOf(
                        "userId" to senderUid,
                        "title" to "Transfert envoyé ($refCode)",
                        "body" to "Vous avez envoyé ${"%.2f".format(cleanAmount)} ${currency.code} à ${verifiedRecipient.displayName}.",
                        "type" to "TRANSFER",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("users").document(verifiedRecipient.userId)
                        .collection("notifications").document("notif_trf_in_$transferId"),
                    mapOf(
                        "userId" to verifiedRecipient.userId,
                        "title" to "Fonds reçus ($refCode)",
                        "body" to "${sender.displayName} vous a envoyé ${"%.2f".format(cleanAmount)} ${currency.code}.",
                        "type" to "TRANSFER",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val unusual = TransferValidator.isUnusualActivity(approxUsd, sender.singleTxLimitUsd, recentOutgoingTimestamps, now)
                tx.set(
                    senderRef.collection("security_logs").document("sec_trf_$transferId"),
                    mapOf(
                        "userId" to senderUid,
                        "eventType" to if (unusual != null) "TRANSFER_HIGH_VALUE" else "TRANSFER_EXECUTED",
                        "description" to "Transfert $refCode (${"%.2f".format(cleanAmount)} ${currency.code}) -> ${verifiedRecipient.oneId}" +
                            if (unusual != null) " [$unusual]" else "",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                TransferRecord(
                    id = transferId,
                    referenceCode = refCode,
                    senderId = senderUid,
                    senderName = sender.displayName,
                    senderOneId = sender.oneId,
                    senderPhotoUrl = sender.photoUrl,
                    recipientId = verifiedRecipient.userId,
                    recipientName = verifiedRecipient.displayName,
                    recipientOneId = verifiedRecipient.oneId,
                    recipientPhone = "",
                    recipientPhotoUrl = verifiedRecipient.photoUrl,
                    currency = currency,
                    amount = cleanAmount,
                    feeAmount = fee,
                    totalDebited = totalDebited,
                    note = cleanNote,
                    authMethod = authMethod,
                    idempotencyKey = idempotencyKey,
                    status = "COMPLETED",
                    createdAt = now
                )
            }.await()

            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // SECURITY SETTINGS & KYC
    // =========================================================================
    suspend fun setupOrUpdatePin(uid: String, newPin: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUid()
            val salt = PinSecurityHelper.generateSalt()
            val hash = PinSecurityHelper.hashPin(newPin, salt)
            val batch = db.batch()
            batch.update(
                db.document(path),
                mapOf(
                    "hasPinConfigured" to true,
                    "pinHash" to hash,
                    "pinSalt" to salt,
                    "pinFailedAttempts" to 0,
                    "pinLockedUntil" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("security_logs")
                    .document("sec_pin_${UUID.randomUUID().toString().take(8)}"),
                mapOf(
                    "userId" to uid,
                    "eventType" to "PIN_UPDATED",
                    "description" to "Code PIN de transaction configuré/modifié",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSecurityPreference(uid: String, field: String, value: Boolean): Result<Unit> {
        if (field != "twoFactorEnabled" && field != "biometricEnabled") {
            return Result.failure(IllegalArgumentException("Paramètre de sécurité invalide."))
        }
        val path = "users/$uid"
        return try {
            requireUid()
            val batch = db.batch()
            batch.update(
                db.document(path),
                mapOf(
                    field to value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("security_logs")
                    .document("sec_pref_${UUID.randomUUID().toString().take(8)}"),
                mapOf(
                    "userId" to uid,
                    "eventType" to "SECURITY_PREF_CHANGED",
                    "description" to "Paramètre $field réglé sur ${if (value) "activé" else "désactivé"}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTransactionLimits(uid: String, singleLimitUsd: Double, dailyLimitUsd: Double): Result<Unit> {
        if (!singleLimitUsd.isFinite() || singleLimitUsd < 10.0 || !dailyLimitUsd.isFinite() || dailyLimitUsd < singleLimitUsd) {
            return Result.failure(IllegalArgumentException("Limites invalides (le plafond journalier doit être >= limite unitaire)."))
        }
        val path = "users/$uid"
        return try {
            requireUid()
            val single = FinancialCalculator.roundTwo(singleLimitUsd)
            val daily = FinancialCalculator.roundTwo(dailyLimitUsd)
            val batch = db.batch()
            batch.update(
                db.document(path),
                mapOf(
                    "singleTxLimitUsd" to single,
                    "dailyLimitUsd" to daily,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("security_logs")
                    .document("sec_lim_${UUID.randomUUID().toString().take(8)}"),
                mapOf(
                    "userId" to uid,
                    "eventType" to "LIMITS_UPDATED",
                    "description" to "Limites ajustées : $${"%.2f".format(single)} / tx, $${"%.2f".format(daily)} / jour",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserKyc(uid: String): Flow<List<KycSubmissionRecord>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "kyc_submissions"
        return flow {
            emitAll(
                db.collection(path).whereEqualTo("userId", uid).snapshots().map { snap ->
                    snap.documents.map { it.toKycRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeAllKycForAdmin(): Flow<List<KycSubmissionRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        val path = "kyc_submissions"
        return flow {
            emitAll(
                db.collection(path).snapshots().map { snap ->
                    snap.documents.map { it.toKycRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path)
            )
        }
    }

    suspend fun submitKyc(
        uid: String,
        fullName: String,
        documentType: String,
        documentNumber: String,
        country: String,
        documentPhotoUri: String
    ): Result<Unit> {
        if (fullName.trim().length < 2 || documentNumber.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Nom complet et numéro de document requis."))
        }
        val kycId = UUID.randomUUID().toString()
        val path = "kyc_submissions/$kycId"
        return try {
            requireUid()
            val batch = db.batch()
            batch.set(
                db.document(path),
                mapOf(
                    "userId" to uid,
                    "fullName" to fullName.trim(),
                    "documentType" to documentType.trim(),
                    "documentNumber" to documentNumber.trim(),
                    "country" to country.trim(),
                    "documentPhotoUri" to documentPhotoUri.trim(),
                    "status" to "PENDING",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("security_logs").document("sec_kyc_$kycId"),
                mapOf(
                    "userId" to uid,
                    "eventType" to "KYC_SUBMITTED",
                    "description" to "Soumission KYC (${documentType.trim()})",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveKyc(submissionId: String, approve: Boolean, adminNote: String): Result<Unit> {
        val path = "kyc_submissions/$submissionId"
        return try {
            requireUid()
            val kycRef = db.document(path)
            db.runTransaction { tx ->
                val subSnap = tx.get(kycRef)
                if (!subSnap.exists()) throw IllegalStateException("Dossier KYC introuvable.")
                val sub = subSnap.toKycRecord()
                if (!sub.status.equals("PENDING", ignoreCase = true)) {
                    throw IllegalStateException("Ce dossier KYC a déjà été traité.")
                }

                val newStatus = if (approve) "VERIFIED" else "REJECTED"
                val userRef = db.collection("users").document(sub.userId)
                val dirRef = db.collection("user_directory").document(sub.userId)
                val dirSnap = tx.get(dirRef)

                tx.update(
                    kycRef,
                    mapOf(
                        "status" to newStatus,
                        "adminNote" to adminNote.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val userUpdates = mutableMapOf<String, Any>(
                    "kycStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (approve) {
                    userUpdates["singleTxLimitUsd"] = 2000.0
                    userUpdates["dailyLimitUsd"] = 10_000.0
                }
                tx.update(userRef, userUpdates)

                if (dirSnap.exists()) {
                    tx.update(
                        dirRef,
                        mapOf(
                            "verified" to approve,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    userRef.collection("notifications").document("notif_kyc_${sub.id}"),
                    mapOf(
                        "userId" to sub.userId,
                        "title" to if (approve) "Identité vérifiée (KYC)" else "Dossier KYC refusé",
                        "body" to if (approve) "Vos plafonds ONE WALLET ont été augmentés." else "Motif : ${adminNote.trim()}",
                        "type" to "KYC",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeSecurityLogs(uid: String): Flow<List<SecurityLogEntry>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "users/$uid/security_logs"
        return flow {
            emitAll(
                db.collection("users").document(uid).collection("security_logs").snapshots().map { snap ->
                    snap.documents.map { it.toSecurityLogEntry() }.sortedByDescending { it.timestamp }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    // =========================================================================
    // REFERRALS & CASHBACK
    // =========================================================================
    fun observeReferralWallet(uid: String): Flow<ReferralWallet> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(ReferralWallet(userId = uid))
        val path = "users/$uid/referral_wallet/summary"
        return flow {
            emitAll(
                db.document(path).snapshots().map { doc ->
                    if (doc.exists()) doc.toReferralWallet(uid) else ReferralWallet(userId = uid)
                }.guardFirestore(OperationType.GET, path, uid)
            )
        }
    }

    fun observeMyInvitedReferrals(uid: String): Flow<List<ReferralRecord>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "referrals"
        return flow {
            emitAll(
                db.collection(path).whereEqualTo("referrerId", uid).snapshots().map { snap ->
                    snap.documents.map { it.toReferralRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    fun observeMySponsorReferral(uid: String): Flow<ReferralRecord?> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(null)
        val path = "referrals/$uid"
        return flow {
            emitAll(
                db.document(path).snapshots().map { doc ->
                    if (doc.exists()) doc.toReferralRecord() else null
                }.guardFirestore(OperationType.GET, path, uid)
            )
        }
    }

    fun observeAllReferralsForAdmin(): Flow<List<ReferralRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        val path = "referrals"
        return flow {
            emitAll(
                db.collection(path).snapshots().map { snap ->
                    snap.documents.map { it.toReferralRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path)
            )
        }
    }

    fun observeReferralTransactions(uid: String): Flow<List<ReferralTransactionRecord>> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return flowOf(emptyList())
        val path = "referral_transactions"
        return flow {
            emitAll(
                db.collection(path).whereEqualTo("userId", uid).snapshots().map { snap ->
                    snap.documents.map { it.toReferralTransactionRecord() }.sortedByDescending { it.createdAt }
                }.guardFirestore(OperationType.LIST, path, uid)
            )
        }
    }

    suspend fun applyReferralCode(
        currentProfile: OneUserProfile,
        rawCodeOrLink: String,
        emailVerified: Boolean
    ): Result<Unit> {
        val cleanCode = ReferralCodeHelper.extractReferralCode(rawCodeOrLink)
        val path = "referrals/${currentProfile.userId}"
        return try {
            requireUid()
            val dirSnap = db.collection("user_directory")
                .whereEqualTo("active", true)
                .whereEqualTo("referralCode", cleanCode)
                .limit(1)
                .get()
                .await()
            val sponsorEntry = dirSnap.documents.firstOrNull()?.toDirectoryEntry()
            val validated = ReferralCashbackValidator.validateApplyReferral(
                currentUid = currentProfile.userId,
                rawCodeInput = rawCodeOrLink,
                sponsor = sponsorEntry,
                alreadyHasReferrer = currentProfile.referredBy.isNotBlank()
            ).getOrElse { return Result.failure(it) }

            val referralId = currentProfile.userId
            val refDoc = db.collection("referrals").document(referralId)
            val userRef = db.collection("users").document(currentProfile.userId)
            val cfgRef = db.collection("app_config").document("referral_config")

            db.runTransaction { tx ->
                val cfgSnap = tx.get(cfgRef)
                val existingRefSnap = tx.get(refDoc)
                val userSnap = tx.get(userRef)

                if (existingRefSnap.exists()) {
                    throw IllegalStateException("Vous avez déjà enregistré un parrainage.")
                }
                if (!userSnap.exists()) {
                    throw IllegalStateException("Profil utilisateur introuvable.")
                }
                val cfg = if (cfgSnap.exists()) cfgSnap.toReferralConfig() else ReferralConfig()

                tx.update(
                    userRef,
                    mapOf(
                        "referredBy" to validated.userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    refDoc,
                    mapOf(
                        "referrerId" to validated.userId,
                        "referrerCode" to cleanCode,
                        "referrerName" to validated.displayName,
                        "referredUserId" to currentProfile.userId,
                        "referredUserName" to currentProfile.displayName,
                        "referredUserOneId" to currentProfile.oneId,
                        "status" to "REGISTERED",
                        "pointsAwarded" to false,
                        "pointsAmount" to cfg.pointsPerReferral.coerceAtMost(2000),
                        "welcomePointsAmount" to cfg.refereeWelcomePoints.coerceAtMost(2000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()

            if (emailVerified || auth.currentUser?.isEmailVerified == true) {
                validateAndAwardReferral(referralId)
            } else {
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun validateAndAwardReferral(referralId: String): Result<Unit> {
        val path = "referrals/$referralId"
        return try {
            requireUid()
            val refDoc = db.document(path)
            db.runTransaction { tx ->
                val refSnap = tx.get(refDoc)
                if (!refSnap.exists()) throw IllegalStateException("Parrainage introuvable.")
                val ref = refSnap.toReferralRecord()
                if (ref.pointsAwarded || ref.status.equals("VALIDATED", ignoreCase = true)) {
                    throw IllegalStateException("Récompense déjà attribuée pour ce parrainage.")
                }

                val sponsorWalletRef = db.collection("users").document(ref.referrerId)
                    .collection("referral_wallet").document("summary")
                val refereeWalletRef = db.collection("users").document(ref.referredUserId)
                    .collection("referral_wallet").document("summary")

                val sponsorWalletSnap = tx.get(sponsorWalletRef)
                val refereeWalletSnap = tx.get(refereeWalletRef)

                if (!sponsorWalletSnap.exists()) {
                    throw IllegalStateException("Portefeuille de parrainage du parrain non initialisé.")
                }

                val spBal = sponsorWalletSnap.intVal("pointsBalance")
                val spTotal = sponsorWalletSnap.intVal("totalPointsEarned")
                val rfBal = refereeWalletSnap.intVal("pointsBalance")
                val rfTotal = refereeWalletSnap.intVal("totalPointsEarned")

                tx.update(
                    refDoc,
                    mapOf(
                        "status" to "VALIDATED",
                        "pointsAwarded" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    sponsorWalletRef,
                    mapOf(
                        "pointsBalance" to spBal + ref.pointsAmount,
                        "totalPointsEarned" to spTotal + ref.pointsAmount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (ref.welcomePointsAmount > 0 && refereeWalletSnap.exists()) {
                    tx.update(
                        refereeWalletRef,
                        mapOf(
                            "pointsBalance" to rfBal + ref.welcomePointsAmount,
                            "totalPointsEarned" to rfTotal + ref.welcomePointsAmount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    db.collection("referral_transactions").document("rtx_sp_${ref.id}"),
                    mapOf(
                        "referenceCode" to LedgerHashUtils.newReferenceCode("REF"),
                        "userId" to ref.referrerId,
                        "type" to "POINTS_EARNED",
                        "referralId" to ref.id,
                        "counterpartyName" to ref.referredUserName,
                        "counterpartyOneId" to ref.referredUserOneId,
                        "pointsReceived" to ref.pointsAmount,
                        "pointsConverted" to 0,
                        "usdCredited" to 0.0,
                        "status" to "CREDITED",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                if (ref.welcomePointsAmount > 0) {
                    tx.set(
                        db.collection("referral_transactions").document("rtx_rf_${ref.id}"),
                        mapOf(
                            "referenceCode" to LedgerHashUtils.newReferenceCode("REF"),
                            "userId" to ref.referredUserId,
                            "type" to "WELCOME_BONUS",
                            "referralId" to ref.id,
                            "counterpartyName" to ref.referrerName,
                            "counterpartyOneId" to ref.referrerCode,
                            "pointsReceived" to ref.welcomePointsAmount,
                            "pointsConverted" to 0,
                            "usdCredited" to 0.0,
                            "status" to "CREDITED",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    db.collection("users").document(ref.referrerId)
                        .collection("notifications").document("notif_ref_sp_${ref.id}"),
                    mapOf(
                        "userId" to ref.referrerId,
                        "title" to "Bonus parrainage +${ref.pointsAmount} pts",
                        "body" to "Le parrainage de ${ref.referredUserName} est validé !",
                        "type" to "REFERRAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun convertReferralPointsToCashback(
        uid: String,
        oneId: String,
        pointsToConvert: Int
    ): Result<Double> {
        val now = System.currentTimeMillis()
        val convId = UUID.randomUUID().toString()
        val rtxId = "rtx_cbk_$convId"
        val refCode = LedgerHashUtils.newReferenceCode("CBK")
        val path = "users/$uid/fiat_wallets/${OneCurrency.USD.code}"

        return try {
            requireUid()
            val cfgRef = db.collection("app_config").document("referral_config")
            val refWalletRef = db.collection("users").document(uid).collection("referral_wallet").document("summary")
            val usdWalletRef = db.document(path)
            val rtxRef = db.collection("referral_transactions").document(rtxId)

            val usdCredited = db.runTransaction { tx ->
                val cfgSnap = tx.get(cfgRef)
                val refWalletSnap = tx.get(refWalletRef)
                val usdWalletSnap = tx.get(usdWalletRef)

                val cfg = if (cfgSnap.exists()) cfgSnap.toReferralConfig() else ReferralConfig()
                val refWallet = if (refWalletSnap.exists()) refWalletSnap.toReferralWallet(uid) else ReferralWallet(userId = uid)
                val usdAmount = ReferralCashbackValidator.validateConversion(
                    pointsToConvert = pointsToConvert,
                    availablePoints = refWallet.pointsBalance,
                    config = cfg
                ).getOrThrow()

                if (!refWalletSnap.exists() || !usdWalletSnap.exists()) {
                    throw IllegalStateException("Portefeuille USD ou points non initialisé.")
                }

                val currentUsd = usdWalletSnap.doubleVal("availableBalance")

                tx.update(
                    refWalletRef,
                    mapOf(
                        "pointsBalance" to (refWallet.pointsBalance - pointsToConvert).coerceAtLeast(0),
                        "totalPointsConverted" to refWallet.totalPointsConverted + pointsToConvert,
                        "totalCashbackUsd" to FinancialCalculator.roundTwo(refWallet.totalCashbackUsd + usdAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    usdWalletRef,
                    mapOf(
                        "availableBalance" to FinancialCalculator.roundTwo(currentUsd + usdAmount),
                        "lastCreditTxId" to rtxId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    rtxRef,
                    mapOf(
                        "referenceCode" to refCode,
                        "userId" to uid,
                        "type" to "CASHBACK_CONVERTED",
                        "referralId" to "",
                        "counterpartyName" to "Portefeuille USD",
                        "counterpartyOneId" to oneId,
                        "pointsReceived" to 0,
                        "pointsConverted" to pointsToConvert,
                        "usdCredited" to usdAmount,
                        "status" to "CREDITED",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("users").document(uid).collection("wallet_transactions").document("cbk_$convId"),
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.AFFILIATE_REWARD.name,
                        "title" to "Conversion Cashback Points",
                        "subtitle" to "$pointsToConvert points -> $${"%.2f".format(usdAmount)} USD",
                        "amountCrypto" to "+$${"%.2f".format(usdAmount)} USD",
                        "amountUsd" to usdAmount,
                        "status" to "Confirmed",
                        "txHash" to refCode,
                        "network" to "ONE Cashback",
                        "feeUsd" to 0.0,
                        "positive" to true,
                        "currency" to OneCurrency.USD.code,
                        "nativeAmount" to usdAmount,
                        "referenceCode" to refCode,
                        "userName" to oneId,
                        "paymentMethod" to "CASHBACK",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("transactions_log").document("tlog_cbk_${convId.take(16)}"),
                    mapOf(
                        "id_transaction" to convId,
                        "utilisateur_id" to uid,
                        "type" to "CASHBACK",
                        "montant" to usdAmount,
                        "devise" to OneCurrency.USD.code,
                        "statut" to "CREDITE",
                        "timestamp" to FieldValue.serverTimestamp(),
                        "reference_code" to refCode,
                        "frais" to 0.0,
                        "moyen_paiement" to "POINTS_CASHBACK"
                    )
                )
                tx.set(
                    db.collection("ledger_entries").document("ldg_cbk_${convId.take(16)}"),
                    mapOf(
                        "referenceId" to refCode,
                        "idempotencyKey" to "cbk_$convId",
                        "operationType" to "CASHBACK_CONVERSION",
                        "debitAccount" to "ONE_REWARDS_POOL",
                        "creditAccount" to "USER_${uid}_USD",
                        "userId" to uid,
                        "counterpartyId" to "ONE_CASHBACK",
                        "currency" to OneCurrency.USD.code,
                        "amount" to usdAmount,
                        "feeAmount" to 0.0,
                        "status" to "RECORDED",
                        "hash" to LedgerHashUtils.computeEntryHash(
                            refCode,
                            "ONE_REWARDS_POOL",
                            "USER_${uid}_USD",
                            usdAmount,
                            OneCurrency.USD.code,
                            now
                        ),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                usdAmount
            }.await()

            Result.success(usdCredited)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminRejectReferral(referralId: String): Result<Unit> {
        val path = "referrals/$referralId"
        return try {
            requireUid()
            val refDoc = db.document(path)
            db.runTransaction { tx ->
                val snap = tx.get(refDoc)
                if (!snap.exists()) throw IllegalStateException("Parrainage introuvable.")
                val ref = snap.toReferralRecord()
                if (ref.pointsAwarded) {
                    throw IllegalStateException("Impossible de refuser un parrainage déjà crédité.")
                }
                tx.update(
                    refDoc,
                    mapOf(
                        "status" to "REJECTED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateReferralConfig(config: ReferralConfig): Result<Unit> {
        val path = "app_config/referral_config"
        return try {
            requireUid()
            db.document(path).set(
                mapOf(
                    "pointsPerReferral" to config.pointsPerReferral,
                    "refereeWelcomePoints" to config.refereeWelcomePoints,
                    "pointsPerUsd" to config.pointsPerUsd,
                    "minConvertPoints" to config.minConvertPoints,
                    "maxConvertPoints" to config.maxConvertPoints,
                    "enabled" to config.isEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun sha256Hex(input: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
