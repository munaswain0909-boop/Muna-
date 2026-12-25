package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MarketCategory(val label: String) {
    CRYPTO("Crypto"),
    FOREX("Forex"),
    COMMODITY("Commodities"),
    INDEX("Indices"),
    FORMULA("Formulas")
}

@Immutable
data class MarketInstrument(
    val symbol: String,
    val displayName: String,
    val category: MarketCategory,
    val price: Double = 0.0,
    val changePercent24h: Double = 0.0,
    val high24h: Double = 0.0,
    val low24h: Double = 0.0,
    val volume24hQuote: Double = 0.0,
    val fundingRate: Double = 0.0,
    val sparkline: List<Double> = emptyList(),
    val lastTickDirection: Int = 0, // 1 = up green flash, -1 = down red flash
    val lastTickTimestampMs: Long = 0L,
    val binanceSymbol: String? = null,
    val hyperliquidCoin: String? = null,
    val formula: String? = null,
    val priceDecimals: Int = 2
) {
    val isBinanceLive: Boolean get() = binanceSymbol != null && formula == null
}

@Immutable
data class FootprintLevel(
    val price: Double,
    val bidVol: Double,
    val askVol: Double
) {
    val delta: Double get() = askVol - bidVol
    val isBullImbalance: Boolean get() = bidVol > 0 && askVol / bidVol >= 3.0
    val isBearImbalance: Boolean get() = askVol > 0 && bidVol / askVol >= 3.0
}

@Immutable
data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val takerBuyVolume: Double = 0.0,
    val isClosed: Boolean = true,
    val footprint: Map<Long, FootprintLevel> = emptyMap() // keyed by quantized price bucket
) {
    val isBull: Boolean get() = close >= open
    val delta: Double get() = (takerBuyVolume - (volume - takerBuyVolume))
}

@Immutable
data class AggTradeTick(
    val price: Double,
    val quantity: Double,
    val timestampMs: Long,
    val isMarketSell: Boolean // Binance aggTrade m=true -> Market Sell (Bid hit), m=false -> Market Buy (Ask lifted)
)

@Immutable
data class OrderBookLevel(
    val price: Double,
    val size: Double
) {
    val notionalUsd: Double get() = price * size
}

@Immutable
data class WhaleWall(
    val price: Double,
    val size: Double,
    val notionalUsd: Double,
    val isBid: Boolean,
    val exchange: String, // "Binance" or "Hyperliquid"
    val detectedAtMs: Long,
    val isSpoofWarning: Boolean = false
)

@Immutable
data class OrderBookSnapshot(
    val timestampMs: Long,
    val bids: List<OrderBookLevel> = emptyList(),
    val asks: List<OrderBookLevel> = emptyList(),
    val source: String = "Binance Futures"
) {
    val bestBid: Double get() = bids.firstOrNull()?.price ?: 0.0
    val bestAsk: Double get() = asks.firstOrNull()?.price ?: 0.0
    val spread: Double get() = if (bestBid > 0 && bestAsk > 0) bestAsk - bestBid else 0.0
}

@Immutable
data class HeatmapBand(
    val price: Double,
    val intensity: Float, // 0f..1f (Blue -> Green -> Yellow -> Bright Red)
    val notionalUsd: Double,
    val isBidSide: Boolean
)

@Immutable
data class HeatmapColumn(
    val timestampMs: Long,
    val bands: List<HeatmapBand>
)

@Immutable
data class LiquidationEvent(
    val id: String,
    val symbol: String,
    val side: String, // "SELL" = long liquidated, "BUY" = short liquidated
    val price: Double,
    val quantity: Double,
    val notionalUsd: Double,
    val timestampMs: Long
) {
    val isLongLiquidated: Boolean get() = side.equals("SELL", ignoreCase = true)
}

@Immutable
data class OpenInterestPoint(
    val timestampMs: Long,
    val openInterest: Double,
    val openInterestValueUsd: Double
)

@Immutable
data class LongShortRatioPoint(
    val timestampMs: Long,
    val ratio: Double,
    val longAccount: Double,
    val shortAccount: Double
)

enum class ChartType(val label: String, val shortLabel: String) {
    CANDLES("Candlesticks", "Candles"),
    HOLLOW_CANDLES("Hollow Candles", "Hollow"),
    HEIKIN_ASHI("Heikin Ashi", "HA"),
    FOOTPRINT("Volume Footprint", "Footprint"),
    TPO_PROFILE("TPO Market Profile", "TPO"),
    OHLC_BARS("OHLC Bars", "Bars"),
    LINE("Line", "Line"),
    LINE_MARKERS("Line with Markers", "Line+"),
    STEP_LINE("Step Line", "Step"),
    AREA("Area", "Area"),
    HLC_AREA("HLC Area", "HLC"),
    BASELINE("Baseline", "Base"),
    COLUMNS("Columns", "Cols"),
    HIGH_LOW("High-Low", "HiLo"),
    RENKO("Renko", "Renko"),
    KAGI("Kagi", "Kagi"),
    LINE_BREAK("Line Break", "3LB"),
    POINT_FIGURE("Point & Figure", "PnF")
}

