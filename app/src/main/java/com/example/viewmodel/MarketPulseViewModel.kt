package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.MarketPulseApplication
import com.example.data.local.AlertEntity
import com.example.data.local.SavedChartEntity
import com.example.data.local.ScreenerPresetEntity
import com.example.data.local.WatchlistEntity
import com.example.data.local.WatchlistItemEntity
import com.example.data.local.WorkspaceLayoutEntity
import com.example.model.AlertCondition
import com.example.model.AlertFrequency
import com.example.model.AlertStatus
import com.example.model.AssetClass
import com.example.model.Candle
import com.example.model.ChartDrawing
import com.example.model.ChartJsonSerializer
import com.example.model.ChartPaneState
import com.example.model.ChartType
import com.example.model.ConnectionState
import com.example.model.DataSourceMode
import com.example.model.DrawingTool
import com.example.model.EconomicEvent
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import com.example.model.MarketNewsItem
import com.example.data.local.OrderEntity
import com.example.model.OrderSide
import com.example.model.OrderType
import com.example.model.TickerSummary
import com.example.model.Timeframe
import com.example.model.WorkspaceLayoutMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class MainDestination(val label: String) {
    CHART("Chart"),
    MARKETS("Markets"),
    WATCHLIST("Watchlist"),
    TRADE("Trade"),
    PROFILE("Profile")
}

data class DrawingToolbarState(
    val activeTool: DrawingTool = DrawingTool.CURSOR,
    val magnetMode: Boolean = false,
    val stayInDrawingMode: Boolean = false,
    val lockDrawings: Boolean = false,
    val hideDrawings: Boolean = false,
    val activeColorHex: Long = 0xFF2962FFL
)

class MarketPulseViewModel(private val app: MarketPulseApplication) : ViewModel() {

    private val db = app.database
    private val marketRepo = app.marketDataRepository
    private val paperRepo = app.paperTradingRepository
    private val alertEngine = app.alertEngine
    private val authRepo = app.localAuthRepository
    private val prefsStore = app.preferencesStore

    private val _currentTab = MutableStateFlow(MainDestination.CHART)
    val currentTab: StateFlow<MainDestination> = _currentTab.asStateFlow()

