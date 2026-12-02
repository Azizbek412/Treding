package com.example.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object ChartJsonSerializer {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val indicatorListType = Types.newParameterizedType(List::class.java, IndicatorConfig::class.java)
    private val indicatorAdapter = moshi.adapter<List<IndicatorConfig>>(indicatorListType)

    private val drawingListType = Types.newParameterizedType(List::class.java, ChartDrawing::class.java)
    private val drawingAdapter = moshi.adapter<List<ChartDrawing>>(drawingListType)

    private data class PaneDto(
        val paneIndex: Int = 0,
        val symbol: String = "BTCUSDT",
        val assetClass: String = AssetClass.CRYPTO.name,
        val timeframeLabel: String = Timeframe.H1.label,
        val chartType: String = ChartType.CANDLESTICK.name,
        val indicators: List<IndicatorConfig> = emptyList(),
        val drawings: List<ChartDrawing> = emptyList()
    )

    private val paneListType = Types.newParameterizedType(List::class.java, PaneDto::class.java)
    private val paneAdapter = moshi.adapter<List<PaneDto>>(paneListType)

    fun serializeIndicators(list: List<IndicatorConfig>): String =
        runCatching { indicatorAdapter.toJson(list) }.getOrDefault("[]")

    fun deserializeIndicators(json: String): List<IndicatorConfig> {
        if (json.isBlank()) return emptyList()
        return runCatching { indicatorAdapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun serializeDrawings(list: List<ChartDrawing>): String =
        runCatching { drawingAdapter.toJson(list) }.getOrDefault("[]")

    fun deserializeDrawings(json: String): List<ChartDrawing> {
        if (json.isBlank()) return emptyList()
        return runCatching { drawingAdapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun serializePanes(panes: List<ChartPaneState>): String {
        val dtos = panes.map {
            PaneDto(
                paneIndex = it.paneIndex,
                symbol = it.symbol,
                assetClass = it.assetClass.name,
                timeframeLabel = it.timeframe.label,
                chartType = it.chartType.name,
                indicators = it.indicators,
                drawings = it.drawings
            )
        }
        return runCatching { paneAdapter.toJson(dtos) }.getOrDefault("[]")
    }

    fun deserializePanes(json: String): List<ChartPaneState> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val dtos = paneAdapter.fromJson(json) ?: return emptyList()
            dtos.map { dto ->
                val ac = AssetClass.entries.firstOrNull { it.name == dto.assetClass } ?: AssetClass.CRYPTO
                ChartPaneState(
                    paneIndex = dto.paneIndex,
                    symbol = dto.symbol,
                    assetClass = ac,
                    timeframe = Timeframe.fromLabel(dto.timeframeLabel),
                    chartType = ChartType.fromName(dto.chartType),
                    indicators = dto.indicators,
                    drawings = dto.drawings
                )
            }
        }.getOrDefault(emptyList())
    }
}