@Immutable
data class TimeframeOption(
    val label: String,
    val binanceInterval: String, // e.g., "1m", "5m", "1h"
    val durationMs: Long,
    val isTickBased: Boolean = false,
    val tickCount: Int = 0
)

object DefaultTimeframes {
    val ALL: List<TimeframeOption> = listOf(
        // Tick-based
        TimeframeOption("10T", "1m", 10_000L, true, 10),
        TimeframeOption("50T", "1m", 25_000L, true, 50),
        TimeframeOption("100T", "1m", 45_000L, true, 100),
        TimeframeOption("500T", "1m", 60_000L, true, 500),
        TimeframeOption("1000T", "1m", 60_000L, true, 1000),
        // Seconds (aggregated live from @aggTrade on 1m base)
        TimeframeOption("1s", "1m", 1_000L),
        TimeframeOption("5s", "1m", 5_000L),
        TimeframeOption("10s", "1m", 10_000L),
        TimeframeOption("15s", "1m", 15_000L),
        TimeframeOption("30s", "1m", 30_000L),
        TimeframeOption("45s", "1m", 45_000L),
        // Minutes
        TimeframeOption("1m", "1m", 60_000L),
        TimeframeOption("2m", "1m", 120_000L),
        TimeframeOption("3m", "3m", 180_000L),
        TimeframeOption("5m", "5m", 300_000L),
        TimeframeOption("10m", "5m", 600_000L),
        TimeframeOption("15m", "15m", 900_000L),
        TimeframeOption("30m", "30m", 1_800_000L),
        TimeframeOption("45m", "15m", 2_700_000L),
        // Hours
        TimeframeOption("1H", "1h", 3_600_000L),
        TimeframeOption("2H", "2h", 7_200_000L),
        TimeframeOption("3H", "1h", 10_800_000L),
        TimeframeOption("4H", "4h", 14_400_000L),
        TimeframeOption("6H", "6h", 21_600_000L),
        TimeframeOption("8H", "8h", 28_800_000L),
        TimeframeOption("12H", "12h", 43_200_000L),
        // Higher TF
        TimeframeOption("1D", "1d", 86_400_000L),
        TimeframeOption("3D", "3d", 259_200_000L),
        TimeframeOption("1W", "1w", 604_800_000L),
        TimeframeOption("1M", "1M", 2_592_000_000L),
        TimeframeOption("3M", "1M", 7_776_000_000L),
        TimeframeOption("6M", "1M", 15_552_000_000L),
        TimeframeOption("1Y", "1M", 31_104_000_000L)
    )

    val QUICK_BAR: List<TimeframeOption> = listOf(
        ALL.first { it.label == "100T" },
        ALL.first { it.label == "1s" },
        ALL.first { it.label == "1m" },
        ALL.first { it.label == "5m" },
        ALL.first { it.label == "15m" },
        ALL.first { it.label == "1H" },
        ALL.first { it.label == "4H" },
        ALL.first { it.label == "1D" }
    )
}

