package com.example.data.network

import android.util.Log
import com.example.data.model.HeatmapBand
import com.example.data.model.HeatmapColumn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "CoinGlassClient"
private const val CG_HEATMAP_URL = "https://open-api-v4.coinglass.com/api/futures/liquidation/aggregated-heatmap/model1"

class CoinGlassClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchAggregatedHeatmap(
        apiKey: String,
        symbol: String,
        range: String = "24h"
    ): Result<List<HeatmapColumn>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("No CoinGlass API key configured"))
        }
        try {
            val baseCoin = symbol.uppercase().removeSuffix("USDT").removeSuffix("USD")
            val request = Request.Builder()
                .url("$CG_HEATMAP_URL?symbol=$baseCoin&range=$range")
                .addHeader("CG-API-KEY", apiKey.trim())
                .addHeader("accept", "application/json")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("CoinGlass HTTP ${response.code}"))
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val code = root.optString("code", "0")
                if (code != "0") {
                    val msg = root.optString("msg", "CoinGlass error code $code")
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val dataObj = root.optJSONObject("data")
                    ?: return@withContext Result.failure(IllegalStateException("Empty CoinGlass payload"))
                val yAxis = dataObj.optJSONArray("y_axis")
                val liqArr = dataObj.optJSONArray("liquidation_leverage_data")
                val candArr = dataObj.optJSONArray("price_candlesticks")
                if (yAxis == null || liqArr == null || candArr == null) {
                    return@withContext Result.success(emptyList())
                }
                val prices = (0 until yAxis.length()).map { yAxis.optDouble(it) }
                val grouped = HashMap<Int, MutableList<HeatmapBand>>()
                var maxVal = 1.0
                for (i in 0 until liqArr.length()) {
                    val pt = liqArr.optJSONArray(i) ?: continue
                    val v = pt.optDouble(2, 0.0)
                    if (v > maxVal) maxVal = v
                }
                for (i in 0 until liqArr.length()) {
                    val pt = liqArr.optJSONArray(i) ?: continue
                    val xIdx = pt.optInt(0, -1)
                    val yIdx = pt.optInt(1, -1)
                    val v = pt.optDouble(2, 0.0)
                    if (xIdx >= 0 && yIdx in prices.indices && v > 0) {
                        val intensity = (v / maxVal).toFloat().coerceIn(0f, 1f)
                        grouped.getOrPut(xIdx) { mutableListOf() }.add(
                            HeatmapBand(prices[yIdx], intensity, v, isBidSide = false)
                        )
                    }
                }
                val cols = grouped.entries.sortedBy { it.key }.mapNotNull { (xIdx, bands) ->
                    if (xIdx >= candArr.length()) return@mapNotNull null
                    val ts = candArr.optJSONArray(xIdx)?.optLong(0) ?: return@mapNotNull null
                    HeatmapColumn(ts, bands)
                }
                Result.success(cols)
            }
        } catch (e: Exception) {
            Log.w(TAG, "CoinGlass fetch failed: ${e.message}")
            Result.failure(e)
        }
    }
}
