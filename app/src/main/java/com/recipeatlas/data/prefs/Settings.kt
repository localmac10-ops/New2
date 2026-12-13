package com.recipeatlas.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.recipeatlas.domain.Currency
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val diets: Set<Diet> = emptySet(),
    val unitSystem: UnitSystem = UnitSystem.ORIGINAL,
    val currency: Currency = defaultCurrency(),
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val autoUpdate: Boolean = true,
    val wifiOnly: Boolean = true,
    val ttsRate: Float = 1.0f,
    val keepScreenOn: Boolean = true,
    val assumeStaples: Boolean = true,
    val onboarded: Boolean = false,
    val lastUpdateCheck: Long = 0,
    val lastSeenPackVersion: Int = 0,
) {
    companion object {
        fun defaultCurrency(): Currency = if (Locale.getDefault().country == "IN") Currency.INR else Currency.USD
    }
}

private val Context.store: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val diets = intPreferencesKey("diets")
        val units = stringPreferencesKey("units")
        val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme")
        val autoUpdate = booleanPreferencesKey("auto_update")
        val wifiOnly = booleanPreferencesKey("wifi_only")
        val ttsRate = floatPreferencesKey("tts_rate")
        val keepOn = booleanPreferencesKey("keep_screen_on")
        val staples = booleanPreferencesKey("assume_staples")
        val onboarded = booleanPreferencesKey("onboarded")
        val lastCheck = stringPreferencesKey("last_update_check")
        val lastSeen = intPreferencesKey("last_seen_pack_version")
    }

    val settings: Flow<AppSettings> = context.store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            diets = Diet.fromMask(p[K.diets] ?: 0),
            unitSystem = p[K.units]?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() } ?: d.unitSystem,
            currency = p[K.currency]?.let { runCatching { Currency.valueOf(it) }.getOrNull() } ?: d.currency,
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            autoUpdate = p[K.autoUpdate] ?: d.autoUpdate,
            wifiOnly = p[K.wifiOnly] ?: d.wifiOnly,
            ttsRate = (p[K.ttsRate] ?: d.ttsRate).coerceIn(0.5f, 2f),
            keepScreenOn = p[K.keepOn] ?: d.keepScreenOn,
            assumeStaples = p[K.staples] ?: d.assumeStaples,
            onboarded = p[K.onboarded] ?: false,
            lastUpdateCheck = p[K.lastCheck]?.toLongOrNull() ?: 0,
            lastSeenPackVersion = p[K.lastSeen] ?: 0,
        )
    }

    suspend fun setDiets(d: Set<Diet>) = context.store.edit { it[K.diets] = Diet.toMask(d) }
    suspend fun setUnits(u: UnitSystem) = context.store.edit { it[K.units] = u.name }
    suspend fun setCurrency(c: Currency) = context.store.edit { it[K.currency] = c.name }
    suspend fun setTheme(t: ThemeMode) = context.store.edit { it[K.theme] = t.name }
    suspend fun setAutoUpdate(v: Boolean) = context.store.edit { it[K.autoUpdate] = v }
    suspend fun setWifiOnly(v: Boolean) = context.store.edit { it[K.wifiOnly] = v }
    suspend fun setTtsRate(v: Float) = context.store.edit { it[K.ttsRate] = v.coerceIn(0.5f, 2f) }
    suspend fun setKeepScreenOn(v: Boolean) = context.store.edit { it[K.keepOn] = v }
    suspend fun setAssumeStaples(v: Boolean) = context.store.edit { it[K.staples] = v }
    suspend fun setOnboarded(v: Boolean) = context.store.edit { it[K.onboarded] = v }
    suspend fun setLastUpdateCheck(t: Long) = context.store.edit { it[K.lastCheck] = t.toString() }
    suspend fun setLastSeenPackVersion(v: Int) = context.store.edit { it[K.lastSeen] = v }
}
