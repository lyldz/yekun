package com.lyldz.yekun.data.update

import android.content.Context
import com.lyldz.yekun.BuildConfig
import com.lyldz.yekun.data.network.HttpClientFactory
import com.lyldz.yekun.data.network.awaitResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private const val RELEASES_LATEST_URL =
    "https://api.github.com/repos/lyldz/yekun/releases/latest"
private const val WEB_RELEASES_URL = "https://github.com/lyldz/yekun/releases"
private const val UPDATE_DIR_NAME = "updates"
private const val DOWNLOAD_BUFFER_BYTES = 16 * 1024
private const val STORAGE_SAFETY_MARGIN_BYTES = 1024L * 1024L
private const val MAX_REDIRECTS = 5
private val ALLOWED_UPDATE_HOSTS = setOf(
    "api.github.com",
    "github.com",
    "objects.githubusercontent.com",
    "release-assets.githubusercontent.com"
)
private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

class UpdateException(message: String) : Exception(message)

val UpdateJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
}

/**
 * GitHub Releases tabanlı, bağımlılık eklemeyen uygulama içi güncelleyici.
 *
 * Ağ çağrıları yalnızca:
 *  - `GET /repos/lyldz/yekun/releases/latest` (birincil)
 *  - REST API kullanılamıyorsa GitHub web releases/latest + releases.atom (yedek)
 *  - seçilen release'in APK ve `.sha256` asset'leri
 * için yapılır. Hiçbir kimlik, cihaz bilgisi veya telemetri gönderilmez.
 */
