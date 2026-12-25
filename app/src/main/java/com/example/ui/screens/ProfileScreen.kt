package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CopyTrader
import com.example.ui.TerminalUiState
import com.example.ui.theme.LocalApexPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    state: TerminalUiState,
    copyTraders: List<CopyTrader>,
    onToggleFollow: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val palette = LocalApexPalette.current
    val avatarPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_trader_avatar_1798208639813) else null
    val balance = state.profile?.virtualBalance ?: 100000.0
    val closedTrades = state.paperTrades.filter { it.status == "CLOSED" }
    val totalPnl = closedTrades.sumOf { it.realizedPnl }
    val wins = closedTrades.count { it.realizedPnl > 0 }
    val winRate = if (closedTrades.isNotEmpty()) wins * 100.0 / closedTrades.size else 0.0

    // Group P&L by yyyy-MM-dd for automated calendar
    val pnlByDay = closedTrades.groupBy { it.dayKey }.mapValues { (_, list) -> list.sumOf { it.realizedPnl } }
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.US).format(Date())
    val cal = Calendar.getInstance()
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val ymPrefix = SimpleDateFormat("yyyy-MM-", Locale.US).format(Date())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chartBackground)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.panelSurface,
                border = BorderStroke(1.dp, palette.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = R.drawable.img_trader_avatar_1798208639813,
                        contentDescription = "Trader avatar",
                        placeholder = avatarPreview,
                        error = avatarPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.profile?.displayName ?: "Apex Trader", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("/u/${state.profile?.handle ?: "apex_trader"}", style = MaterialTheme.typography.labelMedium, color = palette.accentCyan)
                        Text(state.profile?.bio ?: "Institutional Orderflow & SMC", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Paper Portfolio KPIs
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Paper Equity", "$${"%.0f".format(balance)}", palette.textPrimary, Modifier.weight(1f))
                StatCard("Realized P&L", "${if (totalPnl >= 0) "+" else ""}$${"%.0f".format(totalPnl)}", if (totalPnl >= 0) palette.bullColor else palette.bearColor, Modifier.weight(1f))
                StatCard("Win Rate", "${"%.0f".format(winRate)}%", palette.accentCyan, Modifier.weight(1f))
            }
        }

        // Automated Monthly Green/Red P&L Trading Journal Calendar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.panelSurface,
                border = BorderStroke(1.dp, palette.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("P&L Trading Journal • $monthLabel", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    val rows = (1..daysInMonth).chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                week.forEach { day ->
                                    val key = "$ymPrefix${"%02d".format(day)}"
                                    val dayPnl = pnlByDay[key]
                                    val bg = when {
                                        dayPnl == null -> palette.cardSurface
                                        dayPnl > 0 -> palette.bullColor.copy(alpha = 0.25f)
                                        dayPnl < 0 -> palette.bearColor.copy(alpha = 0.25f)
                                        else -> palette.cardSurface
                                    }
                                    val fg = when {
                                        dayPnl == null -> palette.textMuted
                                        dayPnl > 0 -> palette.bullColor
                                        else -> palette.bearColor
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .background(bg, RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("$day", style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
                                            if (dayPnl != null) {
                                                Text("${if (dayPnl >= 0) "+" else ""}${"%.0f".format(dayPnl)}", style = MaterialTheme.typography.labelSmall, color = fg)
                                            }
                                        }
                                    }
                                }
                                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }

        // Copy-Trading Leaderboard
        item {
            Text("Institutional Copy-Trading", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        }
        items(copyTraders, key = { it.id }) { trader ->
            val following = trader.id in state.followedTraders
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.panelSurface,
                border = BorderStroke(1.dp, palette.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${trader.name} (${trader.handle})", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text("30D +${trader.roi30d}%  •  WR ${trader.winRate}%  •  DD ${trader.drawdown}%", style = MaterialTheme.typography.labelSmall, color = palette.bullColor)
                    }
                    Button(
                        onClick = { onToggleFollow(trader.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (following) palette.cardSurface else palette.accentCyan,
                            contentColor = if (following) palette.accentCyan else palette.chartBackground
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (following) "Copying" else "Copy")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatCard(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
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
            Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}
