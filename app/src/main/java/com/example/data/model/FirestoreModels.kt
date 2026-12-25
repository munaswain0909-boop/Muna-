package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Trader",
    val handle: String = "apex_trader",
    val bio: String = "Institutional Orderflow & SMC",
    val themePreset: String = "OLED_BLACK",
    val virtualBalance: Double = 100000.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChartDrawingEntity(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val toolType: String = "",
    val category: String = "",
    val label: String = "",
    val colorHex: String = "#00E5FF",
    val p1Time: Long = 0L,
    val p1Price: Double = 0.0,
    val p2Time: Long = 0L,
    val p2Price: Double = 0.0,
    val showMidline: Boolean = false,
    val locked: Boolean = false,
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaperTradeEntity(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val side: String = "LONG",
    val status: String = "OPEN",
    val entryPrice: Double = 0.0,
    val exitPrice: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val quantity: Double = 0.0,
    val leverage: Double = 1.0,
    val realizedPnl: Double = 0.0,
    val dayKey: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PriceAlertEntity(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val condition: String = "ABOVE",
    val targetPrice: Double = 0.0,
    val note: String = "",
    val active: Boolean = true,
    val triggered: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistItemEntity(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val displayName: String = "",
    val category: String = "CRYPTO",
    val formula: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TradeIdeaEntity(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val visibility: String = "public",
    val symbol: String = "",
    val timeframe: String = "1H",
    val bias: String = "BULLISH",
    val entryPrice: Double = 0.0,
    val targetPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val thesis: String = "",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
