package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.OrderBookSnapshot
import com.example.ui.theme.LocalApexPalette

@Composable
fun DomLadder(
    snapshot: OrderBookSnapshot,
    priceDecimals: Int,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalApexPalette.current
    val asks = snapshot.asks.take(if (compact) 12 else 20).reversed()
    val bids = snapshot.bids.take(if (compact) 12 else 20)
    val maxNotional = ((asks + bids).maxOfOrNull { it.notionalUsd } ?: 1.0).coerceAtLeast(1.0)

    Column(
        modifier = modifier
            .then(if (compact) Modifier.width(126.dp).fillMaxHeight() else Modifier.fillMaxWidth())
            .background(palette.panelSurface)
            .border(0.5.dp, palette.borderColor)
            .padding(6.dp)
    ) {
        Text(
            text = "DOM (${snapshot.source.take(8)})",
            style = MaterialTheme.typography.labelSmall,
            color = palette.accentCyan,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        LazyColumn(modifier = Modifier.weight(1f, fill = compact)) {
            items(asks, key = { "a_${it.price}" }) { lv ->
                DomRow(lv.price, lv.size, lv.notionalUsd / maxNotional, false, priceDecimals)
            }
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.cardSurface)
                        .padding(vertical = 3.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sprd ${fmtPrice(snapshot.spread, priceDecimals)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentAmber
                    )
                }
            }
            items(bids, key = { "b_${it.price}" }) { lv ->
                DomRow(lv.price, lv.size, lv.notionalUsd / maxNotional, true, priceDecimals)
            }
        }
    }
}

@Composable
private fun DomRow(
    price: Double,
    size: Double,
    ratio: Double,
    isBid: Boolean,
    decimals: Int
) {
    val palette = LocalApexPalette.current
    val base = if (isBid) palette.bullColor else palette.bearColor
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(ratio.toFloat().coerceIn(0.05f, 1f))
                .background(base.copy(alpha = 0.22f))
                .padding(vertical = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(fmtPrice(price, decimals), style = MaterialTheme.typography.labelSmall, color = base)
            Text("${"%.2f".format(size)}", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
        }
    }
}
