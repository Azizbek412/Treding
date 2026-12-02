package com.example.model

enum class AlertCondition(val label: String) {
    PRICE_ABOVE("Price Above"),
    PRICE_BELOW("Price Below"),
    PRICE_CROSSING("Price Crossing"),
    PCT_INCREASE("24h % Increase ≥"),
    PCT_DECREASE("24h % Decrease ≤"),
    RSI_ABOVE("RSI(14) Above"),
    RSI_BELOW("RSI(14) Below");

    companion object {
        fun fromName(name: String): AlertCondition =
            entries.firstOrNull { it.name == name } ?: PRICE_ABOVE
    }
}

enum class AlertFrequency(val label: String) {
    ONCE("Only Once"),
    EVERY_TIME("Every Time")
}

enum class AlertStatus(val label: String) {
    ACTIVE("Active"),
    TRIGGERED("Triggered"),
    EXPIRED("Expired"),
    PAUSED("Paused")
}

enum class OrderSide(val label: String) {
    BUY("Buy / Long"),
    SELL("Sell / Short")
}

enum class OrderType(val label: String) {
    MARKET("Market"),
    LIMIT("Limit")
}

enum class OrderStatus(val label: String) {
    OPEN("Open"),
    FILLED("Filled"),
    CANCELLED("Cancelled")
}

data class ScreenerFilterPreset(
    val id: String,
    val name: String,
    val assetClass: AssetClass,
    val minChangePct: Double? = null,
    val maxChangePct: Double? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val minVolume: Double? = null,
    val trendFilter: String = "ALL" // ALL, BULLISH, BEARISH
)

data class ChartPaneState(
    val paneIndex: Int,
    val symbol: String = "BTCUSDT",
    val assetClass: AssetClass = AssetClass.CRYPTO,
    val timeframe: Timeframe = Timeframe.H1,
    val chartType: ChartType = ChartType.CANDLESTICK,
    val candles: List<Candle> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val indicators: List<IndicatorConfig> = listOf(
        IndicatorConfig("ind_ema20", IndicatorType.EMA, true, 0xFFFF9800L, params = mapOf("period" to 20.0)),
        IndicatorConfig("ind_vol", IndicatorType.VOLUME, true)
    ),
    val drawings: List<ChartDrawing> = emptyList(),
    val undoStack: List<List<ChartDrawing>> = emptyList(),
    val redoStack: List<List<ChartDrawing>> = emptyList()
)

object FormatUtils {
    fun formatPrice(price: Double): String {
        return when {
            price == 0.0 -> "0.00"
            kotlin.math.abs(price) >= 1000.0 -> String.format("%,.2f", price)
            kotlin.math.abs(price) >= 1.0 -> String.format("%.4f", price).trimEnd('0').let {
                if (it.endsWith(".")) "${it}00" else if (it.substringAfter('.').length == 1) "${it}0" else it
            }
            else -> String.format("%.6f", price).trimEnd('0').let {
                if (it.endsWith(".")) "${it}00" else it
            }
        }
    }

    fun formatCompactNumber(value: Double): String {
        val absVal = kotlin.math.abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000_000.0 -> "$sign${String.format("%.2fT", absVal / 1_000_000_000_000.0)}"
            absVal >= 1_000_000_000.0 -> "$sign${String.format("%.2fB", absVal / 1_000_000_000.0)}"
            absVal >= 1_000_000.0 -> "$sign${String.format("%.2fM", absVal / 1_000_000.0)}"
            absVal >= 1_000.0 -> "$sign${String.format("%.2fK", absVal / 1_000.0)}"
            else -> "$sign${String.format("%.2f", absVal)}"
        }
    }

    fun formatPercent(pct: Double): String {
        val sign = if (pct > 0) "+" else ""
        return "$sign${String.format("%.2f", pct)}%"
    }

    fun formatUsd(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        return "$sign$${String.format("%,.2f", kotlin.math.abs(amount))}"
    }
}
