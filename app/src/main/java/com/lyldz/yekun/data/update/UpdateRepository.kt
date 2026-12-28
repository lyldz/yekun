package com.lyldz.yekun.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lyldz.yekun.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val RELEASES_LATEST_URL =
    "https://api.github.com/repos/lyldz/yekun/releases/latest"
private const val WEB_RELEASES_URL = "https://github.com/lyldz/yekun/releases"
private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
private const val UPDATE_DIR_NAME = "updates"
private const val DOWNLOAD_BUFFER_BYTES = 16 * 1024
private const val STORAGE_SAFETY_MARGIN_BYTES = 1024L * 1024L
private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)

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
 *
 * Güvenlik notları:
 *  - Asset adresleri [UpdateUrlPolicy] ile yalnız `lyldz/yekun` GitHub indirme
 *    yoluna sınırlanır; yönlendirmeler `followRedirects(false)` ile elle izlenir
 *    ve her `Location` hedefi HTTPS + host allowlist kontrolünden geçer.
 *  - `.sha256` yalnız bütünlük (bozuk/eksik indirme) kontrolüdür; aynı release
 *    metadata'sından geldiği için kimlik doğrulama sağlamaz. Asıl kimlik
 *    doğrulaması sistem paket yükleyicisinin imza kontrolüdür; [apkVerifier]
 *    indirilen APK'yı kurulum ekranına sunulmadan önce paket adı, sürüm kodu ve
 *    imza sertifikası açısından ön kontrol eder.
 */
