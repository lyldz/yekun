package com.lyldz.yekun.data.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateRepositoryTest {

    private lateinit var context: Context
    private lateinit var updatesDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        updatesDir = File(context.cacheDir, "update-test-${System.nanoTime()}")
        updatesDir.mkdirs()
    }

    @After
    fun tearDown() {
        updatesDir.deleteRecursively()
    }

    @Test
    fun checkForUpdate_newerReleaseIsReturnedAndLastCheckedStored() = runBlocking {
        val repo = repositoryWithApi { request ->
            assertTrue(request.url.toString().endsWith("/releases/latest"))
            jsonResponse(request, releaseJson(tag = "v100.03"))
        }

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        val release = result.getOrNull()
        assertNotNull(release)
        assertEquals("100.03", release!!.versionName)
        assertEquals(10003, release.versionCode)

        val prefs = repo.preferencesState.first()
        assertTrue(prefs.lastCheckedAtMillis > 0L)
        assertEquals(10003, prefs.lastSeenVersionCode)
    }

    @Test
    fun checkForUpdate_sameVersionIsUpToDate() = runBlocking {
        val repo = repositoryWithApi { request -> jsonResponse(request, releaseJson(tag = "v100.02")) }

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        assertEquals(null, result.getOrNull())
    }

    @Test
    fun checkForUpdate_prereleaseAndDraftAreIgnored() = runBlocking {
        for (body in listOf(
            releaseJson(tag = "v100.03", prerelease = true),
            releaseJson(tag = "v100.03", draft = true)
        )) {
            val repo = repositoryWithApi { request -> jsonResponse(request, body) }
            val result = repo.checkForUpdate()
            assertTrue(result.isSuccess)
            assertEquals(null, result.getOrNull())
        }
    }

    @Test
    fun checkForUpdate_httpRateLimitReturnsFailureNotCrash() = runBlocking {
        val repo = repositoryWithApi { request ->
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(403)
                .message("rate limit")
                .header("X-RateLimit-Remaining", "0")
                .body("""{"message":"API rate limit exceeded"}""".toResponseBody(JSON))
                .build()
        }

        val result = repo.checkForUpdate()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("HTTP 403"))
    }

    @Test
    fun checkForUpdate_malformedJsonReturnsFailure() = runBlocking {
        val repo = repositoryWithApi { request -> jsonResponse(request, "{not valid json") }

        val result = repo.checkForUpdate()

        assertTrue(result.isFailure)
    }

    @Test
    fun checkForUpdate_restApiFailureFallsBackToWebLatestAndAtom() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val repo = repositoryWithFallbackWeb(
            apiStatus = 503,
            latestTag = "v100.03",
            requestedUrls = requestedUrls
        )

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        val release = result.getOrThrow()
        assertNotNull(release)
        assertEquals("v100.03", release!!.tagName)
        assertEquals("100.03", release.versionName)
        assertEquals("What's Changed\n\n• Add updater", release.releaseNotes)
        assertEquals(
            "https://github.com/lyldz/yekun/releases/download/v100.03/yekun-v100.03-release.apk",
            release.apkAsset?.downloadUrl
        )
        assertEquals(
            "https://github.com/lyldz/yekun/releases/download/v100.03/yekun-v100.03-release.apk.sha256",
            release.sha256Asset?.downloadUrl
        )
        assertEquals(0L, release.apkSizeBytes)
        assertNull(release.publishedAt)
        val prefs = repo.preferencesState.first()
        assertTrue(prefs.lastCheckedAtMillis > 0L)
        assertEquals(10003, prefs.lastSeenVersionCode)
        assertTrue(requestedUrls.any { it.startsWith("https://api.github.com/") })
        assertTrue(requestedUrls.any { it.endsWith("/releases.atom") })
    }

    @Test
    fun checkForUpdate_malformedApiJsonFallsBackToWeb() = runBlocking {
        val repo = repositoryWithFallbackWeb(
            apiStatus = 200,
            apiBody = "{not valid json",
            latestTag = "v100.03"
        )

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        assertEquals("v100.03", result.getOrThrow()?.tagName)
    }

    @Test
    fun checkForUpdate_webFallbackSameTagIsUpToDateAndSkipsAtom() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val repo = repositoryWithFallbackWeb(
            apiStatus = 503,
            latestTag = "v100.02",
            requestedUrls = requestedUrls
        )

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow())
        assertTrue(requestedUrls.none { it.endsWith("/releases.atom") })
    }

    @Test
    fun checkForUpdate_webFallbackStillReturnsReleaseWhenAtomFails() = runBlocking {
        val repo = repositoryWithFallbackWeb(
            apiStatus = 503,
            latestTag = "v100.03",
            atomStatus = 500
        )

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        val release = result.getOrThrow()
        assertNotNull(release)
        assertEquals("v100.03", release!!.tagName)
        assertEquals("", release.releaseNotes)
        assertNotNull(release.apkAsset)
    }

    @Test
    fun checkForUpdate_primaryApiErrorIsReportedWhenFallbackAlsoFails() = runBlocking {
        val repo = repositoryWithFallbackWeb(
            apiStatus = 503,
            latestTag = "v100.03",
            webLatestStatus = 500
        )

        val result = repo.checkForUpdate()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("HTTP 503"))
    }

    @Test
    fun checkForUpdate_cleansStaleApksButKeepsOfferedRelease() = runBlocking {
        val keep = File(updatesDir, "yekun-v100.03-release.apk").apply { writeText("current") }
        val stale = File(updatesDir, "yekun-v100.02-release.apk").apply { writeText("old") }
        val partial = File(updatesDir, "yekun-v100.03-release.apk.part").apply { writeText("part") }
        val repo = repositoryWithApi { request ->
            jsonResponse(request, releaseJson(tag = "v100.03"))
        }

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        assertTrue(keep.exists())
        assertFalse(stale.exists())
        assertFalse(partial.exists())
    }

    @Test
    fun checkForUpdate_upToDateRemovesDownloadedApks() = runBlocking {
        val downloaded = File(updatesDir, "yekun-v100.02-release.apk").apply { writeText("old") }
        val repo = repositoryWithApi { request ->
            jsonResponse(request, releaseJson(tag = "v100.02"))
        }

        val result = repo.checkForUpdate()

        assertTrue(result.isSuccess)
        assertEquals(null, result.getOrNull())
        assertFalse(downloaded.exists())
    }

    @Test
    fun downloadApk_downloadsAndVerifiesSha256() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = releaseFor(apkBytes)
        val progressCalls = AtomicInteger(0)
        val repo = repositoryForDownload(release, apkBytes)

        val result = repo.downloadApk(
            release = release,
            onProgress = { _, _ -> progressCalls.incrementAndGet() }
        )

        assertTrue(result.isSuccess)
        val file = result.getOrThrow()
        assertEquals("yekun-v100.03-release.apk", file.name)
        assertTrue(file.exists())
        assertTrue(file.readBytes().contentEquals(apkBytes))
        assertTrue(progressCalls.get() > 0)
        assertTrue(updatesDir.listFiles().orEmpty().none { it.name.endsWith(".part") })
    }

    @Test
    fun downloadApk_reusesExistingVerifiedApkWithoutDownloadingAgain() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = releaseFor(apkBytes)
        val apkRequests = AtomicInteger(0)
        val repo = repositoryForDownload(release, apkBytes, apkRequests = apkRequests)

        val first = repo.downloadApk(release).getOrThrow()
        val firstModified = first.lastModified()
        val second = repo.downloadApk(release).getOrThrow()

        assertEquals(first.absolutePath, second.absolutePath)
        assertEquals(firstModified, second.lastModified())
        assertEquals(1, apkRequests.get())
    }

    @Test
    fun downloadApk_shaMismatchDeletesFileAndFails() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val wrongSha = "0".repeat(64)
        val release = releaseWith(apkBytes = apkBytes, shaHex = wrongSha)
        val repo = repositoryForDownload(release, apkBytes, shaOverride = wrongSha)

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("SHA-256"))
        assertTrue(
            updatesDir.listFiles().orEmpty().none { it.name.startsWith("yekun-v100.03-release.apk") }
        )
    }

    @Test
    fun downloadApk_httpErrorLeavesNoPartialFile() = runBlocking {
        val apkBytes = "fake-apk-binary-content".toByteArray()
        val release = releaseFor(apkBytes)
        val repo = repositoryForDownload(
            release = release,
            apkBytes = apkBytes,
            apkStatusCode = 500
        )

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("HTTP 500"))
        assertFalse(updatesDir.listFiles().orEmpty().any { it.name.endsWith(".part") })
    }

    @Test
    fun downloadApk_rejectsNonHttpsDownloadUrl() = runBlocking {
        val apkBytes = "fake-apk".toByteArray()
        val release = releaseFor(apkBytes)
        val insecureRelease = release.copy(
            assets = listOf(
                release.assets[0].copy(
                    downloadUrl = release.assets[0].downloadUrl.replace("https://", "http://")
                ),
                release.assets[1]
            )
        )
        val repo = repositoryForDownload(insecureRelease, apkBytes)

        val result = repo.downloadApk(insecureRelease)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("HTTPS"))
        assertFalse(File(updatesDir, insecureRelease.apkFileName).exists())
    }

    @Test
    fun downloadApk_verifiesRenamedApkPath() = runBlocking {
        val apkBytes = "fake-apk".toByteArray()
        val release = releaseFor(apkBytes)
        var verifiedPath: String? = null
        val repo = repositoryForDownload(
            release = release,
            apkBytes = apkBytes,
            verifyApk = { file, _ -> verifiedPath = file.absolutePath }
        )

        val result = repo.downloadApk(release)

        assertTrue(result.isSuccess)
        assertNotNull(verifiedPath)
        assertTrue(verifiedPath!!.endsWith(".apk"))
        assertFalse(verifiedPath!!.endsWith(".part"))
        assertEquals(File(updatesDir, release.apkFileName).absolutePath, verifiedPath)
    }

    @Test
    fun downloadApk_packageVerificationFailureDeletesFiles() = runBlocking {
        val apkBytes = "fake-apk".toByteArray()
        val release = releaseFor(apkBytes)
        val repo = repositoryForDownload(
            release = release,
            apkBytes = apkBytes,
            verifyApk = { _, _ ->
                throw UpdateException("İndirilen APK farklı bir uygulamaya ait.")
            }
        )

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("farklı bir uygulamaya"))
        assertFalse(File(updatesDir, release.apkFileName).exists())
        assertFalse(File(updatesDir, "${release.apkFileName}.part").exists())
    }

    @Test
    fun downloadApk_reusedApkVerificationFailureDeletesTarget() = runBlocking {
        val apkBytes = "cached-fake-apk".toByteArray()
        val release = releaseFor(apkBytes)
        val target = File(updatesDir, release.apkFileName).apply { writeBytes(apkBytes) }
        val apkRequests = AtomicInteger(0)
        val repo = repositoryForDownload(
            release = release,
            apkBytes = apkBytes,
            apkRequests = apkRequests,
            verifyApk = { _, _ ->
                throw UpdateException("İndirilen APK farklı bir uygulamaya ait.")
            }
        )

        val result = repo.downloadApk(release)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("farklı bir uygulamaya"))
        assertFalse(target.exists())
        assertEquals(0, apkRequests.get())
    }

    @Test
    fun downloadApk_rejectsDisallowedHostUrl() = runBlocking {
        val apkBytes = "fake-apk".toByteArray()
        val release = releaseFor(apkBytes)
        val disallowedRelease = release.copy(
            assets = listOf(
                release.assets[0].copy(
                    downloadUrl = "https://example.com/${release.apkFileName}"
                ),
                release.assets[1]
            )
        )
        val repo = repositoryForDownload(disallowedRelease, apkBytes)

        val result = repo.downloadApk(disallowedRelease)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("izin verilmeyen"))
    }

    @Test
    fun downloadApk_followsAllowedHttpsRedirect() = runBlocking {
        val apkBytes = "redirected-apk".toByteArray()
        val release = releaseFor(apkBytes)
        val shaHex = shaHexFor(apkBytes)
        val requestedHosts = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                requestedHosts += request.url.host
                when {
                    request.url.encodedPath.endsWith(".sha256") -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("$shaHex  ${release.apkFileName}\n".toResponseBody(TEXT))
                        .build()

                    request.url.host == "github.com" -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(302)
                        .message("Found")
                        .header(
                            "Location",
                            "https://objects.githubusercontent.com/assets/${release.apkFileName}"
                        )
                        .body("".toResponseBody(TEXT))
                        .build()

                    request.url.host == "objects.githubusercontent.com" -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(apkBytes.toResponseBody(OCTET_STREAM))
                        .build()

                    else -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(404)
                        .message("Not Found")
                        .body("".toResponseBody(TEXT))
                        .build()
                }
            }
            .build()
        val repo = UpdateRepository(
            context = context,
            preferences = UpdatePreferences(context),
            apiClient = client,
            downloadClient = client,
            currentVersionName = "100.02",
            updatesDir = updatesDir,
            verifyApk = { _, _ -> }
        )

        val result = repo.downloadApk(release)

        assertTrue(result.isSuccess)
        assertTrue(requestedHosts.contains("objects.githubusercontent.com"))
    }

    @Test
    fun downloadApk_rejectsRedirectToDisallowedHostAndHttpDowngrade() = runBlocking {
        val apkBytes = "fake-apk".toByteArray()
        val release = releaseFor(apkBytes)
        val shaHex = shaHexFor(apkBytes)
        val targets = listOf(
            "https://evil.example.com/yekun.apk" to "izin verilmeyen",
            "http://objects.githubusercontent.com/yekun.apk" to "HTTPS"
        )
        for ((redirectLocation, expectedError) in targets) {
            val requestedHosts = mutableListOf<String>()
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    requestedHosts += request.url.host
                    when {
                        request.url.encodedPath.endsWith(".sha256") -> Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body("$shaHex  ${release.apkFileName}\n".toResponseBody(TEXT))
                            .build()

                        request.url.encodedPath.endsWith(".apk") -> Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(302)
                            .message("Found")
                            .header("Location", redirectLocation)
                            .body("".toResponseBody(TEXT))
                            .build()

                        else -> error("Should not follow disallowed redirect to $redirectLocation")
                    }
                }
                .build()
            val repo = UpdateRepository(
                context = context,
                preferences = UpdatePreferences(context),
                apiClient = client,
                downloadClient = client,
                currentVersionName = "100.02",
                updatesDir = updatesDir,
                verifyApk = { _, _ -> }
            )

            val result = repo.downloadApk(release)

            assertTrue(result.isFailure)
            assertTrue(
                "Expected '$expectedError' in '${result.exceptionOrNull()?.message}'",
                result.exceptionOrNull()?.message.orEmpty().contains(expectedError)
            )
            assertFalse(requestedHosts.contains("evil.example.com"))
            assertFalse(requestedHosts.contains("objects.githubusercontent.com"))
        }
    }

    @Test
    fun downloadApk_callsOnVerifyingBeforeVerifyForFreshAndCachedApks() = runBlocking {
        val apkBytes = "fake-apk-verifying".toByteArray()
        val release = releaseFor(apkBytes)
        val events = mutableListOf<String>()
        val repo = repositoryForDownload(
            release = release,
            apkBytes = apkBytes,
            verifyApk = { _, _ -> events += "verify" }
        )

        val first = repo.downloadApk(
            release = release,
            onVerifying = { events += "verifying" }
        )
        assertTrue(first.isSuccess)
        assertEquals(listOf("verifying", "verify"), events)

        events.clear()
        val second = repo.downloadApk(
            release = release,
            onVerifying = { events += "verifying" }
        )
        assertTrue(second.isSuccess)
        assertEquals(listOf("verifying", "verify"), events)
    }

    private fun repositoryWithApi(responder: (Request) -> Response): UpdateRepository {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain -> responder(chain.request()) }
            .build()
        return UpdateRepository(
            context = context,
            preferences = UpdatePreferences(context),
            apiClient = client,
            downloadClient = client,
            currentVersionName = "100.02",
            releasesUrl = "https://api.github.com/repos/lyldz/yekun/releases/latest",
            updatesDir = updatesDir
        )
    }

    private fun repositoryWithFallbackWeb(
        apiStatus: Int,
        latestTag: String,
        requestedUrls: MutableList<String> = mutableListOf(),
        apiBody: String? = null,
        atomStatus: Int = 200,
        webLatestStatus: Int = 200
    ): UpdateRepository {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                requestedUrls += request.url.toString()
                val url = request.url
                when {
                    url.host == "api.github.com" -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(apiStatus)
                        .message(if (apiStatus == 200) "OK" else "Error")
                        .body((apiBody ?: releaseJson(tag = latestTag)).toResponseBody(JSON))
                        .build()

                    url.encodedPath.endsWith("/releases/latest") -> {
                        val finalRequest = request.newBuilder()
                            .url("https://github.com/lyldz/yekun/releases/tag/$latestTag")
                            .build()
                        Response.Builder()
                            .request(finalRequest)
                            .protocol(Protocol.HTTP_1_1)
                            .code(webLatestStatus)
                            .message(if (webLatestStatus == 200) "OK" else "Error")
                            .body("<html></html>".toResponseBody(HTML))
                            .build()
                    }

                    url.encodedPath.endsWith("/releases.atom") -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(atomStatus)
                        .message(if (atomStatus == 200) "OK" else "Error")
                        .body(
                            (if (atomStatus == 200) {
                                atomFeed(
                                    latestTag,
                                    "<h2>What's Changed</h2><ul><li>Add updater</li></ul>"
                                )
                            } else {
                                "error"
                            }).toResponseBody(XML)
                        )
                        .build()

                    else -> Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(404)
                        .message("Not Found")
                        .body("".toResponseBody(TEXT))
                        .build()
                }
            }
            .build()
        return UpdateRepository(
            context = context,
            preferences = UpdatePreferences(context),
            apiClient = client,
            downloadClient = client,
            currentVersionName = "100.02",
            updatesDir = updatesDir
        )
    }

    private fun atomFeed(tagName: String, contentHtml: String): String {
        val escaped = contentHtml
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Yekün $tagName</title>
                <link rel="alternate" type="text/html" href="https://github.com/lyldz/yekun/releases/tag/$tagName"/>
                <content type="html">$escaped</content>
              </entry>
            </feed>
        """.trimIndent()
    }

    private fun repositoryForDownload(
        release: LatestRelease,
        apkBytes: ByteArray,
        shaOverride: String? = null,
        apkStatusCode: Int = 200,
        apkRequests: AtomicInteger = AtomicInteger(0),
        verifyApk: (File, LatestRelease) -> Unit = { _, _ -> }
    ): UpdateRepository {
        val shaHex = shaOverride ?: run {
            val temp = File(updatesDir, ".unused-temp").apply { writeBytes(apkBytes) }
            val hash = sha256Hex(temp)
            temp.delete()
            hash
        }
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val path = request.url.encodedPath
                val responseBuilder = Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                when {
                    path.endsWith(".sha256") -> responseBuilder
                        .code(200)
                        .message("OK")
                        .body("$shaHex  ${release.apkFileName}\n".toResponseBody(TEXT))

                    path.endsWith(".apk") -> {
                        apkRequests.incrementAndGet()
                        responseBuilder
                            .code(apkStatusCode)
                            .message(if (apkStatusCode == 200) "OK" else "Error")
                            .body(
                                if (apkStatusCode == 200) {
                                    apkBytes.toResponseBody(OCTET_STREAM)
                                } else {
                                    "server error".toResponseBody(TEXT)
                                }
                            )
                    }

                    else -> responseBuilder
                        .code(404)
                        .message("Not Found")
                        .body("".toResponseBody(TEXT))
                }.build()
            }
            .build()
        return UpdateRepository(
            context = context,
            preferences = UpdatePreferences(context),
            apiClient = client,
            downloadClient = client,
            currentVersionName = "100.02",
            updatesDir = updatesDir,
            verifyApk = verifyApk
        )
    }

    private fun releaseFor(apkBytes: ByteArray): LatestRelease =
        releaseWith(apkBytes, shaHexFor(apkBytes))

    private fun releaseWith(apkBytes: ByteArray, shaHex: String): LatestRelease {
        val apkName = "yekun-v100.03-release.apk"
        return LatestRelease(
            tagName = "v100.03",
            version = AppVersion.parse("100.03")!!,
            releaseNotes = "notes",
            publishedAt = "2026-12-24T10:00:00Z",
            assets = listOf(
                ReleaseAsset(
                    name = apkName,
                    downloadUrl = "https://github.com/lyldz/yekun/releases/download/v100.03/$apkName",
                    sizeBytes = apkBytes.size.toLong()
                ),
                ReleaseAsset(
                    name = "$apkName.sha256",
                    downloadUrl = "https://github.com/lyldz/yekun/releases/download/v100.03/$apkName.sha256",
                    sizeBytes = 80L
                )
            )
        )
    }

    private fun shaHexFor(bytes: ByteArray): String {
        val temp = File.createTempFile("yekun-sha-test", ".bin", updatesDir)
        temp.writeBytes(bytes)
        val hash = sha256Hex(temp)
        temp.delete()
        return hash
    }

    private fun jsonResponse(request: Request, body: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody(JSON))
            .build()

    private fun releaseJson(
        tag: String,
        prerelease: Boolean = false,
        draft: Boolean = false
    ): String = """
        {
          "tag_name": "$tag",
          "body": "notes",
          "draft": $draft,
          "prerelease": $prerelease,
          "assets": []
        }
    """.trimIndent()

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        val TEXT = "text/plain; charset=utf-8".toMediaType()
        val HTML = "text/html; charset=utf-8".toMediaType()
        val XML = "application/atom+xml; charset=utf-8".toMediaType()
        val OCTET_STREAM = "application/octet-stream".toMediaType()
    }
}
