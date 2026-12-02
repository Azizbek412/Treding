package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val email: String,
    val passwordHash: String,
    val salt: String,
    val avatarUri: String? = null,
    val isSignedIn: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "watchlists")
data class WatchlistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watchlist_items",
    foreignKeys = [
        ForeignKey(
            entity = WatchlistEntity::class,
            parentColumns = ["id"],
            childColumns = ["watchlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("watchlistId")]
)
data class WatchlistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val watchlistId: Long,
    val symbol: String,
    val displayName: String,
    val assetClass: String,
    val exchange: String,
    val sortOrder: Int = 0
)

@Entity(tableName = "saved_charts")
data class SavedChartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val symbol: String,
    val assetClass: String,
    val timeframeLabel: String,
    val chartType: String,
    val indicatorsJson: String,
    val drawingsJson: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "workspace_layouts")
data class WorkspaceLayoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val layoutMode: String,
    val syncSymbol: Boolean,
    val syncTimeframe: Boolean,
    val panesJson: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val assetClass: String,
    val condition: String,
    val targetValue: Double,
    val frequency: String,
    val status: String, // ACTIVE, TRIGGERED, EXPIRED, PAUSED
    val expiresAtMillis: Long?,
    val notifyInApp: Boolean = true,
    val notifyPush: Boolean = true,
    val note: String = "",
    val lastEvaluatedPrice: Double? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val triggeredAtMillis: Long? = null
)

@Entity(tableName = "alert_history")
data class AlertHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alertId: Long,
    val symbol: String,
    val condition: String,
    val targetValue: Double,
    val triggeredPrice: Double,
    val message: String,
    val triggeredAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "trading_accounts")
data class TradingAccountEntity(
    @PrimaryKey val id: Int = 1,
    val initialBalance: Double = 10_000.0,
    val cashBalance: Double = 10_000.0,
    val realizedPnl: Double = 0.0,
    val totalFeesPaid: Double = 0.0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "paper_orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val assetClass: String,
    val side: String, // BUY, SELL
    val orderType: String, // MARKET, LIMIT
    val quantity: Double,
    val limitPrice: Double?,
    val filledPrice: Double?,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val leverage: Int = 1,
    val feePaid: Double = 0.0,
    val status: String, // OPEN, FILLED, CANCELLED
    val createdAtMillis: Long = System.currentTimeMillis(),
    val filledAtMillis: Long? = null
)

@Entity(tableName = "paper_positions")
data class PositionEntity(
    @PrimaryKey val symbol: String,
    val assetClass: String,
    val side: String, // BUY (Long) or SELL (Short)
    val quantity: Double,
    val avgEntryPrice: Double,
    val leverage: Int = 1,
    val marginUsed: Double,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val openedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "paper_transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val action: String, // OPEN_LONG, OPEN_SHORT, CLOSE, LIMIT_FILL, RESET
    val quantity: Double,
    val executionPrice: Double,
    val fee: Double,
    val realizedPnl: Double,
    val balanceAfter: Double,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val category: String, // ALERT, ORDER, SYSTEM
    val symbol: String? = null,
    val isRead: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "screener_presets")
data class ScreenerPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val assetClass: String,
    val minChangePct: Double?,
    val maxChangePct: Double?,
    val minPrice: Double?,
    val maxPrice: Double?,
    val minVolume: Double?,
    val trendFilter: String
)
