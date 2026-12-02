package com.example.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AlertDao
import com.example.data.local.AlertEntity
import com.example.data.local.AlertHistoryEntity
import com.example.data.local.MarketPulseDatabase
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationEntity
import com.example.data.local.OrderEntity
import com.example.data.local.PaperTradingDao
import com.example.data.local.PositionEntity
import com.example.data.local.TradingAccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserProfileDao
import com.example.data.local.UserProfileEntity
import com.example.domain.IndicatorEngine
import com.example.model.AlertCondition
import com.example.model.AlertFrequency
import com.example.model.AlertStatus
import com.example.model.AssetClass
import com.example.model.Candle
import com.example.model.FormatUtils
import com.example.model.OrderSide
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.TickerSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.abs

class PaperTradingRepository(private val dao: PaperTradingDao, private val notificationDao: NotificationDao) {

    private val mutex = Mutex()
    private val feeRate = 0.001 // 0.1% simulated trading fee

    suspend fun placeOrder(
        symbol: String,
        assetClass: AssetClass,
        side: OrderSide,
        orderType: OrderType,
        quantity: Double,
        marketPrice: Double,
        limitPrice: Double? = null,
        stopLoss: Double? = null,
        takeProfit: Double? = null,
        leverage: Int = 1
    ): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (quantity <= 0.0) return@withContext Result.failure(IllegalArgumentException("Quantity must be greater than 0"))
            if (marketPrice <= 0.0) return@withContext Result.failure(IllegalArgumentException("Live price unavailable"))
            val safeLev = leverage.coerceIn(1, 20)
            val execPrice = if (orderType == OrderType.LIMIT) {
                val lp = limitPrice ?: return@withContext Result.failure(IllegalArgumentException("Limit price required"))
                if (lp <= 0.0) return@withContext Result.failure(IllegalArgumentException("Limit price must be positive"))
                lp
            } else marketPrice

            // Validate SL/TP orientation
            if (stopLoss != null && stopLoss > 0.0) {
                if (side == OrderSide.BUY && stopLoss >= execPrice) {
                    return@withContext Result.failure(IllegalArgumentException("Stop-Loss for Long must be below entry price"))
                }
                if (side == OrderSide.SELL && stopLoss <= execPrice) {
                    return@withContext Result.failure(IllegalArgumentException("Stop-Loss for Short must be above entry price"))
                }
            }
            if (takeProfit != null && takeProfit > 0.0) {
                if (side == OrderSide.BUY && takeProfit <= execPrice) {
                    return@withContext Result.failure(IllegalArgumentException("Take-Profit for Long must be above entry price"))
                }
                if (side == OrderSide.SELL && takeProfit >= execPrice) {
                    return@withContext Result.failure(IllegalArgumentException("Take-Profit for Short must be below entry price"))
                }
            }

            val account = dao.getAccountOnce() ?: TradingAccountEntity().also { dao.upsertAccount(it) }
            val notional = quantity * execPrice
            val requiredMargin = notional / safeLev
            val fee = notional * feeRate

            if (orderType == OrderType.LIMIT) {
                if (requiredMargin + fee > account.cashBalance) {
                    return@withContext Result.failure(IllegalArgumentException("Insufficient available balance (${FormatUtils.formatUsd(account.cashBalance)})"))
                }
                dao.upsertOrder(
                    OrderEntity(
                        symbol = symbol,
                        assetClass = assetClass.name,
                        side = side.name,
                        orderType = OrderType.LIMIT.name,
                        quantity = quantity,
                        limitPrice = execPrice,
                        filledPrice = null,
                        stopLoss = stopLoss,
                        takeProfit = takeProfit,
                        leverage = safeLev,
                        feePaid = 0.0,
                        status = OrderStatus.OPEN.name
                    )
                )
                return@withContext Result.success("Limit ${side.name} order placed for $quantity $symbol @ ${FormatUtils.formatPrice(execPrice)}")
            }

