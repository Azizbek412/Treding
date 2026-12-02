package com.example.data.remote

import com.example.model.Candle
import com.example.model.ConnectionState
import com.example.model.Timeframe
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class Binance24hTickerDto(
    @Json(name = "symbol") val symbol: String,
    @Json(name = "lastPrice") val lastPrice: String,
    @Json(name = "priceChange") val priceChange: String,
    @Json(name = "priceChangePercent") val priceChangePercent: String,
    @Json(name = "highPrice") val highPrice: String,
    @Json(name = "lowPrice") val lowPrice: String,
    @Json(name = "volume") val volume: String,
    @Json(name = "quoteVolume") val quoteVolume: String,
    @Json(name = "bidPrice") val bidPrice: String? = null,
    @Json(name = "askPrice") val askPrice: String? = null
)

interface BinanceRestApi {
    @GET("api/v3/klines")
    suspend fun getKlines(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String,
        @Query("limit") limit: Int = 300
    ): List<List<Any>>

    @GET("api/v3/ticker/24hr")
    suspend fun getAll24hTickers(): List<Binance24hTickerDto>
}

data class LiveKlineUpdate(
    val symbol: String,
    val interval: String,
    val candle: Candle
)

class BinanceWebSocketClient(
    private val okHttpClient: OkHttpClient,
    private val scope: CoroutineScope
) {
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var activeSymbol: String? = null
    private var activeInterval: String? = null
    private var reconnectAttempt = 0
    private var manualClose = false

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _klineUpdates = MutableSharedFlow<LiveKlineUpdate>(extraBufferCapacity = 64)
    val klineUpdates: SharedFlow<LiveKlineUpdate> = _klineUpdates.asSharedFlow()

    fun subscribeKline(symbol: String, timeframe: Timeframe) {
        val cleanSymbol = symbol.uppercase().replace("/", "")
        val interval = timeframe.binanceInterval
        if (activeSymbol == cleanSymbol && activeInterval == interval &&
            (_connectionState.value == ConnectionState.CONNECTED || _connectionState.value == ConnectionState.CONNECTING)
        ) {
            return
        }
        activeSymbol = cleanSymbol
        activeInterval = interval
        reconnectAttempt = 0
        manualClose = false
        connect()
    }

    fun disconnect() {
        manualClose = true
        reconnectJob?.cancel()
        webSocket?.close(1000, "Unsubscribed")
        webSocket = null
        activeSymbol = null
        activeInterval = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    private fun connect() {
        val symbol = activeSymbol ?: return
        val interval = activeInterval ?: return
        reconnectJob?.cancel()
        webSocket?.cancel()

        _connectionState.value = if (reconnectAttempt == 0) {
            ConnectionState.CONNECTING
        } else {
            ConnectionState.RECONNECTING
        }

        val url = "wss://stream.binance.com:9443/ws/${symbol.lowercase()}@kline_$interval"
        val request = Request.Builder().url(url).build()

        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                _connectionState.value = ConnectionState.CONNECTED
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val k = root.optJSONObject("k") ?: return
                    val candle = Candle(
                        timeMillis = k.getLong("t"),
                        open = k.getString("o").toDouble(),
                        high = k.getString("h").toDouble(),
                        low = k.getString("l").toDouble(),
                        close = k.getString("c").toDouble(),
                        volume = k.getString("v").toDouble(),
                        isClosed = k.optBoolean("x", false)
                    )
                    _klineUpdates.tryEmit(
                        LiveKlineUpdate(
                            symbol = root.optString("s", symbol),
                            interval = k.optString("i", interval),
                            candle = candle
                        )
                    )
                } catch (_: Exception) {
                    // Ignore malformed frame safely
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!manualClose) {
                    scheduleReconnect()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!manualClose) {
                    scheduleReconnect()
                }
            }
        })
    }

    private fun scheduleReconnect() {
        if (manualClose || activeSymbol == null) return
        _connectionState.value = ConnectionState.RECONNECTING
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            val backoffMs = (1000L * (1L shl reconnectAttempt.coerceAtMost(5))).coerceAtMost(30_000L)
            reconnectAttempt++
            delay(backoffMs)
            if (!manualClose) {
                connect()
            }
        }
    }
}

fun parseBinanceKlineRow(row: List<Any>): Candle? {
    if (row.size < 6) return null
    val openTime = (row[0] as? Number)?.toLong() ?: row[0].toString().toDoubleOrNull()?.toLong() ?: return null
    val open = row[1].toString().toDoubleOrNull() ?: return null
    val high = row[2].toString().toDoubleOrNull() ?: return null
    val low = row[3].toString().toDoubleOrNull() ?: return null
    val close = row[4].toString().toDoubleOrNull() ?: return null
    val volume = row[5].toString().toDoubleOrNull() ?: 0.0
    return Candle(
        timeMillis = openTime,
        open = open,
        high = high,
        low = low,
        close = close,
        volume = volume,
        isClosed = true
    )
}
