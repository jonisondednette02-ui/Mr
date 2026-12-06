package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SupabaseUser(
    val id: String,
    val email: String,
    val displayName: String,
    val phoneNumber: String,
    val photoUrl: String,
    val emailVerified: Boolean,
    /**
     * Profile fields entered in the e-mail sign-up form (user_metadata), present
     * only on a fresh server response until they have been applied once.
     * Never persisted in the local session store.
     */
    val pendingSignupMetadata: Map<String, String> = emptyMap()
)

class SupabaseSession internal constructor(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long,
    val user: SupabaseUser
)

class SupabaseApiException(
    val statusCode: Int,
    message: String,
    /** Supabase Auth `error_code`, e.g. invalid_credentials or email_not_confirmed. */
    val errorCode: String = ""
) : IOException(message)

/** user_metadata flag marking sign-up profile fields that still need to be applied. */
const val SIGNUP_PENDING_METADATA_KEY = "one_signup_pending"
private val SIGNUP_METADATA_FIELDS = listOf(
    "first_name", "last_name", "full_name", "phone_number", "referral_code", "preferred_currency"
)

class SupabaseBackend(context: Context) {
    private val appContext = context.applicationContext
    private val baseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    private val apiKey = BuildConfig.SUPABASE_ANON_KEY.trim()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val sessions = EncryptedSupabaseSessionStore(appContext)
    private val sessionMutex = Mutex()
    private val _currentUser = MutableStateFlow(sessions.read()?.user)

    val currentUser: StateFlow<SupabaseUser?> = _currentUser.asStateFlow()

    private fun requireConfiguration() {
        if (baseUrl.isBlank() || !baseUrl.startsWith("https://")) {
            throw IllegalStateException("Configurez SUPABASE_URL dans le fichier .env local.")
        }
        if (apiKey.isBlank() || apiKey.startsWith("YOUR_")) {
            throw IllegalStateException("Configurez SUPABASE_ANON_KEY dans le fichier .env local.")
        }
        if (apiKey.startsWith("sb_secret_") || jwtRole(apiKey) == "service_role") {
            throw IllegalStateException(
                "La clé service_role ne doit jamais être utilisée dans l’application Android."
            )
        }
    }

