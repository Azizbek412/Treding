package com.example.ui.trading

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AlertEntity
import com.example.data.local.AlertHistoryEntity
import com.example.data.local.OrderEntity
import com.example.data.local.PositionEntity
import com.example.data.local.TradingAccountEntity
import com.example.data.local.TransactionEntity
import com.example.model.AlertCondition
import com.example.model.AlertFrequency
import com.example.model.AlertStatus
import com.example.model.AssetClass
import com.example.model.FormatUtils
import com.example.model.OrderSide
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.TickerSummary
import com.example.ui.chart.QuickAlertModal
import com.example.ui.chart.SymbolSearchModal
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.MonoNumericStyle
import com.example.viewmodel.MarketPulseViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PaperTradingScreen(
    viewModel: MarketPulseViewModel,
    activeSymbol: String,
    activeAssetClass: AssetClass,
    tickers: Map<String, TickerSummary>,
    account: TradingAccountEntity?,
    positions: List<PositionEntity>,
    orders: List<OrderEntity>,
    transactions: List<TransactionEntity>,
    alerts: List<AlertEntity>,
    alertHistory: List<AlertHistoryEntity>,
    defaultLeverage: Int,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var subTab by remember { mutableIntStateOf(0) } // 0 Ticket, 1 Positions, 2 Orders & History, 3 Alerts
    var showResetConfirm by remember { mutableStateOf(false) }
    var showSymbolPicker by remember { mutableStateOf(false) }
    var showAlertModal by remember { mutableStateOf(false) }
    var editingAlert by remember { mutableStateOf<AlertEntity?>(null) }

    val acc = account ?: TradingAccountEntity()
    val liveTicker = tickers[activeSymbol]
    val livePrice = liveTicker?.lastPrice ?: 0.0

    val unrealizedPnl = remember(positions, tickers) {
        positions.sumOf { pos ->
            val px = tickers[pos.symbol]?.lastPrice ?: pos.avgEntryPrice
            if (pos.side == OrderSide.BUY.name) (px - pos.avgEntryPrice) * pos.quantity
            else (pos.avgEntryPrice - px) * pos.quantity
        }
    }
    val lockedMargin = remember(positions) { positions.sumOf { it.marginUsed } }
    val totalEquity = acc.cashBalance + lockedMargin + unrealizedPnl

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Paper Account?") },
            text = { Text("This closes all open paper positions, clears order history, and restores your virtual balance to $10,000.00.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetPaperAccount()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = marketColors.bear)
                ) { Text("Reset $10,000") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showSymbolPicker) {
        SymbolSearchModal(
            tickers = tickers,
            onSelectSymbol = { sym, ac -> viewModel.selectSymbol(sym, ac) },
            onAddToWatchlist = { viewModel.addSymbolToActiveWatchlist(it) },
            onDismiss = { showSymbolPicker = false }
        )
    }

    if (showAlertModal || editingAlert != null) {
        val editTarget = editingAlert
        QuickAlertModal(
            symbol = editTarget?.symbol ?: activeSymbol,
            assetClass = editTarget?.let { AssetClass.entries.firstOrNull { a -> a.name == it.assetClass } } ?: activeAssetClass,
            currentPrice = editTarget?.targetValue ?: livePrice,
            onCreateAlert = { cond, target, freq, exp, inApp, push, note ->
                viewModel.createOrUpdateAlert(
                    existingId = editTarget?.id ?: 0L,
                    symbol = editTarget?.symbol ?: activeSymbol,
                    assetClass = activeAssetClass,
                    condition = cond,
                    targetValue = target,
                    frequency = freq,
                    expiresHours = exp,
                    notifyInApp = inApp,
                    notifyPush = push,
                    note = note
                )
            },
            onDismiss = {
                showAlertModal = false
                editingAlert = null
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
    ) {
        // Paper Trading Header & Equity Summary
        Surface(color = marketColors.panelSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Paper Trading", style = MaterialTheme.typography.headlineSmall, color = marketColors.textPrimary)
                        Text(
                            stringResource(R.string.paper_trading_disclaimer),
                            fontSize = 10.sp,
                            color = marketColors.warning
                        )
                    }
                    IconButton(onClick = { showResetConfirm = true }, modifier = Modifier.testTag("reset_paper_account_button")) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset paper account", tint = marketColors.textSecondary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(marketColors.panelElevated, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PortfolioStat("Equity", FormatUtils.formatUsd(totalEquity), marketColors.textPrimary)
                    PortfolioStat("Available", FormatUtils.formatUsd(acc.cashBalance), marketColors.textPrimary)
                    PortfolioStat(
                        "Unrealized",
                        FormatUtils.formatUsd(unrealizedPnl),
                        if (unrealizedPnl >= 0) marketColors.bull else marketColors.bear
                    )
                    PortfolioStat(
                        "Realized",
                        FormatUtils.formatUsd(acc.realizedPnl),
                        if (acc.realizedPnl >= 0) marketColors.bull else marketColors.bear
                    )
                }
            }
        }

        TabRow(selectedTabIndex = subTab, containerColor = marketColors.panelSurface, contentColor = marketColors.accent) {
            listOf("Order", "Positions (${positions.size})", "History", "Alerts (${alerts.count { it.status == AlertStatus.ACTIVE.name }})").forEachIndexed { idx, title ->
                Tab(selected = subTab == idx, onClick = { subTab = idx }, text = { Text(title, fontSize = 11.sp, maxLines = 1) })
            }
        }

        when (subTab) {
            0 -> OrderTicketTab(
                activeSymbol = activeSymbol,
                activeAssetClass = activeAssetClass,
                livePrice = livePrice,
                availableBalance = acc.cashBalance,
                defaultLeverage = defaultLeverage,
                onPickSymbol = { showSymbolPicker = true },
                onPlaceOrder = { side, type, qty, limit, sl, tp, lev ->
                    viewModel.placePaperOrder(activeSymbol, activeAssetClass, side, type, qty, limit, sl, tp, lev)
                }
            )
            1 -> PositionsTab(
                positions = positions,
                tickers = tickers,
                onClosePosition = { viewModel.closePaperPosition(it) },
                onOpenChart = { sym, ac -> viewModel.selectSymbol(sym, ac, openChartTab = true) }
            )
            2 -> OrdersAndLedgerTab(
                orders = orders,
                transactions = transactions,
                onCancelOrder = { viewModel.cancelPaperOrder(it) }
            )
            3 -> AlertsManagerTab(
                alerts = alerts,
                history = alertHistory,
                onAddAlert = { showAlertModal = true },
                onEditAlert = { editingAlert = it },
                onTogglePause = { viewModel.togglePauseAlert(it) },
                onDeleteAlert = { viewModel.deleteAlert(it.id) }
            )
        }
    }
}

