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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YekunViewModelTimeTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private val collector = CoroutineScope(Job() + Dispatchers.Unconfined)
    private val zone: ZoneId = ZoneId.of("Europe/Istanbul")
    private var nowMillis: Long = 0L

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        UpdatePreferences(context).setAutoCheckEnabled(false)
        nowMillis = instant(2026, 12, 31, 23, 59)
    }

    @After
    fun tearDown() {
        collector.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    private fun instant(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone)
            .toInstant()
            .toEpochMilli()

    private suspend fun YekunViewModel.await(predicate: (YekunUiState) -> Boolean): YekunUiState =
        withTimeout(30_000) { state.first { it.isReady && predicate(it) } }

    private fun viewModel(): YekunViewModel {
        val settings = SettingsDataStore(context)
        val viewModel = YekunViewModel(
            repository = YekunRepository(database, settings),
            backupRepository = BackupRepository(database, settings, BackupPreferences(context)),
            updateRepository = UpdateRepository(
                context = context,
                preferences = UpdatePreferences(context)
            ),
            exchangeRateRepository = ExchangeRateRepository(context = context),
            nowProvider = { nowMillis },
            zoneId = zone
        )
        collector.launch { viewModel.state.collect {} }
        return viewModel
    }

    @Test
    fun monthRollover_movesSelectionAndKeepsTimestampMonthKeyConsistent() = runBlocking {
        val viewModel = viewModel()
        "100".forEach { viewModel.onEvent(YekunUiEvent.DigitPressed(it)) }
        viewModel.await { it.rawInput == "100" }
        assertEquals("2026-12", viewModel.state.value.selectedMonthKey)

        nowMillis = instant(2027, 1, 1, 0, 1)
        viewModel.onEvent(YekunUiEvent.RefreshClock)
        viewModel.await { it.selectedMonthKey == "2027-01" }

        viewModel.onEvent(YekunUiEvent.SubmitTransaction)
        viewModel.await { it.totalTransactionCount == 1 }

        val transaction = database.yekunDao().getAllTransactionsOnce().single()
        val zoned = Instant.ofEpochMilli(transaction.timestampMillis).atZone(zone)
        assertEquals("2027-01", transaction.monthKey)
        assertEquals(2027, zoned.year)
        assertEquals(1, zoned.dayOfMonth)
        assertEquals("2027-01", viewModel.state.value.selectedMonthKey)
    }

    @Test
    fun monthRollover_keepsExplicitlySelectedPastMonthAndWritesConsistentRecord() = runBlocking {
        val viewModel = viewModel()
        viewModel.onEvent(YekunUiEvent.SelectMonth("2026-10"))
        viewModel.await { it.selectedMonthKey == "2026-10" }

        nowMillis = instant(2027, 1, 1, 0, 1)
        viewModel.onEvent(YekunUiEvent.RefreshClock)
        viewModel.await { it.selectedMonthKey == "2026-10" }

        "250".forEach { viewModel.onEvent(YekunUiEvent.DigitPressed(it)) }
        viewModel.await { it.rawInput == "250" }
        viewModel.onEvent(YekunUiEvent.SubmitTransaction)
        viewModel.await { it.totalTransactionCount == 1 }

        val transaction = database.yekunDao().getAllTransactionsOnce().single()
        val zoned = Instant.ofEpochMilli(transaction.timestampMillis).atZone(zone)
        assertEquals("2026-10", transaction.monthKey)
        assertEquals(2026, zoned.year)
        assertEquals(10, zoned.monthValue)
        assertEquals(1, zoned.dayOfMonth)
    }
}
