package com.lyldz.yekun.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lyldz.yekun.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val RELEASES_LATEST_URL =
    "https://api.github.com/repos/lyldz/yekun/releases/latest"
private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
private const val UPDATE_DIR_NAME = "updates"
private const val DOWNLOAD_BUFFER_BYTES = 16 * 1024
private const val STORAGE_SAFETY_MARGIN_BYTES = 1024L * 1024L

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
 *  - `GET /repos/lyldz/yekun/releases/latest`
 *  - seçilen release'in APK ve `.sha256` asset'leri
 * için yapılır. Hiçbir kimlik, cihaz bilgisi veya telemetri gönderilmez.
 */
class UpdateRepository(
    private val context: Context,
    private val preferences: UpdatePreferences = UpdatePreferences(context),
    private val apiClient: OkHttpClient = defaultApiClient(),
    private val downloadClient: OkHttpClient = defaultDownloadClient(),
    private val json: Json = UpdateJson,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val releasesUrl: String = RELEASES_LATEST_URL,
    private val updatesDir: File = File(context.filesDir, UPDATE_DIR_NAME)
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
     */
    suspend fun checkForUpdate(): Result<LatestRelease?> = runCatching {
        val currentVersion = AppVersion.parse(currentVersionName)
            ?: throw UpdateException("Mevcut uygulama sürümü okunamadı.")

        val body = getText(releasesUrl, "Güncelleme bilgisi alınamadı.")
        val release = ReleaseParser.parseJson(body, json, currentVersion)

        preferences.setLastCheckedAt(System.currentTimeMillis())
        if (release != null) {
            preferences.setLastSeenVersionCode(release.versionCode)
        }
        cleanupDownloadedApks(keepFileName = release?.apkFileName)
        release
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
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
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
                    target
                } catch (error: Throwable) {
                    temporary.delete()
                    target.delete()
                    throw error
                }
            }
        }
    }

    fun createInstallIntent(apkFile: File): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun createInstallPermissionIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /** Deletes a downloaded APK after it has been handed to the system installer. */
    fun deleteDownloadedApk(apkFile: File): Boolean {
        val insideUpdateDir = apkFile.canonicalFile.parentFile == updatesDir.canonicalFile
        return insideUpdateDir && apkFile.delete()
    }

    /**
     * Removes stale APK/partial files from `filesDir/updates` after a check.
     * The APK belonging to the currently offered release is preserved so a
     * verified download can be reused.
     */
    private fun cleanupDownloadedApks(keepFileName: String?) {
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

    private suspend fun getText(url: String, failureMessage: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val call = apiClient.newCall(request)
        val response = call.awaitResponse()
        response.use { result ->
            if (!result.isSuccessful) {
                throw UpdateException("$failureMessage (HTTP ${result.code})")
            }
            return result.body?.string() ?: throw UpdateException(failureMessage)
        }
    }

    private suspend fun downloadToFile(
        url: String,
        destination: File,
        expectedSize: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val call = downloadClient.newCall(request)
        val response = call.awaitResponse()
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

    private fun safeSha256Hex(file: File): String? = runCatching { sha256Hex(file) }.getOrNull()

    companion object {
        fun defaultApiClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()

        fun defaultDownloadClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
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
