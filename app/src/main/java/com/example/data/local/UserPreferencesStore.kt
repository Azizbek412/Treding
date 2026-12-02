package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "marketpulse_prefs")

data class UserPreferences(
    val darkTheme: Boolean = true,
    val activeSymbol: String = "BTCUSDT",
    val activeAssetClass: String = "CRYPTO",
    val activeTimeframe: String = "1h",
    val notificationsEnabled: Boolean = true,
    val defaultLeverage: Int = 1,
    val showVolumeOverlay: Boolean = true
)

class UserPreferencesStore(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACTIVE_SYMBOL = stringPreferencesKey("active_symbol")
        val ACTIVE_ASSET_CLASS = stringPreferencesKey("active_asset_class")
        val ACTIVE_TIMEFRAME = stringPreferencesKey("active_timeframe")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_LEVERAGE = intPreferencesKey("default_leverage")
        val SHOW_VOLUME = booleanPreferencesKey("show_volume")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            activeSymbol = prefs[Keys.ACTIVE_SYMBOL] ?: "BTCUSDT",
            activeAssetClass = prefs[Keys.ACTIVE_ASSET_CLASS] ?: "CRYPTO",
            activeTimeframe = prefs[Keys.ACTIVE_TIMEFRAME] ?: "1h",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            defaultLeverage = prefs[Keys.DEFAULT_LEVERAGE] ?: 1,
            showVolumeOverlay = prefs[Keys.SHOW_VOLUME] ?: true
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setActiveChartTarget(symbol: String, assetClass: String, timeframe: String) {
        context.dataStore.edit {
            it[Keys.ACTIVE_SYMBOL] = symbol
            it[Keys.ACTIVE_ASSET_CLASS] = assetClass
            it[Keys.ACTIVE_TIMEFRAME] = timeframe
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDefaultLeverage(leverage: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_LEVERAGE] = leverage.coerceIn(1, 20) }
    }
}
