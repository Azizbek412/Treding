package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE isSignedIn = 1 LIMIT 1")
    fun observeSignedInUser(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserProfileEntity?

    @Query("SELECT * FROM user_profiles WHERE isSignedIn = 1 LIMIT 1")
    suspend fun getSignedInUser(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserProfileEntity)

    @Query("UPDATE user_profiles SET isSignedIn = 0")
    suspend fun signOutAll()

    @Query("UPDATE user_profiles SET isSignedIn = 1 WHERE id = :id")
    suspend fun setSignedIn(id: String)

    @Query("UPDATE user_profiles SET avatarUri = :avatarUri WHERE id = :id")
    suspend fun updateAvatar(id: String, avatarUri: String?)

    @Query("UPDATE user_profiles SET passwordHash = :hash, salt = :salt WHERE id = :id")
    suspend fun updatePassword(id: String, hash: String, salt: String)
}

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlists ORDER BY sortOrder ASC, id ASC")
    fun observeWatchlists(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlists ORDER BY sortOrder ASC, id ASC")
    suspend fun getWatchlistsOnce(): List<WatchlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchlist(watchlist: WatchlistEntity): Long

    @Query("UPDATE watchlists SET name = :name WHERE id = :id")
    suspend fun renameWatchlist(id: Long, name: String)

    @Query("DELETE FROM watchlists WHERE id = :id")
    suspend fun deleteWatchlist(id: Long)

    @Query("SELECT * FROM watchlist_items WHERE watchlistId = :watchlistId ORDER BY sortOrder ASC, id ASC")
    fun observeItems(watchlistId: Long): Flow<List<WatchlistItemEntity>>

    @Query("SELECT * FROM watchlist_items WHERE watchlistId = :watchlistId ORDER BY sortOrder ASC, id ASC")
    suspend fun getItemsOnce(watchlistId: Long): List<WatchlistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: WatchlistItemEntity): Long

    @Update
    suspend fun updateItems(items: List<WatchlistItemEntity>)

    @Query("DELETE FROM watchlist_items WHERE id = :id")
    suspend fun deleteItem(id: Long)
}

@Dao
interface ChartWorkspaceDao {
    @Query("SELECT * FROM saved_charts ORDER BY updatedAtMillis DESC")
    fun observeSavedCharts(): Flow<List<SavedChartEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveChart(chart: SavedChartEntity): Long

    @Query("DELETE FROM saved_charts WHERE id = :id")
    suspend fun deleteSavedChart(id: Long)

    @Query("SELECT * FROM workspace_layouts ORDER BY updatedAtMillis DESC")
    fun observeLayouts(): Flow<List<WorkspaceLayoutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLayout(layout: WorkspaceLayoutEntity): Long

    @Query("DELETE FROM workspace_layouts WHERE id = :id")
    suspend fun deleteLayout(id: Long)
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY createdAtMillis DESC")
    fun observeAlerts(): Flow<List<AlertEntity>>

    @Query("SELECT * FROM alerts WHERE status = 'ACTIVE'")
    suspend fun getActiveAlertsOnce(): List<AlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: AlertEntity): Long

    @Query("DELETE FROM alerts WHERE id = :id")
    suspend fun deleteAlert(id: Long)

    @Query("SELECT * FROM alert_history ORDER BY triggeredAtMillis DESC LIMIT 100")
    fun observeAlertHistory(): Flow<List<AlertHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: AlertHistoryEntity)
}

@Dao
interface PaperTradingDao {
    @Query("SELECT * FROM trading_accounts WHERE id = 1")
    fun observeAccount(): Flow<TradingAccountEntity?>

    @Query("SELECT * FROM trading_accounts WHERE id = 1")
    suspend fun getAccountOnce(): TradingAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: TradingAccountEntity)

    @Query("SELECT * FROM paper_positions ORDER BY openedAtMillis DESC")
    fun observePositions(): Flow<List<PositionEntity>>

    @Query("SELECT * FROM paper_positions WHERE symbol = :symbol LIMIT 1")
    suspend fun getPosition(symbol: String): PositionEntity?

    @Query("SELECT * FROM paper_positions")
    suspend fun getAllPositionsOnce(): List<PositionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosition(position: PositionEntity)

    @Query("DELETE FROM paper_positions WHERE symbol = :symbol")
    suspend fun deletePosition(symbol: String)

    @Query("DELETE FROM paper_positions")
    suspend fun clearPositions()

    @Query("SELECT * FROM paper_orders ORDER BY createdAtMillis DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM paper_orders WHERE status = 'OPEN'")
    suspend fun getOpenOrdersOnce(): List<OrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: OrderEntity): Long

    @Query("DELETE FROM paper_orders")
    suspend fun clearOrders()

    @Query("SELECT * FROM paper_transactions ORDER BY timestampMillis DESC LIMIT 200")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity)

    @Query("DELETE FROM paper_transactions")
    suspend fun clearTransactions()
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAtMillis DESC LIMIT 100")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notifications")
    suspend fun clearAll()
}

@Dao
interface ScreenerPresetDao {
    @Query("SELECT * FROM screener_presets ORDER BY id DESC")
    fun observePresets(): Flow<List<ScreenerPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: ScreenerPresetEntity)

    @Query("DELETE FROM screener_presets WHERE id = :id")
    suspend fun deletePreset(id: Long)
}
