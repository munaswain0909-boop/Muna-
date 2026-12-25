package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AiUiState
import com.example.data.model.ChartType
import com.example.data.model.DefaultTimeframes
import com.example.data.model.EconomicEvent
import com.example.data.model.IndicatorType
import com.example.data.model.MarketInstrument
import com.example.data.model.MarketNewsItem
import com.example.data.model.PaperTradeEntity
import com.example.data.model.PriceAlertEntity
import com.example.data.model.TimeframeOption
import com.example.ui.theme.CandleStyleConfig
import com.example.ui.theme.LocalApexPalette
import com.example.ui.theme.ScreenThemePreset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeframePickerSheet(
    current: TimeframeOption,
    onSelect: (TimeframeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var customInput by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("Tick & Timeframe Intervals", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DefaultTimeframes.ALL.forEach { tf ->
                    FilterChip(
                        selected = tf.label == current.label,
                        onClick = { onSelect(tf); onDismiss() },
                        label = { Text(tf.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    placeholder = { Text("Custom (e.g. 7m, 250T)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    val clean = customInput.trim().uppercase()
                    val num = clean.filter { it.isDigit() }.toIntOrNull()
                    if (num != null && num > 0) {
                        val isTick = clean.endsWith("T")
                        onSelect(
                            TimeframeOption(
                                label = if (isTick) "${num}T" else clean.lowercase(),
                                binanceInterval = if (isTick) "1m" else if (clean.endsWith("H")) "1h" else "5m",
                                durationMs = if (isTick) num * 500L else num * 60_000L,
                                isTickBased = isTick,
                                tickCount = if (isTick) num else 0
                            )
                        )
                        onDismiss()
                    }
                }) { Text("Apply") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartTypeSheet(
    current: ChartType,
    onSelect: (ChartType) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(horizontal = 16.dp).heightIn(max = 460.dp)) {
            Text("Chart Types (18)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ChartType.entries) { type ->
                    val sel = type == current
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) palette.accentCyan.copy(alpha = 0.16f) else palette.cardSurface,
                        border = BorderStroke(1.dp, if (sel) palette.accentCyan else palette.borderColor),
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(type); onDismiss() }
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(type.label, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = palette.accentCyan, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndicatorsSheet(
    enabled: Set<IndicatorType>,
    onToggle: (IndicatorType) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(horizontal = 16.dp).heightIn(max = 500.dp)) {
            Text("Technical & Institutional Indicators", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IndicatorType.entries) { ind ->
                    val active = ind in enabled
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.cardSurface,
                        border = BorderStroke(1.dp, if (active) palette.accentCyan else palette.borderColor),
                        modifier = Modifier.fillMaxWidth().clickable { onToggle(ind) }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(ind.label, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(if (ind.isOverlay) "Chart Overlay" else "Sub-Pane Oscillator", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                            }
                            Switch(checked = active, onCheckedChange = { onToggle(ind) })
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
fun ApiSettingsModal(
    currentKey: String,
    statusText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var keyText by remember(currentKey) { mutableStateOf(currentKey) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelSurface,
        icon = { Icon(Icons.Rounded.Key, null, tint = palette.accentAmber) },
        title = { Text("API Settings (Optional Upgrade)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "ApexChart runs 100% FREE out-of-the-box using zero-key Binance Futures + Hyperliquid L1 WebSockets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.bullColor
                )
                Text(
                    "Optionally paste a CoinGlass Pro CG-API-KEY below to upgrade to multi-exchange aggregated liquidation heatmaps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    label = { Text("CG-API-KEY (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("coinglass_api_key_input")
                )
                Text("Status: $statusText", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(keyText); onDismiss() }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (currentKey.isNotBlank()) onSave("")
                onDismiss()
            }) { Text(if (currentKey.isNotBlank()) "Clear Key" else "Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorCustomizerSheet(
    preset: ScreenThemePreset,
    candleStyle: CandleStyleConfig,
    onSelectPreset: (ScreenThemePreset) -> Unit,
    onUpdateStyle: (CandleStyleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var bodyAlpha by remember(candleStyle.bodyAlpha) { mutableFloatStateOf(candleStyle.bodyAlpha) }
    var gridAlpha by remember(candleStyle.gridAlpha) { mutableFloatStateOf(candleStyle.gridAlpha) }
    val bullSwatches = listOf(0xFF00C896L, 0xFF00E5FFL, 0xFF22C55EL, 0xFF3B82F6L)
    val bearSwatches = listOf(0xFFFF4976L, 0xFFFF1744L, 0xFFFF7B00L, 0xFF9D4EDDL)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pixel-Level Screen & Candle Customizer", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ScreenThemePreset.entries.forEach { p ->
                    FilterChip(
                        selected = p == preset,
                        onClick = { onSelectPreset(p) },
                        label = { Text(p.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Text("Bullish Candle Body Color", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                bullSwatches.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .clickable { onUpdateStyle(candleStyle.copy(bullBodyColor = c, bullWickColor = c)) }
                    )
                }
            }
            Text("Bearish Candle Body Color", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                bearSwatches.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .clickable { onUpdateStyle(candleStyle.copy(bearBodyColor = c, bearWickColor = c)) }
                    )
                }
            }
            Text("Candle Body Opacity: ${(bodyAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
            Slider(value = bodyAlpha, onValueChange = { bodyAlpha = it }, valueRange = 0.2f..1f, onValueChangeFinished = {
                onUpdateStyle(candleStyle.copy(bodyAlpha = bodyAlpha))
            })
            Text("Gridline Opacity: ${(gridAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
            Slider(value = gridAlpha, onValueChange = { gridAlpha = it }, valueRange = 0f..0.6f, onValueChangeFinished = {
                onUpdateStyle(candleStyle.copy(gridAlpha = gridAlpha))
            })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Chart Symbol Watermark", color = palette.textPrimary)
                Switch(checked = candleStyle.showWatermark, onCheckedChange = { onUpdateStyle(candleStyle.copy(showWatermark = it)) })
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCopilotSheet(
    symbol: String,
    timeframe: String,
    aiState: AiUiState,
    onRunScan: () -> Unit,
    onApplyToChart: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = palette.accentAmber)
                Text("AI Chart Co-Pilot ($symbol • $timeframe)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            Text(
                "Scans live candles, Open Interest, Funding Rate, and Whale Limit Walls to automatically propose and draw key S/R & Order Blocks.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Button(
                onClick = onRunScan,
                enabled = aiState !is AiUiState.Loading,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_ai_scan_btn")
            ) {
                if (aiState is AiUiState.Loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = palette.chartBackground, strokeWidth = 2.dp)
                } else {
                    Text("Scan Chart & Orderflow")
                }
            }
            when (aiState) {
                is AiUiState.Success -> {
                    val res = aiState.result
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.cardSurface,
                        border = BorderStroke(1.dp, palette.accentCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${res.bias}  •  ${res.confidence}% Confidence", style = MaterialTheme.typography.titleSmall, color = palette.accentCyan, fontWeight = FontWeight.Bold)
                            Text(res.summary, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            res.levels.forEach { lv ->
                                Text("• ${lv.label} (${lv.toolType}): ${"%.2f".format(lv.price1)}", style = MaterialTheme.typography.labelSmall, color = palette.accentAmber)
                            }
                            Button(
                                onClick = onApplyToChart,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.bullColor, contentColor = Color(0xFF04100C)),
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                Text("Draw ${res.levels.size} Levels on Chart")
                            }
                        }
                    }
                }
                is AiUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.bearColor.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = palette.bearColor, modifier = Modifier.padding(10.dp))
                    }
                }
                else -> Unit
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperTradingSheet(
    symbol: String,
    price: Double,
    balance: Double,
    trades: List<PaperTradeEntity>,
    onPlaceOrder: (side: String, usd: Double, lev: Double, slPct: Double?, tpPct: Double?) -> Unit,
    onCloseTrade: (PaperTradeEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var usdStr by remember { mutableStateOf("1000") }
    var levStr by remember { mutableStateOf("10") }
    val openTrades = trades.filter { it.status == "OPEN" }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp).heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Paper Trading • Balance $${"%.2f".format(balance)}", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = usdStr, onValueChange = { usdStr = it }, label = { Text("Margin USD") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = levStr, onValueChange = { levStr = it }, label = { Text("Leverage x") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onPlaceOrder("LONG", usdStr.toDoubleOrNull() ?: 1000.0, levStr.toDoubleOrNull() ?: 10.0, 1.5, 3.0) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.bullColor, contentColor = Color(0xFF04100C)),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("LONG $symbol") }
                Button(
                    onClick = { onPlaceOrder("SHORT", usdStr.toDoubleOrNull() ?: 1000.0, levStr.toDoubleOrNull() ?: 10.0, 1.5, 3.0) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.bearColor, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("SHORT $symbol") }
            }
            Text("Open Positions (${openTrades.size})", style = MaterialTheme.typography.titleSmall, color = palette.textMuted)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(openTrades, key = { it.id }) { t ->
                    val upnl = if (t.side == "LONG") (price - t.entryPrice) * t.quantity else (t.entryPrice - price) * t.quantity
                    Surface(shape = RoundedCornerShape(10.dp), color = palette.cardSurface, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("${t.side} ${t.symbol} ${t.leverage.toInt()}x", style = MaterialTheme.typography.labelLarge, color = if (t.side == "LONG") palette.bullColor else palette.bearColor)
                                Text("Entry ${"%.2f".format(t.entryPrice)}  •  uPnL ${if (upnl >= 0) "+" else ""}${"%.2f".format(upnl)}", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                            }
                            OutlinedButton(onClick = { onCloseTrade(t) }) { Text("Close") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsSheet(
    symbol: String,
    currentPrice: Double,
    alerts: List<PriceAlertEntity>,
    onCreate: (String, String, Double, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var target by remember(currentPrice) { mutableStateOf("%.2f".format(currentPrice * 1.01)) }
    var cond by remember { mutableStateOf("ABOVE") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp).heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Alerts Manager ($symbol)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ABOVE", "BELOW", "LIQ_WALL").forEach { c ->
                    FilterChip(selected = cond == c, onClick = { cond = c }, label = { Text(c) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Trigger Price") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    val p = target.toDoubleOrNull() ?: return@Button
                    onCreate(symbol, cond, p, "$cond $symbol")
                }) { Text("Add") }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(alerts, key = { it.id }) { a ->
                    Surface(shape = RoundedCornerShape(10.dp), color = palette.cardSurface, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${a.symbol} ${a.condition} ${"%.2f".format(a.targetPrice)}", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                            IconButton(onClick = { onDelete(a.id) }) { Icon(Icons.Rounded.DeleteOutline, "Delete alert", tint = palette.bearColor) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptEditorSheet(
    script: String,
    onSaveAndApply: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var code by remember(script) { mutableStateOf(script) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Custom Pine / JS Script Editor", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            OutlinedTextField(value = code, onValueChange = { code = it }, minLines = 6, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onSaveAndApply(code); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Text("Compile & Add to Chart")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MultiChartSheet(
    current: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Multi-Chart Split Layout (1–16 Panes)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 4, 6, 9, 12, 16).forEach { count ->
                    FilterChip(selected = current == count, onClick = { onSelect(count); onDismiss() }, label = { Text("$count Pane${if (count > 1) "s" else ""}") })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EconomicCalendarSheet(events: List<EconomicEvent>, onDismiss: () -> Unit) {
    val palette = LocalApexPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp).heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Economic Calendar", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(events, key = { it.id }) { ev ->
                    val impCol = if (ev.impact == "HIGH") palette.bearColor else palette.accentAmber
                    Surface(shape = RoundedCornerShape(10.dp), color = palette.cardSurface, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${ev.timeUtc} • ${ev.currency}", style = MaterialTheme.typography.labelSmall, color = impCol)
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            }
                            Text("F: ${ev.forecast}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveNewsSheet(news: List<MarketNewsItem>, onDismiss: () -> Unit) {
    val palette = LocalApexPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panelSurface) {
        Column(Modifier.padding(16.dp).heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Live Market Wire", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(news, key = { it.id }) { item ->
                    val c = if (item.sentiment == "BULL") palette.bullColor else palette.textMuted
                    Surface(shape = RoundedCornerShape(10.dp), color = palette.cardSurface, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text("${item.source} • ${item.timeAgo} • ${item.tag}", style = MaterialTheme.typography.labelSmall, color = c)
                            Spacer(Modifier.height(2.dp))
                            Text(item.headline, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchFormulaDialog(
    markets: List<MarketInstrument>,
    onSelect: (MarketInstrument) -> Unit,
    onPlotFormula: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalApexPalette.current
    var q by remember { mutableStateOf("") }
    val filtered = markets.filter { q.isBlank() || it.symbol.contains(q, true) || it.displayName.contains(q, true) }
    val isFormula = q.contains("/") || q.contains("*") || q.contains("-") || q.contains("+")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelSurface,
        title = { Text("Quick Search & Formula") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("BTCUSDT or BTCUSDT / ETHUSDT") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isFormula) {
                    Button(onClick = { onPlotFormula(q); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Plot Formula: ${q.uppercase()}")
                    }
                }
                LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered.take(12), key = { it.symbol }) { m ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.cardSurface,
                            modifier = Modifier.fillMaxWidth().clickable { onSelect(m); onDismiss() }
                        ) {
                            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(fmtPrice(m.price, m.priceDecimals), style = MaterialTheme.typography.labelMedium, color = palette.accentCyan)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
