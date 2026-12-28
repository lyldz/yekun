package com.lyldz.yekun.data.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yekun_update_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class UpdatePreferencesState(
    val autoCheckEnabled: Boolean = true,
    val lastCheckedAtMillis: Long = 0L,
    val lastSeenVersionCode: Int = 0,
    val dismissedVersionCode: Int = 0
)

class UpdatePreferences(private val context: Context) {

    private object Keys {
        val AUTO_CHECK_ENABLED = booleanPreferencesKey("auto_check_enabled")
        val LAST_CHECKED_AT = longPreferencesKey("last_checked_at_millis")
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
        val DISMISSED_VERSION_CODE = intPreferencesKey("dismissed_version_code")
    }

    val state: Flow<UpdatePreferencesState> = context.updateDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UpdatePreferencesState(
                autoCheckEnabled = prefs[Keys.AUTO_CHECK_ENABLED] ?: true,
                lastCheckedAtMillis = prefs[Keys.LAST_CHECKED_AT] ?: 0L,
                lastSeenVersionCode = prefs[Keys.LAST_SEEN_VERSION_CODE] ?: 0,
                dismissedVersionCode = prefs[Keys.DISMISSED_VERSION_CODE] ?: 0
            )
        }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.AUTO_CHECK_ENABLED] = enabled
        }
    }

    suspend fun setLastCheckedAt(epochMillis: Long) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.LAST_CHECKED_AT] = epochMillis
        }
    }

    suspend fun setLastSeenVersionCode(versionCode: Int) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.LAST_SEEN_VERSION_CODE] = versionCode
        }
    }

    suspend fun setDismissedVersionCode(versionCode: Int) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_VERSION_CODE] = versionCode
        }
    }

    suspend fun clearDismissedVersion() {
        context.updateDataStore.edit { prefs ->
            prefs.remove(Keys.DISMISSED_VERSION_CODE)
        }
    }
}
