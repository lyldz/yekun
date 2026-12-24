package com.lyldz.yekun.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val CURRENT_BACKUP_SCHEMA_VERSION = 1
const val DRIVE_BACKUP_FILE_NAME = "yekun_backup_v1.json"

@Serializable
data class BackupTagDto(
    val name: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class BackupTransactionDto(
    val uuid: String,
    val type: String,
    val amountKurus: Long,
    val tagName: String,
    val note: String = "",
    val timestampMillis: Long,
    val monthKey: String
)

@Serializable
data class YekunBackupPayload(
    val schemaVersion: Int = CURRENT_BACKUP_SCHEMA_VERSION,
    val appVersion: String,
    val exportedAtEpochMillis: Long,
    val currencyCode: String = "TRY",
    val themeMode: String = "OLED_DARK",
    val glowEnabled: Boolean = true,
    val tags: List<BackupTagDto> = emptyList(),
    val transactions: List<BackupTransactionDto> = emptyList()
)

enum class BackupRestoreMode {
    REPLACE_ALL,
    MERGE_MISSING
}

data class BackupPreview(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtEpochMillis: Long,
    val currencyCode: String,
    val transactionCount: Int,
    val tagCount: Int,
    val monthCount: Int
)

data class RestoreResult(
    val mode: BackupRestoreMode,
    val insertedTransactions: Int,
    val skippedTransactions: Int,
    val insertedTags: Int
)

data class DriveBackupMetadata(
    val fileId: String,
    val name: String,
    val modifiedTimeIso: String?,
    val sizeBytes: Long
)

val YekunBackupJson: Json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
}
