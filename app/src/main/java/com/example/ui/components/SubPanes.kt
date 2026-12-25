package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.Candle
import com.example.data.model.ComputedIndicators
import com.example.data.model.LongShortRatioPoint
import com.example.data.model.OpenInterestPoint
import com.example.data.model.SubPaneType
import com.example.ui.theme.LocalApexPalette
import kotlin.math.max

@Composable
fun OrderflowSubPane(
    paneType: SubPaneType,
    candles: List<Candle>,
    indicators: ComputedIndicators,
    oiHist: List<OpenInterestPoint>,
    lsHist: List<LongShortRatioPoint>,
    liveFundingRate: Double,
    modifier: Modifier = Modifier
) {
    if (paneType == SubPaneType.NONE) return
    val palette = LocalApexPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(palette.panelSurface)
            .border(0.5.dp, palette.borderColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(paneType.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
            val statText = when (paneType) {
                SubPaneType.OPEN_INTEREST -> oiHist.lastOrNull()?.let { "${"%.0f".format(it.openInterest)} contracts" } ?: "Loading..."
                SubPaneType.FUNDING -> "${"%.5f".format(liveFundingRate * 100)}%"
                SubPaneType.LONG_SHORT -> lsHist.lastOrNull()?.let { "L/S ${"%.2f".format(it.ratio)}" } ?: "—"
                SubPaneType.RSI -> indicators.rsi.lastOrNull()?.let { "RSI ${"%.1f".format(it)}" } ?: "—"
                SubPaneType.MACD -> indicators.macd.lastOrNull()?.let { "MACD ${"%.2f".format(it)}" } ?: "—"
                SubPaneType.STOCHASTIC -> indicators.stochK.lastOrNull()?.let { "%K ${"%.1f".format(it)}" } ?: "—"
                SubPaneType.CCI -> indicators.cci.lastOrNull()?.let { "CCI ${"%.1f".format(it)}" } ?: "—"
                SubPaneType.ADX -> indicators.adx.lastOrNull()?.let { "ADX ${"%.1f".format(it)}" } ?: "—"
                SubPaneType.CVD -> indicators.cvd.lastOrNull()?.let { "CVD ${"%.0f".format(it)}" } ?: "—"
                SubPaneType.VOLUME -> candles.lastOrNull()?.let { "Vol ${"%.1f".format(it.volume)}" } ?: "—"
                SubPaneType.NONE -> ""
            }
            Text(statText, style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
        }

        Canvas(modifier = Modifier.fillMaxSize().padding(top = 4.dp)) {
            val w = size.width
            val h = size.height
            when (paneType) {
                SubPaneType.VOLUME -> {
                    val slice = candles.takeLast(64)
                    if (slice.isEmpty()) return@Canvas
                    val maxV = slice.maxOf { it.volume }.coerceAtLeast(1.0)
                    val bw = w / slice.size
                    slice.forEachIndexed { i, c ->
                        val bh = ((c.volume / maxV) * h).toFloat().coerceAtLeast(2f)
                        val col = if (c.isBull) palette.bullColor.copy(alpha = 0.7f) else palette.bearColor.copy(alpha = 0.7f)
                        drawRect(col, Offset(i * bw + 1f, h - bh), Size((bw - 2f).coerceAtLeast(1f), bh))
                    }
                }
                SubPaneType.OPEN_INTEREST -> drawLineSeries(oiHist.map { it.openInterest }, palette.accentAmber, w, h)
                SubPaneType.LONG_SHORT -> drawLineSeries(lsHist.map { it.ratio }, palette.accentViolet, w, h)
                SubPaneType.CVD -> drawLineSeries(indicators.cvd.takeLast(80), palette.bullColor, w, h)
                SubPaneType.RSI -> drawLineSeries(indicators.rsi.filterNotNull().takeLast(80), palette.accentViolet, w, h, 0.0, 100.0)
                SubPaneType.MACD -> {
                    drawLineSeries(indicators.macd.filterNotNull().takeLast(80), palette.accentCyan, w, h)
                    drawLineSeries(indicators.macdSignal.filterNotNull().takeLast(80), palette.accentAmber, w, h)
                }
                SubPaneType.STOCHASTIC -> drawLineSeries(indicators.stochK.filterNotNull().takeLast(80), palette.accentAmber, w, h, 0.0, 100.0)
                SubPaneType.CCI -> drawLineSeries(indicators.cci.filterNotNull().takeLast(80), Color(0xFF2EC4B6), w, h)
                SubPaneType.ADX -> drawLineSeries(indicators.adx.filterNotNull().takeLast(80), palette.bearColor, w, h, 0.0, 100.0)
                SubPaneType.FUNDING -> {
                    val col = if (liveFundingRate >= 0) palette.bullColor else palette.bearColor
                    drawRect(col.copy(alpha = 0.45f), Offset(0f, h * 0.4f), Size(w, h * 0.25f))
                }
                SubPaneType.NONE -> Unit
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLineSeries(
    values: List<Double>,
    color: Color,
    w: Float,
    h: Float,
    forcedMin: Double? = null,
    forcedMax: Double? = null
) {
    if (values.size < 2) return
    val minV = forcedMin ?: values.min()
    val maxV = forcedMax ?: values.max()
    val span = max(maxV - minV, 1e-8)
    val path = Path()
    values.forEachIndexed { i, v ->
        val x = (i.toFloat() / (values.size - 1)) * w
        val y = (h - ((v - minV) / span) * h).toFloat().coerceIn(2f, h - 2f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(width = 2.2f))
}
