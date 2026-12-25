package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MarketInstrument
import com.example.ui.TerminalUiState
import com.example.ui.components.fmtPrice
import com.example.ui.theme.LocalApexPalette

@Composable
fun ScreenerIdeasScreen(
    state: TerminalUiState,
    onSelectInstrument: (MarketInstrument) -> Unit,
    onPublishIdea: (symbol: String, tf: String, bias: String, entry: Double, target: Double, stop: Double, thesis: String) -> Unit,
    onLikeIdea: (String) -> Unit
) {
    val palette = LocalApexPalette.current
    var tabIdx by remember { mutableIntStateOf(0) }
    var sortBy by remember { mutableStateOf("VOL") }
    var showPublishDialog by remember { mutableStateOf(false) }

    val sortedMarkets = remember(state.markets, sortBy) {
        when (sortBy) {
            "GAINERS" -> state.markets.sortedByDescending { it.changePercent24h }
            "LOSERS" -> state.markets.sortedBy { it.changePercent24h }
            else -> state.markets.sortedByDescending { it.volume24hQuote }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chartBackground)
    ) {
        TabRow(selectedTabIndex = tabIdx, containerColor = palette.panelSurface) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Market Screener") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Community Ideas (${state.communityIdeas.size})") })
        }

        if (tabIdx == 0) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = sortBy == "VOL", onClick = { sortBy = "VOL" }, label = { Text("Top Volume") })
                    FilterChip(selected = sortBy == "GAINERS", onClick = { sortBy = "GAINERS" }, label = { Text("Gainers") })
                    FilterChip(selected = sortBy == "LOSERS", onClick = { sortBy = "LOSERS" }, label = { Text("Losers") })
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sortedMarkets, key = { it.symbol }) { m ->
                        val up = m.changePercent24h >= 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.panelSurface,
                            border = BorderStroke(1.dp, palette.borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectInstrument(m) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.3f)) {
                                    Text(m.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text("${m.category.label} • Hi ${fmtPrice(m.high24h, m.priceDecimals)}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                }
                                Text(fmtPrice(m.price, m.priceDecimals), style = MaterialTheme.typography.labelLarge, color = palette.textPrimary, modifier = Modifier.weight(0.9f))
                                Text(
                                    "${if (up) "+" else ""}${"%.2f".format(m.changePercent24h)}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (up) palette.bullColor else palette.bearColor
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Published Trade Setups", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    FloatingActionButton(
                        onClick = { showPublishDialog = true },
                        containerColor = palette.accentCyan,
                        modifier = Modifier.testTag("publish_idea_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Publish Idea", tint = palette.chartBackground)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (state.communityIdeas.isEmpty()) {
                    Text("No ideas yet. Tap + to publish your first chart setup to the community!", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.communityIdeas, key = { it.id }) { idea ->
                            val biasColor = when (idea.bias) {
                                "BULLISH" -> palette.bullColor
                                "BEARISH" -> palette.bearColor
                                else -> palette.accentAmber
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.panelSurface,
                                border = BorderStroke(1.dp, palette.borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("${idea.symbol} • ${idea.timeframe}", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                                            Surface(color = biasColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                Text(idea.bias, style = MaterialTheme.typography.labelSmall, color = biasColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                        Text("@${idea.authorHandle}", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(idea.thesis, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "E ${"%.2f".format(idea.entryPrice)}  TP ${"%.2f".format(idea.targetPrice)}  SL ${"%.2f".format(idea.stopLoss)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { onLikeIdea(idea.id) }) {
                                                Icon(Icons.Rounded.ThumbUp, "Like idea", tint = palette.accentCyan, modifier = Modifier.size(18.dp))
                                            }
                                            Text("${idea.likesCount}", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        var thesis by remember { mutableStateOf("") }
        var bias by remember { mutableStateOf("BULLISH") }
        val p = state.selectedInstrument.price.coerceAtLeast(1.0)
        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            containerColor = palette.panelSurface,
            title = { Text("Publish Setup (${state.selectedInstrument.symbol})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("BULLISH", "BEARISH", "NEUTRAL").forEach { b ->
                            FilterChip(selected = bias == b, onClick = { bias = b }, label = { Text(b) })
                        }
                    }
                    OutlinedTextField(
                        value = thesis,
                        onValueChange = { thesis = it },
                        label = { Text("Trade Thesis (min 5 chars)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (thesis.trim().length >= 5) {
                            val tp = if (bias == "BULLISH") p * 1.03 else p * 0.97
                            val sl = if (bias == "BULLISH") p * 0.985 else p * 1.015
                            onPublishIdea(state.selectedInstrument.symbol, state.selectedTimeframe.label, bias, p, tp, sl, thesis.trim())
                            showPublishDialog = false
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = {
                TextButton(onClick = { showPublishDialog = false }) { Text("Cancel") }
            }
        )
    }
}
