package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserProfileEntity::class,
        WatchlistEntity::class,
        WatchlistItemEntity::class,
        SavedChartEntity::class,
        WorkspaceLayoutEntity::class,
        AlertEntity::class,
        AlertHistoryEntity::class,
        TradingAccountEntity::class,
        OrderEntity::class,
        PositionEntity::class,
        TransactionEntity::class,
        NotificationEntity::class,
        ScreenerPresetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MarketPulseDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun watchlistDao(): WatchlistDao
    abstract fun chartWorkspaceDao(): ChartWorkspaceDao
    abstract fun alertDao(): AlertDao
    abstract fun paperTradingDao(): PaperTradingDao
    abstract fun notificationDao(): NotificationDao
    abstract fun screenerPresetDao(): ScreenerPresetDao

    companion object {
        @Volatile
        private var INSTANCE: MarketPulseDatabase? = null

        fun getInstance(context: Context): MarketPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): MarketPulseDatabase {
            return Room.databaseBuilder(
                appContext,
                MarketPulseDatabase::class.java,
                "marketpulse_terminal.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(getInstance(appContext))
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialData(db: MarketPulseDatabase) {
            val paperDao = db.paperTradingDao()
            if (paperDao.getAccountOnce() == null) {
                paperDao.upsertAccount(TradingAccountEntity())
            }
            val watchlistDao = db.watchlistDao()
            if (watchlistDao.getWatchlistsOnce().isEmpty()) {
                val cryptoId = watchlistDao.insertWatchlist(WatchlistEntity(name = "Crypto Majors", sortOrder = 0))
                val defaults = listOf(
                    WatchlistItemEntity(watchlistId = cryptoId, symbol = "BTCUSDT", displayName = "Bitcoin / Tether", assetClass = "CRYPTO", exchange = "BINANCE", sortOrder = 0),
                    WatchlistItemEntity(watchlistId = cryptoId, symbol = "ETHUSDT", displayName = "Ethereum / Tether", assetClass = "CRYPTO", exchange = "BINANCE", sortOrder = 1),
                    WatchlistItemEntity(watchlistId = cryptoId, symbol = "SOLUSDT", displayName = "Solana / Tether", assetClass = "CRYPTO", exchange = "BINANCE", sortOrder = 2),
                    WatchlistItemEntity(watchlistId = cryptoId, symbol = "BNBUSDT", displayName = "BNB / Tether", assetClass = "CRYPTO", exchange = "BINANCE", sortOrder = 3),
                    WatchlistItemEntity(watchlistId = cryptoId, symbol = "XRPUSDT", displayName = "XRP / Tether", assetClass = "CRYPTO", exchange = "BINANCE", sortOrder = 4),
                    WatchlistItemEntity(watchlistId = cryptoId, symbol = "AVAXUSDT", displayName = "Avalanche / Tether", assetClass = "CRYPTO", exchange = "BINANCE", sortOrder = 5)
                )
                defaults.forEach { watchlistDao.insertItem(it) }

                val equitiesId = watchlistDao.insertWatchlist(WatchlistEntity(name = "Equities & FX", sortOrder = 1))
                listOf(
                    WatchlistItemEntity(watchlistId = equitiesId, symbol = "AAPL", displayName = "Apple Inc.", assetClass = "STOCK", exchange = "NASDAQ", sortOrder = 0),
                    WatchlistItemEntity(watchlistId = equitiesId, symbol = "NVDA", displayName = "NVIDIA Corp.", assetClass = "STOCK", exchange = "NASDAQ", sortOrder = 1),
                    WatchlistItemEntity(watchlistId = equitiesId, symbol = "MSFT", displayName = "Microsoft Corp.", assetClass = "STOCK", exchange = "NASDAQ", sortOrder = 2),
                    WatchlistItemEntity(watchlistId = equitiesId, symbol = "EUR/USD", displayName = "Euro / US Dollar", assetClass = "FOREX", exchange = "FX", sortOrder = 3),
                    WatchlistItemEntity(watchlistId = equitiesId, symbol = "SPX", displayName = "S&P 500 Index", assetClass = "INDEX", exchange = "INDEX", sortOrder = 4)
                ).forEach { watchlistDao.insertItem(it) }
            }
        }
    }
}
