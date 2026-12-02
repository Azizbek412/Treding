package com.example.model

enum class AssetClass(val label: String) {
    CRYPTO("Crypto"),
    STOCK("Stocks"),
    FOREX("Forex"),
    INDEX("Indices")
}

enum class DataSourceMode(val badgeLabel: String, val isLive: Boolean) {
    LIVE_WS("LIVE • BINANCE WS", true),
    LIVE_REST("LIVE • REST", true),
    FINNHUB_LIVE("LIVE • FINNHUB", true),
    DEMO_MODE("DEMO MODE", false)
}

enum class ConnectionState(val label: String) {
    CONNECTED("Connected"),
    CONNECTING("Connecting"),
    RECONNECTING("Reconnecting"),
    DISCONNECTED("Offline"),
    DEMO("Demo Mode")
}

enum class Timeframe(
    val label: String,
    val binanceInterval: String,
    val durationMillis: Long,
    val resampleFactor: Int = 1
) {
    S1("1s", "1s", 1_000L),
    S5("5s", "1s", 5_000L, resampleFactor = 5),
    M1("1m", "1m", 60_000L),
    M3("3m", "3m", 180_000L),
    M5("5m", "5m", 300_000L),
    M15("15m", "15m", 900_000L),
    M30("30m", "30m", 1_800_000L),
    M45("45m", "15m", 2_700_000L, resampleFactor = 3),
    H1("1h", "1h", 3_600_000L),
    H2("2h", "2h", 7_200_000L),
    H4("4h", "4h", 14_400_000L),
    D1("1D", "1d", 86_400_000L),
    W1("1W", "1w", 604_800_000L),
    MN1("1M", "1M", 2_592_000_000L);

    companion object {
        fun fromLabel(label: String): Timeframe =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: H1
    }
}

enum class ChartType(val label: String) {
    CANDLESTICK("Candles"),
    HOLLOW_CANDLES("Hollow Candles"),
    OHLC_BARS("OHLC Bars"),
    LINE("Line"),
    AREA("Area"),
    BASELINE("Baseline"),
    HEIKIN_ASHI("Heikin Ashi"),
    RENKO("Renko"),
    HISTOGRAM("Histogram");

    companion object {
        fun fromName(name: String): ChartType =
            entries.firstOrNull { it.name == name } ?: CANDLESTICK
    }
}

data class Candle(
    val timeMillis: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val isClosed: Boolean = true
) {
    val isBullish: Boolean get() = close >= open
}

data class TickerSummary(
    val symbol: String,
    val displayName: String,
    val assetClass: AssetClass,
    val exchange: String,
    val lastPrice: Double,
    val changePercent24h: Double,
    val changeAbsolute24h: Double,
    val high24h: Double,
    val low24h: Double,
    val volume24h: Double,
    val quoteVolume24h: Double,
    val bid: Double? = null,
    val ask: Double? = null,
    val spread: Double? = null,
    val marketCap: Double? = null,
    val peRatio: Double? = null,
    val eps: Double? = null,
    val sector: String? = null,
    val sourceMode: DataSourceMode = DataSourceMode.LIVE_WS,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class MarketNewsItem(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    val imageUrl: String? = null,
    val category: AssetClass,
    val publishedAtMillis: Long
)

enum class EventImpact(val label: String) {
    HIGH("HIGH"),
    MEDIUM("MED"),
    LOW("LOW")
}

data class EconomicEvent(
    val id: String,
    val title: String,
    val country: String,
    val currency: String,
    val impact: EventImpact,
    val timeMillis: Long,
    val actual: String? = null,
    val forecast: String? = null,
    val previous: String? = null,
    val source: String,
    val isDemo: Boolean = false
)

enum class WorkspaceLayoutMode(val label: String, val paneCount: Int) {
    SINGLE("Single", 1),
    DUAL_VERTICAL("2 Split", 2),
    QUAD("4 Grid", 4)
}
