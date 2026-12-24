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
 * Parses the contents of a `sha256sum` file such as
 * `<64 hex chars>  yekun-v100.02-release.apk\n`.
 * Returns a lowercase 64-character hex digest or null when malformed.
 */
fun parseSha256File(content: String): String? {
    val firstLine = content.lineSequence().firstOrNull()?.trim().orEmpty()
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
