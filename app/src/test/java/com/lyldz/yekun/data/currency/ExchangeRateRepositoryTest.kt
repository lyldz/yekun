package com.lyldz.yekun.data.currency

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExchangeRateRepositoryTest {

    private lateinit var context: Context
    private var now = 1_000_000_000L

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        ExchangeRatePreferences(context).clear()
    }

    @Test
    fun refresh_successReturnsRatesAndWritesCache() = runBlocking {
        val repo = repository { request ->
            assertEquals("https://open.er-api.com/v6/latest/TRY", request.url.toString())
            assertTrue(request.header("User-Agent").orEmpty().startsWith("Yekun-Android/"))
            assertNull(request.header("Cookie"))
            assertNull(request.header("Authorization"))
            response(request, SUCCESS_BODY)
        }

        val result = repo.refresh().getOrThrow()

        assertEquals(BigDecimal("0.0237123456789"), result.rates["USD"])
        assertEquals(now, result.fetchedAtMillis)
        assertEquals(result, repo.cachedRates())
    }

    @Test
    fun cachedRates_isNullWhenNothingStored() = runBlocking {
        assertNull(repository { response(it, SUCCESS_BODY) }.cachedRates())
    }

    @Test
    fun cachedRates_isReadByNewInstance() = runBlocking {
        repository { response(it, SUCCESS_BODY) }.refresh().getOrThrow()

        val cached = repository { throw IOException("ağ yok") }.cachedRates()

        assertEquals(BigDecimal("0.0201"), cached?.rates?.get("EUR"))
        assertEquals(now, cached?.fetchedAtMillis)
    }

    @Test
    fun cachedRates_corruptCacheIsIgnored() = runBlocking {
        ExchangeRatePreferences(context).save("{bozuk", now)

        assertNull(repository { response(it, SUCCESS_BODY) }.cachedRates())
    }

    @Test
    fun refresh_httpErrorReturnsFailure() = runBlocking {
        val result = repository { response(it, SUCCESS_BODY, code = 500) }.refresh()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("HTTP 500"))
    }

    @Test
    fun refresh_primaryFailureFallsBackToV4Endpoint() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val repo = repository { request ->
            requestedUrls += request.url.toString()
            if (request.url.host == "open.er-api.com") {
                throw IOException("TLS handshake failed")
            }
            response(request, V4_SUCCESS_BODY)
        }

        val result = repo.refresh().getOrThrow()

        assertEquals(
            listOf(
                "https://open.er-api.com/v6/latest/TRY",
                "https://api.exchangerate-api.com/v4/latest/TRY"
            ),
            requestedUrls
        )
        assertEquals(BigDecimal("0.0237"), result.rates["USD"])
        assertEquals(now, result.fetchedAtMillis)
        assertEquals(result, repo.cachedRates())
    }

    @Test
    fun refresh_invalidPrimaryPayloadFallsBackToV4Endpoint() = runBlocking {
        val repo = repository { request ->
            if (request.url.host == "open.er-api.com") {
                response(request, "{bozuk")
            } else {
                response(request, V4_SUCCESS_BODY)
            }
        }

        val result = repo.refresh().getOrThrow()

        assertEquals(BigDecimal("0.0237"), result.rates["USD"])
    }

    @Test
    fun refresh_primaryErrorIsReportedWhenFallbackAlsoFails() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val repo = repository { request ->
            requestedUrls += request.url.toString()
            if (request.url.host == "open.er-api.com") {
                response(request, "", code = 503)
            } else {
                response(request, "", code = 500)
            }
        }

        val result = repo.refresh()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("HTTP 503"))
        assertEquals(2, requestedUrls.size)
        assertNull(repo.cachedRates())
    }

    @Test
    fun refresh_invalidFallbackPayloadReturnsFailureAndCacheNothing() = runBlocking {
        val repo = repository { request ->
            if (request.url.host == "open.er-api.com") {
                response(request, SUCCESS_BODY, code = 502)
            } else {
                response(request, """{"base":"USD","rates":{"TRY":1,"USD":0.02}}""")
            }
        }

        val result = repo.refresh()

        assertTrue(result.isFailure)
        assertNull(repo.cachedRates())
    }

    @Test
    fun refresh_invalidPayloadsReturnFailureAndCacheNothing() = runBlocking {
        val bodies = listOf(
            "{bozuk json",
            "[]",
            """{"result":"error","error-type":"unsupported-code"}""",
            """{"result":"success","base_code":"USD","rates":{"TRY":42.1}}""",
            """{"result":"success","base_code":"TRY","rates":{}}""",
            """{"result":"success","base_code":"TRY"}""",
            """{"result":"success","base_code":"TRY","rates":{"USD":0}}""",
            """{"result":"success","base_code":"TRY","rates":{"USD":-1.5}}""",
            """{"result":"success","base_code":"TRY","rates":{"USD":"0.02"}}""",
            """{"result":"success","base_code":"TRY","rates":{"USD":null}}"""
        )
        for (body in bodies) {
            val repo = repository { response(it, body) }
            assertTrue(body, repo.refresh().isFailure)
            assertNull(body, repo.cachedRates())
        }
    }

    @Test
    fun refresh_failureKeepsPreviousCache() = runBlocking {
        val stored = repository { response(it, SUCCESS_BODY) }.refresh().getOrThrow()
        now += 1_000L

        val failing = listOf(
            repository { throw IOException("ağ yok") },
            repository { response(it, "{bozuk") },
            repository { response(it, "", code = 503) }
        )
        for (repo in failing) {
            assertTrue(repo.refresh().isFailure)
            assertEquals(stored, repo.cachedRates())
        }
    }

    @Test
    fun isStale_afterTwelveHours() {
        val repo = repository { response(it, SUCCESS_BODY) }
        val rates = ExchangeRates(mapOf("TRY" to BigDecimal.ONE), fetchedAtMillis = now)
        val twelveHours = 12L * 60L * 60L * 1000L

        assertTrue(repo.isStale(null))
        assertFalse(repo.isStale(rates))
        now += twelveHours
        assertFalse(repo.isStale(rates))
        now += 1L
        assertTrue(repo.isStale(rates))
    }

    @Test
    fun isStale_whenTimestampIsInTheFuture() {
        val repo = repository { response(it, SUCCESS_BODY) }

        assertTrue(repo.isStale(ExchangeRates(emptyMap(), fetchedAtMillis = now + 60_000L)))
    }

    private fun repository(responder: (Request) -> Response): ExchangeRateRepository =
        ExchangeRateRepository(
            context = context,
            client = OkHttpClient.Builder()
                .addInterceptor { chain -> responder(chain.request()) }
                .build(),
            now = { now }
        )

    private fun response(request: Request, body: String, code: Int = 200): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
            .build()

    private companion object {
        val SUCCESS_BODY = """
            {
              "result": "success",
              "base_code": "TRY",
              "time_last_update_unix": 1798156800,
              "time_last_update_utc": "Fri, 25 Dec 2026 00:00:01 +0000",
              "rates": { "TRY": 1, "USD": 0.0237123456789, "EUR": 0.0201 }
            }
        """.trimIndent()

        val V4_SUCCESS_BODY = """
            {
              "provider": "https://www.exchangerate-api.com",
              "base": "TRY",
              "date": "2026-12-25",
              "time_last_updated": 1798156801,
              "rates": { "TRY": 1, "USD": 0.0237, "EUR": 0.0201 }
            }
        """.trimIndent()
    }
}
