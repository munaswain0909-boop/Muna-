package com.example.data.model

import androidx.compose.runtime.Immutable

enum class IndicatorType(val label: String, val isOverlay: Boolean, val defaultColorHex: String) {
    VPVR("VPVR (Volume Profile)", true, "#00E5FF"),
    SVP("SVP (Session VP)", true, "#FFB300"),
    SMA_20("SMA 20", true, "#FFB300"),
    EMA_9("EMA 9", true, "#00E5FF"),
    EMA_20("EMA 20", true, "#2962FF"),
    EMA_50("EMA 50", true, "#9D4EDD"),
    EMA_100("EMA 100", true, "#FF7B00"),
    EMA_200("EMA 200", true, "#FF4976"),
    WMA_21("WMA 21", true, "#2EC4B6"),
    VWAP("VWAP", true, "#FFD60A"),
    BOLLINGER("Bollinger Bands (20,2)", true, "#64B5F6"),
    KELTNER("Keltner Channels", true, "#4DD0E1"),
    ICHIMOKU("Ichimoku Cloud", true, "#00C896"),
    SUPERTREND("Supertrend", true, "#00E676"),
    PSAR("Parabolic SAR", true, "#FFAB40"),
    AUTO_PATTERN("Auto Pattern Recognition", true, "#CE93D8"),
    CUSTOM_SCRIPT("Custom Pine/JS Script", true, "#00E5FF"),
    // Oscillators / Sub-panes
    RSI("RSI (14)", false, "#9D4EDD"),
    MACD("MACD (12,26,9)", false, "#00E5FF"),
    STOCHASTIC("Stochastic (14,3)", false, "#FFB300"),
    CCI("CCI (20)", false, "#2EC4B6"),
    ADX("ADX (14)", false, "#FF4976")
}

enum class SubPaneType(val label: String) {
    NONE("Hidden"),
    VOLUME("Volume"),
    CVD("CVD"),
    OPEN_INTEREST("Open Interest"),
    FUNDING("Funding Rate"),
    LONG_SHORT("L/S Ratio"),
    RSI("RSI 14"),
    MACD("MACD"),
    STOCHASTIC("Stoch"),
    CCI("CCI"),
    ADX("ADX")
}

@Immutable
data class OverlayFlags(
    val showHeatmap: Boolean = true,
    val showDomLadder: Boolean = false,
    val showWhaleWalls: Boolean = true,
    val showFootprint: Boolean = false,
    val showTpo: Boolean = false,
    val showLiquidations: Boolean = true,
    val showOptionsGex: Boolean = false,
    val showKillzones: Boolean = true,
    val showAutoFvg: Boolean = true,
    val showAutoOb: Boolean = true,
    val showSweeps: Boolean = true
)

@Immutable
data class SmartZone(
    val startIdx: Int,
    val endIdx: Int,
    val top: Double,
    val bottom: Double,
    val isBullish: Boolean,
    val label: String // "FVG", "OB", "Sweep"
)

@Immutable
data class VolumeProfileBucket(
    val price: Double,
    val buyVolume: Double,
    val sellVolume: Double,
    val isPoc: Boolean = false,
    val isValueArea: Boolean = false
)

@Immutable
data class OptionsGexLevels(
    val maxPain: Double,
    val callWall: Double,
    val putWall: Double,
    val zeroGamma: Double
)

@Immutable
data class ComputedIndicators(
    val lineSeries: Map<IndicatorType, List<Double?>> = emptyMap(),
    val bbUpper: List<Double?> = emptyList(),
    val bbLower: List<Double?> = emptyList(),
    val ichimokuSpanA: List<Double?> = emptyList(),
    val ichimokuSpanB: List<Double?> = emptyList(),
    val supertrendBull: List<Boolean> = emptyList(),
    val rsi: List<Double?> = emptyList(),
    val macd: List<Double?> = emptyList(),
    val macdSignal: List<Double?> = emptyList(),
    val stochK: List<Double?> = emptyList(),
    val cci: List<Double?> = emptyList(),
    val adx: List<Double?> = emptyList(),
    val cvd: List<Double> = emptyList(),
    val fvgZones: List<SmartZone> = emptyList(),
    val orderBlocks: List<SmartZone> = emptyList(),
    val sweeps: List<Pair<Int, Boolean>> = emptyList(), // (index, isHighSweep)
    val vpvr: List<VolumeProfileBucket> = emptyList(),
    val gexLevels: OptionsGexLevels? = null
)
