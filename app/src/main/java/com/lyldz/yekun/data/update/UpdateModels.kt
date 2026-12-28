package com.lyldz.yekun.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.security.MessageDigest

/** İndirilecek APK için üst sınır (100 MiB). */
const val MAX_APK_BYTES: Long = 100L * 1024L * 1024L

/** API JSON ve Atom gibi metin yanıtları için üst sınır (1 MiB). */
const val MAX_TEXT_RESPONSE_BYTES: Long = 1024L * 1024L

/** `.sha256` dosyası için üst sınır (256 KiB). */
const val MAX_SHA256_RESPONSE_BYTES: Long = 256L * 1024L

/** Yönlendirme zincirinde izlenecek en fazla hop sayısı. */
const val MAX_REDIRECT_HOPS: Int = 4

/**
 * Numeric application version.
 *
 * Parsing accepts an optional leading `v` and compares every dotted segment as
 * a number, so `v100.02` and `100.2` are equal.
 */
data class AppVersion(val parts: List<Int>) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        val size = maxOf(parts.size, other.parts.size)
        for (index in 0 until size) {
            val left = parts.getOrElse(index) { 0 }
            val right = other.parts.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    val normalized: String
        get() = parts.joinToString(".")

    /**
     * Matches Yekün's versionCode convention: `100.02` -> `10002`.
     */
    val versionCode: Int
        get() = parts.fold(0) { acc, part -> acc * 100 + part }

    override fun toString(): String = normalized

    companion object {
        private val VERSION_PATTERN = Regex("^[vV]?(\\d+(?:\\.\\d+)*)$")

        fun parse(raw: String): AppVersion? {
            val match = VERSION_PATTERN.matchEntire(raw.trim()) ?: return null
            val parts = match.groupValues[1]
                .split('.')
                .map { it.toIntOrNull() ?: return null }
                .takeIf { it.isNotEmpty() }
                ?: return null
            return AppVersion(parts)
        }
    }
}

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L
)

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class LatestRelease(
    val tagName: String,
    val version: AppVersion,
    val releaseNotes: String,
    val publishedAt: String?,
    val assets: List<ReleaseAsset>
) {
    val versionName: String
        get() = tagName.removePrefix("v").removePrefix("V")

    val versionCode: Int
        get() = version.versionCode

    val apkFileName: String
        get() = "yekun-$tagName-release.apk"

    val apkAsset: ReleaseAsset?
        get() = assets.firstOrNull { it.name == apkFileName }

    val sha256Asset: ReleaseAsset?
        get() = assets.firstOrNull { it.name == "$apkFileName.sha256" }

    val apkSizeBytes: Long
        get() = apkAsset?.sizeBytes ?: 0L
}

/**
 * GitHub Releases güncelleyicisi için saf URL politikası.
 *
 * API'den gelen asset adresleri ve web fallback'te kurulan adresler yalnız
 * `https://github.com/lyldz/yekun/releases/download/<tag>/<asset>` biçiminde
 * olabilir. Yönlendirme hedefleri yalnız HTTPS ve izinli GitHub host'larına
 * gidebilir. `.sha256` yalnız bütünlük kontrolüdür; kimlik doğrulama sistem
 * paket yükleyicisinin imza kontrolünde ve [UpdateRepository] içindeki APK
 * imza ön kontrolündedir.
 */
internal object UpdateUrlPolicy {

    const val REPO_OWNER = "lyldz"
    const val REPO_NAME = "yekun"

    /** Asset ve yönlendirme hedefleri için izin verilen host'lar. */
    val ALLOWED_HOSTS: Set<String> = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private const val RELEASES_PATH = "/$REPO_OWNER/$REPO_NAME/releases"
    private const val DOWNLOAD_PATH = "$RELEASES_PATH/download"
    private val TAG_PATTERN = Regex("^[vV]?\\d+(?:\\.\\d+)*$")

    fun isValidReleaseTag(tagName: String): Boolean =
        TAG_PATTERN.matches(tagName) && AppVersion.parse(tagName) != null

