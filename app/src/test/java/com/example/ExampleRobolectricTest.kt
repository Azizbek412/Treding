package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MarketPulseDatabase
import com.example.data.local.WatchlistEntity
import com.example.data.local.WatchlistItemEntity
import com.example.data.repository.LocalAuthRepository
import com.example.data.repository.PaperTradingRepository
import com.example.model.AssetClass
import com.example.model.OrderSide
import com.example.model.OrderType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var db: MarketPulseDatabase
    private lateinit var paperRepo: PaperTradingRepository
    private lateinit var authRepo: LocalAuthRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MarketPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        paperRepo = PaperTradingRepository(db.paperTradingDao(), db.notificationDao())
        authRepo = LocalAuthRepository(db.userProfileDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MarketPulse", appName)
    }

    @Test
    fun `paper trading market buy and close calculates balance and realized pnl`() = runTest {
        MarketPulseDatabase.seedInitialData(db)
        val initial = db.paperTradingDao().getAccountOnce()
        assertNotNull(initial)
        assertEquals(10_000.0, initial!!.cashBalance, 0.01)

        val buyRes = paperRepo.placeOrder(
            symbol = "BTCUSDT",
            assetClass = AssetClass.CRYPTO,
            side = OrderSide.BUY,
            orderType = OrderType.MARKET,
            quantity = 0.05,
            marketPrice = 50_000.0,
            leverage = 1
        )
        assertTrue(buyRes.isSuccess)

        val pos = db.paperTradingDao().getPosition("BTCUSDT")
        assertNotNull(pos)
        assertEquals(0.05, pos!!.quantity, 0.0001)
        assertEquals(50_000.0, pos.avgEntryPrice, 0.01)

        // Price moves to 52,000 (+100 gross profit minus fees)
        val closeRes = paperRepo.closePosition("BTCUSDT", 52_000.0)
        assertTrue(closeRes.isSuccess)
        val afterClose = db.paperTradingDao().getAccountOnce()!!
        assertTrue(afterClose.realizedPnl > 90.0)
        assertTrue(afterClose.cashBalance > 10_090.0)
    }

    @Test
    fun `paper trading rejects invalid stop loss on long`() = runTest {
        MarketPulseDatabase.seedInitialData(db)
        val res = paperRepo.placeOrder(
            symbol = "ETHUSDT",
            assetClass = AssetClass.CRYPTO,
            side = OrderSide.BUY,
            orderType = OrderType.MARKET,
            quantity = 1.0,
            marketPrice = 3_000.0,
            stopLoss = 3_100.0
        )
        assertTrue(res.isFailure)
    }

    @Test
    fun `watchlist crud and local auth registration login`() = runTest {
        val wlId = db.watchlistDao().insertWatchlist(WatchlistEntity(name = "Momentum"))
        db.watchlistDao().insertItem(
            WatchlistItemEntity(
                watchlistId = wlId,
                symbol = "SOLUSDT",
                displayName = "Solana / Tether",
                assetClass = "CRYPTO",
                exchange = "BINANCE"
            )
        )
        val items = db.watchlistDao().observeItems(wlId).first()
        assertEquals(1, items.size)
        assertEquals("SOLUSDT", items[0].symbol)

        val reg = authRepo.register("TraderOne", "trader@example.com", "secret123")
        assertTrue(reg.isSuccess)
        authRepo.signOut()
        val badLogin = authRepo.login("trader@example.com", "wrongpass")
        assertTrue(badLogin.isFailure)
        val goodLogin = authRepo.login("trader@example.com", "secret123")
        assertTrue(goodLogin.isSuccess)
    }
}