object DefaultMarkets {
    val ALL: List<MarketInstrument> = listOf(
        // Crypto Perpetual Futures (Binance Live + Hyperliquid L1)
        MarketInstrument("BTCUSDT", "BTC / USDT", MarketCategory.CRYPTO, 96420.5, 2.41, 97180.0, 93900.0, 18_420_000_000.0, 0.00010, binanceSymbol = "BTCUSDT", hyperliquidCoin = "BTC", priceDecimals = 1),
        MarketInstrument("ETHUSDT", "ETH / USDT", MarketCategory.CRYPTO, 3482.8, 3.12, 3530.0, 3360.0, 9_210_000_000.0, 0.00009, binanceSymbol = "ETHUSDT", hyperliquidCoin = "ETH", priceDecimals = 2),
        MarketInstrument("SOLUSDT", "SOL / USDT", MarketCategory.CRYPTO, 214.65, 5.48, 219.4, 201.2, 4_150_000_000.0, 0.00014, binanceSymbol = "SOLUSDT", hyperliquidCoin = "SOL", priceDecimals = 2),
        MarketInstrument("BNBUSDT", "BNB / USDT", MarketCategory.CRYPTO, 712.40, 1.18, 720.0, 699.5, 1_120_000_000.0, 0.00006, binanceSymbol = "BNBUSDT", hyperliquidCoin = "BNB", priceDecimals = 2),
        MarketInstrument("XRPUSDT", "XRP / USDT", MarketCategory.CRYPTO, 2.3840, -1.24, 2.445, 2.320, 2_890_000_000.0, 0.00008, binanceSymbol = "XRPUSDT", hyperliquidCoin = "XRP", priceDecimals = 4),
        MarketInstrument("DOGEUSDT", "DOGE / USDT", MarketCategory.CRYPTO, 0.3428, 4.02, 0.3510, 0.3260, 1_960_000_000.0, 0.00011, binanceSymbol = "DOGEUSDT", hyperliquidCoin = "DOGE", priceDecimals = 4),
        MarketInstrument("SUIUSDT", "SUI / USDT", MarketCategory.CRYPTO, 4.185, 6.75, 4.260, 3.880, 1_430_000_000.0, 0.00012, binanceSymbol = "SUIUSDT", hyperliquidCoin = "SUI", priceDecimals = 3),
        MarketInstrument("1000PEPEUSDT", "PEPE / USDT", MarketCategory.CRYPTO, 0.01984, -2.15, 0.02090, 0.01910, 980_000_000.0, 0.00015, binanceSymbol = "1000PEPEUSDT", hyperliquidCoin = "kPEPE", priceDecimals = 5),
        MarketInstrument("AVAXUSDT", "AVAX / USDT", MarketCategory.CRYPTO, 42.18, 2.04, 43.10, 40.90, 610_000_000.0, 0.00008, binanceSymbol = "AVAXUSDT", hyperliquidCoin = "AVAX", priceDecimals = 2),
        MarketInstrument("LINKUSDT", "LINK / USDT", MarketCategory.CRYPTO, 24.92, 1.85, 25.40, 24.10, 540_000_000.0, 0.00007, binanceSymbol = "LINKUSDT", hyperliquidCoin = "LINK", priceDecimals = 2),
        // Forex & INR
        MarketInstrument("EURUSD", "EUR / USD", MarketCategory.FOREX, 1.0428, 0.14, 1.0452, 1.0398, 0.0, 0.0, priceDecimals = 4),
        MarketInstrument("GBPUSD", "GBP / USD", MarketCategory.FOREX, 1.2584, -0.22, 1.2621, 1.2550, 0.0, 0.0, priceDecimals = 4),
        MarketInstrument("USDJPY", "USD / JPY", MarketCategory.FOREX, 156.42, 0.31, 156.95, 155.88, 0.0, 0.0, priceDecimals = 2),
        MarketInstrument("USDINR", "USD / INR", MarketCategory.FOREX, 85.18, 0.09, 85.29, 85.04, 0.0, 0.0, priceDecimals = 2),
        MarketInstrument("EURINR", "EUR / INR", MarketCategory.FOREX, 88.82, 0.21, 89.05, 88.50, 0.0, 0.0, priceDecimals = 2),
        // Commodities & Indices
        MarketInstrument("XAUUSD", "XAU / USD", MarketCategory.COMMODITY, 2634.50, 0.62, 2648.0, 2615.0, 0.0, 0.0, binanceSymbol = "PAXGUSDT", priceDecimals = 2),
        MarketInstrument("XAGUSD", "XAG / USD", MarketCategory.COMMODITY, 29.84, 0.94, 30.18, 29.40, 0.0, 0.0, priceDecimals = 2),
        MarketInstrument("USOIL", "WTI Crude", MarketCategory.COMMODITY, 70.42, -0.58, 71.15, 69.80, 0.0, 0.0, priceDecimals = 2),
        MarketInstrument("US30", "Dow Jones 30", MarketCategory.INDEX, 43284.0, 0.44, 43420.0, 42990.0, 0.0, 0.0, priceDecimals = 1),
        MarketInstrument("NAS100", "Nasdaq 100", MarketCategory.INDEX, 21742.5, 0.88, 21860.0, 21510.0, 0.0, 0.0, priceDecimals = 1),
        MarketInstrument("NIFTY50", "NIFTY 50", MarketCategory.INDEX, 24185.0, 0.35, 24290.0, 24040.0, 0.0, 0.0, priceDecimals = 1),
        // Formula Spread Examples
        MarketInstrument("BTC/ETH", "BTCUSDT / ETHUSDT", MarketCategory.FORMULA, 27.68, -0.68, 28.10, 27.20, 0.0, 0.0, formula = "BTCUSDT / ETHUSDT", priceDecimals = 2),
        MarketInstrument("XAU*INR", "XAUUSD * USDINR", MarketCategory.FORMULA, 224406.0, 0.71, 225800.0, 222400.0, 0.0, 0.0, formula = "XAUUSD * USDINR", priceDecimals = 0)
    )
}
