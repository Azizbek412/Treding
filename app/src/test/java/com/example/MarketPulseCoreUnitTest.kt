package com.example

import com.example.domain.IndicatorEngine
import com.example.model.Candle
import com.example.model.ChartDrawing
import com.example.model.ChartJsonSerializer
import com.example.model.ChartPoint
import com.example.model.ChartTransformations
import com.example.model.DrawingTool
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketPulseCoreUnitTest {

    private fun sampleCandles(count: Int = 60): List<Candle> {
        return (0 until count).map { i ->
            val base = 100.0 + i * 1.2 + kotlin.math.sin(i * 0.4) * 3.0
            Candle(
                timeMillis = 1_700_000_000_000L + i * 900_000L,
                open = base - 0.5,
                high = base + 1.5,
                low = base - 1.5,
                close = base + 0.5,
                volume = 1_000.0 + i * 50.0
            )
        }
    }

    @Test
    fun `sma and ema compute accurate values`() {
        val values = listOf(10.0, 20.0, 30.0, 40.0, 50.0)
        val sma3 = IndicatorEngine.sma(values, 3)
        assertEquals(20.0, sma3[2]!!, 0.001)
        assertEquals(30.0, sma3[3]!!, 0.001)
        assertEquals(40.0, sma3[4]!!, 0.001)

        val ema3 = IndicatorEngine.ema(values, 3)
        assertEquals(20.0, ema3[2]!!, 0.001)
        assertTrue(ema3[4]!! > 35.0)
    }

    @Test
    fun `rsi macd bollinger and supertrend return valid series`() {
        val candles = sampleCandles(80)
        val rsiSeries = IndicatorEngine.calculate(candles, IndicatorConfig("r", IndicatorType.RSI))
        val latestRsi = rsiSeries.primary.last()!!
        assertTrue(latestRsi in 0.0..100.0)

        val macdSeries = IndicatorEngine.calculate(candles, IndicatorConfig("m", IndicatorType.MACD))
        assertNotNull(macdSeries.primary.last())
        assertNotNull(macdSeries.secondary.last())
        assertNotNull(macdSeries.histogram.last())

        val bbSeries = IndicatorEngine.calculate(candles, IndicatorConfig("b", IndicatorType.BOLLINGER_BANDS))
        val upper = bbSeries.secondary.last()!!
        val basis = bbSeries.primary.last()!!
        val lower = bbSeries.tertiary.last()!!
        assertTrue(upper > basis && basis > lower)

        val stSeries = IndicatorEngine.calculate(candles, IndicatorConfig("s", IndicatorType.SUPERTREND))
        assertNotNull(stSeries.primary.last())
    }

    @Test
    fun `heikin ashi renko and candle resampling work correctly`() {
        val candles = sampleCandles(30)
        val ha = ChartTransformations.toHeikinAshi(candles)
        assertEquals(candles.size, ha.size)

        val renko = ChartTransformations.toRenko(candles, brickSizeInput = 2.0)
        assertTrue(renko.isNotEmpty())

        val resampled = ChartTransformations.resampleCandles(candles, factor = 3, targetDurationMillis = 2_700_000L)
        assertTrue(resampled.size < candles.size)
    }

    @Test
    fun `chart json serializer round trips indicators and drawings`() {
        val inds = listOf(IndicatorConfig("i1", IndicatorType.EMA, true, 0xFFFF9800L, params = mapOf("period" to 21.0)))
        val draws = listOf(
            ChartDrawing(
                id = "d1",
                tool = DrawingTool.TREND_LINE,
                points = listOf(ChartPoint(1000L, 50.0), ChartPoint(2000L, 60.0)),
                colorHex = 0xFF2962FFL
            )
        )
        val decodedInds = ChartJsonSerializer.deserializeIndicators(ChartJsonSerializer.serializeIndicators(inds))
        val decodedDraws = ChartJsonSerializer.deserializeDrawings(ChartJsonSerializer.serializeDrawings(draws))
        assertEquals(1, decodedInds.size)
        assertEquals(21.0, decodedInds[0].params["period"]!!, 0.001)
        assertEquals(1, decodedDraws.size)
        assertEquals(DrawingTool.TREND_LINE, decodedDraws[0].tool)
        assertEquals(2, decodedDraws[0].points.size)
    }
}
