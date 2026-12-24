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
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth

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
        return dao.insertTransaction(transaction.copy(id = 0L).toEntity())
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
        require(name.length <= 24) { "Etiket adı en fazla 24 karakter olabilir." }
        val existing = dao.findTagByName(name)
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
        require(newName.length <= 24) { "Etiket adı en fazla 24 karakter olabilir." }
        val conflict = dao.findTagByName(newName)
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

    suspend fun exportLast12MonthsJson(anchor: YearMonth = YearMonth.now()): String {
        val keys = PeriodHelper.lastTwelveMonthKeys(anchor)
        val tags = dao.getAllTagsOnce().map { it.toDomain() }
        val transactions = dao.getTransactionsForMonths(keys).map { it.toDomain() }
        return DataPortability.exportToJson(tags = tags, transactions = transactions)
    }

    suspend fun importBackupJson(jsonText: String): Result<Int> {
        val parsed = DataPortability.importFromJson(jsonText)
        return parsed.mapCatching { payload ->
            database.withTransaction {
                dao.clearAllTransactions()
                dao.clearAllTags()

                val oldIdToNewTag = mutableMapOf<Long, Tag>()
                val nameToNewTag = mutableMapOf<String, Tag>()

                val sourceTags = payload.tags.ifEmpty { DefaultTags.list }
                sourceTags.forEachIndexed { index, tag ->
                    val insertedId = dao.insertTag(
                        TagEntity(
                            name = tag.name,
                            colorHex = tag.colorHex,
                            isDefault = tag.isDefault,
                            sortOrder = index
                        )
                    )
                    val resolvedId = if (insertedId > 0L) {
                        insertedId
                    } else {
                        dao.findTagByName(tag.name)?.id ?: 0L
                    }
                    if (resolvedId > 0L) {
                        val saved = tag.copy(id = resolvedId, sortOrder = index)
                        if (tag.id > 0L) oldIdToNewTag[tag.id] = saved
                        nameToNewTag[tag.name.lowercase()] = saved
                    }
                }

                val entities = payload.transactions.map { tx ->
                    val mappedTag = tx.tagId?.let { oldIdToNewTag[it] }
                        ?: nameToNewTag[tx.tagName.lowercase()]
                    tx.copy(
                        id = 0L,
                        tagId = mappedTag?.id,
                        tagName = mappedTag?.name ?: tx.tagName
                    ).toEntity()
                }
                if (entities.isNotEmpty()) {
                    dao.insertTransactions(entities)
                }
            }
            payload.transactions.size
        }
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
