package com.example.ui.watchlist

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.WatchlistEntity
import com.example.data.local.WatchlistItemEntity
import com.example.model.AssetClass
import com.example.model.FormatUtils
import com.example.model.TickerSummary
import com.example.ui.chart.SymbolSearchModal
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MonoNumericStyle
import com.example.viewmodel.MarketPulseViewModel

@Composable
fun WatchlistScreen(
    viewModel: MarketPulseViewModel,
    watchlists: List<WatchlistEntity>,
    selectedWatchlistId: Long?,
    items: List<WatchlistItemEntity>,
    tickers: Map<String, TickerSummary>,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingList by remember { mutableStateOf<WatchlistEntity?>(null) }
    var showAddSymbolModal by remember { mutableStateOf(false) }
    var detailItem by remember { mutableStateOf<WatchlistItemEntity?>(null) }
    var listNameInput by remember { mutableStateOf("") }

    val activeWatchlist = watchlists.firstOrNull { it.id == selectedWatchlistId } ?: watchlists.firstOrNull()

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Watchlist") },
            text = {
                OutlinedTextField(
                    value = listNameInput,
                    onValueChange = { listNameInput = it },
                    label = { Text("Watchlist Name") },
                    singleLine = true,
                    modifier = Modifier.testTag("create_watchlist_input")
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createWatchlist(listNameInput)
                    listNameInput = ""
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false; listNameInput = "" }) { Text("Cancel") }
            }
        )
    }

    if (renamingList != null) {
        val target = renamingList!!
        AlertDialog(
            onDismissRequest = { renamingList = null },
            title = { Text("Rename Watchlist") },
            text = {
                OutlinedTextField(
                    value = listNameInput,
                    onValueChange = { listNameInput = it },
                    label = { Text("New Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameWatchlist(target.id, listNameInput)
                    listNameInput = ""
                    renamingList = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingList = null; listNameInput = "" }) { Text("Cancel") }
            }
        )
    }

    if (showAddSymbolModal) {
        SymbolSearchModal(
            tickers = tickers,
            onSelectSymbol = { sym, ac -> viewModel.selectSymbol(sym, ac, openChartTab = true) },
            onAddToWatchlist = { viewModel.addSymbolToActiveWatchlist(it) },
            onDismiss = { showAddSymbolModal = false }
        )
    }

    if (detailItem != null) {
        val item = detailItem!!
        val ticker = tickers[item.symbol]
        val ac = AssetClass.entries.firstOrNull { it.name == item.assetClass } ?: AssetClass.CRYPTO
        AlertDialog(
            onDismissRequest = { detailItem = null },
            title = { Text("${item.symbol} • ${item.exchange}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                    if (ticker != null) {
                        Text("Last: ${FormatUtils.formatPrice(ticker.lastPrice)}", style = MonoNumericStyle)
                        Text("24h Change: ${FormatUtils.formatPercent(ticker.changePercent24h)}", style = MonoNumericStyle)
                        Text("24h High: ${FormatUtils.formatPrice(ticker.high24h)}", style = MonoNumericStyle)
                        Text("24h Low: ${FormatUtils.formatPrice(ticker.low24h)}", style = MonoNumericStyle)
                        Text("Volume: ${FormatUtils.formatCompactNumber(ticker.quoteVolume24h.takeIf { it > 0 } ?: ticker.volume24h)}", style = MonoNumericStyle)
                        Text("Source: ${ticker.sourceMode.badgeLabel}", style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.selectSymbol(item.symbol, ac, openChartTab = true)
                    detailItem = null
                }) { Text("Open in Chart") }
            },
            dismissButton = {
                TextButton(onClick = { detailItem = null }) { Text("Close") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
    ) {
        // Header + Watchlist Actions
        Surface(color = marketColors.panelSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Watchlists", style = MaterialTheme.typography.headlineSmall, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showAddSymbolModal = true }, modifier = Modifier.testTag("watchlist_add_symbol_button")) {
                        Icon(Icons.Default.Add, contentDescription = "Add symbol to watchlist", tint = marketColors.accent)
                    }
                    IconButton(onClick = { listNameInput = ""; showCreateDialog = true }, modifier = Modifier.testTag("watchlist_create_button")) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "Create new watchlist", tint = marketColors.textPrimary)
                    }
                    if (activeWatchlist != null) {
                        IconButton(onClick = {
                            listNameInput = activeWatchlist.name
                            renamingList = activeWatchlist
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename watchlist", tint = marketColors.textSecondary)
                        }
                        if (watchlists.size > 1) {
                            IconButton(onClick = { viewModel.deleteWatchlist(activeWatchlist.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete watchlist", tint = marketColors.bear)
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    watchlists.forEach { wl ->
                        FilterChip(
                            selected = wl.id == activeWatchlist?.id,
                            onClick = { viewModel.selectWatchlist(wl.id) },
                            label = { Text(wl.name) }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = marketColors.border)

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = marketColors.textSecondary, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("This watchlist is empty", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { showAddSymbolModal = true }) { Text("Add Symbols") }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    val ticker = tickers[item.symbol]
                    val ac = AssetClass.entries.firstOrNull { it.name == item.assetClass } ?: AssetClass.CRYPTO
                    val price = ticker?.lastPrice ?: 0.0
                    val chgPct = ticker?.changePercent24h ?: 0.0
                    val isBull = chgPct >= 0.0
                    val chgColor = if (isBull) marketColors.bull else marketColors.bear

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectSymbol(item.symbol, ac, openChartTab = true) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.symbol, style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                                    Surface(color = marketColors.panelElevated, shape = RoundedCornerShape(4.dp)) {
                                        Text(item.exchange, fontSize = 9.sp, color = marketColors.textSecondary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                    if (ticker != null && !ticker.sourceMode.isLive) {
                                        Surface(color = marketColors.warning.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                            Text("DEMO", fontSize = 9.sp, color = marketColors.warning, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                Text(item.displayName, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary, maxLines = 1)
                            }

                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 6.dp)) {
                                Text(
                                    text = if (price > 0) FormatUtils.formatPrice(price) else "--",
                                    style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                    color = marketColors.textPrimary
                                )
                                Surface(
                                    color = if (isBull) marketColors.bullAlpha else marketColors.bearAlpha,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = FormatUtils.formatPercent(chgPct),
                                        style = MonoNumericStyle.copy(fontSize = 11.sp),
                                        color = chgColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { viewModel.moveWatchlistItem(item, -1) },
                                enabled = index > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = if (index > 0) marketColors.textSecondary else marketColors.border, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { viewModel.moveWatchlistItem(item, 1) },
                                enabled = index < items.lastIndex,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = if (index < items.lastIndex) marketColors.textSecondary else marketColors.border, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { viewModel.removeWatchlistItem(item.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove from watchlist", tint = marketColors.bear, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (ticker != null && ticker.high24h > ticker.low24h) {
                            Spacer(Modifier.height(6.dp))
                            val progress = ((ticker.lastPrice - ticker.low24h) / (ticker.high24h - ticker.low24h)).toFloat().coerceIn(0f, 1f)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("L ${FormatUtils.formatPrice(ticker.low24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = chgColor,
                                    trackColor = marketColors.panelElevated,
                                    modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                                Text("H ${FormatUtils.formatPrice(ticker.high24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                                Text("Vol ${FormatUtils.formatCompactNumber(ticker.quoteVolume24h.takeIf { it > 0 } ?: ticker.volume24h)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary, modifier = Modifier.clickable { detailItem = item })
                            }
                        }
                    }
                    HorizontalDivider(color = marketColors.gridLine)
                }
            }
        }
    }
}
