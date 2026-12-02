package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AssetClass
import com.example.model.FormatUtils
import com.example.ui.account.AccountProfileScreen
import com.example.ui.chart.ChartScreen
import com.example.ui.markets.MarketsScreenerScreen
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MarketPulseTheme
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.trading.PaperTradingScreen
import com.example.ui.watchlist.WatchlistScreen
import com.example.viewmodel.MainDestination
import com.example.viewmodel.MarketPulseViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as MarketPulseApplication
            val viewModel: MarketPulseViewModel = viewModel(factory = MarketPulseViewModel.Factory(app))
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            MarketPulseTheme(darkTheme = prefs.darkTheme) {
                MarketPulseTerminalRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketPulseTerminalRoot(viewModel: MarketPulseViewModel) {
    val marketColors = LocalMarketColors.current
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val panes by viewModel.panes.collectAsStateWithLifecycle()
    val activePaneIndex by viewModel.activePaneIndex.collectAsStateWithLifecycle()
    val layoutMode by viewModel.layoutMode.collectAsStateWithLifecycle()
    val syncSymbol by viewModel.syncSymbolAcrossPanes.collectAsStateWithLifecycle()
    val syncTimeframe by viewModel.syncTimeframeAcrossPanes.collectAsStateWithLifecycle()
    val tickers by viewModel.tickers.collectAsStateWithLifecycle()
    val wsState by viewModel.wsConnectionState.collectAsStateWithLifecycle()
    val dataSourceMode by viewModel.dataSourceMode.collectAsStateWithLifecycle()
    val chartNotice by viewModel.chartNotice.collectAsStateWithLifecycle()
    val drawingState by viewModel.drawingToolbar.collectAsStateWithLifecycle()
    val isFullscreen by viewModel.isFullscreen.collectAsStateWithLifecycle()

    val watchlists by viewModel.watchlists.collectAsStateWithLifecycle()
    val selectedWatchlistId by viewModel.activeWatchlistItems.collectAsStateWithLifecycle()
    val watchlistItems by viewModel.watchlistItems.collectAsStateWithLifecycle()
    val savedCharts by viewModel.savedCharts.collectAsStateWithLifecycle()
    val savedLayouts by viewModel.savedLayouts.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val alertHistory by viewModel.alertHistory.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val tradingAccount by viewModel.tradingAccount.collectAsStateWithLifecycle()
    val positions by viewModel.positions.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val screenerPresets by viewModel.screenerPresets.collectAsStateWithLifecycle()
    val news by viewModel.news.collectAsStateWithLifecycle()
    val newsIsLive by viewModel.newsIsLive.collectAsStateWithLifecycle()
    val newsLoading by viewModel.newsLoading.collectAsStateWithLifecycle()
    val economicEvents by viewModel.economicEvents.collectAsStateWithLifecycle()
    val calendarIsLive by viewModel.calendarIsLive.collectAsStateWithLifecycle()
    val signedInUser by viewModel.signedInUser.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showTradeBottomSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handling for fullscreen & secondary tabs
    BackHandler(enabled = isFullscreen) {
        viewModel.setFullscreen(false)
    }
    BackHandler(enabled = !isFullscreen && currentTab != MainDestination.CHART) {
        viewModel.selectTab(MainDestination.CHART)
    }

    val activePane = panes.getOrNull(activePaneIndex) ?: panes.first()

    if (showTradeBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTradeBottomSheet = false },
            containerColor = marketColors.panelSurface
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(540.dp)) {
                PaperTradingScreen(
                    viewModel = viewModel,
                    activeSymbol = activePane.symbol,
                    activeAssetClass = activePane.assetClass,
                    tickers = tickers,
                    account = tradingAccount,
                    positions = positions,
                    orders = orders,
                    transactions = transactions,
                    alerts = alerts,
                    alertHistory = alertHistory,
                    defaultLeverage = prefs.defaultLeverage
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
    ) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            containerColor = marketColors.canvasBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded && !isFullscreen) {
                    NavigationBar(
                        containerColor = marketColors.panelSurface,
                        contentColor = marketColors.textPrimary,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        MainDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = { viewModel.selectTab(dest) },
                                icon = {
                                    Icon(
                                        imageVector = iconForDestination(dest),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, fontSize = 10.sp, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = marketColors.accent,
                                    selectedTextColor = marketColors.accent,
                                    unselectedIconColor = marketColors.textSecondary,
                                    unselectedTextColor = marketColors.textSecondary,
                                    indicatorColor = marketColors.accent.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded && !isFullscreen) {
                    NavigationRail(
                        containerColor = marketColors.panelSurface,
                        contentColor = marketColors.textPrimary
                    ) {
                        Spacer(Modifier.height(8.dp))
                        MainDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentTab == dest,
                                onClick = { viewModel.selectTab(dest) },
                                icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                                label = { Text(dest.label, fontSize = 10.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = marketColors.accent,
                                    selectedTextColor = marketColors.accent,
                                    unselectedIconColor = marketColors.textSecondary,
                                    unselectedTextColor = marketColors.textSecondary,
                                    indicatorColor = marketColors.accent.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = marketColors.border)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        MainDestination.CHART -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                ChartScreen(
                                    viewModel = viewModel,
                                    panes = panes,
                                    activePaneIndex = activePaneIndex,
                                    layoutMode = layoutMode,
                                    syncSymbol = syncSymbol,
                                    syncTimeframe = syncTimeframe,
                                    tickers = tickers,
                                    wsState = wsState,
                                    dataSourceMode = dataSourceMode,
                                    chartNotice = chartNotice,
                                    drawingState = drawingState,
                                    alerts = alerts,
                                    positions = positions,
                                    savedCharts = savedCharts,
                                    savedLayouts = savedLayouts,
                                    notifications = notifications,
                                    unreadNotifications = unreadNotifications,
                                    isDarkTheme = prefs.darkTheme,
                                    isFullscreen = isFullscreen,
                                    onOpenTradeTicket = { showTradeBottomSheet = true },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                // Supporting Watchlist Pane on Tablet/Expanded widths when not fullscreen
                                if (isExpanded && !isFullscreen) {
                                    VerticalDivider(color = marketColors.border)
                                    TabletWatchlistSidePane(
                                        items = watchlistItems,
                                        tickers = tickers,
                                        activeSymbol = activePane.symbol,
                                        onSelectSymbol = { sym, ac -> viewModel.selectSymbol(sym, ac) },
                                        modifier = Modifier.width(230.dp).fillMaxHeight()
                                    )
                                }
                            }
                        }
                        MainDestination.MARKETS -> {
                            MarketsScreenerScreen(
                                viewModel = viewModel,
                                tickers = tickers,
                                presets = screenerPresets,
                                news = news,
                                newsIsLive = newsIsLive,
                                newsLoading = newsLoading,
                                economicEvents = economicEvents,
                                calendarIsLive = calendarIsLive,
                                isFinnhubConfigured = viewModel.isFinnhubConfigured
                            )
                        }
                        MainDestination.WATCHLIST -> {
                            WatchlistScreen(
                                viewModel = viewModel,
                                watchlists = watchlists,
                                selectedWatchlistId = selectedWatchlistId,
                                items = watchlistItems,
                                tickers = tickers
                            )
                        }
                        MainDestination.TRADE -> {
                            PaperTradingScreen(
                                viewModel = viewModel,
                                activeSymbol = activePane.symbol,
                                activeAssetClass = activePane.assetClass,
                                tickers = tickers,
                                account = tradingAccount,
                                positions = positions,
                                orders = orders,
                                transactions = transactions,
                                alerts = alerts,
                                alertHistory = alertHistory,
                                defaultLeverage = prefs.defaultLeverage
                            )
                        }
                        MainDestination.PROFILE -> {
                            AccountProfileScreen(
                                viewModel = viewModel,
                                user = signedInUser,
                                preferences = prefs,
                                savedCharts = savedCharts,
                                savedLayouts = savedLayouts,
                                isFinnhubConfigured = viewModel.isFinnhubConfigured
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletWatchlistSidePane(
    items: List<com.example.data.local.WatchlistItemEntity>,
    tickers: Map<String, com.example.model.TickerSummary>,
    activeSymbol: String,
    onSelectSymbol: (String, AssetClass) -> Unit,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    Column(modifier = modifier.background(marketColors.panelSurface)) {
        Text(
            "WATCHLIST",
            style = MaterialTheme.typography.labelLarge,
            color = marketColors.textSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = marketColors.border)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(items, key = { it.id }) { item ->
                val ticker = tickers[item.symbol]
                val ac = AssetClass.entries.firstOrNull { it.name == item.assetClass } ?: AssetClass.CRYPTO
                val isSelected = item.symbol == activeSymbol
                val chg = ticker?.changePercent24h ?: 0.0
                val chgCol = if (chg >= 0) marketColors.bull else marketColors.bear
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) marketColors.accent.copy(alpha = 0.14f) else marketColors.panelSurface)
                        .clickable { onSelectSymbol(item.symbol, ac) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.symbol, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                        Text(item.exchange, fontSize = 9.sp, color = marketColors.textSecondary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            ticker?.let { FormatUtils.formatPrice(it.lastPrice) } ?: "--",
                            style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = marketColors.textPrimary
                        )
                        Text(
                            FormatUtils.formatPercent(chg),
                            style = MonoNumericStyle.copy(fontSize = 10.sp),
                            color = chgCol
                        )
                    }
                }
                HorizontalDivider(color = marketColors.gridLine)
            }
        }
    }
}

private fun iconForDestination(dest: MainDestination): ImageVector = when (dest) {
    MainDestination.CHART -> Icons.Default.CandlestickChart
    MainDestination.MARKETS -> Icons.Default.Explore
    MainDestination.WATCHLIST -> Icons.Default.Bookmark
    MainDestination.TRADE -> Icons.Default.SwapVert
    MainDestination.PROFILE -> Icons.Default.AccountCircle
}
