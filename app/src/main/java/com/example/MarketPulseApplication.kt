package com.example

import android.app.Application
import com.example.data.local.MarketPulseDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.repository.AlertEngine
import com.example.data.repository.LocalAuthRepository
import com.example.data.repository.MarketDataRepository
import com.example.data.repository.PaperTradingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MarketPulseApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { MarketPulseDatabase.getInstance(this) }
    val preferencesStore by lazy { UserPreferencesStore(this) }
    val marketDataRepository by lazy { MarketDataRepository(applicationScope) }
    val paperTradingRepository by lazy {
        PaperTradingRepository(database.paperTradingDao(), database.notificationDao())
    }
    val alertEngine by lazy {
        AlertEngine(this, database.alertDao(), database.notificationDao())
    }
    val localAuthRepository by lazy {
        LocalAuthRepository(database.userProfileDao())
    }
}
