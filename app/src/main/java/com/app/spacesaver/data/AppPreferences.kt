package com.app.spacesaver.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.app.spacesaver.ads.InterstitialState
import com.app.spacesaver.reminder.StorageAlert
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Follows the phone's setting until the user picks one. */
enum class ThemeMode { System, Light, Dark }

class AppPreferences(context: Context) {
    private val store = context.applicationContext.dataStore

    suspend fun isOnboardingDone(): Boolean =
        store.data.map { it[ONBOARDING_DONE] ?: false }.first()

    suspend fun setOnboardingDone() {
        store.edit { it[ONBOARDING_DONE] = true }
    }

    val themeMode: Flow<ThemeMode> = store.data.map { prefs ->
        ThemeMode.entries.firstOrNull { it.name == prefs[THEME_MODE] } ?: ThemeMode.System
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[THEME_MODE] = mode.name }
    }

    /** Off by default: no notification is ever sent until the user turns this on. */
    val reminderEnabled: Flow<Boolean> = store.data.map { it[REMINDER_ENABLED] ?: false }

    suspend fun setReminderEnabled(enabled: Boolean) {
        store.edit { it[REMINDER_ENABLED] = enabled }
    }

    /** Storage and cache alerts. Off by default, like the weekly reminder. */
    val alertsEnabled: Flow<Boolean> = store.data.map { it[ALERTS_ENABLED] ?: false }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        store.edit { it[ALERTS_ENABLED] = enabled }
    }

    /** Free space, in GB, under which the storage alert fires. Null until chosen. */
    val alertFreeGb: Flow<Int?> = store.data.map { it[ALERT_FREE_GB] }

    /** A new limit may be announced at once, so the quiet time starts over. */
    suspend fun setAlertFreeGb(gb: Int) {
        store.edit {
            it[ALERT_FREE_GB] = gb
            it.remove(lastAlertKey(StorageAlert.AlmostFull))
        }
    }

    suspend fun lastAlertMs(alert: StorageAlert): Long = store.data.map { it[lastAlertKey(alert)] ?: 0L }.first()

    suspend fun setLastAlertMs(alert: StorageAlert, ms: Long) {
        store.edit { it[lastAlertKey(alert)] = ms }
    }

    private fun lastAlertKey(alert: StorageAlert) = longPreferencesKey("alert_last_${alert.name}")

    /** Counts app launches (one per process). Ads stay off in the first one. */
    suspend fun incrementSessionCount(): Int {
        var count = 0
        store.edit { count = (it[SESSION_COUNT] ?: 0) + 1; it[SESSION_COUNT] = count }
        return count
    }

    suspend fun interstitialState(): InterstitialState = store.data.map {
        InterstitialState(
            lastShownMs = it[AD_LAST_SHOWN] ?: 0L,
            dayKey = it[AD_DAY_KEY] ?: -1L,
            shownToday = it[AD_SHOWN_TODAY] ?: 0,
            sessionCount = it[SESSION_COUNT] ?: 0,
        )
    }.first()

    suspend fun saveInterstitialState(s: InterstitialState) {
        store.edit {
            it[AD_LAST_SHOWN] = s.lastShownMs
            it[AD_DAY_KEY] = s.dayKey
            it[AD_SHOWN_TODAY] = s.shownToday
        }
    }

    /** Time until which the user has earned ad-free time from a rewarded ad. */
    val adFreeUntilMs: Flow<Long> = store.data.map { it[AD_FREE_UNTIL] ?: 0L }

    suspend fun setAdFreeUntil(ms: Long) {
        store.edit { it[AD_FREE_UNTIL] = ms }
    }

    private companion object {
        val SESSION_COUNT = intPreferencesKey("session_count")
        val AD_LAST_SHOWN = longPreferencesKey("ad_last_shown")
        val AD_DAY_KEY = longPreferencesKey("ad_day_key")
        val AD_SHOWN_TODAY = intPreferencesKey("ad_shown_today")
        val AD_FREE_UNTIL = longPreferencesKey("ad_free_until")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val ALERT_FREE_GB = intPreferencesKey("alert_free_gb")
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
    }
}
