package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.TerminalUiState
import com.example.ui.components.fmtPrice
import com.example.ui.theme.HeatmapBlue
import com.example.ui.theme.HeatmapCyan
import com.example.ui.theme.HeatmapGreen
import com.example.ui.theme.HeatmapOrange
import com.example.ui.theme.HeatmapRed
import com.example.ui.theme.HeatmapYellow
import com.example.ui.theme.LocalApexPalette

@Composable
fun HeatmapScreen(
    state: TerminalUiState,
    onOpenApiSettings: () -> Unit
) {
    val palette = LocalApexPalette.current
    val latestLs = state.longShortHist.lastOrNull()
    val longPct = ((latestLs?.longAccount ?: 0.52) * 100.0).toFloat()
    val shortPct = 100f - longPct

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chartBackground)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Thermal Liquidation Heatmap", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                    Text(state.coinGlassStatus, style = MaterialTheme.typography.bodySmall, color = palette.accentCyan)
                }
                IconButton(onClick = onOpenApiSettings) {
                    Icon(Icons.Rounded.Key, contentDescription = "CoinGlass Pro API Settings", tint = palette.accentAmber)
                }
            }
        }

        // Key Derivatives KPI Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox("Open Interest", "${"%.0f".format(state.currentOpenInterest)}", palette.accentAmber, Modifier.weight(1f))
                MetricBox("Funding Rate", "${"%.4f".format(state.liveFundingRate * 100)}%", if (state.liveFundingRate >= 0) palette.bullColor else palette.bearColor, Modifier.weight(1f))
                MetricBox("L/S Ratio", "${"%.2f".format(latestLs?.ratio ?: 1.08)}", palette.accentCyan, Modifier.weight(1f))
            }
        }

        // 2D Thermal Liquidity Heatmap Canvas
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.panelSurface,
                border = BorderStroke(1.dp, palette.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${state.selectedInstrument.symbol} Depth Matrix", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(if (state.isUsingCoinGlassPro) "CoinGlass Pro" else "Binance + Hyperliquid", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(Color(0xFF04070D), RoundedCornerShape(10.dp))
                    ) {
                        val cols = state.heatmapColumns
                        if (cols.isEmpty()) return@Canvas
                        val allPrices = cols.flatMap { c -> c.bands.map { it.price } }
                        val minP = allPrices.minOrNull() ?: return@Canvas
                        val maxP = allPrices.maxOrNull() ?: return@Canvas
                        val range = (maxP - minP).coerceAtLeast(1e-8)
                        val cw = size.width / cols.size
                        cols.forEachIndexed { idx, col ->
                            val x = idx * cw
                            col.bands.forEach { b ->
                                val y = (size.height - ((b.price - minP) / range) * size.height).toFloat()
                                val hc = when {
                                    b.intensity < 0.25f -> HeatmapBlue
                                    b.intensity < 0.45f -> HeatmapCyan
                                    b.intensity < 0.65f -> HeatmapGreen
                                    b.intensity < 0.80f -> HeatmapYellow
                                    b.intensity < 0.92f -> HeatmapOrange
                                    else -> HeatmapRed
                                }
                                drawRect(hc.copy(alpha = (0.3f + b.intensity * 0.7f)), Offset(x, y - 4f), Size(cw + 1f, 8f))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // Long/Short ratio bar
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Longs ${"%.1f".format(longPct)}%", style = MaterialTheme.typography.labelSmall, color = palette.bullColor)
                        Text("Shorts ${"%.1f".format(shortPct)}%", style = MaterialTheme.typography.labelSmall, color = palette.bearColor)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lw = size.width * (longPct / 100f).coerceIn(0.1f, 0.9f)
                            drawRect(palette.bullColor, Offset.Zero, Size(lw, size.height))
                            drawRect(palette.bearColor, Offset(lw, 0f), Size(size.width - lw, size.height))
                        }
                    }
                }
            }
        }

        // Whale Limit Order Walls (Binance + Hyperliquid)
        item {
            Text("Resting Whale Limit Walls (>$1M)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        }
        if (state.whaleWalls.isEmpty()) {
            item {
                Text("Scanning Binance & Hyperliquid L2 order books for >$1M walls…", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
        } else {
            items(state.whaleWalls.take(6)) { w ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelSurface,
                    border = BorderStroke(1.dp, (if (w.isBid) palette.accentCyan else palette.accentAmber).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${if (w.isBid) "BID WALL" else "ASK WALL"} • ${w.exchange}", style = MaterialTheme.typography.labelMedium, color = if (w.isBid) palette.accentCyan else palette.accentAmber)
                            Text("Price ${fmtPrice(w.price, state.selectedInstrument.priceDecimals)}", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        }
                        Text("$${"%.2f".format(w.notionalUsd / 1_000_000.0)}M", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }
        }

        // Live Forced Liquidations Stream (!forceOrder@arr)
        item {
            Spacer(Modifier.height(4.dp))
            Text("Live Forced Liquidations (!forceOrder@arr)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        }
        if (state.liquidations.isEmpty()) {
            item {
                Text("Listening for real-time Binance Futures liquidations…", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
        } else {
            items(state.liquidations.take(20), key = { it.id }) { liq ->
                val c = if (liq.isLongLiquidated) palette.bearColor else palette.bullColor
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelSurface,
                    border = BorderStroke(0.5.dp, palette.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${liq.symbol}  ${if (liq.isLongLiquidated) "LONG LIQ" else "SHORT LIQ"}", style = MaterialTheme.typography.labelMedium, color = c)
                        Text("@ ${"%.2f".format(liq.price)}  •  $${"%.0f".format(liq.notionalUsd)}", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val palette = LocalApexPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelSurface,
        border = BorderStroke(1.dp, palette.borderColor),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, color = accent)
        }
    }
}
