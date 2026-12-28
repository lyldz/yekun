package com.lyldz.yekun.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val CURRENT_BACKUP_SCHEMA_VERSION = 1
const val DRIVE_BACKUP_FILE_NAME = "yekun_backup_v1.json"
const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
const val MAX_BACKUP_TRANSACTIONS = 100_000
const val MAX_BACKUP_TAGS = 10_000
const val MAX_BACKUP_TAG_NAME_LENGTH = 24
const val MAX_BACKUP_NOTE_LENGTH = 2_000
const val MAX_BACKUP_UUID_LENGTH = 64
const val MAX_BACKUP_APP_VERSION_LENGTH = 64
const val MAX_BACKUP_AMOUNT_KURUS = 999_999_999_999L
const val MAX_BACKUP_FUTURE_SKEW_MILLIS = 24L * 60L * 60L * 1000L

@Serializable
data class BackupTagDto(
    val name: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val kind: String = "EXPENSE"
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
    val insertedTags: Int,
    val settingsApplied: Boolean = true,
    val warning: String? = null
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
