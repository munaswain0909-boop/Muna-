package com.example.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Candle
import com.example.data.model.ChartType
import com.example.data.model.ComputedIndicators
import com.example.data.model.DrawingObject
import com.example.data.model.DrawingToolDef
import com.example.data.model.HeatmapColumn
import com.example.data.model.IndicatorType
import com.example.data.model.LiquidationEvent
import com.example.data.model.OverlayFlags
import com.example.data.model.PaperTradeEntity
import com.example.data.model.TimeframeOption
import com.example.data.model.WhaleWall
import com.example.ui.theme.CandleStyleConfig
import com.example.ui.theme.HeatmapBlue
import com.example.ui.theme.HeatmapCyan
import com.example.ui.theme.HeatmapGreen
import com.example.ui.theme.HeatmapOrange
import com.example.ui.theme.HeatmapRed
import com.example.ui.theme.HeatmapYellow
import com.example.ui.theme.LocalApexPalette
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ChartCanvas(
    symbol: String,
    priceDecimals: Int,
    timeframe: TimeframeOption,
    candles: List<Candle>,
    chartType: ChartType,
    indicators: ComputedIndicators,
    enabledIndicators: Set<IndicatorType>,
    overlays: OverlayFlags,
    heatmapColumns: List<HeatmapColumn>,
    whaleWalls: List<WhaleWall>,
    liquidations: List<LiquidationEvent>,
    drawings: List<DrawingObject>,
    hideAllDrawings: Boolean,
    activeTool: DrawingToolDef,
    openTrades: List<PaperTradeEntity>,
    candleStyle: CandleStyleConfig,
    fundingRate: Double,
    openInterest: Double,
    onAddDrawing: (DrawingObject) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalApexPalette.current
    var visibleCount by remember { mutableFloatStateOf(64f) }
    var panOffsetBars by remember { mutableFloatStateOf(0f) }
    var crosshairOffset by remember { mutableStateOf<Offset?>(null) }
    var pendingAnchor by remember { mutableStateOf<Pair<Long, Double>?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // 120 FPS smooth frame clock for live countdown timer & subtle live pulse
    LaunchedEffect(Unit) {
        while (isActive) {
            withFrameNanos {
                val curr = System.currentTimeMillis()
                if (curr - nowMs >= 250L) nowMs = curr
            }
        }
    }

    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 24f
        }
    }
    val smallPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 20f
        }
    }

    val symbolDrawings = remember(drawings, symbol, hideAllDrawings) {
        if (hideAllDrawings) emptyList() else drawings.filter { it.symbol == symbol && it.visible }
    }
    val symbolTrades = remember(openTrades, symbol) {
        openTrades.filter { it.symbol == symbol && it.status == "OPEN" }
    }

    val bullBody = Color(candleStyle.bullBodyColor).copy(alpha = candleStyle.bodyAlpha)
    val bearBody = Color(candleStyle.bearBodyColor).copy(alpha = candleStyle.bodyAlpha)
    val bullWick = Color(candleStyle.bullWickColor).copy(alpha = candleStyle.wickAlpha)
    val bearWick = Color(candleStyle.bearWickColor).copy(alpha = candleStyle.wickAlpha)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.chartBackground)
            .testTag("chart_canvas_container")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(candles.size) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom != 1f) {
                            visibleCount = (visibleCount / zoom).coerceIn(14f, 220f)
                        }
                        if (pan.x != 0f) {
                            val barWidth = (size.width - 140f) / visibleCount.coerceAtLeast(1f)
                            val deltaBars = pan.x / barWidth.coerceAtLeast(1f)
                            panOffsetBars = (panOffsetBars + deltaBars).coerceIn(0f, (candles.size - 12).coerceAtLeast(0).toFloat())
                        }
                    }
                }
                .pointerInput(candles, activeTool, visibleCount, panOffsetBars) {
                    detectTapGestures { pos ->
                        if (candles.isEmpty()) return@detectTapGestures
                        val priceAxisW = 136f
                        val chartW = (size.width - priceAxisW).coerceAtLeast(1f)
                        val chartH = (size.height - 40f).coerceAtLeast(1f)
                        val count = visibleCount.toInt().coerceIn(10, candles.size)
                        val endIdx = (candles.size - panOffsetBars.roundToInt()).coerceIn(count, candles.size)
                        val startIdx = (endIdx - count).coerceAtLeast(0)
                        val slice = candles.subList(startIdx, endIdx)
                        val rawHi = slice.maxOf { it.high }
                        val rawLo = slice.minOf { it.low }
                        val pad = ((rawHi - rawLo) * 0.12).coerceAtLeast(rawHi * 0.001)
                        val maxP = rawHi + pad
                        val minP = rawLo - pad
                        val priceAtY = maxP - (pos.y / chartH).coerceIn(0f, 1f) * (maxP - minP)
                        val barIdx = ((pos.x / chartW) * slice.size).toInt().coerceIn(0, slice.lastIndex)
                        val timeAtX = slice[barIdx].openTimeMs

                        if (activeTool.name in listOf("Crosshair", "Dot", "Arrow", "Eraser")) {
                            crosshairOffset = if (crosshairOffset == null) pos else null
                        } else if (!activeTool.requiresTwoPoints) {
                            onAddDrawing(
                                DrawingObject(
                                    id = "local_${System.currentTimeMillis()}",
                                    symbol = symbol,
                                    toolType = activeTool.name,
                                    category = activeTool.category.title,
                                    label = activeTool.name,
                                    colorHex = activeTool.defaultColorHex,
                                    p1Time = timeAtX,
                                    p1Price = priceAtY,
                                    p2Time = timeAtX + timeframe.durationMs * 10,
                                    p2Price = priceAtY
                                )
                            )
                            pendingAnchor = null
                        } else {
                            val first = pendingAnchor
                            if (first == null) {
                                pendingAnchor = timeAtX to priceAtY
                            } else {
                                onAddDrawing(
                                    DrawingObject(
                                        id = "local_${System.currentTimeMillis()}",
                                        symbol = symbol,
                                        toolType = activeTool.name,
                                        category = activeTool.category.title,
                                        label = activeTool.name,
                                        colorHex = activeTool.defaultColorHex,
                                        p1Time = first.first,
                                        p1Price = first.second,
                                        p2Time = timeAtX,
                                        p2Price = priceAtY,
                                        showMidline = activeTool.name.contains("Rectangle") || activeTool.name.contains("Order Block")
                                    )
                                )
                                pendingAnchor = null
                            }
                        }
                    }
                }
        ) {
            if (candles.isEmpty()) return@Canvas
            val priceAxisW = 136f
            val chartW = (size.width - priceAxisW).coerceAtLeast(10f)
            val chartH = (size.height - 36f).coerceAtLeast(10f)
            val count = visibleCount.toInt().coerceIn(10, candles.size)
            val endIdx = (candles.size - panOffsetBars.roundToInt()).coerceIn(count, candles.size)
            val startIdx = (endIdx - count).coerceAtLeast(0)
            val slice = candles.subList(startIdx, endIdx)
            val stepX = chartW / slice.size.toFloat()

            val rawHi = slice.maxOf { it.high }
            val rawLo = slice.minOf { it.low }
            val pad = ((rawHi - rawLo) * 0.12).coerceAtLeast(rawHi * 0.001)
            val maxP = rawHi + pad
            val minP = rawLo - pad
            val rangeP = (maxP - minP).coerceAtLeast(1e-8)
            fun priceToY(p: Double): Float = (((maxP - p) / rangeP) * chartH).toFloat()

            // 1. Watermark
            if (candleStyle.showWatermark) {
                drawIntoCanvas { canvas ->
                    val wp = Paint().apply {
                        isAntiAlias = true
                        color = palette.textPrimary.copy(alpha = 0.055f).toArgb()
                        textSize = 96f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.nativeCanvas.drawText(symbol, chartW / 2f, chartH / 2f, wp)
                }
            }

            // 2. ICT Killzone session bands (Asian / London / NY)
            if (overlays.showKillzones) {
                val kzW = chartW / 6f
                drawRect(Color(0x1100E5FF), Offset(chartW * 0.08f, 0f), Size(kzW, chartH))
                drawRect(Color(0x1100C896), Offset(chartW * 0.40f, 0f), Size(kzW * 1.1f, chartH))
                drawRect(Color(0x11FFB300), Offset(chartW * 0.72f, 0f), Size(kzW, chartH))
            }

            // 3. 2D Bookmap Thermal Liquidation Heatmap (Blue -> Green -> Yellow -> Bright Red)
            if (overlays.showHeatmap && heatmapColumns.isNotEmpty()) {
                val colW = chartW / heatmapColumns.size.coerceAtLeast(1)
                heatmapColumns.forEachIndexed { cIdx, col ->
                    val x = cIdx * colW
                    col.bands.forEach { band ->
                        val y = priceToY(band.price)
                        if (y in 0f..chartH) {
                            val heatColor = thermalColor(band.intensity)
                            drawRect(
                                color = heatColor.copy(alpha = (0.14f + band.intensity * 0.44f).coerceAtMost(0.58f)),
                                topLeft = Offset(x, y - 3.5f),
                                size = Size(colW + 1.5f, 7f)
                            )
                        }
                    }
                }
            }

            // 4. Gridlines
            val gridLines = 6
            val gridCol = palette.borderColor.copy(alpha = candleStyle.gridAlpha.coerceIn(0f, 0.8f))
            textPaint.color = palette.textMuted.toArgb()
            smallPaint.color = palette.textMuted.toArgb()
            for (g in 0..gridLines) {
                val y = (chartH / gridLines) * g
                drawLine(gridCol, Offset(0f, y), Offset(chartW, y), strokeWidth = 1f)
                val pVal = maxP - (rangeP / gridLines) * g
                drawIntoCanvas { c ->
                    c.nativeCanvas.drawText(fmtPrice(pVal, priceDecimals), chartW + 8f, y + 8f, textPaint)
                }
            }

            // 5. VPVR histogram on left side
            if (IndicatorType.VPVR in enabledIndicators && indicators.vpvr.isNotEmpty()) {
                val maxV = indicators.vpvr.maxOf { it.buyVolume + it.sellVolume }.coerceAtLeast(1.0)
                indicators.vpvr.forEach { b ->
                    val y = priceToY(b.price)
                    val totalW = (((b.buyVolume + b.sellVolume) / maxV) * (chartW * 0.22f)).toFloat()
                    val col = when {
                        b.isPoc -> Color(0x99FF1744)
                        b.isValueArea -> palette.accentCyan.copy(alpha = 0.26f)
                        else -> palette.textMuted.copy(alpha = 0.16f)
                    }
                    drawRect(col, Offset(0f, y - 3f), Size(totalW, 6f))
                    if (b.isPoc) {
                        drawLine(
                            Color(0xAAFF1744),
                            Offset(0f, y),
                            Offset(chartW, y),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }
                }
            }

            // 6. Auto FVG & Order Blocks (ICT/SMC)
            if (overlays.showAutoFvg) {
                indicators.fvgZones.forEach { z ->
                    val x1 = ((z.startIdx - startIdx).coerceAtLeast(0)) * stepX
                    val yTop = priceToY(z.top).coerceIn(0f, chartH)
                    val yBot = priceToY(z.bottom).coerceIn(0f, chartH)
                    val h = (yBot - yTop).coerceAtLeast(4f)
                    val c = if (z.isBullish) palette.bullColor.copy(alpha = 0.14f) else palette.bearColor.copy(alpha = 0.14f)
                    drawRect(c, Offset(x1, yTop), Size((chartW - x1).coerceAtLeast(0f), h))
                }
            }
            if (overlays.showAutoOb) {
                indicators.orderBlocks.forEach { z ->
                    val x1 = ((z.startIdx - startIdx).coerceAtLeast(0)) * stepX
                    val yTop = priceToY(z.top).coerceIn(0f, chartH)
                    val yBot = priceToY(z.bottom).coerceIn(0f, chartH)
                    val h = (yBot - yTop).coerceAtLeast(6f)
                    val base = if (z.isBullish) palette.bullColor else palette.bearColor
                    drawRect(base.copy(alpha = 0.16f), Offset(x1, yTop), Size((chartW - x1).coerceAtLeast(0f), h))
                    val midY = yTop + h / 2f
                    drawLine(base.copy(alpha = 0.6f), Offset(x1, midY), Offset(chartW, midY), 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }
            }

            // 7. Whale Limit Order Walls (>$1M)
            if (overlays.showWhaleWalls) {
                whaleWalls.forEach { wall ->
                    val y = priceToY(wall.price)
                    if (y in 0f..chartH) {
                        val wc = if (wall.isBid) palette.accentCyan else palette.accentAmber
                        drawLine(wc.copy(alpha = 0.25f), Offset(0f, y), Offset(chartW, y), strokeWidth = 6f)
                        drawLine(wc.copy(alpha = 0.9f), Offset(0f, y), Offset(chartW, y), strokeWidth = 1.6f)
                        drawIntoCanvas { c ->
                            smallPaint.color = wc.toArgb()
                            c.nativeCanvas.drawText(
                                "${wall.exchange.take(2)} $${"%.1f".format(wall.notionalUsd / 1_000_000.0)}M",
                                10f,
                                (y - 6f).coerceAtLeast(18f),
                                smallPaint
                            )
                        }
                    }
                }
            }

            // 8. Options GEX / Max Pain
            if (overlays.showOptionsGex && indicators.gexLevels != null) {
                val g = indicators.gexLevels
                listOf(
                    Triple(g.callWall, "Call Wall", Color(0xFF00E676)),
                    Triple(g.putWall, "Put Wall", Color(0xFFFF5252)),
                    Triple(g.maxPain, "Max Pain", Color(0xFFFFD60A)),
                    Triple(g.zeroGamma, "Zero GEX", Color(0xFF9D4EDD))
                ).forEach { (p, label, col) ->
                    val y = priceToY(p)
                    if (y in 0f..chartH) {
                        drawLine(col.copy(alpha = 0.8f), Offset(0f, y), Offset(chartW, y), 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f)))
                        drawIntoCanvas { c ->
                            smallPaint.color = col.toArgb()
                            c.nativeCanvas.drawText(label, chartW - 95f, y - 5f, smallPaint)
                        }
                    }
                }
            }

            // 9. Ichimoku Cloud
            if (IndicatorType.ICHIMOKU in enabledIndicators && indicators.ichimokuSpanA.size == candles.size) {
                val cloudPath = Path()
                var started = false
                for (i in slice.indices) {
                    val v = indicators.ichimokuSpanA[startIdx + i] ?: continue
                    val x = i * stepX + stepX / 2f
                    val y = priceToY(v)
                    if (!started) {
                        cloudPath.moveTo(x, y)
                        started = true
                    } else cloudPath.lineTo(x, y)
                }
                for (i in slice.indices.reversed()) {
                    val v = indicators.ichimokuSpanB[startIdx + i] ?: continue
                    cloudPath.lineTo(i * stepX + stepX / 2f, priceToY(v))
                }
                if (started) {
                    cloudPath.close()
                    drawPath(cloudPath, palette.bullColor.copy(alpha = 0.12f))
                }
            }

            // 10. Candles / 18+ Chart Types
            when (chartType) {
                ChartType.LINE, ChartType.LINE_MARKERS, ChartType.STEP_LINE, ChartType.AREA, ChartType.HLC_AREA, ChartType.BASELINE -> {
                    val path = Path()
                    val fillPath = Path()
                    slice.forEachIndexed { idx, c ->
                        val x = idx * stepX + stepX / 2f
                        val y = priceToY(c.close)
                        if (idx == 0) {
                            path.moveTo(x, y)
                            fillPath.moveTo(x, chartH)
                            fillPath.lineTo(x, y)
                        } else if (chartType == ChartType.STEP_LINE) {
                            val prevY = priceToY(slice[idx - 1].close)
                            path.lineTo(x, prevY)
                            path.lineTo(x, y)
                            fillPath.lineTo(x, prevY)
                            fillPath.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        if (chartType == ChartType.LINE_MARKERS) {
                            drawCircle(palette.accentCyan, 4f, Offset(x, y))
                        }
                    }
                    val lineCol = if (chartType == ChartType.BASELINE && slice.last().close < slice.first().close) palette.bearColor else palette.accentCyan
                    if (chartType == ChartType.AREA || chartType == ChartType.HLC_AREA || chartType == ChartType.BASELINE) {
                        fillPath.lineTo((slice.size - 1) * stepX + stepX / 2f, chartH)
                        fillPath.close()
                        drawPath(fillPath, Brush.verticalGradient(listOf(lineCol.copy(alpha = 0.35f), Color.Transparent), 0f, chartH))
                    }
                    drawPath(path, lineCol, style = Stroke(width = 3f))
                }
                else -> {
                    val bodyW = (stepX * 0.68f).coerceAtLeast(2.5f)
                    slice.forEachIndexed { idx, c ->
                        val cx = idx * stepX + stepX / 2f
                        val yO = priceToY(c.open)
                        val yC = priceToY(c.close)
                        val yH = priceToY(c.high)
                        val yL = priceToY(c.low)
                        val isBull = c.isBull
                        val bc = if (isBull) bullBody else bearBody
                        val wc = if (isBull) bullWick else bearWick

                        when (chartType) {
                            ChartType.OHLC_BARS -> {
                                drawLine(bc, Offset(cx, yH), Offset(cx, yL), 2.2f)
                                drawLine(bc, Offset(cx - bodyW / 2f, yO), Offset(cx, yO), 2.2f)
                                drawLine(bc, Offset(cx, yC), Offset(cx + bodyW / 2f, yC), 2.2f)
                            }
                            ChartType.COLUMNS -> {
                                val top = min(yO, yC)
                                drawRect(bc, Offset(cx - bodyW / 2f, top), Size(bodyW, (chartH - top).coerceAtLeast(2f)))
                            }
                            ChartType.HIGH_LOW -> {
                                drawLine(bc, Offset(cx, yH), Offset(cx, yL), bodyW.coerceAtMost(6f))
                            }
                            ChartType.HOLLOW_CANDLES -> {
                                drawLine(wc, Offset(cx, yH), Offset(cx, yL), 1.8f)
                                val top = min(yO, yC)
                                val h = abs(yC - yO).coerceAtLeast(2f)
                                if (isBull) {
                                    drawRect(bc, Offset(cx - bodyW / 2f, top), Size(bodyW, h), style = Stroke(width = 2f))
                                } else {
                                    drawRect(bc, Offset(cx - bodyW / 2f, top), Size(bodyW, h))
                                }
                            }
                            else -> {
                                drawLine(wc, Offset(cx, yH), Offset(cx, yL), 1.9f)
                                val top = min(yO, yC)
                                val h = abs(yC - yO).coerceAtLeast(2.2f)
                                drawRect(bc, Offset(cx - bodyW / 2f, top), Size(bodyW, h))

                                // Footprint bid/ask internal delta boxes
                                if (chartType == ChartType.FOOTPRINT || (overlays.showFootprint && stepX > 26f)) {
                                    c.footprint.values.take(6).forEach { cell ->
                                        val fy = priceToY(cell.price)
                                        val fc = when {
                                            cell.isBullImbalance -> Color(0xCC00E676)
                                            cell.isBearImbalance -> Color(0xCCFF1744)
                                            cell.delta >= 0 -> palette.bullColor.copy(alpha = 0.35f)
                                            else -> palette.bearColor.copy(alpha = 0.35f)
                                        }
                                        drawRect(fc, Offset(cx - stepX * 0.44f, fy - 5f), Size(stepX * 0.88f, 10f))
                                        if (stepX > 36f) {
                                            drawIntoCanvas { cv ->
                                                smallPaint.color = Color.White.toArgb()
                                                cv.nativeCanvas.drawText("${"%.0f".format(cell.bidVol)}x${"%.0f".format(cell.askVol)}", cx - stepX * 0.4f, fy + 4f, smallPaint)
                                            }
                                        }
                                    }
                                }

                                // TPO letters
                                if (chartType == ChartType.TPO_PROFILE || overlays.showTpo) {
                                    val letter = ('A' + (idx % 20)).toString()
                                    drawIntoCanvas { cv ->
                                        smallPaint.color = palette.accentCyan.toArgb()
                                        cv.nativeCanvas.drawText(letter, cx - 5f, yH - 4f, smallPaint)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 11. Liquidity Sweep markers
            if (overlays.showSweeps) {
                indicators.sweeps.forEach { (idx, isHigh) ->
                    if (idx in startIdx until endIdx) {
                        val cx = (idx - startIdx) * stepX + stepX / 2f
                        val y = if (isHigh) priceToY(candles[idx].high) - 10f else priceToY(candles[idx].low) + 10f
                        drawCircle(if (isHigh) palette.bearColor else palette.bullColor, 5f, Offset(cx, y))
                    }
                }
            }

            // 12. Indicator Line Overlays
            indicators.lineSeries.forEach { (type, values) ->
                if (values.size == candles.size) {
                    val col = Color(android.graphics.Color.parseColor(type.defaultColorHex))
                    val path = Path()
                    var started = false
                    for (i in slice.indices) {
                        val v = values[startIdx + i] ?: continue
                        val x = i * stepX + stepX / 2f
                        val y = priceToY(v)
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else path.lineTo(x, y)
                    }
                    if (started) drawPath(path, col, style = Stroke(width = 2.1f))
                }
            }
            if (IndicatorType.BOLLINGER in enabledIndicators && indicators.bbUpper.size == candles.size) {
                listOf(indicators.bbUpper, indicators.bbLower).forEach { band ->
                    val path = Path()
                    var started = false
                    for (i in slice.indices) {
                        val v = band[startIdx + i] ?: continue
                        val x = i * stepX + stepX / 2f
                        val y = priceToY(v)
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else path.lineTo(x, y)
                    }
                    if (started) drawPath(path, Color(0x8864B5F6), style = Stroke(width = 1.5f))
                }
            }

            // 13. Live Forced Liquidation Bubbles (!forceOrder@arr)
            if (overlays.showLiquidations) {
                liquidations.filter { it.symbol.equals(symbol, ignoreCase = true) || liquidations.size < 8 }.take(12).forEachIndexed { idx, liq ->
                    val y = priceToY(liq.price)
                    if (y in 0f..chartH) {
                        val r = (liq.notionalUsd / 35_000.0).toFloat().coerceIn(5f, 22f)
                        val x = (chartW - 24f - idx * 18f).coerceAtLeast(16f)
                        val c = if (liq.isLongLiquidated) HeatmapRed else HeatmapCyan
                        drawCircle(c.copy(alpha = 0.45f), r, Offset(x, y))
                        drawCircle(c, r, Offset(x, y), style = Stroke(width = 1.6f))
                    }
                }
            }

            // 14. User & AI-Drawn Objects
            symbolDrawings.forEach { d ->
                val dc = runCatching { Color(android.graphics.Color.parseColor(d.colorHex)) }.getOrDefault(palette.accentCyan)
                val y1 = priceToY(d.p1Price)
                val y2 = priceToY(d.p2Price)
                when {
                    d.toolType.contains("Horizontal") -> {
                        drawLine(dc, Offset(0f, y1), Offset(chartW, y1), 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
                        drawIntoCanvas { c ->
                            smallPaint.color = dc.toArgb()
                            c.nativeCanvas.drawText(d.label, 12f, (y1 - 6f).coerceAtLeast(16f), smallPaint)
                        }
                    }
                    d.toolType.contains("Fib") -> {
                        val fibLevels = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0)
                        val diff = d.p2Price - d.p1Price
                        fibLevels.forEach { lv ->
                            val lp = d.p1Price + diff * lv
                            val ly = priceToY(lp)
                            if (ly in 0f..chartH) {
                                drawLine(dc.copy(alpha = 0.75f), Offset(0f, ly), Offset(chartW, ly), 1.4f)
                                drawIntoCanvas { c ->
                                    smallPaint.color = dc.toArgb()
                                    c.nativeCanvas.drawText("${"%.3f".format(lv)} (${fmtPrice(lp, priceDecimals)})", 12f, ly - 4f, smallPaint)
                                }
                            }
                        }
                    }
                    d.toolType.contains("Rectangle") || d.toolType.contains("Order Block") -> {
                        val top = min(y1, y2)
                        val h = abs(y2 - y1).coerceAtLeast(12f)
                        drawRect(dc.copy(alpha = 0.16f), Offset(chartW * 0.2f, top), Size(chartW * 0.75f, h))
                        drawRect(dc, Offset(chartW * 0.2f, top), Size(chartW * 0.75f, h), style = Stroke(width = 1.6f))
                        if (d.showMidline) {
                            val mid = top + h / 2f
                            drawLine(dc.copy(alpha = 0.7f), Offset(chartW * 0.2f, mid), Offset(chartW * 0.95f, mid), 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                        }
                        drawIntoCanvas { c ->
                            smallPaint.color = dc.toArgb()
                            c.nativeCanvas.drawText(d.label, chartW * 0.22f, (top + 16f), smallPaint)
                        }
                    }
                    d.toolType.contains("Long") || d.toolType.contains("Short") -> {
                        val isLong = d.toolType.contains("Long")
                        val tp = if (isLong) max(d.p1Price, d.p2Price) else min(d.p1Price, d.p2Price)
                        val sl = if (isLong) d.p1Price - abs(d.p2Price - d.p1Price) * 0.5 else d.p1Price + abs(d.p2Price - d.p1Price) * 0.5
                        drawRect(palette.bullColor.copy(alpha = 0.18f), Offset(chartW * 0.45f, min(priceToY(d.p1Price), priceToY(tp))), Size(chartW * 0.45f, abs(priceToY(tp) - priceToY(d.p1Price)).coerceAtLeast(8f)))
                        drawRect(palette.bearColor.copy(alpha = 0.18f), Offset(chartW * 0.45f, min(priceToY(d.p1Price), priceToY(sl))), Size(chartW * 0.45f, abs(priceToY(sl) - priceToY(d.p1Price)).coerceAtLeast(8f)))
                    }
                    else -> {
                        drawLine(dc, Offset(chartW * 0.15f, y1), Offset(chartW * 0.85f, y2), 2.4f)
                        drawCircle(dc, 5f, Offset(chartW * 0.15f, y1))
                        drawCircle(dc, 5f, Offset(chartW * 0.85f, y2))
                    }
                }
            }

            // 15. Open Paper Trade Entry / SL / TP lines
            symbolTrades.forEach { t ->
                val ey = priceToY(t.entryPrice)
                if (ey in 0f..chartH) {
                    val col = if (t.side == "LONG") palette.bullColor else palette.bearColor
                    drawLine(col, Offset(0f, ey), Offset(chartW, ey), 2f)
                    drawIntoCanvas { c ->
                        smallPaint.color = col.toArgb()
                        c.nativeCanvas.drawText("${t.side} @ ${fmtPrice(t.entryPrice, priceDecimals)}", 12f, ey - 6f, smallPaint)
                    }
                }
                t.stopLoss?.let { sl ->
                    val sy = priceToY(sl)
                    if (sy in 0f..chartH) drawLine(palette.bearColor.copy(alpha = 0.7f), Offset(0f, sy), Offset(chartW, sy), 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }
                t.takeProfit?.let { tp ->
                    val ty = priceToY(tp)
                    if (ty in 0f..chartH) drawLine(palette.bullColor.copy(alpha = 0.7f), Offset(0f, ty), Offset(chartW, ty), 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }
            }

            // 16. Live Price Line + Active Candle Countdown Timer Badge
            val lastCandle = candles.last()
            val liveY = priceToY(lastCandle.close).coerceIn(12f, chartH - 12f)
            val liveCol = if (lastCandle.isBull) palette.bullColor else palette.bearColor
            drawLine(liveCol.copy(alpha = 0.85f), Offset(0f, liveY), Offset(chartW, liveY), 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f)))
            drawRect(liveCol, Offset(chartW, liveY - 22f), Size(priceAxisW, 44f))
            val remainingSec = (((timeframe.durationMs - (nowMs % timeframe.durationMs)).coerceAtLeast(0L)) / 1000L)
            val countdown = "${remainingSec / 60}:${"%02d".format(remainingSec % 60)}"
            drawIntoCanvas { c ->
                val lp = Paint().apply {
                    isAntiAlias = true
                    color = Color(0xFF06090F).toArgb()
                    textSize = 22f
                    isFakeBoldText = true
                }
                val cp = Paint().apply {
                    isAntiAlias = true
                    color = Color(0xFF06090F).toArgb()
                    textSize = 16f
                }
                c.nativeCanvas.drawText(fmtPrice(lastCandle.close, priceDecimals), chartW + 8f, liveY - 1f, lp)
                c.nativeCanvas.drawText(countdown, chartW + 8f, liveY + 17f, cp)
            }

            // 17. Crosshair overlay
            crosshairOffset?.let { pt ->
                val cx = pt.x.coerceIn(0f, chartW)
                val cy = pt.y.coerceIn(0f, chartH)
                drawLine(palette.textMuted.copy(alpha = 0.7f), Offset(cx, 0f), Offset(cx, chartH), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                drawLine(palette.textMuted.copy(alpha = 0.7f), Offset(0f, cy), Offset(chartW, cy), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
            }
        }

        // Top-left floating OHLC + OI + Funding Data HUD
        val last = candles.lastOrNull()
        if (last != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                color = palette.panelSurface.copy(alpha = 0.74f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "O ${fmtPrice(last.open, priceDecimals)}  H ${fmtPrice(last.high, priceDecimals)}  L ${fmtPrice(last.low, priceDecimals)}  C ${fmtPrice(last.close, priceDecimals)}\n" +
                        "Δ ${"%.1f".format(last.delta)}  FR ${"%.4f".format(fundingRate * 100)}%  OI ${"%.0f".format(openInterest)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (last.isBull) palette.bullColor else palette.bearColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Pending 2-point drawing hint badge
        if (pendingAnchor != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 68.dp, top = 6.dp),
                color = palette.accentCyan,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Tap 2nd point: ${activeTool.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF041016),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun thermalColor(intensity: Float): Color = when {
    intensity < 0.25f -> HeatmapBlue
    intensity < 0.45f -> HeatmapCyan
    intensity < 0.65f -> HeatmapGreen
    intensity < 0.80f -> HeatmapYellow
    intensity < 0.92f -> HeatmapOrange
    else -> HeatmapRed
}

fun fmtPrice(price: Double, decimals: Int): String = "%.${decimals.coerceIn(0, 6)}f".format(price)