@Composable
private fun PortfolioStat(label: String, value: String, color: Color) {
    val marketColors = LocalMarketColors.current
    Column {
        Text(label, fontSize = 10.sp, color = marketColors.textSecondary)
        Text(value, style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun OrderTicketTab(
    activeSymbol: String,
    activeAssetClass: AssetClass,
    livePrice: Double,
    availableBalance: Double,
    defaultLeverage: Int,
    onPickSymbol: () -> Unit,
    onPlaceOrder: (OrderSide, OrderType, Double, Double?, Double?, Double?, Int) -> Unit
) {
    val marketColors = LocalMarketColors.current
    var side by remember { mutableStateOf(OrderSide.BUY) }
    var orderType by remember { mutableStateOf(OrderType.MARKET) }
    var qtyStr by remember { mutableStateOf("0.01") }
    var limitStr by remember(activeSymbol, livePrice) { mutableStateOf(if (livePrice > 0) FormatUtils.formatPrice(livePrice).replace(",", "") else "") }
    var slStr by remember { mutableStateOf("") }
    var tpStr by remember { mutableStateOf("") }
    var leverage by remember(defaultLeverage) { mutableIntStateOf(defaultLeverage) }

    val qty = qtyStr.toDoubleOrNull() ?: 0.0
    val effectivePrice = if (orderType == OrderType.LIMIT) (limitStr.toDoubleOrNull() ?: livePrice) else livePrice
    val notional = qty * effectivePrice
    val marginRequired = if (leverage > 0) notional / leverage else notional
    val estimatedFee = notional * 0.001

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Symbol Card
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, marketColors.border, RoundedCornerShape(10.dp))
                .clickable { onPickSymbol() }
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(activeSymbol, style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                    Text("${activeAssetClass.label} • Tap to switch instrument", fontSize = 11.sp, color = marketColors.textSecondary)
                }
                Text(
                    if (livePrice > 0) FormatUtils.formatPrice(livePrice) else "--",
                    style = MonoNumericStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = marketColors.accent
                )
            }
        }

        // Side Buy / Sell
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { side = OrderSide.BUY },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (side == OrderSide.BUY) marketColors.bull else marketColors.panelElevated,
                    contentColor = if (side == OrderSide.BUY) Color.Black else marketColors.textSecondary
                ),
                modifier = Modifier.weight(1f).testTag("order_side_buy")
            ) { Text("BUY / LONG", fontWeight = FontWeight.Bold) }

            Button(
                onClick = { side = OrderSide.SELL },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (side == OrderSide.SELL) marketColors.bear else marketColors.panelElevated,
                    contentColor = if (side == OrderSide.SELL) Color.White else marketColors.textSecondary
                ),
                modifier = Modifier.weight(1f).testTag("order_side_sell")
            ) { Text("SELL / SHORT", fontWeight = FontWeight.Bold) }
        }

        // Order Type
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OrderType.entries.forEach { ot ->
                FilterChip(selected = orderType == ot, onClick = { orderType = ot }, label = { Text("${ot.label} Order") })
            }
        }

        if (orderType == OrderType.LIMIT) {
            OutlinedTextField(
                value = limitStr,
                onValueChange = { limitStr = it },
                label = { Text("Limit Price") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = qtyStr,
            onValueChange = { qtyStr = it },
            label = { Text("Quantity ($activeSymbol)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("order_qty_input")
        )

        // Quick Sizing Chips (% of available balance)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.10 to "10%", 0.25 to "25%", 0.50 to "50%", 0.90 to "90%").forEach { (pct, lbl) ->
                FilterChip(
                    selected = false,
                    onClick = {
                        if (effectivePrice > 0) {
                            val budget = availableBalance * pct * leverage
                            val calcQty = budget / effectivePrice
                            qtyStr = String.format(Locale.US, "%.4f", calcQty)
                        }
                    },
                    label = { Text(lbl, fontSize = 11.sp) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = slStr,
                onValueChange = { slStr = it },
                label = { Text("Stop-Loss (opt)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = tpStr,
                onValueChange = { tpStr = it },
                label = { Text("Take-Profit (opt)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Leverage Selector + Risk Warning
        Text("Simulated Leverage: ${leverage}x", style = MaterialTheme.typography.labelLarge, color = marketColors.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 5, 10, 20).forEach { lev ->
                FilterChip(selected = leverage == lev, onClick = { leverage = lev }, label = { Text("${lev}x") })
            }
        }
        if (leverage > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(marketColors.warning.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = marketColors.warning, modifier = Modifier.size(16.dp))
                Text(
                    "High leverage (${leverage}x) amplifies both unrealized gains and losses in virtual paper trading.",
                    fontSize = 10.sp,
                    color = marketColors.warning
                )
            }
        }

        // Order Summary
        Surface(color = marketColors.panelSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SummaryLine("Notional Value", FormatUtils.formatUsd(notional))
                SummaryLine("Required Margin (${leverage}x)", FormatUtils.formatUsd(marginRequired))
                SummaryLine("Est. Fee (0.10%)", FormatUtils.formatUsd(estimatedFee))
            }
        }

        Button(
            onClick = {
                onPlaceOrder(
                    side,
                    orderType,
                    qty,
                    limitStr.toDoubleOrNull(),
                    slStr.toDoubleOrNull(),
                    tpStr.toDoubleOrNull(),
                    leverage
                )
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (side == OrderSide.BUY) marketColors.bull else marketColors.bear,
                contentColor = if (side == OrderSide.BUY) Color.Black else Color.White
            ),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_paper_order_button")
        ) {
            Text("Place Paper ${side.label} Order", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    val marketColors = LocalMarketColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
        Text(value, style = MonoNumericStyle.copy(fontSize = 12.sp), color = marketColors.textPrimary)
    }
}

@Composable
private fun PositionsTab(
    positions: List<PositionEntity>,
    tickers: Map<String, TickerSummary>,
    onClosePosition: (String) -> Unit,
    onOpenChart: (String, AssetClass) -> Unit
) {
    val marketColors = LocalMarketColors.current
    if (positions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No open paper positions. Place a Market or Limit order to start.", color = marketColors.textSecondary)
        }
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(positions, key = { it.symbol }) { pos ->
            val mark = tickers[pos.symbol]?.lastPrice ?: pos.avgEntryPrice
            val isLong = pos.side == OrderSide.BUY.name
            val pnl = if (isLong) (mark - pos.avgEntryPrice) * pos.quantity else (pos.avgEntryPrice - mark) * pos.quantity
            val roePct = if (pos.marginUsed > 0) (pnl / pos.marginUsed) * 100.0 else 0.0
            val pnlColor = if (pnl >= 0) marketColors.bull else marketColors.bear

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val ac = AssetClass.entries.firstOrNull { it.name == pos.assetClass } ?: AssetClass.CRYPTO
                        onOpenChart(pos.symbol, ac)
                    }
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isLong) marketColors.bullAlpha else marketColors.bearAlpha,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            "${if (isLong) "LONG" else "SHORT"} ${pos.leverage}x",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLong) marketColors.bull else marketColors.bear,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(pos.symbol, style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
                    Text(
                        "${FormatUtils.formatUsd(pnl)} (${FormatUtils.formatPercent(roePct)})",
                        style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = pnlColor
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Qty: ${String.format(Locale.US, "%.4f", pos.quantity)}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textSecondary)
                    Text("Entry: ${FormatUtils.formatPrice(pos.avgEntryPrice)}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textSecondary)
                    Text("Mark: ${FormatUtils.formatPrice(mark)}", style = MonoNumericStyle.copy(fontSize = 11.sp), color = marketColors.textPrimary)
                }
                if (pos.stopLoss != null || pos.takeProfit != null) {
                    Spacer(Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pos.stopLoss?.let { Text("SL: ${FormatUtils.formatPrice(it)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.bear) }
                        pos.takeProfit?.let { Text("TP: ${FormatUtils.formatPrice(it)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.bull) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onClosePosition(pos.symbol) },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Close at Market", fontSize = 12.sp) }
            }
            HorizontalDivider(color = marketColors.gridLine)
        }
    }
}

@Composable
private fun OrdersAndLedgerTab(
    orders: List<OrderEntity>,
    transactions: List<TransactionEntity>,
    onCancelOrder: (OrderEntity) -> Unit
) {
    val marketColors = LocalMarketColors.current
    val sdf = remember { SimpleDateFormat("MM/dd HH:mm", Locale.US) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                "Orders (${orders.size})",
                style = MaterialTheme.typography.titleSmall,
                color = marketColors.accent,
                modifier = Modifier.padding(12.dp)
            )
        }
        if (orders.isEmpty()) {
            item {
                Text("No paper orders recorded yet.", color = marketColors.textSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        } else {
            items(orders, key = { "ord_${it.id}" }) { ord ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${ord.side} ${ord.orderType} • ${ord.symbol}", style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                        val px = ord.filledPrice ?: ord.limitPrice ?: 0.0
                        Text(
                            "Qty ${ord.quantity} @ ${FormatUtils.formatPrice(px)} • ${ord.status} • ${sdf.format(Date(ord.createdAtMillis))}",
                            style = MonoNumericStyle.copy(fontSize = 11.sp),
                            color = marketColors.textSecondary
                        )
                    }
                    if (ord.status == OrderStatus.OPEN.name) {
                        IconButton(onClick = { onCancelOrder(ord) }) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancel order", tint = marketColors.bear)
                        }
                    }
                }
                HorizontalDivider(color = marketColors.gridLine)
            }
        }

        item {
            Text(
                "Transaction Ledger (${transactions.size})",
                style = MaterialTheme.typography.titleSmall,
                color = marketColors.bull,
                modifier = Modifier.padding(12.dp)
            )
        }
        items(transactions, key = { "tx_${it.id}" }) { tx ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${tx.action} • ${tx.symbol}", style = MaterialTheme.typography.bodyMedium, color = marketColors.textPrimary)
                    Text("${sdf.format(Date(tx.timestampMillis))} • Fee ${FormatUtils.formatUsd(tx.fee)}", fontSize = 10.sp, color = marketColors.textSecondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "PnL ${FormatUtils.formatUsd(tx.realizedPnl)}",
                        style = MonoNumericStyle.copy(fontSize = 11.sp),
                        color = if (tx.realizedPnl >= 0) marketColors.bull else marketColors.bear
                    )
                    Text("Bal ${FormatUtils.formatUsd(tx.balanceAfter)}", style = MonoNumericStyle.copy(fontSize = 10.sp), color = marketColors.textSecondary)
                }
            }
            HorizontalDivider(color = marketColors.gridLine)
        }
    }
}

@Composable
private fun AlertsManagerTab(
    alerts: List<AlertEntity>,
    history: List<AlertHistoryEntity>,
    onAddAlert: () -> Unit,
    onEditAlert: (AlertEntity) -> Unit,
    onTogglePause: (AlertEntity) -> Unit,
    onDeleteAlert: (AlertEntity) -> Unit
) {
    val marketColors = LocalMarketColors.current
    val sdf = remember { SimpleDateFormat("MM/dd HH:mm", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Price & Indicator Alerts", style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary, modifier = Modifier.weight(1f))
            Button(onClick = onAddAlert, modifier = Modifier.testTag("alerts_tab_add_button")) {
                Icon(Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Alert")
            }
        }
        HorizontalDivider(color = marketColors.border)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (alerts.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("No alerts configured. Tap New Alert to monitor price or RSI conditions.", color = marketColors.textSecondary)
                    }
                }
            } else {
                items(alerts, key = { "al_${it.id}" }) { al ->
                    val statusColor = when (al.status) {
                        AlertStatus.ACTIVE.name -> marketColors.bull
                        AlertStatus.TRIGGERED.name -> marketColors.accent
                        AlertStatus.PAUSED.name -> marketColors.warning
                        else -> marketColors.textSecondary
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(al.symbol, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                                Surface(color = statusColor.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                                    Text(al.status, fontSize = 9.sp, color = statusColor, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                }
                            }
                            Text(
                                "${AlertCondition.fromName(al.condition).label} ${FormatUtils.formatPrice(al.targetValue)} • ${al.frequency}",
                                style = MonoNumericStyle.copy(fontSize = 11.sp),
                                color = marketColors.textSecondary
                            )
                        }
                        IconButton(onClick = { onEditAlert(al) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit alert", tint = marketColors.textSecondary)
                        }
                        IconButton(onClick = { onTogglePause(al) }) {
                            Icon(
                                if (al.status == AlertStatus.PAUSED.name) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = "Pause/Resume alert",
                                tint = marketColors.warning
                            )
                        }
                        IconButton(onClick = { onDeleteAlert(al) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete alert", tint = marketColors.bear)
                        }
                    }
                    HorizontalDivider(color = marketColors.gridLine)
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Text("Trigger History", style = MaterialTheme.typography.titleSmall, color = marketColors.accent, modifier = Modifier.padding(12.dp))
                }
                items(history, key = { "ah_${it.id}" }) { h ->
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(h.message, style = MaterialTheme.typography.bodySmall, color = marketColors.textPrimary)
                        Text(sdf.format(Date(h.triggeredAtMillis)), fontSize = 10.sp, color = marketColors.textSecondary)
                    }
                    HorizontalDivider(color = marketColors.gridLine)
                }
            }
        }
    }
}