    val preferences = prefsStore.preferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        com.example.data.local.UserPreferences()
    )

    val tickers: StateFlow<Map<String, TickerSummary>> = marketRepo.tickers
    val wsConnectionState: StateFlow<ConnectionState> = marketRepo.wsConnectionState
    val lastSyncMillis: StateFlow<Long> = marketRepo.lastSyncMillis
    val isFinnhubConfigured: Boolean get() = marketRepo.isFinnhubConfigured

    // Multi-chart workspace state
    private val _layoutMode = MutableStateFlow(WorkspaceLayoutMode.SINGLE)
    val layoutMode: StateFlow<WorkspaceLayoutMode> = _layoutMode.asStateFlow()

    private val _activePaneIndex = MutableStateFlow(0)
    val activePaneIndex: StateFlow<Int> = _activePaneIndex.asStateFlow()

    private val _syncSymbolAcrossPanes = MutableStateFlow(false)
    val syncSymbolAcrossPanes: StateFlow<Boolean> = _syncSymbolAcrossPanes.asStateFlow()

    private val _syncTimeframeAcrossPanes = MutableStateFlow(false)
    val syncTimeframeAcrossPanes: StateFlow<Boolean> = _syncTimeframeAcrossPanes.asStateFlow()

    private val _panes = MutableStateFlow(
        listOf(
            ChartPaneState(0, "BTCUSDT", AssetClass.CRYPTO, Timeframe.H1),
            ChartPaneState(1, "ETHUSDT", AssetClass.CRYPTO, Timeframe.H4),
            ChartPaneState(2, "SOLUSDT", AssetClass.CRYPTO, Timeframe.M15),
            ChartPaneState(3, "BNBUSDT", AssetClass.CRYPTO, Timeframe.D1)
        )
    )
    val panes: StateFlow<List<ChartPaneState>> = _panes.asStateFlow()

    private val _dataSourceMode = MutableStateFlow(DataSourceMode.LIVE_WS)
    val dataSourceMode: StateFlow<DataSourceMode> = _dataSourceMode.asStateFlow()

    private val _chartNotice = MutableStateFlow<String?>(null)
    val chartNotice: StateFlow<String?> = _chartNotice.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _drawingToolbar = MutableStateFlow(DrawingToolbarState())
    val drawingToolbar: StateFlow<DrawingToolbarState> = _drawingToolbar.asStateFlow()

    // Watchlists
    val watchlists = db.watchlistDao().observeWatchlists().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    private val _selectedWatchlistId = MutableStateFlow<Long?>(null)
    val selectedWatchlistId: StateFlow<Long?> = _selectedWatchlistId.asStateFlow()

    val activeWatchlistItems = combine(watchlists, _selectedWatchlistId) { lists, selected ->
        val targetId = selected ?: lists.firstOrNull()?.id
        targetId
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _watchlistItems = MutableStateFlow<List<WatchlistItemEntity>>(emptyList())
    val watchlistItems: StateFlow<List<WatchlistItemEntity>> = _watchlistItems.asStateFlow()

    // Saved Charts & Layouts
    val savedCharts = db.chartWorkspaceDao().observeSavedCharts().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    val savedLayouts = db.chartWorkspaceDao().observeLayouts().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )

    // Alerts & Notifications
    val alerts = db.alertDao().observeAlerts().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    val alertHistory = db.alertDao().observeAlertHistory().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    val notifications = db.notificationDao().observeNotifications().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    val unreadNotificationCount = db.notificationDao().observeUnreadCount().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), 0
    )

    // Paper Trading
    val tradingAccount = db.paperTradingDao().observeAccount().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), null
    )
    val positions = db.paperTradingDao().observePositions().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    val orders = db.paperTradingDao().observeOrders().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )
    val transactions = db.paperTradingDao().observeTransactions().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )

    // Screener Presets
    val screenerPresets = db.screenerPresetDao().observePresets().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList()
    )

    // News & Economic Calendar
    private val _news = MutableStateFlow<List<MarketNewsItem>>(emptyList())
    val news: StateFlow<List<MarketNewsItem>> = _news.asStateFlow()
    private val _newsIsLive = MutableStateFlow(false)
    val newsIsLive: StateFlow<Boolean> = _newsIsLive.asStateFlow()
    private val _newsLoading = MutableStateFlow(false)
    val newsLoading: StateFlow<Boolean> = _newsLoading.asStateFlow()

    private val _economicEvents = MutableStateFlow<List<EconomicEvent>>(emptyList())
    val economicEvents: StateFlow<List<EconomicEvent>> = _economicEvents.asStateFlow()
    private val _calendarIsLive = MutableStateFlow(false)
    val calendarIsLive: StateFlow<Boolean> = _calendarIsLive.asStateFlow()

    // User Auth
    val signedInUser = db.userProfileDao().observeSignedInUser().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000L), null
    )

    // One-off UI snackbar messages
    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val uiMessages = _uiMessages.asSharedFlow()

    init {
        initializeWorkspace()
        observeWatchlistItems()
        observeLiveWebSocketCandles()
        startMarketPollingLoop()
    }

    private fun initializeWorkspace() {
        viewModelScope.launch {
            com.example.data.local.MarketPulseDatabase.seedInitialData(db)
            val prefs = prefsStore.preferencesFlow.first()
            val initialSymbol = prefs.activeSymbol
            val initialAsset = AssetClass.entries.firstOrNull { it.name == prefs.activeAssetClass } ?: AssetClass.CRYPTO
            val initialTf = Timeframe.fromLabel(prefs.activeTimeframe)
            _panes.update { list ->
                list.mapIndexed { idx, pane ->
                    if (idx == 0) pane.copy(symbol = initialSymbol, assetClass = initialAsset, timeframe = initialTf)
                    else pane
                }
            }
            marketRepo.refreshAllTickers(force = true)
            loadPaneCandles(0)
            refreshNewsAndCalendar(null)
        }
    }

    private fun observeWatchlistItems() {
        viewModelScope.launch {
            activeWatchlistItems.collect { wlId ->
                if (wlId != null) {
                    db.watchlistDao().observeItems(wlId).collect { items ->
                        _watchlistItems.value = items
                    }
                } else {
                    _watchlistItems.value = emptyList()
                }
            }
        }
    }

    private fun observeLiveWebSocketCandles() {
        viewModelScope.launch {
            marketRepo.liveKlineUpdates.collect { update ->
                marketRepo.updateTickerFromCandle(update.symbol, update.candle)
                _panes.update { list ->
                    list.map { pane ->
                        if (pane.symbol.equals(update.symbol, ignoreCase = true) &&
                            pane.timeframe.binanceInterval == update.interval &&
                            pane.timeframe.resampleFactor == 1 &&
                            pane.candles.isNotEmpty()
                        ) {
                            val currentCandles = pane.candles
                            val last = currentCandles.last()
                            val updatedList = when {
                                update.candle.timeMillis == last.timeMillis -> {
                                    currentCandles.dropLast(1) + update.candle
                                }
                                update.candle.timeMillis > last.timeMillis -> {
                                    (currentCandles + update.candle).takeLast(350)
                                }
                                else -> currentCandles
                            }
                            pane.copy(candles = updatedList)
                        } else pane
                    }
                }
            }
        }
    }

    private fun startMarketPollingLoop() {
        viewModelScope.launch {
            while (true) {
                delay(7_000L)
                marketRepo.refreshAllTickers(force = false)
                val currentTickers = marketRepo.tickers.value
                val candlesMap = _panes.value.associate { it.symbol to it.candles }
                alertEngine.evaluateAlerts(
                    tickers = currentTickers,
                    candlesBySymbol = candlesMap,
                    notificationsEnabled = preferences.value.notificationsEnabled
                )
                paperRepo.evaluateLivePrices(currentTickers)
            }
        }
    }

    fun selectTab(tab: MainDestination) {
        _currentTab.value = tab
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefsStore.setDarkTheme(!preferences.value.darkTheme)
        }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _isFullscreen.value = fullscreen
    }

    fun selectActivePane(index: Int) {
        if (index in _panes.value.indices) {
            _activePaneIndex.value = index
            val p = _panes.value[index]
            if (p.candles.isEmpty()) {
                loadPaneCandles(index)
            }
        }
    }

    fun setLayoutMode(mode: WorkspaceLayoutMode) {
        _layoutMode.value = mode
        if (_activePaneIndex.value >= mode.paneCount) {
            _activePaneIndex.value = 0
        }
        for (i in 0 until mode.paneCount) {
            if (_panes.value[i].candles.isEmpty()) {
                loadPaneCandles(i)
            }
        }
    }

    fun toggleSyncSymbol() {
        _syncSymbolAcrossPanes.value = !_syncSymbolAcrossPanes.value
    }

    fun toggleSyncTimeframe() {
        _syncTimeframeAcrossPanes.value = !_syncTimeframeAcrossPanes.value
    }

    fun selectSymbol(symbol: String, assetClass: AssetClass, openChartTab: Boolean = false) {
        val activeIdx = _activePaneIndex.value
        val indicesToUpdate = if (_syncSymbolAcrossPanes.value) {
            (0 until _layoutMode.value.paneCount).toList()
        } else {
            listOf(activeIdx)
        }
        _panes.update { list ->
            list.mapIndexed { idx, pane ->
                if (idx in indicesToUpdate) pane.copy(symbol = symbol, assetClass = assetClass, errorMessage = null)
                else pane
            }
        }
        viewModelScope.launch {
            val activePane = _panes.value[activeIdx]
            prefsStore.setActiveChartTarget(symbol, assetClass.name, activePane.timeframe.label)
        }
        indicesToUpdate.forEach { loadPaneCandles(it) }
        if (openChartTab) {
            _currentTab.value = MainDestination.CHART
        }
    }

    fun selectTimeframe(timeframe: Timeframe) {
        val activeIdx = _activePaneIndex.value
        val indicesToUpdate = if (_syncTimeframeAcrossPanes.value) {
            (0 until _layoutMode.value.paneCount).toList()
        } else {
            listOf(activeIdx)
        }
        _panes.update { list ->
            list.mapIndexed { idx, pane ->
                if (idx in indicesToUpdate) pane.copy(timeframe = timeframe, errorMessage = null)
                else pane
            }
        }
        viewModelScope.launch {
            val activePane = _panes.value[activeIdx]
            prefsStore.setActiveChartTarget(activePane.symbol, activePane.assetClass.name, timeframe.label)
        }
        indicesToUpdate.forEach { loadPaneCandles(it) }
    }

    fun selectChartType(chartType: ChartType) {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, pane ->
                if (idx == activeIdx) pane.copy(chartType = chartType) else pane
            }
        }
    }

    fun loadPaneCandles(paneIndex: Int) {
        val pane = _panes.value.getOrNull(paneIndex) ?: return
        _panes.update { list ->
            list.mapIndexed { idx, p -> if (idx == paneIndex) p.copy(isLoading = true, errorMessage = null) else p }
        }
        viewModelScope.launch {
            val res = marketRepo.loadCandles(pane.symbol, pane.assetClass, pane.timeframe)
            _panes.update { list ->
                list.mapIndexed { idx, p ->
                    if (idx == paneIndex) {
                        p.copy(
                            candles = res.candles,
                            isLoading = false,
                            errorMessage = if (res.candles.isEmpty()) res.errorNotice ?: "Failed to load candles" else null
                        )
                    } else p
                }
            }
            if (paneIndex == _activePaneIndex.value) {
                _dataSourceMode.value = res.sourceMode
                _chartNotice.value = res.errorNotice
            }
        }
    }

    // Indicator Management
    fun addIndicator(type: IndicatorType, customParams: Map<String, Double> = type.defaultParams, colorHex: Long = type.defaultColorHex) {
        val activeIdx = _activePaneIndex.value
        val newInd = IndicatorConfig(
            id = "ind_${UUID.randomUUID().toString().take(6)}",
            type = type,
            enabled = true,
            colorHex = colorHex,
            secondaryColorHex = type.secondaryColorHex,
            params = customParams
        )
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx) p.copy(indicators = p.indicators + newInd) else p
            }
        }
    }

    fun toggleIndicatorVisibility(indicatorId: String) {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx) {
                    p.copy(indicators = p.indicators.map { ind ->
                        if (ind.id == indicatorId) ind.copy(enabled = !ind.enabled) else ind
                    })
                } else p
            }
        }
    }

    fun updateIndicator(updated: IndicatorConfig) {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx) {
                    p.copy(indicators = p.indicators.map { ind ->
                        if (ind.id == updated.id) updated else ind
                    })
                } else p
            }
        }
    }

    fun removeIndicator(indicatorId: String) {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx) p.copy(indicators = p.indicators.filterNot { it.id == indicatorId }) else p
            }
        }
    }

    // Drawing Tools & Undo/Redo
    fun selectDrawingTool(tool: DrawingTool) {
        _drawingToolbar.update { it.copy(activeTool = tool) }
    }

    fun toggleMagnetMode() = _drawingToolbar.update { it.copy(magnetMode = !it.magnetMode) }
    fun toggleStayInDrawingMode() = _drawingToolbar.update { it.copy(stayInDrawingMode = !it.stayInDrawingMode) }
    fun toggleLockDrawings() = _drawingToolbar.update { it.copy(lockDrawings = !it.lockDrawings) }
    fun toggleHideDrawings() = _drawingToolbar.update { it.copy(hideDrawings = !it.hideDrawings) }
    fun setDrawingColor(colorHex: Long) = _drawingToolbar.update { it.copy(activeColorHex = colorHex) }

    fun addDrawing(drawing: ChartDrawing) {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx) {
                    p.copy(
                        undoStack = (p.undoStack + listOf(p.drawings)).takeLast(25),
                        redoStack = emptyList(),
                        drawings = p.drawings + drawing
                    )
                } else p
            }
        }
        if (!_drawingToolbar.value.stayInDrawingMode) {
            _drawingToolbar.update { it.copy(activeTool = DrawingTool.CURSOR) }
        }
    }

    fun clearDrawings() {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx && p.drawings.isNotEmpty()) {
                    p.copy(
                        undoStack = (p.undoStack + listOf(p.drawings)).takeLast(25),
                        redoStack = emptyList(),
                        drawings = emptyList()
                    )
                } else p
            }
        }
    }

    fun undoDrawing() {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx && p.undoStack.isNotEmpty()) {
                    val prev = p.undoStack.last()
                    p.copy(
                        drawings = prev,
                        undoStack = p.undoStack.dropLast(1),
                        redoStack = p.redoStack + listOf(p.drawings)
                    )
                } else p
            }
        }
    }

    fun redoDrawing() {
        val activeIdx = _activePaneIndex.value
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx && p.redoStack.isNotEmpty()) {
                    val next = p.redoStack.last()
                    p.copy(
                        drawings = next,
                        undoStack = p.undoStack + listOf(p.drawings),
                        redoStack = p.redoStack.dropLast(1)
                    )
                } else p
            }
        }
    }

    // Save / Restore Charts & Layouts
    fun saveCurrentChart(name: String) {
        val pane = _panes.value.getOrNull(_activePaneIndex.value) ?: return
        viewModelScope.launch {
            db.chartWorkspaceDao().saveChart(
                SavedChartEntity(
                    name = name.ifBlank { "${pane.symbol} (${pane.timeframe.label})" },
                    symbol = pane.symbol,
                    assetClass = pane.assetClass.name,
                    timeframeLabel = pane.timeframe.label,
                    chartType = pane.chartType.name,
                    indicatorsJson = ChartJsonSerializer.serializeIndicators(pane.indicators),
                    drawingsJson = ChartJsonSerializer.serializeDrawings(pane.drawings)
                )
            )
            _uiMessages.tryEmit("Chart saved: $name")
        }
    }

    fun restoreSavedChart(saved: SavedChartEntity) {
        val activeIdx = _activePaneIndex.value
        val asset = AssetClass.entries.firstOrNull { it.name == saved.assetClass } ?: AssetClass.CRYPTO
        val tf = Timeframe.fromLabel(saved.timeframeLabel)
        val ct = ChartType.fromName(saved.chartType)
        val inds = ChartJsonSerializer.deserializeIndicators(saved.indicatorsJson)
        val draws = ChartJsonSerializer.deserializeDrawings(saved.drawingsJson)
        _panes.update { list ->
            list.mapIndexed { idx, p ->
                if (idx == activeIdx) p.copy(symbol = saved.symbol, assetClass = asset, timeframe = tf, chartType = ct, indicators = inds, drawings = draws)
                else p
            }
        }
        loadPaneCandles(activeIdx)
        _currentTab.value = MainDestination.CHART
        _uiMessages.tryEmit("Restored ${saved.name}")
    }

    fun deleteSavedChart(id: Long) {
        viewModelScope.launch { db.chartWorkspaceDao().deleteSavedChart(id) }
    }

    fun saveWorkspaceLayout(name: String) {
        viewModelScope.launch {
            db.chartWorkspaceDao().saveLayout(
                WorkspaceLayoutEntity(
                    name = name.ifBlank { "Workspace (${_layoutMode.value.label})" },
                    layoutMode = _layoutMode.value.name,
                    syncSymbol = _syncSymbolAcrossPanes.value,
                    syncTimeframe = _syncTimeframeAcrossPanes.value,
                    panesJson = ChartJsonSerializer.serializePanes(_panes.value)
                )
            )
            _uiMessages.tryEmit("Workspace layout saved")
        }
    }

    fun restoreWorkspaceLayout(layout: WorkspaceLayoutEntity) {
        val mode = WorkspaceLayoutMode.entries.firstOrNull { it.name == layout.layoutMode } ?: WorkspaceLayoutMode.SINGLE
        val restored = ChartJsonSerializer.deserializePanes(layout.panesJson)
        if (restored.isNotEmpty()) {
            _panes.value = restored
        }
        _layoutMode.value = mode
        _syncSymbolAcrossPanes.value = layout.syncSymbol
        _syncTimeframeAcrossPanes.value = layout.syncTimeframe
        for (i in 0 until mode.paneCount) loadPaneCandles(i)
        _currentTab.value = MainDestination.CHART
        _uiMessages.tryEmit("Loaded layout: ${layout.name}")
    }

    fun deleteWorkspaceLayout(id: Long) {
        viewModelScope.launch { db.chartWorkspaceDao().deleteLayout(id) }
    }

    // Watchlist Actions
    fun selectWatchlist(id: Long) {
        _selectedWatchlistId.value = id
    }

    fun createWatchlist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = db.watchlistDao().insertWatchlist(WatchlistEntity(name = name.trim()))
            _selectedWatchlistId.value = id
        }
    }

    fun renameWatchlist(id: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { db.watchlistDao().renameWatchlist(id, newName.trim()) }
    }

    fun deleteWatchlist(id: Long) {
        viewModelScope.launch {
            db.watchlistDao().deleteWatchlist(id)
            if (_selectedWatchlistId.value == id) _selectedWatchlistId.value = null
        }
    }

    fun addSymbolToActiveWatchlist(ticker: TickerSummary) {
        viewModelScope.launch {
            val wlId = activeWatchlistItems.value ?: return@launch
            val existing = db.watchlistDao().getItemsOnce(wlId)
            if (existing.any { it.symbol == ticker.symbol }) {
                _uiMessages.tryEmit("${ticker.symbol} is already in this watchlist")
                return@launch
            }
            db.watchlistDao().insertItem(
                WatchlistItemEntity(
                    watchlistId = wlId,
                    symbol = ticker.symbol,
                    displayName = ticker.displayName,
                    assetClass = ticker.assetClass.name,
                    exchange = ticker.exchange,
                    sortOrder = existing.size
                )
            )
            _uiMessages.tryEmit("Added ${ticker.symbol} to watchlist")
        }
    }

    fun removeWatchlistItem(itemId: Long) {
        viewModelScope.launch { db.watchlistDao().deleteItem(itemId) }
    }

    fun moveWatchlistItem(item: WatchlistItemEntity, direction: Int) {
        viewModelScope.launch {
            val list = _watchlistItems.value.toMutableList()
            val idx = list.indexOfFirst { it.id == item.id }
            val target = idx + direction
            if (idx < 0 || target !in list.indices) return@launch
            list[idx] = list[target]
            list[target] = item
            val reindexed = list.mapIndexed { i, entry -> entry.copy(sortOrder = i) }
            db.watchlistDao().updateItems(reindexed)
        }
    }

    // Alerts
    fun createOrUpdateAlert(
        existingId: Long = 0L,
        symbol: String,
        assetClass: AssetClass,
        condition: AlertCondition,
        targetValue: Double,
        frequency: AlertFrequency,
        expiresHours: Int?,
        notifyInApp: Boolean,
        notifyPush: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            val exp = expiresHours?.let { System.currentTimeMillis() + it * 3_600_000L }
            db.alertDao().upsertAlert(
                AlertEntity(
                    id = existingId,
                    symbol = symbol,
                    assetClass = assetClass.name,
                    condition = condition.name,
                    targetValue = targetValue,
                    frequency = frequency.name,
                    status = AlertStatus.ACTIVE.name,
                    expiresAtMillis = exp,
                    notifyInApp = notifyInApp,
                    notifyPush = notifyPush,
                    note = note.trim(),
                    lastEvaluatedPrice = tickers.value[symbol]?.lastPrice
                )
            )
            _uiMessages.tryEmit("Alert saved for $symbol")
        }
    }

    fun togglePauseAlert(alert: AlertEntity) {
        viewModelScope.launch {
            val next = if (alert.status == AlertStatus.PAUSED.name) AlertStatus.ACTIVE.name else AlertStatus.PAUSED.name
            db.alertDao().upsertAlert(alert.copy(status = next))
        }
    }

    fun deleteAlert(id: Long) {
        viewModelScope.launch { db.alertDao().deleteAlert(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { db.notificationDao().markAllRead() }
    }

    fun clearAllNotifications() {
        viewModelScope.launch { db.notificationDao().clearAll() }
    }

    // Paper Trading
    fun placePaperOrder(
        symbol: String,
        assetClass: AssetClass,
        side: OrderSide,
        orderType: OrderType,
        quantity: Double,
        limitPrice: Double?,
        stopLoss: Double?,
        takeProfit: Double?,
        leverage: Int
    ) {
        viewModelScope.launch {
            val livePrice = tickers.value[symbol]?.lastPrice
                ?: _panes.value.firstOrNull { it.symbol == symbol }?.candles?.lastOrNull()?.close
                ?: 0.0
            val res = paperRepo.placeOrder(
                symbol = symbol,
                assetClass = assetClass,
                side = side,
                orderType = orderType,
                quantity = quantity,
                marketPrice = livePrice,
                limitPrice = limitPrice,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                leverage = leverage
            )
            res.onSuccess { _uiMessages.tryEmit(it) }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Order rejected") }
        }
    }

    fun cancelPaperOrder(order: OrderEntity) {
        viewModelScope.launch {
            paperRepo.cancelOrder(order)
            _uiMessages.tryEmit("Order cancelled")
        }
    }

    fun closePaperPosition(symbol: String) {
        viewModelScope.launch {
            val livePrice = tickers.value[symbol]?.lastPrice
                ?: _panes.value.firstOrNull { it.symbol == symbol }?.candles?.lastOrNull()?.close
                ?: 0.0
            val res = paperRepo.closePosition(symbol, livePrice)
            res.onSuccess { _uiMessages.tryEmit(it) }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Close failed") }
        }
    }

    fun resetPaperAccount() {
        viewModelScope.launch {
            paperRepo.resetAccount()
            _uiMessages.tryEmit("Paper trading account reset to $10,000.00")
        }
    }

    // Screener Presets & CSV
    fun saveScreenerPreset(
        name: String,
        assetClass: AssetClass,
        minChangePct: Double?,
        maxChangePct: Double?,
        minPrice: Double?,
        maxPrice: Double?,
        minVolume: Double?,
        trendFilter: String
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            db.screenerPresetDao().insertPreset(
                ScreenerPresetEntity(
                    name = name.trim(),
                    assetClass = assetClass.name,
                    minChangePct = minChangePct,
                    maxChangePct = maxChangePct,
                    minPrice = minPrice,
                    maxPrice = maxPrice,
                    minVolume = minVolume,
                    trendFilter = trendFilter
                )
            )
            _uiMessages.tryEmit("Screener preset saved")
        }
    }

    fun deleteScreenerPreset(id: Long) {
        viewModelScope.launch { db.screenerPresetDao().deletePreset(id) }
    }

    fun buildScreenerCsv(rows: List<TickerSummary>): String = marketRepo.exportScreenerToCsv(rows)

    // News & Calendar
    fun refreshNewsAndCalendar(category: AssetClass?) {
        viewModelScope.launch {
            _newsLoading.value = true
            val (newsList, liveNews) = marketRepo.fetchNews(category)
            _news.value = newsList
            _newsIsLive.value = liveNews
            val (events, liveCal) = marketRepo.fetchEconomicCalendar()
            _economicEvents.value = events
            _calendarIsLive.value = liveCal
            _newsLoading.value = false
        }
    }

    // Auth & Preferences
    fun register(username: String, email: String, password: String) {
        viewModelScope.launch {
            authRepo.register(username, email, password)
                .onSuccess { _uiMessages.tryEmit("Welcome, ${it.username}!") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Registration failed") }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            authRepo.login(email, password)
                .onSuccess { _uiMessages.tryEmit("Signed in as ${it.username}") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Sign-in failed") }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepo.signOut()
            _uiMessages.tryEmit("Signed out")
        }
    }

    fun changePassword(userId: String, currentPass: String, newPass: String) {
        viewModelScope.launch {
            authRepo.changePassword(userId, currentPass, newPass)
                .onSuccess { _uiMessages.tryEmit("Password updated") }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Password change failed") }
        }
    }

    fun updateAvatar(userId: String, uri: String?) {
        viewModelScope.launch {
            authRepo.updateAvatar(userId, uri)
            _uiMessages.tryEmit("Profile avatar updated")
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setNotificationsEnabled(enabled) }
    }

    fun setDefaultLeverage(leverage: Int) {
        viewModelScope.launch { prefsStore.setDefaultLeverage(leverage) }
    }

    fun emitMessage(msg: String) {
        _uiMessages.tryEmit(msg)
    }

    override fun onCleared() {
        super.onCleared()
        marketRepo.disconnectWebSocket()
    }

    class Factory(private val app: MarketPulseApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MarketPulseViewModel(app) as T
        }
    }
}
