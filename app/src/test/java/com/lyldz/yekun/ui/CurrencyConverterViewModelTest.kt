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
import com.lyldz.yekun.data.currency.ExchangeRatePreferences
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
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurrencyConverterViewModelTest {

    private lateinit var context: Context
    private lateinit var database: YekunDatabase
    private lateinit var viewModelStore: ViewModelStore
    private val collector = CoroutineScope(Job() + Dispatchers.Unconfined)

    @Volatile
    private var online = true

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YekunDatabase::class.java).build()
        viewModelStore = ViewModelStore()
        ExchangeRatePreferences(context).clear()
        online = true
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        collector.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun open_prefillsFromCalculatorAndLoadsRates() = runBlocking {
        val viewModel = viewModel()
        "250".forEach { viewModel.onEvent(YekunUiEvent.DigitPressed(it)) }
        viewModel.await { it.rawInput == "250" }

        viewModel.onEvent(YekunUiEvent.OpenCurrencyConverter)
        val converter = viewModel.await { it.currencyConverter.loaded() }.currencyConverter

        assertEquals("250", converter.amountInput)
        assertEquals("TRY", converter.fromCode)
        assertEquals("USD", converter.toCode)
        assertNull(converter.errorMessage)
    }

    @Test
    fun transfer_writesConvertedAmountToCalculatorAndCloses() = runBlocking {
        val viewModel = viewModel()
        viewModel.onEvent(YekunUiEvent.OpenCurrencyConverter)
        viewModel.await { it.currencyConverter.loaded() }

        viewModel.onEvent(YekunUiEvent.SwapConverterCurrencies)
        viewModel.onEvent(YekunUiEvent.SetConverterAmount("10,5"))
        viewModel.onEvent(YekunUiEvent.TransferConvertedAmount)
        val state = viewModel.await { !it.showCurrencyConverter }

        assertEquals("420,00", state.rawInput)
    }

    @Test
    fun transfer_overCalculatorLimitKeepsSheetOpenWithMessage() = runBlocking {
        val viewModel = viewModel()
        viewModel.onEvent(YekunUiEvent.OpenCurrencyConverter)
        viewModel.await { it.currencyConverter.loaded() }

        viewModel.onEvent(YekunUiEvent.SwapConverterCurrencies)
        viewModel.onEvent(YekunUiEvent.SetConverterAmount("9999999999"))
        viewModel.onEvent(YekunUiEvent.TransferConvertedAmount)
        val state = viewModel.await { it.currencyConverter.transferError != null }

        assertEquals("Tutar hesap makinesi sınırını aşıyor.", state.currencyConverter.transferError)
        assertEquals("", state.rawInput)
        assertEquals(true, state.showCurrencyConverter)
    }

    @Test
    fun transfer_blockedWhenTargetIsNotAppCurrency() = runBlocking {
        val viewModel = viewModel()
        viewModel.onEvent(YekunUiEvent.OpenCurrencyConverter)
        viewModel.await { it.currencyConverter.loaded() }

        viewModel.onEvent(YekunUiEvent.SetConverterAmount("10"))
        viewModel.onEvent(YekunUiEvent.TransferConvertedAmount)
        val state = viewModel.await { it.currencyConverter.transferError != null }

        assertEquals(
            "Tutara aktarmak için hedef birimi ₺ seçin.",
            state.currencyConverter.transferError
        )
        assertEquals("", state.rawInput)
        assertEquals(true, state.showCurrencyConverter)
    }

    @Test
    fun offlineRefresh_keepsLastKnownRates() = runBlocking {
        val viewModel = viewModel()
        viewModel.onEvent(YekunUiEvent.OpenCurrencyConverter)
        val before = viewModel.await { it.currencyConverter.loaded() }.currencyConverter

        online = false
        viewModel.onEvent(YekunUiEvent.RefreshExchangeRates)
        val after = viewModel.await {
            it.currencyConverter.errorMessage != null && !it.currencyConverter.isRefreshing
        }.currencyConverter

        assertEquals(before.rates, after.rates)
        assertEquals(before.fetchedAtMillis, after.fetchedAtMillis)
    }

    private fun CurrencyConverterUiState.loaded() = rates.isNotEmpty() && !isRefreshing

    private suspend fun YekunViewModel.await(predicate: (YekunUiState) -> Boolean): YekunUiState =
        withTimeout(10_000) { state.first { it.isReady && predicate(it) } }

    private fun viewModel(): YekunViewModel {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (!online) throw IOException("ağ yok")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"result":"success","base_code":"TRY","rates":{"TRY":1,"USD":0.025}}"""
                            .toResponseBody()
                    )
                    .build()
            }
            .build()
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
                    exchangeRateRepository = ExchangeRateRepository(context = context, client = client)
                ) as T
            }
        }
        val viewModel = ViewModelProvider(viewModelStore, factory)[YekunViewModel::class.java]
        collector.launch { viewModel.state.collect {} }
        return viewModel
    }
}
