package com.lyldz.yekun.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lyldz.yekun.data.db.TagEntity
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.data.db.toEntity
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YekunRepositoryRestoreTransactionTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private lateinit var repository: YekunRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = YekunRepository(database, SettingsDataStore(context))
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun transaction(tagId: Long?, tagName: String) = Transaction(
        id = 0L,
        type = TransactionType.EXPENSE,
        amountKurus = 12345L,
        tagId = tagId,
        tagName = tagName,
        note = "undo",
        timestampMillis = 1_700_000_000_000L,
        monthKey = "2023-11",
        uuid = "undo-uuid"
    )

    @Test
    fun restoreTransaction_unlinksDeletedTagInsteadOfViolatingForeignKey() = runBlocking {
        val dao = database.yekunDao()
        val tagId = dao.insertTag(
            TagEntity(name = "Silinecek", colorHex = 0xFF34D399L, isDefault = false, sortOrder = 0)
        )
        val original = transaction(tagId = tagId, tagName = "Silinecek")
        val txId = dao.insertTransaction(original.toEntity())
        dao.deleteTagById(tagId)

        val restoredId = repository.restoreTransaction(original.copy(id = txId))

        assertNotNull(restoredId)
        val restored = dao.getAllTransactionsOnce().first { it.uuid == "undo-uuid" }
        assertNull(restored.tagId)
        assertEquals("Silinecek", restored.tagName)
    }

    @Test
    fun restoreTransaction_relinksTagByCanonicalNameWhenIdWasRecreated() = runBlocking {
        val dao = database.yekunDao()
        val oldTagId = dao.insertTag(
            TagEntity(name = "Market", colorHex = 0xFF34D399L, isDefault = false, sortOrder = 0)
        )
        val original = transaction(tagId = oldTagId, tagName = "Market")
        val txId = dao.insertTransaction(original.toEntity())
        dao.deleteTagById(oldTagId)
        val newTagId = dao.insertTag(
            TagEntity(name = "Market", colorHex = 0xFF38BDF8L, isDefault = false, sortOrder = 1)
        )

        repository.restoreTransaction(original.copy(id = txId))

        val restored = dao.getAllTransactionsOnce().first { it.uuid == "undo-uuid" }
        assertEquals(newTagId, restored.tagId)
        assertEquals("Market", restored.tagName)
    }
}
