package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.OneCurrency
import com.example.model.PaymentRail
import com.example.model.TransactionItem
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.max
import kotlin.math.round

object PinSecurityHelper {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256
    private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun encodeBase64(bytes: ByteArray): String {
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            out.append(B64_CHARS[b0 ushr 2])
            out.append(B64_CHARS[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) B64_CHARS[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) B64_CHARS[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64(input: String): ByteArray {
        val clean = input.trim().replace("\n", "").replace("\r", "")
        if (clean.isEmpty()) return ByteArray(0)
        val buffer = ArrayList<Byte>((clean.length * 3) / 4)
        var i = 0
        while (i + 3 < clean.length) {
            val c0 = B64_CHARS.indexOf(clean[i])
            val c1 = B64_CHARS.indexOf(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') -1 else B64_CHARS.indexOf(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') -1 else B64_CHARS.indexOf(clean[i + 3])
            require(c0 >= 0 && c1 >= 0) { "Base64 invalide" }
            buffer.add((((c0 shl 2) or (c1 ushr 4)) and 0xFF).toByte())
            if (c2 >= 0) {
                buffer.add((((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte())
            }
            if (c3 >= 0 && c2 >= 0) {
                buffer.add((((c2 and 0x03) shl 6) or c3).toByte())
            }
            i += 4
        }
        return buffer.toByteArray()
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return encodeBase64(bytes)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val cleanPin = pin.trim()
        require(cleanPin.length in 4..6 && cleanPin.all { it.isDigit() }) {
            "Le code PIN doit contenir entre 4 et 6 chiffres."
        }
        val salt = decodeBase64(saltBase64)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(cleanPin.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val derived = factory.generateSecret(spec).encoded
        return encodeBase64(derived)
    }

    fun verifyPin(pin: String, storedHash: String, storedSalt: String): Boolean {
        if (pin.isBlank() || storedHash.isBlank() || storedSalt.isBlank()) return false
        return try {
            val candidate = hashPin(pin, storedSalt)
            MessageDigest.isEqual(candidate.toByteArray(), storedHash.toByteArray())
        } catch (_: Exception) {
            false
        }
    }
}

object PasswordSecurityHelper {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256
    private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun encodeBase64(bytes: ByteArray): String {
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            out.append(B64_CHARS[b0 ushr 2])
            out.append(B64_CHARS[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) B64_CHARS[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) B64_CHARS[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64(input: String): ByteArray {
        val clean = input.trim().replace("\n", "").replace("\r", "")
        if (clean.isEmpty()) return ByteArray(0)
        val buffer = ArrayList<Byte>((clean.length * 3) / 4)
        var i = 0
        while (i + 3 < clean.length) {
            val c0 = B64_CHARS.indexOf(clean[i])
            val c1 = B64_CHARS.indexOf(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') -1 else B64_CHARS.indexOf(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') -1 else B64_CHARS.indexOf(clean[i + 3])
            require(c0 >= 0 && c1 >= 0) { "Base64 invalide" }
            buffer.add((((c0 shl 2) or (c1 ushr 4)) and 0xFF).toByte())
            if (c2 >= 0) {
                buffer.add((((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte())
            }
            if (c3 >= 0 && c2 >= 0) {
                buffer.add((((c2 and 0x03) shl 6) or c3).toByte())
            }
            i += 4
        }
        return buffer.toByteArray()
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return encodeBase64(bytes)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        require(password.length >= 6) {
            "Le mot de passe doit contenir au moins 6 caractères."
        }
        val salt = decodeBase64(saltBase64)
        require(salt.isNotEmpty()) { "Sel cryptographique invalide." }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val derived = factory.generateSecret(spec).encoded
        return encodeBase64(derived)
    }

    fun verifyPassword(password: String, storedHash: String, storedSalt: String): Boolean {
        if (password.isEmpty() || storedHash.isBlank() || storedSalt.isBlank()) return false
        return try {
            val candidate = hashPassword(password, storedSalt)
            MessageDigest.isEqual(candidate.toByteArray(), storedHash.toByteArray())
        } catch (_: Exception) {
            false
        }
    }
}

object FinancialCalculator {

    fun roundTwo(value: Double): Double = round(value * 100.0) / 100.0

    fun roundFour(value: Double): Double = round(value * 10_000.0) / 10_000.0

    fun calculateDepositFee(amount: Double, rail: PaymentRail): Double {
        if (amount <= 0.0) return 0.0
        return roundTwo(amount * (rail.depositFeePercent / 100.0))
    }

    fun calculateWithdrawFee(amount: Double, rail: PaymentRail): Double {
        if (amount <= 0.0) return 0.0
        return roundTwo(amount * (rail.withdrawFeePercent / 100.0))
    }

    /**
     * Transfer between ONE WALLET accounts: 0.5% transparent fee (min 0.00, rounded to 2 decimals)
     */
    fun calculateTransferFee(amount: Double): Double {
        if (amount <= 0.0) return 0.0
        return roundTwo(amount * 0.005)
    }

    fun deriveOneId(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        val hex = digest.take(4).joinToString("") { "%02X".format(it) }
        return "ONE-$hex"
    }

    fun deriveEvmAddress(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(("EVM-$uid").toByteArray())
        val hex = digest.take(20).joinToString("") { "%02x".format(it) }
        return "0x$hex"
    }

    fun convertToUsdApprox(amount: Double, currency: OneCurrency, usdToHtgRate: Double?, usdtToUsdRate: Double?): Double {
        return when (currency) {
            OneCurrency.USD -> amount
            OneCurrency.USDT -> amount * (usdtToUsdRate ?: 1.0)
            OneCurrency.HTG -> {
                val htgRate = usdToHtgRate ?: 0.0
                if (htgRate > 0.0) amount / htgRate else 0.0
            }
        }
    }

    fun validateLimit(amountUsdApprox: Double, singleLimitUsd: Double): String? {
        if (amountUsdApprox <= 0.0) return null
        if (amountUsdApprox > singleLimitUsd) {
            return "Montant supérieur à votre limite par opération ($%,.2f USD). Complétez votre KYC ou ajustez vos limites dans Profil.".format(singleLimitUsd)
        }
        return null
    }
}

object ManualDepositValidator {
    const val MAX_MANUAL_DEPOSIT_AMOUNT = 500_000.0
    const val NATCASH_MIN_HTG = 20.0
    const val MIN_PROOF_LENGTH = 20
    const val MAX_PROOF_LENGTH = 250_000
    private val ALLOWED_DEPOSIT_RAILS = setOf(PaymentRail.MONCASH, PaymentRail.NATCASH)
    private val ALLOWED_DEPOSIT_CURRENCIES = setOf(OneCurrency.HTG, OneCurrency.USD)
    private val VALID_TX_REGEX = Regex("^[A-Z0-9_]{4,64}$")

    fun normalizeTransactionNumber(raw: String): String {
        return raw.trim()
            .uppercase()
            .replace(Regex("[\\s-]+"), "")
    }

    fun buildDuplicateLockKey(rail: PaymentRail, normalizedTxNumber: String): String {
        return "${rail.id}_$normalizedTxNumber"
    }

    fun validate(
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        rawTransactionNumber: String,
        proofImageData: String
    ): Result<String> {
        if (rail !in ALLOWED_DEPOSIT_RAILS) {
            return Result.failure(IllegalArgumentException("Seuls MonCash et NatCash sont acceptés pour les dépôts manuels."))
        }
        if (currency !in ALLOWED_DEPOSIT_CURRENCIES) {
            return Result.failure(IllegalArgumentException("Devise non prise en charge pour ce dépôt (${currency.code})."))
        }
        if (!amount.isFinite() || amount <= 0.0 || amount > MAX_MANUAL_DEPOSIT_AMOUNT) {
            return Result.failure(IllegalArgumentException("Montant invalide (doit être compris entre 0 et $MAX_MANUAL_DEPOSIT_AMOUNT)."))
        }
        if (rail == PaymentRail.NATCASH && currency == OneCurrency.HTG && amount < NATCASH_MIN_HTG) {
            return Result.failure(IllegalArgumentException("NatCash exige un montant minimum de 20 HTG."))
        }
        val normalizedTx = normalizeTransactionNumber(rawTransactionNumber)
        if (!VALID_TX_REGEX.matches(normalizedTx)) {
            return Result.failure(
                IllegalArgumentException("Numéro de transaction invalide (minimum 4 caractères alphanumériques requis).")
            )
        }
        val cleanProof = proofImageData.trim()
        if (cleanProof.length < MIN_PROOF_LENGTH) {
            return Result.failure(
                IllegalArgumentException("La capture d'écran du paiement est obligatoire pour soumettre un dépôt.")
            )
        }
        if (cleanProof.length > MAX_PROOF_LENGTH) {
            return Result.failure(
                IllegalArgumentException("La capture d'écran dépasse la taille maximale autorisée.")
            )
        }
        return Result.success(normalizedTx)
    }
}

object WithdrawalInputValidator {
    const val MAX_WITHDRAWAL_AMOUNT = 500_000.0
    const val NATCASH_MIN_HTG = 20.0
    const val MIN_PHONE_DIGITS = 8
    private val ALLOWED_WITHDRAW_RAILS = setOf(PaymentRail.MONCASH, PaymentRail.NATCASH)
    private val ALLOWED_WITHDRAW_CURRENCIES = setOf(OneCurrency.HTG, OneCurrency.USD)

    fun isValidBeneficiaryPhone(rawPhone: String): Boolean {
        val digits = rawPhone.filter { it.isDigit() }
        return digits.length >= MIN_PHONE_DIGITS
    }

    fun validate(
        rail: PaymentRail,
        currency: OneCurrency,
        amount: Double,
        availableBalance: Double,
        rawDestinationPhone: String
    ): Result<String> {
        if (rail !in ALLOWED_WITHDRAW_RAILS) {
            return Result.failure(IllegalArgumentException("Seuls MonCash et NatCash sont autorisés pour les retraits."))
        }
        if (currency !in ALLOWED_WITHDRAW_CURRENCIES) {
            return Result.failure(IllegalArgumentException("Seules les devises HTG et USD sont disponibles pour le retrait."))
        }
        if (!amount.isFinite() || amount <= 0.0 || amount > MAX_WITHDRAWAL_AMOUNT) {
            return Result.failure(IllegalArgumentException("Montant de retrait invalide (doit être compris entre 0 et $MAX_WITHDRAWAL_AMOUNT)."))
        }
        if (rail == PaymentRail.NATCASH && currency == OneCurrency.HTG && amount < NATCASH_MIN_HTG) {
            return Result.failure(IllegalArgumentException("NatCash exige un montant minimum de 20 HTG."))
        }
        if (amount > availableBalance + 0.0001) {
            return Result.failure(IllegalStateException("Solde ${currency.code} insuffisant."))
        }
        val trimmedPhone = rawDestinationPhone.trim()
        if (!isValidBeneficiaryPhone(trimmedPhone)) {
            return Result.failure(
                IllegalArgumentException("Numéro ${rail.displayName} invalide (minimum $MIN_PHONE_DIGITS chiffres requis).")
            )
        }
        return Result.success(trimmedPhone)
    }
}

object PaymentProofImageHelper {
    private const val DATA_URL_PREFIX = "data:image/jpeg;base64,"

    fun encodeUriToDataUrl(context: Context, uri: Uri): Result<String> {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return Result.failure(IllegalArgumentException("Impossible de lire l'image sélectionnée."))

            val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxDim / sampleSize > 960) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return Result.failure(IllegalArgumentException("Format d'image non pris en charge."))

            val scaledBitmap = scaleDown(rawBitmap, 480)
            if (scaledBitmap !== rawBitmap) rawBitmap.recycle()

            var quality = 68
            var encodedBytes = compressJpeg(scaledBitmap, quality)
            while (encodedBytes.size > 165_000 && quality > 30) {
                quality -= 12
                encodedBytes = compressJpeg(scaledBitmap, quality)
            }
            scaledBitmap.recycle()

            val base64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
            val dataUrl = DATA_URL_PREFIX + base64
            if (dataUrl.length > ManualDepositValidator.MAX_PROOF_LENGTH) {
                return Result.failure(IllegalArgumentException("Capture trop volumineuse après compression."))
            }
            Result.success(dataUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeDataUrlToBitmap(dataUrl: String): ImageBitmap? {
        if (dataUrl.isBlank()) return null
        return try {
            val base64Part = dataUrl.substringAfter("base64,", dataUrl).trim()
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(src: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxEdge) return src
        val ratio = maxEdge.toFloat() / largest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}

object LedgerHashUtils {
    fun newReferenceCode(prefix: String): String {
        val shortHex = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        return "$prefix-$shortHex"
    }

    fun newIdempotencyKey(): String = UUID.randomUUID().toString()

    fun computeEntryHash(
        referenceId: String,
        debitAccount: String,
        creditAccount: String,
        amount: Double,
        currency: String,
        timestamp: Long
    ): String {
        val payload = "$referenceId|$debitAccount|$creditAccount|$amount|$currency|$timestamp"
        val bytes = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

object ReceiptUtils {

    fun formatTransactionReceipt(tx: TransactionItem, ownerName: String, oneId: String): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        val dateStr = sdf.format(Date(tx.timestamp))
        val statusFr = translateStatus(tx.status)
        return buildString {
            appendLine("======================================")
            appendLine("          ONE WALLET — REÇU           ")
            appendLine("         Développé par JS DEV         ")
            appendLine("======================================")
            appendLine("Référence     : ${tx.referenceCode.ifBlank { tx.txHash }}")
            appendLine("Date          : $dateStr")
            appendLine("Titulaire     : $ownerName ($oneId)")
            appendLine("Type          : ${tx.type.name}")
            appendLine("Statut        : $statusFr")
            appendLine("--------------------------------------")
            appendLine("Opération     : ${tx.title}")
            if (tx.subtitle.isNotBlank()) {
                appendLine("Détails       : ${tx.subtitle}")
            }
            appendLine("Montant       : ${tx.amountCrypto.ifBlank { tx.formattedUsd }}")
            appendLine("Frais         : ${"%.2f".format(tx.feeUsd)} ${tx.currency}")
            appendLine("Canal / Réseau: ${tx.network}")
            appendLine("Empreinte ID  : ${tx.txHash}")
            appendLine("======================================")
            appendLine("Document généré par ONE WALLET.")
        }
    }

    fun formatTransferReceipt(
        transfer: com.example.model.TransferRecord,
        isIncoming: Boolean
    ): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        val dateStr = sdf.format(Date(transfer.createdAt))
        val statusFr = translateStatus(transfer.status)
        val authLabel = if (transfer.authMethod.equals("BIOMETRIC", ignoreCase = true)) {
            "Biométrie sécurisée"
        } else {
            "Code PIN ONE"
        }
        return buildString {
            appendLine("======================================")
            appendLine("      ONE WALLET — REÇU TRANSFERT     ")
            appendLine("======================================")
            appendLine("Référence     : ${transfer.referenceCode}")
            appendLine("Date & heure  : $dateStr")
            appendLine("Direction     : ${if (isIncoming) "Transfert reçu" else "Transfert envoyé"}")
            appendLine("Statut        : $statusFr")
            appendLine("--------------------------------------")
            appendLine("Expéditeur    : ${transfer.senderName} (${transfer.senderOneId})")
            appendLine("Destinataire  : ${transfer.recipientName} (${transfer.recipientOneId})")
            if (transfer.recipientPhone.isNotBlank()) {
                appendLine("Tél. dest.    : ${transfer.recipientPhone}")
            }
            appendLine("--------------------------------------")
            appendLine("Montant envoyé: ${"%.2f".format(transfer.amount)} ${transfer.currency.code}")
            appendLine("Frais         : ${"%.2f".format(transfer.feeAmount)} ${transfer.currency.code}")
            appendLine("Total débité  : ${"%.2f".format(transfer.totalDebited)} ${transfer.currency.code}")
            if (transfer.note.isNotBlank()) {
                appendLine("Motif         : ${transfer.note}")
            }
            appendLine("Validation    : $authLabel")
            appendLine("ID Transaction: ${transfer.id}")
            appendLine("======================================")
            appendLine("Document certifié par ONE WALLET.")
        }
    }

    fun formatWithdrawalReceipt(
        withdrawal: com.example.model.WithdrawalRecord,
        ownerName: String,
        oneId: String
    ): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        val dateStr = sdf.format(Date(withdrawal.createdAt))
        val statusFr = translateStatus(withdrawal.status)
        return buildString {
            appendLine("======================================")
            appendLine("       ONE WALLET — REÇU RETRAIT      ")
            appendLine("======================================")
            appendLine("Référence     : ${withdrawal.referenceCode}")
            appendLine("Date & heure  : $dateStr")
            appendLine("Titulaire     : $ownerName ($oneId)")
            appendLine("Statut        : $statusFr")
            appendLine("--------------------------------------")
            appendLine("Moyen         : ${withdrawal.displayMethodName}")
            if (withdrawal.provider.isNotBlank()) {
                appendLine("Passerelle    : ${withdrawal.provider}")
            }
            appendLine("Destinataire  : ${withdrawal.destinationAccount}")
            if (withdrawal.beneficiaryName.isNotBlank()) {
                appendLine("Bénéficiaire  : ${withdrawal.beneficiaryName}")
            }
            appendLine("Montant débité: ${"%.2f".format(withdrawal.amount)} ${withdrawal.currency.code}")
            appendLine("Frais         : ${"%.2f".format(withdrawal.feeAmount)} ${withdrawal.currency.code}")
            appendLine("Montant net   : ${"%.2f".format(withdrawal.netPayout)} ${withdrawal.currency.code}")
            if (withdrawal.note.isNotBlank()) {
                appendLine("Note          : ${withdrawal.note}")
            }
            appendLine("ID Retrait    : ${withdrawal.id}")
            appendLine("======================================")
            appendLine("Document certifié par ONE WALLET.")
        }
    }

    fun translateStatus(rawStatus: String): String = when (rawStatus.uppercase()) {
        "PENDING", "PENDING_VERIFICATION", "REGISTERED", "EN ATTENTE" -> "En attente"
        "APPROVED", "APPROUVÉ" -> "Approuvé"
        "VALIDATED", "VALIDÉ" -> "Validé"
        "CREDITED", "CRÉDITÉ" -> "Crédité"
        "CONFIRMED", "COMPLETED", "CONFIRMÉE" -> "Confirmée"
        "REJECTED", "REFUSÉ" -> "Refusé"
        "FAILED", "ÉCHOUÉE" -> "Échouée"
        "CANCELLED", "ANNULÉE" -> "Annulée"
        else -> rawStatus
    }

    fun shareReceipt(context: Context, receiptText: String, title: String = "Reçu ONE WALLET") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, receiptText)
        }
        context.startActivity(Intent.createChooser(intent, "Partager ou exporter le reçu"))
    }

    fun saveReceiptToDownloads(context: Context, fileName: String, receiptText: String): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, "$fileName.txt")
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ONE_Wallet")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(Exception("Impossible de créer le fichier dans Téléchargements."))
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(receiptText.toByteArray(Charsets.UTF_8))
                }
                Result.success("Téléchargements/ONE_Wallet/$fileName.txt")
            } else {
                shareReceipt(context, receiptText, fileName)
                Result.success("Ouvert via le menu de partage")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

object PhoneNumberHelper {
    fun normalize(raw: String): String = raw.filter { it.isDigit() }

    fun isValidPhone(raw: String): Boolean {
        val digits = normalize(raw)
        return digits.length in 7..15
    }

    fun matches(storedNormalized: String, queryRaw: String): Boolean {
        val qDigits = normalize(queryRaw)
        if (qDigits.length < 4 || storedNormalized.isBlank()) return false
        return storedNormalized == qDigits ||
            storedNormalized.endsWith(qDigits) ||
            storedNormalized.contains(qDigits) ||
            (qDigits.length >= 7 && qDigits.endsWith(storedNormalized))
    }
}

data class PinFailureOutcome(
    val newFailureCount: Int,
    val lockedUntilMs: Long,
    val triggeredLockout: Boolean,
    val remainingAttempts: Int
)

object PinBruteForceGuard {
    const val MAX_FAILED_ATTEMPTS = 3
    const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L

    fun isLocked(pinLockedUntil: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        return pinLockedUntil > nowMs
    }

    fun remainingLockSeconds(pinLockedUntil: Long, nowMs: Long = System.currentTimeMillis()): Long {
        if (pinLockedUntil <= nowMs) return 0L
        return ((pinLockedUntil - nowMs) / 1000L).coerceAtLeast(1L)
    }

    fun nextFailureState(currentFailures: Int, nowMs: Long = System.currentTimeMillis()): PinFailureOutcome {
        val next = (currentFailures.coerceAtLeast(0)) + 1
        return if (next >= MAX_FAILED_ATTEMPTS) {
            PinFailureOutcome(
                newFailureCount = 0,
                lockedUntilMs = nowMs + LOCKOUT_DURATION_MS,
                triggeredLockout = true,
                remainingAttempts = 0
            )
        } else {
            PinFailureOutcome(
                newFailureCount = next,
                lockedUntilMs = 0L,
                triggeredLockout = false,
                remainingAttempts = MAX_FAILED_ATTEMPTS - next
            )
        }
    }
}

object TransferValidator {
    const val MAX_TRANSFER_NOTE_LENGTH = 200
    const val MAX_SINGLE_TRANSFER_AMOUNT = 500_000.0
    const val UNUSUAL_AMOUNT_USD_THRESHOLD = 250.0
    const val RAPID_WINDOW_MS = 5 * 60 * 1000L
    const val RAPID_COUNT_THRESHOLD = 3

    fun maxSendableAmount(availableBalance: Double): Double {
        if (availableBalance <= 0.0) return 0.0
        val approx = FinancialCalculator.roundTwo(availableBalance / 1.005)
        val total = FinancialCalculator.roundTwo(approx + FinancialCalculator.calculateTransferFee(approx))
        return if (total <= availableBalance) approx else FinancialCalculator.roundTwo((approx - 0.01).coerceAtLeast(0.0))
    }

    fun validatePreFlight(
        senderUid: String,
        recipient: com.example.model.UserDirectoryEntry,
        amount: Double,
        availableBalance: Double,
        note: String,
        singleLimitUsd: Double,
        approxUsd: Double
    ): Result<Unit> {
        if (recipient.userId.isBlank()) {
            return Result.failure(IllegalArgumentException("Veuillez sélectionner un destinataire ONE WALLET valide."))
        }
        if (recipient.userId == senderUid) {
            return Result.failure(IllegalArgumentException("Vous ne pouvez pas effectuer un transfert vers votre propre compte."))
        }
        if (!recipient.isEligibleRecipient) {
            return Result.failure(IllegalStateException("Le compte destinataire sélectionné est inactif ou suspendu."))
        }
        if (!amount.isFinite() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Veuillez saisir un montant strictement positif."))
        }
        if (amount > MAX_SINGLE_TRANSFER_AMOUNT) {
            return Result.failure(IllegalArgumentException("Le montant dépasse le plafond technique autorisé."))
        }
        if (note.trim().length > MAX_TRANSFER_NOTE_LENGTH) {
            return Result.failure(IllegalArgumentException("Le motif ne peut pas dépasser $MAX_TRANSFER_NOTE_LENGTH caractères."))
        }
        val fee = FinancialCalculator.calculateTransferFee(amount)
        val totalDebited = FinancialCalculator.roundTwo(amount + fee)
        if (totalDebited > availableBalance + 0.0001) {
            return Result.failure(
                IllegalStateException("Solde insuffisant (${"%.2f".format(availableBalance)} disponible, ${"%.2f".format(totalDebited)} requis frais inclus).")
            )
        }
        FinancialCalculator.validateLimit(approxUsd, singleLimitUsd)?.let {
            return Result.failure(IllegalStateException(it))
        }
        return Result.success(Unit)
    }

    fun isUnusualActivity(
        approxUsd: Double,
        singleLimitUsd: Double,
        recentOutgoingTimestamps: List<Long>,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        val rapidCount = recentOutgoingTimestamps.count { nowMs - it in 0..RAPID_WINDOW_MS }
        return when {
            approxUsd >= UNUSUAL_AMOUNT_USD_THRESHOLD ->
                "Montant important détecté (${"%.2f".format(approxUsd)} USD eq.)."
            singleLimitUsd > 0.0 && approxUsd >= singleLimitUsd * 0.75 ->
                "Opération proche de votre plafond par transaction."
            rapidCount + 1 >= RAPID_COUNT_THRESHOLD ->
                "Fréquence élevée détectée (${rapidCount + 1} transferts en moins de 5 minutes)."
            else -> null
        }
    }
}

object ReferralCodeHelper {
    private val CODE_REGEX = Regex("^[A-Z0-9-]{5,24}$")
    const val SHARE_BASE_URL = "https://ais-pre-u2x2ngv5vydlowxeogc6yz-200394141557.us-west2.run.app/?ref="

    fun deriveReferralCode(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(("ONE-REF-$uid").toByteArray())
        val hex = digest.take(3).joinToString("") { "%02X".format(it) }
        return "ONE$hex"
    }

    fun buildPersonalLink(referralCode: String): String {
        val clean = referralCode.trim().uppercase()
        return if (clean.isBlank()) "" else "$SHARE_BASE_URL$clean"
    }

    fun extractReferralCode(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val afterRefParam = if ("ref=" in trimmed.lowercase()) {
            trimmed.substringAfter("ref=", "")
                .substringBefore("&")
                .substringBefore("#")
        } else if ("/invite/" in trimmed.lowercase()) {
            trimmed.substringAfter("/invite/", "")
                .substringBefore("?")
                .substringBefore("/")
        } else {
            trimmed
        }
        return afterRefParam.trim().uppercase()
    }

    fun isValidCodeFormat(rawCode: String): Boolean {
        val clean = extractReferralCode(rawCode)
        return CODE_REGEX.matches(clean)
    }

    fun buildShareMessage(referralCode: String, link: String): String {
        return "Rejoins ONE WALLET avec mon code de parrainage $referralCode et gagne des récompenses en cashback USD ! Inscris-toi ici : $link"
    }
}

object ReferralCashbackValidator {

    fun pointsToUsd(points: Int, pointsPerUsd: Int): Double {
        if (points <= 0 || pointsPerUsd <= 0) return 0.0
        return FinancialCalculator.roundTwo(points.toDouble() / pointsPerUsd.toDouble())
    }

    fun validateApplyReferral(
        currentUid: String,
        rawCodeInput: String,
        sponsor: com.example.model.UserDirectoryEntry?,
        alreadyHasReferrer: Boolean
    ): Result<com.example.model.UserDirectoryEntry> {
        if (alreadyHasReferrer) {
            return Result.failure(IllegalStateException("Vous avez déjà utilisé un code de parrainage sur ce compte."))
        }
        val cleanCode = ReferralCodeHelper.extractReferralCode(rawCodeInput)
        if (!ReferralCodeHelper.isValidCodeFormat(cleanCode)) {
            return Result.failure(IllegalArgumentException("Code ou lien de parrainage invalide."))
        }
        if (sponsor == null || sponsor.userId.isBlank()) {
            return Result.failure(IllegalStateException("Aucun compte ONE WALLET actif ne correspond au code $cleanCode."))
        }
        if (sponsor.userId == currentUid) {
            return Result.failure(IllegalStateException("Auto-parrainage interdit : vous ne pouvez pas utiliser votre propre code."))
        }
        if (!sponsor.isEligibleRecipient) {
            return Result.failure(IllegalStateException("Le compte du parrain n'est pas actif."))
        }
        if (!sponsor.referralCode.equals(cleanCode, ignoreCase = true)) {
            return Result.failure(IllegalStateException("Le code saisi ne correspond pas au parrain sélectionné."))
        }
        return Result.success(sponsor)
    }

    fun validateConversion(
        pointsToConvert: Int,
        availablePoints: Int,
        config: com.example.model.ReferralConfig
    ): Result<Double> {
        if (!config.isEnabled) {
            return Result.failure(IllegalStateException("Les conversions cashback sont temporairement suspendues par l'administration."))
        }
        if (pointsToConvert <= 0) {
            return Result.failure(IllegalArgumentException("Veuillez saisir un nombre de points valide."))
        }
        if (pointsToConvert < config.minConvertPoints) {
            return Result.failure(IllegalArgumentException("Minimum requis : ${config.minConvertPoints} points par conversion."))
        }
        if (pointsToConvert > config.maxConvertPoints) {
            return Result.failure(IllegalArgumentException("Maximum autorisé : ${config.maxConvertPoints} points par conversion."))
        }
        if (pointsToConvert > availablePoints) {
            return Result.failure(IllegalStateException("Solde insuffisant ($availablePoints points disponibles)."))
        }
        val usdAmount = pointsToUsd(pointsToConvert, config.pointsPerUsd)
        if (usdAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Montant USD trop faible pour être crédité."))
        }
        return Result.success(usdAmount)
    }
}

object OneReceiveHelper {
    fun buildPayUri(oneId: String, currency: OneCurrency, amount: Double? = null): String {
        val cleanId = oneId.trim().uppercase()
        if (cleanId.isBlank()) return ""
        val base = "onewallet://pay?oneId=$cleanId&currency=${currency.code}"
        return if (amount != null && amount.isFinite() && amount > 0.0) {
            "$base&amount=${"%.2f".format(Locale.US, amount)}"
        } else {
            base
        }
    }

    fun buildShareReceiveMessage(
        displayName: String,
        oneId: String,
        currency: OneCurrency,
        amount: Double? = null
    ): String {
        val owner = displayName.trim().ifBlank { "Membre ONE WALLET" }
        val amountText = if (amount != null && amount.isFinite() && amount > 0.0) {
            " d'un montant de ${"%.2f".format(Locale.US, amount)} ${currency.code}"
        } else {
            " en ${currency.code}"
        }
        return "Envoyez-moi de l'argent$amountText sur ONE WALLET ($owner) via mon identifiant : $oneId"
    }
}

data class ParsedOneQrPayload(
    val oneId: String,
    val currency: OneCurrency? = null,
    val amount: Double? = null
)

object OneQrPaymentParser {
    private val ONE_ID_REGEX = Regex("^ONE-[A-Z0-9]{4,12}$")

    fun parse(rawContent: String): Result<ParsedOneQrPayload> {
        val trimmed = rawContent.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("QR Code vide ou illisible."))
        }

        // Direct ONE-XXXX identifier QR code
        val upperDirect = trimmed.uppercase()
        if (ONE_ID_REGEX.matches(upperDirect)) {
            return Result.success(ParsedOneQrPayload(oneId = upperDirect))
        }

        // Strict onewallet://pay?oneId=ONE-...&currency=...(&amount=...) URI parsing
        return try {
            val uri = java.net.URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: ""
            val host = uri.host?.lowercase() ?: ""
            if (scheme != "onewallet" || host != "pay") {
                return Result.failure(
                    IllegalArgumentException("QR Code non reconnu : seul un QR Code ONE WALLET valide est accepté.")
                )
            }

            val queryParams = (uri.rawQuery ?: "")
                .split("&")
                .mapNotNull { pair ->
                    if (pair.isBlank()) return@mapNotNull null
                    val idx = pair.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val key = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                    val value = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    key to value
                }
                .toMap()

            val rawOneId = (queryParams["oneId"] ?: "").trim().uppercase()
            if (!ONE_ID_REGEX.matches(rawOneId)) {
                return Result.failure(
                    IllegalArgumentException("QR Code invalide : identifiant ONE WALLET manquant ou incorrect.")
                )
            }

            val rawCurrency = (queryParams["currency"] ?: "").trim().uppercase()
            val parsedCurrency = if (rawCurrency.isBlank()) {
                null
            } else {
                OneCurrency.entries.firstOrNull { it.code == rawCurrency }
                    ?: return Result.failure(
                        IllegalArgumentException("Devise QR non prise en charge ($rawCurrency). Seuls USD, HTG et USDT sont acceptés.")
                    )
            }

            val rawAmount = (queryParams["amount"] ?: "").trim()
            val parsedAmount = if (rawAmount.isBlank()) {
                null
            } else {
                val value = rawAmount.replace(',', '.').toDoubleOrNull()
                if (value == null || !value.isFinite() || value <= 0.0 || value > TransferValidator.MAX_SINGLE_TRANSFER_AMOUNT) {
                    return Result.failure(
                        IllegalArgumentException("Montant encodé dans le QR Code invalide.")
                    )
                }
                FinancialCalculator.roundTwo(value)
            }

            Result.success(
                ParsedOneQrPayload(
                    oneId = rawOneId,
                    currency = parsedCurrency,
                    amount = parsedAmount
                )
            )
        } catch (_: Exception) {
            Result.failure(
                IllegalArgumentException("QR Code non reconnu : seul un QR Code de paiement ONE WALLET actif est accepté.")
            )
        }
    }
}

object WalletBreakdownHelper {
    private val CONFIRMED_DEPOSIT_STATUSES = setOf("APPROVED", "CONFIRMED", "COMPLETED")
    private val CONFIRMED_WITHDRAWAL_STATUSES = setOf("COMPLETED", "CONFIRMED", "APPROVED", "SENT")

    fun buildSummaries(
        wallets: List<com.example.model.FiatWalletBalance>,
        deposits: List<com.example.model.DepositRecord>,
        withdrawals: List<com.example.model.WithdrawalRecord>
    ): List<com.example.model.CurrencyWalletSummary> {
        val walletMap = wallets.associateBy { it.currency }
        return OneCurrency.entries.map { currency ->
            val w = walletMap[currency] ?: com.example.model.FiatWalletBalance(currency = currency)
            val pendingDep = deposits
                .filter { it.currency == currency && it.status.equals("PENDING_VERIFICATION", ignoreCase = true) }
                .sumOf { it.netAmount.takeIf { net -> net > 0.0 } ?: it.amount }
            val confirmedDep = deposits
                .filter { it.currency == currency && it.status.uppercase() in CONFIRMED_DEPOSIT_STATUSES }
                .sumOf { it.netAmount.takeIf { net -> net > 0.0 } ?: it.amount }
            val pendingWdr = withdrawals
                .filter { it.currency == currency && it.status.equals("PENDING", ignoreCase = true) }
                .sumOf { it.amount }
            val confirmedWdr = withdrawals
                .filter { it.currency == currency && it.status.uppercase() in CONFIRMED_WITHDRAWAL_STATUSES }
                .sumOf { it.amount }
            com.example.model.CurrencyWalletSummary(
                currency = currency,
                availableBalance = w.availableBalance.coerceAtLeast(0.0),
                lockedBalance = w.lockedBalance.coerceAtLeast(0.0),
                pendingDepositAmount = FinancialCalculator.roundTwo(pendingDep),
                pendingWithdrawalAmount = FinancialCalculator.roundTwo(pendingWdr),
                confirmedDepositsTotal = FinancialCalculator.roundTwo(confirmedDep),
                confirmedWithdrawalsTotal = FinancialCalculator.roundTwo(confirmedWdr)
            )
        }
    }

    fun filterActiveCryptoAssets(assets: List<com.example.model.CryptoAsset>): List<com.example.model.CryptoAsset> {
        return assets.filter { it.balance > 0.0 }
    }
}

object FinancialDashboardCalculator {
    private val APPROVED_STATUSES = setOf(
        "APPROVED", "CONFIRMED", "COMPLETED", "SENT", "VALIDATED", "CREDITED",
        "APPROUVÉ", "APPROUVÉE", "CONFIRMÉE", "CONFIRMEE", "TERMINÉ", "TERMINEE", "VALIDÉ"
    )
    private val PENDING_STATUSES = setOf(
        "PENDING", "PENDING_VERIFICATION", "PROCESSING", "RESERVED", "REGISTERED", "EN ATTENTE"
    )
    private val REJECTED_STATUSES = setOf(
        "REJECTED", "FAILED", "CANCELLED", "CANCELED", "REFUSÉ", "REFUSE", "ÉCHOUÉE", "ECHOUEE", "ANNULÉE"
    )

    fun isApprovedStatus(rawStatus: String): Boolean = rawStatus.trim().uppercase() in APPROVED_STATUSES
    fun isPendingStatus(rawStatus: String): Boolean = rawStatus.trim().uppercase() in PENDING_STATUSES
    fun isRejectedOrFailedStatus(rawStatus: String): Boolean = rawStatus.trim().uppercase() in REJECTED_STATUSES

    /**
     * Computes all 7 dashboard KPIs strictly separated by currency (HTG vs USD)
     * and strictly ignoring pending, reserved, processing, failed, or rejected items.
     */
    fun compute(
        currentUserId: String,
        deposits: List<com.example.model.DepositRecord>,
        withdrawals: List<com.example.model.WithdrawalRecord>,
        transfers: List<com.example.model.TransferRecord>,
        otherApprovedTransactions: List<TransactionItem> = emptyList()
    ): com.example.model.FinancialDashboardMetrics {
        fun computeForCurrency(currency: OneCurrency): com.example.model.CurrencyFinancialTotals {
            val approvedDeps = deposits.filter { it.currency == currency && isApprovedStatus(it.status) }
            val approvedWdrs = withdrawals.filter { it.currency == currency && isApprovedStatus(it.status) }
            val approvedTransfers = transfers.filter { it.currency == currency && isApprovedStatus(it.status) }
            val incomingTrfs = approvedTransfers.filter { it.recipientId == currentUserId }
            val outgoingTrfs = approvedTransfers.filter { it.senderId == currentUserId }

            val extraApproved = otherApprovedTransactions.filter { tx ->
                tx.currency.equals(currency.code, ignoreCase = true) &&
                    isApprovedStatus(tx.status) &&
                    tx.type !in setOf(
                        com.example.model.TransactionType.DEPOSIT,
                        com.example.model.TransactionType.WITHDRAWAL,
                        com.example.model.TransactionType.TRANSFER_SENT,
                        com.example.model.TransactionType.TRANSFER_RECEIVED
                    )
            }

            val depTotal = FinancialCalculator.roundTwo(
                approvedDeps.sumOf { it.netAmount.takeIf { n -> n > 0.0 } ?: it.amount }
            )
            val wdrTotal = FinancialCalculator.roundTwo(approvedWdrs.sumOf { it.amount })
            val trfInTotal = FinancialCalculator.roundTwo(incomingTrfs.sumOf { it.amount })
            val trfOutTotal = FinancialCalculator.roundTwo(
                outgoingTrfs.sumOf { it.totalDebited.takeIf { d -> d > 0.0 } ?: it.amount }
            )
            val extraVolume = FinancialCalculator.roundTwo(extraApproved.sumOf { it.nativeAmount })

            val feesTotal = FinancialCalculator.roundTwo(
                approvedDeps.sumOf { it.feeAmount } +
                    approvedWdrs.sumOf { it.feeAmount } +
                    outgoingTrfs.sumOf { it.feeAmount } +
                    extraApproved.sumOf { it.feeUsd }
            )

            val approvedCount = approvedDeps.size + approvedWdrs.size + incomingTrfs.size + outgoingTrfs.size + extraApproved.size
            val totalVolume = FinancialCalculator.roundTwo(depTotal + wdrTotal + trfInTotal + trfOutTotal + extraVolume)

            return com.example.model.CurrencyFinancialTotals(
                currency = currency,
                totalApprovedDeposits = depTotal,
                totalApprovedWithdrawals = wdrTotal,
                totalIncomingTransfers = trfInTotal,
                totalOutgoingTransfers = trfOutTotal,
                approvedTransactionsCount = approvedCount,
                totalFeesCollected = feesTotal,
                totalVolume = totalVolume
            )
        }

        val htg = computeForCurrency(OneCurrency.HTG)
        val usd = computeForCurrency(OneCurrency.USD)

        val pendingCount = deposits.count { isPendingStatus(it.status) } +
            withdrawals.count { isPendingStatus(it.status) } +
            transfers.count { isPendingStatus(it.status) }
        val rejectedCount = deposits.count { isRejectedOrFailedStatus(it.status) } +
            withdrawals.count { isRejectedOrFailedStatus(it.status) } +
            transfers.count { isRejectedOrFailedStatus(it.status) }

        return com.example.model.FinancialDashboardMetrics(
            htg = htg,
            usd = usd,
            totalApprovedCount = htg.approvedTransactionsCount + usd.approvedTransactionsCount,
            pendingExcludedCount = pendingCount,
            rejectedExcludedCount = rejectedCount
        )
    }

    fun filterTransactions(
        transactions: List<TransactionItem>,
        filterKey: String
    ): List<TransactionItem> {
        return when (filterKey.trim().uppercase()) {
            "ALL", "TOUTES" -> transactions
            "APPROVED", "APPROUVÉES", "APPROUVEES" -> transactions.filter { isApprovedStatus(it.status) }
            "PENDING", "EN ATTENTE" -> transactions.filter { isPendingStatus(it.status) }
            "REJECTED", "REFUSÉES", "REFUSEES" -> transactions.filter { isRejectedOrFailedStatus(it.status) }
            "DEPOSIT", "DÉPÔTS", "DEPOTS" -> transactions.filter { it.type == com.example.model.TransactionType.DEPOSIT }
            "WITHDRAWAL", "RETRAITS" -> transactions.filter { it.type == com.example.model.TransactionType.WITHDRAWAL }
            "TRANSFER", "TRANSFERTS" -> transactions.filter {
                it.type == com.example.model.TransactionType.TRANSFER_SENT ||
                    it.type == com.example.model.TransactionType.TRANSFER_RECEIVED
            }
            "HTG" -> transactions.filter { it.currency.equals("HTG", ignoreCase = true) }
            "USD" -> transactions.filter { it.currency.equals("USD", ignoreCase = true) }
            "SEND" -> transactions.filter { it.type == com.example.model.TransactionType.SEND }
            "RECEIVE" -> transactions.filter { it.type == com.example.model.TransactionType.RECEIVE }
            else -> transactions
        }
    }

    enum class ActivityDateRange(val label: String) {
        ALL("Toutes dates"),
        TODAY("Aujourd'hui"),
        LAST_7_DAYS("7 derniers jours"),
        LAST_30_DAYS("30 derniers jours")
    }

    fun filterTransactionsMulti(
        transactions: List<TransactionItem>,
        typeFilter: String = "Tous",
        currencyFilter: String = "Toutes",
        statusFilter: String = "Tous",
        dateRange: ActivityDateRange = ActivityDateRange.ALL,
        nowMs: Long = System.currentTimeMillis()
    ): List<TransactionItem> {
        val dayMs = 24L * 60L * 60L * 1000L
        val cutoffMs = when (dateRange) {
            ActivityDateRange.ALL -> Long.MIN_VALUE
            ActivityDateRange.TODAY -> {
                val cal = java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis
            }
            ActivityDateRange.LAST_7_DAYS -> nowMs - 7L * dayMs
            ActivityDateRange.LAST_30_DAYS -> nowMs - 30L * dayMs
        }

        return transactions.filter { tx ->
            val typeOk = when (typeFilter.trim().uppercase()) {
                "TOUS", "TOUTES", "ALL", "" -> true
                "DÉPÔTS", "DEPOTS", "DEPOSIT" -> tx.type == com.example.model.TransactionType.DEPOSIT
                "RETRAITS", "WITHDRAWAL" -> tx.type == com.example.model.TransactionType.WITHDRAWAL
                "TRANSFERTS", "TRANSFER" -> tx.type == com.example.model.TransactionType.TRANSFER_SENT ||
                    tx.type == com.example.model.TransactionType.TRANSFER_RECEIVED ||
                    tx.type == com.example.model.TransactionType.SEND ||
                    tx.type == com.example.model.TransactionType.RECEIVE
                else -> true
            }
            val currencyOk = when (currencyFilter.trim().uppercase()) {
                "TOUTES", "TOUS", "ALL", "" -> true
                else -> tx.currency.equals(currencyFilter.trim(), ignoreCase = true)
            }
            val statusOk = when (statusFilter.trim().uppercase()) {
                "TOUS", "TOUTES", "ALL", "" -> true
                "APPROUVÉES", "APPROUVEES", "APPROVED" -> isApprovedStatus(tx.status)
                "EN ATTENTE", "PENDING" -> isPendingStatus(tx.status)
                "REFUSÉES", "REFUSEES", "REJECTED" -> isRejectedOrFailedStatus(tx.status)
                else -> true
            }
            val dateOk = if (dateRange == ActivityDateRange.ALL) true else tx.timestamp >= cutoffMs
            typeOk && currencyOk && statusOk && dateOk
        }
    }
}

object QrBitmapExporter {

    fun renderQrCardBitmap(
        content: String,
        ownerName: String,
        identifierLabel: String,
        currencyLabel: String
    ): Bitmap {
        val width = 760
        val height = 940
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        // Deep obsidian background matching ONE WALLET branding
        canvas.drawColor(android.graphics.Color.parseColor("#0A0F1E"))

        val cardPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#111B33")
        }
        val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#00E5FF")
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 3f
        }
        val outerRect = android.graphics.RectF(32f, 32f, width - 32f, height - 32f)
        canvas.drawRoundRect(outerRect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(outerRect, 36f, 36f, borderPaint)

        val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#00E5FF")
            textSize = 34f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText("ONE WALLET • QR DE PAIEMENT", width / 2f, 106f, titlePaint)

        val ownerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 30f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText(ownerName.ifBlank { "Membre ONE WALLET" }, width / 2f, 156f, ownerPaint)

        // White QR container matching QrCodeCanvas
        val qrSize = 500f
        val qrLeft = (width - qrSize) / 2f
        val qrTop = 196f
        val whitePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
        }
        canvas.drawRoundRect(
            android.graphics.RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
            28f,
            28f,
            whitePaint
        )

        val gridCount = 21
        val padding = 28f
        val cellSize = (qrSize - padding * 2) / gridCount
        val seed = content.hashCode()
        val modulePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0B0E17")
        }

        for (r in 0 until gridCount) {
            for (c in 0 until gridCount) {
                val isAnchor = (r < 7 && c < 7) ||
                    (r < 7 && c >= gridCount - 7) ||
                    (r >= gridCount - 7 && c < 7)

                val isAnchorOuter = isAnchor && (
                    r == 0 || r == 6 || c == 0 || c == 6 ||
                        r == 0 || r == 6 || c == gridCount - 1 || c == gridCount - 7 ||
                        r == gridCount - 1 || r == gridCount - 7 || c == 0 || c == 6
                    )

                val isAnchorInner = isAnchor && (
                    (r in 2..4 && c in 2..4) ||
                        (r in 2..4 && c in (gridCount - 5)..(gridCount - 3)) ||
                        (r in (gridCount - 5)..(gridCount - 3) && c in 2..4)
                    )

                val isCenter = r in 8..12 && c in 8..12
                val isFilled = when {
                    isCenter -> false
                    isAnchorOuter || isAnchorInner -> true
                    isAnchor -> false
                    else -> {
                        val hashVal = (seed xor (r * 31 + c * 17))
                        (hashVal % 3 == 0) || ((r + c) % 4 == 0)
                    }
                }
                if (isFilled) {
                    val left = qrLeft + padding + c * cellSize
                    val top = qrTop + padding + r * cellSize
                    canvas.drawRect(left, top, left + cellSize * 0.92f, top + cellSize * 0.92f, modulePaint)
                }
            }
        }

        // Center badge inside QR
        val centerCx = qrLeft + qrSize / 2f
        val centerCy = qrTop + qrSize / 2f
        val badgePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0B5CFF")
        }
        canvas.drawCircle(centerCx, centerCy, 44f, badgePaint)
        val badgeTextPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 24f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText("ONE", centerCx, centerCy + 8f, badgeTextPaint)

        val idPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#00E5FF")
            textSize = 36f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText(identifierLabel.ifBlank { "ONE WALLET" }, width / 2f, 770f, idPaint)

        val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 24f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText(currencyLabel, width / 2f, 820f, subPaint)
        canvas.drawText("Scannez dans ONE WALLET pour payer", width / 2f, 868f, subPaint)

        return bitmap
    }

    fun saveQrCardToGallery(
        context: Context,
        content: String,
        ownerName: String,
        identifierLabel: String,
        currencyLabel: String
    ): Result<String> {
        return try {
            val bitmap = renderQrCardBitmap(content, ownerName, identifierLabel, currencyLabel)
            val safeId = identifierLabel.ifBlank { "ONE" }.replace("[^A-Za-z0-9_-]".toRegex(), "_")
            val fileName = "ONE_QR_${safeId}_${System.currentTimeMillis() / 1000}.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ONE_Wallet")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: run {
                        bitmap.recycle()
                        return Result.failure(Exception("Impossible de créer le fichier image."))
                    }
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                bitmap.recycle()
                Result.success("Images/ONE_Wallet/$fileName")
            } else {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
                val cacheDir = java.io.File(context.cacheDir, "shared_qr").apply { mkdirs() }
                val file = java.io.File(cacheDir, fileName)
                file.writeBytes(out.toByteArray())
                Result.success(file.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

