package com.lyldz.yekun.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lyldz.yekun.data.SettingsDataStore
import com.lyldz.yekun.data.YekunRepository
import com.lyldz.yekun.data.backup.BackupPreferences
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.backup.BackupTransactionDto
import com.lyldz.yekun.data.backup.BackupValidator
import com.lyldz.yekun.data.backup.YekunBackupPayload
import com.lyldz.yekun.data.currency.ExchangeRatePreferences
import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.data.db.YekunDatabase
import com.lyldz.yekun.data.update.UpdatePreferences
import com.lyldz.yekun.data.update.UpdateRepository
import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YekunViewModelLedgerTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private lateinit var viewModelStore: ViewModelStore
    private val collector = CoroutineScope(Job() + Dispatchers.Unconfined)
    private val effectQueue = Channel<YekunUiEffect>(Channel.UNLIMITED)
    private val clock: Clock = Clock.fixed(
        Instant.parse("2026-12-24T09:30:00Z"),
        ZoneId.of("UTC")
    )

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java).build()
        viewModelStore = ViewModelStore()
        ExchangeRatePreferences(context).clear()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        collector.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun submitExpense_addsTransactionWithSelectedTagAndClearsInput() = runBlocking {
        val viewModel = viewModel()
        val ready = viewModel.await {
            it.isReady && it.tags.size == DefaultTags.list.size && it.selectedTagId != null
        }
        val expectedTag = ready.selectedTag
        assertNotNull(expectedTag)
        assertEquals("Market", expectedTag?.name)

        viewModel.submit("123,45")
        val state = viewModel.await { it.totalTransactionCount == 1 && it.rawInput.isEmpty() }

        val tx = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("EXPENSE", tx.type)
        assertEquals(12345L, tx.amountKurus)
        assertEquals(expectedTag?.id, tx.tagId)
        assertEquals("Market", tx.tagName)
        assertEquals(clock.millis(), tx.timestampMillis)
        assertEquals("2026-12", tx.monthKey)
        assertEquals(12345L, state.activeMonthSummary.totalExpenseKurus)
        assertEquals(1, state.activeMonthSummary.transactionCount)

        val message = viewModel.awaitEffect { it is YekunUiEffect.ShowMessage }
        assertEquals(
            "Gider kaydedildi: 123,45 ₺",
            (message as YekunUiEffect.ShowMessage).message
        )
    }

    @Test
    fun submitIncome_usesExplicitlySelectedTag() = runBlocking {
        val viewModel = viewModel()
        val ready = viewModel.await {
            it.isReady && it.tags.size == DefaultTags.list.size
        }
        val fatura = ready.tags.first { it.name == "Fatura" }

        viewModel.onEvent(YekunUiEvent.InputTypeChanged(TransactionType.INCOME))
        viewModel.onEvent(YekunUiEvent.TagSelected(fatura.id))
        viewModel.submit("5000")
        val state = viewModel.await { it.totalTransactionCount == 1 }

        val tx = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("INCOME", tx.type)
        assertEquals(500000L, tx.amountKurus)
        assertEquals(fatura.id, tx.tagId)
        assertEquals("Fatura", tx.tagName)
        assertEquals(500000L, state.activeMonthSummary.totalIncomeKurus)
        assertEquals(0L, state.activeMonthSummary.totalExpenseKurus)
    }

    @Test
    fun submitIncomeWithoutExplicitTag_defaultsToIncomeTagNotMarket() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }

        viewModel.onEvent(YekunUiEvent.InputTypeChanged(TransactionType.INCOME))
        viewModel.submit("100")
        viewModel.await { it.totalTransactionCount == 1 }

        val tx = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("INCOME", tx.type)
        assertEquals(10000L, tx.amountKurus)
        assertNull(tx.tagId)
        assertEquals("Maaş", tx.tagName)
    }

    @Test
    fun inputTypeSwitch_keepsExpenseAndIncomeSelectedTagsSeparate() = runBlocking {
        val viewModel = viewModel()
        val ready = viewModel.await { it.isReady && it.tags.size == DefaultTags.list.size }
        val yemek = ready.tags.first { it.name == "Yemek" }

        viewModel.onEvent(YekunUiEvent.TagSelected(yemek.id))
        viewModel.await { it.selectedTagId == yemek.id }

        viewModel.onEvent(YekunUiEvent.InputTypeChanged(TransactionType.INCOME))
        val incomeState = viewModel.await { it.inputType == TransactionType.INCOME }
        assertEquals("Maaş", incomeState.selectedIncomeTag?.name)
        val ekGelir = incomeState.incomeTags.first { it.name == "Ek Gelir" }
        viewModel.onEvent(YekunUiEvent.TagSelected(ekGelir.id))
        viewModel.await { it.selectedIncomeTagId == ekGelir.id }

        viewModel.onEvent(YekunUiEvent.InputTypeChanged(TransactionType.EXPENSE))
        val backToExpense = viewModel.await { it.inputType == TransactionType.EXPENSE }
        assertEquals(yemek.id, backToExpense.selectedTagId)
        assertEquals(ekGelir.id, backToExpense.selectedIncomeTagId)
    }

    @Test
    fun filterHistoryByTag_supportsNullTagIdWithTurkishCaseInsensitiveMatch() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }

        viewModel.onEvent(YekunUiEvent.SubmitQuickSalary("45000"))
        viewModel.await { it.totalTransactionCount == 1 }

        viewModel.onEvent(
            YekunUiEvent.FilterHistoryByTag(HistoryTagFilter(tagId = null, tagName = "maaş"))
        )
        val filtered = viewModel.await { it.historyTagFilter != null && it.showHistorySheet }
        assertEquals(1, filtered.dayGroups.sumOf { it.transactions.size })
        assertEquals(4500000L, filtered.historyIncomeKurus)

        viewModel.onEvent(
            YekunUiEvent.FilterHistoryByTag(HistoryTagFilter(tagId = null, tagName = "İade"))
        )
        val unmatched = viewModel.await { it.historyTagFilter?.tagName == "İade" }
        assertEquals(0, unmatched.dayGroups.sumOf { it.transactions.size })
    }

    @Test
    fun updateTransaction_changesTypeAmountTagAndNote() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.size == DefaultTags.list.size }
        viewModel.submit("10")
        val before = viewModel.await { it.totalTransactionCount == 1 }
        val original = before.dayGroups.first().transactions.single()
        val yemek = before.tags.first { it.name == "Yemek" }

        viewModel.onEvent(
            YekunUiEvent.UpdateTransaction(
                original = original,
                type = TransactionType.INCOME,
                rawAmount = "250,5",
                tagId = yemek.id,
                note = "  öğle yemeği  "
            )
        )
        val after = viewModel.await { it.activeMonthSummary.totalIncomeKurus == 25050L }

        val tx = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("INCOME", tx.type)
        assertEquals(25050L, tx.amountKurus)
        assertEquals(yemek.id, tx.tagId)
        assertEquals("Yemek", tx.tagName)
        assertEquals("öğle yemeği", tx.note)
        assertEquals(original.uuid, tx.uuid)
        assertEquals(0L, after.activeMonthSummary.totalExpenseKurus)
        assertNull(after.editingTransaction)
    }

    @Test
    fun deleteAndUndo_removesThenRestoresTransactionWithSameUuid() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }
        viewModel.submit("10")
        val before = viewModel.await { it.totalTransactionCount == 1 }
        val original = before.dayGroups.first().transactions.single()

        viewModel.onEvent(YekunUiEvent.DeleteTransaction(original))
        viewModel.await { it.totalTransactionCount == 0 }
        val undoEffect = viewModel.awaitEffect { it is YekunUiEffect.ShowUndoDelete }
        assertTrue((undoEffect as YekunUiEffect.ShowUndoDelete).transaction.uuid == original.uuid)

        viewModel.onEvent(YekunUiEvent.UndoDelete(original))
        viewModel.await { it.totalTransactionCount == 1 }

        val restored = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals(original.uuid, restored.uuid)
        assertEquals(1000L, restored.amountKurus)
        assertEquals("Market", restored.tagName)
    }

    @Test
    fun tagLifecycle_renamesTransactionTagAndDeletesTagSafely() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }

        viewModel.onEvent(YekunUiEvent.AddCustomTag("Kahve", 0xFF123456L))
        val withTag = viewModel.await { s -> s.tags.any { it.name == "Kahve" } }
        val kahve = withTag.tags.first { it.name == "Kahve" }
        viewModel.onEvent(YekunUiEvent.TagSelected(kahve.id))
        viewModel.submit("20")
        viewModel.await { it.totalTransactionCount == 1 }
        assertEquals("Kahve", database.yekunDao().getAllTransactionsOnce().single().tagName)

        viewModel.onEvent(YekunUiEvent.RenameTag(kahve.id, "Çay"))
        viewModel.await { s -> s.tags.any { it.name == "Çay" } }
        val renamedTx = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals(kahve.id, renamedTx.tagId)
        assertEquals("Çay", renamedTx.tagName)

        viewModel.onEvent(YekunUiEvent.DeleteTag(kahve.id))
        viewModel.await { s -> s.tags.none { it.id == kahve.id } }
        val detachedTx = database.yekunDao().getAllTransactionsOnce().single()
        assertNull(detachedTx.tagId)
        assertEquals("Çay", detachedTx.tagName)
        assertEquals(2000L, detachedTx.amountKurus)
    }

    @Test
    fun safBackupPreviewAndConfirmRestore_replacesData() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }
        viewModel.submit("10")
        viewModel.await { it.totalTransactionCount == 1 }

        val json = restoreBackupJson()

        viewModel.onEvent(YekunUiEvent.SafBackupFileSelected(json))
        val previewState = viewModel.await { it.pendingRestorePreview != null }
        assertEquals(1, previewState.pendingRestorePreview?.transactionCount)
        assertEquals("Dosya", previewState.pendingRestoreSource)

        viewModel.onEvent(YekunUiEvent.ConfirmRestore(com.lyldz.yekun.data.backup.BackupRestoreMode.REPLACE_ALL))
        val restoredState = viewModel.await {
            it.pendingRestorePreview == null && it.totalTransactionCount == 1
        }
        assertNull(restoredState.pendingRestorePayload)

        val restored = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("restore-1", restored.uuid)
        assertEquals(5000L, restored.amountKurus)
        assertEquals("yedekten", restored.note)

        val message = viewModel.awaitEffect {
            it is YekunUiEffect.ShowMessage && it.message.contains("geri yüklendi")
        }
        assertEquals(
            "1 işlem geri yüklendi.",
            (message as YekunUiEffect.ShowMessage).message
        )
    }

    @Test
    fun resetAllData_clearsTransactionsAndRestoresDefaultTags() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }
        viewModel.onEvent(YekunUiEvent.AddCustomTag("Kahve", null))
        viewModel.await { s -> s.tags.any { it.name == "Kahve" } }
        viewModel.submit("10")
        viewModel.await { it.totalTransactionCount == 1 }

        viewModel.onEvent(YekunUiEvent.OpenCurrencyConverter)
        viewModel.await { it.showCurrencyConverter }
        viewModel.onEvent(YekunUiEvent.SafBackupFileSelected(restoreBackupJson()))
        viewModel.await { it.pendingRestorePreview != null }

        viewModel.onEvent(YekunUiEvent.ResetAllData)
        val state = viewModel.await {
            it.totalTransactionCount == 0 &&
                it.tags.size == DefaultTags.list.size &&
                it.showQuickStartHint &&
                !it.showCurrencyConverter &&
                it.pendingRestorePreview == null
        }

        assertTrue(database.yekunDao().getAllTransactionsOnce().isEmpty())
        assertEquals(DefaultTags.list.map { it.name }, state.tags.map { it.name })
        assertTrue(state.showQuickStartHint)
        assertFalse(state.settings.quickStartDismissed)
        assertNull(state.pendingRestorePayload)
    }

    @Test
    fun exportCsv_usesClockDateInAllTransactionsFileName() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }

        viewModel.onEvent(YekunUiEvent.RequestExportCsv)
        val effect = viewModel.awaitEffect { it is YekunUiEffect.ShareCsv } as YekunUiEffect.ShareCsv

        assertEquals("yekun_tum_islemler_2026-12-24.csv", effect.fileName)
    }

    @Test
    fun historySearch_matchesTurkishCaseInsensitiveNoteTagAndAmountAndClearsOnClose() = runBlocking {
        val viewModel = viewModel()
        val ready = viewModel.await { it.isReady && it.tags.size == DefaultTags.list.size }
        val market = ready.tags.first { it.name == "Market" }
        val kirtasiye = ready.tags.first { it.name == "Kırtasiye" }

        viewModel.onEvent(YekunUiEvent.SetHistorySheetVisible(true))
        viewModel.onEvent(YekunUiEvent.TagSelected(market.id))
        viewModel.onEvent(YekunUiEvent.SetDraftNote("İçecek alışverişi"))
        viewModel.submit("145,50")
        viewModel.await { it.totalTransactionCount == 1 }

        viewModel.onEvent(YekunUiEvent.TagSelected(kirtasiye.id))
        viewModel.onEvent(YekunUiEvent.SetDraftNote("Defter"))
        viewModel.submit("75")
        viewModel.await { it.totalTransactionCount == 2 }

        // Turkish lowercase search for note starting with 'İ'
        viewModel.onEvent(YekunUiEvent.SetHistorySearchQuery("içecek"))
        val byNote = viewModel.await { it.historySearchQuery == "içecek" }
        assertEquals(1, byNote.dayGroups.sumOf { it.transactions.size })
        assertEquals(14550L, byNote.historyExpenseKurus)

        // Turkish search for tag containing 'ı'
        viewModel.onEvent(YekunUiEvent.SetHistorySearchQuery("KIRT"))
        val byTag = viewModel.await { it.historySearchQuery == "KIRT" }
        assertEquals(1, byTag.dayGroups.sumOf { it.transactions.size })
        assertEquals("Kırtasiye", byTag.dayGroups.first().transactions.single().tagName)

        // Amount search
        viewModel.onEvent(YekunUiEvent.SetHistorySearchQuery("145,50"))
        val byAmount = viewModel.await { it.historySearchQuery == "145,50" }
        assertEquals(1, byAmount.dayGroups.sumOf { it.transactions.size })

        // Closing History clears query
        viewModel.onEvent(YekunUiEvent.SetHistorySheetVisible(false))
        val closed = viewModel.await { !it.showHistorySheet && it.historySearchQuery.isEmpty() }
        assertEquals(2, closed.dayGroups.sumOf { it.transactions.size })
    }

    @Test
    fun submitWithQuickNoteAndCustomDate_persistsFieldsAndResetsDraftState() = runBlocking {
        val viewModel = viewModel()
        viewModel.await { it.isReady && it.tags.isNotEmpty() }

        val customDate = java.time.LocalDate.of(2026, 12, 20)
        viewModel.onEvent(YekunUiEvent.SetDraftNote("  Haftalık kahve  "))
        viewModel.onEvent(YekunUiEvent.SetDraftDate(customDate))
        viewModel.await { it.draftNote == "  Haftalık kahve  " && it.draftDate == customDate }

        viewModel.submit("80")
        val after = viewModel.await {
            it.totalTransactionCount == 1 && it.draftNote.isEmpty() && it.draftDate == null
        }
        assertEquals("", after.draftNote)
        assertNull(after.draftDate)

        val saved = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals("Haftalık kahve", saved.note)
        assertEquals(
            customDate,
            java.time.Instant.ofEpochMilli(saved.timestampMillis).atZone(ZoneId.of("UTC")).toLocalDate()
        )
        assertEquals("2026-12", saved.monthKey)
    }

    private fun restoreBackupJson(): String {
        val backup = YekunBackupPayload(
            schemaVersion = 1,
            appVersion = "100.05",
            exportedAtEpochMillis = clock.millis(),
            currencyCode = "TRY",
            themeMode = "OLED_DARK",
            glowEnabled = true,
            transactions = listOf(
                BackupTransactionDto(
                    uuid = "restore-1",
                    type = "EXPENSE",
                    amountKurus = 5000L,
                    tagName = "Market",
                    note = "yedekten",
                    timestampMillis = clock.millis(),
                    monthKey = "2026-12"
                )
            )
        )
        return BackupValidator.encode(backup)
    }

    private suspend fun YekunViewModel.submit(raw: String) {
        typeRaw(raw)
        await { it.rawInput == raw }
        onEvent(YekunUiEvent.SubmitTransaction)
    }

    private fun YekunViewModel.typeRaw(raw: String) {
        raw.forEach { ch ->
            when (ch) {
                ',' -> onEvent(YekunUiEvent.CommaPressed)
                else -> onEvent(YekunUiEvent.DigitPressed(ch))
            }
        }
    }

    private suspend fun YekunViewModel.await(predicate: (YekunUiState) -> Boolean): YekunUiState =
        try {
            withTimeout(10_000) { state.first { it.isReady && predicate(it) } }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            val s = state.value
            throw AssertionError(
                "await timeout: isReady=${s.isReady} tags=${s.tags.size} tx=${s.totalTransactionCount} " +
                    "raw=${s.rawInput} pending=${s.pendingRestorePreview != null} " +
                    "converter=${s.currencyConverter.visible}",
                e
            )
        }

    private suspend fun YekunViewModel.awaitEffect(
        predicate: (YekunUiEffect) -> Boolean
    ): YekunUiEffect = withTimeout(10_000) {
        var effect = effectQueue.receive()
        while (!predicate(effect)) effect = effectQueue.receive()
        effect
    }

    private fun viewModel(): YekunViewModel {
        val client = fakeHttpClient()
        val settings = SettingsDataStore(context)
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return YekunViewModel(
                    repository = YekunRepository(database, settings),
                    backupRepository = BackupRepository(database, settings, BackupPreferences(context)),
                    updateRepository = UpdateRepository(
                        context = context,
                        preferences = UpdatePreferences(context),
                        apiClient = client,
                        downloadClient = client
                    ),
                    exchangeRateRepository = ExchangeRateRepository(context = context, client = client),
                    clock = clock
                ) as T
            }
        }
        val viewModel = ViewModelProvider(viewModelStore, factory)[YekunViewModel::class.java]
        collector.launch { viewModel.state.collect {} }
        collector.launch { viewModel.effects.collect { effectQueue.send(it) } }
        return viewModel
    }
}
