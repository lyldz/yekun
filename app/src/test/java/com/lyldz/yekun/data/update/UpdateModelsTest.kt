package com.lyldz.yekun.data.update

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class UpdateModelsTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun parse_acceptsLeadingVAndNormalizes() {
        val version = AppVersion.parse("v100.02")
        assertNotNull(version)
        assertEquals(listOf(100, 2), version!!.parts)
        assertEquals("100.2", version.normalized)
        assertEquals(10002, version.versionCode)
    }

    @Test
    fun compare_treatsZeroPaddedSegmentsAsEqual() {
        assertEquals(0, AppVersion.parse("v100.02")!!.compareTo(AppVersion.parse("100.2")!!))
        assertEquals(0, AppVersion.parse("100.02")!!.compareTo(AppVersion.parse("100.02.0")!!))
    }

    @Test
    fun compare_ordersNewerVersionsAboveOlderOnes() {
        assertTrue(AppVersion.parse("100.03")!! > AppVersion.parse("100.02")!!)
        assertTrue(AppVersion.parse("101.0")!! > AppVersion.parse("100.99")!!)
        assertTrue(AppVersion.parse("100.10")!! > AppVersion.parse("100.02")!!)
    }

    @Test
    fun parse_rejectsMalformedVersions() {
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("v"))
        assertNull(AppVersion.parse("100.02-beta"))
        assertNull(AppVersion.parse("abc"))
        assertNull(AppVersion.parse("100..2"))
        assertNull(AppVersion.parse("100.99999999999"))
    }

    @Test
    fun parseRelease_newerTagReturnsReleaseWithAssets() {
        val body = """
            {
              "tag_name": "v100.03",
              "name": "Yekün v100.03",
              "body": "## Değişiklikler\n- Hata düzeltmeleri",
              "draft": false,
              "prerelease": false,
              "published_at": "2026-12-24T10:00:00Z",
              "assets": [
                {"name": "yekun-v100.03-release.apk", "browser_download_url": "https://example.com/app.apk", "size": 12345},
                {"name": "yekun-v100.03-release.apk.sha256", "browser_download_url": "https://example.com/app.sha256", "size": 80}
              ]
            }
        """.trimIndent()

        val release = ReleaseParser.parseJson(body, json, AppVersion.parse("100.02")!!)
        assertNotNull(release)
        assertEquals("v100.03", release!!.tagName)
        assertEquals("100.03", release.versionName)
        assertEquals(10003, release.versionCode)
        assertEquals("yekun-v100.03-release.apk", release.apkAsset?.name)
        assertEquals("yekun-v100.03-release.apk.sha256", release.sha256Asset?.name)
        assertEquals(12345L, release.apkSizeBytes)
        assertTrue(release.releaseNotes.contains("Hata düzeltmeleri"))
    }

    @Test
    fun parseRelease_equalOrOlderTagReturnsNull() {
        val equal = releaseJson(tag = "v100.02")
        val older = releaseJson(tag = "v100.01")
        val current = AppVersion.parse("100.02")!!
        assertNull(ReleaseParser.parseJson(equal, json, current))
        assertNull(ReleaseParser.parseJson(older, json, current))
    }

    @Test
    fun parseRelease_skipsPrereleaseAndDraft() {
        val current = AppVersion.parse("100.02")!!
        assertNull(
            ReleaseParser.parseJson(
                releaseJson(tag = "v100.03", prerelease = true),
                json,
                current
            )
        )
        assertNull(
            ReleaseParser.parseJson(
                releaseJson(tag = "v100.03", draft = true),
                json,
                current
            )
        )
    }

    @Test
    fun parseSha256File_extractsFirstTokenAndLowercases() {
        val hex = "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"
        val parsed = parseSha256File("$hex  yekun-v100.02-release.apk\n")
        assertEquals(hex.lowercase(), parsed)
    }

    @Test
    fun parseSha256File_handlesDoubleSpacesAndCrLf() {
        val hex = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        val parsed = parseSha256File("$hex   yekun-v100.02-release.apk\r\n")
        assertEquals(hex, parsed)
    }

    @Test
    fun parseSha256File_rejectsMalformedDigest() {
        assertNull(parseSha256File(""))
        assertNull(parseSha256File("not-a-hash  yekun-v100.02-release.apk"))
        assertNull(parseSha256File("abcd  yekun-v100.02-release.apk"))
        assertNull(parseSha256File("z${"0".repeat(63)}  yekun-v100.02-release.apk"))
    }

    @Test
    fun sha256Hex_matchesKnownVector() {
        val file = File(Files.createTempFile("yekun-sha", ".txt").toUri())
        try {
            file.writeText("abc")
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                sha256Hex(file)
            )
        } finally {
            file.delete()
        }
    }

    @Test
    fun isValidSha256Hex_rejectsNonHexAndWrongLength() {
        assertTrue(isValidSha256Hex("a".repeat(64)))
        assertFalse(isValidSha256Hex("A".repeat(64)))
        assertFalse(isValidSha256Hex("a".repeat(63)))
        assertFalse(isValidSha256Hex("g".repeat(64)))
    }

    private fun releaseJson(tag: String, prerelease: Boolean = false, draft: Boolean = false): String =
        """
        {
          "tag_name": "$tag",
          "body": "notes",
          "draft": $draft,
          "prerelease": $prerelease,
          "assets": []
        }
        """.trimIndent()
}
