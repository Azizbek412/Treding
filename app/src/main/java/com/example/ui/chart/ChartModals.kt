package com.example.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.NotificationEntity
import com.example.data.local.SavedChartEntity
import com.example.data.local.WorkspaceLayoutEntity
import com.example.model.AlertCondition
import com.example.model.AlertFrequency
import com.example.model.AssetClass
import com.example.model.FormatUtils
import com.example.model.IndicatorCategory
import com.example.model.IndicatorConfig
import com.example.model.IndicatorType
import com.example.model.TickerSummary
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MonoNumericStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SymbolSearchModal(
    tickers: Map<String, TickerSummary>,
    onSelectSymbol: (String, AssetClass) -> Unit,
    onAddToWatchlist: (TickerSummary) -> Unit,
    onDismiss: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AssetClass?>(null) }

    val filtered = remember(tickers, query, selectedCategory) {
        tickers.values
            .filter { selectedCategory == null || it.assetClass == selectedCategory }
            .filter {
                query.isBlank() ||
                    it.symbol.contains(query, ignoreCase = true) ||
                    it.displayName.contains(query, ignoreCase = true)
            }
            .sortedByDescending { it.quoteVolume24h }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .border(1.dp, marketColors.border, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Symbol Search", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close symbol search", tint = marketColors.textSecondary)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search BTCUSDT, AAPL, EUR/USD...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("symbol_search_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") }
                    )
                    AssetClass.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(filtered, key = { it.symbol }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectSymbol(item.symbol, item.assetClass)
                                    onDismiss()
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.symbol, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                                    Surface(color = marketColors.panelElevated, shape = RoundedCornerShape(4.dp)) {
                                        Text(item.exchange, fontSize = 9.sp, color = marketColors.textSecondary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                    }
                                    if (!item.sourceMode.isLive) {
                                        Surface(color = marketColors.warning.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                            Text("DEMO", fontSize = 9.sp, color = marketColors.warning, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                    }
                                }
                                Text(item.displayName, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary, maxLines = 1)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(FormatUtils.formatPrice(item.lastPrice), style = MonoNumericStyle.copy(fontSize = 12.sp), color = marketColors.textPrimary)
                                val chgColor = if (item.changePercent24h >= 0) marketColors.bull else marketColors.bear
                                Text(FormatUtils.formatPercent(item.changePercent24h), style = MonoNumericStyle.copy(fontSize = 11.sp), color = chgColor)
                            }
                            IconButton(onClick = { onAddToWatchlist(item) }) {
                                Icon(Icons.Default.Add, contentDescription = "Add ${item.symbol} to watchlist", tint = marketColors.accent)
                            }
                        }
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                }
            }
        }
    }
}

