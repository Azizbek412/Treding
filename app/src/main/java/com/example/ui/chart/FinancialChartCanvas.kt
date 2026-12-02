package com.example.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AlertEntity
import com.example.data.local.PositionEntity
import com.example.domain.IndicatorEngine
import com.example.model.Candle
import com.example.model.ChartDrawing
import com.example.model.ChartPaneState
import com.example.model.ChartPoint
import com.example.model.ChartTransformations
import com.example.model.ChartType
import com.example.model.DrawingTool
import com.example.model.FormatUtils
import com.example.model.IndicatorSeries
import com.example.model.IndicatorType
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MonoNumericStyle
import com.example.viewmodel.DrawingToolbarState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FinancialChartCanvas(
    pane: ChartPaneState,
    drawingState: DrawingToolbarState,
    alerts: List<AlertEntity>,
    openPosition: PositionEntity?,
    onAddDrawing: (ChartDrawing) -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current

    val transformedCandles = remember(pane.candles, pane.chartType) {
        when (pane.chartType) {
            ChartType.HEIKIN_ASHI -> ChartTransformations.toHeikinAshi(pane.candles)
            ChartType.RENKO -> ChartTransformations.toRenko(pane.candles)
            else -> pane.candles
        }
    }

    val activeIndicators = remember(pane.indicators) {
        pane.indicators.filter { it.enabled }
    }
    val indicatorSeriesList = remember(transformedCandles, activeIndicators) {
        if (transformedCandles.isEmpty()) emptyList()
        else activeIndicators.map { cfg -> IndicatorEngine.calculate(transformedCandles, cfg) }
    }
    val overlaySeries = remember(indicatorSeriesList) {
        indicatorSeriesList.filter { it.config.type.overlayOnMainChart }
    }
    val subPaneSeries = remember(indicatorSeriesList) {
        indicatorSeriesList.filter { !it.config.type.overlayOnMainChart }
    }

    // Viewport state: how many candles visible, right scroll offset, and manual Y-scale zoom/offset
    var visibleCount by remember(pane.paneIndex, pane.symbol, pane.timeframe) { mutableFloatStateOf(72f) }
    var scrollOffsetCandles by remember(pane.paneIndex, pane.symbol, pane.timeframe) { mutableFloatStateOf(0f) }
    var yScaleFactor by remember(pane.paneIndex, pane.symbol, pane.timeframe) { mutableFloatStateOf(1f) }
    var yPanFraction by remember(pane.paneIndex, pane.symbol, pane.timeframe) { mutableFloatStateOf(0f) }

    // Crosshair & Drawing interactive state
    var crosshairPixel by remember { mutableStateOf<Offset?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val pendingPoints = remember(drawingState.activeTool, pane.symbol) { mutableStateListOf<ChartPoint>() }
    val activeBrushPoints = remember { mutableStateListOf<ChartPoint>() }
    var pendingTextAnchor by remember { mutableStateOf<ChartPoint?>(null) }
    var textDialogInput by remember { mutableStateOf("") }

    LaunchedEffect(transformedCandles.size) {
        val maxOffset = (transformedCandles.size - 10).coerceAtLeast(0).toFloat()
        if (scrollOffsetCandles > maxOffset) scrollOffsetCandles = maxOffset
    }

    if (pane.isLoading && transformedCandles.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(marketColors.canvasBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = marketColors.accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Loading ${pane.symbol} ${pane.timeframe.label}...",
                    style = MaterialTheme.typography.bodySmall,
                    color = marketColors.textSecondary
                )
            }
        }
        return
    }

    if (transformedCandles.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(marketColors.canvasBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text(
                    text = pane.errorMessage ?: "No candle data available for ${pane.symbol}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = marketColors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRetryLoad, modifier = Modifier.testTag("chart_retry_button")) {
                    Text("Retry Feed")
                }
            }
        }
        return
    }

    val totalCount = transformedCandles.size
    val clampedVisible = visibleCount.roundToInt().coerceIn(12, min(250, max(12, totalCount)))
    val maxScroll = (totalCount - clampedVisible).coerceAtLeast(0)
    val startIndex = (totalCount - clampedVisible - scrollOffsetCandles.roundToInt()).coerceIn(0, maxScroll)
    val endIndex = (startIndex + clampedVisible).coerceAtMost(totalCount)
    val visibleCandles = transformedCandles.subList(startIndex, endIndex)

    // Compute visible price range (candles + overlay indicators)
    var rawMinPrice = visibleCandles.minOf { it.low }
    var rawMaxPrice = visibleCandles.maxOf { it.high }
    for (ser in overlaySeries) {
        for (idx in startIndex until endIndex) {
            listOf(ser.primary.getOrNull(idx), ser.secondary.getOrNull(idx), ser.tertiary.getOrNull(idx)).forEach { v ->
                if (v != null && v.isFinite()) {
                    rawMinPrice = min(rawMinPrice, v)
                    rawMaxPrice = max(rawMaxPrice, v)
                }
            }
        }
    }
    if (rawMaxPrice <= rawMinPrice) {
        rawMaxPrice = rawMinPrice * 1.01 + 0.01
    }
    val baseSpan = (rawMaxPrice - rawMinPrice) * 1.12
    val centerPrice = (rawMaxPrice + rawMinPrice) / 2.0 + baseSpan * yPanFraction
    val zoomedSpan = (baseSpan / yScaleFactor.coerceIn(0.3f, 5.0f)).coerceAtLeast(1e-8)
    val minPrice = centerPrice - zoomedSpan / 2.0
    val maxPrice = centerPrice + zoomedSpan / 2.0

    val yAxisWidthPx = 155f
    val xAxisHeightPx = 48f
    val subPaneCount = subPaneSeries.size.coerceAtMost(3)

    // Determine inspected candle for HUD
    val inspectedIndexInView = crosshairPixel?.let { pt ->
        val chartW = (canvasSize.width - yAxisWidthPx).coerceAtLeast(1f)
        val frac = (pt.x / chartW).coerceIn(0f, 0.999f)
        (frac * visibleCandles.size).toInt().coerceIn(0, visibleCandles.lastIndex)
    } ?: visibleCandles.lastIndex
    val inspectedGlobalIndex = startIndex + inspectedIndexInView
    val inspectedCandle = visibleCandles[inspectedIndexInView]

    // Helper: screen pixel <-> ChartPoint conversion
    fun chartWidthPx() = (canvasSize.width - yAxisWidthPx).coerceAtLeast(1f)
    fun mainChartHeightPx(): Float {
        val usableH = (canvasSize.height - xAxisHeightPx).coerceAtLeast(80f)
        val subRatio = if (subPaneCount == 0) 0f else (0.20f * subPaneCount).coerceAtMost(0.45f)
        return usableH * (1f - subRatio)
    }

    fun priceToY(price: Double, mainH: Float): Float {
        val frac = ((price - minPrice) / (maxPrice - minPrice)).toFloat()
        return mainH * (1f - frac)
    }

    fun yToPrice(y: Float, mainH: Float): Double {
        val frac = 1.0 - (y / mainH).toDouble()
        return minPrice + frac * (maxPrice - minPrice)
    }

    fun timeToX(timeMillis: Long, chartW: Float): Float {
        if (visibleCandles.isEmpty()) return 0f
        val stepW = chartW / visibleCandles.size.toFloat()
        val exactIdx = visibleCandles.indexOfFirst { it.timeMillis >= timeMillis }
        if (exactIdx >= 0) {
            return (exactIdx + 0.5f) * stepW
        }
        val firstT = visibleCandles.first().timeMillis
        val dt = pane.timeframe.durationMillis.coerceAtLeast(1000L)
        val idxOffset = (timeMillis - firstT).toFloat() / dt.toFloat()
        return (idxOffset + 0.5f) * stepW
    }

    fun pixelToChartPoint(offset: Offset): ChartPoint {
        val chartW = chartWidthPx()
        val mainH = mainChartHeightPx()
        val stepW = chartW / visibleCandles.size.toFloat()
        val rawIdx = (offset.x / stepW).toInt()
        val clampedIdx = rawIdx.coerceIn(0, visibleCandles.lastIndex)
        val candle = visibleCandles[clampedIdx]
        val time = if (rawIdx in visibleCandles.indices) {
            candle.timeMillis
        } else {
            val diff = rawIdx - clampedIdx
            candle.timeMillis + diff * pane.timeframe.durationMillis
        }
        var price = yToPrice(offset.y.coerceIn(0f, mainH), mainH)
        if (drawingState.magnetMode && rawIdx in visibleCandles.indices) {
            val candidates = listOf(candle.open, candle.high, candle.low, candle.close)
            price = candidates.minByOrNull { abs(it - price) } ?: price
        }
        return ChartPoint(time, price)
    }

    // Text Annotation Dialog
    if (pendingTextAnchor != null) {
        AlertDialog(
            onDismissRequest = { pendingTextAnchor = null },
            title = { Text("Add Chart Annotation") },
            text = {
                OutlinedTextField(
                    value = textDialogInput,
                    onValueChange = { textDialogInput = it },
                    label = { Text("Note / Label") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val anchor = pendingTextAnchor
                    if (anchor != null && textDialogInput.isNotBlank()) {
                        onAddDrawing(
                            ChartDrawing(
                                id = "draw_${UUID.randomUUID().toString().take(6)}",
                                tool = DrawingTool.TEXT_ANNOTATION,
                                points = listOf(anchor),
                                colorHex = drawingState.activeColorHex,
                                text = textDialogInput.trim()
                            )
                        )
                    }
                    textDialogInput = ""
                    pendingTextAnchor = null
                }) { Text("Place") }
            },
            dismissButton = {
                TextButton(onClick = {
                    textDialogInput = ""
                    pendingTextAnchor = null
                }) { Text("Cancel") }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
            .testTag("financial_chart_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(drawingState.activeTool, visibleCandles.size, startIndex) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            if (offset.x >= chartWidthPx()) {
                                yScaleFactor = 1f
                                yPanFraction = 0f
                            } else {
                                visibleCount = 72f
                                scrollOffsetCandles = 0f
                                yScaleFactor = 1f
                                yPanFraction = 0f
                                crosshairPixel = null
                            }
                        },
                        onTap = { offset ->
                            if (offset.x >= chartWidthPx() || offset.y >= mainChartHeightPx()) return@detectTapGestures
                            val tool = drawingState.activeTool
                            if (tool == DrawingTool.CURSOR) {
                                crosshairPixel = if (crosshairPixel != null) null else offset
                            } else if (!drawingState.lockDrawings && !tool.isFreehand) {
                                val pt = pixelToChartPoint(offset)
                                if (tool == DrawingTool.TEXT_ANNOTATION) {
                                    pendingTextAnchor = pt
                                } else {
                                    pendingPoints.add(pt)
                                    if (pendingPoints.size >= tool.requiredPoints) {
                                        onAddDrawing(
                                            ChartDrawing(
                                                id = "draw_${UUID.randomUUID().toString().take(6)}",
                                                tool = tool,
                                                points = pendingPoints.toList(),
                                                colorHex = drawingState.activeColorHex
                                            )
                                        )
                                        pendingPoints.clear()
                                    }
                                }
                            }
                        }
                    )
                }
                .pointerInput(drawingState.activeTool, drawingState.lockDrawings) {
                    if (drawingState.activeTool == DrawingTool.BRUSH && !drawingState.lockDrawings) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                activeBrushPoints.clear()
                                activeBrushPoints.add(pixelToChartPoint(offset))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activeBrushPoints.add(pixelToChartPoint(change.position))
                            },
                            onDragEnd = {
                                if (activeBrushPoints.size >= 2) {
                                    onAddDrawing(
                                        ChartDrawing(
                                            id = "draw_${UUID.randomUUID().toString().take(6)}",
                                            tool = DrawingTool.BRUSH,
                                            points = activeBrushPoints.toList(),
                                            colorHex = drawingState.activeColorHex
                                        )
                                    )
                                }
                                activeBrushPoints.clear()
                            }
                        )
                    } else {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val chartW = chartWidthPx()
                            if (centroid.x >= chartW) {
                                // Dragging vertically on right Y-axis scales/pans price axis
                                yScaleFactor = (yScaleFactor * (1f - pan.y / 300f)).coerceIn(0.35f, 4.5f)
                            } else {
                                if (zoom != 1f) {
                                    visibleCount = (visibleCount / zoom).coerceIn(12f, min(250f, totalCount.toFloat()))
                                }
                                if (pan.x != 0f) {
                                    val stepW = (chartW / visibleCount).coerceAtLeast(2f)
                                    val deltaCandles = pan.x / stepW
                                    val maxOff = (totalCount - visibleCount.roundToInt()).coerceAtLeast(0).toFloat()
                                    scrollOffsetCandles = (scrollOffsetCandles + deltaCandles).coerceIn(0f, maxOff)
                                }
                                if (pan.y != 0f && abs(pan.y) > abs(pan.x) * 0.8f) {
                                    val mainH = mainChartHeightPx().coerceAtLeast(1f)
                                    yPanFraction = (yPanFraction + pan.y / mainH).coerceIn(-1.5f, 1.5f)
                                }
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val chartW = (w - yAxisWidthPx).coerceAtLeast(1f)
            val usableH = (h - xAxisHeightPx).coerceAtLeast(60f)
            val subRatio = if (subPaneCount == 0) 0f else (0.20f * subPaneCount).coerceAtMost(0.45f)
            val mainH = usableH * (1f - subRatio)

            val labelPaint = Paint().apply {
                color = marketColors.textSecondary.toArgb()
                textSize = 26f
                isAntiAlias = true
                typeface = Typeface.MONOSPACE
            }

            // 1. Grid Lines + Y-Axis Price Labels
            val gridRows = 5
            for (r in 0..gridRows) {
                val y = (mainH / gridRows) * r
                drawLine(
                    color = marketColors.gridLine,
                    start = Offset(0f, y),
                    end = Offset(chartW, y),
                    strokeWidth = 1f
                )
                val priceAtRow = maxPrice - (maxPrice - minPrice) * (r.toDouble() / gridRows)
                drawContext.canvas.nativeCanvas.drawText(
                    FormatUtils.formatPrice(priceAtRow),
                    chartW + 10f,
                    y + 9f,
                    labelPaint
                )
            }

            // Vertical X-Axis Grid & Time Labels
            val timeFormat = SimpleDateFormat(
                if (pane.timeframe.durationMillis >= 86_400_000L) "MM/dd" else "HH:mm",
                Locale.US
            )
            val stepW = chartW / visibleCandles.size.toFloat()
            val xLabelStep = max(1, visibleCandles.size / 5)
            for (i in visibleCandles.indices step xLabelStep) {
                val x = (i + 0.5f) * stepW
                drawLine(
                    color = marketColors.gridLine,
                    start = Offset(x, 0f),
                    end = Offset(x, usableH),
                    strokeWidth = 1f
                )
                drawContext.canvas.nativeCanvas.drawText(
                    timeFormat.format(Date(visibleCandles[i].timeMillis)),
                    (x - 28f).coerceIn(4f, chartW - 70f),
                    usableH + 32f,
                    labelPaint
                )
            }

            // 2. Previous Close Line (first candle close in view)
            val prevClosePrice = visibleCandles.first().open
            val prevCloseY = priceToY(prevClosePrice, mainH)
            if (prevCloseY in 0f..mainH) {
                drawLine(
                    color = marketColors.textSecondary.copy(alpha = 0.45f),
                    start = Offset(0f, prevCloseY),
                    end = Offset(chartW, prevCloseY),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
            }

            // 3. Draw Price Series according to ChartType
            drawMainPriceSeries(
                candles = visibleCandles,
                chartType = pane.chartType,
                chartW = chartW,
                mainH = mainH,
                minPrice = minPrice,
                maxPrice = maxPrice,
                bullColor = marketColors.bull,
                bearColor = marketColors.bear,
                accentColor = marketColors.accent
            )

            // 4. Overlay Technical Indicators
            for (ser in overlaySeries) {
                drawOverlayIndicator(
                    series = ser,
                    startIndex = startIndex,
                    visibleCount = visibleCandles.size,
                    chartW = chartW,
                    mainH = mainH,
                    minPrice = minPrice,
                    maxPrice = maxPrice,
                    bullColor = marketColors.bull,
                    bearColor = marketColors.bear
                )
            }

            // 5. Active Alerts & Open Position Lines
            alerts.filter { it.symbol == pane.symbol && it.status == "ACTIVE" }.forEach { alert ->
                val ay = priceToY(alert.targetValue, mainH)
                if (ay in 0f..mainH) {
                    drawLine(
                        color = marketColors.warning,
                        start = Offset(0f, ay),
                        end = Offset(chartW, ay),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                    )
                }
            }
            if (openPosition != null && openPosition.symbol == pane.symbol) {
                val entryY = priceToY(openPosition.avgEntryPrice, mainH)
                if (entryY in 0f..mainH) {
                    drawLine(
                        color = marketColors.accent,
                        start = Offset(0f, entryY),
                        end = Offset(chartW, entryY),
                        strokeWidth = 2.2f
                    )
                }
                openPosition.stopLoss?.let { sl ->
                    val sy = priceToY(sl, mainH)
                    if (sy in 0f..mainH) {
                        drawLine(
                            color = marketColors.bear,
                            start = Offset(0f, sy),
                            end = Offset(chartW, sy),
                            strokeWidth = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }
                }
                openPosition.takeProfit?.let { tp ->
                    val ty = priceToY(tp, mainH)
                    if (ty in 0f..mainH) {
                        drawLine(
                            color = marketColors.bull,
                            start = Offset(0f, ty),
                            end = Offset(chartW, ty),
                            strokeWidth = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }
                }
            }

            // 6. User Drawings (unless hidden)
            if (!drawingState.hideDrawings) {
                val allToDraw = pane.drawings.toMutableList()
                if (activeBrushPoints.size >= 2) {
                    allToDraw.add(
                        ChartDrawing("preview_brush", DrawingTool.BRUSH, activeBrushPoints.toList(), drawingState.activeColorHex)
                    )
                }
                for (d in allToDraw) {
                    drawUserAnnotation(
                        drawing = d,
                        chartW = chartW,
                        mainH = mainH,
                        timeToX = { t -> timeToX(t, chartW) },
                        priceToY = { p -> priceToY(p, mainH) },
                        timeframeDurationMs = pane.timeframe.durationMillis
                    )
                }
                // Pending anchor dots while multi-point tool is in progress
                for (pt in pendingPoints) {
                    val px = timeToX(pt.timeMillis, chartW)
                    val py = priceToY(pt.price, mainH)
                    drawCircle(Color(drawingState.activeColorHex), radius = 8f, center = Offset(px, py))
                }
            }

            // 7. Current Live Price Line + Y-axis Pill
            val liveClose = visibleCandles.last().close
            val liveColor = if (visibleCandles.last().isBullish) marketColors.bull else marketColors.bear
            val liveY = priceToY(liveClose, mainH).coerceIn(14f, mainH - 14f)
            drawLine(
                color = liveColor,
                start = Offset(0f, liveY),
                end = Offset(chartW, liveY),
                strokeWidth = 1.8f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )
            drawRoundRect(
                color = liveColor,
                topLeft = Offset(chartW + 4f, liveY - 17f),
                size = Size(yAxisWidthPx - 8f, 34f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
            val pillPaint = Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 25f
                isAntiAlias = true
                isFakeBoldText = true
                typeface = Typeface.MONOSPACE
            }
            drawContext.canvas.nativeCanvas.drawText(
                FormatUtils.formatPrice(liveClose),
                chartW + 10f,
                liveY + 8f,
                pillPaint
            )

            // 8. Sub-Pane Oscillators & Volume
            if (subPaneCount > 0) {
                val subTotalH = usableH - mainH
                val eachSubH = subTotalH / subPaneCount
                for (sIdx in 0 until subPaneCount) {
                    val topY = mainH + sIdx * eachSubH
                    drawLine(
                        color = marketColors.border,
                        start = Offset(0f, topY),
                        end = Offset(w, topY),
                        strokeWidth = 2f
                    )
                    drawSubPaneIndicator(
                        series = subPaneSeries[sIdx],
                        startIndex = startIndex,
                        visibleCount = visibleCandles.size,
                        chartW = chartW,
                        topY = topY,
                        paneH = eachSubH,
                        yAxisWidth = yAxisWidthPx,
                        marketColors = marketColors,
                        labelPaint = labelPaint
                    )
                }
            }

            // 9. Right Y-Axis Separator & Bottom X-Axis Separator
            drawLine(marketColors.border, Offset(chartW, 0f), Offset(chartW, usableH), strokeWidth = 1.5f)
            drawLine(marketColors.border, Offset(0f, usableH), Offset(w, usableH), strokeWidth = 1.5f)

            // 10. Crosshair Overlay
            crosshairPixel?.let { pt ->
                val snappedX = (inspectedIndexInView + 0.5f) * stepW
                val clampedY = pt.y.coerceIn(0f, mainH)
                drawLine(
                    color = marketColors.crosshair,
                    start = Offset(snappedX, 0f),
                    end = Offset(snappedX, usableH),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                drawLine(
                    color = marketColors.crosshair,
                    start = Offset(0f, clampedY),
                    end = Offset(chartW, clampedY),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                val crossPrice = yToPrice(clampedY, mainH)
                drawRoundRect(
                    color = marketColors.panelElevated,
                    topLeft = Offset(chartW + 4f, clampedY - 16f),
                    size = Size(yAxisWidthPx - 8f, 32f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
                drawContext.canvas.nativeCanvas.drawText(
                    FormatUtils.formatPrice(crossPrice),
                    chartW + 10f,
                    clampedY + 8f,
                    labelPaint
                )
            }
        }

        // Top-Left Floating OHLCV & Active Indicator HUD
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Surface(
                color = marketColors.panelSurface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isBull = inspectedCandle.isBullish
                    val cColor = if (isBull) marketColors.bull else marketColors.bear
                    Text("O ${FormatUtils.formatPrice(inspectedCandle.open)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = cColor)
                    Text("H ${FormatUtils.formatPrice(inspectedCandle.high)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = cColor)
                    Text("L ${FormatUtils.formatPrice(inspectedCandle.low)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = cColor)
                    Text("C ${FormatUtils.formatPrice(inspectedCandle.close)}", style = MonoNumericStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = cColor)
                    Text("V ${FormatUtils.formatCompactNumber(inspectedCandle.volume)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                }
            }
            if (indicatorSeriesList.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    indicatorSeriesList.take(4).forEach { ser ->
                        val v = ser.primary.getOrNull(inspectedGlobalIndex)
                        Surface(
                            color = marketColors.panelSurface.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${ser.config.summaryLabel()}: ${v?.let { FormatUtils.formatPrice(it) } ?: "--"}",
                                style = MonoNumericStyle.copy(fontSize = 9.sp),
                                color = Color(ser.config.colorHex),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            if (drawingState.activeTool != DrawingTool.CURSOR) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = marketColors.accent.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    val hint = if (drawingState.activeTool.isFreehand) "Drag on chart to draw (${drawingState.activeTool.label})"
                    else "Tap ${drawingState.activeTool.requiredPoints - pendingPoints.size} point(s) for ${drawingState.activeTool.label}"
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawMainPriceSeries(
    candles: List<Candle>,
    chartType: ChartType,
    chartW: Float,
    mainH: Float,
    minPrice: Double,
    maxPrice: Double,
    bullColor: Color,
    bearColor: Color,
    accentColor: Color
) {
    if (candles.isEmpty()) return
    val stepW = chartW / candles.size.toFloat()
    val bodyW = (stepW * 0.68f).coerceIn(2f, 28f)
    fun py(price: Double): Float {
        val frac = ((price - minPrice) / (maxPrice - minPrice)).toFloat()
        return mainH * (1f - frac)
    }

    when (chartType) {
        ChartType.CANDLESTICK, ChartType.HEIKIN_ASHI, ChartType.RENKO -> {
            for (i in candles.indices) {
                val c = candles[i]
                val cx = (i + 0.5f) * stepW
                val col = if (c.isBullish) bullColor else bearColor
                val yHigh = py(c.high)
                val yLow = py(c.low)
                val yOpen = py(c.open)
                val yClose = py(c.close)
                drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 2f)
                val top = min(yOpen, yClose)
                val height = max(2f, abs(yClose - yOpen))
                drawRect(col, topLeft = Offset(cx - bodyW / 2f, top), size = Size(bodyW, height))
            }
        }
        ChartType.HOLLOW_CANDLES -> {
            for (i in candles.indices) {
                val c = candles[i]
                val prevClose = candles.getOrNull(i - 1)?.close ?: c.open
                val col = if (c.close >= prevClose) bullColor else bearColor
                val cx = (i + 0.5f) * stepW
                val yHigh = py(c.high)
                val yLow = py(c.low)
                val yOpen = py(c.open)
                val yClose = py(c.close)
                drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 2f)
                val top = min(yOpen, yClose)
                val height = max(2f, abs(yClose - yOpen))
                if (c.isBullish) {
                    drawRect(col, topLeft = Offset(cx - bodyW / 2f, top), size = Size(bodyW, height), style = Stroke(2f))
                } else {
                    drawRect(col, topLeft = Offset(cx - bodyW / 2f, top), size = Size(bodyW, height))
                }
            }
        }
        ChartType.OHLC_BARS -> {
            val tickW = (bodyW * 0.5f).coerceAtLeast(3f)
            for (i in candles.indices) {
                val c = candles[i]
                val col = if (c.isBullish) bullColor else bearColor
                val cx = (i + 0.5f) * stepW
                val yHigh = py(c.high)
                val yLow = py(c.low)
                val yOpen = py(c.open)
                val yClose = py(c.close)
                drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 2.2f)
                drawLine(col, Offset(cx - tickW, yOpen), Offset(cx, yOpen), strokeWidth = 2.2f)
                drawLine(col, Offset(cx, yClose), Offset(cx + tickW, yClose), strokeWidth = 2.2f)
            }
        }
        ChartType.LINE -> {
            val path = Path()
            candles.forEachIndexed { i, c ->
                val x = (i + 0.5f) * stepW
                val y = py(c.close)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = accentColor, style = Stroke(width = 3f))
        }
        ChartType.AREA -> {
            val linePath = Path()
            val fillPath = Path()
            candles.forEachIndexed { i, c ->
                val x = (i + 0.5f) * stepW
                val y = py(c.close)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, mainH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (i == candles.lastIndex) {
                    fillPath.lineTo(x, mainH)
                    fillPath.close()
                }
            }
            drawPath(
                fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.35f), accentColor.copy(alpha = 0.02f)),
                    startY = 0f,
                    endY = mainH
                )
            )
            drawPath(linePath, color = accentColor, style = Stroke(width = 3f))
        }
        ChartType.BASELINE -> {
            val baseline = candles.first().open
            val baseY = py(baseline).coerceIn(0f, mainH)
            drawLine(Color.Gray.copy(alpha = 0.5f), Offset(0f, baseY), Offset(chartW, baseY), strokeWidth = 1.5f)
            for (i in 1 until candles.size) {
                val x1 = (i - 0.5f) * stepW
                val y1 = py(candles[i - 1].close)
                val x2 = (i + 0.5f) * stepW
                val y2 = py(candles[i].close)
                val col = if (candles[i].close >= baseline) bullColor else bearColor
                drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = 3f)
            }
        }
        ChartType.HISTOGRAM -> {
            for (i in candles.indices) {
                val c = candles[i]
                val col = if (c.isBullish) bullColor.copy(alpha = 0.85f) else bearColor.copy(alpha = 0.85f)
                val cx = (i + 0.5f) * stepW
                val yTop = py(c.close)
                drawRect(col, topLeft = Offset(cx - bodyW / 2f, yTop), size = Size(bodyW, (mainH - yTop).coerceAtLeast(1f)))
            }
        }
    }
}

private fun DrawScope.drawOverlayIndicator(
    series: IndicatorSeries,
    startIndex: Int,
    visibleCount: Int,
    chartW: Float,
    mainH: Float,
    minPrice: Double,
    maxPrice: Double,
    bullColor: Color,
    bearColor: Color
) {
    val stepW = chartW / visibleCount.toFloat()
    fun py(price: Double): Float {
        val frac = ((price - minPrice) / (maxPrice - minPrice)).toFloat()
        return mainH * (1f - frac)
    }

    val primaryCol = Color(series.config.colorHex)
    val secondaryCol = Color(series.config.secondaryColorHex)

    when (series.config.type) {
        IndicatorType.PARABOLIC_SAR -> {
            for (i in 0 until visibleCount) {
                val v = series.primary.getOrNull(startIndex + i) ?: continue
                val dir = series.direction.getOrNull(startIndex + i) ?: 1
                val cx = (i + 0.5f) * stepW
                val cy = py(v)
                drawCircle(if (dir > 0) bullColor else bearColor, radius = 3.8f, center = Offset(cx, cy))
            }
        }
        IndicatorType.SUPERTREND -> {
            for (i in 1 until visibleCount) {
                val v1 = series.primary.getOrNull(startIndex + i - 1) ?: continue
                val v2 = series.primary.getOrNull(startIndex + i) ?: continue
                val dir = series.direction.getOrNull(startIndex + i) ?: 1
                drawLine(
                    color = if (dir > 0) bullColor else bearColor,
                    start = Offset((i - 0.5f) * stepW, py(v1)),
                    end = Offset((i + 0.5f) * stepW, py(v2)),
                    strokeWidth = 2.5f
                )
            }
        }
        IndicatorType.BOLLINGER_BANDS, IndicatorType.KELTNER_CHANNELS, IndicatorType.DONCHIAN_CHANNELS -> {
            drawSeriesLine(series.primary, startIndex, visibleCount, stepW, ::py, primaryCol, 2f)
            drawSeriesLine(series.secondary, startIndex, visibleCount, stepW, ::py, secondaryCol, 1.8f)
            drawSeriesLine(series.tertiary, startIndex, visibleCount, stepW, ::py, secondaryCol, 1.8f)
        }
        IndicatorType.ICHIMOKU -> {
            drawSeriesLine(series.primary, startIndex, visibleCount, stepW, ::py, primaryCol, 2f)
            drawSeriesLine(series.secondary, startIndex, visibleCount, stepW, ::py, secondaryCol, 2f)
            drawSeriesLine(series.tertiary, startIndex, visibleCount, stepW, ::py, bullColor.copy(alpha = 0.7f), 1.6f)
            drawSeriesLine(series.histogram, startIndex, visibleCount, stepW, ::py, bearColor.copy(alpha = 0.7f), 1.6f)
        }
        else -> {
            drawSeriesLine(series.primary, startIndex, visibleCount, stepW, ::py, primaryCol, 2.5f)
        }
    }
}

private fun DrawScope.drawSeriesLine(
    values: List<Double?>,
    startIndex: Int,
    visibleCount: Int,
    stepW: Float,
    py: (Double) -> Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    var started = false
    for (i in 0 until visibleCount) {
        val v = values.getOrNull(startIndex + i)
        if (v == null || !v.isFinite()) {
            started = false
            continue
        }
        val x = (i + 0.5f) * stepW
        val y = py(v)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(path, color = color, style = Stroke(width = strokeWidth))
    }
}

private fun DrawScope.drawSubPaneIndicator(
    series: IndicatorSeries,
    startIndex: Int,
    visibleCount: Int,
    chartW: Float,
    topY: Float,
    paneH: Float,
    yAxisWidth: Float,
    marketColors: com.example.ui.theme.MarketColors,
    labelPaint: Paint
) {
    val stepW = chartW / visibleCount.toFloat()
    val endIndex = startIndex + visibleCount
    val vals = (startIndex until endIndex).flatMap { idx ->
        listOfNotNull(
            series.primary.getOrNull(idx),
            series.secondary.getOrNull(idx),
            series.histogram.getOrNull(idx)
        )
    }.filter { it.isFinite() }

    if (vals.isEmpty()) return
    var minV = vals.minOrNull() ?: 0.0
    var maxV = vals.maxOrNull() ?: 100.0
    if (series.config.type in listOf(IndicatorType.RSI, IndicatorType.MFI, IndicatorType.STOCHASTIC)) {
        minV = 0.0
        maxV = 100.0
    } else if (series.config.type == IndicatorType.VOLUME || series.config.type == IndicatorType.VOLUME_MA) {
        minV = 0.0
    }
    if (maxV <= minV) maxV = minV + 1.0

    fun vy(v: Double): Float {
        val frac = ((v - minV) / (maxV - minV)).toFloat().coerceIn(0f, 1f)
        return topY + paneH * (1f - frac) * 0.9f + paneH * 0.05f
    }

    // Overbought / Oversold guides for bounded oscillators
    if (series.config.type in listOf(IndicatorType.RSI, IndicatorType.MFI, IndicatorType.STOCHASTIC)) {
        val ob = if (series.config.type == IndicatorType.STOCHASTIC) 80.0 else 70.0
        val os = if (series.config.type == IndicatorType.STOCHASTIC) 20.0 else 30.0
        drawLine(marketColors.bear.copy(alpha = 0.4f), Offset(0f, vy(ob)), Offset(chartW, vy(ob)), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
        drawLine(marketColors.bull.copy(alpha = 0.4f), Offset(0f, vy(os)), Offset(chartW, vy(os)), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
    }

    // Histogram (Volume / MACD / Volume MA)
    if (series.histogram.isNotEmpty()) {
        val barW = (stepW * 0.65f).coerceIn(1.5f, 24f)
        val zeroY = if (minV < 0 && maxV > 0) vy(0.0) else topY + paneH * 0.95f
        for (i in 0 until visibleCount) {
            val hVal = series.histogram.getOrNull(startIndex + i) ?: continue
            val cx = (i + 0.5f) * stepW
            val yVal = vy(hVal)
            val dir = series.direction.getOrNull(startIndex + i) ?: (if (hVal >= 0) 1 else -1)
            val barColor = if (dir > 0) marketColors.bull.copy(alpha = 0.65f) else marketColors.bear.copy(alpha = 0.65f)
            val top = min(yVal, zeroY)
            val height = max(1f, abs(zeroY - yVal))
            drawRect(barColor, Offset(cx - barW / 2f, top), Size(barW, height))
        }
    }

    drawSeriesLine(series.primary, startIndex, visibleCount, stepW, ::vy, Color(series.config.colorHex), 2f)
    drawSeriesLine(series.secondary, startIndex, visibleCount, stepW, ::vy, Color(series.config.secondaryColorHex), 1.8f)

    // Subpane label & latest value on Y axis
    val latest = series.primary.getOrNull(endIndex - 1) ?: series.histogram.getOrNull(endIndex - 1)
    val subLabelPaint = Paint(labelPaint).apply { textSize = 21f }
    drawContext.canvas.nativeCanvas.drawText(
        series.config.summaryLabel(),
        10f,
        topY + 24f,
        subLabelPaint
    )
    if (latest != null) {
        drawContext.canvas.nativeCanvas.drawText(
            FormatUtils.formatCompactNumber(latest),
            chartW + 10f,
            topY + paneH * 0.55f,
            subLabelPaint
        )
    }
}

private fun DrawScope.drawUserAnnotation(
    drawing: ChartDrawing,
    chartW: Float,
    mainH: Float,
    timeToX: (Long) -> Float,
    priceToY: (Double) -> Float,
    timeframeDurationMs: Long
) {
    if (drawing.points.isEmpty()) return
    val color = Color(drawing.colorHex)
    val strokeW = drawing.strokeWidthDp * 1.5f
    val labelPaint = Paint().apply {
        this.color = color.toArgb()
        textSize = 24f
        isAntiAlias = true
        typeface = Typeface.MONOSPACE
    }

    fun toOffset(pt: ChartPoint) = Offset(timeToX(pt.timeMillis), priceToY(pt.price))

    when (drawing.tool) {
        DrawingTool.HORIZONTAL_LINE -> {
            val y = priceToY(drawing.points[0].price)
            drawLine(color, Offset(0f, y), Offset(chartW, y), strokeWidth = strokeW)
            drawContext.canvas.nativeCanvas.drawText(FormatUtils.formatPrice(drawing.points[0].price), 12f, y - 6f, labelPaint)
        }
        DrawingTool.VERTICAL_LINE -> {
            val x = timeToX(drawing.points[0].timeMillis)
            drawLine(color, Offset(x, 0f), Offset(x, mainH), strokeWidth = strokeW)
        }
        DrawingTool.TREND_LINE -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                drawLine(color, p1, p2, strokeWidth = strokeW)
                drawCircle(color, 5f, p1)
                drawCircle(color, 5f, p2)
            }
        }
        DrawingTool.RAY -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                val dx = p2.x - p1.x
                val dy = p2.y - p1.y
                val factor = if (abs(dx) > 1f) chartW / abs(dx) * 1.5f else 10f
                drawLine(color, p1, Offset(p1.x + dx * factor, p1.y + dy * factor), strokeWidth = strokeW)
            }
        }
        DrawingTool.EXTENDED_LINE -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                val dx = p2.x - p1.x
                val dy = p2.y - p1.y
                val factor = if (abs(dx) > 1f) chartW / abs(dx) * 2f else 10f
                drawLine(
                    color,
                    Offset(p1.x - dx * factor, p1.y - dy * factor),
                    Offset(p1.x + dx * factor, p1.y + dy * factor),
                    strokeWidth = strokeW
                )
            }
        }
        DrawingTool.PARALLEL_CHANNEL -> {
            if (drawing.points.size >= 3) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                val p3 = toOffset(drawing.points[2])
                val dy = p3.y - p1.y
                val dx = p3.x - p1.x
                val p1b = Offset(p1.x + dx, p1.y + dy)
                val p2b = Offset(p2.x + dx, p2.y + dy)
                drawLine(color, p1, p2, strokeWidth = strokeW)
                drawLine(color, p1b, p2b, strokeWidth = strokeW)
                val channelPath = Path().apply {
                    moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p2b.x, p2b.y); lineTo(p1b.x, p1b.y); close()
                }
                drawPath(channelPath, color.copy(alpha = 0.14f))
            }
        }
        DrawingTool.RECTANGLE -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                val tl = Offset(min(p1.x, p2.x), min(p1.y, p2.y))
                val sz = Size(abs(p2.x - p1.x), abs(p2.y - p1.y))
                drawRect(color.copy(alpha = 0.14f), tl, sz)
                drawRect(color, tl, sz, style = Stroke(strokeW))
            }
        }
        DrawingTool.CIRCLE -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                val r = hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat()
                drawCircle(color.copy(alpha = 0.12f), r, p1)
                drawCircle(color, r, p1, style = Stroke(strokeW))
            }
        }
        DrawingTool.BRUSH -> {
            if (drawing.points.size >= 2) {
                val path = Path()
                drawing.points.forEachIndexed { idx, pt ->
                    val o = toOffset(pt)
                    if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }
                drawPath(path, color, style = Stroke(strokeW + 1f))
            }
        }
        DrawingTool.TEXT_ANNOTATION -> {
            val p1 = toOffset(drawing.points[0])
            drawCircle(color, 5f, p1)
            drawContext.canvas.nativeCanvas.drawText(drawing.text, p1.x + 10f, p1.y - 8f, labelPaint)
        }
        DrawingTool.ARROW_MARKER -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                drawLine(color, p1, p2, strokeWidth = strokeW)
                val angle = atan2((p2.y - p1.y).toDouble(), (p2.x - p1.x).toDouble())
                val headLen = 18.0
                val a1 = Offset((p2.x - headLen * cos(angle - 0.5)).toFloat(), (p2.y - headLen * sin(angle - 0.5)).toFloat())
                val a2 = Offset((p2.x - headLen * cos(angle + 0.5)).toFloat(), (p2.y - headLen * sin(angle + 0.5)).toFloat())
                drawLine(color, p2, a1, strokeWidth = strokeW)
                drawLine(color, p2, a2, strokeWidth = strokeW)
            }
        }
        DrawingTool.FIB_RETRACEMENT -> {
            if (drawing.points.size >= 2) {
                val ptA = drawing.points[0]
                val ptB = drawing.points[1]
                val x1 = min(timeToX(ptA.timeMillis), timeToX(ptB.timeMillis))
                val x2 = max(timeToX(ptA.timeMillis), timeToX(ptB.timeMillis)).coerceAtLeast(x1 + 120f)
                val levels = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0)
                val diff = ptB.price - ptA.price
                for (lvl in levels) {
                    val price = ptB.price - diff * lvl
                    val y = priceToY(price)
                    drawLine(color.copy(alpha = 0.8f), Offset(x1, y), Offset(x2, y), strokeWidth = 1.6f)
                    drawContext.canvas.nativeCanvas.drawText(
                        "${String.format("%.1f", lvl * 100)}% (${FormatUtils.formatPrice(price)})",
                        x1 + 6f,
                        y - 4f,
                        labelPaint
                    )
                }
            }
        }
        DrawingTool.FIB_EXTENSION -> {
            if (drawing.points.size >= 3) {
                val pA = drawing.points[0]
                val pB = drawing.points[1]
                val pC = drawing.points[2]
                val x1 = timeToX(pC.timeMillis)
                val x2 = chartW
                val leg = pB.price - pA.price
                listOf(0.618, 1.0, 1.618, 2.618).forEach { ext ->
                    val price = pC.price + leg * ext
                    val y = priceToY(price)
                    drawLine(color, Offset(x1, y), Offset(x2, y), strokeWidth = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                    drawContext.canvas.nativeCanvas.drawText("Ext ${ext}x (${FormatUtils.formatPrice(price)})", x1 + 6f, y - 4f, labelPaint)
                }
            }
        }
        DrawingTool.FIB_FAN -> {
            if (drawing.points.size >= 2) {
                val p1 = toOffset(drawing.points[0])
                val p2 = toOffset(drawing.points[1])
                listOf(0.382f, 0.5f, 0.618f, 1.0f).forEach { ratio ->
                    val targetY = p1.y + (p2.y - p1.y) * ratio
                    val dx = (p2.x - p1.x).let { if (abs(it) < 1f) 60f else it }
                    val dy = targetY - p1.y
                    val scale = chartW / abs(dx)
                    drawLine(color.copy(alpha = 0.75f), p1, Offset(p1.x + dx * scale, p1.y + dy * scale), strokeWidth = 1.6f)
                }
            }
        }
        DrawingTool.PRICE_RANGE, DrawingTool.DATE_RANGE, DrawingTool.MEASURE -> {
            if (drawing.points.size >= 2) {
                val pt1 = drawing.points[0]
                val pt2 = drawing.points[1]
                val o1 = toOffset(pt1)
                val o2 = toOffset(pt2)
                val tl = Offset(min(o1.x, o2.x), min(o1.y, o2.y))
                val sz = Size(max(12f, abs(o2.x - o1.x)), max(12f, abs(o2.y - o1.y)))
                drawRect(color.copy(alpha = 0.16f), tl, sz)
                drawRect(color, tl, sz, style = Stroke(1.6f))
                val deltaPrice = pt2.price - pt1.price
                val deltaPct = if (pt1.price != 0.0) (deltaPrice / pt1.price) * 100.0 else 0.0
                val bars = abs((pt2.timeMillis - pt1.timeMillis) / timeframeDurationMs)
                val label = when (drawing.tool) {
                    DrawingTool.PRICE_RANGE -> "${FormatUtils.formatPrice(deltaPrice)} (${FormatUtils.formatPercent(deltaPct)})"
                    DrawingTool.DATE_RANGE -> "$bars bars"
                    else -> "${FormatUtils.formatPercent(deltaPct)} • $bars bars"
                }
                drawContext.canvas.nativeCanvas.drawText(label, tl.x + 8f, tl.y + 24f, labelPaint)
            }
        }
        DrawingTool.CURSOR -> Unit
    }
}
