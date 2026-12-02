package com.example.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class IndicatorCategory(val label: String) {
    TREND("Trend"),
    MOMENTUM("Momentum"),
    VOLATILITY("Volatility"),
    VOLUME("Volume")
}

enum class IndicatorType(
    val displayName: String,
    val shortName: String,
    val category: IndicatorCategory,
    val overlayOnMainChart: Boolean,
    val defaultParams: Map<String, Double>,
    val defaultColorHex: Long,
    val secondaryColorHex: Long = 0xFFFF9800L
) {
    // TREND
    SMA("Simple Moving Average", "SMA", IndicatorCategory.TREND, true, mapOf("period" to 20.0), 0xFF2962FFL),
    EMA("Exponential Moving Average", "EMA", IndicatorCategory.TREND, true, mapOf("period" to 50.0), 0xFFFF9800L),
    WMA("Weighted Moving Average", "WMA", IndicatorCategory.TREND, true, mapOf("period" to 20.0), 0xFF00BCD4L),
    VWAP("Volume Weighted Avg Price", "VWAP", IndicatorCategory.TREND, true, emptyMap(), 0xFFAB47BCL),
    SUPERTREND("Supertrend", "ST", IndicatorCategory.TREND, true, mapOf("period" to 10.0, "multiplier" to 3.0), 0xFF00D084L, 0xFFF23645L),
    ICHIMOKU("Ichimoku Cloud", "ICHI", IndicatorCategory.TREND, true, mapOf("tenkan" to 9.0, "kijun" to 26.0, "senkouB" to 52.0), 0xFF2962FFL, 0xFFF23645L),
    PARABOLIC_SAR("Parabolic SAR", "PSAR", IndicatorCategory.TREND, true, mapOf("step" to 0.02, "maxStep" to 0.2), 0xFFFFC107L),

    // MOMENTUM
    RSI("Relative Strength Index", "RSI", IndicatorCategory.MOMENTUM, false, mapOf("period" to 14.0), 0xFFAB47BCL),
    MACD("MACD", "MACD", IndicatorCategory.MOMENTUM, false, mapOf("fast" to 12.0, "slow" to 26.0, "signal" to 9.0), 0xFF2962FFL, 0xFFFF9800L),
    STOCHASTIC("Stochastic Oscillator", "STOCH", IndicatorCategory.MOMENTUM, false, mapOf("kPeriod" to 14.0, "dPeriod" to 3.0), 0xFF00BCD4L, 0xFFFF9800L),
    CCI("Commodity Channel Index", "CCI", IndicatorCategory.MOMENTUM, false, mapOf("period" to 20.0), 0xFF26A69AL),
    ROC("Rate of Change", "ROC", IndicatorCategory.MOMENTUM, false, mapOf("period" to 12.0), 0xFF42A5F5L),
    WILLIAMS_R("Williams %R", "WILLR", IndicatorCategory.MOMENTUM, false, mapOf("period" to 14.0), 0xFFEC407AL),

    // VOLATILITY
    BOLLINGER_BANDS("Bollinger Bands", "BB", IndicatorCategory.VOLATILITY, true, mapOf("period" to 20.0, "stdDev" to 2.0), 0xFF2962FFL, 0xFF00BCD4L),
    ATR("Average True Range", "ATR", IndicatorCategory.VOLATILITY, false, mapOf("period" to 14.0), 0xFFFF7043L),
    KELTNER_CHANNELS("Keltner Channels", "KC", IndicatorCategory.VOLATILITY, true, mapOf("period" to 20.0, "multiplier" to 2.0), 0xFF66BB6AL, 0xFF26A69AL),
    DONCHIAN_CHANNELS("Donchian Channels", "DC", IndicatorCategory.VOLATILITY, true, mapOf("period" to 20.0), 0xFF5C6BC0L, 0xFF7E57C2L),

    // VOLUME
    VOLUME("Volume Bars", "VOL", IndicatorCategory.VOLUME, false, emptyMap(), 0xFF00D084L, 0xFFF23645L),
    OBV("On-Balance Volume", "OBV", IndicatorCategory.VOLUME, false, emptyMap(), 0xFF29B6F6L),
    MFI("Money Flow Index", "MFI", IndicatorCategory.VOLUME, false, mapOf("period" to 14.0), 0xFFFFCA28L),
    VOLUME_MA("Volume Moving Average", "VMA", IndicatorCategory.VOLUME, false, mapOf("period" to 20.0), 0xFFFF9800L)
}

data class IndicatorConfig(
    val id: String,
    val type: IndicatorType,
    val enabled: Boolean = true,
    val colorHex: Long = type.defaultColorHex,
    val secondaryColorHex: Long = type.secondaryColorHex,
    val params: Map<String, Double> = type.defaultParams
) {
    fun summaryLabel(): String {
        val paramStr = if (params.isEmpty()) "" else params.values.joinToString(",") {
            if (it % 1.0 == 0.0) it.toInt().toString() else String.format("%.2f", it)
        }
        return if (paramStr.isEmpty()) type.shortName else "${type.shortName}($paramStr)"
    }
}

