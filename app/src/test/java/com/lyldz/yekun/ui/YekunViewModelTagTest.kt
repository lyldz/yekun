package com.lyldz.yekun.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.data.YekunRepository
import com.lyldz.yekun.data.backup.BackupPreferences
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.data.update.UpdatePreferences
import com.lyldz.yekun.data.update.UpdateRepository
import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.TagKind
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.data.db.toEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YekunViewModelTagTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private val collector = CoroutineScope(Job() + Dispatchers.Unconfined)

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        database.yekunDao().insertTags(DefaultTags.list.map { it.toEntity() })
        UpdatePreferences(context).setAutoCheckEnabled(false)
    }

    @After
    fun tearDown() {
        collector.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun YekunViewModel.await(predicate: (YekunUiState) -> Boolean): YekunUiState =
        withTimeout(30_000) { state.first { it.isReady && predicate(it) } }

    private fun viewModel(clearLocalArtifacts: () -> Unit = {}): YekunViewModel {
        val settings = SettingsDataStore(context)
        val viewModel = YekunViewModel(
            repository = YekunRepository(database, settings),
            backupRepository = BackupRepository(database, settings, BackupPreferences(context)),
            updateRepository = UpdateRepository(
                context = context,
                preferences = UpdatePreferences(context)
            ),
            exchangeRateRepository = ExchangeRateRepository(context = context),
            clearLocalArtifacts = clearLocalArtifacts
        )
        collector.launch { viewModel.state.collect {} }
        return viewModel
    }

    @Test
    fun defaultTags_areSeparatedByType_andIncomeDefaultsToSalary() = runBlocking {
        val viewModel = viewModel()
        val ready = viewModel.await { it.tags.isNotEmpty() }

        assertEquals(11, ready.tags.size)
        assertEquals(
            listOf("Market", "Fatura", "Yemek", "Ulaşım", "Kırtasiye", "Sağlık", "Giyim", "Diğer"),
            ready.tagsForInput.map { it.name }
        )
        assertFalse(ready.tagsForInput.any { it.name == "Maaş" })

        viewModel.onEvent(YekunUiEvent.InputTypeChanged(TransactionType.INCOME))
        val income = viewModel.await { it.inputType.name == "INCOME" && it.selectedTag?.name == "Maaş" }
        assertEquals(
            listOf("Maaş", "Ek Gelir", "Diğer Gelir"),
            income.tagsForInput.map { it.name }
        )
        assertTrue(income.tagsForInput.all { it.kind == TagKind.INCOME })
        assertFalse(income.tagsForInput.any { it.name == "Market" })

        "100".forEach { viewModel.onEvent(YekunUiEvent.DigitPressed(it)) }
        viewModel.await { it.rawInput == "100" }
        viewModel.onEvent(YekunUiEvent.SubmitTransaction)
        viewModel.await { it.totalTransactionCount == 1 }

        val transaction = database.yekunDao().getAllTransactionsOnce().single()
        val salaryTagId = income.tags.first { it.name == "Maaş" }.id
        assertEquals("INCOME", transaction.type)
        assertEquals("Maaş", transaction.tagName)
        assertEquals(salaryTagId, transaction.tagId)
    }

    @Test
    fun quickSalary_usesRealSalaryTag() = runBlocking {
        val viewModel = viewModel()
        val ready = viewModel.await { it.tags.isNotEmpty() }
        val salaryTagId = ready.tags.first { it.name == "Maaş" && it.kind == TagKind.INCOME }.id

        viewModel.onEvent(YekunUiEvent.SubmitQuickSalary("500"))
        viewModel.await { it.totalTransactionCount == 1 }

        val transaction = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("INCOME", transaction.type)
        assertEquals(50_000L, transaction.amountKurus)
        assertEquals("Maaş", transaction.tagName)
        assertEquals(salaryTagId, transaction.tagId)
        assertNotNull(transaction.tagId)
    }

    @Test
    fun addCustomTag_usesCurrentInputTypeKind() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.tags.isNotEmpty() }

        viewModel.onEvent(YekunUiEvent.InputTypeChanged(TransactionType.INCOME))
        viewModel.await { it.inputType.name == "INCOME" && it.selectedTag?.name == "Maaş" }

        viewModel.onEvent(YekunUiEvent.AddCustomTag("Prim", 0xFF2DD4BFL))
        val updated = viewModel.await { state ->
            state.tags.any { it.name == "Prim" && it.kind == TagKind.INCOME } &&
                state.selectedTag?.name == "Prim"
        }
        val prim = updated.tags.first { it.name == "Prim" }
        assertEquals(TagKind.INCOME, prim.kind)
        assertEquals(prim.id, updated.selectedTagId)
    }

    @Test
    fun resetAllData_restoresDefaultTags_andClearsLocalArtifacts() = runBlocking {
        var clearCalls = 0
        val viewModel = viewModel { clearCalls++ }
        viewModel.await { it.tags.isNotEmpty() }

        viewModel.onEvent(YekunUiEvent.AddCustomTag("Prim", 0xFF2DD4BFL))
        viewModel.await { state -> state.tags.any { it.name == "Prim" } }

        viewModel.onEvent(YekunUiEvent.ResetAllData)
        val reset = viewModel.await { state ->
            state.tags.none { it.name == "Prim" } &&
                state.tags.size == DefaultTags.list.size &&
                state.totalTransactionCount == 0
        }

        assertTrue(reset.tags.any { it.name == "Maaş" && it.kind == TagKind.INCOME })
        assertTrue(reset.tags.all { it.id > 0L })
        assertEquals(1, clearCalls)
    }
}