    /** HTTPS, izinli host, kullanıcı bilgisi yok ve varsayılan port (443). */
    fun isAllowedUrl(url: HttpUrl): Boolean =
        url.scheme == "https" &&
            url.host in ALLOWED_HOSTS &&
            url.username.isEmpty() &&
            url.password.isEmpty() &&
            url.port == 443

    fun requireAllowedUrl(rawUrl: String, failureMessage: String): HttpUrl {
        val url = rawUrl.toHttpUrlOrNull()
            ?: throw UpdateException("$failureMessage (geçersiz adres).")
        if (!isAllowedUrl(url)) {
            throw UpdateException("$failureMessage (izin verilmeyen adres).")
        }
        return url
    }

    /** `https://github.com/lyldz/yekun/releases/download/<tag>/<ad>` zorunluluğu. */
    fun requireAssetUrl(
        rawUrl: String,
        tagName: String,
        assetName: String,
        expectedName: String
    ): HttpUrl {
        if (!isValidReleaseTag(tagName)) {
            throw UpdateException("Güncelleme sürümü okunamadı.")
        }
        if (assetName != expectedName) {
            throw UpdateException("Güncelleme dosyası adı beklenenle uyuşmuyor.")
        }
        val url = requireAllowedUrl(rawUrl, "Güncelleme adresi doğrulanamadı.")
        val expectedPath = "$DOWNLOAD_PATH/$tagName/$expectedName"
        if (url.host != "github.com" ||
            url.encodedPath != expectedPath ||
            url.encodedQuery != null ||
            url.encodedFragment != null
        ) {
            throw UpdateException("Güncelleme adresi beklenen GitHub deposuyla uyuşmuyor.")
        }
        return url
    }

    /** API'den gelen yalnız kullanılan APK/SHA asset adreslerini doğrular. */
    fun validateReleaseAssets(release: LatestRelease) {
        val apkFileName = release.apkFileName
        val shaFileName = "$apkFileName.sha256"
        release.assets.forEach { asset ->
            when (asset.name) {
                apkFileName -> requireAssetUrl(
                    rawUrl = asset.downloadUrl,
                    tagName = release.tagName,
                    assetName = asset.name,
                    expectedName = apkFileName
                )
                shaFileName -> requireAssetUrl(
                    rawUrl = asset.downloadUrl,
                    tagName = release.tagName,
                    assetName = asset.name,
                    expectedName = shaFileName
                )
            }
        }
    }

    /** Web fallback tabanı `https://github.com/lyldz/yekun/releases` olmalı. */
    fun requireWebReleasesUrl(rawUrl: String): HttpUrl {
        val url = requireAllowedUrl(rawUrl.trimEnd('/'), "Güncelleme adresi doğrulanamadı.")
        if (url.host != "github.com" ||
            url.encodedPath.trimEnd('/') != RELEASES_PATH ||
            url.encodedQuery != null ||
            url.encodedFragment != null
        ) {
            throw UpdateException("Güncelleme adresi beklenen GitHub deposuyla uyuşmuyor.")
        }
        return url
    }

    /** `releases/latest` yönlendirmesinin son adresini doğrular ve tag'i döndürür. */
    fun requireLatestTagUrl(url: HttpUrl): String {
        if (!isAllowedUrl(url) || url.host != "github.com") {
            throw UpdateException("Güncelleme adresi beklenen GitHub deposuyla uyuşmuyor.")
        }
        val rawSegments = url.pathSegments
        val segments = if (rawSegments.lastOrNull() == "") rawSegments.dropLast(1) else rawSegments
        if (segments.size != 5 ||
            segments[0] != REPO_OWNER ||
            segments[1] != REPO_NAME ||
            segments[2] != "releases" ||
            segments[3] != "tag" ||
            !isValidReleaseTag(segments[4])
        ) {
            throw UpdateException("Güncelleme sürümü okunamadı.")
        }
        return segments[4]
    }

