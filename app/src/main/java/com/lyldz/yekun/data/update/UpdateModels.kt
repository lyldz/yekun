package com.lyldz.yekun.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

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
        get() = computeVersionCode(parts)
            ?: throw IllegalArgumentException("Sürüm kodu Int aralığını aşıyor: $normalized")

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
            if (computeVersionCode(parts) == null) return null
            return AppVersion(parts)
        }

        /**
         * Folds dotted segments into the integer versionCode convention while
         * refusing values that do not fit into an `Int` instead of wrapping.
         */
        private fun computeVersionCode(parts: List<Int>): Int? {
            var acc = 0L
            for (part in parts) {
                if (part < 0 || acc > (Int.MAX_VALUE - part) / 100L) return null
                acc = acc * 100L + part
            }
            return acc.toInt()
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

internal object ReleaseParser {

    fun parse(dto: GitHubReleaseDto, currentVersion: AppVersion): LatestRelease? {
        if (dto.draft || dto.prerelease) return null
        val version = AppVersion.parse(dto.tagName) ?: return null
        if (version <= currentVersion) return null

        return LatestRelease(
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
    Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|lt|gt|amp|quot|apos);")
private val HTML_ENTITY_REGEX =
    Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]+);")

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
    if (codePoint == 0 || codePoint in 0xD800..0xDFFF) return null
    return String(Character.toChars(codePoint))
}

private val HTML_BREAK_REGEX = Regex("(?i)<br\\s*/?>")
private val HTML_BLOCK_START_REGEX =
    Regex("(?i)(?<!\\n)<(?:p|div|h[1-6]|ul|ol|blockquote|pre|tr|table)(?:\\s[^>]*)?>")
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
        .replace(HTML_BLOCK_START_REGEX, "\n")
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
    val firstLine = content.removePrefix("\uFEFF").lineSequence().firstOrNull()?.trim().orEmpty()
    if (firstLine.isEmpty()) return null
    val token = firstLine.split(Regex("\\s+")).firstOrNull()?.lowercase() ?: return null
    return token.takeIf { value ->
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
    }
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
