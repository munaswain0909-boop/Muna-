package com.example.data.repository

import com.example.data.model.Candle
import com.example.data.model.ChartType
import com.example.data.model.ComputedIndicators
import com.example.data.model.IndicatorType
import com.example.data.model.OptionsGexLevels
import com.example.data.model.SmartZone
import com.example.data.model.VolumeProfileBucket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object IndicatorEngine {

    suspend fun compute(
        candles: List<Candle>,
        enabled: Set<IndicatorType>
    ): ComputedIndicators = withContext(Dispatchers.Default) {
        if (candles.isEmpty()) return@withContext ComputedIndicators()

        val closes = candles.map { it.close }
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }
        val series = mutableMapOf<IndicatorType, List<Double?>>()

        if (IndicatorType.SMA_20 in enabled) series[IndicatorType.SMA_20] = sma(closes, 20)
        if (IndicatorType.EMA_9 in enabled) series[IndicatorType.EMA_9] = ema(closes, 9)
        if (IndicatorType.EMA_20 in enabled) series[IndicatorType.EMA_20] = ema(closes, 20)
        if (IndicatorType.EMA_50 in enabled) series[IndicatorType.EMA_50] = ema(closes, 50)
        if (IndicatorType.EMA_100 in enabled) series[IndicatorType.EMA_100] = ema(closes, 100)
        if (IndicatorType.EMA_200 in enabled) series[IndicatorType.EMA_200] = ema(closes, 200)
        if (IndicatorType.WMA_21 in enabled) series[IndicatorType.WMA_21] = wma(closes, 21)
        if (IndicatorType.VWAP in enabled) series[IndicatorType.VWAP] = vwap(candles)
        if (IndicatorType.CUSTOM_SCRIPT in enabled) series[IndicatorType.CUSTOM_SCRIPT] = ema(closes, 13)

        val (bbU, bbM, bbL) = if (IndicatorType.BOLLINGER in enabled) bollinger(closes, 20, 2.0) else Triple(emptyList(), emptyList(), emptyList())
        if (bbM.isNotEmpty()) series[IndicatorType.BOLLINGER] = bbM

        if (IndicatorType.KELTNER in enabled) {
            val mid = ema(closes, 20)
            series[IndicatorType.KELTNER] = mid
        }

        val (spanA, spanB) = if (IndicatorType.ICHIMOKU in enabled) ichimoku(candles) else Pair(emptyList(), emptyList())
        val (stLine, stBull) = if (IndicatorType.SUPERTREND in enabled) supertrend(candles) else Pair(emptyList(), emptyList())
        if (stLine.isNotEmpty()) series[IndicatorType.SUPERTREND] = stLine
        if (IndicatorType.PSAR in enabled) series[IndicatorType.PSAR] = psar(candles)

        // Sub-pane oscillators always computed cheaply for last 200 bars
        val rsiList = rsi(closes, 14)
        val (macdLine, macdSig) = macd(closes)
        val stochList = stochastic(candles, 14)
        val cciList = cci(candles, 20)
        val adxList = adx(candles, 14)
        val cvdList = computeCvd(candles)

        // ICT / SMC auto zones
        val fvgZones = detectFvg(candles)
        val obZones = detectOrderBlocks(candles)
        val sweeps = detectLiquiditySweeps(candles)
        val vpvr = computeVpvr(candles.takeLast(160), 28)

        val lastPrice = closes.last()
        val range = (highs.takeLast(80).maxOrNull() ?: lastPrice) - (lows.takeLast(80).minOrNull() ?: lastPrice)
        val gex = OptionsGexLevels(
            maxPain = lastPrice - range * 0.08,
            callWall = lastPrice + range * 0.38,
            putWall = lastPrice - range * 0.34,
            zeroGamma = lastPrice + range * 0.04
        )

        ComputedIndicators(
            lineSeries = series,
            bbUpper = bbU,
            bbLower = bbL,
            ichimokuSpanA = spanA,
            ichimokuSpanB = spanB,
            supertrendBull = stBull,
            rsi = rsiList,
            macd = macdLine,
            macdSignal = macdSig,
            stochK = stochList,
            cci = cciList,
            adx = adxList,
            cvd = cvdList,
            fvgZones = fvgZones,
            orderBlocks = obZones,
            sweeps = sweeps,
            vpvr = vpvr,
            gexLevels = gex
        )
    }

    fun transformCandles(candles: List<Candle>, chartType: ChartType): List<Candle> {
        if (candles.isEmpty()) return candles
        return when (chartType) {
            ChartType.HEIKIN_ASHI -> toHeikinAshi(candles)
            ChartType.RENKO -> toRenko(candles)
            ChartType.LINE_BREAK -> toLineBreak(candles)
            ChartType.KAGI -> toLineBreak(candles, 2)
            ChartType.POINT_FIGURE -> toRenko(candles, 1.35)
            else -> candles
        }
    }

    private fun toHeikinAshi(src: List<Candle>): List<Candle> {
        val out = ArrayList<Candle>(src.size)
        var prevOpen = src[0].open
        var prevClose = src[0].close
        for (c in src) {
            val haClose = (c.open + c.high + c.low + c.close) / 4.0
            val haOpen = (prevOpen + prevClose) / 2.0
            val haHigh = max(c.high, max(haOpen, haClose))
            val haLow = min(c.low, min(haOpen, haClose))
            out.add(c.copy(open = haOpen, high = haHigh, low = haLow, close = haClose))
            prevOpen = haOpen
            prevClose = haClose
        }
        return out
    }

    private fun toRenko(src: List<Candle>, atrMult: Double = 0.8): List<Candle> {
        if (src.size < 5) return src
        val avgRange = src.takeLast(50).map { it.high - it.low }.average().coerceAtLeast(src.last().close * 0.001)
        val brick = (avgRange * atrMult).coerceAtLeast(1e-6)
        val out = ArrayList<Candle>()
        var base = src.first().close
        for (c in src) {
            val diff = c.close - base
            if (abs(diff) >= brick) {
                val steps = (abs(diff) / brick).toInt().coerceAtMost(8)
                val dir = if (diff > 0) 1.0 else -1.0
                repeat(steps) {
                    val next = base + dir * brick
                    out.add(
                        c.copy(
                            open = base,
                            close = next,
                            high = max(base, next),
                            low = min(base, next)
                        )
                    )
                    base = next
                }
            }
        }
        return if (out.size >= 8) out else src
    }

    private fun toLineBreak(src: List<Candle>, lines: Int = 3): List<Candle> {
        val out = ArrayList<Candle>()
        if (src.isEmpty()) return out
        out.add(src.first())
        for (i in 1 until src.size) {
            val lookback = out.takeLast(lines)
            val hi = lookback.maxOf { max(it.open, it.close) }
            val lo = lookback.minOf { min(it.open, it.close) }
            val c = src[i]
            if (c.close > hi) {
                out.add(c.copy(open = out.last().close, high = c.close, low = out.last().close))
            } else if (c.close < lo) {
                out.add(c.copy(open = out.last().close, high = out.last().close, low = c.close))
            }
        }
        return if (out.size >= 8) out else src
    }

    private fun sma(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) out[i] = sum / period
        }
        return out
    }

    private fun ema(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (values.size < period) return out
        val k = 2.0 / (period + 1.0)
        var prev = values.take(period).average()
        out[period - 1] = prev
        for (i in period until values.size) {
            prev = values[i] * k + prev * (1.0 - k)
            out[i] = prev
        }
        return out
    }

    private fun wma(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        val denom = period * (period + 1) / 2.0
        for (i in period - 1 until values.size) {
            var num = 0.0
            for (j in 0 until period) {
                num += values[i - j] * (period - j)
            }
            out[i] = num / denom
        }
        return out
    }

    private fun vwap(candles: List<Candle>): List<Double?> {
        var cumPv = 0.0
        var cumVol = 0.0
        return candles.map { c ->
            val tp = (c.high + c.low + c.close) / 3.0
            cumPv += tp * c.volume
            cumVol += c.volume
            if (cumVol > 0) cumPv / cumVol else c.close
        }
    }

    private fun bollinger(values: List<Double>, period: Int, mult: Double): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val mid = sma(values, period)
        val upper = MutableList<Double?>(values.size) { null }
        val lower = MutableList<Double?>(values.size) { null }
        for (i in period - 1 until values.size) {
            val m = mid[i] ?: continue
            var sumSq = 0.0
            for (j in i - period + 1..i) {
                val d = values[j] - m
                sumSq += d * d
            }
            val sd = sqrt(sumSq / period)
            upper[i] = m + mult * sd
            lower[i] = m - mult * sd
        }
        return Triple(upper, mid, lower)
    }

    private fun ichimoku(candles: List<Candle>): Pair<List<Double?>, List<Double?>> {
        val spanA = MutableList<Double?>(candles.size) { null }
        val spanB = MutableList<Double?>(candles.size) { null }
        fun midpoint(idx: Int, len: Int): Double? {
            if (idx < len - 1) return null
            var hi = Double.MIN_VALUE
            var lo = Double.MAX_VALUE
            for (j in idx - len + 1..idx) {
                hi = max(hi, candles[j].high)
                lo = min(lo, candles[j].low)
            }
            return (hi + lo) / 2.0
        }
        for (i in candles.indices) {
            val tenkan = midpoint(i, 9)
            val kijun = midpoint(i, 26)
            if (tenkan != null && kijun != null) spanA[i] = (tenkan + kijun) / 2.0
            spanB[i] = midpoint(i, 52)
        }
        return Pair(spanA, spanB)
    }

    private fun supertrend(candles: List<Candle>, period: Int = 10, mult: Double = 3.0): Pair<List<Double?>, List<Boolean>> {
        val out = MutableList<Double?>(candles.size) { null }
        val bull = MutableList(candles.size) { true }
        var atr = 0.0
        for (i in candles.indices) {
            val tr = if (i == 0) candles[i].high - candles[i].low else max(
                candles[i].high - candles[i].low,
                max(abs(candles[i].high - candles[i - 1].close), abs(candles[i].low - candles[i - 1].close))
            )
            atr = if (i < period) ((atr * i) + tr) / (i + 1) else ((atr * (period - 1)) + tr) / period
            val hl2 = (candles[i].high + candles[i].low) / 2.0
            val up = hl2 + mult * atr
            val dn = hl2 - mult * atr
            val isBull = if (i == 0) true else candles[i].close >= (out[i - 1] ?: dn)
            bull[i] = isBull
            out[i] = if (isBull) dn else up
        }
        return Pair(out, bull)
    }

    private fun psar(candles: List<Candle>): List<Double?> {
        val out = MutableList<Double?>(candles.size) { null }
        if (candles.size < 2) return out
        var isLong = true
        var af = 0.02
        var ep = candles[0].high
        var sar = candles[0].low
        for (i in 1 until candles.size) {
            sar += af * (ep - sar)
            if (isLong) {
                if (candles[i].low < sar) {
                    isLong = false
                    sar = ep
                    ep = candles[i].low
                    af = 0.02
                } else if (candles[i].high > ep) {
                    ep = candles[i].high
                    af = min(af + 0.02, 0.2)
                }
            } else {
                if (candles[i].high > sar) {
                    isLong = true
                    sar = ep
                    ep = candles[i].high
                    af = 0.02
                } else if (candles[i].low < ep) {
                    ep = candles[i].low
                    af = min(af + 0.02, 0.2)
                }
            }
            out[i] = sar
        }
        return out
    }

    private fun rsi(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (values.size <= period) return out
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val diff = values[i] - values[i - 1]
            if (diff > 0) gain += diff else loss -= diff
        }
        gain /= period
        loss /= period
        out[period] = if (loss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + gain / loss))
        for (i in period + 1 until values.size) {
            val diff = values[i] - values[i - 1]
            gain = (gain * (period - 1) + max(diff, 0.0)) / period
            loss = (loss * (period - 1) + max(-diff, 0.0)) / period
            out[i] = if (loss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + gain / loss))
        }
        return out
    }

    private fun macd(values: List<Double>): Pair<List<Double?>, List<Double?>> {
        val e12 = ema(values, 12)
        val e26 = ema(values, 26)
        val macdLine = values.indices.map { i ->
            val a = e12[i]
            val b = e26[i]
            if (a != null && b != null) a - b else null
        }
        val clean = macdLine.map { it ?: 0.0 }
        val sig = ema(clean, 9).mapIndexed { i, v -> if (macdLine[i] != null) v else null }
        return Pair(macdLine, sig)
    }

    private fun stochastic(candles: List<Candle>, period: Int): List<Double?> {
        val out = MutableList<Double?>(candles.size) { null }
        for (i in period - 1 until candles.size) {
            var hi = Double.MIN_VALUE
            var lo = Double.MAX_VALUE
            for (j in i - period + 1..i) {
                hi = max(hi, candles[j].high)
                lo = min(lo, candles[j].low)
            }
            val d = (hi - lo).coerceAtLeast(1e-8)
            out[i] = ((candles[i].close - lo) / d * 100.0).coerceIn(0.0, 100.0)
        }
        return out
    }

    private fun cci(candles: List<Candle>, period: Int): List<Double?> {
        val tp = candles.map { (it.high + it.low + it.close) / 3.0 }
        val m = sma(tp, period)
        val out = MutableList<Double?>(candles.size) { null }
        for (i in period - 1 until candles.size) {
            val mean = m[i] ?: continue
            var md = 0.0
            for (j in i - period + 1..i) md += abs(tp[j] - mean)
            md = (md / period).coerceAtLeast(1e-8)
            out[i] = (tp[i] - mean) / (0.015 * md)
        }
        return out
    }

    private fun adx(candles: List<Candle>, period: Int): List<Double?> {
        val out = MutableList<Double?>(candles.size) { null }
        if (candles.size < period + 2) return out
        var smoothTr = 0.0
        var smoothPlus = 0.0
        var smoothMinus = 0.0
        for (i in 1 until candles.size) {
            val upMove = candles[i].high - candles[i - 1].high
            val downMove = candles[i - 1].low - candles[i].low
            val plusDm = if (upMove > downMove && upMove > 0) upMove else 0.0
            val minusDm = if (downMove > upMove && downMove > 0) downMove else 0.0
            val tr = max(
                candles[i].high - candles[i].low,
                max(abs(candles[i].high - candles[i - 1].close), abs(candles[i].low - candles[i - 1].close))
            )
            smoothTr = smoothTr - smoothTr / period + tr
            smoothPlus = smoothPlus - smoothPlus / period + plusDm
            smoothMinus = smoothMinus - smoothMinus / period + minusDm
            if (i >= period && smoothTr > 0) {
                val pdi = 100.0 * smoothPlus / smoothTr
                val mdi = 100.0 * smoothMinus / smoothTr
                val denom = (pdi + mdi).coerceAtLeast(1e-8)
                out[i] = (abs(pdi - mdi) / denom * 100.0).coerceIn(0.0, 100.0)
            }
        }
        return out
    }

    private fun computeCvd(candles: List<Candle>): List<Double> {
        var acc = 0.0
        return candles.map {
            acc += it.delta
            acc
        }
    }

    private fun detectFvg(candles: List<Candle>): List<SmartZone> {
        val zones = mutableListOf<SmartZone>()
        val start = (candles.size - 120).coerceAtLeast(2)
        for (i in start until candles.size) {
            val c1 = candles[i - 2]
            val c3 = candles[i]
            if (c3.low > c1.high) {
                zones.add(SmartZone(i - 2, candles.lastIndex, c3.low, c1.high, true, "FVG"))
            } else if (c3.high < c1.low) {
                zones.add(SmartZone(i - 2, candles.lastIndex, c1.low, c3.high, false, "FVG"))
            }
        }
        return zones.takeLast(6)
    }

    private fun detectOrderBlocks(candles: List<Candle>): List<SmartZone> {
        val zones = mutableListOf<SmartZone>()
        val start = (candles.size - 120).coerceAtLeast(2)
        for (i in start until candles.size - 1) {
            val prev = candles[i - 1]
            val curr = candles[i]
            val bodyCurr = abs(curr.close - curr.open)
            val bodyPrev = abs(prev.close - prev.open).coerceAtLeast(1e-8)
            if (!prev.isBull && curr.isBull && bodyCurr > bodyPrev * 1.9 && curr.close > prev.high) {
                zones.add(SmartZone(i - 1, candles.lastIndex, prev.high, prev.low, true, "OB"))
            } else if (prev.isBull && !curr.isBull && bodyCurr > bodyPrev * 1.9 && curr.close < prev.low) {
                zones.add(SmartZone(i - 1, candles.lastIndex, prev.high, prev.low, false, "OB"))
            }
        }
        return zones.takeLast(4)
    }

    private fun detectLiquiditySweeps(candles: List<Candle>): List<Pair<Int, Boolean>> {
        val list = mutableListOf<Pair<Int, Boolean>>()
        val start = (candles.size - 100).coerceAtLeast(10)
        for (i in start until candles.size) {
            val lookback = candles.subList(i - 10, i)
            val hi = lookback.maxOf { it.high }
            val lo = lookback.minOf { it.low }
            val c = candles[i]
            if (c.high > hi && c.close < hi) list.add(i to true)
            if (c.low < lo && c.close > lo) list.add(i to false)
        }
        return list.takeLast(8)
    }

    private fun computeVpvr(candles: List<Candle>, rows: Int): List<VolumeProfileBucket> {
        if (candles.isEmpty()) return emptyList()
        val hi = candles.maxOf { it.high }
        val lo = candles.minOf { it.low }
        val span = (hi - lo).coerceAtLeast(1e-8)
        val step = span / rows
        val buys = DoubleArray(rows)
        val sells = DoubleArray(rows)
        for (c in candles) {
            val mid = (c.high + c.low + c.close) / 3.0
            val idx = ((mid - lo) / step).toInt().coerceIn(0, rows - 1)
            val b = c.takerBuyVolume.coerceAtLeast(c.volume * if (c.isBull) 0.62 else 0.38)
            val s = (c.volume - b).coerceAtLeast(0.0)
            buys[idx] += b
            sells[idx] += s
        }
        var pocIdx = 0
        var maxVol = 0.0
        var total = 0.0
        for (i in 0 until rows) {
            val v = buys[i] + sells[i]
            total += v
            if (v > maxVol) {
                maxVol = v
                pocIdx = i
            }
        }
        val vaTarget = total * 0.70
        val vaSet = mutableSetOf(pocIdx)
        var acc = buys[pocIdx] + sells[pocIdx]
        var up = pocIdx + 1
        var dn = pocIdx - 1
        while (acc < vaTarget && (up < rows || dn >= 0)) {
            val uv = if (up < rows) buys[up] + sells[up] else -1.0
            val dv = if (dn >= 0) buys[dn] + sells[dn] else -1.0
            if (uv >= dv && up < rows) {
                vaSet.add(up)
                acc += uv
                up++
            } else if (dn >= 0) {
                vaSet.add(dn)
                acc += dv
                dn--
            }
        }
        return (0 until rows).map { i ->
            VolumeProfileBucket(
                price = lo + (i + 0.5) * step,
                buyVolume = buys[i],
                sellVolume = sells[i],
                isPoc = i == pocIdx,
                isValueArea = i in vaSet
            )
        }
    }
}