    /** Her `Location` hedefini çözer ve allowlist/HTTPS kontrolünden geçirir. */
    fun resolveRedirectTarget(currentUrl: HttpUrl, location: String): HttpUrl {
        val trimmed = location.trim()
        if (trimmed.isEmpty()) {
            throw UpdateException("Güncelleme yönlendirmesi geçersiz.")
        }
        val target = currentUrl.resolve(trimmed)
            ?: throw UpdateException("Güncelleme yönlendirmesi geçersiz.")
        if (!isAllowedUrl(target)) {
            throw UpdateException("Güncelleme yönlendirmesi izin verilmeyen adrese gidiyor.")
        }
        if (target.host == "github.com" &&
            target.encodedPath != RELEASES_PATH &&
            !target.encodedPath.startsWith("$RELEASES_PATH/")
        ) {
            throw UpdateException("Güncelleme yönlendirmesi beklenen depo dışına çıkıyor.")
        }
        return target
    }
}

/** APK kimlik ön kontrolü için PackageManager'dan çıkarılan saf veri. */
internal data class ApkIdentity(
    val packageName: String,
    val versionCode: Long,
    val signerSha256Digests: Set<String>
)

/**
 * İndirilen APK'nın paket adı, sürüm kodu ve imza sertifikası ön kontrolü.
 * Asıl kurulum/doğrulama yetkisi sistem paket yükleyicisindedir; bu kontrol
 * yanlış veya uyumsuz APK'yı kurulum ekranına sunulmadan önce yakalar.
 */
internal object ApkIdentityPolicy {

    fun validate(
        archive: ApkIdentity,
        installed: ApkIdentity,
        expectedPackageName: String,
        currentVersionCode: Long
    ) {
        if (archive.packageName != expectedPackageName) {
            throw UpdateException("İndirilen APK farklı bir uygulamaya ait.")
        }
        if (archive.versionCode <= currentVersionCode) {
            throw UpdateException("İndirilen APK sürümü mevcut uygulamadan yeni değil.")
        }
        if (installed.signerSha256Digests.isEmpty()) {
            throw UpdateException("Kurulu uygulamanın imza bilgisi okunamadı.")
        }
        if (archive.signerSha256Digests.isEmpty()) {
            throw UpdateException("İndirilen APK imza bilgisi içermiyor.")
        }
        if (installed.signerSha256Digests != archive.signerSha256Digests) {
            throw UpdateException("İndirilen APK imzası kurulu uygulamayla uyuşmuyor.")
        }
    }
}

internal object ReleaseParser {

    fun parse(dto: GitHubReleaseDto, currentVersion: AppVersion): LatestRelease? {
        if (dto.draft || dto.prerelease) return null
        if (!UpdateUrlPolicy.isValidReleaseTag(dto.tagName)) return null
        val version = AppVersion.parse(dto.tagName) ?: return null
        if (version <= currentVersion) return null

        val release = LatestRelease(
            tagName = dto.tagName,
            version = version,
            releaseNotes = dto.body.orEmpty(),
            publishedAt = dto.publishedAt,
            assets = dto.assets.map { asset ->
                ReleaseAsset(
                    name = asset.name,
                    downloadUrl = asset.downloadUrl,
                    sizeBytes = asset.size
                )
            }
        )
        UpdateUrlPolicy.validateReleaseAssets(release)
        return release
    }

    fun parseJson(
        rawJson: String,
        json: Json,
        currentVersion: AppVersion
    ): LatestRelease? {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        return parse(dto, currentVersion)
    }
}

/**
 * Parses GitHub's `releases.atom` feed, used as a fallback when the REST API
 * is unavailable, rate limited or temporarily returning 5xx responses.
 */
internal object AtomReleaseParser {

    private val ENTRY_REGEX =
        Regex("<entry(?:\\s[^>]*)?>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
    private val LINK_REGEX = Regex("<link(?:\\s[^>]*)?\\bhref=\"([^\"]+)\"")
    private val CONTENT_REGEX =
        Regex("<content(?:\\s[^>]*)?>(.*?)</content>", RegexOption.DOT_MATCHES_ALL)

    fun parseReleaseNotes(atomXml: String, tagName: String): String? {
        val tagSuffix = "/releases/tag/$tagName"
        return ENTRY_REGEX.findAll(atomXml)
            .map { it.groupValues[1] }
            .firstOrNull { entry ->
                val href = LINK_REGEX.find(entry)?.groupValues?.get(1)
                href != null && href.endsWith(tagSuffix)
            }
            ?.let { entry -> CONTENT_REGEX.find(entry)?.groupValues?.get(1) }
            ?.let(::decodeXmlEntities)
            ?.let(::htmlToPlainText)
            ?.takeIf { it.isNotBlank() }
    }
}

private val XML_ENTITY_REGEX =
    Regex("&(#x[0-9a-fA-F]+|#[0-9]+|lt|gt|amp|quot|apos);")
private val HTML_ENTITY_REGEX =
    Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]+);")

