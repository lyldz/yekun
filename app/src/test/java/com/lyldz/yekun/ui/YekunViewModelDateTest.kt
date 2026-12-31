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
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YekunViewModelDateTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private lateinit var viewModelStore: ViewModelStore
    private val collector = CoroutineScope(Job() + Dispatchers.Unconfined)

    private class MutableClock(
        @Volatile var currentInstant: Instant,
        private val zoneId: ZoneId
    ) : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
        override fun millis(): Long = currentInstant.toEpochMilli()
    }

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java).build()
        viewModelStore = ViewModelStore()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        collector.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun refreshCurrentDate_updatesTodayAndMonthWindowAfterMidnight() = runBlocking {
        val clock = MutableClock(Instant.parse("2026-12-31T20:00:00Z"), ZoneId.of("UTC"))
        val viewModel = viewModel(clock)

        val before = viewModel.await {
            it.isReady && it.today == LocalDate.of(2026, 12, 31)
        }
        assertEquals("2026-12", before.lastTwelveMonthKeys.last())

        clock.currentInstant = Instant.parse("2027-01-01T09:00:00Z")
        viewModel.onEvent(YekunUiEvent.RefreshCurrentDate)

        val after = viewModel.await { it.today == LocalDate.of(2027, 1, 1) }
        assertEquals("2027-01", after.lastTwelveMonthKeys.last())
        assertEquals("Aralık 2026", after.activeMonthPillLabel)
    }

    @Test
    fun submitAfterMidnight_usesCurrentClockTimestamp() = runBlocking {
        val clock = MutableClock(Instant.parse("2026-12-31T20:00:00Z"), ZoneId.of("UTC"))
        val viewModel = viewModel(clock)
        viewModel.await { it.isReady }

        clock.currentInstant = Instant.parse("2027-01-01T09:00:00Z")
        viewModel.onEvent(YekunUiEvent.RefreshCurrentDate)
        viewModel.await { it.today == LocalDate.of(2027, 1, 1) }
        viewModel.onEvent(YekunUiEvent.SelectMonth("2027-01"))
        viewModel.onEvent(YekunUiEvent.InputTypeChanged(com.lyldz.yekun.domain.TransactionType.EXPENSE))
        "10".forEach { viewModel.onEvent(YekunUiEvent.DigitPressed(it)) }
        viewModel.onEvent(YekunUiEvent.SubmitTransaction)
        viewModel.await { it.totalTransactionCount == 1 }

        val tx = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals(clock.millis(), tx.timestampMillis)
    }

    @Test
    fun updateTransactionDate_updatesTimestampAndMonthKey() = runBlocking {
        val clock = MutableClock(Instant.parse("2026-12-24T14:35:00Z"), ZoneId.of("UTC"))
        val viewModel = viewModel(clock)
        viewModel.await { it.isReady }

        "50".forEach { viewModel.onEvent(YekunUiEvent.DigitPressed(it)) }
        viewModel.onEvent(YekunUiEvent.SubmitTransaction)
        val createdState = viewModel.await { it.totalTransactionCount == 1 }
        val original = createdState.dayGroups.first().transactions.single()

        val newTimestamp = Instant.parse("2026-11-15T14:35:00Z").toEpochMilli()
        viewModel.onEvent(
            YekunUiEvent.UpdateTransaction(
                original = original,
                type = original.type,
                rawAmount = "50",
                tagId = original.tagId,
                note = original.note,
                timestampMillis = newTimestamp
            )
        )
        viewModel.await { it.activeMonthSummary.transactionCount == 0 }

        val updated = database.yekunDao().getAllTransactionsOnce().single()
        assertEquals(newTimestamp, updated.timestampMillis)
        assertEquals("2026-11", updated.monthKey)
    }

    private suspend fun YekunViewModel.await(predicate: (YekunUiState) -> Boolean): YekunUiState =
        withTimeout(10_000) { state.first { it.isReady && predicate(it) } }

    private fun viewModel(clock: Clock): YekunViewModel {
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
        return viewModel
    }
}
