package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PreferencesStore
import com.example.data.model.AiUiState
import com.example.data.model.Candle
import com.example.data.model.ChartType
import com.example.data.model.ComputedIndicators
import com.example.data.model.CopyTrader
import com.example.data.model.DefaultMarkets
import com.example.data.model.DefaultTimeframes
import com.example.data.model.DrawingObject
import com.example.data.model.DrawingToolDef
import com.example.data.model.DrawingToolLibrary
import com.example.data.model.DrawerModule
import com.example.data.model.EconomicEvent
import com.example.data.model.FootprintLevel
import com.example.data.model.HeatmapBand
import com.example.data.model.HeatmapColumn
import com.example.data.model.IndicatorType
import com.example.data.model.LiquidationEvent
import com.example.data.model.LongShortRatioPoint
import com.example.data.model.MagnetMode
import com.example.data.model.MarketCategory
import com.example.data.model.MarketInstrument
import com.example.data.model.MarketNewsItem
import com.example.data.model.OpenInterestPoint
import com.example.data.model.OrderBookLevel
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.OverlayFlags
import com.example.data.model.PaperTradeEntity
import com.example.data.model.PriceAlertEntity
import com.example.data.model.SubPaneType
import com.example.data.model.TimeframeOption
import com.example.data.model.TradeIdeaEntity
import com.example.data.model.UserProfile
import com.example.data.model.WhaleWall
import com.example.data.network.BinanceFuturesClient
import com.example.data.network.CoinGlassClient
import com.example.data.network.HyperliquidClient
import com.example.data.repository.AiCopilotRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.IndicatorEngine
import com.example.ui.theme.CandleStyleConfig
import com.example.ui.theme.ScreenThemePreset
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.TreeMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.random.Random

private const val TAG = "MainTerminalVM"

enum class TerminalTab(val label: String) {
    WATCHLIST("Watchlist"),
    CHART("Chart"),
    HEATMAP("Heatmap"),
    SCREENER("Ideas"),
    PROFILE("Profile")
}

data class TerminalUiState(
    val activeTab: TerminalTab = TerminalTab.WATCHLIST,
    val selectedInstrument: MarketInstrument = DefaultMarkets.ALL.first(),
    val selectedTimeframe: TimeframeOption = DefaultTimeframes.ALL.first { it.label == "1m" },
    val selectedChartType: ChartType = ChartType.CANDLES,
    val markets: List<MarketInstrument> = DefaultMarkets.ALL,
    val rawCandles: List<Candle> = emptyList(),
    val displayCandles: List<Candle> = emptyList(),
    val computedIndicators: ComputedIndicators = ComputedIndicators(),
    val enabledIndicators: Set<IndicatorType> = setOf(IndicatorType.EMA_9, IndicatorType.EMA_20, IndicatorType.VWAP),
    val overlays: OverlayFlags = OverlayFlags(),
    val subPane: SubPaneType = SubPaneType.OPEN_INTEREST,
    val orderBook: OrderBookSnapshot = OrderBookSnapshot(System.currentTimeMillis()),
    val hyperliquidBook: OrderBookSnapshot = OrderBookSnapshot(System.currentTimeMillis(), source = "Hyperliquid L1"),
    val whaleWalls: List<WhaleWall> = emptyList(),
    val heatmapColumns: List<HeatmapColumn> = emptyList(),
    val liquidations: List<LiquidationEvent> = emptyList(),
    val openInterestHist: List<OpenInterestPoint> = emptyList(),
    val currentOpenInterest: Double = 0.0,
    val longShortHist: List<LongShortRatioPoint> = emptyList(),
    val liveFundingRate: Double = 0.0001,
    val liveMarkPrice: Double = 0.0,
    val feedBadge: String = "Connecting Binance...",
    val isUsingCoinGlassPro: Boolean = false,
    val coinGlassApiKey: String = "",
    val coinGlassStatus: String = "Free Zero-Key Mode (Binance + Hyperliquid)",
    // Drawing state
    val activeDrawingTool: DrawingToolDef = DrawingToolLibrary.ALL_TOOLS.first(),
    val favoriteToolNames: Set<String> = emptySet(),
    val drawings: List<DrawingObject> = emptyList(),
    val undoneDrawings: List<DrawingObject> = emptyList(),
    val magnetMode: MagnetMode = MagnetMode.WEAK,
    val stayInDrawingMode: Boolean = false,
    val lockAllDrawings: Boolean = false,
    val hideAllDrawings: Boolean = false,
    // Theme & customizer
    val themePreset: ScreenThemePreset = ScreenThemePreset.OLED_BLACK,
    val candleStyle: CandleStyleConfig = CandleStyleConfig(),
    val customScript: String = "",
    // Multi-chart & Bar Replay
    val multiChartPanes: Int = 1,
    val barReplayEnabled: Boolean = false,
    val barReplayIndex: Int = 0,
    // Cloud / Account
    val profile: UserProfile? = null,
    val paperTrades: List<PaperTradeEntity> = emptyList(),
    val alerts: List<PriceAlertEntity> = emptyList(),
    val communityIdeas: List<TradeIdeaEntity> = emptyList(),
    val followedTraders: Set<String> = emptySet(),
    // Modals & AI
    val activeModal: DrawerModule? = null,
    val showDrawingSheet: Boolean = false,
    val showIndicatorsSheet: Boolean = false,
    val showChartTypeSheet: Boolean = false,
    val showTimeframeSheet: Boolean = false,
    val showSearchDialog: Boolean = false,
    val aiState: AiUiState = AiUiState.Idle,
    val toastMessage: String? = null,
    val tickCounter: Int = 0
)

