package com.example.data.repository

import com.example.BuildConfig
import com.example.data.remote.BinanceRestApi
import com.example.data.remote.BinanceWebSocketClient
import com.example.data.remote.CryptoNewsApi
import com.example.data.remote.FinnhubApi
import com.example.data.remote.LiveKlineUpdate
import com.example.data.remote.parseBinanceKlineRow
import com.example.model.AssetClass
import com.example.model.Candle
import com.example.model.ChartTransformations
import com.example.model.ConnectionState
import com.example.model.DataSourceMode
import com.example.model.EconomicEvent
import com.example.model.EventImpact
import com.example.model.MarketNewsItem
import com.example.model.TickerSummary
import com.example.model.Timeframe
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.sin

class MarketDataRepository(scope: CoroutineScope) {

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val binanceApi: BinanceRestApi = Retrofit.Builder()
        .baseUrl("https://api.binance.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BinanceRestApi::class.java)

    private val finnhubApi: FinnhubApi = Retrofit.Builder()
        .baseUrl("https://finnhub.io/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(FinnhubApi::class.java)

    private val cryptoNewsApi: CryptoNewsApi = Retrofit.Builder()
        .baseUrl("https://min-api.cryptocompare.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(CryptoNewsApi::class.java)

    private val wsClient = BinanceWebSocketClient(okHttpClient, scope)
    val wsConnectionState: StateFlow<ConnectionState> = wsClient.connectionState
    val liveKlineUpdates: SharedFlow<LiveKlineUpdate> = wsClient.klineUpdates

    private val finnhubKey: String
        get() = runCatching { BuildConfig.FINNHUB_API_KEY }.getOrDefault("")

    val isFinnhubConfigured: Boolean
        get() = finnhubKey.isNotBlank() && !finnhubKey.startsWith("MY_")

    private val _tickers = MutableStateFlow<Map<String, TickerSummary>>(emptyMap())
    val tickers: StateFlow<Map<String, TickerSummary>> = _tickers.asStateFlow()

    private val _lastSyncMillis = MutableStateFlow(0L)
    val lastSyncMillis: StateFlow<Long> = _lastSyncMillis.asStateFlow()

    private val candleCache = mutableMapOf<String, Pair<Long, List<Candle>>>()
    private val cacheMutex = Mutex()
    private var lastTickerFetchMillis = 0L

    private val cryptoMetadata = mapOf(
        "BTCUSDT" to "Bitcoin / Tether",
        "ETHUSDT" to "Ethereum / Tether",
        "SOLUSDT" to "Solana / Tether",
        "BNBUSDT" to "BNB / Tether",
        "XRPUSDT" to "XRP / Tether",
        "ADAUSDT" to "Cardano / Tether",
        "DOGEUSDT" to "Dogecoin / Tether",
        "AVAXUSDT" to "Avalanche / Tether",
        "DOTUSDT" to "Polkadot / Tether",
        "LINKUSDT" to "Chainlink / Tether",
        "MATICUSDT" to "Polygon / Tether",
        "UNIUSDT" to "Uniswap / Tether",
        "LTCUSDT" to "Litecoin / Tether",
        "ATOMUSDT" to "Cosmos / Tether",
        "APTUSDT" to "Aptos / Tether",
        "ARBUSDT" to "Arbitrum / Tether",
        "OPUSDT" to "Optimism / Tether",
        "SUIUSDT" to "Sui / Tether",
        "NEARUSDT" to "NEAR Protocol / Tether",
        "INJUSDT" to "Injective / Tether"
    )

    private val stockCatalog = listOf(
        StockMeta("AAPL", "Apple Inc.", "NASDAQ", "Technology", 229.50, 3_480_000_000_000.0, 35.4, 6.48),
        StockMeta("NVDA", "NVIDIA Corp.", "NASDAQ", "Semiconductors", 138.25, 3_390_000_000_000.0, 54.2, 2.55),
        StockMeta("MSFT", "Microsoft Corp.", "NASDAQ", "Technology", 428.80, 3_190_000_000_000.0, 36.1, 11.88),
        StockMeta("GOOGL", "Alphabet Inc.", "NASDAQ", "Communication", 174.60, 2_150_000_000_000.0, 23.8, 7.34),
        StockMeta("AMZN", "Amazon.com Inc.", "NASDAQ", "Consumer Cyclical", 207.40, 2_180_000_000_000.0, 44.5, 4.66),
        StockMeta("META", "Meta Platforms", "NASDAQ", "Communication", 592.10, 1_490_000_000_000.0, 28.1, 21.07),
        StockMeta("TSLA", "Tesla Inc.", "NASDAQ", "Automotive", 342.85, 1_090_000_000_000.0, 92.4, 3.71),
        StockMeta("AMD", "Advanced Micro Devices", "NASDAQ", "Semiconductors", 141.90, 230_000_000_000.0, 47.0, 3.02),
        StockMeta("JPM", "JPMorgan Chase", "NYSE", "Financials", 246.30, 695_000_000_000.0, 13.5, 18.24),
        StockMeta("NFLX", "Netflix Inc.", "NASDAQ", "Communication", 884.10, 378_000_000_000.0, 45.2, 19.56)
    )

    private val forexCatalog = listOf(
        FxMeta("EUR/USD", "Euro / US Dollar", 1.0564, 0.00012),
        FxMeta("GBP/USD", "British Pound / US Dollar", 1.2682, 0.00015),
        FxMeta("USD/JPY", "US Dollar / Japanese Yen", 150.42, 0.018),
        FxMeta("AUD/USD", "Australian Dollar / US Dollar", 0.6512, 0.00014),
        FxMeta("USD/CHF", "US Dollar / Swiss Franc", 0.8834, 0.00016),
        FxMeta("USD/CAD", "US Dollar / Canadian Dollar", 1.4018, 0.00017)
    )

    private val indexCatalog = listOf(
        IndexMeta("SPX", "S&P 500 Index", "INDEX", 6032.40),
        IndexMeta("NDX", "Nasdaq 100 Index", "INDEX", 20945.10),
        IndexMeta("DJI", "Dow Jones Industrial Avg", "INDEX", 44782.00),
        IndexMeta("DXY", "US Dollar Currency Index", "INDEX", 106.18),
        IndexMeta("VIX", "CBOE Volatility Index", "INDEX", 14.12)
    )

    data class CandleLoadResult(
        val candles: List<Candle>,
        val sourceMode: DataSourceMode,
        val errorNotice: String? = null
    )

    suspend fun refreshAllTickers(force: Boolean = false) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && now - lastTickerFetchMillis < 4_000L && _tickers.value.isNotEmpty()) return@withContext

        val updated = LinkedHashMap<String, TickerSummary>(_tickers.value)

        // 1. Live Binance 24hr Crypto Tickers (no API key required)
        runCatching {
            val allBinance = binanceApi.getAll24hTickers()
            val usdtPairs = allBinance
                .filter { it.symbol.endsWith("USDT") && !it.symbol.contains("UPUSDT") && !it.symbol.contains("DOWNUSDT") }
                .sortedByDescending { it.quoteVolume.toDoubleOrNull() ?: 0.0 }
                .take(45)

            for (dto in usdtPairs) {
                val last = dto.lastPrice.toDoubleOrNull() ?: continue
                if (last <= 0.0) continue
                val pct = dto.priceChangePercent.toDoubleOrNull() ?: 0.0
                val absChg = dto.priceChange.toDoubleOrNull() ?: 0.0
                val high = dto.highPrice.toDoubleOrNull() ?: last
                val low = dto.lowPrice.toDoubleOrNull() ?: last
                val vol = dto.volume.toDoubleOrNull() ?: 0.0
                val qVol = dto.quoteVolume.toDoubleOrNull() ?: 0.0
                val bid = dto.bidPrice?.toDoubleOrNull()
                val ask = dto.askPrice?.toDoubleOrNull()
                val baseName = dto.symbol.removeSuffix("USDT")
                updated[dto.symbol] = TickerSummary(
                    symbol = dto.symbol,
                    displayName = cryptoMetadata[dto.symbol] ?: "$baseName / Tether",
                    assetClass = AssetClass.CRYPTO,
                    exchange = "BINANCE",
                    lastPrice = last,
                    changePercent24h = pct,
                    changeAbsolute24h = absChg,
                    high24h = high,
                    low24h = low,
                    volume24h = vol,
                    quoteVolume24h = qVol,
                    bid = bid,
                    ask = ask,
                    spread = if (bid != null && ask != null) ask - bid else null,
                    sourceMode = DataSourceMode.LIVE_WS,
                    updatedAtMillis = now
                )
            }
            lastTickerFetchMillis = now
            _lastSyncMillis.value = now
        }.onFailure {
            // Seed crypto demo tickers ONLY if we have zero live data yet so UI remains usable offline
            if (updated.values.none { it.assetClass == AssetClass.CRYPTO }) {
                seedDemoCryptoTickers(updated, now)
            }
        }

        // 2. Stocks: Live Finnhub if key configured, else honest DEMO MODE
        if (isFinnhubConfigured) {
            for (meta in stockCatalog.take(6)) {
                runCatching {
                    val q = finnhubApi.getQuote(meta.symbol, finnhubKey)
                    val last = q.current ?: meta.seedPrice
                    updated[meta.symbol] = TickerSummary(
                        symbol = meta.symbol,
                        displayName = meta.name,
                        assetClass = AssetClass.STOCK,
                        exchange = meta.exchange,
                        lastPrice = last,
                        changePercent24h = q.changePercent ?: 0.0,
                        changeAbsolute24h = q.change ?: 0.0,
                        high24h = q.high ?: last,
                        low24h = q.low ?: last,
                        volume24h = 0.0,
                        quoteVolume24h = 0.0,
                        marketCap = meta.marketCap,
                        peRatio = meta.peRatio,
                        eps = meta.eps,
                        sector = meta.sector,
                        sourceMode = DataSourceMode.FINNHUB_LIVE,
                        updatedAtMillis = now
                    )
                }.onFailure {
                    updated[meta.symbol] = buildDemoStockTicker(meta, now)
                }
            }
            stockCatalog.drop(6).forEach { meta ->
                updated.putIfAbsent(meta.symbol, buildDemoStockTicker(meta, now))
            }
        } else {
            stockCatalog.forEach { meta ->
                updated[meta.symbol] = buildDemoStockTicker(meta, now)
            }
        }

        // 3. Forex & Indices (DEMO MODE unless Finnhub configured)
        forexCatalog.forEach { fx ->
            val phase = (now / 5_000L) % 60
            val jitter = sin((phase + fx.symbol.hashCode()).toDouble()) * 0.0025 * fx.seedPrice
            val price = fx.seedPrice + jitter
            val prev = fx.seedPrice
            val pct = ((price - prev) / prev) * 100.0
            updated[fx.symbol] = TickerSummary(
                symbol = fx.symbol,
                displayName = fx.name,
                assetClass = AssetClass.FOREX,
                exchange = "FX",
                lastPrice = price,
                changePercent24h = pct,
                changeAbsolute24h = price - prev,
                high24h = price * 1.003,
                low24h = price * 0.997,
                volume24h = 0.0,
                quoteVolume24h = 0.0,
                bid = price - fx.spread / 2.0,
                ask = price + fx.spread / 2.0,
                spread = fx.spread,
                sourceMode = DataSourceMode.DEMO_MODE,
                updatedAtMillis = now
            )
        }

        indexCatalog.forEach { idx ->
            val phase = (now / 6_000L) % 60
            val jitter = cos((phase + idx.symbol.hashCode()).toDouble()) * 0.003 * idx.seedPrice
            val price = idx.seedPrice + jitter
            val pct = ((price - idx.seedPrice) / idx.seedPrice) * 100.0
            updated[idx.symbol] = TickerSummary(
                symbol = idx.symbol,
                displayName = idx.name,
                assetClass = AssetClass.INDEX,
                exchange = idx.exchange,
                lastPrice = price,
                changePercent24h = pct,
                changeAbsolute24h = price - idx.seedPrice,
                high24h = price * 1.005,
                low24h = price * 0.995,
                volume24h = 0.0,
                quoteVolume24h = 0.0,
                sourceMode = DataSourceMode.DEMO_MODE,
                updatedAtMillis = now
            )
        }

        _tickers.value = updated
    }

    suspend fun loadCandles(
        symbol: String,
        assetClass: AssetClass,
        timeframe: Timeframe
    ): CandleLoadResult = withContext(Dispatchers.IO) {
        val cacheKey = "${symbol}_${assetClass.name}_${timeframe.label}"
        val now = System.currentTimeMillis()
        cacheMutex.withLock {
            val cached = candleCache[cacheKey]
            if (cached != null && now - cached.first < 4_000L) {
                val mode = if (assetClass == AssetClass.CRYPTO) DataSourceMode.LIVE_WS else {
                    if (isFinnhubConfigured && assetClass == AssetClass.STOCK) DataSourceMode.FINNHUB_LIVE else DataSourceMode.DEMO_MODE
                }
                return@withContext CandleLoadResult(cached.second, mode)
            }
        }

        if (assetClass == AssetClass.CRYPTO) {
            val cleanSym = symbol.uppercase().replace("/", "")
            val result = runCatching {
                val limit = if (timeframe.resampleFactor > 1) 450 else 250
                val raw = binanceApi.getKlines(cleanSym, timeframe.binanceInterval, limit)
                val parsed = raw.mapNotNull { parseBinanceKlineRow(it) }
                val finalCandles = if (timeframe.resampleFactor > 1) {
                    ChartTransformations.resampleCandles(parsed, timeframe.resampleFactor, timeframe.durationMillis)
                } else parsed
                if (finalCandles.isEmpty()) throw IllegalStateException("No candles returned from Binance")
                finalCandles
            }
            return@withContext result.fold(
                onSuccess = { candles ->
                    cacheMutex.withLock { candleCache[cacheKey] = now to candles }
                    wsClient.subscribeKline(cleanSym, timeframe)
                    CandleLoadResult(candles, DataSourceMode.LIVE_WS)
                },
                onFailure = { err ->
                    wsClient.disconnect()
                    val seed = _tickers.value[cleanSym]?.lastPrice ?: 96_400.0
                    val fallback = generateDemoCandles(cleanSym, timeframe, seed)
                    CandleLoadResult(
                        candles = fallback,
                        sourceMode = DataSourceMode.DEMO_MODE,
                        errorNotice = "Live Binance feed unavailable (${err.localizedMessage ?: "network error"}) — showing DEMO MODE"
                    )
                }
            )
        }

        wsClient.disconnect()

        if (assetClass == AssetClass.STOCK && isFinnhubConfigured) {
            val res = when (timeframe) {
                Timeframe.S1, Timeframe.S5, Timeframe.M1 -> "1"
                Timeframe.M3, Timeframe.M5 -> "5"
                Timeframe.M15 -> "15"
                Timeframe.M30, Timeframe.M45 -> "30"
                Timeframe.H1, Timeframe.H2, Timeframe.H4 -> "60"
                Timeframe.D1 -> "D"
                Timeframe.W1 -> "W"
                Timeframe.MN1 -> "M"
            }
            val toSec = now / 1000L
            val fromSec = toSec - (timeframe.durationMillis / 1000L) * 240L
            val finnhubResult = runCatching {
                val dto = finnhubApi.getStockCandles(symbol, res, fromSec, toSec, finnhubKey)
                val times = dto.timeSec ?: emptyList()
                val opens = dto.open ?: emptyList()
                val highs = dto.high ?: emptyList()
                val lows = dto.low ?: emptyList()
                val closes = dto.close ?: emptyList()
                val vols = dto.volume ?: emptyList()
                if (dto.status != "ok" || times.isEmpty()) throw IllegalStateException("Finnhub status: ${dto.status}")
                times.indices.map { i ->
                    Candle(
                        timeMillis = times[i] * 1000L,
                        open = opens.getOrElse(i) { closes[i] },
                        high = highs.getOrElse(i) { closes[i] },
                        low = lows.getOrElse(i) { closes[i] },
                        close = closes[i],
                        volume = vols.getOrElse(i) { 0.0 }
                    )
                }
            }
            if (finnhubResult.isSuccess) {
                val candles = finnhubResult.getOrThrow()
                cacheMutex.withLock { candleCache[cacheKey] = now to candles }
                return@withContext CandleLoadResult(candles, DataSourceMode.FINNHUB_LIVE)
            }
        }

        val seedPrice = _tickers.value[symbol]?.lastPrice
            ?: stockCatalog.firstOrNull { it.symbol == symbol }?.seedPrice
            ?: forexCatalog.firstOrNull { it.symbol == symbol }?.seedPrice
            ?: indexCatalog.firstOrNull { it.symbol == symbol }?.seedPrice
            ?: 100.0

        val demoCandles = generateDemoCandles(symbol, timeframe, seedPrice)
        CandleLoadResult(
            candles = demoCandles,
            sourceMode = DataSourceMode.DEMO_MODE,
            errorNotice = "DEMO MODE: Simulated candles for $symbol. Configure FINNHUB_API_KEY in AI Studio Secrets for live ${assetClass.label} data."
        )
    }

    fun disconnectWebSocket() {
        wsClient.disconnect()
    }

    fun updateTickerFromCandle(symbol: String, candle: Candle) {
        val current = _tickers.value[symbol] ?: return
        val prevClose = current.lastPrice - current.changeAbsolute24h
        val newAbs = candle.close - prevClose
        val newPct = if (prevClose > 0.0) (newAbs / prevClose) * 100.0 else current.changePercent24h
        val updatedTicker = current.copy(
            lastPrice = candle.close,
            high24h = maxOf(current.high24h, candle.high),
            low24h = minOf(current.low24h, candle.low),
            changeAbsolute24h = newAbs,
            changePercent24h = newPct,
            sourceMode = DataSourceMode.LIVE_WS,
            updatedAtMillis = System.currentTimeMillis()
        )
        _tickers.value = _tickers.value + (symbol to updatedTicker)
    }

    suspend fun fetchNews(categoryFilter: AssetClass?): Pair<List<MarketNewsItem>, Boolean> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MarketNewsItem>()
        var isLive = false

        // Live CryptoCompare public news API (works without API key)
        if (categoryFilter == null || categoryFilter == AssetClass.CRYPTO) {
            runCatching {
                val response = cryptoNewsApi.getLatestCryptoNews()
                response.data?.take(20)?.forEach { art ->
                    val title = art.title?.trim().orEmpty()
                    if (title.isNotEmpty()) {
                        items.add(
                            MarketNewsItem(
                                id = "cc_${art.id ?: title.hashCode()}",
                                title = title,
                                summary = art.body?.take(220)?.trim().orEmpty(),
                                source = art.source ?: "CryptoCompare",
                                url = art.url.orEmpty(),
                                imageUrl = art.imageUrl,
                                category = AssetClass.CRYPTO,
                                publishedAtMillis = (art.publishedOnSec ?: (System.currentTimeMillis() / 1000L)) * 1000L
                            )
                        )
                    }
                }
                if (items.isNotEmpty()) isLive = true
            }
        }

        // Live Finnhub market news when configured
        if (isFinnhubConfigured && (categoryFilter == null || categoryFilter != AssetClass.CRYPTO)) {
            val cat = when (categoryFilter) {
                AssetClass.FOREX -> "forex"
                else -> "general"
            }
            runCatching {
                finnhubApi.getMarketNews(cat, finnhubKey).take(15).forEach { dto ->
                    val headline = dto.headline?.trim().orEmpty()
                    if (headline.isNotEmpty()) {
                        items.add(
                            MarketNewsItem(
                                id = "fh_${dto.id ?: headline.hashCode()}",
                                title = headline,
                                summary = dto.summary?.take(220)?.trim().orEmpty(),
                                source = dto.source ?: "Finnhub",
                                url = dto.url.orEmpty(),
                                imageUrl = dto.image,
                                category = categoryFilter ?: AssetClass.STOCK,
                                publishedAtMillis = (dto.datetimeSec ?: (System.currentTimeMillis() / 1000L)) * 1000L
                            )
                        )
                        isLive = true
                    }
                }
            }
        }

        items.sortedByDescending { it.publishedAtMillis } to isLive
    }