            // Market order immediate execution
            executeFillLocked(
                account = account,
                symbol = symbol,
                assetClass = assetClass.name,
                side = side,
                orderType = OrderType.MARKET,
                quantity = quantity,
                fillPrice = marketPrice,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                leverage = safeLev,
                existingOrderId = null
            )
        }
    }

    suspend fun cancelOrder(order: OrderEntity) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (order.status == OrderStatus.OPEN.name) {
                dao.upsertOrder(order.copy(status = OrderStatus.CANCELLED.name))
            }
        }
    }

    suspend fun closePosition(symbol: String, marketPrice: Double): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val pos = dao.getPosition(symbol)
                ?: return@withContext Result.failure(IllegalStateException("Position not found"))
            val closeSide = if (pos.side == OrderSide.BUY.name) OrderSide.SELL else OrderSide.BUY
            val account = dao.getAccountOnce() ?: TradingAccountEntity()
            executeFillLocked(
                account = account,
                symbol = pos.symbol,
                assetClass = pos.assetClass,
                side = closeSide,
                orderType = OrderType.MARKET,
                quantity = pos.quantity,
                fillPrice = marketPrice,
                stopLoss = null,
                takeProfit = null,
                leverage = pos.leverage,
                existingOrderId = null
            )
        }
    }

    suspend fun evaluateLivePrices(tickers: Map<String, TickerSummary>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val account = dao.getAccountOnce() ?: return@withContext
            // 1. Check open Limit orders
            val openOrders = dao.getOpenOrdersOnce()
            for (order in openOrders) {
                val livePrice = tickers[order.symbol]?.lastPrice ?: continue
                val limit = order.limitPrice ?: continue
                val shouldFill = if (order.side == OrderSide.BUY.name) livePrice <= limit else livePrice >= limit
                if (shouldFill) {
                    val freshAccount = dao.getAccountOnce() ?: account
                    executeFillLocked(
                        account = freshAccount,
                        symbol = order.symbol,
                        assetClass = order.assetClass,
                        side = OrderSide.valueOf(order.side),
                        orderType = OrderType.LIMIT,
                        quantity = order.quantity,
                        fillPrice = limit,
                        stopLoss = order.stopLoss,
                        takeProfit = order.takeProfit,
                        leverage = order.leverage,
                        existingOrderId = order.id
                    )
                }
            }

            // 2. Check SL/TP on open positions
            val positions = dao.getAllPositionsOnce()
            for (pos in positions) {
                val livePrice = tickers[pos.symbol]?.lastPrice ?: continue
                val isLong = pos.side == OrderSide.BUY.name
                val slHit = pos.stopLoss?.let { sl -> if (isLong) livePrice <= sl else livePrice >= sl } ?: false
                val tpHit = pos.takeProfit?.let { tp -> if (isLong) livePrice >= tp else livePrice <= tp } ?: false
                if (slHit || tpHit) {
                    val freshAccount = dao.getAccountOnce() ?: account
                    val closeSide = if (isLong) OrderSide.SELL else OrderSide.BUY
                    val label = if (tpHit) "Take-Profit" else "Stop-Loss"
                    executeFillLocked(
                        account = freshAccount,
                        symbol = pos.symbol,
                        assetClass = pos.assetClass,
                        side = closeSide,
                        orderType = OrderType.MARKET,
                        quantity = pos.quantity,
                        fillPrice = livePrice,
                        stopLoss = null,
                        takeProfit = null,
                        leverage = pos.leverage,
                        existingOrderId = null,
                        reasonTag = label
                    )
                }
            }
        }
    }

    suspend fun resetAccount() = withContext(Dispatchers.IO) {
        mutex.withLock {
            dao.clearPositions()
            dao.clearOrders()
            dao.clearTransactions()
            val fresh = TradingAccountEntity(initialBalance = 10_000.0, cashBalance = 10_000.0, realizedPnl = 0.0, totalFeesPaid = 0.0)
            dao.upsertAccount(fresh)
            dao.insertTransaction(
                TransactionEntity(
                    symbol = "USD",
                    action = "ACCOUNT_RESET",
                    quantity = 10_000.0,
                    executionPrice = 1.0,
                    fee = 0.0,
                    realizedPnl = 0.0,
                    balanceAfter = 10_000.0
                )
            )
        }
    }

    private suspend fun executeFillLocked(
        account: TradingAccountEntity,
        symbol: String,
        assetClass: String,
        side: OrderSide,
        orderType: OrderType,
        quantity: Double,
        fillPrice: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        leverage: Int,
        existingOrderId: Long?,
        reasonTag: String? = null
    ): Result<String> {
        val existingPos = dao.getPosition(symbol)
        val notional = quantity * fillPrice
        val fee = notional * feeRate

        var cash = account.cashBalance
        var realizedPnlDelta = 0.0
        val actionLabel: String

        if (existingPos == null || existingPos.side == side.name) {
            // Opening or scaling into position
            val requiredMargin = notional / leverage
            if (requiredMargin + fee > cash) {
                return Result.failure(IllegalArgumentException("Insufficient margin: need ${FormatUtils.formatUsd(requiredMargin + fee)}, available ${FormatUtils.formatUsd(cash)}"))
            }
            cash -= (requiredMargin + fee)
            if (existingPos == null) {
                dao.upsertPosition(
                    PositionEntity(
                        symbol = symbol,
                        assetClass = assetClass,
                        side = side.name,
                        quantity = quantity,
                        avgEntryPrice = fillPrice,
                        leverage = leverage,
                        marginUsed = requiredMargin,
                        stopLoss = stopLoss,
                        takeProfit = takeProfit
                    )
                )
                actionLabel = if (side == OrderSide.BUY) "OPEN_LONG" else "OPEN_SHORT"
            } else {
                val totalQty = existingPos.quantity + quantity
                val weightedEntry = ((existingPos.avgEntryPrice * existingPos.quantity) + (fillPrice * quantity)) / totalQty
                dao.upsertPosition(
                    existingPos.copy(
                        quantity = totalQty,
                        avgEntryPrice = weightedEntry,
                        marginUsed = existingPos.marginUsed + requiredMargin,
                        stopLoss = stopLoss ?: existingPos.stopLoss,
                        takeProfit = takeProfit ?: existingPos.takeProfit
                    )
                )
                actionLabel = "ADD_${side.name}"
            }
        } else {
            // Reducing or closing opposite position
            val closeQty = minOf(existingPos.quantity, quantity)
            val isLongPos = existingPos.side == OrderSide.BUY.name
            val pnl = if (isLongPos) {
                (fillPrice - existingPos.avgEntryPrice) * closeQty
            } else {
                (existingPos.avgEntryPrice - fillPrice) * closeQty
            }
            val releasedMargin = existingPos.marginUsed * (closeQty / existingPos.quantity)
            realizedPnlDelta = pnl - fee
            cash += releasedMargin + pnl - fee

            val remaining = existingPos.quantity - closeQty
            if (remaining <= 1e-8) {
                dao.deletePosition(symbol)
            } else {
                dao.upsertPosition(
                    existingPos.copy(
                        quantity = remaining,
                        marginUsed = existingPos.marginUsed - releasedMargin
                    )
                )
            }
            // If incoming order was larger than existing position, open remainder on opposite side
            val excess = quantity - closeQty
            if (excess > 1e-8) {
                val excessMargin = (excess * fillPrice) / leverage
                if (cash >= excessMargin) {
                    cash -= excessMargin
                    dao.upsertPosition(
                        PositionEntity(
                            symbol = symbol,
                            assetClass = assetClass,
                            side = side.name,
                            quantity = excess,
                            avgEntryPrice = fillPrice,
                            leverage = leverage,
                            marginUsed = excessMargin,
                            stopLoss = stopLoss,
                            takeProfit = takeProfit
                        )
                    )
                }
            }
            actionLabel = reasonTag ?: "CLOSE_POSITION"
        }

        val now = System.currentTimeMillis()
        dao.upsertAccount(
            account.copy(
                cashBalance = cash.coerceAtLeast(0.0),
                realizedPnl = account.realizedPnl + realizedPnlDelta,
                totalFeesPaid = account.totalFeesPaid + fee,
                updatedAtMillis = now
            )
        )
        dao.upsertOrder(
            OrderEntity(
                id = existingOrderId ?: 0L,
                symbol = symbol,
                assetClass = assetClass,
                side = side.name,
                orderType = orderType.name,
                quantity = quantity,
                limitPrice = if (orderType == OrderType.LIMIT) fillPrice else null,
                filledPrice = fillPrice,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                leverage = leverage,
                feePaid = fee,
                status = OrderStatus.FILLED.name,
                createdAtMillis = now,
                filledAtMillis = now
            )
        )
        dao.insertTransaction(
            TransactionEntity(
                symbol = symbol,
                action = actionLabel,
                quantity = quantity,
                executionPrice = fillPrice,
                fee = fee,
                realizedPnl = realizedPnlDelta,
                balanceAfter = cash.coerceAtLeast(0.0),
                timestampMillis = now
            )
        )
        val msg = "${reasonTag ?: side.label} filled: $quantity $symbol @ ${FormatUtils.formatPrice(fillPrice)}"
        notificationDao.insertNotification(
            NotificationEntity(
                title = "Paper Order Filled",
                body = msg,
                category = "ORDER",
                symbol = symbol,
                createdAtMillis = now
            )
        )
        return Result.success(msg)
    }
}

