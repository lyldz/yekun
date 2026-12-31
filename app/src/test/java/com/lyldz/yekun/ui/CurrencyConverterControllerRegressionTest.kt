package com.lyldz.yekun.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.lyldz.yekun.data.currency.ExchangeRatePreferences
import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.domain.CurrencyOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurrencyConverterControllerRegressionTest {

    private lateinit var context: Context
    private lateinit var scope: CoroutineScope
    private val requests = mutableListOf<String>()

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        ExchangeRatePreferences(context).clear()
        requests.clear()
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun controller(): CurrencyConverterController {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                requests.add(chain.request().url.encodedPath)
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
        val repository = ExchangeRateRepository(
            context = context,
            client = client,
            now = { 1_800_000_000_000L }
        )
        return CurrencyConverterController(
            exchangeRateRepository = repository,
            scope = scope,
            appCurrencyProvider = { CurrencyOption.TRY },
            onTransferRawInput = {},
            emitEffect = {}
        )
    }

    @Test
    fun refreshAfterClose_doesNotStartHiddenNetworkRequestOrMutateHiddenState() = runTest {
        scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val controller = controller()

        controller.open("")
        controller.close()
        controller.refresh()
        advanceUntilIdle()

        val state = controller.state.value
        assertFalse(state.visible)
        assertFalse(state.isRefreshing)
        assertTrue(state.rates.isEmpty())
        assertEquals(0, requests.size)
    }

    @Test
    fun settersAfterClose_areIgnoredWhileHidden() = runTest {
        scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val controller = controller()

        controller.close()
        controller.setAmount("100")
        controller.setFrom("USD")
        controller.setTo("EUR")
        controller.swap()
        advanceUntilIdle()

        assertEquals(CurrencyConverterUiState(), controller.state.value)
    }

    @Test
    fun openThenCloseBeforeFetch_completesLeavesNoStaleState() = runTest {
        scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val controller = controller()

        controller.open("250")
        controller.close()
        advanceUntilIdle()

        assertEquals(CurrencyConverterUiState(), controller.state.value)
    }

    @Test
    fun selectingSameCurrencyOnEitherSide_swapsFromAndToInsteadOfMatching() = runTest {
        scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val controller = controller()

        controller.open("100")
        advanceUntilIdle()
        // Default: TRY -> USD
        assertEquals("TRY", controller.state.value.fromCode)
        assertEquals("USD", controller.state.value.toCode)

        controller.setFrom("USD")
        assertEquals("USD", controller.state.value.fromCode)
        assertEquals("TRY", controller.state.value.toCode)

        controller.setTo("USD")
        assertEquals("TRY", controller.state.value.fromCode)
        assertEquals("USD", controller.state.value.toCode)
    }
}
