package com.lyldz.yekun.data.backup

import androidx.room.withTransaction
import com.lyldz.yekun.BuildConfig
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.data.db.TagEntity
import com.lyldz.yekun.data.db.TransactionEntity
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.normalizeTurkishTagName
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.util.Locale

class BackupRepository(
    private val database: YekunDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val backupPreferences: BackupPreferences,
    private val driveClient: GoogleDriveBackupClient = GoogleDriveBackupClient()
) {
    private val dao = database.yekunDao()

    val driveBackupState: Flow<DriveBackupState> = backupPreferences.driveBackupState

    suspend fun buildBackupPayload(
        appVersion: String = BuildConfig.VERSION_NAME
    ): YekunBackupPayload {
        val settings = settingsDataStore.settings.first()
        val tags = dao.getAllTagsOnce()
        val transactions = dao.getAllTransactionsOnce()

        return YekunBackupPayload(
            appVersion = appVersion,
            exportedAtEpochMillis = System.currentTimeMillis(),
            currencyCode = settings.currency.name,
            themeMode = settings.themeMode.name,
            glowEnabled = settings.glowEnabled,
            tags = tags.map { tag ->
                BackupTagDto(
                    name = tag.name,
                    colorHex = tag.colorHex,
                    isDefault = tag.isDefault,
                    sortOrder = tag.sortOrder
                )
            },
            transactions = transactions.map { tx ->
                BackupTransactionDto(
                    uuid = tx.uuid,
                    type = tx.type,
                    amountKurus = tx.amountKurus,
                    tagName = tx.tagName,
                    note = tx.note,
                    timestampMillis = tx.timestampMillis,
                    monthKey = tx.monthKey
                )
            }
        )
    }

    suspend fun exportBackupJson(appVersion: String = BuildConfig.VERSION_NAME): String =
        BackupValidator.encode(buildBackupPayload(appVersion))

    fun parseAndPreview(rawJson: String): Result<Pair<YekunBackupPayload, BackupPreview>> =
        BackupValidator.decodeAndValidate(rawJson).map { payload ->
            payload to BackupValidator.buildPreview(payload)
        }

    suspend fun restore(
        payload: YekunBackupPayload,
        mode: BackupRestoreMode,
        applySettings: Boolean = false
    ): Result<RestoreResult> {
        val result = restoreAtomic(payload, mode)
        result.onSuccess {
            if (applySettings) {
                applySettingsFromPayload(payload)
            }
        }
        return result
    }

    internal suspend fun restoreAtomic(
        payload: YekunBackupPayload,
        mode: BackupRestoreMode,
        onBeforeCommit: (suspend () -> Unit)? = null
    ): Result<RestoreResult> = runCatching {
        database.withTransaction {
            val result = when (mode) {
                BackupRestoreMode.REPLACE_ALL -> restoreReplaceAll(payload)
                BackupRestoreMode.MERGE_MISSING -> restoreMergeMissing(payload)
            }
            onBeforeCommit?.invoke()
            result
        }
    }

    private suspend fun restoreReplaceAll(payload: YekunBackupPayload): RestoreResult {
        dao.clearAllTransactions()
        dao.clearAllTags()

        val sourceTags = payload.tags.ifEmpty {
            DefaultTags.list.map { tag ->
                BackupTagDto(
                    name = tag.name,
                    colorHex = tag.colorHex,
                    isDefault = tag.isDefault,
                    sortOrder = tag.sortOrder
                )
            }
        }

        val nameToTagId = mutableMapOf<String, Long>()
        var insertedTags = 0
        sourceTags.forEachIndexed { index, tag ->
            val normalizedName = tag.name.trim()
            if (normalizedName.isEmpty()) return@forEachIndexed
            val insertedId = dao.insertTag(
                TagEntity(
                    name = normalizedName,
                    colorHex = tag.colorHex,
                    isDefault = tag.isDefault,
                    sortOrder = index
                )
            )
            val resolvedId = if (insertedId > 0L) {
                insertedTags++
                insertedId
            } else {
                findTagIdByTurkishName(normalizedName) ?: 0L
            }
            if (resolvedId > 0L) {
                nameToTagId[normalizeTurkishTagName(normalizedName)] = resolvedId
            }
        }

        val entities = payload.transactions.map { dto ->
            val rawTagName = dto.tagName.trim()
            TransactionEntity(
                id = 0L,
                uuid = dto.uuid.trim(),
                type = dto.type.uppercase(Locale.ROOT),
                amountKurus = dto.amountKurus,
                tagId = nameToTagId[normalizeTurkishTagName(rawTagName)],
                tagName = rawTagName.ifBlank { "Diğer" },
                note = dto.note,
                timestampMillis = dto.timestampMillis,
                monthKey = dto.monthKey
            )
        }
        if (entities.isNotEmpty()) {
            dao.insertTransactions(entities)
        }

        return RestoreResult(
            mode = BackupRestoreMode.REPLACE_ALL,
            insertedTransactions = entities.size,
            skippedTransactions = 0,
            insertedTags = insertedTags
        )
    }

    private suspend fun restoreMergeMissing(payload: YekunBackupPayload): RestoreResult {
        val existingTags = dao.getAllTagsOnce()
        val nameToTagId = mutableMapOf<String, Long>()
        existingTags.forEach { tag ->
            nameToTagId[normalizeTurkishTagName(tag.name)] = tag.id
        }

        val existingTransactions = dao.getAllTransactionsOnce()
        val existingUuids = existingTransactions.map { it.uuid }.toMutableSet()
        val existingFingerprints = existingTransactions.map { tx ->
            TransactionFingerprint(
                timestampMillis = tx.timestampMillis,
                amountKurus = tx.amountKurus,
                tagName = normalizeTurkishTagName(tx.tagName),
                type = tx.type.uppercase(Locale.ROOT)
            )
        }.toMutableSet()

        var insertedTags = 0
        val nextSortOrder = dao.nextTagSortOrder()
        payload.tags.forEach { tag ->
            val normalizedName = tag.name.trim()
            if (normalizedName.isEmpty()) return@forEach
            val key = normalizeTurkishTagName(normalizedName)
            if (key in nameToTagId) return@forEach

            val insertedId = dao.insertTag(
                TagEntity(
                    name = normalizedName,
                    colorHex = tag.colorHex,
                    isDefault = tag.isDefault,
                    sortOrder = nextSortOrder + insertedTags
                )
            )
            val resolvedId = if (insertedId > 0L) {
                insertedTags++
                insertedId
            } else {
                findTagIdByTurkishName(normalizedName) ?: 0L
            }
            if (resolvedId > 0L) {
                nameToTagId[key] = resolvedId
            }
        }

        var insertedTransactions = 0
        var skippedTransactions = 0
        val entities = mutableListOf<TransactionEntity>()

        payload.transactions.forEach { dto ->
            val rawTagName = dto.tagName.trim()
            val uuid = dto.uuid.trim()
            val fingerprint = TransactionFingerprint(
                timestampMillis = dto.timestampMillis,
                amountKurus = dto.amountKurus,
                tagName = normalizeTurkishTagName(rawTagName),
                type = dto.type.uppercase(Locale.ROOT)
            )
            if (uuid in existingUuids || fingerprint in existingFingerprints) {
                skippedTransactions++
                return@forEach
            }

            val key = normalizeTurkishTagName(rawTagName)
            val tagId = nameToTagId[key]
            entities.add(
                TransactionEntity(
                    id = 0L,
                    uuid = uuid,
                    type = dto.type.uppercase(Locale.ROOT),
                    amountKurus = dto.amountKurus,
                    tagId = tagId,
                    tagName = rawTagName.ifBlank { "Diğer" },
                    note = dto.note,
                    timestampMillis = dto.timestampMillis,
                    monthKey = dto.monthKey
                )
            )
            existingUuids.add(uuid)
            existingFingerprints.add(fingerprint)
            insertedTransactions++
        }

        if (entities.isNotEmpty()) {
            dao.insertTransactions(entities)
        }

        return RestoreResult(
            mode = BackupRestoreMode.MERGE_MISSING,
            insertedTransactions = insertedTransactions,
            skippedTransactions = skippedTransactions,
            insertedTags = insertedTags
        )
    }

    private suspend fun applySettingsFromPayload(payload: YekunBackupPayload) {
        val normalizedCurrency = payload.currencyCode.uppercase(Locale.ROOT)
        val currency = CurrencyOption.entries.firstOrNull { it.name == normalizedCurrency }
            ?: CurrencyOption.TRY
        settingsDataStore.setCurrency(currency)
        val normalizedTheme = payload.themeMode.uppercase(Locale.ROOT)
        AppThemeMode.entries.firstOrNull { it.name == normalizedTheme }?.let { mode ->
            settingsDataStore.setThemeMode(mode)
        }
        settingsDataStore.setGlowEnabled(payload.glowEnabled)
    }

    suspend fun uploadBackupToDrive(
        accessToken: String,
        appVersion: String = BuildConfig.VERSION_NAME
    ): Result<DriveBackupMetadata> {
        val json = exportBackupJson(appVersion)
        val jsonBytesSize = json.toByteArray(Charsets.UTF_8).size.toLong()
        val localFileId = backupPreferences.driveBackupState.first().driveFileId

        val existingFileId = if (localFileId != null) {
            localFileId
        } else {
            val remoteMetaResult = driveClient.findLatestBackup(accessToken)
            if (remoteMetaResult.isFailure) {
                return Result.failure(remoteMetaResult.exceptionOrNull()!!)
            }
            remoteMetaResult.getOrNull()?.fileId
        }

        val uploadResult = if (existingFileId == null) {
            driveClient.uploadBackup(accessToken = accessToken, jsonContent = json)
        } else {
            val patchResult = driveClient.uploadBackup(
                accessToken = accessToken,
                jsonContent = json,
                existingFileId = existingFileId
            )
            if (patchResult.isFailure &&
                patchResult.exceptionOrNull() is DriveClientException.NotFound
            ) {
                driveClient.uploadBackup(accessToken = accessToken, jsonContent = json)
            } else {
                patchResult
            }
        }

        return uploadResult.onSuccess { meta ->
            currentCoroutineContext().ensureActive()
            backupPreferences.updateLastBackup(
                fileId = meta.fileId,
                epochMillis = parseDriveModifiedTime(meta.modifiedTimeIso)
                    ?: System.currentTimeMillis(),
                sizeBytes = jsonBytesSize
            )
        }
    }

    suspend fun downloadBackupFromDrive(
        accessToken: String
    ): Result<Pair<DriveBackupMetadata, String>> {
        val metaResult = driveClient.findLatestBackup(accessToken)
        val meta = metaResult.getOrElse { error ->
            return Result.failure(error)
        } ?: return Result.failure(
            IllegalStateException("Google Drive üzerinde henüz bir yedek bulunamadı.")
        )

        val downloadResult = driveClient.downloadBackup(accessToken, meta.fileId)
        return downloadResult.mapCatching { jsonText ->
            meta to jsonText
        }.onSuccess { (_, jsonText) ->
            currentCoroutineContext().ensureActive()
            val fallbackEpoch = backupPreferences.driveBackupState.first()
                .driveLastBackupEpochMillis
                .takeIf { it > 0L }
                ?: System.currentTimeMillis()
            backupPreferences.updateLastBackup(
                fileId = meta.fileId,
                epochMillis = parseDriveModifiedTime(meta.modifiedTimeIso) ?: fallbackEpoch,
                sizeBytes = meta.sizeBytes.takeIf { it > 0L }
                    ?: jsonText.toByteArray(Charsets.UTF_8).size.toLong()
            )
        }
    }

    suspend fun refreshDriveMetadata(accessToken: String): Result<DriveBackupMetadata?> {
        currentCoroutineContext().ensureActive()
        backupPreferences.setConnected(true)
        val result = driveClient.findLatestBackup(accessToken)
        result.onSuccess { meta ->
            if (meta != null) {
                currentCoroutineContext().ensureActive()
                backupPreferences.updateLastBackup(
                    fileId = meta.fileId,
                    epochMillis = parseDriveModifiedTime(meta.modifiedTimeIso)
                        ?: backupPreferences.driveBackupState.first().driveLastBackupEpochMillis,
                    sizeBytes = meta.sizeBytes
                )
            }
        }
        return result
    }

    private suspend fun findTagIdByTurkishName(name: String): Long? {
        val key = normalizeTurkishTagName(name)
        return dao.getAllTagsOnce().firstOrNull { normalizeTurkishTagName(it.name) == key }?.id
    }

    private fun parseDriveModifiedTime(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()
    }

    suspend fun clearDriveState() {
        backupPreferences.clearDriveState()
    }

    private data class TransactionFingerprint(
        val timestampMillis: Long,
        val amountKurus: Long,
        val tagName: String,
        val type: String
    )
}
