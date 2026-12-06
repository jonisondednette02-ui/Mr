package com.example.data

import android.net.Uri
import com.example.BuildConfig
import com.example.model.OneCurrency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class TranzakPaymentSession(
    val transactionId: String = "",
    val reference: String = "",
    val amount: Double = 0.0,
    val currency: String = "HTG",
    val paymentMethod: String = "moncash",
    val status: String = "pending",
    val credited: Boolean = false,
    val paymentUrl: String? = null,
    val clientSecret: String? = null,
    val publishableKey: String? = null,
    val testMode: Boolean = true,
    val simulated: Boolean = false,
    val failureReason: String? = null
)

internal class TranzakHttpException(
    val statusCode: Int,
    message: String
) : IllegalStateException(message)

internal object TranzakHttpErrorMapper {
    private val ERROR_FIELD_REGEX = Regex(""""error"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val MESSAGE_FIELD_REGEX = Regex(""""message"\s*:\s*"((?:[^"\\]|\\.)*)"""")

    internal fun extractDetail(rawBody: String?): String {
        val text = rawBody?.trim().orEmpty()
        if (text.isBlank()) return ""
        val parsedFromJson = runCatching {
            val obj = JSONObject(text)
            obj.optString("error").orEmpty()
                .ifBlank { obj.optString("message").orEmpty() }
                .trim()
        }.getOrNull().orEmpty()
        if (parsedFromJson.isNotBlank()) return parsedFromJson

        val regexMatch = ERROR_FIELD_REGEX.find(text) ?: MESSAGE_FIELD_REGEX.find(text)
        return regexMatch?.groupValues?.getOrNull(1)
            ?.replace("\\\"", "\"")
            ?.replace("\\n", " ")
            ?.trim()
            .orEmpty()
    }

    fun mapHttpError(statusCode: Int, rawBody: String?): String {
        val detail = extractDetail(rawBody)
        return when (statusCode) {
            404 -> {
                if (detail.equals("Payment not found", ignoreCase = true)) {
                    "Transaction Tranzak introuvable côté serveur (HTTP 404)."
                } else {
                    "Fonction Tranzak Supabase introuvable (HTTP 404). Vérifiez son déploiement."
                }
            }
            401 -> "Authentification expirée ou non autorisée (HTTP 401). Veuillez vous reconnecter puis réessayer."
            403 -> if (detail.isNotBlank()) {
                "Accès refusé par le serveur Tranzak (HTTP 403) : $detail"
            } else {
                "Accès refusé par le serveur Tranzak (HTTP 403). Vérifiez vos autorisations."
            }
            400, 409, 422 -> if (detail.isNotBlank()) {
                "Requête invalide (HTTP $statusCode) : $detail"
            } else {
                "Paramètres de paiement invalides (HTTP $statusCode)."
            }
            in 500..504 -> if (detail.isNotBlank()) {
                "Erreur de passerelle Tranzak ou configuration serveur (HTTP $statusCode) : $detail"
            } else {
                "Erreur de passerelle Tranzak ou secrets manquants côté serveur (HTTP $statusCode)."
            }
            else -> if (detail.isNotBlank()) {
                "Erreur serveur Tranzak ($statusCode) : $detail"
            } else {
                "Erreur serveur Tranzak (HTTP $statusCode)."
            }
        }
    }

    fun mapNetworkException(throwable: Throwable): IllegalStateException {
        return when (throwable) {
            is TranzakHttpException -> throwable
            is SupabaseApiException -> IllegalStateException(
                "Erreur Supabase (${throwable.statusCode}) : ${throwable.message}",
                throwable
            )
            is IllegalStateException -> throwable
            is SocketTimeoutException -> IllegalStateException(
                "Délai d'attente dépassé lors de la communication avec Tranzak. Veuillez réessayer."
            )
            is UnknownHostException, is ConnectException, is IOException -> IllegalStateException(
                "Connexion réseau impossible avec le serveur ONE WALLET. Vérifiez votre connexion Internet."
            )
            else -> IllegalStateException(
                throwable.message?.ifBlank { null }
                    ?: "Erreur inattendue lors de la communication avec Tranzak."
            )
        }
    }
}

/**
 * Client communicating strictly with ONE WALLET's Supabase Edge Function endpoints
 * (`/api/tranzak/...`). Never embeds Tranzak server secrets in Android
 * and never confirms payments from client redirects alone.
 */
class TranzakPaymentClient(
    private val backend: SupabaseBackend? = SupabaseBackend.currentOrNull(),
    private val backendBaseUrl: String = BuildConfig.SUPABASE_TRANZAK_FUNCTION_URL,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun requireBackendBaseUrl(): String {
        val cleanBase = backendBaseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            throw IllegalStateException(
                "URL de la fonction Tranzak Supabase non configurée."
            )
        }
        if (!cleanBase.startsWith("https://")) {
            throw IllegalStateException("L’URL de la fonction Tranzak doit utiliser HTTPS.")
        }
        return cleanBase
    }

    private fun requireBackend(): SupabaseBackend = backend
        ?: throw IllegalStateException("Session Supabase indisponible. Connectez-vous puis réessayez.")

    private suspend fun requireSupabaseBearerToken(forceRefresh: Boolean = false): String =
        requireBackend().accessToken(forceRefresh)

    private suspend fun executeAuthenticatedJsonRequest(
        buildRequest: (accessToken: String) -> Request
    ): JSONObject {
        val firstToken = requireSupabaseBearerToken(forceRefresh = false)
        return try {
            executeJsonRequest(buildRequest(firstToken))
        } catch (httpErr: TranzakHttpException) {
            if (httpErr.statusCode == 401) {
                val refreshedToken = requireSupabaseBearerToken(forceRefresh = true)
                executeJsonRequest(buildRequest(refreshedToken))
            } else {
                throw httpErr
            }
        }
    }

    suspend fun createCheckout(
        amount: Double,
        currency: OneCurrency,
        paymentMethod: String,
        customerName: String,
        customerEmail: String,
        reference: String
    ): Result<TranzakPaymentSession> {
        return try {
            val cleanBase = requireBackendBaseUrl()
            val payload = JSONObject().apply {
                put("amount", amount)
                put("currency", currency.code)
                put("payment_method", paymentMethod.lowercase())
                put("customer_name", customerName.ifBlank { "Utilisateur ONE" })
                if (customerEmail.isNotBlank()) put("customer_email", customerEmail)
                put("reference", reference)
            }
            val bodyString = payload.toString()
            val responseJson = executeAuthenticatedJsonRequest { idToken ->
                Request.Builder()
                    .url("$cleanBase/api/tranzak/payments")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $idToken")
                    .addHeader("Content-Type", "application/json")
                    .post(bodyString.toRequestBody(jsonMediaType))
                    .build()
            }
            Result.success(parseSession(responseJson.getJSONObject("data")))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(TranzakHttpErrorMapper.mapNetworkException(e))
        }
    }

    suspend fun verifyPaymentOnServer(
        transactionId: String,
        forceProviderVerify: Boolean = true
    ): Result<TranzakPaymentSession> {
        return try {
            val cleanBase = requireBackendBaseUrl()
            val responseJson = executeAuthenticatedJsonRequest { idToken ->
                val builder = Request.Builder()
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $idToken")
                if (forceProviderVerify) {
                    builder
                        .url("$cleanBase/api/tranzak/payments/${Uri.encode(transactionId)}/verify")
                        .post("{}".toRequestBody(jsonMediaType))
                        .build()
                } else {
                    builder
                        .url("$cleanBase/api/tranzak/payments/${Uri.encode(transactionId)}")
                        .get()
                        .build()
                }
            }
            Result.success(parseSession(responseJson.getJSONObject("data")))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(TranzakHttpErrorMapper.mapNetworkException(e))
        }
    }

    suspend fun listServerPayments(): Result<List<TranzakPaymentSession>> {
        return try {
            val cleanBase = requireBackendBaseUrl()
            val responseJson = executeAuthenticatedJsonRequest { idToken ->
                Request.Builder()
                    .url("$cleanBase/api/tranzak/payments")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $idToken")
                    .get()
                    .build()
            }
            val arr = responseJson.optJSONArray("data")
            val items = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        add(parseSession(arr.getJSONObject(i)))
                    }
                }
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(TranzakHttpErrorMapper.mapNetworkException(e))
        }
    }

    private suspend fun executeJsonRequest(request: Request): JSONObject =
        withContext(Dispatchers.IO) {
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw TranzakHttpException(
                        statusCode = resp.code,
                        message = TranzakHttpErrorMapper.mapHttpError(resp.code, raw)
                    )
                }
                val json = if (raw.isNotBlank()) runCatching { JSONObject(raw) }.getOrNull() else null
                json ?: throw IllegalStateException("Réponse serveur Tranzak invalide.")
            }
        }

    private fun parseSession(obj: JSONObject): TranzakPaymentSession {
        return TranzakPaymentSession(
            transactionId = obj.optString("transactionId", obj.optString("transaction_id")),
            reference = obj.optString("reference"),
            amount = obj.optDouble("amount", 0.0),
            currency = obj.optString("currency", "HTG"),
            paymentMethod = obj.optString("paymentMethod", obj.optString("payment_method", "moncash")),
            status = obj.optString("status", "pending"),
            credited = obj.optBoolean("credited", false),
            paymentUrl = obj.optString("paymentUrl", obj.optString("payment_url")).ifBlank { null },
            clientSecret = obj.optString("clientSecret", obj.optString("client_secret")).ifBlank { null },
            publishableKey = obj.optString("publishableKey", obj.optString("publishable_key")).ifBlank { null },
            testMode = obj.optBoolean("testMode", obj.optBoolean("test_mode", true)),
            simulated = obj.optBoolean("simulated", false),
            failureReason = obj.optString("failureReason", obj.optString("failure_reason")).ifBlank { null }
        )
    }
}
