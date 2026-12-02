package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class FinnhubQuoteDto(
    @Json(name = "c") val current: Double?,
    @Json(name = "d") val change: Double?,
    @Json(name = "dp") val changePercent: Double?,
    @Json(name = "h") val high: Double?,
    @Json(name = "l") val low: Double?,
    @Json(name = "o") val open: Double?,
    @Json(name = "pc") val previousClose: Double?,
    @Json(name = "t") val timestampSec: Long?
)

@JsonClass(generateAdapter = true)
data class FinnhubCandleDto(
    @Json(name = "c") val close: List<Double>?,
    @Json(name = "h") val high: List<Double>?,
    @Json(name = "l") val low: List<Double>?,
    @Json(name = "o") val open: List<Double>?,
    @Json(name = "t") val timeSec: List<Long>?,
    @Json(name = "v") val volume: List<Double>?,
    @Json(name = "s") val status: String?
)

@JsonClass(generateAdapter = true)
data class FinnhubNewsDto(
    @Json(name = "id") val id: Long?,
    @Json(name = "headline") val headline: String?,
    @Json(name = "summary") val summary: String?,
    @Json(name = "source") val source: String?,
    @Json(name = "url") val url: String?,
    @Json(name = "image") val image: String?,
    @Json(name = "datetime") val datetimeSec: Long?
)

@JsonClass(generateAdapter = true)
data class FinnhubMetricResponseDto(
    @Json(name = "metric") val metric: Map<String, Any?>?
)

@JsonClass(generateAdapter = true)
data class FinnhubCalendarResponseDto(
    @Json(name = "economicCalendar") val events: List<FinnhubEconomicEventDto>?
)

@JsonClass(generateAdapter = true)
data class FinnhubEconomicEventDto(
    @Json(name = "event") val event: String?,
    @Json(name = "country") val country: String?,
    @Json(name = "impact") val impact: String?,
    @Json(name = "time") val time: String?,
    @Json(name = "actual") val actual: Double?,
    @Json(name = "estimate") val estimate: Double?,
    @Json(name = "prev") val prev: Double?,
    @Json(name = "unit") val unit: String?
)

interface FinnhubApi {
    @GET("api/v1/quote")
    suspend fun getQuote(
        @Query("symbol") symbol: String,
        @Query("token") token: String
    ): FinnhubQuoteDto

    @GET("api/v1/stock/candle")
    suspend fun getStockCandles(
        @Query("symbol") symbol: String,
        @Query("resolution") resolution: String,
        @Query("from") fromSec: Long,
        @Query("to") toSec: Long,
        @Query("token") token: String
    ): FinnhubCandleDto

    @GET("api/v1/stock/metric")
    suspend fun getBasicFinancials(
        @Query("symbol") symbol: String,
        @Query("metric") metric: String = "all",
        @Query("token") token: String
    ): FinnhubMetricResponseDto

    @GET("api/v1/news")
    suspend fun getMarketNews(
        @Query("category") category: String = "general",
        @Query("token") token: String
    ): List<FinnhubNewsDto>

    @GET("api/v1/calendar/economic")
    suspend fun getEconomicCalendar(
        @Query("token") token: String
    ): FinnhubCalendarResponseDto
}

@JsonClass(generateAdapter = true)
data class CryptoCompareNewsResponse(
    @Json(name = "Data") val data: List<CryptoCompareArticleDto>?
)

@JsonClass(generateAdapter = true)
data class CryptoCompareArticleDto(
    @Json(name = "id") val id: String?,
    @Json(name = "title") val title: String?,
    @Json(name = "body") val body: String?,
    @Json(name = "source") val source: String?,
    @Json(name = "url") val url: String?,
    @Json(name = "imageurl") val imageUrl: String?,
    @Json(name = "published_on") val publishedOnSec: Long?
)

interface CryptoNewsApi {
    @GET("data/v2/news/")
    suspend fun getLatestCryptoNews(
        @Query("lang") lang: String = "EN"
    ): CryptoCompareNewsResponse
}
