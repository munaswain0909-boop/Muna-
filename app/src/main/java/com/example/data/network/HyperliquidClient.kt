package com.example.data.network

import android.util.Log
import com.example.data.model.OrderBookLevel
import com.example.data.model.OrderBookSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "HyperliquidClient"
private const val HYPERLIQUID_WS = "wss://api.hyperliquid.xyz/ws"

class HyperliquidClient(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    fun observeL2Book(coin: String): Flow<OrderBookSnapshot> = callbackFlow {
        val request = Request.Builder().url(HYPERLIQUID_WS).build()
        val ws = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val subscribe = JSONObject().apply {
                    put("method", "subscribe")
                    put("subscription", JSONObject().apply {
                        put("type", "l2Book")
                        put("coin", coin)
                    })
                }
                webSocket.send(subscribe.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    if (root.optString("channel") != "l2Book") return
                    val data = root.optJSONObject("data") ?: return
                    val levels = data.optJSONArray("levels") ?: return
                    if (levels.length() < 2) return
                    val bidsArr = levels.optJSONArray(0)
                    val asksArr = levels.optJSONArray(1)
                    val bids = parseSide(bidsArr)
                    val asks = parseSide(asksArr)
                    trySend(
                        OrderBookSnapshot(
                            timestampMs = data.optLong("time", System.currentTimeMillis()),
                            bids = bids,
                            asks = asks,
                            source = "Hyperliquid L1"
                        )
                    )
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Hyperliquid WS error ($coin): ${t.message}")
            }
        })
        awaitClose { ws.close(1000, "closed") }
    }

    private fun parseSide(arr: org.json.JSONArray?): List<OrderBookLevel> {
        if (arr == null) return emptyList()
        val out = ArrayList<OrderBookLevel>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val px = obj.optString("px").toDoubleOrNull() ?: continue
            val sz = obj.optString("sz").toDoubleOrNull() ?: continue
            out.add(OrderBookLevel(px, sz))
        }
        return out
    }
}
