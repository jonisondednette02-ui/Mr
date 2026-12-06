package com.example.data

import android.content.Context
import com.example.model.AdminConfig
import com.example.model.DepositRecord
import com.example.model.FinancialAnomaly
import com.example.model.FinancialAuditReport
import com.example.model.FiatWalletBalance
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

class OneFinanceRepository(private val backend: SupabaseBackend) {
    private val profileColumns =
        "id,one_id,first_name,last_name,display_name,phone_number,photo_url,role,account_status," +
            "active,email_verified,kyc_status,pin_failed_attempts,pin_locked_until,two_factor_enabled," +
            "biometric_enabled,single_tx_limit_usd,daily_limit_usd,referral_code,referred_by," +
            "created_at,last_login_at"

    companion object {
        fun create(context: Context): OneFinanceRepository =
            OneFinanceRepository(SupabaseBackend.get(context))
    }

    private fun currentUid(): String? = backend.currentUser.value?.id

    private fun requireUid(): String = currentUid()
        ?: throw IllegalStateException("Session Supabase requise pour effectuer cette opération.")

    private fun requireUser(uid: String) {
        if (uid.isBlank() || currentUid() != uid) {
            throw IllegalStateException("La session Supabase ne correspond pas à cet utilisateur.")
        }
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = backend.currentUser.value ?: return false
        return user.email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true) && user.emailVerified
    }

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

    private fun query(vararg values: Pair<String, String>): String = backend.query(*values)

    private fun <T> poll(intervalMillis: Long = 15_000L, read: suspend () -> T): Flow<T> = flow {
        while (currentCoroutineContext().isActive) {
            emit(read())
            delay(intervalMillis)
        }
    }

    private suspend fun rows(table: String, vararg filters: Pair<String, String>): JSONArray =
        backend.select(table, query("select" to "*", *filters))

    private suspend fun profile(uid: String): JSONObject? =
        backend.select(
            "profiles",
            query(
                "select" to profileColumns,
                "id" to "eq.$uid",
                "limit" to "1"
            )
        ).let { if (it.length() == 0) null else it.getJSONObject(0) }

    /** True once a referral code has been applied to this account (applied at most once). */
    suspend fun hasReferralSponsor(uid: String): Boolean = try {
        profile(uid)?.stringVal("referred_by").orEmpty().isNotBlank()
    } catch (error: kotlinx.coroutines.CancellationException) {
        throw error
    } catch (error: Exception) {
        false
    }

    private fun profileModel(row: JSONObject, uid: String): OneUserProfile =
        row.toOneUserProfile(uid).copy(email = backend.currentUser.value?.email.orEmpty())

    private suspend fun <T> capture(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

    private fun jsonArrayFlow(
        table: String,
        vararg filters: Pair<String, String>
    ): Flow<JSONArray> = backend.observe(table, query("select" to "*", *filters))

    fun observeProviderConfig(): Flow<ProviderConfig> = poll {
        val row = call("read_wallet_provider_config")
        ProviderConfig(
            oneCardEnabled = row.booleanVal("oneCardEnabled"),
            providerName = row.stringVal("providerName")
        )
    }

    fun observeReferralConfig(): Flow<ReferralConfig> = poll {
        call("read_wallet_referral_config").toReferralConfig()
    }

    suspend fun refreshFiatWallets(uid: String): List<FiatWalletBalance> {
        if (uid.isBlank() || currentUid() != uid) {
            return OneCurrency.entries.map { FiatWalletBalance(currency = it) }
        }
        val byCurrency = rows("fiat_wallets", "user_id" to "eq.$uid")
            .toObjects { it.toFiatWallet() }
            .associateBy { it.currency }
        return OneCurrency.entries.map { currency ->
            byCurrency[currency] ?: FiatWalletBalance(currency = currency)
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
        if (uid.isBlank() || currentUid() != uid) return false
        val existing = profile(uid)
        call("ensure_wallet_account")
        val row = profile(uid)
        if (row != null) {
            val names = listOf(firstName.trim(), lastName.trim()).filter { it.isNotBlank() }
            val candidateName = names.joinToString(" ").ifBlank { displayName.trim() }
            val name = row.stringVal("display_name").ifBlank { candidateName }
            val phone = row.stringVal("phone_number").ifBlank {
                phoneNumber.trim().ifBlank { backend.currentUser.value?.phoneNumber.orEmpty() }
            }
            val photo = row.stringVal("photo_url").ifBlank {
                photoUrl.trim().ifBlank { backend.currentUser.value?.photoUrl.orEmpty() }
            }
            if (name.length >= 2 && (
                    row.stringVal("display_name").isBlank() ||
                        (row.stringVal("phone_number").isBlank() && phone.isNotBlank()) ||
                        (row.stringVal("photo_url").isBlank() && photo.isNotBlank())
                    )
            ) {
                call(
                    "update_wallet_profile",
                    "p_display_name" to name,
                    "p_phone_number" to phone,
                    "p_photo_url" to photo
                )
            }
        }
        return existing == null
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
        return capture {
            requireUser(uid)
            val existing = profile(uid) ?: throw IllegalStateException("Profil introuvable.")
            val name = displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: existing.stringVal("display_name").ifBlank { "Utilisateur ONE" }
            call(
                "update_wallet_profile",
                "p_display_name" to name,
                "p_phone_number" to cleanPhone,
                "p_photo_url" to (photoDataUrl ?: existing.stringVal("photo_url"))
            )
            Unit
        }
    }

    fun observeUserProfile(uid: String): Flow<OneUserProfile> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(OneUserProfile(userId = uid))
        return backend.observe(
            "profiles",
            query("select" to profileColumns, "id" to "eq.$uid", "limit" to "1")
        ).map { rows ->
            if (rows.length() == 0) OneUserProfile(userId = uid)
            else profileModel(rows.getJSONObject(0), uid).copy(
                hasPinConfigured = backend.rpcBoolean("wallet_pin_is_configured")
            )
        }
    }

    fun observeFiatWallets(uid: String): Flow<List<FiatWalletBalance>> {
        if (uid.isBlank() || currentUid() != uid) {
            return flowOf(OneCurrency.entries.map { FiatWalletBalance(currency = it) })
        }
        return jsonArrayFlow("fiat_wallets", "user_id" to "eq.$uid").map { rows ->
            val byCurrency = rows.toObjects { it.toFiatWallet() }.associateBy { it.currency }
            OneCurrency.entries.map { byCurrency[it] ?: FiatWalletBalance(currency = it) }
        }
    }

    fun observeUserDeposits(uid: String): Flow<List<DepositRecord>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "deposits", "user_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toDepositRecord() } }
    }

    fun observeAllDepositsForAdmin(): Flow<List<DepositRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        return jsonArrayFlow("deposits", "order" to "created_at.desc")
            .map { it.toObjects { row -> row.toDepositRecord() } }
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
        val validation = ManualDepositValidator.validate(rail, currency, amount, transactionNumber, proofImageData)
        validation.exceptionOrNull()?.let { return Result.failure(it) }
        return capture {
            requireUser(uid)
            val result = call(
                "submit_wallet_deposit",
                "p_method" to rail.id,
                "p_currency" to currency.code,
                "p_amount" to FinancialCalculator.roundTwo(amount),
                "p_transaction_number" to transactionNumber.trim(),
                "p_proof_image_data" to proofImageData.trim(),
                "p_note" to note.trim()
            )
            val cleanAmount = FinancialCalculator.roundTwo(amount)
            val fee = result.doubleVal("fee_amount")
            DepositRecord(
                id = result.stringVal("deposit_id"),
                referenceCode = result.stringVal("reference_code"),
                userId = uid,
                userName = backend.currentUser.value?.displayName.orEmpty().ifBlank { userName },
                method = rail,
                currency = currency,
                amount = cleanAmount,
                feeAmount = fee,
                netAmount = result.doubleVal("net_amount"),
                beneficiaryName = "ONE WALLET",
                transactionNumber = transactionNumber.trim(),
                normalizedTxKey = ManualDepositValidator.buildDuplicateLockKey(
                    rail, validation.getOrThrow()
                ),
                proofImageData = proofImageData.trim(),
                note = note.trim(),
                status = result.stringVal("status", "PENDING_VERIFICATION"),
                rawMethod = rail.id,
                createdAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun adminResolveDeposit(depositId: String, approve: Boolean, adminNote: String): Result<Unit> =
        capture {
            requireUid()
            call(
                "admin_resolve_wallet_deposit",
                "p_deposit_id" to depositId,
                "p_approve" to approve,
                "p_admin_note" to adminNote.trim()
            )
            Unit
        }

    suspend fun auditFinancialConsistencyReport(): Result<FinancialAuditReport> = capture {
        requireUid()
        val result = call("admin_audit_fiat_wallet_balances")
        val anomaliesJson = result.optJSONArray("anomalies") ?: JSONArray()
        val anomalies = (0 until anomaliesJson.length()).map { index ->
            val anomaly = anomaliesJson.getJSONObject(index)
            val currencyCode = anomaly.stringVal("currency")
            val expected = anomaly.doubleVal("expected_amount")
            val actual = anomaly.doubleVal("actual_amount")
            val difference = anomaly.doubleVal("discrepancy")
            FinancialAnomaly(
                userId = anomaly.stringVal("user_id"),
                currency = OneCurrency.fromCode(currencyCode),
                type = anomaly.stringVal(
                    "type",
                    if (difference > 0) "SURPLUS_DETECTE" else "DEFICIT_DETECTE"
                ),
                expectedAmount = expected,
                actualAmount = actual,
                discrepancy = difference,
                description = "Écart $currencyCode : attendu ${"%.2f".format(expected)}, réel ${"%.2f".format(actual)}"
            )
        }
        val truncated = result.booleanVal("anomalies_truncated")
        FinancialAuditReport(
            auditedAt = result.timestampVal("audited_at").takeIf { it > 0L } ?: System.currentTimeMillis(),
            usersAudited = result.intVal("users_audited"),
            approvedTransactionsChecked = result.intVal("approved_transactions_checked"),
            htgExpectedNetTotal = result.doubleVal("htg_expected_net_total"),
            htgActualWalletTotal = result.doubleVal("htg_actual_wallet_total"),
            usdExpectedNetTotal = result.doubleVal("usd_expected_net_total"),
            usdActualWalletTotal = result.doubleVal("usd_actual_wallet_total"),
            anomalies = anomalies,
            summaryMessage = when {
                truncated -> "Audit terminé : ${result.intVal("anomaly_count")} écart(s), affichage limité à 1 000 anomalies."
                anomalies.isEmpty() -> "Audit OK : ${result.intVal("users_audited")} compte(s), aucune anomalie détectée."
                else -> "Audit terminé : ${result.intVal("anomaly_count", anomalies.size)} écart(s) détecté(s)."
            }
        )
    }

    suspend fun adminAuditAndReconcileBalances(): Result<String> = capture {
        requireUid()
        if (!isCurrentUserAdmin()) throw SecurityException("Administrateur vérifié requis.")
        throw UnsupportedOperationException(
            "Le schéma courant fournit uniquement un audit en lecture seule; aucune RPC de réconciliation sûre n’existe."
        )
    }

    fun observeUserWithdrawals(uid: String): Flow<List<WithdrawalRecord>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "withdrawals", "user_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toWithdrawalRecord() } }
    }

    fun observeAllWithdrawalsForAdmin(): Flow<List<WithdrawalRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        return jsonArrayFlow("withdrawals", "order" to "created_at.desc")
            .map { it.toObjects { row -> row.toWithdrawalRecord() } }
    }

    @Deprecated("Pass a caller-owned stable idempotencyKey to the keyed overload.")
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
    ): Result<WithdrawalRecord> = Result.failure(
        IllegalStateException("Un identifiant idempotent stable fourni par l’appelant est requis pour un retrait.")
    )

    suspend fun submitWithdrawalRequest(
        uid: String,
        userProfile: OneUserProfile,
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        destinationAccount: String,
        pin: String,
        usdToHtgRate: Double?,
        usdtToUsdRate: Double?,
        idempotencyKey: String
    ): Result<WithdrawalRecord> = capture {
        requireUser(uid)
        if (userProfile.userId != uid) throw SecurityException("Profil utilisateur invalide.")
        if (idempotencyKey.length !in 16..128) {
            throw IllegalArgumentException("Un identifiant idempotent stable valide est requis.")
        }
        val walletRows = rows("fiat_wallets", "user_id" to "eq.$uid", "currency" to "eq.${currency.code}")
        val available = if (walletRows.length() == 0) 0.0 else walletRows.getJSONObject(0).doubleVal("available_balance")
        val cleanAmount = FinancialCalculator.roundTwo(amount)
        val destination = WithdrawalInputValidator.validate(
            rail, currency, cleanAmount, available, destinationAccount
        ).getOrThrow()
        val result = call(
            "request_wallet_withdrawal",
            "p_method" to rail.id,
            "p_currency" to currency.code,
            "p_amount" to cleanAmount,
            "p_destination_account" to destination,
            "p_idempotency_key" to idempotencyKey,
            "p_pin" to pin
        )
        val storedWithdrawal = result.optJSONObject("withdrawal")
        val id = result.stringVal("withdrawal_id").ifBlank { storedWithdrawal?.stringVal("id").orEmpty() }
        WithdrawalRecord(
            id = id,
            referenceCode = result.stringVal("reference_code").ifBlank {
                storedWithdrawal?.stringVal("reference_code").orEmpty()
            },
            userId = uid,
            userName = backend.currentUser.value?.displayName.orEmpty(),
            method = rail,
            currency = currency,
            amount = result.doubleVal("amount", storedWithdrawal?.doubleVal("amount") ?: cleanAmount),
            feeAmount = result.doubleVal("fee_amount", storedWithdrawal?.doubleVal("fee_amount") ?: 0.0),
            netPayout = result.doubleVal("net_payout", storedWithdrawal?.doubleVal("net_payout") ?: 0.0),
            destinationAccount = destination,
            status = result.stringVal("status").ifBlank {
                storedWithdrawal?.stringVal("status", "PENDING") ?: "PENDING"
            },
            pinVerified = true,
            rawMethod = rail.id,
            provider = "MANUAL",
            idempotencyKey = storedWithdrawal?.stringVal("idempotency_key").orEmpty().ifBlank { idempotencyKey },
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun adminResolveWithdrawal(withdrawalId: String, approve: Boolean, adminNote: String): Result<Unit> =
        capture {
            requireUid()
            call(
                "admin_resolve_wallet_withdrawal",
                "p_withdrawal_id" to withdrawalId,
                "p_approve" to approve,
                "p_admin_note" to adminNote.trim()
            )
            Unit
        }

    fun observeVirtualCardRequest(uid: String): Flow<VirtualCardRequestRecord?> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(null)
        return jsonArrayFlow("virtual_card_requests", "user_id" to "eq.$uid", "limit" to "1")
            .map { if (it.length() == 0) null else it.getJSONObject(0).toVirtualCardRecord() }
    }

    suspend fun registerVirtualCardWaitlist(uid: String, holderName: String): Result<Unit> {
        if (holderName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Veuillez saisir le nom complet du titulaire."))
        }
        return capture {
            requireUser(uid)
            call("register_wallet_card_waitlist", "p_holder_name" to holderName.trim())
            Unit
        }
    }

    suspend fun searchRecipient(query: String, currentUid: String): Result<List<UserDirectoryEntry>> {
        val q = query.trim()
        if (q.isBlank()) return Result.success(emptyList())
        if (q.length !in 3..100) {
            return Result.failure(IllegalArgumentException("La recherche doit contenir 3 à 100 caractères."))
        }
        return capture {
            requireUser(currentUid)
            val results = call("search_wallet_recipients", "p_query" to q)
                .optJSONArray("results") ?: JSONArray()
            results.toObjects { it.toRecipientSearchEntry() }
        }
    }

    suspend fun verifyRecipientActive(recipientUid: String): Result<UserDirectoryEntry> = capture {
        requireUid()
        UUID.fromString(recipientUid)
        val result = call(
            "search_wallet_recipients_by_ids",
            "p_user_ids" to JSONArray().put(recipientUid)
        ).optJSONArray("results") ?: JSONArray()
        result.toObjects { it.toRecipientSearchEntry() }
            .firstOrNull { it.userId == recipientUid }
            ?: throw IllegalStateException("Compte destinataire introuvable ou inactif.")
    }

    suspend fun verifyActiveRecipientByOneId(oneId: String, currentUid: String): Result<UserDirectoryEntry> {
        val cleanId = oneId.trim().uppercase(Locale.ROOT)
        return capture {
            requireUser(currentUid)
            val results = call("search_wallet_recipients", "p_query" to cleanId)
                .optJSONArray("results") ?: JSONArray()
            val found = results.toObjects { it.toRecipientSearchEntry() }
                .firstOrNull { it.oneId.equals(cleanId, ignoreCase = true) }
                ?: throw IllegalStateException("Aucun compte ONE WALLET trouvé pour $cleanId.")
            found.also {
                if (it.userId == currentUid) {
                    throw IllegalArgumentException("Impossible de scanner votre propre QR Code pour vous envoyer des fonds.")
                }
                if (!it.isEligibleRecipient) throw IllegalStateException("Ce compte ONE WALLET est actuellement suspendu.")
            }
        }
    }

    suspend fun fetchDirectoryEntriesByIds(uids: List<String>): Map<String, UserDirectoryEntry> {
        val cleanIds = uids.filter { it.isNotBlank() }.distinct().take(15)
        if (cleanIds.isEmpty()) return emptyMap()
        requireUid()
        cleanIds.forEach { UUID.fromString(it) }
        val ids = JSONArray().also { array -> cleanIds.forEach(array::put) }
        val results = call(
            "search_wallet_recipients_by_ids",
            "p_user_ids" to ids
        ).optJSONArray("results") ?: JSONArray()
        return results.toObjects { it.toRecipientSearchEntry() }.associateBy { it.userId }
    }

    fun observeUserTransfers(uid: String): Flow<List<TransferRecord>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        val sent = jsonArrayFlow(
            "transfers", "sender_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toTransferRecord() } }
        val received = jsonArrayFlow(
            "transfers", "recipient_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toTransferRecord() } }
        return combine(sent, received) { out, incoming ->
            (out + incoming).distinctBy { it.id }.sortedByDescending { it.createdAt }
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
        if (idempotencyKey.length !in 16..128) {
            return Result.failure(IllegalArgumentException("Un identifiant idempotent stable valide est requis."))
        }
        if (biometricVerified) {
            return Result.failure(
                UnsupportedOperationException("La RPC de transfert actuelle exige un PIN et ne prend pas en charge l’authentification biométrique.")
            )
        }
        return capture {
            val uid = requireUid()
            if (senderProfile.userId != uid) throw SecurityException("Profil expéditeur invalide.")
            if (!recipient.isEligibleRecipient) throw IllegalStateException("Le compte destinataire est inactif.")
            val result = call(
                "execute_wallet_transfer",
                "p_recipient_one_id" to recipient.oneId,
                "p_currency" to currency.code,
                "p_amount" to FinancialCalculator.roundTwo(amount),
                "p_note" to note.trim(),
                "p_idempotency_key" to idempotencyKey,
                "p_pin" to pin
            )
            val storedTransfer = result.optJSONObject("transfer")
            val id = result.stringVal("transfer_id").ifBlank { storedTransfer?.stringVal("id").orEmpty() }
            TransferRecord(
                id = id,
                referenceCode = result.stringVal("reference_code").ifBlank {
                    storedTransfer?.stringVal("reference_code").orEmpty()
                },
                senderId = uid,
                senderName = senderProfile.displayName,
                senderOneId = senderProfile.oneId,
                senderPhotoUrl = senderProfile.photoUrl,
                recipientId = recipient.userId,
                recipientName = recipient.displayName,
                recipientOneId = recipient.oneId,
                recipientPhotoUrl = recipient.photoUrl,
                currency = currency,
                amount = result.doubleVal("amount", storedTransfer?.doubleVal("amount") ?: amount),
                feeAmount = result.doubleVal("fee_amount", storedTransfer?.doubleVal("fee_amount") ?: 0.0),
                totalDebited = result.doubleVal(
                    "total_debited",
                    storedTransfer?.doubleVal("total_debited") ?: 0.0
                ),
                note = note.trim(),
                authMethod = "PIN",
                idempotencyKey = idempotencyKey,
                status = result.stringVal("status").ifBlank {
                    storedTransfer?.stringVal("status", "COMPLETED") ?: "COMPLETED"
                },
                createdAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun setupOrUpdatePin(uid: String, newPin: String): Result<Unit> = capture {
        requireUser(uid)
        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashPin(newPin, salt)
        call("set_wallet_pin", "p_pin_hash" to hash, "p_pin_salt" to salt)
        Unit
    }

    suspend fun updateSecurityPreference(uid: String, field: String, value: Boolean): Result<Unit> {
        if (field != "twoFactorEnabled" && field != "biometricEnabled") {
            return Result.failure(IllegalArgumentException("Paramètre de sécurité invalide."))
        }
        return capture {
            requireUser(uid)
            call(
                "update_wallet_security_preference",
                "p_field" to field,
                "p_value" to value
            )
            Unit
        }
    }

    suspend fun updateTransactionLimits(
        uid: String,
        singleLimitUsd: Double,
        dailyLimitUsd: Double
    ): Result<Unit> = capture {
        requireUser(uid)
        call(
            "update_wallet_transaction_limits",
            "p_single_limit_usd" to singleLimitUsd,
            "p_daily_limit_usd" to dailyLimitUsd
        )
        Unit
    }

    fun observeUserKyc(uid: String): Flow<List<KycSubmissionRecord>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "kyc_submissions", "user_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toKycRecord() } }
    }

    fun observeAllKycForAdmin(): Flow<List<KycSubmissionRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        return jsonArrayFlow("kyc_submissions", "order" to "created_at.desc")
            .map { it.toObjects { row -> row.toKycRecord() } }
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
        return capture {
            requireUser(uid)
            call(
                "submit_wallet_kyc",
                "p_full_name" to fullName.trim(),
                "p_document_type" to documentType.trim(),
                "p_document_number" to documentNumber.trim(),
                "p_country" to country.trim(),
                "p_document_photo_uri" to documentPhotoUri.trim()
            )
            Unit
        }
    }

    suspend fun adminResolveKyc(submissionId: String, approve: Boolean, adminNote: String): Result<Unit> =
        capture {
            requireUid()
            call(
                "admin_resolve_wallet_kyc",
                "p_submission_id" to submissionId,
                "p_approve" to approve,
                "p_admin_note" to adminNote.trim()
            )
            Unit
        }

    fun observeSecurityLogs(uid: String): Flow<List<SecurityLogEntry>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "security_logs", "user_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toSecurityLogEntry() } }
    }

    fun observeReferralWallet(uid: String): Flow<ReferralWallet> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(ReferralWallet(userId = uid))
        return jsonArrayFlow("referral_wallets", "user_id" to "eq.$uid", "limit" to "1")
            .map { if (it.length() == 0) ReferralWallet(userId = uid) else it.getJSONObject(0).toReferralWallet(uid) }
    }

    fun observeMyInvitedReferrals(uid: String): Flow<List<ReferralRecord>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "referrals", "referrer_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toReferralRecord() } }
    }

    fun observeMySponsorReferral(uid: String): Flow<ReferralRecord?> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(null)
        return jsonArrayFlow("referrals", "referred_user_id" to "eq.$uid", "limit" to "1")
            .map { if (it.length() == 0) null else it.getJSONObject(0).toReferralRecord() }
    }

    fun observeAllReferralsForAdmin(): Flow<List<ReferralRecord>> {
        if (!isCurrentUserAdmin()) return flowOf(emptyList())
        return jsonArrayFlow("referrals", "order" to "created_at.desc")
            .map { it.toObjects { row -> row.toReferralRecord() } }
    }

    fun observeReferralTransactions(uid: String): Flow<List<ReferralTransactionRecord>> {
        if (uid.isBlank() || currentUid() != uid) return flowOf(emptyList())
        return jsonArrayFlow(
            "referral_transactions", "user_id" to "eq.$uid", "order" to "created_at.desc"
        ).map { it.toObjects { row -> row.toReferralTransactionRecord() } }
    }

    suspend fun applyReferralCode(
        currentProfile: OneUserProfile,
        rawCodeOrLink: String,
        emailVerified: Boolean
    ): Result<Unit> {
        val code = ReferralCodeHelper.extractReferralCode(rawCodeOrLink)
        return capture {
            requireUser(currentProfile.userId)
            val result = call("apply_wallet_referral", "p_referral_code" to code)
            if (backend.currentUser.value?.emailVerified == true) {
                call("award_wallet_referral", "p_referral_id" to result.stringVal("referral_id"))
            }
            Unit
        }
    }

    suspend fun validateAndAwardReferral(referralId: String): Result<Unit> = capture {
        requireUid()
        call("award_wallet_referral", "p_referral_id" to referralId)
        Unit
    }

    suspend fun convertReferralPointsToCashback(
        uid: String,
        oneId: String,
        pointsToConvert: Int
    ): Result<Double> = capture {
        requireUser(uid)
        val result = call("convert_wallet_referral_points", "p_points" to pointsToConvert)
        result.doubleVal("usd_credited")
    }

    suspend fun adminRejectReferral(referralId: String): Result<Unit> = capture {
        requireUid()
        call("admin_reject_wallet_referral", "p_referral_id" to referralId)
        Unit
    }

    suspend fun adminUpdateReferralConfig(config: ReferralConfig): Result<Unit> = capture {
        requireUid()
        call(
            "admin_update_wallet_referral_config",
            "p_points_per_referral" to config.pointsPerReferral,
            "p_referee_welcome_points" to config.refereeWelcomePoints,
            "p_points_per_usd" to config.pointsPerUsd,
            "p_min_convert_points" to config.minConvertPoints,
            "p_max_convert_points" to config.maxConvertPoints,
            "p_enabled" to config.isEnabled
        )
        Unit
    }

    private fun <T> JSONArray.toObjects(mapper: (JSONObject) -> T): List<T> =
        (0 until length()).map { mapper(getJSONObject(it)) }

    private fun sha256Hex(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
