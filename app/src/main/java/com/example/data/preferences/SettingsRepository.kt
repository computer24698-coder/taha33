package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppThemeMode { DARK, LIGHT, SYSTEM }
enum class AppLanguage { FA, EN }

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val language: AppLanguage = AppLanguage.FA,
    val requestTimeoutSec: Int = 60,
    val dailyRequestLimit: Int = 250,
    val perMinuteLimit: Int = 20
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val TIMEOUT_SEC = intPreferencesKey("request_timeout_sec")
        val DAILY_LIMIT = intPreferencesKey("daily_request_limit")
        val PER_MINUTE_LIMIT = intPreferencesKey("per_minute_limit")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.DARK,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.FA,
            requestTimeoutSec = (prefs[Keys.TIMEOUT_SEC] ?: 60).coerceIn(10, 180),
            dailyRequestLimit = (prefs[Keys.DAILY_LIMIT] ?: 250).coerceIn(10, 10000),
            perMinuteLimit = (prefs[Keys.PER_MINUTE_LIMIT] ?: 20).coerceIn(2, 120)
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setTimeoutSec(seconds: Int) {
        context.dataStore.edit { it[Keys.TIMEOUT_SEC] = seconds.coerceIn(10, 180) }
    }

    suspend fun setDailyLimit(limit: Int) {
        context.dataStore.edit { it[Keys.DAILY_LIMIT] = limit.coerceIn(10, 10000) }
    }

    suspend fun setPerMinuteLimit(limit: Int) {
        context.dataStore.edit { it[Keys.PER_MINUTE_LIMIT] = limit.coerceIn(2, 120) }
    }
}
