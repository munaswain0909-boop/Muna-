package com.example.data.model

import androidx.compose.runtime.Immutable

enum class DrawerModule(val title: String, val subtitle: String) {
    DOM("Live Order Book (DOM)", "Binance + Hyperliquid depth ladder"),
    ECONOMIC_CALENDAR("Economic Calendar", "High-impact macro events"),
    NEWS_FEED("Live News Feed", "Real-time market wire"),
    SCRIPT_EDITOR("Pine / JS Script Editor", "Custom indicator overlays"),
    MULTI_CHART("Multi-Chart Split", "1 to 16 pane workspace"),
    BAR_REPLAY("Intraday Bar Replay", "Step through historical bars"),
    PAPER_TRADING("Paper Trading Panel", "$100,000 demo & exchange APIs"),
    AI_COPILOT("AI Chart Co-Pilot", "Auto S/R, OB & trendline scanner"),
    ALERTS("Alerts Manager", "Price & whale wall triggers"),
    COLOR_CUSTOMIZER("Screen & Candle Theme", "Pixel-level RGB & presets"),
    API_SETTINGS("API Settings (CoinGlass)", "Optional CG-API-KEY upgrade")
}

@Immutable
data class EconomicEvent(
    val id: String,
    val timeUtc: String,
    val currency: String,
    val title: String,
    val impact: String, // "HIGH", "MED", "LOW"
    val forecast: String,
    val previous: String
)

@Immutable
data class MarketNewsItem(
    val id: String,
    val source: String,
    val timeAgo: String,
    val headline: String,
    val tag: String,
    val sentiment: String // "BULL", "BEAR", "NEUTRAL"
)

@Immutable
data class CopyTrader(
    val id: String,
    val name: String,
    val handle: String,
    val roi30d: Double,
    val winRate: Double,
    val drawdown: Double,
    val followers: Int
)

@Immutable
data class AiLevelProposal(
    val label: String,
    val toolType: String, // "Horizontal Line", "Rectangle", "Trend Line"
    val price1: Double,
    val price2: Double,
    val colorHex: String
)

@Immutable
data class AiAnalysisResult(
    val bias: String,
    val confidence: Int,
    val summary: String,
    val levels: List<AiLevelProposal>
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Success(val result: AiAnalysisResult) : AiUiState
    data class Error(val message: String) : AiUiState
}