class AlertEngine(
    private val context: Context,
    private val alertDao: AlertDao,
    private val notificationDao: NotificationDao
) {
    private val channelId = "marketpulse_price_alerts"

    init {
        ensureNotificationChannel()
    }

    suspend fun evaluateAlerts(
        tickers: Map<String, TickerSummary>,
        candlesBySymbol: Map<String, List<Candle>>,
        notificationsEnabled: Boolean
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val activeAlerts = alertDao.getActiveAlertsOnce()
        for (alert in activeAlerts) {
            if (alert.expiresAtMillis != null && now > alert.expiresAtMillis) {
                alertDao.upsertAlert(alert.copy(status = AlertStatus.EXPIRED.name))
                continue
            }
            val ticker = tickers[alert.symbol] ?: continue
            val currentPrice = ticker.lastPrice
            val prevPrice = alert.lastEvaluatedPrice
            val condition = AlertCondition.fromName(alert.condition)

            val triggered = when (condition) {
                AlertCondition.PRICE_ABOVE -> currentPrice >= alert.targetValue
                AlertCondition.PRICE_BELOW -> currentPrice <= alert.targetValue
                AlertCondition.PRICE_CROSSING -> {
                    prevPrice != null && (
                        (prevPrice < alert.targetValue && currentPrice >= alert.targetValue) ||
                        (prevPrice > alert.targetValue && currentPrice <= alert.targetValue)
                    )
                }
                AlertCondition.PCT_INCREASE -> ticker.changePercent24h >= alert.targetValue
                AlertCondition.PCT_DECREASE -> ticker.changePercent24h <= -abs(alert.targetValue)
                AlertCondition.RSI_ABOVE -> {
                    val candles = candlesBySymbol[alert.symbol]
                    val latestRsi = candles?.let { IndicatorEngine.rsi(it.map { c -> c.close }, 14).lastOrNull() }
                    latestRsi != null && latestRsi >= alert.targetValue
                }
                AlertCondition.RSI_BELOW -> {
                    val candles = candlesBySymbol[alert.symbol]
                    val latestRsi = candles?.let { IndicatorEngine.rsi(it.map { c -> c.close }, 14).lastOrNull() }
                    latestRsi != null && latestRsi <= alert.targetValue
                }
            }

            if (triggered) {
                val freq = runCatching { AlertFrequency.valueOf(alert.frequency) }.getOrDefault(AlertFrequency.ONCE)
                val nextStatus = if (freq == AlertFrequency.ONCE) AlertStatus.TRIGGERED.name else AlertStatus.ACTIVE.name
                val message = "${alert.symbol} ${condition.label} ${FormatUtils.formatPrice(alert.targetValue)} (Live: ${FormatUtils.formatPrice(currentPrice)})"

                alertDao.upsertAlert(
                    alert.copy(
                        status = nextStatus,
                        lastEvaluatedPrice = currentPrice,
                        triggeredAtMillis = now
                    )
                )
                alertDao.insertHistory(
                    AlertHistoryEntity(
                        alertId = alert.id,
                        symbol = alert.symbol,
                        condition = alert.condition,
                        targetValue = alert.targetValue,
                        triggeredPrice = currentPrice,
                        message = message,
                        triggeredAtMillis = now
                    )
                )
                if (alert.notifyInApp) {
                    notificationDao.insertNotification(
                        NotificationEntity(
                            title = "Price Alert: ${alert.symbol}",
                            body = message,
                            category = "ALERT",
                            symbol = alert.symbol,
                            createdAtMillis = now
                        )
                    )
                }
                if (alert.notifyPush && notificationsEnabled) {
                    postSystemNotification(alert.id.toInt(), "MarketPulse Alert • ${alert.symbol}", message)
                }
            } else {
                if (prevPrice != currentPrice) {
                    alertDao.upsertAlert(alert.copy(lastEvaluatedPrice = currentPrice))
                }
            }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                channelId,
                "Price & Indicator Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time notifications when MarketPulse price or indicator alerts trigger."
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun postSystemNotification(notificationId: Int, title: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}

class LocalAuthRepository(private val userDao: UserProfileDao) {

    suspend fun register(username: String, email: String, password: String): Result<UserProfileEntity> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val cleanName = username.trim()
        if (cleanName.length < 2) return@withContext Result.failure(IllegalArgumentException("Username must be at least 2 characters"))
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) return@withContext Result.failure(IllegalArgumentException("Enter a valid email address"))
        if (password.length < 6) return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters"))

        if (userDao.findByEmail(cleanEmail) != null) {
            return@withContext Result.failure(IllegalStateException("An account with this email already exists"))
        }

        val salt = generateSalt()
        val hash = hashPassword(password, salt)
        userDao.signOutAll()
        val profile = UserProfileEntity(
            id = UUID.randomUUID().toString(),
            username = cleanName,
            email = cleanEmail,
            passwordHash = hash,
            salt = salt,
            isSignedIn = true
        )
        userDao.upsertUser(profile)
        Result.success(profile)
    }

    suspend fun login(email: String, password: String): Result<UserProfileEntity> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val existing = userDao.findByEmail(cleanEmail)
            ?: return@withContext Result.failure(IllegalArgumentException("No local account found for $cleanEmail"))
        val computedHash = hashPassword(password, existing.salt)
        if (computedHash != existing.passwordHash) {
            return@withContext Result.failure(IllegalArgumentException("Incorrect password"))
        }
        userDao.signOutAll()
        userDao.setSignedIn(existing.id)
        Result.success(existing.copy(isSignedIn = true))
    }

    suspend fun changePassword(userId: String, currentPass: String, newPass: String): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getSignedInUser()
            ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        if (user.id != userId) return@withContext Result.failure(IllegalStateException("Session mismatch"))
        if (hashPassword(currentPass, user.salt) != user.passwordHash) {
            return@withContext Result.failure(IllegalArgumentException("Current password is incorrect"))
        }
        if (newPass.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("New password must be at least 6 characters"))
        }
        val newSalt = generateSalt()
        val newHash = hashPassword(newPass, newSalt)
        userDao.updatePassword(userId, newHash, newSalt)
        Result.success(Unit)
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        userDao.signOutAll()
    }

    suspend fun updateAvatar(userId: String, uri: String?) = withContext(Dispatchers.IO) {
        userDao.updateAvatar(userId, uri)
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashPassword(password: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
