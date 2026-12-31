package com.lyldz.yekun.data

import androidx.room.withTransaction
import com.lyldz.yekun.data.db.TagEntity
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.data.db.toDomain
import com.lyldz.yekun.data.db.toEntity
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.DataPortability
import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.MAX_TAG_NAME_LENGTH
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.UserSettings
import com.lyldz.yekun.domain.normalizeTurkishTagName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class YekunRepository(
    private val database: YekunDatabase,
    private val settingsDataStore: SettingsDataStore
) {
    private val dao = database.yekunDao()

    val allTransactions: Flow<List<Transaction>> =
        dao.observeAllTransactions().map { rows -> rows.map { it.toDomain() } }

    val allTags: Flow<List<Tag>> =
        dao.observeAllTags().map { rows -> rows.map { it.toDomain() } }

    val settings: Flow<UserSettings> = settingsDataStore.settings

    suspend fun ensureDefaultTags() {
        if (dao.countTags() == 0) {
            dao.insertTags(DefaultTags.list.map { it.toEntity() })
        }
    }

    suspend fun addTransaction(
        type: TransactionType,
        amountKurus: Long,
        tag: Tag?,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
        monthKey: String = PeriodHelper.monthKeyOf(timestampMillis)
    ): Long {
        require(amountKurus > 0L) { "Tutar sıfırdan büyük olmalı." }
        val resolvedTagName = tag?.name ?: if (type == TransactionType.INCOME) "Gelir" else "Diğer"
        val entity = Transaction(
            type = type,
            amountKurus = amountKurus,
            tagId = tag?.id?.takeIf { it > 0L },
            tagName = resolvedTagName,
            note = note.trim(),
            timestampMillis = timestampMillis,
            monthKey = monthKey
        ).toEntity()
        return dao.insertTransaction(entity)
    }

    suspend fun restoreTransaction(transaction: Transaction): Long {
        val resolvedTag = resolveTagForRestore(transaction)
        val restored = transaction.copy(
            id = 0L,
            tagId = resolvedTag?.id,
            tagName = resolvedTag?.name ?: transaction.tagName
        )
        return dao.insertTransaction(restored.toEntity())
    }

    /**
     * Undo may run after the original tag was deleted or replaced by a backup
     * restore that generated new tag ids. Keep the link only when the tag id
     * still refers to the same tag (or find the canonical tag by name);
     * otherwise restore the transaction unlinked instead of violating the FK.
     */
    private suspend fun resolveTagForRestore(transaction: Transaction): TagEntity? {
        if (transaction.tagId == null) return null
        val tags = dao.getAllTagsOnce()
        val currentTagName = normalizeTurkishTagName(transaction.tagName)
        val linked = tags.firstOrNull { it.id == transaction.tagId }
        if (linked != null && normalizeTurkishTagName(linked.name) == currentTagName) {
            return linked
        }
        return tags.firstOrNull { normalizeTurkishTagName(it.name) == currentTagName }
    }

    suspend fun updateTransaction(transaction: Transaction) {
        require(transaction.amountKurus > 0L) { "Tutar sıfırdan büyük olmalı." }
        dao.updateTransaction(transaction.toEntity())
    }

    suspend fun deleteTransaction(id: Long) {
        dao.deleteTransactionById(id)
    }

    suspend fun addTag(rawName: String, colorHex: Long? = null): Result<Tag> = runCatching {
        val name = rawName.trim()
        require(name.isNotEmpty()) { "Etiket adı boş olamaz." }
        require(name.length <= MAX_TAG_NAME_LENGTH) {
            "Etiket adı en fazla $MAX_TAG_NAME_LENGTH karakter olabilir."
        }
        val normalizedKey = normalizeTurkishTagName(name)
        val existing = dao.getAllTagsOnce().firstOrNull {
            normalizeTurkishTagName(it.name) == normalizedKey
        }
        require(existing == null) { "\"$name\" etiketi zaten var." }

        val sortOrder = dao.nextTagSortOrder()
        val chosenColor = colorHex ?: DefaultTags.customColorPalette[sortOrder % DefaultTags.customColorPalette.size]
        val newId = dao.insertTag(
            TagEntity(
                name = name,
                colorHex = chosenColor,
                isDefault = false,
                sortOrder = sortOrder
            )
        )
        require(newId > 0L) { "Etiket eklenemedi." }
        Tag(id = newId, name = name, colorHex = chosenColor, isDefault = false, sortOrder = sortOrder)
    }

    suspend fun renameTag(tagId: Long, rawNewName: String): Result<Unit> = runCatching {
        val newName = rawNewName.trim()
        require(newName.isNotEmpty()) { "Etiket adı boş olamaz." }
        require(newName.length <= MAX_TAG_NAME_LENGTH) {
            "Etiket adı en fazla $MAX_TAG_NAME_LENGTH karakter olabilir."
        }
        val normalizedKey = normalizeTurkishTagName(newName)
        val conflict = dao.getAllTagsOnce().firstOrNull {
            normalizeTurkishTagName(it.name) == normalizedKey
        }
        require(conflict == null || conflict.id == tagId) { "\"$newName\" etiketi zaten var." }

        database.withTransaction {
            dao.renameTag(tagId, newName)
            dao.updateTransactionTagNames(tagId, newName)
        }
    }

    suspend fun deleteTag(tagId: Long) {
        dao.deleteTagById(tagId)
    }

    suspend fun setThemeMode(mode: AppThemeMode) = settingsDataStore.setThemeMode(mode)
    suspend fun setGlowEnabled(enabled: Boolean) = settingsDataStore.setGlowEnabled(enabled)
    suspend fun setCurrency(currency: CurrencyOption) = settingsDataStore.setCurrency(currency)
    suspend fun setHapticsEnabled(enabled: Boolean) = settingsDataStore.setHapticsEnabled(enabled)
    suspend fun setQuickStartDismissed(dismissed: Boolean) = settingsDataStore.setQuickStartDismissed(dismissed)

    suspend fun exportCsv(
        currencySymbol: String,
        transactionsOverride: List<Transaction>? = null
    ): String {
        val list = transactionsOverride ?: dao.getAllTransactionsOnce().map { it.toDomain() }
        return DataPortability.exportToCsv(list, currencySymbol)
    }

    suspend fun resetAllData() {
        database.withTransaction {
            dao.clearAllTransactions()
            dao.clearAllTags()
            dao.insertTags(DefaultTags.list.map { it.toEntity() })
        }
        settingsDataStore.setQuickStartDismissed(false)
    }
}
