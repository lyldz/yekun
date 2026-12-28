package com.lyldz.yekun.data.currency

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.ratesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yekun_rates_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class ExchangeRatePreferencesState(
    val ratesJson: String? = null,
    val fetchedAtMillis: Long = 0L
)

class ExchangeRatePreferences(private val context: Context) {

    private object Keys {
        val RATES_JSON = stringPreferencesKey("rates_json")
        val FETCHED_AT = longPreferencesKey("fetched_at_millis")
    }

    val state: Flow<ExchangeRatePreferencesState> = context.ratesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            ExchangeRatePreferencesState(
                ratesJson = prefs[Keys.RATES_JSON],
                fetchedAtMillis = prefs[Keys.FETCHED_AT] ?: 0L
            )
        }

    /** Kurlar ve zaman damgası tek işlemde yazılır. */
    suspend fun save(ratesJson: String, fetchedAtMillis: Long) {
        context.ratesDataStore.edit { prefs ->
            prefs[Keys.RATES_JSON] = ratesJson
            prefs[Keys.FETCHED_AT] = fetchedAtMillis
        }
    }

    suspend fun clear() {
        context.ratesDataStore.edit { it.clear() }
    }
}