    suspend fun fetchEconomicCalendar(): Pair<List<EconomicEvent>, Boolean> = withContext(Dispatchers.IO) {
        if (isFinnhubConfigured) {
            val res = runCatching {
                val dto = finnhubApi.getEconomicCalendar(finnhubKey)
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                (dto.events ?: emptyList()).take(25).mapIndexed { idx, ev ->
                    val timeMs = ev.time?.let { runCatching { sdf.parse(it)?.time }.getOrNull() }
                        ?: System.currentTimeMillis()
                    val impact = when (ev.impact?.lowercase()) {
                        "high" -> EventImpact.HIGH
                        "medium" -> EventImpact.MEDIUM
                        else -> EventImpact.LOW
                    }
                    val unit = ev.unit.orEmpty()
                    EconomicEvent(
                        id = "fh_ev_$idx",
                        title = ev.event ?: "Economic Release",
                        country = ev.country ?: "US",
                        currency = countryToCurrency(ev.country ?: "US"),
                        impact = impact,
                        timeMillis = timeMs,
                        actual = ev.actual?.let { "$it$unit" },
                        forecast = ev.estimate?.let { "$it$unit" },
                        previous = ev.prev?.let { "$it$unit" },
                        source = "Finnhub Calendar",
                        isDemo = false
                    )
                }
            }
            if (res.isSuccess && res.getOrThrow().isNotEmpty()) {
                return@withContext res.getOrThrow() to true
            }
        }
        emptyList<EconomicEvent>() to false
    }

