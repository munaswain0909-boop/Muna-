package com.example.data.network

import android.util.Log
import com.example.data.model.AggTradeTick
import com.example.data.model.Candle
import com.example.data.model.LiquidationEvent
import com.example.data.model.LongShortRatioPoint
import com.example.data.model.OpenInterestPoint
import com.example.data.model.OrderBookLevel
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.WhaleWall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val TAG = "BinanceFuturesClient"
private const val FAPI_BASE = "https://fapi.binance.com"
private const val FSTREAM_WS = "wss://fstream.binance.com/ws"

data class Ticker24h(
    val symbol: String,
    val lastPrice: Double,
    val priceChangePercent: Double,
    val highPrice: Double,
    val lowPrice: Double,
    val quoteVolume: Double
)

data class MarkPriceUpdate(
    val symbol: String,
    val markPrice: Double,
    val fundingRate: Double,
    val nextFundingTimeMs: Long
)

data class DepthDeltaEvent(
    val bids: List<OrderBookLevel>,
    val asks: List<OrderBookLevel>,
    val eventTimeMs: Long
)

class BinanceFuturesClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchKlines(
        symbol: String,
        interval: String,
        limit: Int = 1000
    ): Result<List<Candle>> = withContext(Dispatchers.IO) {
        try {
            val url = "$FAPI_BASE/fapi/v1/klines?symbol=${symbol.uppercase()}&interval=$interval&limit=${limit.coerceIn(10, 1000)}"
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Binance HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val arr = JSONArray(body)
                val list = ArrayList<Candle>(arr.length())
                for (i in 0 until arr.length()) {
                    val row = arr.getJSONArray(i)
                    list.add(
                        Candle(
                            openTimeMs = row.getLong(0),
                            open = row.getString(1).toDoubleOrNull() ?: 0.0,
                            high = row.getString(2).toDoubleOrNull() ?: 0.0,
                            low = row.getString(3).toDoubleOrNull() ?: 0.0,
                            close = row.getString(4).toDoubleOrNull() ?: 0.0,
                            volume = row.getString(5).toDoubleOrNull() ?: 0.0,
                            takerBuyVolume = row.optString(9, "0").toDoubleOrNull() ?: 0.0,
                            isClosed = i < arr.length() - 1
                        )
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchKlines failed for $symbol: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun fetchTickers24h(): Result<Map<String, Ticker24h>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url("$FAPI_BASE/fapi/v1/ticker/24hr").build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Ticker HTTP ${response.code}"))
                }
                val arr = JSONArray(response.body?.string().orEmpty())
                val map = HashMap<String, Ticker24h>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sym = obj.optString("symbol")
                    if (sym.isNotEmpty()) {
                        map[sym] = Ticker24h(
                            symbol = sym,
                            lastPrice = obj.optString("lastPrice").toDoubleOrNull() ?: 0.0,
                            priceChangePercent = obj.optString("priceChangePercent").toDoubleOrNull() ?: 0.0,
                            highPrice = obj.optString("highPrice").toDoubleOrNull() ?: 0.0,
                            lowPrice = obj.optString("lowPrice").toDoubleOrNull() ?: 0.0,
                            quoteVolume = obj.optString("quoteVolume").toDoubleOrNull() ?: 0.0
                        )
                    }
                }
                Result.success(map)
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchTickers24h failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun fetchOrderBookSnapshot(
        symbol: String,
        limit: Int = 1000
    ): Result<OrderBookSnapshot> = withContext(Dispatchers.IO) {
        try {
            val url = "$FAPI_BASE/fapi/v1/depth?symbol=${symbol.uppercase()}&limit=$limit"
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Depth HTTP ${response.code}"))
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val bids = parseBookSide(json.optJSONArray("bids"))
                val asks = parseBookSide(json.optJSONArray("asks"))
                Result.success(
                    OrderBookSnapshot(
                        timestampMs = System.currentTimeMillis(),
                        bids = bids,
                        asks = asks,
                        source = "Binance Futures"
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchOrderBookSnapshot failed for $symbol: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun fetchCurrentOpenInterest(symbol: String): Result<Double> = withContext(Dispatchers.IO) {
        try {
            val url = "$FAPI_BASE/fapi/v1/openInterest?symbol=${symbol.uppercase()}"
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("OI HTTP ${response.code}"))
                }
                val json = JSONObject(response.body?.string().orEmpty())
                Result.success(json.optString("openInterest").toDoubleOrNull() ?: 0.0)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchOpenInterestHist(
        symbol: String,
        period: String = "5m",
        limit: Int = 120
    ): Result<List<OpenInterestPoint>> = withContext(Dispatchers.IO) {
        try {
            val url = "$FAPI_BASE/futures/data/openInterestHist?symbol=${symbol.uppercase()}&period=$period&limit=$limit"
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("OI Hist HTTP ${response.code}"))
                }
                val arr = JSONArray(response.body?.string().orEmpty())
                val out = ArrayList<OpenInterestPoint>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    out.add(
                        OpenInterestPoint(
                            timestampMs = obj.optLong("timestamp"),
                            openInterest = obj.optString("sumOpenInterest").toDoubleOrNull() ?: 0.0,
                            openInterestValueUsd = obj.optString("sumOpenInterestValue").toDoubleOrNull() ?: 0.0
                        )
                    )
                }
                Result.success(out)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchTopLongShortRatio(
        symbol: String,
        period: String = "5m",
        limit: Int = 120
    ): Result<List<LongShortRatioPoint>> = withContext(Dispatchers.IO) {
        try {
            val url = "$FAPI_BASE/futures/data/topLongShortAccountRatio?symbol=${symbol.uppercase()}&period=$period&limit=$limit"
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("LS Ratio HTTP ${response.code}"))
                }
                val arr = JSONArray(response.body?.string().orEmpty())
                val out = ArrayList<LongShortRatioPoint>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    out.add(
                        LongShortRatioPoint(
                            timestampMs = obj.optLong("timestamp"),
                            ratio = obj.optString("longShortRatio").toDoubleOrNull() ?: 1.0,
                            longAccount = obj.optString("longAccount").toDoubleOrNull() ?: 0.5,
                            shortAccount = obj.optString("shortAccount").toDoubleOrNull() ?: 0.5
                        )
                    )
                }
                Result.success(out)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeKlineStream(symbol: String, interval: String): Flow<Candle> = callbackFlow {
        val stream = "${symbol.lowercase()}@kline_$interval"
        val request = Request.Builder().url("$FSTREAM_WS/$stream").build()
        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val k = root.optJSONObject("k") ?: return
                    val candle = Candle(
                        openTimeMs = k.optLong("t"),
                        open = k.optString("o").toDoubleOrNull() ?: return,
                        high = k.optString("h").toDoubleOrNull() ?: return,
                        low = k.optString("l").toDoubleOrNull() ?: return,
                        close = k.optString("c").toDoubleOrNull() ?: return,
                        volume = k.optString("v").toDoubleOrNull() ?: 0.0,
                        takerBuyVolume = k.optString("V").toDoubleOrNull() ?: 0.0,
                        isClosed = k.optBoolean("x", false)
                    )
                    trySend(candle)
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "kline WS error ($stream): ${t.message}")
            }
        })
        awaitClose { ws.close(1000, "closed") }
    }

    fun observeAggTradeStream(symbol: String): Flow<AggTradeTick> = callbackFlow {
        val stream = "${symbol.lowercase()}@aggTrade"
        val request = Request.Builder().url("$FSTREAM_WS/$stream").build()
        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val price = root.optString("p").toDoubleOrNull() ?: return
                    val qty = root.optString("q").toDoubleOrNull() ?: return
                    val ts = root.optLong("T", System.currentTimeMillis())
                    val isSellerMaker = root.optBoolean("m", false)
                    trySend(AggTradeTick(price, qty, ts, isMarketSell = isSellerMaker))
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "aggTrade WS error ($stream): ${t.message}")
            }
        })
        awaitClose { ws.close(1000, "closed") }
    }

    fun observeDepth100msStream(symbol: String): Flow<DepthDeltaEvent> = callbackFlow {
        val stream = "${symbol.lowercase()}@depth@100ms"
        val request = Request.Builder().url("$FSTREAM_WS/$stream").build()
        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val bids = parseBookSide(root.optJSONArray("b"))
                    val asks = parseBookSide(root.optJSONArray("a"))
                    val ts = root.optLong("E", System.currentTimeMillis())
                    trySend(DepthDeltaEvent(bids, asks, ts))
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "depth WS error ($stream): ${t.message}")
            }
        })
        awaitClose { ws.close(1000, "closed") }
    }

    fun observeMarkPriceStream(symbol: String): Flow<MarkPriceUpdate> = callbackFlow {
        val stream = "${symbol.lowercase()}@markPrice@1s"
        val request = Request.Builder().url("$FSTREAM_WS/$stream").build()
        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val sym = root.optString("s")
                    val mp = root.optString("p").toDoubleOrNull() ?: return
                    val fr = root.optString("r").toDoubleOrNull() ?: 0.0
                    val next = root.optLong("T", 0L)
                    trySend(MarkPriceUpdate(sym, mp, fr, next))
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "markPrice WS error ($stream): ${t.message}")
            }
        })
        awaitClose { ws.close(1000, "closed") }
    }

    fun observeForceLiquidations(): Flow<LiquidationEvent> = callbackFlow {
        val request = Request.Builder().url("$FSTREAM_WS/!forceOrder@arr").build()
        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val o = root.optJSONObject("o") ?: return
                    val sym = o.optString("s")
                    val side = o.optString("S")
                    val price = o.optString("p").toDoubleOrNull() ?: return
                    val qty = o.optString("q").toDoubleOrNull() ?: return
                    val ts = o.optLong("T", System.currentTimeMillis())
                    trySend(
                        LiquidationEvent(
                            id = "${sym}_${ts}_${abs(price.hashCode())}",
                            symbol = sym,
                            side = side,
                            price = price,
                            quantity = qty,
                            notionalUsd = price * qty,
                            timestampMs = ts
                        )
                    )
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "forceOrder WS error: ${t.message}")
            }
        })
        awaitClose { ws.close(1000, "closed") }
    }

    fun detectWhaleWalls(
        snapshot: OrderBookSnapshot,
        thresholdUsd: Double = 1_000_000.0
    ): List<WhaleWall> {
        val walls = mutableListOf<WhaleWall>()
        val now = snapshot.timestampMs
        snapshot.bids.filter { it.notionalUsd >= thresholdUsd }
            .sortedByDescending { it.notionalUsd }
            .take(5)
            .forEach { walls.add(WhaleWall(it.price, it.size, it.notionalUsd, true, snapshot.source, now)) }
        snapshot.asks.filter { it.notionalUsd >= thresholdUsd }
            .sortedByDescending { it.notionalUsd }
            .take(5)
            .forEach { walls.add(WhaleWall(it.price, it.size, it.notionalUsd, false, snapshot.source, now)) }
        return walls
    }

    private fun parseBookSide(arr: JSONArray?): List<OrderBookLevel> {
        if (arr == null) return emptyList()
        val list = ArrayList<OrderBookLevel>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.optJSONArray(i) ?: continue
            val p = row.optString(0).toDoubleOrNull() ?: continue
            val s = row.optString(1).toDoubleOrNull() ?: continue
            list.add(OrderBookLevel(p, s))
        }
        return list
    }
}