data class IndicatorSeries(
    val config: IndicatorConfig,
    val primary: List<Double?> = emptyList(),
    val secondary: List<Double?> = emptyList(),
    val tertiary: List<Double?> = emptyList(),
    val histogram: List<Double?> = emptyList(),
    val direction: List<Int> = emptyList() // e.g., +1 bull / -1 bear for Supertrend
)

enum class DrawingTool(
    val label: String,
    val requiredPoints: Int,
    val isFreehand: Boolean = false
) {
    CURSOR("Crosshair", 0),
    TREND_LINE("Trend Line", 2),
    HORIZONTAL_LINE("Horizontal Line", 1),
    VERTICAL_LINE("Vertical Line", 1),
    RAY("Ray", 2),
    EXTENDED_LINE("Extended Line", 2),
    PARALLEL_CHANNEL("Parallel Channel", 3),
    RECTANGLE("Rectangle", 2),
    CIRCLE("Circle", 2),
    BRUSH("Brush", 1, isFreehand = true),
    TEXT_ANNOTATION("Text", 1),
    ARROW_MARKER("Arrow", 2),
    FIB_RETRACEMENT("Fib Retracement", 2),
    FIB_EXTENSION("Fib Extension", 3),
    FIB_FAN("Fib Fan", 2),
    PRICE_RANGE("Price Range", 2),
    DATE_RANGE("Date Range", 2),
    MEASURE("Measure", 2);

    companion object {
        fun fromName(name: String): DrawingTool =
            entries.firstOrNull { it.name == name } ?: CURSOR
    }
}

data class ChartPoint(
    val timeMillis: Long,
    val price: Double
)

data class ChartDrawing(
    val id: String,
    val tool: DrawingTool,
    val points: List<ChartPoint>,
    val colorHex: Long = 0xFF2962FFL,
    val strokeWidthDp: Float = 2f,
    val text: String = "",
    val locked: Boolean = false
)

object ChartTransformations {
    fun resampleCandles(source: List<Candle>, factor: Int, targetDurationMillis: Long): List<Candle> {
        if (factor <= 1 || source.isEmpty()) return source
        val buckets = LinkedHashMap<Long, MutableList<Candle>>()
        for (candle in source) {
            val bucketStart = (candle.timeMillis / targetDurationMillis) * targetDurationMillis
            buckets.getOrPut(bucketStart) { mutableListOf() }.add(candle)
        }
        return buckets.entries.sortedBy { it.key }.map { (bucketTime, group) ->
            Candle(
                timeMillis = bucketTime,
                open = group.first().open,
                high = group.maxOf { it.high },
                low = group.minOf { it.low },
                close = group.last().close,
                volume = group.sumOf { it.volume },
                isClosed = group.last().isClosed
            )
        }
    }

    fun toHeikinAshi(candles: List<Candle>): List<Candle> {
        if (candles.isEmpty()) return emptyList()
        val result = ArrayList<Candle>(candles.size)
        var prevOpen = (candles[0].open + candles[0].close) / 2.0
        var prevClose = (candles[0].open + candles[0].high + candles[0].low + candles[0].close) / 4.0
        result.add(
            candles[0].copy(
                open = prevOpen,
                high = max(candles[0].high, max(prevOpen, prevClose)),
                low = min(candles[0].low, min(prevOpen, prevClose)),
                close = prevClose
            )
        )
        for (i in 1 until candles.size) {
            val c = candles[i]
            val haClose = (c.open + c.high + c.low + c.close) / 4.0
            val haOpen = (prevOpen + prevClose) / 2.0
            val haHigh = max(c.high, max(haOpen, haClose))
            val haLow = min(c.low, min(haOpen, haClose))
            result.add(c.copy(open = haOpen, high = haHigh, low = haLow, close = haClose))
            prevOpen = haOpen
            prevClose = haClose
        }
        return result
    }

    fun toRenko(candles: List<Candle>, brickSizeInput: Double? = null): List<Candle> {
        if (candles.size < 2) return candles
        val avgRange = candles.takeLast(min(20, candles.size)).map { abs(it.high - it.low) }.average()
        val brickSize = (brickSizeInput ?: (avgRange * 0.85)).coerceAtLeast(candles.last().close * 0.0005)
        if (brickSize <= 0.0) return candles

        val bricks = mutableListOf<Candle>()
        var currentOpen = (candles.first().close / brickSize).toLong() * brickSize
        if (currentOpen <= 0.0) currentOpen = candles.first().close
        for (c in candles) {
            while (c.close >= currentOpen + brickSize) {
                val nextClose = currentOpen + brickSize
                bricks.add(Candle(c.timeMillis, currentOpen, nextClose, currentOpen, nextClose, c.volume / 2.0, c.isClosed))
                currentOpen = nextClose
            }
            while (c.close <= currentOpen - brickSize) {
                val nextClose = currentOpen - brickSize
                bricks.add(Candle(c.timeMillis, currentOpen, currentOpen, nextClose, nextClose, c.volume / 2.0, c.isClosed))
                currentOpen = nextClose
            }
        }
        return if (bricks.isEmpty()) candles else bricks
    }
}