    private fun jwtRole(key: String): String? {
        val payload = key.split('.').getOrNull(1) ?: return null
        return runCatching {
            JSONObject(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8))
                .optString("role")
        }.getOrNull()
    }

    suspend fun signInWithGoogleIdToken(idToken: String): SupabaseUser = sessionMutex.withLock {
        requireConfiguration()
        if (idToken.isBlank()) throw IllegalArgumentException("Jeton Google manquant.")
        val response = JSONObject(request(
            path = "/auth/v1/token?grant_type=id_token",
            method = "POST",
            body = JSONObject()
                .put("provider", "google")
                .put("id_token", idToken)
        ))
        val session = response.toSession()
        sessions.write(session)
        _currentUser.value = session.user
        session.user
    }

    /**
     * E-mail + password sign-up. Returns true when Supabase opened a session
     * immediately, false when the address must be confirmed first (the project
     * requires e-mail confirmation).
     */
    suspend fun signUpWithEmail(
        email: String,
        password: String,
        metadata: JSONObject
    ): Boolean = sessionMutex.withLock {
        requireConfiguration()
        val response = JSONObject(request(
            path = "/auth/v1/signup",
            method = "POST",
            body = JSONObject()
                .put("email", email)
                .put("password", password)
                .put("data", metadata)
        ))
        if (response.optString("access_token").isBlank()) return@withLock false
        val session = response.toSession()
        sessions.write(session)
        _currentUser.value = session.user
        true
    }

    suspend fun signInWithEmail(email: String, password: String): SupabaseUser = sessionMutex.withLock {
        requireConfiguration()
        val session = JSONObject(request(
            path = "/auth/v1/token?grant_type=password",
            method = "POST",
            body = JSONObject()
                .put("email", email)
                .put("password", password)
        )).toSession()
        sessions.write(session)
        _currentUser.value = session.user
        session.user
    }

    suspend fun resendSignupConfirmation(email: String) {
        requireConfiguration()
        request(
            path = "/auth/v1/resend",
            method = "POST",
            body = JSONObject()
                .put("type", "signup")
                .put("email", email)
        )
    }

    /** Clears the sign-up flag so the form's profile fields are applied only once. */
    suspend fun markSignupProfileApplied() {
        request(
            path = "/auth/v1/user",
            method = "PUT",
            body = JSONObject().put(
                "data",
                JSONObject().put(SIGNUP_PENDING_METADATA_KEY, false)
            ),
            accessToken = accessToken()
        )
    }

    suspend fun accessToken(forceRefresh: Boolean = false): String = sessionMutex.withLock {
        requireConfiguration()
        val session = sessions.read()
            ?: throw IllegalStateException("Aucune session Supabase active.")
        if (!forceRefresh && session.expiresAtEpochSeconds > System.currentTimeMillis() / 1000 + 60) {
            return@withLock session.accessToken
        }
        val refreshed = try {
            JSONObject(request(
                path = "/auth/v1/token?grant_type=refresh_token",
                method = "POST",
                body = JSONObject().put("refresh_token", session.refreshToken)
            )).toSession()
        } catch (error: SupabaseApiException) {
            if (error.statusCode == 400 || error.statusCode == 401 || error.statusCode == 403) {
                sessions.clear()
                _currentUser.value = null
            }
            throw error
        }
        sessions.write(refreshed)
        _currentUser.value = refreshed.user
        refreshed.accessToken
    }

    suspend fun restoreSession(): SupabaseUser? {
        if (sessions.read() == null) return null
        accessToken()
        return _currentUser.value
    }

    suspend fun signOut() = sessionMutex.withLock {
        val session = sessions.read()
        try {
            if (session != null) {
                request(
                    path = "/auth/v1/logout",
                    method = "POST",
                    accessToken = session.accessToken
                )
            }
        } finally {
            try {
                sessions.clear()
            } finally {
                _currentUser.value = null
            }
        }
    }

    suspend fun clearLocalSession() = sessionMutex.withLock {
        try {
            sessions.clear()
        } finally {
            _currentUser.value = null
        }
    }

    suspend fun select(
        table: String,
        query: String,
        accessToken: String? = null
    ): JSONArray {
        val response = request(
            path = "/rest/v1/${table}?${query}",
            method = "GET",
            accessToken = accessToken ?: this.accessToken()
        )
        return JSONArray(response)
    }

    fun observe(
        table: String,
        query: String,
        intervalMillis: Long = 15_000L
    ): Flow<JSONArray> = flow {
        require(intervalMillis >= 1_000L) { "L’intervalle de synchronisation est trop court." }
        while (currentCoroutineContext().isActive) {
            emit(select(table, query))
            delay(intervalMillis)
        }
    }

    fun query(vararg parameters: Pair<String, String>): String =
        parameters.joinToString("&") { (key, value) ->
            "${key.urlEncoded()}=${value.urlEncoded()}"
        }

    suspend fun rpc(
        function: String,
        arguments: JSONObject,
        accessToken: String? = null
    ): JSONObject {
        return JSONObject(request(
            path = "/rest/v1/rpc/$function",
            method = "POST",
            body = arguments,
            accessToken = accessToken ?: this.accessToken()
        ))
    }

    suspend fun rpcBoolean(
        function: String,
        arguments: JSONObject = JSONObject(),
        accessToken: String? = null
    ): Boolean {
        val response = request(
            path = "/rest/v1/rpc/$function",
            method = "POST",
            body = arguments,
            accessToken = accessToken ?: this.accessToken()
        ).trim()
        return when (response) {
            "true" -> true
            "false" -> false
            else -> throw IOException("RPC $function returned a non-boolean response.")
        }
    }

    suspend fun invokeFunction(
        function: String,
        body: JSONObject = JSONObject()
    ): JSONObject {
        require(function.matches(Regex("^[a-z0-9-]+$"))) { "Nom de fonction Supabase invalide." }
        return JSONObject(request(
            path = "/functions/v1/$function",
            method = "POST",
            body = body,
            accessToken = accessToken()
        ))
    }

    private suspend fun request(
        path: String,
        method: String,
        body: JSONObject? = null,
        accessToken: String? = null
    ): String = withContext(Dispatchers.IO) {
        requireConfiguration()
        val builder = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", apiKey)
            .header("Accept", "application/json")
        if (accessToken != null) builder.header("Authorization", "Bearer $accessToken")
        if (body != null) builder.header("Content-Type", "application/json")
        val requestBody = body?.toString()?.toRequestBody(JSON_MEDIA_TYPE)
        builder.method(method, requestBody)
        httpClient.newCall(builder.build()).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val json = runCatching { JSONObject(rawBody) }.getOrNull()
                val message = json?.let {
                    it.optString("message")
                        .ifBlank { it.optString("msg") }
                        .ifBlank { it.optString("error_description") }
                        .ifBlank { it.optString("error") }
                        .ifBlank { rawBody }
                } ?: rawBody
                throw SupabaseApiException(
                    statusCode = response.code,
                    message = message.ifBlank { "Erreur Supabase." },
                    errorCode = json?.optString("error_code").orEmpty()
                )
            }
            rawBody
        }
    }

    private fun JSONObject.toSession(): SupabaseSession {
        val accessToken = optString("access_token")
        val refreshToken = optString("refresh_token")
        val expiresAt = optLong("expires_at", 0L).takeIf { it > 0L }
            ?: (System.currentTimeMillis() / 1000 + optLong("expires_in", 3600L))
        val authUser = optJSONObject("user")
            ?: throw IllegalStateException("Supabase n’a pas retourné l’utilisateur connecté.")
        val metadata = authUser.optJSONObject("user_metadata") ?: JSONObject()
        val email = authUser.optString("email")
        if (accessToken.isBlank() || refreshToken.isBlank() || authUser.optString("id").isBlank()) {
            throw IllegalStateException("Réponse de session Supabase incomplète.")
        }
        return SupabaseSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochSeconds = expiresAt,
            user = SupabaseUser(
                id = authUser.getString("id"),
                email = email,
                displayName = metadata.optString("full_name")
                    .ifBlank { metadata.optString("name") },
                phoneNumber = authUser.optString("phone"),
                photoUrl = metadata.optString("avatar_url")
                    .ifBlank { metadata.optString("picture") },
                emailVerified = !authUser.isNull("email_confirmed_at"),
                pendingSignupMetadata = if (metadata.optBoolean(SIGNUP_PENDING_METADATA_KEY, false)) {
                    SIGNUP_METADATA_FIELDS.associateWith { metadata.optString(it).trim() }
                        .filterValues { it.isNotEmpty() }
                } else {
                    emptyMap()
                }
            )
        )
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        @Volatile
        private var instance: SupabaseBackend? = null

        fun get(context: Context): SupabaseBackend =
            instance ?: synchronized(this) {
                instance ?: SupabaseBackend(context.applicationContext).also { instance = it }
            }

        fun currentOrNull(): SupabaseBackend? = instance
    }

    private fun String.urlEncoded(): String = URLEncoder.encode(this, Charsets.UTF_8.name())
}

private class EncryptedSupabaseSessionStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun read(): SupabaseSession? {
        val encrypted = preferences.getString(SESSION_KEY, null) ?: return null
        val iv = preferences.getString(IV_KEY, null)
        if (iv == null) {
            clear()
            return null
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
            )
            val clear = cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP))
            JSONObject(String(clear, Charsets.UTF_8)).toSession()
        } catch (error: GeneralSecurityException) {
            Log.w("SupabaseSession", "Discarding unreadable encrypted session.", error)
            clear()
            null
        } catch (error: IllegalArgumentException) {
            Log.w("SupabaseSession", "Discarding malformed encrypted session.", error)
            clear()
            null
        } catch (error: JSONException) {
            Log.w("SupabaseSession", "Discarding malformed saved session.", error)
            clear()
            null
        } catch (error: IllegalStateException) {
            Log.w("SupabaseSession", "Discarding incomplete saved session.", error)
            clear()
            null
        }
    }

    fun write(session: SupabaseSession) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val clear = JSONObject()
            .put("access_token", session.accessToken)
            .put("refresh_token", session.refreshToken)
            .put("expires_at", session.expiresAtEpochSeconds)
            .put(
                "user",
                JSONObject()
                    .put("id", session.user.id)
                    .put("email", session.user.email)
                    .put("display_name", session.user.displayName)
                    .put("phone_number", session.user.phoneNumber)
                    .put("photo_url", session.user.photoUrl)
                    .put("email_verified", session.user.emailVerified)
            )
            .toString()
            .toByteArray(Charsets.UTF_8)
        val persisted = preferences.edit()
            .putString(SESSION_KEY, Base64.encodeToString(cipher.doFinal(clear), Base64.NO_WRAP))
            .putString(IV_KEY, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()
        if (!persisted) throw IllegalStateException("Impossible de sauvegarder la session Supabase.")
    }

    fun clear() {
        val cleared = preferences.edit().remove(SESSION_KEY).remove(IV_KEY).commit()
        if (!cleared) throw IllegalStateException("Impossible d’effacer la session Supabase locale.")
    }

    private fun JSONObject.toSession(): SupabaseSession {
        val user = optJSONObject("user") ?: throw IllegalStateException("Session Supabase invalide.")
        return SupabaseSession(
            accessToken = getString("access_token"),
            refreshToken = getString("refresh_token"),
            expiresAtEpochSeconds = getLong("expires_at"),
            user = SupabaseUser(
                id = user.getString("id"),
                email = user.optString("email"),
                displayName = user.optString("display_name"),
                phoneNumber = user.optString("phone_number"),
                photoUrl = user.optString("photo_url"),
                emailVerified = user.optBoolean("email_verified")
            )
        )
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val PREFERENCES = "supabase_auth_session"
        private const val SESSION_KEY = "session"
        private const val IV_KEY = "session_iv"
        private const val KEY_ALIAS = "one_wallet_supabase_session"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