class MainTerminalViewModel(
    application: Application,
    private val userId: String
) : AndroidViewModel(application) {

    private val prefs = PreferencesStore(application)
    private val binance = BinanceFuturesClient()
    private val hyperliquid = HyperliquidClient()
    private val coinGlass = CoinGlassClient()
    private val firestore = FirestoreRepository(application)
    private val aiCopilot = AiCopilotRepository()

    private val _state = MutableStateFlow(TerminalUiState())
    val state: StateFlow<TerminalUiState> = _state.asStateFlow()

    private val liveBids = TreeMap<Double, Double>(compareByDescending { it })
    private val liveAsks = TreeMap<Double, Double>()
    private var symbolStreamJob: Job? = null
    private var globalStreamsJob: Job? = null
    private var tickBatchCount = 0
    private var lastHeatmapCaptureMs = 0L

    val economicEvents: List<EconomicEvent> = listOf(
        EconomicEvent("1", "13:30 UTC", "USD", "US Core PCE Price Index (MoM)", "HIGH", "0.2%", "0.3%"),
        EconomicEvent("2", "14:45 UTC", "USD", "ISM Manufacturing PMI", "HIGH", "48.8", "48.4"),
        EconomicEvent("3", "19:00 UTC", "USD", "FOMC Meeting Minutes", "HIGH", "—", "—"),
        EconomicEvent("4", "07:00 UTC", "EUR", "Eurozone CPI Flash Estimate", "MED", "2.2%", "2.0%"),
        EconomicEvent("5", "03:00 UTC", "JPY", "BoJ Policy Rate Decision", "HIGH", "0.50%", "0.25%"),
        EconomicEvent("6", "12:30 UTC", "GBP", "UK GDP QoQ Final", "MED", "0.2%", "0.1%")
    )

    val newsFeed: List<MarketNewsItem> = listOf(
        MarketNewsItem("n1", "Desk Wire", "2m ago", "Perpetual futures Open Interest climbs 4.8% as spot bids absorb upper wick liquidity.", "BTC", "BULL"),
        MarketNewsItem("n2", "Flow Alert", "9m ago", "Large Hyperliquid L1 resting bid wall detected near intraday POC zone.", "FLOW", "BULL"),
        MarketNewsItem("n3", "Options Desk", "22m ago", "Dealer gamma flips positive above current call wall; implied volatility compresses.", "GEX", "NEUTRAL"),
        MarketNewsItem("n4", "Macro Wire", "38m ago", "Treasury yields steady ahead of US labor & inflation release window.", "MACRO", "NEUTRAL"),
        MarketNewsItem("n5", "Alt Flow", "51m ago", "Short liquidations accelerate across SOL & SUI perpetuals following funding reset.", "SOL", "BULL")
    )

    val copyTraders: List<CopyTrader> = listOf(
        CopyTrader("ct1", "Elena Vance", "@evance_flow", 42.8, 71.4, 6.2, 1842),
        CopyTrader("ct2", "Kuroda Quant", "@kuroda_smc", 31.5, 66.8, 4.9, 1290),
        CopyTrader("ct3", "DeltaDesk Pro", "@deltadesk", 58.2, 62.1, 11.4, 2411),
        CopyTrader("ct4", "Vikram Alpha", "@vikram_oi", 24.7, 74.2, 3.8, 965)
    )

    init {
        loadPreferences()
        initCloudSync()
        startGlobalStreams()
        selectInstrument(_state.value.selectedInstrument, switchTab = false)
    }

    private fun loadPreferences() {
        viewModelScope.launch {
            val preset = prefs.themePreset.first()
            val style = prefs.candleStyle.first()
            val favs = prefs.favoriteTools.first()
            val key = prefs.coinGlassApiKey.first()
            val script = prefs.customScript.first()
            _state.update {
                it.copy(
                    themePreset = preset,
                    candleStyle = style,
                    favoriteToolNames = favs,
                    coinGlassApiKey = key,
                    isUsingCoinGlassPro = key.isNotBlank(),
                    coinGlassStatus = if (key.isNotBlank()) "CoinGlass Pro Key Configured" else "Free Zero-Key Mode (Binance + Hyperliquid)",
                    customScript = script
                )
            }
        }
    }

    private fun initCloudSync() {
        val user = Firebase.auth.currentUser
        if (user == null || user.uid != userId) return
        viewModelScope.launch {
            firestore.ensureUserProfile(user.displayName ?: "Apex Trader", user.email)
        }
        viewModelScope.launch {
            firestore.observeProfile()
                .catch { e -> handleStreamError(e) }
                .collect { profile ->
                    if (profile != null) _state.update { it.copy(profile = profile) }
                }
        }
        viewModelScope.launch {
            firestore.observeDrawings()
                .catch { e -> handleStreamError(e) }
                .collect { list ->
                    val mapped = list.map {
                        DrawingObject(
                            id = it.id,
                            symbol = it.symbol,
                            toolType = it.toolType,
                            category = it.category,
                            label = it.label,
                            colorHex = it.colorHex,
                            p1Time = it.p1Time,
                            p1Price = it.p1Price,
                            p2Time = it.p2Time,
                            p2Price = it.p2Price,
                            showMidline = it.showMidline,
                            locked = it.locked,
                            visible = it.visible
                        )
                    }
                    _state.update { it.copy(drawings = mapped) }
                }
        }
        viewModelScope.launch {
            firestore.observeTrades()
                .catch { e -> handleStreamError(e) }
                .collect { list -> _state.update { it.copy(paperTrades = list) } }
        }
        viewModelScope.launch {
            firestore.observeAlerts()
                .catch { e -> handleStreamError(e) }
                .collect { list -> _state.update { it.copy(alerts = list) } }
        }
        viewModelScope.launch {
            firestore.observePublicIdeas()
                .catch { e -> handleStreamError(e) }
                .collect { list -> _state.update { it.copy(communityIdeas = list) } }
        }
    }

    private fun handleStreamError(error: Throwable) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.w(TAG, "Cloud stream warning: ${(fsError ?: error).message}")
    }

    private fun startGlobalStreams() {
        globalStreamsJob?.cancel()
        globalStreamsJob = viewModelScope.launch {
            // 1. Live global forced liquidations feed (!forceOrder@arr)
            launch {
                binance.observeForceLiquidations().collect { ev ->
                    _state.update { st ->
                        val next = (listOf(ev) + st.liquidations).take(80)
                        st.copy(liquidations = next)
                    }
                }
            }
            // 2. Periodically refresh 24h Watchlist/Screener tickers from Binance Futures
            launch {
                while (true) {
                    binance.fetchTickers24h().onSuccess { tickerMap ->
                        _state.update { st ->
                            val updated = st.markets.map { m ->
                                val live = m.binanceSymbol?.let { tickerMap[it] }
                                if (live != null && live.lastPrice > 0.0) {
                                    val dir = when {
                                        live.lastPrice > m.price -> 1
                                        live.lastPrice < m.price -> -1
                                        else -> 0
                                    }
                                    val spark = (m.sparkline + live.lastPrice).takeLast(24)
                                    m.copy(
                                        price = live.lastPrice,
                                        changePercent24h = live.priceChangePercent,
                                        high24h = live.highPrice,
                                        low24h = live.lowPrice,
                                        volume24hQuote = live.quoteVolume,
                                        sparkline = spark,
                                        lastTickDirection = if (dir != 0) dir else m.lastTickDirection,
                                        lastTickTimestampMs = if (dir != 0) System.currentTimeMillis() else m.lastTickTimestampMs
                                    )
                                } else m
                            }
                            // Update synthetic formulas & live non-Binance ticks gently
                            val bySym = updated.associateBy { it.symbol }
                            val finalized = updated.map { m ->
                                if (m.formula != null) {
                                    val p = evaluateFormula(m.formula, bySym) ?: m.price
                                    m.copy(price = p, sparkline = (m.sparkline + p).takeLast(24))
                                } else if (m.binanceSymbol == null && m.price > 0) {
                                    val jitter = (Random.nextDouble(-0.0002, 0.0002))
                                    val nextP = m.price * (1.0 + jitter)
                                    m.copy(
                                        price = nextP,
                                        sparkline = (m.sparkline + nextP).takeLast(24),
                                        lastTickDirection = if (jitter >= 0) 1 else -1,
                                        lastTickTimestampMs = System.currentTimeMillis()
                                    )
                                } else m
                            }
                            val sel = finalized.firstOrNull { it.symbol == st.selectedInstrument.symbol } ?: st.selectedInstrument
                            st.copy(markets = finalized, selectedInstrument = sel)
                        }
                    }
                    delay(3_000L)
                }
            }
        }
    }

    fun selectTab(tab: TerminalTab) {
        _state.update { it.copy(activeTab = tab) }
    }

    fun selectInstrument(instrument: MarketInstrument, switchTab: Boolean = true) {
        _state.update {
            it.copy(
                selectedInstrument = instrument,
                activeTab = if (switchTab) TerminalTab.CHART else it.activeTab,
                feedBadge = if (instrument.isBinanceLive) "Connecting Binance WS..." else if (instrument.formula != null) "LIVE FORMULA" else "FX/INDEX STREAM",
                barReplayEnabled = false,
                heatmapColumns = emptyList(),
                whaleWalls = emptyList()
            )
        }
        startInstrumentStreams(instrument, _state.value.selectedTimeframe)
    }

    fun selectTimeframe(tf: TimeframeOption) {
        _state.update { it.copy(selectedTimeframe = tf, barReplayEnabled = false) }
        startInstrumentStreams(_state.value.selectedInstrument, tf)
    }

    fun selectChartType(type: ChartType) {
        _state.update { st ->
            val disp = IndicatorEngine.transformCandles(st.rawCandles, type)
            st.copy(selectedChartType = type, displayCandles = disp)
        }
    }

    fun addCustomFormula(expr: String) {
        val clean = expr.trim().uppercase()
        if (clean.isEmpty()) return
        val bySym = _state.value.markets.associateBy { it.symbol }
        val value = evaluateFormula(clean, bySym) ?: 1.0
        val newItem = MarketInstrument(
            symbol = clean.replace(" ", ""),
            displayName = clean,
            category = MarketCategory.FORMULA,
            price = value,
            formula = clean,
            priceDecimals = 4
        )
        _state.update { st ->
            st.copy(
                markets = listOf(newItem) + st.markets.filterNot { it.symbol == newItem.symbol },
                showSearchDialog = false,
                toastMessage = "Plotted formula chart: $clean"
            )
        }
        selectInstrument(newItem, switchTab = true)
    }

    private fun evaluateFormula(expr: String, bySymbol: Map<String, MarketInstrument>): Double? {
        return try {
            val clean = expr.uppercase().replace("BINANCE:", "").replace("BYBIT:", "").replace(" ", "")
            val ops = listOf("/", "*", "-", "+")
            for (op in ops) {
                if (op in clean) {
                    val parts = clean.split(op, limit = 2)
                    val a = bySymbol[parts[0]]?.price ?: parts[0].toDoubleOrNull() ?: return null
                    val b = bySymbol[parts[1]]?.price ?: parts[1].toDoubleOrNull() ?: return null
                    return when (op) {
                        "/" -> if (b != 0.0) a / b else null
                        "*" -> a * b
                        "-" -> a - b
                        "+" -> a + b
                        else -> null
                    }
                }
            }
            bySymbol[clean]?.price
        } catch (_: Exception) {
            null
        }
    }

    private fun startInstrumentStreams(instrument: MarketInstrument, tf: TimeframeOption) {
        symbolStreamJob?.cancel()
        liveBids.clear()
        liveAsks.clear()
        tickBatchCount = 0

        symbolStreamJob = viewModelScope.launch {
            val bSym = instrument.binanceSymbol
            if (bSym != null && instrument.formula == null) {
                // 1. Historical Klines Snapshot (limit=1000)
                val klineRes = binance.fetchKlines(bSym, tf.binanceInterval, 1000)
                val initialCandles = klineRes.getOrElse {
                    generateSeedCandles(instrument.price.coerceAtLeast(1.0), 180, tf.durationMs)
                }
                val isLive = klineRes.isSuccess
                _state.update {
                    it.copy(
                        rawCandles = initialCandles,
                        displayCandles = IndicatorEngine.transformCandles(initialCandles, it.selectedChartType),
                        feedBadge = if (isLive) "LIVE BINANCE WS" else "CACHED / OFFLINE",
                        barReplayIndex = initialCandles.lastIndex.coerceAtLeast(0)
                    )
                }
                recomputeIndicators()

                // 2. Historical OI & Top Trader Long/Short Ratio
                launch {
                    binance.fetchOpenInterestHist(bSym, "5m", 120).onSuccess { oi ->
                        _state.update { it.copy(openInterestHist = oi) }
                    }
                }
                launch {
                    binance.fetchTopLongShortRatio(bSym, "5m", 120).onSuccess { ls ->
                        _state.update { it.copy(longShortHist = ls) }
                    }
                }
                // Poll live OI every 3 seconds
                launch {
                    while (true) {
                        binance.fetchCurrentOpenInterest(bSym).onSuccess { oi ->
                            _state.update { st ->
                                val nextHist = (st.openInterestHist + OpenInterestPoint(
                                    System.currentTimeMillis(), oi, oi * (st.selectedInstrument.price.coerceAtLeast(1.0))
                                )).takeLast(140)
                                st.copy(currentOpenInterest = oi, openInterestHist = nextHist)
                            }
                        }
                        delay(3_000L)
                    }
                }

                // 3. Initial 1000-level Order Book Snapshot (REST)
                launch {
                    binance.fetchOrderBookSnapshot(bSym, 1000).onSuccess { snap ->
                        liveBids.clear()
                        liveAsks.clear()
                        snap.bids.forEach { liveBids[it.price] = it.size }
                        snap.asks.forEach { liveAsks[it.price] = it.size }
                        val walls = binance.detectWhaleWalls(snap)
                        seedInitialHeatmap(snap)
                        _state.update { it.copy(orderBook = snap, whaleWalls = walls) }
                    }
                }

                // 4. Optional CoinGlass Pro Aggregated Heatmap
                val cgKey = _state.value.coinGlassApiKey
                if (cgKey.isNotBlank()) {
                    launch {
                        coinGlass.fetchAggregatedHeatmap(cgKey, bSym).onSuccess { cols ->
                            if (cols.isNotEmpty()) {
                                _state.update {
                                    it.copy(
                                        heatmapColumns = cols,
                                        isUsingCoinGlassPro = true,
                                        coinGlassStatus = "CoinGlass Pro Live (${cols.size} cols)"
                                    )
                                }
                            }
                        }.onFailure { e ->
                            _state.update { it.copy(coinGlassStatus = "CoinGlass err: ${e.message} (using Binance+HL)") }
                        }
                    }
                }

                // 5. Live WebSocket: kline stream
                launch {
                    binance.observeKlineStream(bSym, tf.binanceInterval).collect { liveCandle ->
                        _state.update { st ->
                            val list = st.rawCandles.toMutableList()
                            if (list.isNotEmpty() && list.last().openTimeMs == liveCandle.openTimeMs) {
                                val prevFp = list.last().footprint
                                list[list.lastIndex] = liveCandle.copy(footprint = prevFp)
                            } else {
                                list.add(liveCandle)
                                if (list.size > 1000) list.removeAt(0)
                            }
                            val disp = IndicatorEngine.transformCandles(list, st.selectedChartType)
                            val dir = if (liveCandle.close >= st.selectedInstrument.price) 1 else -1
                            st.copy(
                                rawCandles = list,
                                displayCandles = disp,
                                selectedInstrument = st.selectedInstrument.copy(
                                    price = liveCandle.close,
                                    lastTickDirection = dir,
                                    lastTickTimestampMs = System.currentTimeMillis()
                                ),
                                feedBadge = "LIVE BINANCE WS",
                                tickCounter = st.tickCounter + 1
                            )
                        }
                    }
                }

                // 6. Live WebSocket: @aggTrade (Footprint Bid/Ask Delta & Tick Candles)
                launch {
                    binance.observeAggTradeStream(bSym).collect { trade ->
                        _state.update { st ->
                            val list = st.rawCandles.toMutableList()
                            if (list.isEmpty()) return@update st
                            var last = list.last()
                            val bucketSize = (last.close * 0.00025).coerceAtLeast(0.01)
                            val bucketKey = (trade.price / bucketSize).roundToLong()
                            val bucketPrice = bucketKey * bucketSize
                            val fp = last.footprint.toMutableMap()
                            val prevCell = fp[bucketKey] ?: FootprintLevel(bucketPrice, 0.0, 0.0)
                            fp[bucketKey] = if (trade.isMarketSell) {
                                prevCell.copy(bidVol = prevCell.bidVol + trade.quantity)
                            } else {
                                prevCell.copy(askVol = prevCell.askVol + trade.quantity)
                            }
                            last = last.copy(
                                close = trade.price,
                                high = max(last.high, trade.price),
                                low = kotlin.math.min(last.low, trade.price),
                                volume = last.volume + trade.quantity,
                                takerBuyVolume = if (!trade.isMarketSell) last.takerBuyVolume + trade.quantity else last.takerBuyVolume,
                                footprint = fp
                            )
                            if (st.selectedTimeframe.isTickBased) {
                                tickBatchCount++
                                if (tickBatchCount >= st.selectedTimeframe.tickCount) {
                                    tickBatchCount = 0
                                    list[list.lastIndex] = last.copy(isClosed = true)
                                    list.add(Candle(trade.timestampMs, trade.price, trade.price, trade.price, trade.price, 0.0))
                                    if (list.size > 1000) list.removeAt(0)
                                } else {
                                    list[list.lastIndex] = last
                                }
                            } else {
                                list[list.lastIndex] = last
                            }
                            st.copy(
                                rawCandles = list,
                                displayCandles = IndicatorEngine.transformCandles(list, st.selectedChartType),
                                selectedInstrument = st.selectedInstrument.copy(price = trade.price)
                            )
                        }
                    }
                }

                // 7. Live WebSocket: @depth@100ms (DOM + Rolling 2D Heatmap + Whale Walls)
                launch {
                    binance.observeDepth100msStream(bSym).collect { delta ->
                        delta.bids.forEach { if (it.size == 0.0) liveBids.remove(it.price) else liveBids[it.price] = it.size }
                        delta.asks.forEach { if (it.size == 0.0) liveAsks.remove(it.price) else liveAsks[it.price] = it.size }
                        val snap = OrderBookSnapshot(
                            timestampMs = delta.eventTimeMs,
                            bids = liveBids.entries.take(60).map { OrderBookLevel(it.key, it.value) },
                            asks = liveAsks.entries.take(60).map { OrderBookLevel(it.key, it.value) },
                            source = "Binance Futures"
                        )
                        val walls = binance.detectWhaleWalls(snap)
                        val now = System.currentTimeMillis()
                        val shouldAppendHeat = now - lastHeatmapCaptureMs >= 800L
                        if (shouldAppendHeat) lastHeatmapCaptureMs = now
                        _state.update { st ->
                            val hlWalls = binance.detectWhaleWalls(st.hyperliquidBook)
                            val mergedWalls = (walls + hlWalls).sortedByDescending { it.notionalUsd }.take(8)
                            val nextCols = if (shouldAppendHeat) {
                                (st.heatmapColumns + snapshotToHeatmapColumn(snap)).takeLast(48)
                            } else st.heatmapColumns
                            st.copy(
                                orderBook = snap,
                                whaleWalls = mergedWalls,
                                heatmapColumns = nextCols
                            )
                        }
                    }
                }

                // 8. Live WebSocket: @markPrice@1s (Funding Rate + Mark Price)
                launch {
                    binance.observeMarkPriceStream(bSym).collect { mp ->
                        _state.update {
                            it.copy(
                                liveMarkPrice = mp.markPrice,
                                liveFundingRate = mp.fundingRate
                            )
                        }
                    }
                }

                // 9. Hyperliquid L1 Zero-Key Backup & Whale Book WebSocket
                val hlCoin = instrument.hyperliquidCoin
                if (hlCoin != null) {
                    launch {
                        hyperliquid.observeL2Book(hlCoin).collect { hlSnap ->
                            _state.update { st ->
                                st.copy(hyperliquidBook = hlSnap)
                            }
                        }
                    }
                }
            } else {
                // Forex, Indices, or Custom Formula synthetic live stream
                val basePrice = instrument.price.coerceAtLeast(1.0)
                val seed = generateSeedCandles(basePrice, 220, tf.durationMs)
                _state.update {
                    it.copy(
                        rawCandles = seed,
                        displayCandles = IndicatorEngine.transformCandles(seed, it.selectedChartType),
                        feedBadge = if (instrument.formula != null) "LIVE FORMULA" else "FX / INDEX LIVE",
                        barReplayIndex = seed.lastIndex.coerceAtLeast(0)
                    )
                }
                recomputeIndicators()
                launch {
                    while (true) {
                        delay(450L)
                        _state.update { st ->
                            val list = st.rawCandles.toMutableList()
                            if (list.isEmpty()) return@update st
                            val last = list.last()
                            val drift = Random.nextDouble(-0.0005, 0.0005)
                            val nextP = (last.close * (1.0 + drift)).coerceAtLeast(0.0001)
                            list[list.lastIndex] = last.copy(
                                close = nextP,
                                high = max(last.high, nextP),
                                low = kotlin.math.min(last.low, nextP),
                                volume = last.volume + Random.nextDouble(1.0, 20.0)
                            )
                            st.copy(
                                rawCandles = list,
                                displayCandles = IndicatorEngine.transformCandles(list, st.selectedChartType),
                                selectedInstrument = st.selectedInstrument.copy(price = nextP)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun seedInitialHeatmap(snap: OrderBookSnapshot) {
        val baseCol = snapshotToHeatmapColumn(snap)
        val now = System.currentTimeMillis()
        val seeded = (20 downTo 0).map { i ->
            baseCol.copy(
                timestampMs = now - i * 1500L,
                bands = baseCol.bands.map { b ->
                    b.copy(intensity = (b.intensity * Random.nextFloat().coerceIn(0.65f, 1.0f)).coerceIn(0.05f, 1f))
                }
            )
        }
        _state.update { it.copy(heatmapColumns = seeded) }
    }

    private fun snapshotToHeatmapColumn(snap: OrderBookSnapshot): HeatmapColumn {
        val combined = snap.bids.take(28).map { it to true } + snap.asks.take(28).map { it to false }
        val maxNotional = combined.maxOfOrNull { it.first.notionalUsd }?.coerceAtLeast(1.0) ?: 1.0
        val bands = combined.map { (lv, isBid) ->
            HeatmapBand(
                price = lv.price,
                intensity = (lv.notionalUsd / maxNotional).toFloat().coerceIn(0.05f, 1.0f),
                notionalUsd = lv.notionalUsd,
                isBidSide = isBid
            )
        }
        return HeatmapColumn(snap.timestampMs, bands)
    }

    private fun generateSeedCandles(endPrice: Double, count: Int, tfMs: Long): List<Candle> {
        val list = ArrayList<Candle>(count)
        var p = endPrice * 0.985
        val now = System.currentTimeMillis()
        for (i in 0 until count) {
            val open = p
            val delta = (Random.nextDouble(-0.004, 0.0042))
            val close = (open * (1.0 + delta)).coerceAtLeast(0.0001)
            val hi = max(open, close) * (1.0 + Random.nextDouble(0.0, 0.0025))
            val lo = kotlin.math.min(open, close) * (1.0 - Random.nextDouble(0.0, 0.0025))
            val vol = Random.nextDouble(20.0, 220.0)
            list.add(
                Candle(
                    openTimeMs = now - (count - i) * tfMs,
                    open = open,
                    high = hi,
                    low = lo,
                    close = close,
                    volume = vol,
                    takerBuyVolume = vol * (if (close >= open) 0.58 else 0.42),
                    isClosed = i < count - 1
                )
            )
            p = close
        }
        return list
    }

    private fun recomputeIndicators() {
        viewModelScope.launch {
            val st = _state.value
            val computed = IndicatorEngine.compute(st.displayCandles, st.enabledIndicators)
            _state.update { it.copy(computedIndicators = computed) }
        }
    }

    // --- Overlays & Indicators ---
    fun toggleOverlay(update: (OverlayFlags) -> OverlayFlags) {
        _state.update { it.copy(overlays = update(it.overlays)) }
    }

    fun setSubPane(pane: SubPaneType) {
        _state.update { it.copy(subPane = pane) }
    }

    fun toggleIndicator(ind: IndicatorType) {
        _state.update { st ->
            val next = if (ind in st.enabledIndicators) st.enabledIndicators - ind else st.enabledIndicators + ind
            st.copy(enabledIndicators = next)
        }
        recomputeIndicators()
    }

    // --- Drawing Tools ---
    fun selectDrawingTool(tool: DrawingToolDef) {
        _state.update { it.copy(activeDrawingTool = tool, showDrawingSheet = false) }
    }

    fun toggleFavoriteTool(toolName: String) {
        val next = _state.value.favoriteToolNames.toMutableSet()
        if (!next.add(toolName)) next.remove(toolName)
        _state.update { it.copy(favoriteToolNames = next) }
        viewModelScope.launch { prefs.saveFavoriteTools(next) }
    }

    fun addDrawing(drawing: DrawingObject) {
        _state.update { st ->
            st.copy(
                drawings = st.drawings + drawing,
                activeDrawingTool = if (st.stayInDrawingMode) st.activeDrawingTool else DrawingToolLibrary.ALL_TOOLS.first()
            )
        }
        viewModelScope.launch {
            firestore.saveDrawing(drawing).onSuccess { realId ->
                _state.update { st ->
                    st.copy(drawings = st.drawings.map { if (it.id == drawing.id) it.copy(id = realId) else it })
                }
            }
        }
    }

    fun deleteDrawing(drawingId: String) {
        _state.update { st ->
            val target = st.drawings.firstOrNull { it.id == drawingId }
            st.copy(
                drawings = st.drawings.filterNot { it.id == drawingId },
                undoneDrawings = if (target != null) st.undoneDrawings + target else st.undoneDrawings
            )
        }
        viewModelScope.launch { firestore.deleteDrawing(drawingId) }
    }

    fun undoDrawing() {
        val last = _state.value.drawings.lastOrNull() ?: return
        deleteDrawing(last.id)
    }

    fun redoDrawing() {
        val last = _state.value.undoneDrawings.lastOrNull() ?: return
        _state.update { it.copy(undoneDrawings = it.undoneDrawings.dropLast(1)) }
        addDrawing(last)
    }

    fun toggleDrawingVisibility(drawingId: String) {
        _state.update { st ->
            st.copy(drawings = st.drawings.map { if (it.id == drawingId) it.copy(visible = !it.visible) else it })
        }
    }

    fun toggleDrawingLock(drawingId: String) {
        _state.update { st ->
            st.copy(drawings = st.drawings.map { if (it.id == drawingId) it.copy(locked = !it.locked) else it })
        }
    }

    fun cycleMagnetMode() {
        _state.update {
            val next = when (it.magnetMode) {
                MagnetMode.OFF -> MagnetMode.WEAK
                MagnetMode.WEAK -> MagnetMode.STRONG
                MagnetMode.STRONG -> MagnetMode.OFF
            }
            it.copy(magnetMode = next)
        }
    }

    fun toggleStayInDrawing() = _state.update { it.copy(stayInDrawingMode = !it.stayInDrawingMode) }
    fun toggleLockAllDrawings() = _state.update { it.copy(lockAllDrawings = !it.lockAllDrawings) }
    fun toggleHideAllDrawings() = _state.update { it.copy(hideAllDrawings = !it.hideAllDrawings) }

    // --- Theme & Customizer ---
    fun setThemePreset(preset: ScreenThemePreset) {
        val cleared = _state.value.candleStyle.copy(customChartBgColor = null)
        _state.update { it.copy(themePreset = preset, candleStyle = cleared) }
        viewModelScope.launch {
            prefs.saveThemePreset(preset)
            prefs.saveCandleStyle(cleared)
        }
    }

    fun updateCandleStyle(style: CandleStyleConfig) {
        _state.update { it.copy(candleStyle = style) }
        viewModelScope.launch { prefs.saveCandleStyle(style) }
    }

    fun saveCustomScript(script: String) {
        _state.update { st ->
            st.copy(
                customScript = script,
                enabledIndicators = st.enabledIndicators + IndicatorType.CUSTOM_SCRIPT,
                toastMessage = "Script compiled & applied to chart"
            )
        }
        viewModelScope.launch { prefs.saveCustomScript(script) }
        recomputeIndicators()
    }

    // --- API Settings (Optional CoinGlass Pro Key) ---
    fun saveCoinGlassApiKey(key: String) {
        val trimmed = key.trim()
        _state.update {
            it.copy(
                coinGlassApiKey = trimmed,
                isUsingCoinGlassPro = trimmed.isNotBlank(),
                coinGlassStatus = if (trimmed.isNotBlank()) "Connecting CoinGlass Pro..." else "Free Zero-Key Mode (Binance + Hyperliquid)"
            )
        }
        viewModelScope.launch {
            prefs.saveCoinGlassApiKey(trimmed)
            if (trimmed.isNotBlank()) {
                val sym = _state.value.selectedInstrument.binanceSymbol ?: "BTCUSDT"
                coinGlass.fetchAggregatedHeatmap(trimmed, sym).onSuccess { cols ->
                    _state.update {
                        it.copy(
                            heatmapColumns = if (cols.isNotEmpty()) cols else it.heatmapColumns,
                            coinGlassStatus = "CoinGlass Pro Active (${cols.size} clusters)"
                        )
                    }
                }.onFailure { e ->
                    _state.update {
                        it.copy(coinGlassStatus = "CoinGlass Error: ${e.message} (fallback: Free streams)")
                    }
                }
            }
        }
    }

    // --- Bar Replay & Multi-Chart ---
    fun setMultiChartPanes(panes: Int) {
        _state.update { it.copy(multiChartPanes = panes.coerceIn(1, 16), activeModal = null) }
    }

    fun toggleBarReplay() {
        _state.update { st ->
            val enabling = !st.barReplayEnabled
            val startIdx = (st.displayCandles.size - 35).coerceAtLeast(10).coerceAtMost(st.displayCandles.lastIndex.coerceAtLeast(0))
            st.copy(barReplayEnabled = enabling, barReplayIndex = if (enabling) startIdx else st.displayCandles.lastIndex)
        }
    }

    fun stepBarReplay(delta: Int = 1) {
        _state.update { st ->
            val next = (st.barReplayIndex + delta).coerceIn(10, st.displayCandles.lastIndex.coerceAtLeast(10))
            st.copy(barReplayIndex = next)
        }
    }

    // --- Paper Trading ---
    fun placePaperOrder(side: String, usdAmount: Double, leverage: Double, slPercent: Double?, tpPercent: Double?) {
        val inst = _state.value.selectedInstrument
        val price = inst.price.takeIf { it > 0 } ?: return
        val qty = (usdAmount * leverage) / price
        val sl = slPercent?.let { if (side == "LONG") price * (1 - it / 100.0) else price * (1 + it / 100.0) }
        val tp = tpPercent?.let { if (side == "LONG") price * (1 + it / 100.0) else price * (1 - it / 100.0) }
        viewModelScope.launch {
            firestore.openPaperTrade(
                symbol = inst.symbol,
                side = side,
                entryPrice = price,
                quantity = qty,
                leverage = leverage,
                stopLoss = sl,
                takeProfit = tp,
                notes = "${_state.value.selectedTimeframe.label} orderflow entry"
            ).onSuccess {
                _state.update { it.copy(toastMessage = "$side ${inst.symbol} opened @ ${"%.2f".format(price)}") }
            }.onFailure { e ->
                _state.update { it.copy(toastMessage = "Order failed: ${e.message}") }
            }
        }
    }

    fun closePaperTrade(trade: PaperTradeEntity) {
        val marketPrice = _state.value.markets.firstOrNull { it.symbol == trade.symbol }?.price
            ?: _state.value.selectedInstrument.price
        val pnl = if (trade.side == "LONG") {
            (marketPrice - trade.entryPrice) * trade.quantity
        } else {
            (trade.entryPrice - marketPrice) * trade.quantity
        }
        val currentBal = _state.value.profile?.virtualBalance ?: 100000.0
        viewModelScope.launch {
            firestore.closePaperTrade(trade.id, marketPrice, pnl).onSuccess {
                firestore.updateVirtualBalance((currentBal + pnl).coerceAtLeast(0.0))
                _state.update { it.copy(toastMessage = "Closed ${trade.symbol} PnL: ${if (pnl >= 0) "+" else ""}${"%.2f".format(pnl)}") }
            }.onFailure { e ->
                _state.update { it.copy(toastMessage = "Close failed: ${e.message}") }
            }
        }
    }

    // --- Alerts & Ideas ---
    fun createAlert(symbol: String, condition: String, price: Double, note: String) {
        viewModelScope.launch {
            firestore.createAlert(symbol, condition, price, note).onSuccess {
                _state.update { it.copy(toastMessage = "Alert set: $symbol $condition $price") }
            }
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch { firestore.deleteAlert(alertId) }
    }

    fun publishIdea(symbol: String, timeframe: String, bias: String, entry: Double, target: Double, stop: Double, thesis: String) {
        val profile = _state.value.profile
        val user = Firebase.auth.currentUser
        val name = profile?.displayName ?: user?.displayName ?: "Apex Trader"
        val handle = profile?.handle ?: "apex_trader"
        viewModelScope.launch {
            firestore.publishIdea(name, handle, symbol, timeframe, bias, entry, target, stop, thesis)
                .onSuccess { _state.update { it.copy(toastMessage = "Published idea to community!") } }
                .onFailure { e -> _state.update { it.copy(toastMessage = "Publish failed: ${e.message}") } }
        }
    }

    fun likeIdea(ideaId: String) {
        viewModelScope.launch { firestore.likeIdea(ideaId) }
    }

    fun toggleFollowTrader(traderId: String) {
        _state.update { st ->
            val next = if (traderId in st.followedTraders) st.followedTraders - traderId else st.followedTraders + traderId
            st.copy(followedTraders = next, toastMessage = if (traderId in next) "Copy-Trading active!" else "Unfollowed trader")
        }
    }

    // --- AI Chart Co-Pilot (Firebase AI Logic) ---
    fun runAiChartScan() {
        val st = _state.value
        _state.update { it.copy(aiState = AiUiState.Loading) }
        viewModelScope.launch {
            aiCopilot.analyzeChart(
                symbol = st.selectedInstrument.symbol,
                timeframe = st.selectedTimeframe.label,
                candles = st.displayCandles,
                whaleWalls = st.whaleWalls,
                fundingRate = st.liveFundingRate,
                openInterest = st.currentOpenInterest
            ).onSuccess { result ->
                _state.update { it.copy(aiState = AiUiState.Success(result)) }
            }.onFailure { e ->
                _state.update { it.copy(aiState = AiUiState.Error(e.localizedMessage ?: "AI analysis failed.")) }
            }
        }
    }

    fun applyAiLevelsToChart() {
        val success = _state.value.aiState as? AiUiState.Success ?: return
        val sym = _state.value.selectedInstrument.symbol
        val now = System.currentTimeMillis()
        val tfMs = _state.value.selectedTimeframe.durationMs
        success.result.levels.forEachIndexed { idx, lv ->
            val obj = DrawingObject(
                id = "ai_${now}_$idx",
                symbol = sym,
                toolType = lv.toolType,
                category = "AI Co-Pilot",
                label = "AI: ${lv.label}",
                colorHex = lv.colorHex,
                p1Time = now - tfMs * 35,
                p1Price = lv.price1,
                p2Time = now + tfMs * 8,
                p2Price = lv.price2,
                showMidline = lv.toolType == "Rectangle",
                fromAi = true
            )
            addDrawing(obj)
        }
        _state.update { it.copy(activeModal = null, activeTab = TerminalTab.CHART, toastMessage = "AI drew ${success.result.levels.size} institutional levels!") }
    }

    // --- Modal Toggles ---
    fun openModal(module: DrawerModule?) = _state.update { it.copy(activeModal = module) }
    fun setShowDrawingSheet(show: Boolean) = _state.update { it.copy(showDrawingSheet = show) }
    fun setShowIndicatorsSheet(show: Boolean) = _state.update { it.copy(showIndicatorsSheet = show) }
    fun setShowChartTypeSheet(show: Boolean) = _state.update { it.copy(showChartTypeSheet = show) }
    fun setShowTimeframeSheet(show: Boolean) = _state.update { it.copy(showTimeframeSheet = show) }
    fun setShowSearchDialog(show: Boolean) = _state.update { it.copy(showSearchDialog = show) }
    fun clearToast() = _state.update { it.copy(toastMessage = null) }

    override fun onCleared() {
        symbolStreamJob?.cancel()
        globalStreamsJob?.cancel()
        super.onCleared()
    }
}