private fun decodeXmlEntities(text: String): String =
    XML_ENTITY_REGEX.replace(text) { match ->
        when (val entity = match.groupValues[1]) {
            "lt" -> "<"
            "gt" -> ">"
            "amp" -> "&"
            "quot" -> "\""
            "apos" -> "'"
            else -> decodeNumericEntity(entity) ?: match.value
        }
    }

private fun decodeHtmlEntities(text: String): String =
    HTML_ENTITY_REGEX.replace(text) { match ->
        val entity = match.groupValues[1]
        when (entity.lowercase()) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            "ndash" -> "–"
            "mdash" -> "—"
            "hellip" -> "…"
            "lsquo" -> "‘"
            "rsquo" -> "’"
            "ldquo" -> "“"
            "rdquo" -> "”"
            else -> decodeNumericEntity(entity) ?: match.value
        }
    }

private fun decodeNumericEntity(entity: String): String? {
    if (!entity.startsWith("#")) return null
    val codePoint = if (entity.startsWith("#x") || entity.startsWith("#X")) {
        entity.substring(2).toIntOrNull(16)
    } else {
        entity.substring(1).toIntOrNull()
    } ?: return null
    if (!Character.isValidCodePoint(codePoint)) return null
    return String(Character.toChars(codePoint))
}

private val HTML_BREAK_REGEX = Regex("(?i)<br\\s*/?>")
private val HTML_BLOCK_END_REGEX =
    Regex("(?i)</(?:p|div|h[1-6]|ul|ol|blockquote|pre|tr|table)>")
private val HTML_LIST_ITEM_START_REGEX = Regex("(?i)<li(?:\\s[^>]*)?>")
private val HTML_LIST_ITEM_END_REGEX = Regex("(?i)</li>")
private val HTML_TABLE_CELL_END_REGEX = Regex("(?i)</t[dh]>")
private val HTML_TAG_REGEX = Regex("<[^>]+>")
private val HTML_SPACE_REGEX = Regex("[\\t\\u00A0 ]+")
private val MULTI_BLANK_LINE_REGEX = Regex("\\n{3,}")

/** Converts release-note HTML from GitHub's Atom feed into readable plain text. */
fun htmlToPlainText(html: String): String {
    val stripped = html
        .replace(HTML_BREAK_REGEX, "\n")
        .replace(HTML_BLOCK_END_REGEX, "\n")
        .replace(HTML_LIST_ITEM_START_REGEX, "\n• ")
        .replace(HTML_LIST_ITEM_END_REGEX, "")
        .replace(HTML_TABLE_CELL_END_REGEX, " ")
        .replace(HTML_TAG_REGEX, "")
    return decodeHtmlEntities(stripped)
        .lines()
        .map { line -> line.replace(HTML_SPACE_REGEX, " ").trim() }
        .joinToString("\n")
        .replace(MULTI_BLANK_LINE_REGEX, "\n\n")
        .trim()
}

/**
 * Parses the contents of a `sha256sum` file such as
 * `<64 hex chars>  yekun-v100.02-release.apk\n`.
 * Returns a lowercase 64-character hex digest or null when malformed.
 */
fun parseSha256File(content: String): String? {
    val firstLine = content.lineSequence().firstOrNull()?.trim().orEmpty()
    if (firstLine.isEmpty()) return null
    val token = firstLine.split(Regex("\\s+")).firstOrNull()?.lowercase() ?: return null
    return token.takeIf(::isValidSha256Hex)
}

fun isValidSha256Hex(value: String): Boolean =
    value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
}

fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { byte -> "%02x".format(byte) }
