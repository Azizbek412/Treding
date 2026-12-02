package com.example.ui.markets

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ScreenerPresetEntity
import com.example.model.AssetClass
import com.example.model.EconomicEvent
import com.example.model.EventImpact
import com.example.model.FormatUtils
import com.example.model.MarketNewsItem
import com.example.model.TickerSummary
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MonoNumericStyle
import com.example.viewmodel.MarketPulseViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ScreenerSort(val label: String) {
    VOLUME_DESC("Volume ↓"),
    CHANGE_DESC("Top Gainers"),
    CHANGE_ASC("Top Losers"),
    PRICE_DESC("Price ↓"),
    SYMBOL_ASC("Symbol A-Z")
}

@Composable
fun MarketsScreenerScreen(
    viewModel: MarketPulseViewModel,
    tickers: Map<String, TickerSummary>,
    presets: List<ScreenerPresetEntity>,
    news: List<MarketNewsItem>,
    newsIsLive: Boolean,
    newsLoading: Boolean,
    economicEvents: List<EconomicEvent>,
    calendarIsLive: Boolean,
    isFinnhubConfigured: Boolean,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0 Crypto, 1 Stocks, 2 Forex & Indices, 3 News & Calendar
    var query by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(ScreenerSort.VOLUME_DESC) }
    var showSortMenu by remember { mutableStateOf(false) }

    // Custom filter state
    var minChangeStr by remember { mutableStateOf("") }
    var maxChangeStr by remember { mutableStateOf("") }
    var minPriceStr by remember { mutableStateOf("") }
    var maxPriceStr by remember { mutableStateOf("") }
    var trendFilter by remember { mutableStateOf("ALL") } // ALL, BULLISH, BEARISH
    var showFilterDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var currentPage by remember { mutableIntStateOf(0) }
    val pageSize = 12

    val activeAssetFilter = when (selectedTab) {
        0 -> AssetClass.CRYPTO
        1 -> AssetClass.STOCK
        2 -> AssetClass.FOREX
        else -> null
    }

    val filteredRows = remember(tickers, selectedTab, query, sortBy, minChangeStr, maxChangeStr, minPriceStr, maxPriceStr, trendFilter) {
        val minChg = minChangeStr.toDoubleOrNull()
        val maxChg = maxChangeStr.toDoubleOrNull()
        val minP = minPriceStr.toDoubleOrNull()
        val maxP = maxPriceStr.toDoubleOrNull()

        tickers.values
            .filter { item ->
                when (selectedTab) {
                    0 -> item.assetClass == AssetClass.CRYPTO
                    1 -> item.assetClass == AssetClass.STOCK
                    2 -> item.assetClass == AssetClass.FOREX || item.assetClass == AssetClass.INDEX
                    else -> false
                }
            }
            .filter {
                query.isBlank() || it.symbol.contains(query, ignoreCase = true) || it.displayName.contains(query, ignoreCase = true)
            }
            .filter { minChg == null || it.changePercent24h >= minChg }
            .filter { maxChg == null || it.changePercent24h <= maxChg }
            .filter { minP == null || it.lastPrice >= minP }
            .filter { maxP == null || it.lastPrice <= maxP }
            .filter {
                when (trendFilter) {
                    "BULLISH" -> it.changePercent24h > 0
                    "BEARISH" -> it.changePercent24h < 0
                    else -> true
                }
            }
            .let { list ->
                when (sortBy) {
                    ScreenerSort.VOLUME_DESC -> list.sortedByDescending { it.quoteVolume24h.takeIf { v -> v > 0 } ?: it.volume24h }
                    ScreenerSort.CHANGE_DESC -> list.sortedByDescending { it.changePercent24h }
                    ScreenerSort.CHANGE_ASC -> list.sortedBy { it.changePercent24h }
                    ScreenerSort.PRICE_DESC -> list.sortedByDescending { it.lastPrice }
                    ScreenerSort.SYMBOL_ASC -> list.sortedBy { it.symbol }
                }
            }
    }

    val totalPages = ((filteredRows.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    val pagedRows = filteredRows.drop(safePage * pageSize).take(pageSize)

    // CSV Export Launcher (Zero-permission Storage Access Framework)
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = viewModel.buildScreenerCsv(filteredRows)
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                viewModel.emitMessage("Exported ${filteredRows.size} rows to CSV")
            }.onFailure {
                viewModel.emitMessage("CSV export failed")
            }
        }
    }

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("Screener Filters") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minChangeStr,
                            onValueChange = { minChangeStr = it },
                            label = { Text("Min 24h %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxChangeStr,
                            onValueChange = { maxChangeStr = it },
                            label = { Text("Max 24h %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minPriceStr,
                            onValueChange = { minPriceStr = it },
                            label = { Text("Min Price") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxPriceStr,
                            onValueChange = { maxPriceStr = it },
                            label = { Text("Max Price") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL" to "All", "BULLISH" to "Bullish", "BEARISH" to "Bearish").forEach { (k, lbl) ->
                            FilterChip(selected = trendFilter == k, onClick = { trendFilter = k }, label = { Text(lbl) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { currentPage = 0; showFilterDialog = false }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    minChangeStr = ""; maxChangeStr = ""; minPriceStr = ""; maxPriceStr = ""; trendFilter = "ALL"
                    showFilterDialog = false
                }) { Text("Reset") }
            }
        )
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Filter Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveScreenerPreset(
                        name = presetName,
                        assetClass = activeAssetFilter ?: AssetClass.CRYPTO,
                        minChangePct = minChangeStr.toDoubleOrNull(),
                        maxChangePct = maxChangeStr.toDoubleOrNull(),
                        minPrice = minPriceStr.toDoubleOrNull(),
                        maxPrice = maxPriceStr.toDoubleOrNull(),
                        minVolume = null,
                        trendFilter = trendFilter
                    )
                    presetName = ""
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = marketColors.panelSurface,
            contentColor = marketColors.accent
        ) {
            listOf("Crypto", "Stocks", "Forex/Idx", "News & Cal").forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx; currentPage = 0 },
                    text = { Text(title, fontSize = 12.sp, maxLines = 1) }
                )
            }
        }

        if (selectedTab < 3) {
            // Screener Controls
            Surface(color = marketColors.panelSurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it; currentPage = 0 },
                            placeholder = { Text("Filter symbol or name...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("screener_search_input")
                        )
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.Default.Sort, contentDescription = "Sort screener", tint = marketColors.textPrimary)
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                ScreenerSort.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s.label) },
                                        onClick = { sortBy = s; showSortMenu = false }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { showFilterDialog = true }, modifier = Modifier.testTag("screener_filter_button")) {
                            Icon(Icons.Default.FilterList, contentDescription = "Custom filters", tint = marketColors.accent)
                        }
                        IconButton(onClick = { showSavePresetDialog = true }) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save filter preset", tint = marketColors.textPrimary)
                        }
                        IconButton(onClick = { csvLauncher.launch("marketpulse_screener_${System.currentTimeMillis()}.csv") }, modifier = Modifier.testTag("screener_csv_export")) {
                            Icon(Icons.Default.Download, contentDescription = "Export CSV", tint = marketColors.bull)
                        }
                    }

                    if (selectedTab in 1..2 && !isFinnhubConfigured) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "DEMO MODE: Stocks/Forex use simulated quotes. Configure FINNHUB_API_KEY in AI Studio Secrets for live data.",
                            fontSize = 10.sp,
                            color = marketColors.warning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(marketColors.warning.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (presets.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            presets.forEach { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        minChangeStr = preset.minChangePct?.toString().orEmpty()
                                        maxChangeStr = preset.maxChangePct?.toString().orEmpty()
                                        minPriceStr = preset.minPrice?.toString().orEmpty()
                                        maxPriceStr = preset.maxPrice?.toString().orEmpty()
                                        trendFilter = preset.trendFilter
                                        currentPage = 0
                                    },
                                    label = { Text(preset.name, fontSize = 11.sp) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete preset",
                                            modifier = Modifier.size(14.dp).clickable { viewModel.deleteScreenerPreset(preset.id) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = marketColors.border)

            if (pagedRows.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No instruments match your current filters.", color = marketColors.textSecondary)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(pagedRows, key = { it.symbol }) { item ->
                        ScreenerRowItem(
                            item = item,
                            onClick = { viewModel.selectSymbol(item.symbol, item.assetClass, openChartTab = true) }
                        )
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                }
            }

            // Pagination Bar
            Surface(color = marketColors.panelSurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${filteredRows.size} results • ${sortBy.label}", style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { if (safePage > 0) currentPage = safePage - 1 }, enabled = safePage > 0) {
                            Text("Prev", fontSize = 11.sp)
                        }
                        Text("${safePage + 1}/$totalPages", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textPrimary)
                        OutlinedButton(onClick = { if (safePage < totalPages - 1) currentPage = safePage + 1 }, enabled = safePage < totalPages - 1) {
                            Text("Next", fontSize = 11.sp)
                        }
                    }
                }
            }
        } else {
            // NEWS & ECONOMIC CALENDAR TAB
            NewsAndCalendarSection(
                news = news,
                newsIsLive = newsIsLive,
                newsLoading = newsLoading,
                economicEvents = economicEvents,
                calendarIsLive = calendarIsLive,
                isFinnhubConfigured = isFinnhubConfigured,
                onRefresh = { viewModel.refreshNewsAndCalendar(it) },
                onOpenUrl = { url ->
                    if (url.isNotBlank()) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ScreenerRowItem(
    item: TickerSummary,
    onClick: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val chgColor = if (item.changePercent24h >= 0) marketColors.bull else marketColors.bear

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.symbol, style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                    Surface(color = marketColors.panelElevated, shape = RoundedCornerShape(4.dp)) {
                        Text(item.exchange, fontSize = 9.sp, color = marketColors.textSecondary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                    }
                    Surface(
                        color = if (item.sourceMode.isLive) marketColors.bullAlpha else marketColors.warning.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            if (item.sourceMode.isLive) "LIVE" else "DEMO",
                            fontSize = 8.sp,
                            color = if (item.sourceMode.isLive) marketColors.bull else marketColors.warning,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(item.displayName, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(FormatUtils.formatPrice(item.lastPrice), style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = marketColors.textPrimary)
                Text(FormatUtils.formatPercent(item.changePercent24h), style = MonoNumericStyle.copy(fontSize = 12.sp), color = chgColor)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            when (item.assetClass) {
                AssetClass.CRYPTO -> {
                    Text("24h Vol: $${FormatUtils.formatCompactNumber(item.quoteVolume24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("H: ${FormatUtils.formatPrice(item.high24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("L: ${FormatUtils.formatPrice(item.low24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                }
                AssetClass.STOCK -> {
                    Text("MCap: ${item.marketCap?.let { "$" + FormatUtils.formatCompactNumber(it) } ?: "--"}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("P/E: ${item.peRatio?.let { String.format("%.1f", it) } ?: "--"}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("EPS: ${item.eps?.let { "$" + String.format("%.2f", it) } ?: "--"}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    item.sector?.let { Text(it, fontSize = 10.sp, color = marketColors.textSecondary) }
                }
                AssetClass.FOREX -> {
                    Text("Bid: ${item.bid?.let { FormatUtils.formatPrice(it) } ?: "--"}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("Ask: ${item.ask?.let { FormatUtils.formatPrice(it) } ?: "--"}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("Spread: ${item.spread?.let { String.format("%.5f", it) } ?: "--"}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                }
                AssetClass.INDEX -> {
                    Text("H: ${FormatUtils.formatPrice(item.high24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                    Text("L: ${FormatUtils.formatPrice(item.low24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun NewsAndCalendarSection(
    news: List<MarketNewsItem>,
    newsIsLive: Boolean,
    newsLoading: Boolean,
    economicEvents: List<EconomicEvent>,
    calendarIsLive: Boolean,
    isFinnhubConfigured: Boolean,
    onRefresh: (AssetClass?) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val marketColors = LocalMarketColors.current
    var subMode by remember { mutableIntStateOf(0) } // 0 News, 1 Calendar
    val sdf = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(marketColors.panelSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = subMode == 0, onClick = { subMode = 0 }, label = { Text("Market News") })
            FilterChip(selected = subMode == 1, onClick = { subMode = 1 }, label = { Text("Economic Calendar") })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onRefresh(null) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh news", tint = marketColors.accent)
            }
        }
        HorizontalDivider(color = marketColors.border)

        if (subMode == 0) {
            if (newsLoading && news.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = marketColors.accent)
                }
            } else if (news.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Icon(Icons.Default.Newspaper, contentDescription = null, tint = marketColors.textSecondary, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Unable to load live news feed. Check network connection.", color = marketColors.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onRefresh(null) }) { Text("Retry") }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(marketColors.panelElevated)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (newsIsLive) "LIVE FEED • CRYPTOCOMPARE / FINNHUB" else "CACHED NEWS",
                                style = MonoNumericStyle.copy(fontSize = 10.sp),
                                color = marketColors.bull
                            )
                        }
                    }
                    items(news, key = { it.id }) { article ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(article.url) }
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = marketColors.accent.copy(alpha = 0.16f), shape = RoundedCornerShape(4.dp)) {
                                    Text(article.source, fontSize = 10.sp, color = marketColors.accent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(sdf.format(Date(article.publishedAtMillis)), fontSize = 10.sp, color = marketColors.textSecondary, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.OpenInNew, contentDescription = "Read article", tint = marketColors.textSecondary, modifier = Modifier.size(14.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(article.title, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                            if (article.summary.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(article.summary, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary, maxLines = 3)
                            }
                        }
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                }
            }
        } else {
            if (!isFinnhubConfigured || (!calendarIsLive && economicEvents.isEmpty())) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text("Live Economic Calendar", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "To avoid fabricating macro events, MarketPulse requires a live FINNHUB_API_KEY in AI Studio Secrets to fetch real economic calendar releases.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = marketColors.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(economicEvents, key = { it.id }) { ev ->
                        val impactColor = when (ev.impact) {
                            EventImpact.HIGH -> marketColors.bear
                            EventImpact.MEDIUM -> marketColors.warning
                            EventImpact.LOW -> marketColors.textSecondary
                        }
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = impactColor.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                    Text(ev.impact.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = impactColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Text(ev.currency, style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.accent)
                                Text(sdf.format(Date(ev.timeMillis)), fontSize = 11.sp, color = marketColors.textSecondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(ev.title, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Actual: ${ev.actual ?: "--"}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textPrimary)
                                Text("Forecast: ${ev.forecast ?: "--"}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textSecondary)
                                Text("Previous: ${ev.previous ?: "--"}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textSecondary)
                            }
                        }
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                }
            }
        }
    }
}