class UpdateRepository(
    private val context: Context,
    private val preferences: UpdatePreferences = UpdatePreferences(context),
    apiClient: OkHttpClient = defaultApiClient(),
    downloadClient: OkHttpClient = defaultDownloadClient(),
    private val json: Json = UpdateJson,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val releasesUrl: String = RELEASES_LATEST_URL,
    private val webReleasesUrl: String = WEB_RELEASES_URL,
    private val updatesDir: File = File(context.filesDir, UPDATE_DIR_NAME),
    private val apkVerifier: (File) -> Result<Unit> = defaultApkVerifier(context),
    private val maxApkBytes: Long = MAX_APK_BYTES,
    private val usableSpaceBytes: (File) -> Long = { dir -> dir.usableSpace }
) {

    private val apiHttpClient: OkHttpClient = apiClient.withManualRedirects()
    private val downloadHttpClient: OkHttpClient = downloadClient.withManualRedirects()

    /** İndirmeleri ve `cleanupDownloadedApks` ile olan yarışı serileştirir. */
    private val downloadMutex = Mutex()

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
        cleanupDownloadedApksIfIdle(keepFileName = release?.apkFileName)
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
        val releaseBase = UpdateUrlPolicy.requireWebReleasesUrl(webReleasesUrl)
        val tagName = fetchLatestReleaseTag()
        val version = AppVersion.parse(tagName)
            ?: throw UpdateException("Güncelleme sürümü okunamadı.")
        if (version <= currentVersion) return null

        val apkFileName = "yekun-$tagName-release.apk"
        val downloadBase = "${releaseBase.toString().trimEnd('/')}/download/$tagName"
        val apkUrl = "$downloadBase/$apkFileName"
        val shaUrl = "$downloadBase/$apkFileName.sha256"
        UpdateUrlPolicy.requireAssetUrl(apkUrl, tagName, apkFileName, apkFileName)
        UpdateUrlPolicy.requireAssetUrl(shaUrl, tagName, "$apkFileName.sha256", "$apkFileName.sha256")
        val assets = listOf(
            ReleaseAsset(
                name = apkFileName,
                downloadUrl = apkUrl,
                sizeBytes = 0L
            ),
            ReleaseAsset(
                name = "$apkFileName.sha256",
                downloadUrl = shaUrl,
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
        val releaseBase = UpdateUrlPolicy.requireWebReleasesUrl(webReleasesUrl)
        val request = Request.Builder()
            .url("${releaseBase.toString().trimEnd('/')}/latest")
            .header("Accept", "text/html,application/xhtml+xml")
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val safeCall = executeWithSafeRedirects(apiHttpClient, request) { finalUrl ->
            UpdateUrlPolicy.requireLatestTagUrl(finalUrl)
        }
        safeCall.response.use { result ->
            if (!result.isSuccessful) {
                throw UpdateException("Güncelleme bilgisi alınamadı. (HTTP ${result.code})")
            }
            return UpdateUrlPolicy.requireLatestTagUrl(result.request.url)
        }
    }

    private suspend fun fetchReleaseNotesFromAtom(tagName: String): String? {
        return try {
            val releaseBase = UpdateUrlPolicy.requireWebReleasesUrl(webReleasesUrl)
            val atom = getText(
                url = "${releaseBase.toString().trimEnd('/')}.atom",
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
     * release's `.sha256` asset. Downloads go to a unique temporary
     * `.part-<uuid>` file and are only renamed into place after SHA-256 and
     * APK identity verification. Concurrent calls are serialized by a mutex;
     * a failed/cancelled call only deletes its own temporary file and a target
     * file that it created itself.
     */
    suspend fun downloadApk(
        release: LatestRelease,
        onVerifying: () -> Unit = {},
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<File> = runCatching {
        withContext(Dispatchers.IO) {
            downloadMutex.withLock {
                val apkAsset = release.apkAsset
                    ?: throw UpdateException("Release içinde APK dosyası bulunamadı.")
                val shaAsset = release.sha256Asset
                    ?: throw UpdateException("Release içinde SHA-256 dosyası bulunamadı.")
                UpdateUrlPolicy.requireAssetUrl(
                    rawUrl = apkAsset.downloadUrl,
                    tagName = release.tagName,
                    assetName = apkAsset.name,
                    expectedName = release.apkFileName
                )
                UpdateUrlPolicy.requireAssetUrl(
                    rawUrl = shaAsset.downloadUrl,
                    tagName = release.tagName,
                    assetName = shaAsset.name,
                    expectedName = "${release.apkFileName}.sha256"
                )
                if (apkAsset.sizeBytes > maxApkBytes) {
                    throw UpdateException("Güncelleme dosyası izin verilen boyuttan büyük.")
                }
                if (shaAsset.sizeBytes > MAX_SHA256_RESPONSE_BYTES) {
                    throw UpdateException("SHA-256 yanıtı izin verilen boyuttan büyük.")
                }
                if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                    throw UpdateException("Güncelleme klasörü oluşturulamadı.")
                }

                val expectedSha = fetchExpectedSha(shaAsset.downloadUrl)
                val target = File(updatesDir, release.apkFileName)

                if (target.isFile && target.length() > 0L && safeSha256Hex(target) == expectedSha) {
                    onVerifying()
                    val verification = apkVerifier(target)
                    if (verification.isFailure) {
                        target.delete()
                        throw apkVerificationFailure(verification)
                    }
                    onProgress(target.length(), target.length())
                    target
                } else {
                    target.delete()
                    val expectedSize = apkAsset.sizeBytes
                    val requiredBytes = if (expectedSize > 0L) expectedSize else maxApkBytes
                    val usableSpace = usableSpaceBytes(updatesDir)
                    if (usableSpace > 0L &&
                        usableSpace < requiredBytes + STORAGE_SAFETY_MARGIN_BYTES
                    ) {
                        throw UpdateException("Cihazda güncelleme için yeterli depolama alanı yok.")
                    }

                    val temporary = File(
                        updatesDir,
                        "${release.apkFileName}.part-${UUID.randomUUID()}"
                    )
                    var targetCreatedByThisCall = false
                    try {
                        downloadToFile(apkAsset.downloadUrl, temporary, expectedSize, onProgress)
                        currentCoroutineContext().ensureActive()
                        // K-25: indirme tamamlandı; SHA-256 ve APK kimlik doğrulaması başlıyor.
                        onVerifying()
                        val actualSha = sha256Hex(temporary)
                        if (actualSha != expectedSha) {
                            throw UpdateException("İndirme doğrulanamadı (SHA-256 uyuşmuyor).")
                        }
                        currentCoroutineContext().ensureActive()
                        if (target.exists() && !target.delete()) {
                            throw UpdateException("Eski güncelleme dosyası silinemedi.")
                        }
                        if (!temporary.renameTo(target)) {
                            throw UpdateException("Güncelleme dosyası kaydedilemedi.")
                        }
                        targetCreatedByThisCall = true
                        val verification = apkVerifier(target)
                        if (verification.isFailure) {
                            throw apkVerificationFailure(verification)
                        }
                        target
                    } catch (error: Throwable) {
                        temporary.delete()
                        if (targetCreatedByThisCall) {
                            target.delete()
                        }
                        throw error
                    }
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
     * verified download can be reused. If a download is in progress the
     * cleanup is skipped entirely (the download mutex is held for the whole
     * download), so an active `.part-<uuid>` file or target is never removed.
     */
    private fun cleanupDownloadedApksIfIdle(keepFileName: String?) {
        if (!downloadMutex.tryLock()) return
        try {
            cleanupDownloadedApks(keepFileName)
        } finally {
            downloadMutex.unlock()
        }
    }

    private fun cleanupDownloadedApks(keepFileName: String?) {
        updatesDir.listFiles()?.forEach { file ->
            val isApkOrPartial = file.name.endsWith(".apk") || file.name.contains(".part")
            if (isApkOrPartial && file.name != keepFileName) {
                file.delete()
            }
        }
    }

    private suspend fun fetchExpectedSha(shaDownloadUrl: String): String {
        val text = getText(
            url = shaDownloadUrl,
            failureMessage = "SHA-256 dosyası indirilemedi.",
            accept = "text/plain, application/octet-stream",
            maxBytes = MAX_SHA256_RESPONSE_BYTES
        )
        return parseSha256File(text)
            ?: throw UpdateException("SHA-256 dosyası geçersiz.")
    }

    private suspend fun getText(
        url: String,
        failureMessage: String,
        accept: String = "application/json",
        maxBytes: Long = MAX_TEXT_RESPONSE_BYTES
    ): String {
        val request = Request.Builder()
            .url(UpdateUrlPolicy.requireAllowedUrl(url, failureMessage))
            .header("Accept", accept)
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val safeCall = executeWithSafeRedirects(apiHttpClient, request)
        safeCall.response.use { result ->
            if (!result.isSuccessful) {
                throw UpdateException("$failureMessage (HTTP ${result.code})")
            }
            val body = result.body ?: throw UpdateException(failureMessage)
            if (body.contentLength() > maxBytes) {
                throw UpdateException("$failureMessage (yanıt boyutu sınırı aşıldı).")
            }
            return readTextLimited(body, maxBytes, failureMessage)
        }
    }

    /**
     * Reads a text body with a hard byte limit; throws a clear
     * [UpdateException] instead of buffering an unbounded response.
     */
    private suspend fun readTextLimited(
        body: ResponseBody,
        maxBytes: Long,
        failureMessage: String
    ): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
        body.byteStream().use { input ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read == -1) break
                if (output.size().toLong() + read > maxBytes) {
                    throw UpdateException("$failureMessage (yanıt boyutu sınırı aşıldı).")
                }
                output.write(buffer, 0, read)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    /**
     * Downloads an APK into [destination] while enforcing [maxApkBytes], the
     * API-provided expected size and redirect allowlist. Cancellation cancels
     * the underlying OkHttp call so an in-flight read unblocks promptly.
     */
    private suspend fun downloadToFile(
        url: String,
        destination: File,
        expectedSize: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) {
        val request = Request.Builder()
            .url(UpdateUrlPolicy.requireAllowedUrl(url, "Güncelleme adresi doğrulanamadı."))
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "Yekun-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        val safeCall = executeWithSafeRedirects(downloadHttpClient, request)
        safeCall.response.use { result ->
            if (!result.isSuccessful) {
                throw UpdateException("Güncelleme indirilemedi (HTTP ${result.code}).")
            }
            val body = result.body ?: throw UpdateException("Güncelleme yanıtı boş.")
            val contentLength = body.contentLength()
            if (contentLength > maxApkBytes) {
                throw UpdateException("Güncelleme dosyası izin verilen boyuttan büyük.")
            }
            val total = if (expectedSize > 0L) {
                expectedSize
            } else {
                contentLength.takeIf { it > 0L } ?: 0L
            }
            suspendCancellableCoroutine<Unit> { continuation ->
                continuation.invokeOnCancellation { safeCall.call.cancel() }
                try {
                    body.byteStream().use { input ->
                        FileOutputStream(destination).use { output ->
                            val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                            var downloaded = 0L
                            onProgress(0L, total)
                            while (true) {
                                if (!continuation.isActive) {
                                    throw CancellationException("İndirme iptal edildi.")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (downloaded > maxApkBytes) {
                                    throw UpdateException(
                                        "Güncelleme dosyası izin verilen boyuttan büyük."
                                    )
                                }
                                if (expectedSize > 0L && downloaded > expectedSize) {
                                    throw UpdateException("İndirme boyutu beklenenle uyuşmuyor.")
                                }
                                onProgress(downloaded, total)
                            }
                            output.flush()
                            if (expectedSize > 0L && downloaded != expectedSize) {
                                throw UpdateException("İndirme boyutu beklenenle uyuşmuyor.")
                            }
                        }
                    }
                    if (continuation.isActive) continuation.resume(Unit)
                } catch (error: Throwable) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
            }
        }
    }

    /**
     * Executes a GET request while following redirects manually. Every
     * redirect `Location` must resolve to an HTTPS URL on the GitHub allowlist;
     * at most [MAX_REDIRECT_HOPS] redirects are followed. The returned response
     * is owned by the caller (close it with `use`).
     */
    private suspend fun executeWithSafeRedirects(
        client: OkHttpClient,
        initialRequest: Request,
        validateFinalUrl: (HttpUrl) -> Unit = {}
    ): SafeCallResult {
        UpdateUrlPolicy.requireAllowedUrl(
            initialRequest.url.toString(),
            "Güncelleme adresi doğrulanamadı."
        )
        var request = initialRequest
        var hops = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val call = client.newCall(request)
            val response = call.awaitResponse()
            val responseUrl = response.request.url
            if (!UpdateUrlPolicy.isAllowedUrl(responseUrl)) {
                response.close()
                throw UpdateException("Güncelleme yanıtı izin verilmeyen adresten geldi.")
            }
            if (response.code in REDIRECT_STATUS_CODES) {
                val location = response.header("Location")
                response.close()
                if (location == null) {
                    throw UpdateException("Güncelleme yönlendirmesi geçersiz.")
                }
                if (hops >= MAX_REDIRECT_HOPS) {
                    throw UpdateException("Güncelleme yönlendirmesi çok fazla kez tekrarlandı.")
                }
                val nextUrl = UpdateUrlPolicy.resolveRedirectTarget(responseUrl, location)
                request = request.newBuilder().url(nextUrl).build()
                hops++
                continue
            }
            validateFinalUrl(responseUrl)
            return SafeCallResult(call, response)
        }
    }

    private fun safeSha256Hex(file: File): String? = runCatching { sha256Hex(file) }.getOrNull()

    companion object {
        fun defaultApiClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        fun defaultDownloadClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}

private class SafeCallResult(val call: Call, val response: Response)

/**
 * Güncelleyici, yönlendirmeleri kendisi izlediği için enjekte edilen OkHttp
 * istemcilerinde otomatik yönlendirme takibi kapatılır. Böylece her hop
 * [UpdateUrlPolicy] kontrolünden geçer.
 */
private fun OkHttpClient.withManualRedirects(): OkHttpClient =
    newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

private fun defaultApkVerifier(context: Context): (File) -> Result<Unit> =
    { apkFile -> verifyApkFile(context, apkFile) }

/**
 * Default APK identity verifier: package name, versionCode and signing
 * certificate SHA-256 digest of the archive must match the installed app.
 * The system installer remains the authoritative signature check.
 */
private fun verifyApkFile(context: Context, apkFile: File): Result<Unit> = runCatching {
    val packageManager = context.packageManager
    val archiveInfo = readArchiveInfo(packageManager, apkFile)
        ?: throw UpdateException("İndirilen dosya geçerli bir APK değil.")
    val installedInfo = readInstalledInfo(packageManager, context.packageName)
        ?: throw UpdateException("Kurulu uygulamanın imza bilgisi okunamadı.")
    checkApkIdentity(
        archiveInfo = archiveInfo,
        installedInfo = installedInfo,
        expectedPackageName = context.packageName,
        currentVersionCode = BuildConfig.VERSION_CODE.toLong()
    )
}

/** Test edilebilir APK kimlik karşılaştırması (PackageManager'dan bağımsız). */
internal fun checkApkIdentity(
    archiveInfo: PackageInfo,
    installedInfo: PackageInfo,
    expectedPackageName: String,
    currentVersionCode: Long
) {
    ApkIdentityPolicy.validate(
        archive = archiveInfo.toApkIdentity(),
        installed = installedInfo.toApkIdentity(),
        expectedPackageName = expectedPackageName,
        currentVersionCode = currentVersionCode
    )
}

private fun PackageInfo.toApkIdentity(): ApkIdentity = ApkIdentity(
    packageName = packageName.orEmpty(),
    versionCode = versionCodeCompat(),
    signerSha256Digests = signerSha256Digests()
)

@Suppress("DEPRECATION")
private fun PackageInfo.versionCodeCompat(): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode
    } else {
        versionCode.toLong()
    }

@Suppress("DEPRECATION")
private fun PackageInfo.signerSha256Digests(): Set<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = signingInfo ?: return emptySet()
        val signers = if (info.hasMultipleSigners()) {
            info.apkContentsSigners
        } else {
            info.signingCertificateHistory
        }
        signers.orEmpty()
            .mapNotNull { signature -> signature?.let { sha256Hex(it.toByteArray()) } }
            .toSet()
    } else {
        signatures.orEmpty()
            .mapNotNull { signature -> signature?.let { sha256Hex(it.toByteArray()) } }
            .toSet()
    }

@Suppress("DEPRECATION")
private fun readArchiveInfo(packageManager: PackageManager, apkFile: File): PackageInfo? =
    packageManager.getPackageArchiveInfo(apkFile.absolutePath, signatureFlags())

@Suppress("DEPRECATION")
private fun readInstalledInfo(packageManager: PackageManager, packageName: String): PackageInfo? =
    try {
        packageManager.getPackageInfo(packageName, signatureFlags())
    } catch (error: PackageManager.NameNotFoundException) {
        null
    }

@Suppress("DEPRECATION")
private fun signatureFlags(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        PackageManager.GET_SIGNATURES
    }

private fun apkVerificationFailure(verification: Result<Unit>): Throwable {
    val error = verification.exceptionOrNull()
    return when (error) {
        is UpdateException -> error
        is CancellationException -> error
        null -> UpdateException("İndirilen APK doğrulanamadı.")
        else -> UpdateException("İndirilen APK doğrulanamadı: ${error.message ?: "bilinmeyen hata"}")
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
