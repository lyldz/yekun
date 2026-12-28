package com.lyldz.yekun.data.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * K-10 (URL/yönlendirme allowlist), K-11 (boyut + APK kimlik ön kontrolü) ve
 * K-12 (iptal/retry yarışı, tekil `.part`, eşzamanlı indirme) sağlamlaştırma
 * testleri. Sahte APK baytları kullanılan indirme testlerinde permissive bir
 * `apkVerifier` enjekte edilir; varsayılan doğrulayıcı ayrı test edilir.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateRepositoryHardeningTest {

    private lateinit var context: Context
    private lateinit var updatesDir: File

    private val targetApk: File
        get() = File(updatesDir, "yekun-v100.03-release.apk")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        updatesDir = File(context.cacheDir, "update-hardening-${System.nanoTime()}")
        updatesDir.mkdirs()
    }

    @After
    fun tearDown() {
        updatesDir.deleteRecursively()
    }

    // --- K-10: URL allowlist ---

    @Test
    fun downloadApk_rejectsEvilAssetHostWithoutNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(
            apkBytes = apkBytes,
            apkUrl = "https://evil.example/yekun-v100.03-release.apk"
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("izin"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsEvilShaAssetHostWithoutNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(
            apkBytes = apkBytes,
            shaUrl = "https://evil.example/yekun-v100.03-release.apk.sha256"
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("izin"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsHttpAssetUrlWithoutNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(
            apkBytes = apkBytes,
            apkUrl = "http://github.com/lyldz/yekun/releases/download/v100.03/" +
                "yekun-v100.03-release.apk"
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("izin"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsWrongAssetFileNameInUrlWithoutNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(
            apkBytes = apkBytes,
            apkUrl = "https://github.com/lyldz/yekun/releases/download/v100.03/yanlis-ad.apk"
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("uyuşmuyor"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsWrongAssetNameWithoutNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(apkBytes = apkBytes, apkAssetName = "yanlis-ad.apk")

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("APK dosyası"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsRedirectChainFromGitHubToEvilHost() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val shaHex = sha256Hex(apkBytes)
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            val path = request.url.encodedPath
            when {
                request.url.host == "github.com" && path.endsWith(".sha256") ->
                    response(
                        request,
                        200,
                        "$shaHex  yekun-v100.03-release.apk\n".toResponseBody(TEXT)
                    )
                request.url.host == "github.com" && path.endsWith(".apk") ->
                    response(
                        request,
                        302,
                        headers = mapOf(
                            "Location" to
                                "https://release-assets.githubusercontent.com/" +
                                "github-production-release-asset/abc?sig=xyz"
                        )
                    )
                request.url.host == "release-assets.githubusercontent.com" ->
                    response(
                        request,
                        302,
                        headers = mapOf(
                            "Location" to "https://evil.example/malware.apk"
                        )
                    )
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("yönlendirme"))
        assertTrue(
            requestedUrls.any {
                it.startsWith("https://release-assets.githubusercontent.com/")
            }
        )
        assertTrue(requestedUrls.none { it.contains("evil.example") })
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_followsAllowedRedirectToReleaseAssetsHost() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val shaHex = sha256Hex(apkBytes)
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            val path = request.url.encodedPath
            when {
                request.url.host == "github.com" && path.endsWith(".sha256") ->
                    response(
                        request,
                        200,
                        "$shaHex  yekun-v100.03-release.apk\n".toResponseBody(TEXT)
                    )
                request.url.host == "github.com" && path.endsWith(".apk") ->
                    response(
                        request,
                        302,
                        headers = mapOf(
                            "Location" to
                                "https://release-assets.githubusercontent.com/" +
                                "github-production-release-asset/abc?sig=xyz"
                        )
                    )
                request.url.host == "release-assets.githubusercontent.com" ->
                    response(request, 200, apkBytes.toResponseBody(OCTET_STREAM))
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().readBytes().contentEquals(apkBytes))
        assertTrue(
            requestedUrls.any {
                it.startsWith("https://release-assets.githubusercontent.com/")
            }
        )
        assertTrue(updatesDir.listFiles().orEmpty().none { it.name.contains(".part") })
    }

    @Test
    fun downloadApk_rejectsTooManyRedirects() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val shaHex = sha256Hex(apkBytes)
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = mockClient({ request ->
            val path = request.url.encodedPath
            when {
                request.url.host == "github.com" && path.endsWith(".sha256") ->
                    response(
                        request,
                        200,
                        "$shaHex  yekun-v100.03-release.apk\n".toResponseBody(TEXT)
                    )
                request.url.host == "github.com" && path.endsWith(".apk") -> {
                    apkRequests.incrementAndGet()
                    response(
                        request,
                        302,
                        headers = mapOf(
                            "Location" to githubMediaUrl(
                                "v100.03",
                                "yekun-v100.03-release.apk"
                            )
                        )
                    )
                }
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("yönlendirme"))
        assertEquals(5, apkRequests.get())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsRedirectFromShaToEvilHost() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = mockClient({ request ->
            val path = request.url.encodedPath
            when {
                request.url.host == "github.com" && path.endsWith(".sha256") ->
                    response(
                        request,
                        302,
                        headers = mapOf("Location" to "https://evil.example/sha256")
                    )
                request.url.host == "github.com" && path.endsWith(".apk") -> {
                    apkRequests.incrementAndGet()
                    response(request, 200, apkBytes.toResponseBody(OCTET_STREAM))
                }
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("yönlendirme"))
        assertEquals(0, apkRequests.get())
        assertTrue(requestedUrls.none { it.contains("evil.example") })
        assertNoDownloadArtifacts()
    }

    // --- K-11: boyut sınırları ---

    @Test
    fun downloadApk_rejectsApiSizeAboveMaxBeforeNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(apkBytes = apkBytes, apkSizeBytes = MAX_APK_BYTES + 1L)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("boyut"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsShaSizeAboveMaxBeforeNetwork() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val requestedUrls = newRequestLog()
        val client = mockClient({ request -> response(request, 500) }, requestedUrls)
        val release = release(
            apkBytes = apkBytes,
            shaSizeBytes = MAX_SHA256_RESPONSE_BYTES + 1L
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("boyut"))
        assertTrue(requestedUrls.isEmpty())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsStreamExceedingMaxApkBytesAndDeletesPartial() = runBlocking {
        val apkBytes = ByteArray(32) { it.toByte() }
        val release = release(apkBytes = apkBytes, apkSizeBytes = 0L)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            apkBody = { chunkedBody(apkBytes, chunkSize = 4) },
            onApkRequest = { apkRequests.incrementAndGet() }
        )

        val result = repository(client, maxApkBytes = 16L).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("boyut"))
        assertEquals(1, apkRequests.get())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsContentLengthAboveMaxApkBytes() = runBlocking {
        val apkBytes = ByteArray(32) { it.toByte() }
        val release = release(apkBytes = apkBytes, apkSizeBytes = 0L)
        val requestedUrls = newRequestLog()
        val client = downloadClient(apkBytes = apkBytes, requestedUrls = requestedUrls)

        val result = repository(client, maxApkBytes = 16L).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("boyut"))
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_failsWhenStreamExceedsExpectedSize() = runBlocking {
        val apkBytes = ByteArray(32) { it.toByte() }
        val release = release(apkBytes = apkBytes, apkSizeBytes = 24L)
        val requestedUrls = newRequestLog()
        val client = downloadClient(apkBytes = apkBytes, requestedUrls = requestedUrls)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("uyuşmuyor"))
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_failsWhenStreamIsShorterThanExpectedSize() = runBlocking {
        val apkBytes = ByteArray(32) { it.toByte() }
        val release = release(apkBytes = apkBytes, apkSizeBytes = 40L)
        val requestedUrls = newRequestLog()
        val client = downloadClient(apkBytes = apkBytes, requestedUrls = requestedUrls)

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("uyuşmuyor"))
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsOversizedSha256Response() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val bigSha = ByteArray((MAX_SHA256_RESPONSE_BYTES + 1L).toInt()) { 'a'.code.toByte() }
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            shaBody = { chunkedBody(bigSha) },
            onApkRequest = { apkRequests.incrementAndGet() }
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("boyut"))
        assertEquals(0, apkRequests.get())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsMalformedSha256Response() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            shaBody = { "not-a-valid-digest  yekun-v100.03-release.apk\n".toResponseBody(TEXT) },
            onApkRequest = { apkRequests.incrementAndGet() }
        )

        val result = repository(client).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("geçersiz"))
        assertEquals(0, apkRequests.get())
        assertNoDownloadArtifacts()
    }

    @Test
    fun checkForUpdate_rejectsOversizedApiResponse() = runBlocking {
        val requestedUrls = newRequestLog()
        val oversized = chunkedBody(
            ByteArray((MAX_TEXT_RESPONSE_BYTES + 1L).toInt()) { 'a'.code.toByte() }
        )
        val client = mockClient({ request ->
            when {
                request.url.host == "api.github.com" -> response(request, 200, oversized)
                request.url.encodedPath.endsWith("/releases/latest") ->
                    response(request, 500, "error".toResponseBody(TEXT))
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).checkForUpdate()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("boyut"))
    }

    @Test
    fun downloadApk_rejectsInsufficientStorageForFallbackUnknownSize() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes, apkSizeBytes = 0L)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            onApkRequest = { apkRequests.incrementAndGet() }
        )

        val result = repository(client, usableSpaceBytes = { 1024L }).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("depolama"))
        assertEquals(0, apkRequests.get())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_rejectsInsufficientStorageForKnownSize() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            onApkRequest = { apkRequests.incrementAndGet() }
        )

        val result = repository(client, usableSpaceBytes = { 1024L }).downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("depolama"))
        assertEquals(0, apkRequests.get())
        assertNoDownloadArtifacts()
    }

    // --- K-11: APK kimlik ön kontrolü ---

    @Test
    fun downloadApk_defaultVerifierRejectsFakeApk() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val client = downloadClient(apkBytes = apkBytes, requestedUrls = requestedUrls)
        val repo = UpdateRepository(
            context = context,
            preferences = UpdatePreferences(context),
            apiClient = client,
            downloadClient = client,
            currentVersionName = "100.02",
            updatesDir = updatesDir
        )

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("APK"))
        assertFalse(targetApk.exists())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_runsVerifierOnVerifiedTarget() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val client = downloadClient(apkBytes = apkBytes, requestedUrls = requestedUrls)
        var verifiedName: String? = null
        var verifiedBytes: ByteArray? = null
        val repo = repository(client, apkVerifier = { file ->
            verifiedName = file.name
            verifiedBytes = file.readBytes()
            Result.success(Unit)
        })

        val result = repo.downloadApk(release)

        assertTrue(result.isSuccess)
        assertEquals("yekun-v100.03-release.apk", verifiedName)
        assertTrue(verifiedBytes!!.contentEquals(apkBytes))
        assertTrue(targetApk.exists())
        assertTrue(targetApk.readBytes().contentEquals(apkBytes))
    }

    @Test
    fun downloadApk_customVerifierFailureDeletesTarget() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val client = downloadClient(apkBytes = apkBytes, requestedUrls = requestedUrls)
        var verifiedFile: File? = null
        var verifiedBytes: ByteArray? = null
        val repo = repository(client, apkVerifier = { file ->
            verifiedFile = file
            verifiedBytes = file.readBytes()
            Result.failure(
                UpdateException("İndirilen APK imzası kurulu uygulamayla uyuşmuyor.")
            )
        })

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("imza"))
        assertTrue(verifiedBytes!!.contentEquals(apkBytes))
        assertFalse(verifiedFile!!.exists())
        assertFalse(targetApk.exists())
        assertNoDownloadArtifacts()
    }

    @Test
    fun downloadApk_reusedApkIsReverifiedAndRejectedTargetRemoved() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        targetApk.writeBytes(apkBytes)
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            onApkRequest = { apkRequests.incrementAndGet() }
        )
        var verifierCalled = false
        val repo = repository(client, apkVerifier = {
            verifierCalled = true
            Result.failure(
                UpdateException("İndirilen APK imzası kurulu uygulamayla uyuşmuyor.")
            )
        })

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("imza"))
        assertTrue(verifierCalled)
        assertEquals(0, apkRequests.get())
        assertFalse(targetApk.exists())
        assertNoDownloadArtifacts()
    }

    // --- K-12: eşzamanlılık / iptal+retry ---

    @Test
    fun concurrentDownloadApkCallsAreSerializedAndConsistent() = runBlocking {
        val apkBytes = "fake-apk-binary-content-for-concurrency".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            apkBody = { slowBody(apkBytes, chunkSize = 4, delayMillis = 50L) },
            onApkRequest = { apkRequests.incrementAndGet() }
        )
        val repo = repository(client)

        val results = withTimeout(20_000) {
            coroutineScope {
                val first = async(Dispatchers.Default) { repo.downloadApk(release) }
                val second = async(Dispatchers.Default) { repo.downloadApk(release) }
                listOf(first.await(), second.await())
            }
        }

        assertTrue(results.all { it.isSuccess })
        val files = results.map { it.getOrThrow() }
        assertEquals(files[0].absolutePath, files[1].absolutePath)
        assertTrue(files[0].readBytes().contentEquals(apkBytes))
        assertEquals(1, apkRequests.get())
        assertTrue(updatesDir.listFiles().orEmpty().none { it.name.contains(".part") })
    }

    @Test
    fun concurrentDownloadsForDifferentReleasesKeepSeparateTargetsIntact() = runBlocking {
        val bytesA = "fake-apk-binary-content-version-a".toByteArray()
        val bytesB = "fake-apk-binary-content-version-b".toByteArray()
        val shaA = sha256Hex(bytesA)
        val shaB = sha256Hex(bytesB)
        val releaseA = release(apkBytes = bytesA, tag = "v100.03")
        val releaseB = release(apkBytes = bytesB, tag = "v100.04")
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            val path = request.url.encodedPath
            val isB = path.contains("v100.04")
            val bytes = if (isB) bytesB else bytesA
            val sha = if (isB) shaB else shaA
            val tag = if (isB) "v100.04" else "v100.03"
            when {
                path.endsWith(".sha256") -> response(
                    request,
                    200,
                    "$sha  yekun-$tag-release.apk\n".toResponseBody(TEXT)
                )
                path.endsWith(".apk") -> response(
                    request,
                    200,
                    slowBody(bytes, chunkSize = 4, delayMillis = 40L)
                )
                else -> response(request, 404)
            }
        }, requestedUrls)
        val repo = repository(client)

        val results = withTimeout(20_000) {
            coroutineScope {
                val first = async(Dispatchers.Default) { repo.downloadApk(releaseA) }
                val second = async(Dispatchers.Default) { repo.downloadApk(releaseB) }
                listOf(first.await(), second.await())
            }
        }

        assertTrue(results.all { it.isSuccess })
        val targetA = File(updatesDir, "yekun-v100.03-release.apk")
        val targetB = File(updatesDir, "yekun-v100.04-release.apk")
        assertTrue(targetA.readBytes().contentEquals(bytesA))
        assertTrue(targetB.readBytes().contentEquals(bytesB))
        assertTrue(updatesDir.listFiles().orEmpty().none { it.name.contains(".part") })
    }

    @Test
    fun downloadUsesUniquePartFileNameAndCleansItUp() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val releaseGate = CountDownLatch(1)
        val requestedUrls = newRequestLog()
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            apkBody = { gatedBody(apkBytes, releaseGate) }
        )
        val repo = repository(client)
        val job = async(Dispatchers.Default) { repo.downloadApk(release) }
        try {
            val partName = withTimeout(5_000) {
                var found: String? = null
                while (found == null) {
                    found = updatesDir.listFiles().orEmpty()
                        .firstOrNull { it.name.contains(".part-") }
                        ?.name
                    if (found == null) delay(10)
                }
                found
            }
            assertTrue(
                "Beklenmeyen geçici dosya adı: $partName",
                Regex("^yekun-v100\\.03-release\\.apk\\.part-[0-9a-f-]{36}$").matches(partName)
            )
            releaseGate.countDown()
            val result = withTimeout(10_000) { job.await() }
            assertTrue(result.isSuccess)
            assertFalse(File(updatesDir, partName).exists())
            assertTrue(updatesDir.listFiles().orEmpty().none { it.name.contains(".part") })
        } finally {
            releaseGate.countDown()
        }
    }

    @Test
    fun canceledDownloadDoesNotDeleteRetryTarget() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = release(apkBytes = apkBytes)
        val requestedUrls = newRequestLog()
        val apkRequests = AtomicInteger(0)
        val client = downloadClient(
            apkBytes = apkBytes,
            requestedUrls = requestedUrls,
            apkBody = { slowBody(apkBytes, chunkSize = 4, delayMillis = 40L) },
            onApkRequest = { apkRequests.incrementAndGet() }
        )
        val repo = repository(client)
        val firstResult = CompletableDeferred<Result<File>>()
        val firstJob = launch(Dispatchers.Default) {
            firstResult.complete(repo.downloadApk(release))
        }
        try {
            withTimeout(5_000) {
                while (updatesDir.listFiles().orEmpty().none { it.name.contains(".part-") }) {
                    delay(10)
                }
            }
            firstJob.cancel()
            val retry = async(Dispatchers.Default) { repo.downloadApk(release) }
            val retryResult = withTimeout(15_000) { retry.await() }
            firstJob.join()
            val first = withTimeout(5_000) { firstResult.await() }

            assertTrue(first.isFailure)
            assertTrue(retryResult.isSuccess)
            assertTrue(targetApk.exists())
            assertTrue(targetApk.readBytes().contentEquals(apkBytes))
            assertEquals(2, apkRequests.get())
            assertTrue(updatesDir.listFiles().orEmpty().none { it.name.contains(".part") })
        } finally {
            firstJob.cancel()
        }
    }

    @Test
    fun checkForUpdateDoesNotDeleteActiveDownload() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val shaHex = sha256Hex(apkBytes)
        val release = release(apkBytes = apkBytes)
        val apkUrl = githubMediaUrl("v100.03", "yekun-v100.03-release.apk")
        val shaUrl = githubMediaUrl("v100.03", "yekun-v100.03-release.apk.sha256")
        val requestedUrls = newRequestLog()
        val releaseGate = CountDownLatch(1)
        val client = mockClient({ request ->
            val path = request.url.encodedPath
            when {
                request.url.host == "api.github.com" -> response(
                    request,
                    200,
                    releaseJson("v100.03", apkUrl, shaUrl).toResponseBody(JSON)
                )
                path.endsWith(".sha256") -> response(
                    request,
                    200,
                    "$shaHex  yekun-v100.03-release.apk\n".toResponseBody(TEXT)
                )
                path.endsWith(".apk") -> response(request, 200, gatedBody(apkBytes, releaseGate))
                else -> response(request, 404)
            }
        }, requestedUrls)
        val repo = repository(client)
        val download = async(Dispatchers.Default) { repo.downloadApk(release) }
        try {
            withTimeout(5_000) {
                while (updatesDir.listFiles().orEmpty().none { it.name.contains(".part-") }) {
                    delay(10)
                }
            }
            val partFile = updatesDir.listFiles().orEmpty()
                .first { it.name.contains(".part-") }

            val checkResult = repo.checkForUpdate()

            assertTrue(checkResult.isSuccess)
            assertEquals("v100.03", checkResult.getOrNull()?.tagName)
            assertTrue(partFile.exists())
            assertFalse(targetApk.exists())

            releaseGate.countDown()
            val downloadResult = withTimeout(15_000) { download.await() }

            assertTrue(downloadResult.isSuccess)
            assertTrue(downloadResult.getOrThrow().readBytes().contentEquals(apkBytes))
            assertFalse(partFile.exists())
            assertTrue(updatesDir.listFiles().orEmpty().none { it.name.contains(".part") })
        } finally {
            releaseGate.countDown()
        }
    }

    // --- K-10: web fallback yönlendirme doğrulaması ---

    @Test
    fun checkForUpdate_webFallbackRejectsRedirectToEvilHost() = runBlocking {
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            when {
                request.url.host == "api.github.com" ->
                    response(request, 503, """{"message":"rate limit"}""".toResponseBody(JSON))
                request.url.encodedPath.endsWith("/releases/latest") -> response(
                    request,
                    302,
                    headers = mapOf(
                        "Location" to "https://evil.example/lyldz/yekun/releases/tag/v100.03"
                    )
                )
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).checkForUpdate()

        assertTrue(result.isFailure)
        assertTrue(requestedUrls.any { it == "https://github.com/lyldz/yekun/releases/latest" })
        assertTrue(requestedUrls.none { it.contains("evil.example") })
    }

    @Test
    fun checkForUpdate_webFallbackRejectsNonRedirectLatestPage() = runBlocking {
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            when {
                request.url.host == "api.github.com" ->
                    response(request, 503, """{"message":"rate limit"}""".toResponseBody(JSON))
                request.url.encodedPath.endsWith("/releases/latest") ->
                    response(request, 200, "<html></html>".toResponseBody(HTML))
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).checkForUpdate()

        assertTrue(result.isFailure)
        assertTrue(
            requestedUrls.any {
                it == "https://github.com/lyldz/yekun/releases/latest"
            }
        )
        assertTrue(requestedUrls.none { it.contains("/releases/tag/") })
    }

    @Test
    fun checkForUpdate_webFallbackRejectsEvilFinalRequestUrl() = runBlocking {
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            when {
                request.url.host == "api.github.com" ->
                    response(request, 503, """{"message":"rate limit"}""".toResponseBody(JSON))
                request.url.encodedPath.endsWith("/releases/latest") -> {
                    val evilRequest = request.newBuilder()
                        .url("https://evil.example/tag/v100.03")
                        .build()
                    Response.Builder()
                        .request(evilRequest)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("<html></html>".toResponseBody(HTML))
                        .build()
                }
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).checkForUpdate()

        assertTrue(result.isFailure)
        assertTrue(requestedUrls.none { it.contains("evil.example") })
    }

    @Test
    fun checkForUpdate_rejectsApiRedirectToEvilHost() = runBlocking {
        val requestedUrls = newRequestLog()
        val client = mockClient({ request ->
            when {
                request.url.host == "api.github.com" -> response(
                    request,
                    302,
                    headers = mapOf("Location" to "https://evil.example/releases.json")
                )
                request.url.encodedPath.endsWith("/releases/latest") ->
                    response(request, 500, "error".toResponseBody(TEXT))
                else -> response(request, 404)
            }
        }, requestedUrls)

        val result = repository(client).checkForUpdate()

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(message.contains("yönlendirme") || message.contains("izin"))
        assertTrue(requestedUrls.none { it.contains("evil.example") })
    }

    // --- yardımcılar ---

    private fun assertNoDownloadArtifacts() {
        val names = updatesDir.listFiles().orEmpty().map { it.name }
        assertTrue(
            "Beklenmeyen indirme artıkları: $names",
            names.none { it.endsWith(".apk") || it.contains(".part") }
        )
    }

    private fun newRequestLog(): MutableList<String> = CopyOnWriteArrayList()

    private fun mockClient(
        responder: (Request) -> Response,
        requestedUrls: MutableList<String>
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            requestedUrls += request.url.toString()
            responder(request)
        }
        .build()

    private fun response(
        request: Request,
        code: Int,
        body: ResponseBody = "".toResponseBody(TEXT),
        headers: Map<String, String> = emptyMap()
    ): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code in 200..299) "OK" else "Error")
        .apply { headers.forEach { (name, value) -> header(name, value) } }
        .body(body)
        .build()

    private fun downloadClient(
        apkBytes: ByteArray,
        requestedUrls: MutableList<String>,
        apkBody: () -> ResponseBody = { apkBytes.toResponseBody(OCTET_STREAM) },
        shaBody: (String) -> ResponseBody = { sha ->
            "$sha  yekun-v100.03-release.apk\n".toResponseBody(TEXT)
        },
        onApkRequest: () -> Unit = {}
    ): OkHttpClient {
        val shaHex = sha256Hex(apkBytes)
        return mockClient({ request ->
            val path = request.url.encodedPath
            when {
                path.endsWith(".sha256") -> response(request, 200, shaBody(shaHex))
                path.endsWith(".apk") -> {
                    onApkRequest()
                    response(request, 200, apkBody())
                }
                else -> response(request, 404)
            }
        }, requestedUrls)
    }

    private fun repository(
        client: OkHttpClient,
        apkVerifier: (File) -> Result<Unit> = { Result.success(Unit) },
        maxApkBytes: Long = MAX_APK_BYTES,
        usableSpaceBytes: (File) -> Long = { dir -> dir.usableSpace },
        currentVersionName: String = "100.02"
    ): UpdateRepository = UpdateRepository(
        context = context,
        preferences = UpdatePreferences(context),
        apiClient = client,
        downloadClient = client,
        currentVersionName = currentVersionName,
        updatesDir = updatesDir,
        apkVerifier = apkVerifier,
        maxApkBytes = maxApkBytes,
        usableSpaceBytes = usableSpaceBytes
    )

    private fun release(
        apkBytes: ByteArray,
        tag: String = "v100.03",
        apkAssetName: String = "yekun-$tag-release.apk",
        shaAssetName: String = "yekun-$tag-release.apk.sha256",
        apkUrl: String = githubMediaUrl(tag, apkAssetName),
        shaUrl: String = githubMediaUrl(tag, shaAssetName),
        apkSizeBytes: Long = apkBytes.size.toLong(),
        shaSizeBytes: Long = 80L
    ): LatestRelease = LatestRelease(
        tagName = tag,
        version = AppVersion.parse(tag)!!,
        releaseNotes = "notes",
        publishedAt = null,
        assets = listOf(
            ReleaseAsset(name = apkAssetName, downloadUrl = apkUrl, sizeBytes = apkSizeBytes),
            ReleaseAsset(name = shaAssetName, downloadUrl = shaUrl, sizeBytes = shaSizeBytes)
        )
    )

    private fun githubMediaUrl(tag: String, fileName: String): String =
        "https://github.com/lyldz/yekun/releases/download/$tag/$fileName"

    private fun releaseJson(tag: String, apkUrl: String, shaUrl: String): String =
        """
        {
          "tag_name": "$tag",
          "body": "notes",
          "draft": false,
          "prerelease": false,
          "assets": [
            {"name": "yekun-$tag-release.apk", "browser_download_url": "$apkUrl", "size": 1234},
            {"name": "yekun-$tag-release.apk.sha256", "browser_download_url": "$shaUrl", "size": 80}
          ]
        }
        """.trimIndent()

    private fun slowBody(
        bytes: ByteArray,
        chunkSize: Int = 8,
        delayMillis: Long = 40L
    ): ResponseBody = object : ResponseBody() {
        override fun contentType(): MediaType? = OCTET_STREAM
        override fun contentLength(): Long = bytes.size.toLong()
        override fun source(): BufferedSource {
            val delegate = Buffer().write(bytes)
            val slowSource = object : Source {
                override fun read(sink: Buffer, byteCount: Long): Long {
                    if (delayMillis > 0L) Thread.sleep(delayMillis)
                    return delegate.read(sink, minOf(byteCount, chunkSize.toLong()))
                }

                override fun timeout(): Timeout = Timeout.NONE
                override fun close() {
                    delegate.close()
                }
            }
            return slowSource.buffer()
        }
    }

    private fun chunkedBody(
        bytes: ByteArray,
        chunkSize: Int = 16
    ): ResponseBody = object : ResponseBody() {
        override fun contentType(): MediaType? = OCTET_STREAM
        override fun contentLength(): Long = -1L
        override fun source(): BufferedSource {
            val delegate = Buffer().write(bytes)
            val chunkedSource = object : Source {
                override fun read(sink: Buffer, byteCount: Long): Long =
                    delegate.read(sink, minOf(byteCount, chunkSize.toLong()))

                override fun timeout(): Timeout = Timeout.NONE
                override fun close() {
                    delegate.close()
                }
            }
            return chunkedSource.buffer()
        }
    }

    private fun gatedBody(bytes: ByteArray, gate: CountDownLatch): ResponseBody =
        object : ResponseBody() {
            override fun contentType(): MediaType? = OCTET_STREAM
            override fun contentLength(): Long = bytes.size.toLong()
            override fun source(): BufferedSource {
                val delegate = Buffer().write(bytes)
                val gatedSource = object : Source {
                    override fun read(sink: Buffer, byteCount: Long): Long {
                        gate.await(10, TimeUnit.SECONDS)
                        return delegate.read(sink, byteCount)
                    }

                    override fun timeout(): Timeout = Timeout.NONE
                    override fun close() {
                        delegate.close()
                    }
                }
                return gatedSource.buffer()
            }
        }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        val TEXT = "text/plain; charset=utf-8".toMediaType()
        val HTML = "text/html; charset=utf-8".toMediaType()
        val OCTET_STREAM = "application/octet-stream".toMediaType()
    }
}
