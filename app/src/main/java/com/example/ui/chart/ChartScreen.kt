package com.example.ui.chart

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.drawToBitmap
import com.example.data.local.AlertEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PositionEntity
import com.example.data.local.SavedChartEntity
import com.example.data.local.WorkspaceLayoutEntity
import com.example.model.ChartPaneState
import com.example.model.ChartType
import com.example.model.ConnectionState
import com.example.model.DataSourceMode
import com.example.model.DrawingTool
import com.example.model.FormatUtils
import com.example.model.Timeframe
import com.example.model.TickerSummary
import com.example.model.WorkspaceLayoutMode
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MonoNumericStyle
import com.example.viewmodel.DrawingToolbarState
import com.example.viewmodel.MarketPulseViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChartScreen(
    viewModel: MarketPulseViewModel,
    panes: List<ChartPaneState>,
    activePaneIndex: Int,
    layoutMode: WorkspaceLayoutMode,
    syncSymbol: Boolean,
    syncTimeframe: Boolean,
    tickers: Map<String, TickerSummary>,
    wsState: ConnectionState,
    dataSourceMode: DataSourceMode,
    chartNotice: String?,
    drawingState: DrawingToolbarState,
    alerts: List<AlertEntity>,
    positions: List<PositionEntity>,
    savedCharts: List<SavedChartEntity>,
    savedLayouts: List<WorkspaceLayoutEntity>,
    notifications: List<NotificationEntity>,
    unreadNotifications: Int,
    isDarkTheme: Boolean,
    isFullscreen: Boolean,
    onOpenTradeTicket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val context = LocalContext.current
    val rootView = LocalView.current

    val activePane = panes.getOrNull(activePaneIndex) ?: panes.first()
    val activeTicker = tickers[activePane.symbol]
    val livePrice = activeTicker?.lastPrice ?: activePane.candles.lastOrNull()?.close ?: 0.0
    val changePct = activeTicker?.changePercent24h ?: 0.0

    var showDrawingRail by remember { mutableStateOf(true) }
    var showSymbolModal by remember { mutableStateOf(false) }
    var showIndicatorModal by remember { mutableStateOf(false) }
    var showSaveModal by remember { mutableStateOf(false) }
    var showAlertModal by remember { mutableStateOf(false) }
    var showNotificationsModal by remember { mutableStateOf(false) }

    var showTimeframeMenu by remember { mutableStateOf(false) }
    var showChartTypeMenu by remember { mutableStateOf(false) }
    var showLayoutMenu by remember { mutableStateOf(false) }

    if (showSymbolModal) {
        SymbolSearchModal(
            tickers = tickers,
            onSelectSymbol = { sym, ac -> viewModel.selectSymbol(sym, ac) },
            onAddToWatchlist = { viewModel.addSymbolToActiveWatchlist(it) },
            onDismiss = { showSymbolModal = false }
        )
    }

    if (showIndicatorModal) {
        IndicatorManagerModal(
            activeIndicators = activePane.indicators,
            onAddIndicator = { viewModel.addIndicator(it) },
            onToggleVisibility = { viewModel.toggleIndicatorVisibility(it) },
            onUpdateIndicator = { viewModel.updateIndicator(it) },
            onRemoveIndicator = { viewModel.removeIndicator(it) },
            onDismiss = { showIndicatorModal = false }
        )
    }

    if (showSaveModal) {
        SaveChartAndLayoutModal(
            savedCharts = savedCharts,
            savedLayouts = savedLayouts,
            onSaveChart = { viewModel.saveCurrentChart(it) },
            onRestoreChart = { viewModel.restoreSavedChart(it) },
            onDeleteChart = { viewModel.deleteSavedChart(it) },
            onSaveLayout = { viewModel.saveWorkspaceLayout(it) },
            onRestoreLayout = { viewModel.restoreWorkspaceLayout(it) },
            onDeleteLayout = { viewModel.deleteWorkspaceLayout(it) },
            onDismiss = { showSaveModal = false }
        )
    }

    if (showAlertModal) {
        QuickAlertModal(
            symbol = activePane.symbol,
            assetClass = activePane.assetClass,
            currentPrice = livePrice,
            onCreateAlert = { cond, target, freq, exp, inApp, push, note ->
                viewModel.createOrUpdateAlert(0L, activePane.symbol, activePane.assetClass, cond, target, freq, exp, inApp, push, note)
            },
            onDismiss = { showAlertModal = false }
        )
    }

    if (showNotificationsModal) {
        NotificationsModal(
            notifications = notifications,
            onMarkAllRead = { viewModel.markAllNotificationsRead() },
            onClearAll = { viewModel.clearAllNotifications() },
            onDismiss = { showNotificationsModal = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
    ) {
        // A. TOP TERMINAL NAVIGATION BAR
        Surface(
            color = marketColors.panelSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Symbol Selector Chip
                    Surface(
                        color = marketColors.panelElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { showSymbolModal = true }
                            .testTag("chart_symbol_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search symbol", tint = marketColors.accent, modifier = Modifier.size(16.dp))
                            Text(activePane.symbol, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                            Text(
                                FormatUtils.formatPrice(livePrice),
                                style = MonoNumericStyle.copy(fontSize = 12.sp),
                                color = if (changePct >= 0) marketColors.bull else marketColors.bear
                            )
                        }
                    }

                    // Timeframe Selector
                    Box {
                        Surface(
                            color = marketColors.panelElevated,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clickable { showTimeframeMenu = true }
                                .testTag("timeframe_selector_button")
                        ) {
                            Text(
                                text = activePane.timeframe.label,
                                style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = marketColors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        DropdownMenu(expanded = showTimeframeMenu, onDismissRequest = { showTimeframeMenu = false }) {
                            Timeframe.entries.forEach { tf ->
                                DropdownMenuItem(
                                    text = { Text("${tf.label}  ${if (tf.resampleFactor > 1) "(Resampled)" else ""}", style = MonoNumericStyle) },
                                    onClick = {
                                        viewModel.selectTimeframe(tf)
                                        showTimeframeMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Chart Type Selector
                    Box {
                        IconButton(
                            onClick = { showChartTypeMenu = true },
                            modifier = Modifier.testTag("chart_type_button")
                        ) {
                            Icon(Icons.Default.CandlestickChart, contentDescription = "Chart Type", tint = marketColors.textPrimary)
                        }
                        DropdownMenu(expanded = showChartTypeMenu, onDismissRequest = { showChartTypeMenu = false }) {
                            ChartType.entries.forEach { ct ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            ct.label,
                                            color = if (activePane.chartType == ct) marketColors.accent else marketColors.textPrimary,
                                            fontWeight = if (activePane.chartType == ct) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        viewModel.selectChartType(ct)
                                        showChartTypeMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Indicators Button
                    Surface(
                        color = marketColors.panelElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { showIndicatorModal = true }
                            .testTag("indicators_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = "Indicators", tint = marketColors.textPrimary, modifier = Modifier.size(16.dp))
                            Text("Indicators (${activePane.indicators.count { it.enabled }})", style = MaterialTheme.typography.bodySmall, color = marketColors.textPrimary)
                        }
                    }

                    // Multi-chart Layout Selector
                    Box {
                        IconButton(onClick = { showLayoutMenu = true }, modifier = Modifier.testTag("layout_selector_button")) {
                            Icon(Icons.Default.GridView, contentDescription = "Multi-chart layout", tint = marketColors.textPrimary)
                        }
                        DropdownMenu(expanded = showLayoutMenu, onDismissRequest = { showLayoutMenu = false }) {
                            WorkspaceLayoutMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text("${mode.label} (${mode.paneCount} Chart${if (mode.paneCount > 1) "s" else ""})") },
                                    onClick = {
                                        viewModel.setLayoutMode(mode)
                                        showLayoutMenu = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Sync Symbol", modifier = Modifier.weight(1f))
                                        Switch(checked = syncSymbol, onCheckedChange = { viewModel.toggleSyncSymbol() })
                                    }
                                },
                                onClick = { viewModel.toggleSyncSymbol() }
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Sync Timeframe", modifier = Modifier.weight(1f))
                                        Switch(checked = syncTimeframe, onCheckedChange = { viewModel.toggleSyncTimeframe() })
                                    }
                                },
                                onClick = { viewModel.toggleSyncTimeframe() }
                            )
                        }
                    }

                    IconButton(onClick = { showAlertModal = true }, modifier = Modifier.testTag("quick_alert_button")) {
                        Icon(Icons.Default.AddAlert, contentDescription = "Create Alert", tint = marketColors.warning)
                    }
                    IconButton(onClick = { viewModel.undoDrawing() }, enabled = activePane.undoStack.isNotEmpty(), modifier = Modifier.testTag("undo_button")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo drawing", tint = if (activePane.undoStack.isNotEmpty()) marketColors.textPrimary else marketColors.textSecondary.copy(alpha = 0.35f))
                    }
                    IconButton(onClick = { viewModel.redoDrawing() }, enabled = activePane.redoStack.isNotEmpty(), modifier = Modifier.testTag("redo_button")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo drawing", tint = if (activePane.redoStack.isNotEmpty()) marketColors.textPrimary else marketColors.textSecondary.copy(alpha = 0.35f))
                    }
                    IconButton(onClick = { showSaveModal = true }, modifier = Modifier.testTag("save_chart_button")) {
                        Icon(Icons.Default.BookmarkBorder, contentDescription = "Save chart or layout", tint = marketColors.textPrimary)
                    }
                    IconButton(
                        onClick = {
                            val ok = captureAndSaveChartSnapshot(context, rootView, activePane.symbol)
                            viewModel.emitMessage(if (ok) "Snapshot saved to Pictures/MarketPulse" else "Snapshot failed")
                        },
                        modifier = Modifier.testTag("snapshot_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Chart snapshot", tint = marketColors.textPrimary)
                    }
                    IconButton(onClick = { viewModel.toggleTheme() }, modifier = Modifier.testTag("theme_toggle_button")) {
                        Icon(if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "Toggle theme", tint = marketColors.textPrimary)
                    }
                    IconButton(onClick = { showNotificationsModal = true }, modifier = Modifier.testTag("notifications_button")) {
                        BadgedBox(badge = { if (unreadNotifications > 0) Badge { Text(unreadNotifications.toString()) } }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = marketColors.textPrimary)
                        }
                    }
                    IconButton(onClick = { viewModel.setFullscreen(!isFullscreen) }, modifier = Modifier.testTag("fullscreen_button")) {
                        Icon(if (isFullscreen) Icons.Default.CloseFullscreen else Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = marketColors.textPrimary)
                    }
                }

                // Live Connection Status & Quick Trade Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(marketColors.canvasBackground)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isLive = dataSourceMode.isLive && wsState == ConnectionState.CONNECTED
                    val dotColor = when {
                        !dataSourceMode.isLive -> marketColors.warning
                        wsState == ConnectionState.CONNECTED -> marketColors.bull
                        wsState == ConnectionState.RECONNECTING || wsState == ConnectionState.CONNECTING -> marketColors.warning
                        else -> marketColors.bear
                    }
                    Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                    Text(
                        text = if (activePane.assetClass.name == "CRYPTO" && dataSourceMode.isLive) {
                            "BINANCE WS • ${wsState.label.uppercase()}"
                        } else {
                            dataSourceMode.badgeLabel
                        },
                        style = MonoNumericStyle.copy(fontSize = 10.sp),
                        color = dotColor
                    )
                    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                    Text(
                        text = "Updated ${timeFmt.format(Date(activeTicker?.updatedAtMillis ?: System.currentTimeMillis()))}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = marketColors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = marketColors.panelElevated,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable { showDrawingRail = !showDrawingRail }
                    ) {
                        Text(
                            if (showDrawingRail) "Hide Tools" else "Draw Tools",
                            fontSize = 10.sp,
                            color = marketColors.textPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = marketColors.accent,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clickable { onOpenTradeTicket() }
                            .testTag("chart_quick_trade_button")
                    ) {
                        Text(
                            "Paper Trade",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (chartNotice != null) {
                    Text(
                        text = chartNotice,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = marketColors.warning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(marketColors.warning.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                HorizontalDivider(color = marketColors.border)
            }
        }

        // B. BODY: LEFT DRAWING TOOLBAR + MULTI-CHART WORKSPACE
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedVisibility(visible = showDrawingRail) {
                DrawingToolbarRail(
                    state = drawingState,
                    onSelectTool = { viewModel.selectDrawingTool(it) },
                    onToggleMagnet = { viewModel.toggleMagnetMode() },
                    onToggleStay = { viewModel.toggleStayInDrawingMode() },
                    onToggleLock = { viewModel.toggleLockDrawings() },
                    onToggleHide = { viewModel.toggleHideDrawings() },
                    onClearAll = { viewModel.clearDrawings() },
                    onSelectColor = { viewModel.setDrawingColor(it) }
                )
            }

            // Multi-Chart Container
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (layoutMode) {
                    WorkspaceLayoutMode.SINGLE -> {
                        ChartPaneFrame(
                            pane = panes[0],
                            isActive = true,
                            showHeader = false,
                            drawingState = drawingState,
                            alerts = alerts,
                            positions = positions,
                            onSelectPane = { viewModel.selectActivePane(0) },
                            onAddDrawing = { viewModel.addDrawing(it) },
                            onRetry = { viewModel.loadPaneCandles(0) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    WorkspaceLayoutMode.DUAL_VERTICAL -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            ChartPaneFrame(
                                pane = panes[0],
                                isActive = activePaneIndex == 0,
                                showHeader = true,
                                drawingState = drawingState,
                                alerts = alerts,
                                positions = positions,
                                onSelectPane = { viewModel.selectActivePane(0) },
                                onAddDrawing = { viewModel.addDrawing(it) },
                                onRetry = { viewModel.loadPaneCandles(0) },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                            ChartPaneFrame(
                                pane = panes[1],
                                isActive = activePaneIndex == 1,
                                showHeader = true,
                                drawingState = drawingState,
                                alerts = alerts,
                                positions = positions,
                                onSelectPane = { viewModel.selectActivePane(1) },
                                onAddDrawing = { viewModel.addDrawing(it) },
                                onRetry = { viewModel.loadPaneCandles(1) },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                    WorkspaceLayoutMode.QUAD -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                ChartPaneFrame(
                                    pane = panes[0],
                                    isActive = activePaneIndex == 0,
                                    showHeader = true,
                                    drawingState = drawingState,
                                    alerts = alerts,
                                    positions = positions,
                                    onSelectPane = { viewModel.selectActivePane(0) },
                                    onAddDrawing = { viewModel.addDrawing(it) },
                                    onRetry = { viewModel.loadPaneCandles(0) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                ChartPaneFrame(
                                    pane = panes[1],
                                    isActive = activePaneIndex == 1,
                                    showHeader = true,
                                    drawingState = drawingState,
                                    alerts = alerts,
                                    positions = positions,
                                    onSelectPane = { viewModel.selectActivePane(1) },
                                    onAddDrawing = { viewModel.addDrawing(it) },
                                    onRetry = { viewModel.loadPaneCandles(1) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                ChartPaneFrame(
                                    pane = panes[2],
                                    isActive = activePaneIndex == 2,
                                    showHeader = true,
                                    drawingState = drawingState,
                                    alerts = alerts,
                                    positions = positions,
                                    onSelectPane = { viewModel.selectActivePane(2) },
                                    onAddDrawing = { viewModel.addDrawing(it) },
                                    onRetry = { viewModel.loadPaneCandles(2) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                ChartPaneFrame(
                                    pane = panes[3],
                                    isActive = activePaneIndex == 3,
                                    showHeader = true,
                                    drawingState = drawingState,
                                    alerts = alerts,
                                    positions = positions,
                                    onSelectPane = { viewModel.selectActivePane(3) },
                                    onAddDrawing = { viewModel.addDrawing(it) },
                                    onRetry = { viewModel.loadPaneCandles(3) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartPaneFrame(
    pane: ChartPaneState,
    isActive: Boolean,
    showHeader: Boolean,
    drawingState: DrawingToolbarState,
    alerts: List<AlertEntity>,
    positions: List<PositionEntity>,
    onSelectPane: () -> Unit,
    onAddDrawing: (com.example.model.ChartDrawing) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val openPos = positions.firstOrNull { it.symbol == pane.symbol }

    Column(
        modifier = modifier
            .border(
                width = if (showHeader && isActive) 1.5.dp else 0.5.dp,
                color = if (showHeader && isActive) marketColors.accent else marketColors.border
            )
            .clickable(enabled = showHeader && !isActive) { onSelectPane() }
    ) {
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isActive) marketColors.accent.copy(alpha = 0.14f) else marketColors.panelSurface)
                    .clickable { onSelectPane() }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${pane.symbol} • ${pane.timeframe.label}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                Text(pane.chartType.label, fontSize = 10.sp, color = marketColors.textSecondary)
            }
        }
        FinancialChartCanvas(
            pane = pane,
            drawingState = if (isActive) drawingState else DrawingToolbarState(),
            alerts = alerts,
            openPosition = openPos,
            onAddDrawing = onAddDrawing,
            onRetryLoad = onRetry,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
private fun DrawingToolbarRail(
    state: DrawingToolbarState,
    onSelectTool: (DrawingTool) -> Unit,
    onToggleMagnet: () -> Unit,
    onToggleStay: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleHide: () -> Unit,
    onClearAll: () -> Unit,
    onSelectColor: (Long) -> Unit
) {
    val marketColors = LocalMarketColors.current
    val colorSwatches = listOf(0xFF2962FFL, 0xFF00D084L, 0xFFF23645L, 0xFFFF9800L, 0xFFAB47BCL)

    Column(
        modifier = Modifier
            .width(46.dp)
            .fillMaxHeight()
            .background(marketColors.panelSurface)
            .border(0.5.dp, marketColors.border)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        DrawingTool.entries.forEach { tool ->
            val selected = state.activeTool == tool
            Surface(
                color = if (selected) marketColors.accent.copy(alpha = 0.22f) else Color.Transparent,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .size(36.dp)
                    .clickable { onSelectTool(tool) }
                    .testTag("draw_tool_${tool.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForTool(tool),
                        contentDescription = tool.label,
                        tint = if (selected) marketColors.accent else marketColors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = marketColors.border, modifier = Modifier.padding(vertical = 4.dp))

        // Color swatches
        colorSwatches.forEach { hex ->
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(if (state.activeColorHex == hex) 2.dp else 0.dp, Color.White, CircleShape)
                    .clickable { onSelectColor(hex) }
            )
        }

        HorizontalDivider(color = marketColors.border, modifier = Modifier.padding(vertical = 4.dp))

        RailToggleIcon(Icons.Default.MyLocation, "Magnet Mode", state.magnetMode, onToggleMagnet)
        RailToggleIcon(Icons.Default.Repeat, "Stay in Drawing Mode", state.stayInDrawingMode, onToggleStay)
        RailToggleIcon(if (state.lockDrawings) Icons.Default.Lock else Icons.Default.LockOpen, "Lock Drawings", state.lockDrawings, onToggleLock)
        RailToggleIcon(if (state.hideDrawings) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Hide Drawings", state.hideDrawings, onToggleHide)

        IconButton(onClick = onClearAll, modifier = Modifier.size(36.dp).testTag("clear_drawings_button")) {
            Icon(Icons.Default.DeleteSweep, contentDescription = "Remove Drawings", tint = marketColors.bear, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun RailToggleIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    Surface(
        color = if (active) marketColors.accent.copy(alpha = 0.22f) else Color.Transparent,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .size(36.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = if (active) marketColors.accent else marketColors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

private fun iconForTool(tool: DrawingTool): ImageVector = when (tool) {
    DrawingTool.CURSOR -> Icons.Default.NearMe
    DrawingTool.TREND_LINE -> Icons.Default.Timeline
    DrawingTool.HORIZONTAL_LINE -> Icons.Default.HorizontalRule
    DrawingTool.VERTICAL_LINE -> Icons.Default.VerticalAlignCenter
    DrawingTool.RAY -> Icons.Default.TrendingUp
    DrawingTool.EXTENDED_LINE -> Icons.Default.OpenInFull
    DrawingTool.PARALLEL_CHANNEL -> Icons.Default.Layers
    DrawingTool.RECTANGLE -> Icons.Default.CropSquare
    DrawingTool.CIRCLE -> Icons.Default.Circle
    DrawingTool.BRUSH -> Icons.Default.Brush
    DrawingTool.TEXT_ANNOTATION -> Icons.Default.TextFields
    DrawingTool.ARROW_MARKER -> Icons.Default.TrendingUp
    DrawingTool.FIB_RETRACEMENT, DrawingTool.FIB_EXTENSION, DrawingTool.FIB_FAN -> Icons.AutoMirrored.Filled.ShowChart
    DrawingTool.PRICE_RANGE, DrawingTool.DATE_RANGE, DrawingTool.MEASURE -> Icons.Default.Straighten
}

private fun captureAndSaveChartSnapshot(context: Context, view: View, symbol: String): Boolean {
    return runCatching {
        val bitmap = view.drawToBitmap(Bitmap.Config.ARGB_8888)
        val filename = "MarketPulse_${symbol}_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MarketPulse")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        true
    }.getOrDefault(false)
}
