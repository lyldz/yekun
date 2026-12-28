package com.lyldz.yekun

import android.app.Application
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.data.YekunRepository
import com.lyldz.yekun.data.backup.BackupPreferences
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.currency.ExchangeRatePreferences
import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.data.update.UpdatePreferences
import com.lyldz.yekun.data.update.UpdateRepository
import java.io.File

class YekunApplication : Application() {

    val database: YekunDatabase by lazy { YekunDatabase.getInstance(this) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val backupPreferences: BackupPreferences by lazy { BackupPreferences(this) }
    val repository: YekunRepository by lazy { YekunRepository(database, settingsDataStore) }
    val backupRepository: BackupRepository by lazy {
        BackupRepository(database, settingsDataStore, backupPreferences)
    }
    val updatePreferences: UpdatePreferences by lazy { UpdatePreferences(this) }
    val updateRepository: UpdateRepository by lazy {
        UpdateRepository(this, updatePreferences)
    }
    val exchangeRatePreferences: ExchangeRatePreferences by lazy { ExchangeRatePreferences(this) }
    val exchangeRateRepository: ExchangeRateRepository by lazy {
        ExchangeRateRepository(this, exchangeRatePreferences)
    }

    /**
     * K-26: Removes transient local artifacts — shared export copies under
     * `cacheDir/exports` and downloaded update APKs under `filesDir/updates`.
     * Persistent data (Room DB, DataStore settings, Drive connection state) is
     * untouched. Only fixed subdirectories of this app's private dirs are removed.
     */
    fun clearLocalArtifacts() {
        val exportsDir = File(cacheDir, "exports")
        val updatesDir = File(filesDir, "updates")
        runCatching { if (exportsDir.exists()) exportsDir.deleteRecursively() }
        runCatching { if (updatesDir.exists()) updatesDir.deleteRecursively() }
    }
}
