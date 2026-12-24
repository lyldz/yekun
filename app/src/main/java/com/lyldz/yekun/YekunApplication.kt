package com.lyldz.yekun

import android.app.Application
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.data.YekunRepository
import com.lyldz.yekun.data.backup.BackupPreferences
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.db.YekunDatabase

class YekunApplication : Application() {

    val database: YekunDatabase by lazy { YekunDatabase.getInstance(this) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val backupPreferences: BackupPreferences by lazy { BackupPreferences(this) }
    val repository: YekunRepository by lazy { YekunRepository(database, settingsDataStore) }
    val backupRepository: BackupRepository by lazy {
        BackupRepository(database, settingsDataStore, backupPreferences)
    }
}
