package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DefaultTimeframes
import com.example.data.model.DrawerModule
import com.example.data.model.SubPaneType
import com.example.ui.TerminalUiState
import com.example.ui.components.ChartCanvas
import com.example.ui.components.DomLadder
import com.example.ui.components.FloatingFavoritesBar
import com.example.ui.components.OrderflowSubPane
import com.example.ui.components.fmtPrice
import com.example.ui.theme.LocalApexPalette
import kotlin.math.ceil
import kotlin.math.sqrt

@Composable
fun ChartScreen(
    state: TerminalUiState,
    onSelectTimeframe: (com.example.data.model.TimeframeOption) -> Unit,
    onOpenTimeframeSheet: () -> Unit,
    onOpenChartTypeSheet: () -> Unit,
    onOpenIndicatorsSheet: () -> Unit,
    onOpenDrawingSheet: () -> Unit,
    onToggleOverlay: ((com.example.data.model.OverlayFlags) -> com.example.data.model.OverlayFlags) -> Unit,
    onCycleSubPane: () -> Unit,
    onSelectTool: (com.example.data.model.DrawingToolDef) -> Unit,
    onAddDrawing: (com.example.data.model.DrawingObject) -> Unit,
    onQuickTrade: (side: String) -> Unit,
    onToggleReplay: () -> Unit,
    onStepReplay: (Int) -> Unit,
    onOpenAi: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val palette = LocalApexPalette.current
    val candlesForChart = if (state.barReplayEnabled && state.displayCandles.size > 10) {
        state.displayCandles.take(state.barReplayIndex.coerceIn(10, state.displayCandles.size))
    } else state.displayCandles

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chartBackground)
    ) {
        // Instrument Summary & Primary Action Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panelSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .clickable(onClick = onOpenSearch)
                    .padding(end = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        state.selectedInstrument.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Surface(
                        color = if (state.feedBadge.contains("LIVE")) palette.bullColor.copy(alpha = 0.16f) else palette.accentAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            state.feedBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.feedBadge.contains("LIVE")) palette.bullColor else palette.accentAmber,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                val isUp = state.selectedInstrument.changePercent24h >= 0
                Text(
                    "${fmtPrice(state.selectedInstrument.price, state.selectedInstrument.priceDecimals)}  (${if (isUp) "+" else ""}${"%.2f".format(state.selectedInstrument.changePercent24h)}%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isUp) palette.bullColor else palette.bearColor
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenChartTypeSheet, modifier = Modifier.testTag("chart_type_btn")) {
                    Icon(Icons.Rounded.CandlestickChart, contentDescription = "Chart Types (18+)", tint = palette.textPrimary)
                }
                IconButton(onClick = onOpenIndicatorsSheet, modifier = Modifier.testTag("indicators_btn")) {
                    Icon(Icons.Rounded.Functions, contentDescription = "Indicators", tint = palette.accentCyan)
                }
                IconButton(onClick = onOpenAi, modifier = Modifier.testTag("ai_copilot_btn")) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Chart Co-Pilot", tint = palette.accentAmber)
                }
            }
        }

        // Timeframes & Institutional One-Tap Overlays Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panelSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DefaultTimeframes.QUICK_BAR.forEach { tf ->
                val sel = tf.label == state.selectedTimeframe.label
                FilterChip(
                    selected = sel,
                    onClick = { onSelectTimeframe(tf) },
                    label = { Text(tf.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentCyan.copy(alpha = 0.22f),
                        selectedLabelColor = palette.accentCyan
                    )
                )
            }
            FilterChip(
                selected = false,
                onClick = onOpenTimeframeSheet,
                label = { Text("More…", style = MaterialTheme.typography.labelSmall) }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panelSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OverlayPill("Heatmap", state.overlays.showHeatmap) { onToggleOverlay { it.copy(showHeatmap = !it.showHeatmap) } }
            OverlayPill("DOM", state.overlays.showDomLadder) { onToggleOverlay { it.copy(showDomLadder = !it.showDomLadder) } }
            OverlayPill("Whales", state.overlays.showWhaleWalls) { onToggleOverlay { it.copy(showWhaleWalls = !it.showWhaleWalls) } }
            OverlayPill("Footprint", state.overlays.showFootprint) { onToggleOverlay { it.copy(showFootprint = !it.showFootprint) } }
            OverlayPill("TPO", state.overlays.showTpo) { onToggleOverlay { it.copy(showTpo = !it.showTpo) } }
            OverlayPill("Liqs", state.overlays.showLiquidations) { onToggleOverlay { it.copy(showLiquidations = !it.showLiquidations) } }
            OverlayPill("GEX", state.overlays.showOptionsGex) { onToggleOverlay { it.copy(showOptionsGex = !it.showOptionsGex) } }
            OverlayPill("ICT/SMC", state.overlays.showAutoFvg || state.overlays.showAutoOb) {
                onToggleOverlay {
                    val on = !(it.showAutoFvg || it.showAutoOb)
                    it.copy(showAutoFvg = on, showAutoOb = on, showKillzones = on, showSweeps = on)
                }
            }
            FilterChip(
                selected = state.subPane != SubPaneType.NONE,
                onClick = onCycleSubPane,
                label = { Text("Pane: ${state.subPane.label}", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = state.barReplayEnabled,
                onClick = onToggleReplay,
                label = { Text("Replay", style = MaterialTheme.typography.labelSmall) },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(14.dp)) }
            )
        }

        // Bar Replay Bar
        if (state.barReplayEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.accentAmber.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("BAR REPLAY  •  Bar ${state.barReplayIndex}/${state.displayCandles.size}", style = MaterialTheme.typography.labelSmall, color = palette.accentAmber)
                Row {
                    IconButton(onClick = { onStepReplay(-1) }) {
                        Icon(Icons.Rounded.ChevronLeft, "Step Back", tint = palette.accentAmber)
                    }
                    IconButton(onClick = { onStepReplay(1) }) {
                        Icon(Icons.Rounded.ChevronRight, "Step Forward", tint = palette.accentAmber)
                    }
                }
            }
        }

        // Main Chart + Optional DOM Ladder + Draggable Floating Favorites Pill Bar
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.multiChartPanes <= 1) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ChartCanvas(
                        symbol = state.selectedInstrument.symbol,
                        priceDecimals = state.selectedInstrument.priceDecimals,
                        timeframe = state.selectedTimeframe,
                        candles = candlesForChart,
                        chartType = state.selectedChartType,
                        indicators = state.computedIndicators,
                        enabledIndicators = state.enabledIndicators,
                        overlays = state.overlays,
                        heatmapColumns = state.heatmapColumns,
                        whaleWalls = state.whaleWalls,
                        liquidations = state.liquidations,
                        drawings = state.drawings,
                        hideAllDrawings = state.hideAllDrawings,
                        activeTool = state.activeDrawingTool,
                        openTrades = state.paperTrades,
                        candleStyle = state.candleStyle,
                        fundingRate = state.liveFundingRate,
                        openInterest = state.currentOpenInterest,
                        onAddDrawing = onAddDrawing,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.overlays.showDomLadder) {
                        DomLadder(
                            snapshot = state.orderBook,
                            priceDecimals = state.selectedInstrument.priceDecimals,
                            compact = true
                        )
                    }
                }
            } else {
                MultiChartGrid(
                    panes = state.multiChartPanes,
                    state = state,
                    candles = candlesForChart
                )
            }

            // Draggable Floating Favorite Drawing Tools Bar
            FloatingFavoritesBar(
                favoriteNames = state.favoriteToolNames,
                activeTool = state.activeDrawingTool,
                onSelectTool = onSelectTool,
                onOpenAllTools = onOpenDrawingSheet,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 10.dp)
            )
        }

        // Toggleable Bottom Orderflow Sub-Pane
        OrderflowSubPane(
            paneType = state.subPane,
            candles = candlesForChart,
            indicators = state.computedIndicators,
            oiHist = state.openInterestHist,
            lsHist = state.longShortHist,
            liveFundingRate = state.liveFundingRate
        )

        // Compact Paper Execution Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panelSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onQuickTrade("LONG") },
                colors = ButtonDefaults.buttonColors(containerColor = palette.bullColor, contentColor = Color(0xFF04120D)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("quick_long_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("BUY / LONG", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onQuickTrade("SHORT") },
                colors = ButtonDefaults.buttonColors(containerColor = palette.bearColor, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("quick_short_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.TrendingDown, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("SELL / SHORT", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OverlayPill(label: String, active: Boolean, onClick: () -> Unit) {
    val palette = LocalApexPalette.current
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.bullColor.copy(alpha = 0.2f),
            selectedLabelColor = palette.bullColor
        )
    )
}

@Composable
private fun MultiChartGrid(
    panes: Int,
    state: TerminalUiState,
    candles: List<com.example.data.model.Candle>
) {
    val palette = LocalApexPalette.current
    val cols = ceil(sqrt(panes.toDouble())).toInt().coerceIn(1, 4)
    val rows = ceil(panes.toDouble() / cols).toInt()
    val tfs = listOf("1m", "5m", "15m", "1H", "4H", "1D")
    Column(modifier = Modifier.fillMaxSize()) {
        for (r in 0 until rows) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0 until cols) {
                    val idx = r * cols + c
                    if (idx < panes) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(1.dp)
                        ) {
                            ChartCanvas(
                                symbol = state.selectedInstrument.symbol,
                                priceDecimals = state.selectedInstrument.priceDecimals,
                                timeframe = state.selectedTimeframe.copy(label = tfs[idx % tfs.size]),
                                candles = candles,
                                chartType = state.selectedChartType,
                                indicators = state.computedIndicators,
                                enabledIndicators = state.enabledIndicators,
                                overlays = state.overlays.copy(showDomLadder = false),
                                heatmapColumns = state.heatmapColumns,
                                whaleWalls = state.whaleWalls,
                                liquidations = state.liquidations,
                                drawings = emptyList(),
                                hideAllDrawings = true,
                                activeTool = state.activeDrawingTool,
                                openTrades = emptyList(),
                                candleStyle = state.candleStyle,
                                fundingRate = state.liveFundingRate,
                                openInterest = state.currentOpenInterest,
                                onAddDrawing = {}
                            )
                            Surface(
                                color = palette.panelSurface.copy(alpha = 0.8f),
                                border = BorderStroke(0.5.dp, palette.borderColor),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            ) {
                                Text("Pane ${idx + 1} • ${tfs[idx % tfs.size]}", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