class UpdateRepository(
    private val context: Context,
    private val preferences: UpdatePreferences = UpdatePreferences(context),
    private val apiClient: OkHttpClient = HttpClientFactory.apiClient(),
    private val downloadClient: OkHttpClient = HttpClientFactory.downloadClient(),
    private val json: Json = UpdateJson,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val releasesUrl: String = RELEASES_LATEST_URL,
    private val webReleasesUrl: String = WEB_RELEASES_URL,
    private val updatesDir: File = File(context.filesDir, UPDATE_DIR_NAME),
    private val verifyApk: (File, LatestRelease) -> Unit = { file, release ->
        ApkPackageVerifier.verify(context, file, release)
    }
) {

    val preferencesState: Flow<UpdatePreferencesState> = preferences.state

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        preferences.setAutoCheckEnabled(enabled)
    }

    suspend fun setDismissedVersionCode(versionCode: Int) {
        preferences.setDismissedVersionCode(versionCode)
    }

    /**
     * Checks the latest GitHub release without blocking.
     *
     * Returns `Result.success(release)` when a newer release exists, or
     * `Result.success(null)` when the app is up to date (including draft and
     * prerelease responses). Network, rate-limit and malformed-JSON failures
     * are returned as `Result.failure` so callers can stay silent on startup.
     *
     * When the GitHub REST API fails (for example 403 rate limit, 5xx outage or
     * malformed JSON), the GitHub web `releases/latest` redirect and the
     * `releases.atom` feed are used as a fallback.
     */
    suspend fun checkForUpdate(): Result<LatestRelease?> = runCatching {
        val currentVersion = AppVersion.parse(currentVersionName)
            ?: throw UpdateException("Mevcut uygulama sürümü okunamadı.")

        val release = fetchLatestRelease(currentVersion)

        preferences.setLastCheckedAt(System.currentTimeMillis())
        if (release != null) {
            preferences.setLastSeenVersionCode(release.versionCode)
        }
        cleanupDownloadedApks(keepFileName = release?.apkFileName)
        release
    }

    private suspend fun fetchLatestRelease(currentVersion: AppVersion): LatestRelease? {
        return try {
            val body = getText(releasesUrl, "Güncelleme bilgisi alınamadı.")
            ReleaseParser.parseJson(body, json, currentVersion)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            try {
                fetchLatestReleaseViaWeb(currentVersion)
            } catch (fallbackError: Throwable) {
                if (fallbackError is CancellationException) throw fallbackError
                throw error
            }
        }
    }

    private suspend fun fetchLatestReleaseViaWeb(currentVersion: AppVersion): LatestRelease? {
        val tagName = fetchLatestReleaseTag()
        val version = AppVersion.parse(tagName)
            ?: throw UpdateException("Güncelleme sürümü okunamadı.")
        if (version <= currentVersion) return null

        val apkFileName = "yekun-$tagName-release.apk"
        val downloadBase = "${webReleasesUrl.trimEnd('/')}/download/$tagName"
        val assets = listOf(
            ReleaseAsset(
                name = apkFileName,
                downloadUrl = "$downloadBase/$apkFileName",
                sizeBytes = 0L
            ),
            ReleaseAsset(
                name = "$apkFileName.sha256",
                downloadUrl = "$downloadBase/$apkFileName.sha256",
                sizeBytes = 0L
            )
        )
        return LatestRelease(
            tagName = tagName,
            version = version,
            releaseNotes = fetchReleaseNotesFromAtom(tagName).orEmpty(),
            publishedAt = null,
            assets = assets
        )
    }

    private suspend fun fetchLatestReleaseTag(): String {
        val failureMessage = "Güncelleme bilgisi alınamadı."
        val request = Request.Builder()
            .url(requireHttpsUrl("${webReleasesUrl.trimEnd('/')}/latest", failureMessage))
            .header("Accept", "text/html,application/xhtml+xml")
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val response = executeWithValidatedRedirects(apiClient, request, failureMessage)
        return withContext(Dispatchers.IO) {
            response.use { result ->
                if (!result.isSuccessful) {
                    throw UpdateException("$failureMessage (HTTP ${result.code})")
                }
                val segments = result.request.url.pathSegments
                val tagIndex = segments.indexOf("tag")
                val tag = if (tagIndex >= 0) segments.getOrNull(tagIndex + 1) else null
                if (tag.isNullOrBlank()) {
                    throw UpdateException("Güncelleme sürümü okunamadı.")
                }
                tag
            }
        }
    }

    private suspend fun fetchReleaseNotesFromAtom(tagName: String): String? {
        return try {
            val atom = getText(
                url = "${webReleasesUrl.trimEnd('/')}.atom",
                failureMessage = "Sürüm notları alınamadı.",
                accept = "application/atom+xml, application/xml;q=0.9, text/xml;q=0.8"
            )
            AtomReleaseParser.parseReleaseNotes(atom, tagName)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
    }

    /**
     * Downloads and verifies the release APK.
     *
     * A previously downloaded APK is reused when its SHA-256 still matches the
     * release's `.sha256` asset. Downloads go to a temporary `.part` file and
     * are only renamed into place after successful verification.
     */
    suspend fun downloadApk(
        release: LatestRelease,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
        onVerifying: () -> Unit = {}
    ): Result<File> = runCatching {
        withContext(Dispatchers.IO) {
            val apkAsset = release.apkAsset
                ?: throw UpdateException("Release içinde APK dosyası bulunamadı.")
            val shaAsset = release.sha256Asset
                ?: throw UpdateException("Release içinde SHA-256 dosyası bulunamadı.")

            if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                throw UpdateException("Güncelleme klasörü oluşturulamadı.")
            }

            val expectedSha = fetchExpectedSha(shaAsset.downloadUrl)
            val target = File(updatesDir, release.apkFileName)

            if (target.isFile && target.length() > 0L && safeSha256Hex(target) == expectedSha) {
                currentCoroutineContext().ensureActive()
                onVerifying()
                try {
                    verifyApk(target, release)
                } catch (error: Throwable) {
                    target.delete()
                    throw error
                }
                onProgress(target.length(), target.length())
                target
            } else {
                target.delete()

                val expectedSize = apkAsset.sizeBytes
                val usableSpace = updatesDir.usableSpace
                if (expectedSize > 0L && usableSpace > 0L &&
                    usableSpace < expectedSize + STORAGE_SAFETY_MARGIN_BYTES
                ) {
                    throw UpdateException("Cihazda güncelleme için yeterli depolama alanı yok.")
                }

                val temporary = File(updatesDir, "${release.apkFileName}.part")
                temporary.delete()
                try {
                    downloadToFile(apkAsset.downloadUrl, temporary, expectedSize, onProgress)
                    currentCoroutineContext().ensureActive()
                    onVerifying()
                    val actualSha = sha256Hex(temporary)
                    if (actualSha != expectedSha) {
                        throw UpdateException("İndirme doğrulanamadı (SHA-256 uyuşmuyor).")
                    }
                    if (target.exists() && !target.delete()) {
                        throw UpdateException("Eski güncelleme dosyası silinemedi.")
                    }
                    if (!temporary.renameTo(target)) {
                        throw UpdateException("Güncelleme dosyası kaydedilemedi.")
                    }
                    verifyApk(target, release)
                    target
                } catch (error: Throwable) {
                    temporary.delete()
                    target.delete()
                    throw error
                }
            }
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /**
     * Removes stale APK/partial files from `filesDir/updates` after a check.
     * The APK belonging to the currently offered release is preserved so a
     * verified download can be reused.
     */
    private suspend fun cleanupDownloadedApks(keepFileName: String?) = withContext(Dispatchers.IO) {
        updatesDir.listFiles()?.forEach { file ->
            val isApkOrPartial = file.name.endsWith(".apk") || file.name.endsWith(".part")
            if (isApkOrPartial && file.name != keepFileName) {
                file.delete()
            }
        }
    }

    private suspend fun fetchExpectedSha(shaDownloadUrl: String): String {
        val text = getText(shaDownloadUrl, "SHA-256 dosyası indirilemedi.")
        return parseSha256File(text)
            ?: throw UpdateException("SHA-256 dosyası geçersiz.")
    }

    private suspend fun getText(
        url: String,
        failureMessage: String,
        accept: String = "application/json"
    ): String {
        val request = Request.Builder()
            .url(requireHttpsUrl(url, failureMessage))
            .header("Accept", accept)
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val response = executeWithValidatedRedirects(apiClient, request, failureMessage)
        return withContext(Dispatchers.IO) {
            response.use { result ->
                if (!result.isSuccessful) {
                    throw UpdateException("$failureMessage (HTTP ${result.code})")
                }
                result.body?.string() ?: throw UpdateException(failureMessage)
            }
        }
    }

    private suspend fun downloadToFile(
        url: String,
        destination: File,
        expectedSize: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) {
        val failureMessage = "Güncelleme indirilemedi."
        val request = Request.Builder()
            .url(requireHttpsUrl(url, failureMessage))
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val response = executeWithValidatedRedirects(downloadClient, request, failureMessage)
        response.use { result ->
            if (!result.isSuccessful) {
                throw UpdateException("Güncelleme indirilemedi (HTTP ${result.code}).")
            }
            val body = result.body ?: throw UpdateException("Güncelleme yanıtı boş.")
            val total = if (expectedSize > 0L) expectedSize else body.contentLength()
            withContext(Dispatchers.IO) {
                body.byteStream().use { input ->
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        var downloaded = 0L
                        onProgress(0L, total)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                        output.flush()
                    }
                }
            }
        }
    }

    private suspend fun executeWithValidatedRedirects(
        client: OkHttpClient,
        initialRequest: Request,
        failureMessage: String
    ): Response {
        val noRedirectClient = client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        var currentRequest = initialRequest
        repeat(MAX_REDIRECTS + 1) { attempt ->
            requireHttpsUrl(currentRequest.url.toString(), failureMessage)
            val response = noRedirectClient.newCall(currentRequest).awaitResponse()
            if (response.code in REDIRECT_CODES) {
                val location = response.header("Location")
                response.close()
                if (attempt >= MAX_REDIRECTS) {
                    throw UpdateException("$failureMessage (çok fazla yönlendirme.)")
                }
                if (location.isNullOrBlank()) {
                    throw UpdateException("$failureMessage (geçersiz yönlendirme.)")
                }
                val resolved = currentRequest.url.resolve(location)
                    ?: throw UpdateException("$failureMessage (geçersiz yönlendirme.)")
                val validated = requireHttpsUrl(resolved.toString(), failureMessage)
                currentRequest = currentRequest.newBuilder().url(validated).build()
            } else {
                try {
                    requireHttpsUrl(response.request.url.toString(), failureMessage)
                } catch (error: Throwable) {
                    response.close()
                    throw error
                }
                return response
            }
        }
        throw UpdateException("$failureMessage (çok fazla yönlendirme.)")
    }

    private fun requireHttpsUrl(url: String, failureMessage: String): HttpUrl {
        val parsed = url.toHttpUrlOrNull()
        if (parsed == null || !parsed.isHttps) {
            throw UpdateException("$failureMessage (adres HTTPS değil.)")
        }
        if (parsed.host.lowercase(Locale.ROOT) !in ALLOWED_UPDATE_HOSTS) {
            throw UpdateException("$failureMessage (izin verilmeyen alan adı: ${parsed.host}.)")
        }
        return parsed
    }

    private fun safeSha256Hex(file: File): String? = runCatching { sha256Hex(file) }.getOrNull()
}
