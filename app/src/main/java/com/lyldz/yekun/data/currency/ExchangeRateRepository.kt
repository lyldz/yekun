package com.lyldz.yekun.data.currency

import android.content.Context
import com.lyldz.yekun.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.math.BigDecimal
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val LATEST_RATES_URL = "https://open.er-api.com/v6/latest/TRY"
private const val FALLBACK_RATES_URL = "https://api.exchangerate-api.com/v4/latest/TRY"
private const val BASE_CODE = "TRY"
private const val STALE_AFTER_MILLIS = 12L * 60L * 60L * 1000L

class ExchangeRateException(message: String) : Exception(message)

/** [rates]: 1 TRY karşılığı birim. */
data class ExchangeRates(
    val rates: Map<String, BigDecimal>,
    val fetchedAtMillis: Long
)

/**
 * ExchangeRate-API uç noktaları üzerinden döviz kurları; son başarılı yanıt cihazda önbelleklenir.
 *
 * Birincil uç nokta `GET /v6/latest/TRY`; erişilemez veya geçersiz yanıt verirse
 * aynı sağlayıcının v4 uç noktası `GET /v4/latest/TRY` denenir. API anahtarı,
 * kimlik, çerez veya telemetri gönderilmez.
 */
class ExchangeRateRepository(
    private val context: Context,
    private val preferences: ExchangeRatePreferences = ExchangeRatePreferences(context),
    private val client: OkHttpClient = defaultClient(),
    private val url: String = LATEST_RATES_URL,
    private val fallbackUrl: String = FALLBACK_RATES_URL,
    private val now: () -> Long = System::currentTimeMillis
) {

    /** Önbellek yoksa veya okunamıyorsa `null`. */
    suspend fun cachedRates(): ExchangeRates? {
        val stored = preferences.state.first()
        val ratesJson = stored.ratesJson ?: return null
        return runCatching {
            ExchangeRates(
                rates = parseRates(Json.parseToJsonElement(ratesJson) as JsonObject),
                fetchedAtMillis = stored.fetchedAtMillis
            )
        }.getOrNull()
    }

    /** Kurları ağdan çeker ve önbelleğe yazar. Hata durumunda önbellek değişmez. */
    suspend fun refresh(): Result<ExchangeRates> = try {
        val ratesObject = fetchAvailableRates()
        val rates = ExchangeRates(parseRates(ratesObject), fetchedAtMillis = now())
        preferences.save(ratesObject.toString(), rates.fetchedAtMillis)
        Result.success(rates)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

    private suspend fun fetchAvailableRates(): JsonObject {
        return try {
            validatedRates(fetchBody(url))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            try {
                validatedFallbackRates(fetchBody(fallbackUrl))
            } catch (fallbackError: CancellationException) {
                throw fallbackError
            } catch (fallbackError: Exception) {
                throw error
            }
        }
    }

    /** 12 saatten eski (veya saat geri alındığı için gelecekte görünen) kurlar yenilenir. */
    fun isStale(rates: ExchangeRates?): Boolean {
        if (rates == null) return true
        val age = now() - rates.fetchedAtMillis
        return age < 0L || age > STALE_AFTER_MILLIS
    }

    private suspend fun fetchBody(targetUrl: String): String {
        val request = Request.Builder()
            .url(targetUrl)
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        return withContext(Dispatchers.IO) {
            client.newCall(request).awaitResponse().use { response ->
                if (!response.isSuccessful) {
                    throw ExchangeRateException("Kur bilgisi alınamadı (HTTP ${response.code}).")
                }
                response.body?.string() ?: throw ExchangeRateException("Kur yanıtı boş.")
            }
        }
    }

    private fun validatedRates(body: String): JsonObject {
        val root = Json.parseToJsonElement(body) as? JsonObject
            ?: throw ExchangeRateException("Kur yanıtı geçersiz.")
        if (root.string("result") != "success" || root.string("base_code") != BASE_CODE) {
            throw ExchangeRateException("Kur yanıtı geçersiz.")
        }
        return root["rates"] as? JsonObject
            ?: throw ExchangeRateException("Kur yanıtı geçersiz.")
    }

    /** v4 uç noktası `result`/`base_code` yerine `base` alanı döndürür. */
    private fun validatedFallbackRates(body: String): JsonObject {
        val root = Json.parseToJsonElement(body) as? JsonObject
            ?: throw ExchangeRateException("Kur yanıtı geçersiz.")
        if (root.string("base") != BASE_CODE) {
            throw ExchangeRateException("Kur yanıtı geçersiz.")
        }
        return root["rates"] as? JsonObject
            ?: throw ExchangeRateException("Kur yanıtı geçersiz.")
    }

    /** Sayılar metinlerinden doğrudan [BigDecimal]'e okunur (Double'a uğramaz). */
    private fun parseRates(rates: JsonObject): Map<String, BigDecimal> {
        if (rates.isEmpty()) throw ExchangeRateException("Kur listesi boş.")
        return rates.mapValues { (_, element) ->
            val value = (element as? JsonPrimitive)
                ?.takeUnless { it is JsonNull || it.isString }
                ?.content
                ?.toBigDecimalOrNull()
            if (value == null || value.signum() <= 0) {
                throw ExchangeRateException("Kur değeri geçersiz.")
            }
            value
        }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}

private suspend fun Call.awaitResponse(): Response =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isCancelled) {
                    response.close()
                } else {
                    continuation.resume(response)
                }
            }
        })
    }
