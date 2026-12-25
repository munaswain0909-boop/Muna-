package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MarketCategory
import com.example.data.model.MarketInstrument
import com.example.ui.TerminalUiState
import com.example.ui.components.fmtPrice
import com.example.ui.theme.LocalApexPalette

@Composable
fun WatchlistScreen(
    state: TerminalUiState,
    onSelectInstrument: (MarketInstrument) -> Unit,
    onPlotFormula: (String) -> Unit
) {
    val palette = LocalApexPalette.current
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<MarketCategory?>(null) }

    val filtered = remember(state.markets, query, selectedCat) {
        state.markets.filter { m ->
            (selectedCat == null || m.category == selectedCat) &&
                (query.isBlank() || m.symbol.contains(query, true) || m.displayName.contains(query, true))
        }
    }
    val looksLikeFormula = query.contains("/") || query.contains("*") || query.contains("-") || query.contains("+")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chartBackground)
            .padding(horizontal = 12.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search pairs or formula (BTCUSDT / ETHUSDT)") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (looksLikeFormula) {
                    IconButton(onClick = { onPlotFormula(query); query = "" }) {
                        Icon(Icons.Rounded.Functions, contentDescription = "Plot formula", tint = palette.accentCyan)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("watchlist_search_input")
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCat == null,
                onClick = { selectedCat = null },
                label = { Text("All") }
            )
            MarketCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat.label) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (looksLikeFormula) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.accentCyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.accentCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlotFormula(query); query = "" }
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Functions, null, tint = palette.accentCyan)
                    Spacer(Modifier.width(10.dp))
                    Text("Plot synthetic formula chart: ${query.uppercase()}", style = MaterialTheme.typography.titleSmall, color = palette.accentCyan)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it.symbol }) { item ->
                WatchlistRow(
                    item = item,
                    selected = item.symbol == state.selectedInstrument.symbol,
                    onClick = { onSelectInstrument(item) }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun WatchlistRow(
    item: MarketInstrument,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalApexPalette.current
    val isUp = item.changePercent24h >= 0
    val changeColor = if (isUp) palette.bullColor else palette.bearColor
    val flashRecent = System.currentTimeMillis() - item.lastTickTimestampMs < 900L
    val tickBg by animateColorAsState(
        targetValue = when {
            flashRecent && item.lastTickDirection > 0 -> palette.bullColor.copy(alpha = 0.16f)
            flashRecent && item.lastTickDirection < 0 -> palette.bearColor.copy(alpha = 0.16f)
            selected -> palette.accentCyan.copy(alpha = 0.10f)
            else -> palette.panelSurface
        },
        animationSpec = tween(220),
        label = "tickFlash"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tickBg,
        border = BorderStroke(1.dp, if (selected) palette.accentCyan else palette.borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("watchlist_item_${item.symbol}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                    if (item.isBinanceLive) {
                        Surface(color = palette.bullColor.copy(alpha = 0.16f), shape = RoundedCornerShape(4.dp)) {
                            Text("LIVE", style = MaterialTheme.typography.labelSmall, color = palette.bullColor, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    } else if (item.formula != null) {
                        Surface(color = palette.accentViolet.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text("FX", style = MaterialTheme.typography.labelSmall, color = palette.accentViolet, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                }
                val volLabel = if (item.volume24hQuote > 0) "Vol $${"%.2f".format(item.volume24hQuote / 1_000_000_000.0)}B" else item.category.label
                Text(volLabel, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }

            SparklineMini(
                values = item.sparkline,
                color = changeColor,
                modifier = Modifier
                    .width(74.dp)
                    .height(28.dp)
                    .padding(horizontal = 6.dp)
            )

            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                Text(
                    text = fmtPrice(item.price, item.priceDecimals),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Surface(
                    color = changeColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${if (isUp) "+" else ""}${"%.2f".format(item.changePercent24h)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = changeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SparklineMini(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.size < 2) {
            drawLine(color.copy(alpha = 0.35f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 2f)
            return@Canvas
        }
        val minV = values.min()
        val maxV = values.max()
        val span = (maxV - minV).coerceAtLeast(1e-8)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (values.size - 1)) * size.width
            val y = (size.height - ((v - minV) / span) * size.height).toFloat()
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.2f))
    }
}