@Composable
fun IndicatorManagerModal(
    activeIndicators: List<IndicatorConfig>,
    onAddIndicator: (IndicatorType) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onUpdateIndicator: (IndicatorConfig) -> Unit,
    onRemoveIndicator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<IndicatorCategory?>(null) }
    var editingConfig by remember { mutableStateOf<IndicatorConfig?>(null) }

    val colorChoices = listOf(0xFF2962FFL, 0xFFFF9800L, 0xFF00D084L, 0xFFF23645L, 0xFFAB47BCL, 0xFF00BCD4L, 0xFFFFCA28L)

    if (editingConfig != null) {
        val cfg = editingConfig!!
        var paramInputs by remember(cfg.id) { mutableStateOf(cfg.params.mapValues { it.value.toString() }) }
        var selectedColor by remember(cfg.id) { mutableStateOf(cfg.colorHex) }

        AlertDialog(
            onDismissRequest = { editingConfig = null },
            title = { Text("Configure ${cfg.type.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    paramInputs.forEach { (key, valStr) ->
                        OutlinedTextField(
                            value = valStr,
                            onValueChange = { newVal -> paramInputs = paramInputs + (key to newVal) },
                            label = { Text(key.replaceFirstChar { it.uppercase() }) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text("Line Color", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colorChoices.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (selectedColor == hex) 2.5.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { selectedColor = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = cfg.params.mapValues { (k, def) ->
                        paramInputs[k]?.toDoubleOrNull()?.coerceAtLeast(0.001) ?: def
                    }
                    onUpdateIndicator(cfg.copy(params = parsed, colorHex = selectedColor))
                    editingConfig = null
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { editingConfig = null }) { Text("Cancel") }
            }
        )
    }

    val catalog = remember(query, selectedCategory) {
        IndicatorType.entries
            .filter { selectedCategory == null || it.category == selectedCategory }
            .filter {
                query.isBlank() ||
                    it.displayName.contains(query, ignoreCase = true) ||
                    it.shortName.contains(query, ignoreCase = true)
            }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .border(1.dp, marketColors.border, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Technical Indicators", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close indicators", tint = marketColors.textSecondary)
                    }
                }
                if (activeIndicators.isNotEmpty()) {
                    Text("Active on Chart", style = MaterialTheme.typography.labelLarge, color = marketColors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    activeIndicators.forEach { ind ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .background(marketColors.panelElevated, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(ind.colorHex)))
                            Spacer(Modifier.width(8.dp))
                            Text(ind.summaryLabel(), style = MonoNumericStyle.copy(fontSize = 12.sp), color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                            IconButton(onClick = { editingConfig = ind }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = "Configure ${ind.summaryLabel()}", tint = marketColors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onToggleVisibility(ind.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    if (ind.enabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle visibility",
                                    tint = if (ind.enabled) marketColors.accent else marketColors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { onRemoveIndicator(ind.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove indicator", tint = marketColors.bear, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search RSI, MACD, Supertrend, Ichimoku...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("indicator_search_input")
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") })
                    IndicatorCategory.entries.forEach { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.label) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(catalog, key = { it.name }) { type ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAddIndicator(type) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(type.displayName, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                                Text(
                                    "${type.category.label} • ${if (type.overlayOnMainChart) "Main Overlay" else "Oscillator / Sub-pane"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = marketColors.textSecondary
                                )
                            }
                            Icon(Icons.Default.Add, contentDescription = "Add ${type.displayName}", tint = marketColors.accent)
                        }
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                }
            }
        }
    }
}

@Composable
fun SaveChartAndLayoutModal(
    savedCharts: List<SavedChartEntity>,
    savedLayouts: List<WorkspaceLayoutEntity>,
    onSaveChart: (String) -> Unit,
    onRestoreChart: (SavedChartEntity) -> Unit,
    onDeleteChart: (Long) -> Unit,
    onSaveLayout: (String) -> Unit,
    onRestoreLayout: (WorkspaceLayoutEntity) -> Unit,
    onDeleteLayout: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    var chartName by remember { mutableStateOf("") }
    var layoutName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .border(1.dp, marketColors.border, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Saved Charts & Workspaces", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = marketColors.textSecondary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = chartName,
                        onValueChange = { chartName = it },
                        label = { Text("Save active chart as...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        onSaveChart(chartName)
                        chartName = ""
                    }) { Text("Save") }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = layoutName,
                        onValueChange = { layoutName = it },
                        label = { Text("Save multi-chart layout...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        onSaveLayout(layoutName)
                        layoutName = ""
                    }) { Text("Layout") }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    if (savedCharts.isNotEmpty()) {
                        item {
                            Text("Charts", style = MaterialTheme.typography.labelLarge, color = marketColors.accent)
                        }
                        items(savedCharts, key = { "c_${it.id}" }) { sc ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onRestoreChart(sc)
                                        onDismiss()
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(sc.name, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                                    Text("${sc.symbol} • ${sc.timeframeLabel} • ${sc.chartType}", style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                                }
                                IconButton(onClick = { onDeleteChart(sc.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete chart", tint = marketColors.bear)
                                }
                            }
                            HorizontalDivider(color = marketColors.gridLine)
                        }
                    }
                    if (savedLayouts.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("Workspaces", style = MaterialTheme.typography.labelLarge, color = marketColors.bull)
                        }
                        items(savedLayouts, key = { "l_${it.id}" }) { wl ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onRestoreLayout(wl)
                                        onDismiss()
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(wl.name, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                                    Text("Layout: ${wl.layoutMode} • Sync: ${if (wl.syncSymbol) "Sym " else ""}${if (wl.syncTimeframe) "TF" else ""}", style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                                }
                                IconButton(onClick = { onDeleteLayout(wl.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete layout", tint = marketColors.bear)
                                }
                            }
                            HorizontalDivider(color = marketColors.gridLine)
                        }
                    }
                    if (savedCharts.isEmpty() && savedLayouts.isEmpty()) {
                        item {
                            Text("No saved charts or layouts yet.", style = MaterialTheme.typography.bodyMedium, color = marketColors.textSecondary, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickAlertModal(
    symbol: String,
    assetClass: AssetClass,
    currentPrice: Double,
    onCreateAlert: (AlertCondition, Double, AlertFrequency, Int?, Boolean, Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    var condition by remember { mutableStateOf(AlertCondition.PRICE_ABOVE) }
    var targetStr by remember { mutableStateOf(FormatUtils.formatPrice(currentPrice).replace(",", "")) }
    var frequency by remember { mutableStateOf(AlertFrequency.ONCE) }
    var expireHours by remember { mutableStateOf<Int?>(24) }
    var inApp by remember { mutableStateOf(true) }
    var push by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Alert • $symbol") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Condition", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AlertCondition.entries.forEach { cond ->
                        FilterChip(
                            selected = condition == cond,
                            onClick = {
                                condition = cond
                                if (cond == AlertCondition.RSI_ABOVE) targetStr = "70"
                                else if (cond == AlertCondition.RSI_BELOW) targetStr = "30"
                                else if (cond == AlertCondition.PCT_INCREASE || cond == AlertCondition.PCT_DECREASE) targetStr = "5"
                                else targetStr = FormatUtils.formatPrice(currentPrice).replace(",", "")
                            },
                            label = { Text(cond.label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = targetStr,
                    onValueChange = { targetStr = it },
                    label = { Text("Target Value") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("alert_target_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertFrequency.entries.forEach { freq ->
                        FilterChip(selected = frequency == freq, onClick = { frequency = freq }, label = { Text(freq.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24 to "24h", 168 to "7d", null to "Never").forEach { (hrs, lbl) ->
                        FilterChip(selected = expireHours == hrs, onClick = { expireHours = hrs }, label = { Text("Exp: $lbl", fontSize = 11.sp) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("In-App Alert", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = inApp, onCheckedChange = { inApp = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Device Notification", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = push, onCheckedChange = { push = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Alert Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = targetStr.toDoubleOrNull()
                    if (target != null) {
                        onCreateAlert(condition, target, frequency, expireHours, inApp, push, note)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("confirm_create_alert_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Create Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NotificationsModal(
    notifications: List<NotificationEntity>,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val marketColors = LocalMarketColors.current
    val sdf = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .border(1.dp, marketColors.border, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = marketColors.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Notifications", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onMarkAllRead) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Mark all read", tint = marketColors.bull)
                    }
                    IconButton(onClick = onClearAll) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear notifications", tint = marketColors.textSecondary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = marketColors.textSecondary)
                    }
                }
                HorizontalDivider(color = marketColors.gridLine)
                if (notifications.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No notifications yet. Price alerts and paper order fills appear here.", style = MaterialTheme.typography.bodyMedium, color = marketColors.textSecondary)
                    }
                } else {
                    LazyColumn {
                        items(notifications, key = { it.id }) { n ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (!n.isRead) marketColors.accent.copy(alpha = 0.08f) else Color.Transparent)
                                    .padding(vertical = 8.dp, horizontal = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                                    Text(sdf.format(Date(n.createdAtMillis)), style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                                }
                                Text(n.body, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                            }
                            HorizontalDivider(color = marketColors.gridLine)
                        }
                    }
                }
            }
        }
    }
}
