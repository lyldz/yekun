package com.lyldz.yekun.data.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.backupDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yekun_backup_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class DriveBackupState(
    val driveConnected: Boolean = false,
    val driveFileId: String? = null,
    val driveLastBackupEpochMillis: Long = 0L,
    val driveLastBackupSizeBytes: Long = 0L
)

class BackupPreferences(private val context: Context) {

    private object Keys {
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val DRIVE_FILE_ID = stringPreferencesKey("drive_file_id")
        val DRIVE_LAST_BACKUP_EPOCH_MILLIS = longPreferencesKey("drive_last_backup_epoch_millis")
        val DRIVE_LAST_BACKUP_SIZE_BYTES = longPreferencesKey("drive_last_backup_size_bytes")
    }

    val driveBackupState: Flow<DriveBackupState> = context.backupDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            DriveBackupState(
                driveConnected = prefs[Keys.DRIVE_CONNECTED] ?: false,
                driveFileId = prefs[Keys.DRIVE_FILE_ID],
                driveLastBackupEpochMillis = prefs[Keys.DRIVE_LAST_BACKUP_EPOCH_MILLIS] ?: 0L,
                driveLastBackupSizeBytes = prefs[Keys.DRIVE_LAST_BACKUP_SIZE_BYTES] ?: 0L
            )
        }

    suspend fun setConnected(connected: Boolean) {
        context.backupDataStore.edit { prefs ->
            prefs[Keys.DRIVE_CONNECTED] = connected
        }
    }

    suspend fun updateLastBackup(
        fileId: String,
        epochMillis: Long,
        sizeBytes: Long
    ) {
        context.backupDataStore.edit { prefs ->
            prefs[Keys.DRIVE_CONNECTED] = true
            prefs[Keys.DRIVE_FILE_ID] = fileId
            prefs[Keys.DRIVE_LAST_BACKUP_EPOCH_MILLIS] = epochMillis
            prefs[Keys.DRIVE_LAST_BACKUP_SIZE_BYTES] = sizeBytes
        }
    }

    suspend fun clearDriveState() {
        context.backupDataStore.edit { prefs ->
            prefs.remove(Keys.DRIVE_CONNECTED)
            prefs.remove(Keys.DRIVE_FILE_ID)
            prefs.remove(Keys.DRIVE_LAST_BACKUP_EPOCH_MILLIS)
            prefs.remove(Keys.DRIVE_LAST_BACKUP_SIZE_BYTES)
        }
    }
}
