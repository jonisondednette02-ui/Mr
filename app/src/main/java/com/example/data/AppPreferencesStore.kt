package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OneAppLanguage(val code: String, val label: String, val nativeLabel: String) {
    FR("fr", "Français", "Français"),
    HT("ht", "Créole haïtien", "Kreyòl Ayisyen"),
    EN("en", "Anglais", "English");

    companion object {
        fun fromCode(code: String?): OneAppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FR
        }
    }
}

data class OneAppPreferences(
    val language: OneAppLanguage = OneAppLanguage.FR,
    val notifyTransactions: Boolean = true,
    val notifySecurityAlerts: Boolean = true,
    val notifyProductUpdates: Boolean = false,
    val hideBalanceByDefault: Boolean = false,
    val hideSensitiveDetailsInLists: Boolean = false
)

object AppPreferencesStore {
    private const val PREFS_NAME = "one_wallet_user_preferences"
    private const val KEY_LANGUAGE = "pref_language"
    private const val KEY_NOTIFY_TX = "pref_notify_transactions"
    private const val KEY_NOTIFY_SEC = "pref_notify_security"
    private const val KEY_NOTIFY_UPDATES = "pref_notify_updates"
    private const val KEY_HIDE_BALANCE = "pref_hide_balance_default"
    private const val KEY_HIDE_SENSITIVE = "pref_hide_sensitive_details"

    private val _preferences = MutableStateFlow(OneAppPreferences())
    val preferences: StateFlow<OneAppPreferences> = _preferences.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context): OneAppPreferences {
        if (initialized) return _preferences.value
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = OneAppPreferences(
            language = OneAppLanguage.fromCode(sp.getString(KEY_LANGUAGE, OneAppLanguage.FR.code)),
            notifyTransactions = sp.getBoolean(KEY_NOTIFY_TX, true),
            notifySecurityAlerts = sp.getBoolean(KEY_NOTIFY_SEC, true),
            notifyProductUpdates = sp.getBoolean(KEY_NOTIFY_UPDATES, false),
            hideBalanceByDefault = sp.getBoolean(KEY_HIDE_BALANCE, false),
            hideSensitiveDetailsInLists = sp.getBoolean(KEY_HIDE_SENSITIVE, false)
        )
        _preferences.value = loaded
        initialized = true
        return loaded
    }

    private fun save(context: Context, updated: OneAppPreferences) {
        _preferences.value = updated
        initialized = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, updated.language.code)
            .putBoolean(KEY_NOTIFY_TX, updated.notifyTransactions)
            .putBoolean(KEY_NOTIFY_SEC, updated.notifySecurityAlerts)
            .putBoolean(KEY_NOTIFY_UPDATES, updated.notifyProductUpdates)
            .putBoolean(KEY_HIDE_BALANCE, updated.hideBalanceByDefault)
            .putBoolean(KEY_HIDE_SENSITIVE, updated.hideSensitiveDetailsInLists)
            .apply()
    }

    fun setLanguage(context: Context, language: OneAppLanguage) {
        save(context, ensureLoaded(context).copy(language = language))
    }

    fun setNotifyTransactions(context: Context, enabled: Boolean) {
        save(context, ensureLoaded(context).copy(notifyTransactions = enabled))
    }

    fun setNotifySecurityAlerts(context: Context, enabled: Boolean) {
        save(context, ensureLoaded(context).copy(notifySecurityAlerts = enabled))
    }

    fun setNotifyProductUpdates(context: Context, enabled: Boolean) {
        save(context, ensureLoaded(context).copy(notifyProductUpdates = enabled))
    }

    fun setHideBalanceByDefault(context: Context, enabled: Boolean) {
        save(context, ensureLoaded(context).copy(hideBalanceByDefault = enabled))
    }

    fun setHideSensitiveDetailsInLists(context: Context, enabled: Boolean) {
        save(context, ensureLoaded(context).copy(hideSensitiveDetailsInLists = enabled))
    }
}
