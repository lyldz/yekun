package com.lyldz.yekun.data

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yekun_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GLOW_ENABLED = booleanPreferencesKey("glow_enabled")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val QUICK_START_DISMISSED = booleanPreferencesKey("quick_start_dismissed")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.OLED_DARK.name
            val theme = AppThemeMode.entries.firstOrNull { it.name == themeName }
                ?: AppThemeMode.OLED_DARK
            UserSettings(
                themeMode = theme,
                glowEnabled = prefs[Keys.GLOW_ENABLED] ?: false,
                currency = CurrencyOption.fromSymbol(prefs[Keys.CURRENCY_SYMBOL] ?: "₺"),
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                quickStartDismissed = prefs[Keys.QUICK_START_DISMISSED] ?: false
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
        writeWindowThemeMirror(context, mode)
    }

    suspend fun setGlowEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GLOW_ENABLED] = enabled
        }
    }

    suspend fun setCurrency(currency: CurrencyOption) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.CURRENCY_SYMBOL] = currency.symbol
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setQuickStartDismissed(dismissed: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.QUICK_START_DISMISSED] = dismissed
        }
    }

    companion object {
        private const val UI_PREFS_NAME = "yekun_ui_prefs"
        private const val KEY_THEME_MODE = "theme_mode"

        /**
         * Synchronous mirror of the selected theme so the Activity can pick the
         * correct window background before Compose/DataStore are ready.
         */
        fun resolveWindowThemeMode(context: Context): AppThemeMode {
            val saved = context.getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, null)
                ?.let { name -> AppThemeMode.entries.firstOrNull { it.name == name } }
            val systemDark = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            return when (saved) {
                AppThemeMode.BUCKWHEAT_LIGHT -> AppThemeMode.BUCKWHEAT_LIGHT
                AppThemeMode.SYSTEM_DYNAMIC ->
                    if (systemDark) AppThemeMode.OLED_DARK else AppThemeMode.BUCKWHEAT_LIGHT
                else -> AppThemeMode.OLED_DARK
            }
        }

        private fun writeWindowThemeMirror(context: Context, mode: AppThemeMode) {
            context.getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_MODE, mode.name)
                .apply()
        }
    }
}