    fun exportScreenerToCsv(rows: List<TickerSummary>): String {
        val sb = StringBuilder()
        sb.appendLine("Symbol,Name,AssetClass,Exchange,LastPrice,Change24hPct,High24h,Low24h,Volume24h,MarketCap,PERatio,EPS,Sector,Source")
        for (r in rows) {
            sb.appendLine(
                listOf(
                    r.symbol,
                    "\"${r.displayName.replace("\"", "'")}\"",
                    r.assetClass.name,
                    r.exchange,
                    r.lastPrice,
                    String.format(Locale.US, "%.2f", r.changePercent24h),
                    r.high24h,
                    r.low24h,
                    r.volume24h,
                    r.marketCap ?: "",
                    r.peRatio ?: "",
                    r.eps ?: "",
                    r.sector ?: "",
                    r.sourceMode.badgeLabel
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun countryToCurrency(country: String): String = when (country.uppercase()) {
        "US", "USA" -> "USD"
        "EU", "EMU", "DE", "FR" -> "EUR"
        "UK", "GB" -> "GBP"
        "JP", "JPN" -> "JPY"
        "CN", "CHN" -> "CNY"
        "CA", "CAN" -> "CAD"
        "AU", "AUS" -> "AUD"
        else -> country.take(3).uppercase()
    }

    private fun buildDemoStockTicker(meta: StockMeta, now: Long): TickerSummary {
        val phase = (now / 5_000L) % 60
        val deltaPct = sin((phase + meta.symbol.hashCode()).toDouble()) * 1.45
        val price = meta.seedPrice * (1.0 + deltaPct / 100.0)
        return TickerSummary(
            symbol = meta.symbol,
            displayName = meta.name,
            assetClass = AssetClass.STOCK,
            exchange = meta.exchange,
            lastPrice = price,
            changePercent24h = deltaPct,
            changeAbsolute24h = price - meta.seedPrice,
            high24h = price * 1.012,
            low24h = price * 0.988,
            volume24h = 24_500_000.0,
            quoteVolume24h = 24_500_000.0 * price,
            marketCap = meta.marketCap,
            peRatio = meta.peRatio,
            eps = meta.eps,
            sector = meta.sector,
            sourceMode = DataSourceMode.DEMO_MODE,
            updatedAtMillis = now
        )
    }

    private fun seedDemoCryptoTickers(map: MutableMap<String, TickerSummary>, now: Long) {
        val seeds = listOf(
            Triple("BTCUSDT", "Bitcoin / Tether", 96450.0),
            Triple("ETHUSDT", "Ethereum / Tether", 3640.0),
            Triple("SOLUSDT", "Solana / Tether", 232.40),
            Triple("BNBUSDT", "BNB / Tether", 648.10),
            Triple("XRPUSDT", "XRP / Tether", 2.18)
        )
        seeds.forEach { (sym, name, price) ->
            map[sym] = TickerSummary(
                symbol = sym,
                displayName = name,
                assetClass = AssetClass.CRYPTO,
                exchange = "DEMO",
                lastPrice = price,
                changePercent24h = 1.25,
                changeAbsolute24h = price * 0.0125,
                high24h = price * 1.02,
                low24h = price * 0.98,
                volume24h = 15000.0,
                quoteVolume24h = 15000.0 * price,
                sourceMode = DataSourceMode.DEMO_MODE,
                updatedAtMillis = now
            )
        }
    }

    private fun generateDemoCandles(symbol: String, timeframe: Timeframe, anchorPrice: Double): List<Candle> {
        val count = 160
        val now = System.currentTimeMillis()
        val alignedEnd = (now / timeframe.durationMillis) * timeframe.durationMillis
        val candles = ArrayList<Candle>(count)
        var price = anchorPrice * 0.96
        val seed = symbol.hashCode()
        for (i in count downTo 1) {
            val t = alignedEnd - i * timeframe.durationMillis
            val wave = sin((i + seed) * 0.23) * 0.0045 + cos((i * 0.09) + seed) * 0.003
            val open = price
            val close = (open * (1.0 + wave)).coerceAtLeast(anchorPrice * 0.5)
            val wickUp = absWave(i + seed) * 0.0035 * open
            val wickDown = absWave(i * 2 + seed) * 0.0035 * open
            val high = maxOf(open, close) + wickUp
            val low = minOf(open, close) - wickDown
            val volume = (1000.0 + absWave(i + 7) * 5000.0)
            candles.add(Candle(t, open, high, low, close, volume))
            price = close
        }
        return candles
    }

    private fun absWave(n: Int): Double = kotlin.math.abs(sin(n.toDouble()))

    private data class StockMeta(
        val symbol: String,
        val name: String,
        val exchange: String,
        val sector: String,
        val seedPrice: Double,
        val marketCap: Double,
        val peRatio: Double,
        val eps: Double
    )

    private data class FxMeta(
        val symbol: String,
        val name: String,
        val seedPrice: Double,
        val spread: Double
    )

    private data class IndexMeta(
        val symbol: String,
        val name: String,
        val exchange: String,
        val seedPrice: Double
    )
}
