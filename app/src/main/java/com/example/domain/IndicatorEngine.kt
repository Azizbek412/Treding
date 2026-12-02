package com.example.domain

import com.example.model.Candle
import com.example.model.IndicatorConfig
import com.example.model.IndicatorSeries
import com.example.model.IndicatorType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

object IndicatorEngine {

    fun calculate(candles: List<Candle>, config: IndicatorConfig): IndicatorSeries {
        if (candles.isEmpty()) return IndicatorSeries(config)
        return when (config.type) {
            IndicatorType.SMA -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(1)
                IndicatorSeries(config, primary = sma(candles.map { it.close }, period))
            }
            IndicatorType.EMA -> {
                val period = (config.params["period"] ?: 50.0).toInt().coerceAtLeast(1)
                IndicatorSeries(config, primary = ema(candles.map { it.close }, period))
            }
            IndicatorType.WMA -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(1)
                IndicatorSeries(config, primary = wma(candles.map { it.close }, period))
            }
            IndicatorType.VWAP -> {
                IndicatorSeries(config, primary = vwap(candles))
            }
            IndicatorType.SUPERTREND -> {
                val period = (config.params["period"] ?: 10.0).toInt().coerceAtLeast(1)
                val multiplier = config.params["multiplier"] ?: 3.0
                val (line, dir) = supertrend(candles, period, multiplier)
                IndicatorSeries(config, primary = line, direction = dir)
            }
            IndicatorType.ICHIMOKU -> {
                val tenkanP = (config.params["tenkan"] ?: 9.0).toInt().coerceAtLeast(1)
                val kijunP = (config.params["kijun"] ?: 26.0).toInt().coerceAtLeast(1)
                val senkouBP = (config.params["senkouB"] ?: 52.0).toInt().coerceAtLeast(1)
                val tenkan = midpointSeries(candles, tenkanP)
                val kijun = midpointSeries(candles, kijunP)
                val senkouA = candles.indices.map { i ->
                    val t = tenkan[i]
                    val k = kijun[i]
                    if (t != null && k != null) (t + k) / 2.0 else null
                }
                val senkouB = midpointSeries(candles, senkouBP)
                IndicatorSeries(
                    config = config,
                    primary = tenkan,
                    secondary = kijun,
                    tertiary = senkouA,
                    histogram = senkouB
                )
            }
            IndicatorType.PARABOLIC_SAR -> {
                val step = config.params["step"] ?: 0.02
                val maxStep = config.params["maxStep"] ?: 0.2
                val (sar, dir) = parabolicSar(candles, step, maxStep)
                IndicatorSeries(config, primary = sar, direction = dir)
            }
            IndicatorType.RSI -> {
                val period = (config.params["period"] ?: 14.0).toInt().coerceAtLeast(2)
                IndicatorSeries(config, primary = rsi(candles.map { it.close }, period))
            }
            IndicatorType.MACD -> {
                val fast = (config.params["fast"] ?: 12.0).toInt().coerceAtLeast(1)
                val slow = (config.params["slow"] ?: 26.0).toInt().coerceAtLeast(2)
                val signal = (config.params["signal"] ?: 9.0).toInt().coerceAtLeast(1)
                val closes = candles.map { it.close }
                val fastEma = ema(closes, fast)
                val slowEma = ema(closes, slow)
                val macdLine = closes.indices.map { i ->
                    val f = fastEma[i]
                    val s = slowEma[i]
                    if (f != null && s != null) f - s else null
                }
                val validMacd = macdLine.map { it ?: 0.0 }
                val rawSignal = ema(validMacd, signal)
                val firstValidIdx = macdLine.indexOfFirst { it != null }.let { if (it < 0) closes.size else it }
                val signalLine = macdLine.indices.map { i ->
                    if (i < firstValidIdx + signal - 1) null else rawSignal[i]
                }
                val hist = macdLine.indices.map { i ->
                    val m = macdLine[i]
                    val sig = signalLine[i]
                    if (m != null && sig != null) m - sig else null
                }
                IndicatorSeries(config, primary = macdLine, secondary = signalLine, histogram = hist)
            }
            IndicatorType.STOCHASTIC -> {
                val kPeriod = (config.params["kPeriod"] ?: 14.0).toInt().coerceAtLeast(1)
                val dPeriod = (config.params["dPeriod"] ?: 3.0).toInt().coerceAtLeast(1)
                val kLine = candles.indices.map { i ->
                    if (i < kPeriod - 1) null else {
                        val window = candles.subList(i - kPeriod + 1, i + 1)
                        val hh = window.maxOf { it.high }
                        val ll = window.minOf { it.low }
                        if (hh == ll) 50.0 else ((candles[i].close - ll) / (hh - ll)) * 100.0
                    }
                }
                val dLine = smaNullable(kLine, dPeriod)
                IndicatorSeries(config, primary = kLine, secondary = dLine)
            }
            IndicatorType.CCI -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(2)
                val tp = candles.map { (it.high + it.low + it.close) / 3.0 }
                val smaTp = sma(tp, period)
                val cci = candles.indices.map { i ->
                    val m = smaTp[i]
                    if (m == null || i < period - 1) null else {
                        val window = tp.subList(i - period + 1, i + 1)
                        val meanDev = window.sumOf { abs(it - m) } / period
                        if (meanDev == 0.0) 0.0 else (tp[i] - m) / (0.015 * meanDev)
                    }
                }
                IndicatorSeries(config, primary = cci)
            }
            IndicatorType.ROC -> {
                val period = (config.params["period"] ?: 12.0).toInt().coerceAtLeast(1)
                val roc = candles.indices.map { i ->
                    if (i < period || candles[i - period].close == 0.0) null
                    else ((candles[i].close - candles[i - period].close) / candles[i - period].close) * 100.0
                }
                IndicatorSeries(config, primary = roc)
            }
            IndicatorType.WILLIAMS_R -> {
                val period = (config.params["period"] ?: 14.0).toInt().coerceAtLeast(1)
                val willR = candles.indices.map { i ->
                    if (i < period - 1) null else {
                        val window = candles.subList(i - period + 1, i + 1)
                        val hh = window.maxOf { it.high }
                        val ll = window.minOf { it.low }
                        if (hh == ll) -50.0 else ((hh - candles[i].close) / (hh - ll)) * -100.0
                    }
                }
                IndicatorSeries(config, primary = willR)
            }
            IndicatorType.BOLLINGER_BANDS -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(2)
                val stdMult = config.params["stdDev"] ?: 2.0
                val closes = candles.map { it.close }
                val basis = sma(closes, period)
                val upper = MutableList<Double?>(candles.size) { null }
                val lower = MutableList<Double?>(candles.size) { null }
                for (i in candles.indices) {
                    val b = basis[i] ?: continue
                    val window = closes.subList(i - period + 1, i + 1)
                    val variance = window.sumOf { (it - b).pow(2) } / period
                    val sd = sqrt(variance)
                    upper[i] = b + stdMult * sd
                    lower[i] = b - stdMult * sd
                }
                IndicatorSeries(config, primary = basis, secondary = upper, tertiary = lower)
            }
            IndicatorType.ATR -> {
                val period = (config.params["period"] ?: 14.0).toInt().coerceAtLeast(1)
                IndicatorSeries(config, primary = atr(candles, period))
            }
            IndicatorType.KELTNER_CHANNELS -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(2)
                val mult = config.params["multiplier"] ?: 2.0
                val basis = ema(candles.map { it.close }, period)
                val atrVals = atr(candles, period)
                val upper = candles.indices.map { i ->
                    val b = basis[i]
                    val a = atrVals[i]
                    if (b != null && a != null) b + mult * a else null
                }
                val lower = candles.indices.map { i ->
                    val b = basis[i]
                    val a = atrVals[i]
                    if (b != null && a != null) b - mult * a else null
                }
                IndicatorSeries(config, primary = basis, secondary = upper, tertiary = lower)
            }
            IndicatorType.DONCHIAN_CHANNELS -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(1)
                val upper = candles.indices.map { i ->
                    if (i < period - 1) null else candles.subList(i - period + 1, i + 1).maxOf { it.high }
                }
                val lower = candles.indices.map { i ->
                    if (i < period - 1) null else candles.subList(i - period + 1, i + 1).minOf { it.low }
                }
                val mid = candles.indices.map { i ->
                    val u = upper[i]
                    val l = lower[i]
                    if (u != null && l != null) (u + l) / 2.0 else null
                }
                IndicatorSeries(config, primary = mid, secondary = upper, tertiary = lower)
            }
            IndicatorType.VOLUME -> {
                IndicatorSeries(
                    config = config,
                    histogram = candles.map { it.volume },
                    direction = candles.map { if (it.isBullish) 1 else -1 }
                )
            }
            IndicatorType.OBV -> {
                val obv = MutableList<Double?>(candles.size) { 0.0 }
                var running = 0.0
                for (i in candles.indices) {
                    if (i > 0) {
                        when {
                            candles[i].close > candles[i - 1].close -> running += candles[i].volume
                            candles[i].close < candles[i - 1].close -> running -= candles[i].volume
                        }
                    }
                    obv[i] = running
                }
                IndicatorSeries(config, primary = obv)
            }
            IndicatorType.MFI -> {
                val period = (config.params["period"] ?: 14.0).toInt().coerceAtLeast(2)
                val tp = candles.map { (it.high + it.low + it.close) / 3.0 }
                val posFlow = MutableList(candles.size) { 0.0 }
                val negFlow = MutableList(candles.size) { 0.0 }
                for (i in 1 until candles.size) {
                    val mf = tp[i] * candles[i].volume
                    if (tp[i] > tp[i - 1]) posFlow[i] = mf
                    else if (tp[i] < tp[i - 1]) negFlow[i] = mf
                }
                val mfi = candles.indices.map { i ->
                    if (i < period) null else {
                        val posSum = posFlow.subList(i - period + 1, i + 1).sum()
                        val negSum = negFlow.subList(i - period + 1, i + 1).sum()
                        if (negSum == 0.0) 100.0 else {
                            val ratio = posSum / negSum
                            100.0 - (100.0 / (1.0 + ratio))
                        }
                    }
                }
                IndicatorSeries(config, primary = mfi)
            }
            IndicatorType.VOLUME_MA -> {
                val period = (config.params["period"] ?: 20.0).toInt().coerceAtLeast(1)
                val vols = candles.map { it.volume }
                IndicatorSeries(config, primary = sma(vols, period), histogram = vols, direction = candles.map { if (it.isBullish) 1 else -1 })
            }
        }
    }

    fun sma(values: List<Double>, period: Int): List<Double?> {
        if (values.isEmpty()) return emptyList()
        val out = MutableList<Double?>(values.size) { null }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) out[i] = sum / period
        }
        return out
    }

    private fun smaNullable(values: List<Double?>, period: Int): List<Double?> {
        return values.indices.map { i ->
            if (i < period - 1) null else {
                val window = values.subList(i - period + 1, i + 1).filterNotNull()
                if (window.size == period) window.average() else null
            }
        }
    }

    fun ema(values: List<Double>, period: Int): List<Double?> {
        if (values.isEmpty() || period <= 0) return emptyList()
        val out = MutableList<Double?>(values.size) { null }
        if (values.size < period) return out
        val k = 2.0 / (period + 1.0)
        var prevEma = values.subList(0, period).average()
        out[period - 1] = prevEma
        for (i in period until values.size) {
            prevEma = (values[i] - prevEma) * k + prevEma
            out[i] = prevEma
        }
        return out
    }

    fun wma(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        val denom = period * (period + 1) / 2.0
        for (i in period - 1 until values.size) {
            var num = 0.0
            for (j in 0 until period) {
                num += values[i - period + 1 + j] * (j + 1)
            }
            out[i] = num / denom
        }
        return out
    }

    fun vwap(candles: List<Candle>): List<Double?> {
        var cumVol = 0.0
        var cumTpVol = 0.0
        return candles.map { c ->
            val tp = (c.high + c.low + c.close) / 3.0
            cumTpVol += tp * c.volume
            cumVol += c.volume
            if (cumVol > 0.0) cumTpVol / cumVol else tp
        }
    }

    fun rsi(closes: List<Double>, period: Int = 14): List<Double?> {
        val out = MutableList<Double?>(closes.size) { null }
        if (closes.size <= period) return out
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum -= diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        out[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        for (i in period + 1 until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            out[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return out
    }

    fun atr(candles: List<Candle>, period: Int = 14): List<Double?> {
        val out = MutableList<Double?>(candles.size) { null }
        if (candles.size <= period) return out
        val tr = MutableList(candles.size) { 0.0 }
        tr[0] = candles[0].high - candles[0].low
        for (i in 1 until candles.size) {
            val hMinusL = candles[i].high - candles[i].low
            val hMinusPc = abs(candles[i].high - candles[i - 1].close)
            val lMinusPc = abs(candles[i].low - candles[i - 1].close)
            tr[i] = max(hMinusL, max(hMinusPc, lMinusPc))
        }
        var prevAtr = tr.subList(1, period + 1).average()
        out[period] = prevAtr
        for (i in period + 1 until candles.size) {
            prevAtr = ((prevAtr * (period - 1)) + tr[i]) / period
            out[i] = prevAtr
        }
        return out
    }

    private fun supertrend(candles: List<Candle>, period: Int, multiplier: Double): Pair<List<Double?>, List<Int>> {
        val atrList = atr(candles, period)
        val line = MutableList<Double?>(candles.size) { null }
        val dir = MutableList(candles.size) { 1 }
        var finalUpper = 0.0
        var finalLower = 0.0
        var prevTrend = 1

        for (i in candles.indices) {
            val a = atrList[i] ?: continue
            val hl2 = (candles[i].high + candles[i].low) / 2.0
            val basicUpper = hl2 + multiplier * a
            val basicLower = hl2 - multiplier * a

            if (line.getOrNull(i - 1) == null) {
                finalUpper = basicUpper
                finalLower = basicLower
                prevTrend = if (candles[i].close >= hl2) 1 else -1
            } else {
                finalUpper = if (basicUpper < finalUpper || candles[i - 1].close > finalUpper) basicUpper else finalUpper
                finalLower = if (basicLower > finalLower || candles[i - 1].close < finalLower) basicLower else finalLower
                prevTrend = if (prevTrend == 1) {
                    if (candles[i].close < finalLower) -1 else 1
                } else {
                    if (candles[i].close > finalUpper) 1 else -1
                }
            }
            dir[i] = prevTrend
            line[i] = if (prevTrend == 1) finalLower else finalUpper
        }
        return line to dir
    }

    private fun parabolicSar(candles: List<Candle>, step: Double, maxStep: Double): Pair<List<Double?>, List<Int>> {
        val sar = MutableList<Double?>(candles.size) { null }
        val dir = MutableList(candles.size) { 1 }
        if (candles.size < 2) return sar to dir

        var isUp = candles[1].close >= candles[0].close
        var af = step
        var ep = if (isUp) candles[0].high else candles[0].low
        var currentSar = if (isUp) candles[0].low else candles[0].high

        for (i in 1 until candles.size) {
            val c = candles[i]
            sar[i] = currentSar
            dir[i] = if (isUp) 1 else -1

            var nextSar = currentSar + af * (ep - currentSar)
            if (isUp) {
                nextSar = min(nextSar, min(candles[i - 1].low, if (i >= 2) candles[i - 2].low else candles[i - 1].low))
                if (c.low < nextSar) {
                    isUp = false
                    nextSar = ep
                    ep = c.low
                    af = step
                } else {
                    if (c.high > ep) {
                        ep = c.high
                        af = min(af + step, maxStep)
                    }
                }
            } else {
                nextSar = max(nextSar, max(candles[i - 1].high, if (i >= 2) candles[i - 2].high else candles[i - 1].high))
                if (c.high > nextSar) {
                    isUp = true
                    nextSar = ep
                    ep = c.high
                    af = step
                } else {
                    if (c.low < ep) {
                        ep = c.low
                        af = min(af + step, maxStep)
                    }
                }
            }
            currentSar = nextSar
        }
        return sar to dir
    }

    private fun midpointSeries(candles: List<Candle>, period: Int): List<Double?> {
        return candles.indices.map { i ->
            if (i < period - 1) null else {
                val window = candles.subList(i - period + 1, i + 1)
                (window.maxOf { it.high } + window.minOf { it.low }) / 2.0
            }
        }
    }
}
