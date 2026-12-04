package com.example.data

import android.util.Log
import com.example.model.TradingPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

sealed class MarketApiState {
    object Loading : MarketApiState()
    data class Success(val pairs: List<TradingPair>, val lastUpdated: Long = System.currentTimeMillis()) : MarketApiState()
    data class Error(val message: String) : MarketApiState()
}

class CryptoMarketService {

    private val _marketState = MutableStateFlow<MarketApiState>(MarketApiState.Loading)
    val marketState: StateFlow<MarketApiState> = _marketState.asStateFlow()

    private val coinGeckoUrl =
        "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&ids=bitcoin,ethereum,solana,binancecoin,dogecoin,ripple,cardano,avalanche-2&order=market_cap_desc&sparkline=true&price_change_percentage=24h"

    suspend fun fetchRealMarketData(): Result<List<TradingPair>> = withContext(Dispatchers.IO) {
        try {
            val url = URL(coinGeckoUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "UPAY-Android-App/1.0")
            }

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val jsonString = reader.use { it.readText() }
                val jsonArray = JSONArray(jsonString)

                val pairs = mutableListOf<TradingPair>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val symbol = obj.getString("symbol").uppercase()
                    val currentPrice = obj.getDouble("current_price")
                    val change24h = if (obj.has("price_change_percentage_24h") && !obj.isNull("price_change_percentage_24h")) {
                        obj.getDouble("price_change_percentage_24h")
                    } else {
                        0.0
                    }
                    val high24h = if (obj.has("high_24h") && !obj.isNull("high_24h")) obj.getDouble("high_24h") else currentPrice * 1.02
                    val low24h = if (obj.has("low_24h") && !obj.isNull("low_24h")) obj.getDouble("low_24h") else currentPrice * 0.98
                    val volume = if (obj.has("total_volume") && !obj.isNull("total_volume")) {
                        val vol = obj.getDouble("total_volume")
                        when {
                            vol >= 1_000_000_000 -> "%.2fB".format(vol / 1_000_000_000)
                            vol >= 1_000_000 -> "%.2fM".format(vol / 1_000_000)
                            else -> "%.0f".format(vol)
                        }
                    } else "0"

                    // Real 7-day sparkline points
                    val sparklineList = mutableListOf<Double>()
                    if (obj.has("sparkline_in_7d")) {
                        val sparkObj = obj.getJSONObject("sparkline_in_7d")
                        if (sparkObj.has("price")) {
                            val pricesArr = sparkObj.getJSONArray("price")
                            val step = (pricesArr.length() / 12).coerceAtLeast(1)
                            for (j in 0 until pricesArr.length() step step) {
                                sparklineList.add(pricesArr.getDouble(j))
                            }
                        }
                    }
                    if (sparklineList.isEmpty()) {
                        sparklineList.add(low24h)
                        sparklineList.add(currentPrice)
                    }

                    pairs.add(
                        TradingPair(
                            symbol = "$symbol/USDT",
                            baseAsset = symbol,
                            quoteAsset = "USDT",
                            price = currentPrice,
                            change24h = change24h,
                            high24h = high24h,
                            low24h = low24h,
                            volume24hUsd = volume,
                            sparkline = sparklineList
                        )
                    )
                }

                _marketState.value = MarketApiState.Success(pairs)
                Result.success(pairs)
            } else {
                val errorMsg = "Erreur réseau ($responseCode) lors du chargement des cours réels"
                _marketState.value = MarketApiState.Error(errorMsg)
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.e("CryptoMarketService", "Erreur API marché réelle", e)
            val errorMsg = "Impossible de joindre l'API de marché (${e.localizedMessage ?: "Erreur réseau"}). Aucune donnée fictive n'est affichée."
            _marketState.value = MarketApiState.Error(errorMsg)
            Result.failure(e)
        }
    }
}
