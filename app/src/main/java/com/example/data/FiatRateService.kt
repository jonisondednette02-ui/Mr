package com.example.data

import android.util.Log
import com.example.model.OneCurrency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

sealed class FxRatesState {
    object Loading : FxRatesState()
    data class Available(
        val usdToHtg: Double,
        val usdtToUsd: Double,
        val source: String,
        val updatedAt: Long = System.currentTimeMillis()
    ) : FxRatesState() {
        fun getRate(from: OneCurrency, to: OneCurrency): Double? {
            if (from == to) return 1.0
            val fromInUsd = when (from) {
                OneCurrency.USD -> 1.0
                OneCurrency.USDT -> usdtToUsd
                OneCurrency.HTG -> if (usdToHtg > 0.0) 1.0 / usdToHtg else return null
            }
            val usdToTarget = when (to) {
                OneCurrency.USD -> 1.0
                OneCurrency.USDT -> if (usdtToUsd > 0.0) 1.0 / usdtToUsd else return null
                OneCurrency.HTG -> usdToHtg
            }
            return fromInUsd * usdToTarget
        }
    }

    data class Unavailable(val reason: String) : FxRatesState()
}

class FiatRateService {
    private val _fxState = MutableStateFlow<FxRatesState>(FxRatesState.Loading)
    val fxState: StateFlow<FxRatesState> = _fxState.asStateFlow()

    suspend fun fetchLiveRates(): Result<FxRatesState.Available> = withContext(Dispatchers.IO) {
        if (_fxState.value !is FxRatesState.Available) {
            _fxState.value = FxRatesState.Loading
        }
        try {
            val htgRate = fetchUsdToHtgWithFallback()
            val usdtRate = fetchUsdtToUsdWithFallback()

            if (htgRate <= 0.0 || usdtRate <= 0.0) {
                val msg = "Taux de change réels indisponibles pour le moment. Aucun taux fictif affiché."
                _fxState.value = FxRatesState.Unavailable(msg)
                return@withContext Result.failure(Exception(msg))
            }

            val available = FxRatesState.Available(
                usdToHtg = htgRate,
                usdtToUsd = usdtRate,
                source = "FX Live (USD/HTG & USDT/USD)"
            )
            _fxState.value = available
            Result.success(available)
        } catch (e: Exception) {
            Log.e("FiatRateService", "Erreur récupération taux réels", e)
            val msg = "Service de taux de change en direct temporairement indisponible (${e.localizedMessage ?: "Réseau"})."
            if (_fxState.value !is FxRatesState.Available) {
                _fxState.value = FxRatesState.Unavailable(msg)
            }
            Result.failure(e)
        }
    }

    private fun readJsonFromUrl(urlStr: String, timeoutMs: Int = 8000): JSONObject {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
        }
        val code = conn.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            throw Exception("HTTP $code")
        }
        val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        return JSONObject(body)
    }

    private fun fetchUsdToHtgWithFallback(): Double {
        runCatching {
            val json = readJsonFromUrl("https://open.er-api.com/v6/latest/USD")
            val rates = json.optJSONObject("rates")
            val htg = rates?.optDouble("HTG", 0.0) ?: 0.0
            if (htg > 0.0) return htg
        }
        val fallbackJson = readJsonFromUrl(
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"
        )
        val usdRates = fallbackJson.optJSONObject("usd") ?: throw Exception("Réponse FX HTG invalide")
        val htg = usdRates.optDouble("htg", 0.0)
        if (htg <= 0.0) throw Exception("Devise HTG absente du flux FX")
        return htg
    }

    private fun fetchUsdtToUsdWithFallback(): Double {
        runCatching {
            val json = readJsonFromUrl(
                "https://api.coingecko.com/api/v3/simple/price?ids=tether&vs_currencies=usd",
                timeoutMs = 7000
            )
            val usdt = json.optJSONObject("tether")?.optDouble("usd", 0.0) ?: 0.0
            if (usdt > 0.0) return usdt
        }
        runCatching {
            val coinbase = readJsonFromUrl(
                "https://api.coinbase.com/v2/prices/USDT-USD/spot",
                timeoutMs = 7000
            )
            val amountStr = coinbase.optJSONObject("data")?.optString("amount")
            val parsed = amountStr?.toDoubleOrNull() ?: 0.0
            if (parsed > 0.0) return parsed
        }
        val kraken = readJsonFromUrl(
            "https://api.kraken.com/0/public/Ticker?pair=USDTZUSD",
            timeoutMs = 7000
        )
        val result = kraken.optJSONObject("result")
        val pairObj = result?.optJSONObject("USDTZUSD") ?: result?.keys()?.asSequence()?.firstOrNull()?.let { result.optJSONObject(it) }
        val lastPrice = pairObj?.optJSONArray("c")?.optString(0)?.toDoubleOrNull() ?: 0.0
        if (lastPrice <= 0.0) throw Exception("Cours USDT/USD indisponible")
        return lastPrice
    }
}

