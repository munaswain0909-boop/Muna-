package com.example.data.repository

import android.util.Log
import com.example.data.model.AiAnalysisResult
import com.example.data.model.AiLevelProposal
import com.example.data.model.Candle
import com.example.data.model.WhaleWall
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiCopilotRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiCopilotRepository {
    private val schema = Schema.obj(
        properties = mapOf(
            "bias" to Schema.enumeration(listOf("BULLISH", "BEARISH", "NEUTRAL"), description = "Market structure bias"),
            "confidence" to Schema.integer(description = "Confidence percentage 0-100"),
            "summary" to Schema.string(description = "Concise institutional orderflow and SMC analysis (2-3 sentences)"),
            "levels" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Short chart label e.g. Key OB Support"),
                        "toolType" to Schema.enumeration(listOf("Horizontal Line", "Rectangle", "Trend Line")),
                        "price1" to Schema.double(description = "Primary price level"),
                        "price2" to Schema.double(description = "Secondary price level (same as price1 for Horizontal Line)"),
                        "colorHex" to Schema.string(description = "Hex color such as #00C896, #FF4976, #FFB300, or #00E5FF")
                    )
                ),
                description = "3 to 5 key support/resistance, order block, or liquidity target levels to draw on the chart"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeChart(
        symbol: String,
        timeframe: String,
        candles: List<Candle>,
        whaleWalls: List<WhaleWall>,
        fundingRate: Double,
        openInterest: Double
    ): Result<AiAnalysisResult> {
        return try {
            val recent = candles.takeLast(30)
            val high = recent.maxOfOrNull { it.high } ?: 0.0
            val low = recent.minOfOrNull { it.low } ?: 0.0
            val close = recent.lastOrNull()?.close ?: 0.0
            val candleSummary = recent.takeLast(12).joinToString(" | ") {
                "O=${"%.2f".format(it.open)} H=${"%.2f".format(it.high)} L=${"%.2f".format(it.low)} C=${"%.2f".format(it.close)} V=${"%.0f".format(it.volume)}"
            }
            val wallSummary = whaleWalls.take(6).joinToString(", ") {
                "${if (it.isBid) "BID" else "ASK"}@${"%.2f".format(it.price)}($${"%.1f".format(it.notionalUsd / 1_000_000.0)}M)"
            }.ifEmpty { "None above $1M" }

            val prompt = """
                You are an institutional orderflow & ICT/SMC quantitative chart analyst.
                Analyze $symbol on the $timeframe timeframe.
                Last Price: $close | 30-bar Range: Low=$low to High=$high
                Funding Rate: ${"%.5f".format(fundingRate)} | Open Interest: ${"%.0f".format(openInterest)}
                Whale Limit Walls: $wallSummary
                Recent Candles (oldest to newest): $candleSummary

                Return concise bias, confidence, 2-3 sentence summary, and 3-5 exact price levels
                (Support/Resistance Horizontal Lines, Order Block Rectangles, or liquidity targets)
                within the relevant neighborhood of $close.
            """.trimIndent()

            val rawJson = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI Co-Pilot returned an empty response."))
            }

            val obj = JSONObject(rawJson)
            val levelsArr = obj.optJSONArray("levels")
            val levels = mutableListOf<AiLevelProposal>()
            if (levelsArr != null) {
                for (i in 0 until levelsArr.length()) {
                    val lv = levelsArr.optJSONObject(i) ?: continue
                    val p1 = lv.optDouble("price1", close)
                    val p2 = lv.optDouble("price2", p1)
                    levels.add(
                        AiLevelProposal(
                            label = lv.optString("label", "AI Level ${i + 1}"),
                            toolType = lv.optString("toolType", "Horizontal Line"),
                            price1 = p1,
                            price2 = p2,
                            colorHex = lv.optString("colorHex", "#00E5FF")
                        )
                    )
                }
            }

            Result.success(
                AiAnalysisResult(
                    bias = obj.optString("bias", "NEUTRAL"),
                    confidence = obj.optInt("confidence", 70).coerceIn(0, 100),
                    summary = obj.optString("summary", "Analysis ready."),
                    levels = levels
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chart analysis timed out", e)
            Result.failure(Exception("AI analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI chart analysis failed", e)
            Result.failure(e)
        }
    }
}
