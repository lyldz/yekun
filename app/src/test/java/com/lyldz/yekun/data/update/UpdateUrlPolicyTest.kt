package com.lyldz.yekun.data.update

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateUrlPolicyTest {

    private val tag = "v100.03"
    private val apkName = "yekun-$tag-release.apk"
    private val shaName = "$apkName.sha256"
    private val downloadBase = "https://github.com/lyldz/yekun/releases/download/$tag"
    private val apkUrl = "$downloadBase/$apkName"
    private val shaUrl = "$downloadBase/$shaName"
    private val currentAssetUrl = apkUrl.toHttpUrlOrNull()!!

    @Test
    fun assetUrl_acceptsExpectedGitHubDownloadUrls() {
        val apk = UpdateUrlPolicy.requireAssetUrl(apkUrl, tag, apkName, apkName)
        assertEquals("github.com", apk.host)
        assertEquals("/lyldz/yekun/releases/download/$tag/$apkName", apk.encodedPath)

        val sha = UpdateUrlPolicy.requireAssetUrl(shaUrl, tag, shaName, shaName)
        assertEquals("github.com", sha.host)
        assertEquals("/lyldz/yekun/releases/download/$tag/$shaName", sha.encodedPath)
    }

    @Test
    fun assetUrl_acceptsExplicitDefaultHttpsPort() {
        val url = "https://github.com:443/lyldz/yekun/releases/download/$tag/$apkName"

        val parsed = UpdateUrlPolicy.requireAssetUrl(url, tag, apkName, apkName)

        assertEquals("github.com", parsed.host)
        assertEquals(443, parsed.port)
        assertEquals("/lyldz/yekun/releases/download/$tag/$apkName", parsed.encodedPath)
    }

    @Test
    fun assetUrl_rejectsEvilHost() {
        val error = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(
                "https://evil.example/$apkName",
                tag,
                apkName,
                apkName
            )
        }
        assertTrue(error.message.orEmpty().contains("izin"))
    }

    @Test
    fun assetUrl_rejectsHttpScheme() {
        val error = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(
                "http://github.com/lyldz/yekun/releases/download/$tag/$apkName",
                tag,
                apkName,
                apkName
            )
        }
        assertTrue(error.message.orEmpty().contains("izin"))
    }

    @Test
    fun assetUrl_rejectsUserInfoAndNonDefaultPort() {
        val userInfo = "https://user:pass@github.com/lyldz/yekun/releases/download/$tag/$apkName"
        val errorUserInfo = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(userInfo, tag, apkName, apkName)
        }
        assertTrue(errorUserInfo.message.orEmpty().contains("izin"))

        val nonDefaultPort =
            "https://github.com:8443/lyldz/yekun/releases/download/$tag/$apkName"
        val errorPort = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(nonDefaultPort, tag, apkName, apkName)
        }
        assertTrue(errorPort.message.orEmpty().contains("izin"))
    }

    @Test
    fun assetUrl_rejectsQueryAndFragment() {
        val errorQuery = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl("$apkUrl?download=1", tag, apkName, apkName)
        }
        assertTrue(errorQuery.message.orEmpty().contains("uyuşmuyor"))

        val errorFragment = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl("$apkUrl#fragment", tag, apkName, apkName)
        }
        assertTrue(errorFragment.message.orEmpty().contains("uyuşmuyor"))
    }

    @Test
    fun assetUrl_rejectsWrongAssetFileNameInUrl() {
        val error = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(
                "$downloadBase/yanlis-ad.apk",
                tag,
                apkName,
                apkName
            )
        }
        assertTrue(error.message.orEmpty().contains("uyuşmuyor"))
    }

    @Test
    fun assetUrl_rejectsApiHostForAsset() {
        val error = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(
                "https://api.github.com/repos/lyldz/yekun/releases/assets/1",
                tag,
                apkName,
                apkName
            )
        }
        assertTrue(error.message.orEmpty().contains("uyuşmuyor"))
    }

    @Test
    fun assetUrl_rejectsMismatchedAssetNameAndInvalidTag() {
        val errorName = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(apkUrl, tag, "yanlis-ad.apk", apkName)
        }
        assertTrue(errorName.message.orEmpty().contains("uyuşmuyor"))

        val errorTag = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(apkUrl, "v100.03-beta", apkName, apkName)
        }
        assertTrue(errorTag.message.orEmpty().contains("sürüm"))

        val errorWhitespaceTag = expectUpdateFailure {
            UpdateUrlPolicy.requireAssetUrl(apkUrl, " v100.03", apkName, apkName)
        }
        assertTrue(errorWhitespaceTag.message.orEmpty().contains("sürüm"))
    }

    @Test
    fun redirect_acceptsAllowedHostsAndRelativePaths() {
        val releaseAssets = UpdateUrlPolicy.resolveRedirectTarget(
            currentAssetUrl,
            "https://release-assets.githubusercontent.com/github-production-release-asset/abc?sig=xyz"
        )
        assertEquals("release-assets.githubusercontent.com", releaseAssets.host)
        assertEquals("https", releaseAssets.scheme)

        val objects = UpdateUrlPolicy.resolveRedirectTarget(
            currentAssetUrl,
            "https://objects.githubusercontent.com/github-production-release-asset/abc?sig=xyz"
        )
        assertEquals("objects.githubusercontent.com", objects.host)

        val sameRepo = UpdateUrlPolicy.resolveRedirectTarget(
            currentAssetUrl,
            "/lyldz/yekun/releases/download/$tag/$apkName"
        )
        assertEquals("github.com", sameRepo.host)
        assertEquals("/lyldz/yekun/releases/download/$tag/$apkName", sameRepo.encodedPath)

        val api = UpdateUrlPolicy.resolveRedirectTarget(
            currentAssetUrl,
            "https://api.github.com/repos/lyldz/yekun/releases/assets/1"
        )
        assertEquals("api.github.com", api.host)
    }

    @Test
    fun redirect_rejectsEvilHostHttpUserInfoNonDefaultPortAndForeignRepo() {
        val locations = listOf(
            "https://evil.example/steal.apk",
            "http://github.com/lyldz/yekun/releases/download/$tag/$apkName",
            "https://user:pass@github.com/lyldz/yekun/releases/download/$tag/$apkName",
            "https://github.com:8443/lyldz/yekun/releases/download/$tag/$apkName",
            "https://github.com/other/repo/releases/download/$tag/$apkName",
            "//evil.example/steal.apk",
            "http://release-assets.githubusercontent.com/abc"
        )
        locations.forEach { location ->
            val error = expectUpdateFailure {
                UpdateUrlPolicy.resolveRedirectTarget(currentAssetUrl, location)
            }
            val message = error.message.orEmpty()
            assertTrue(
                "Beklenmeyen mesaj ($location): $message",
                message.contains("yönlendirme") || message.contains("izin")
            )
        }
    }

    @Test
    fun redirect_rejectsEmptyAndMalformedLocation() {
        listOf("", "   ", "http://[invalid").forEach { location ->
            expectUpdateFailure {
                UpdateUrlPolicy.resolveRedirectTarget(currentAssetUrl, location)
            }
        }
    }

    @Test
    fun latestTagUrl_acceptsValidTagPaths() {
        assertEquals(
            "v100.03",
            UpdateUrlPolicy.requireLatestTagUrl(
                "https://github.com/lyldz/yekun/releases/tag/v100.03".toHttpUrlOrNull()!!
            )
        )
        assertEquals(
            "v100.03",
            UpdateUrlPolicy.requireLatestTagUrl(
                "https://github.com/lyldz/yekun/releases/tag/v100.03/".toHttpUrlOrNull()!!
            )
        )
        assertEquals(
            "v100.03",
            UpdateUrlPolicy.requireLatestTagUrl(
                "https://github.com/lyldz/yekun/releases/tag/v100.03?x=1".toHttpUrlOrNull()!!
            )
        )
    }

    @Test
    fun latestTagUrl_rejectsNonRedirectForeignAndInvalidPaths() {
        val urls = listOf(
            "https://github.com/lyldz/yekun/releases/latest",
            "https://evil.example/lyldz/yekun/releases/tag/v100.03",
            "http://github.com/lyldz/yekun/releases/tag/v100.03",
            "https://github.com/other/yekun/releases/tag/v100.03",
            "https://github.com/lyldz/yekun/releases/tag/v100.03-beta",
            "https://github.com/lyldz/yekun/releases/tag/v100.03/extra",
            "https://github.com/lyldz/yekun/releases/tag/"
        )
        urls.forEach { raw ->
            expectUpdateFailure {
                UpdateUrlPolicy.requireLatestTagUrl(raw.toHttpUrlOrNull()!!)
            }
        }
    }

    @Test
    fun webReleasesUrl_acceptsRepoReleasesAndRejectsOthers() {
        assertEquals(
            "https://github.com/lyldz/yekun/releases",
            UpdateUrlPolicy.requireWebReleasesUrl("https://github.com/lyldz/yekun/releases")
                .toString()
        )
        assertEquals(
            "https://github.com/lyldz/yekun/releases",
            UpdateUrlPolicy.requireWebReleasesUrl("https://github.com/lyldz/yekun/releases/")
                .toString()
        )

        val invalid = listOf(
            "https://evil.example/lyldz/yekun/releases",
            "http://github.com/lyldz/yekun/releases",
            "https://github.com/other/yekun/releases",
            "https://github.com/lyldz/yekun/releases?x=1",
            "https://api.github.com/repos/lyldz/yekun/releases"
        )
        invalid.forEach { raw ->
            expectUpdateFailure { UpdateUrlPolicy.requireWebReleasesUrl(raw) }
        }
    }

    @Test
    fun requireAllowedUrl_acceptsGitHubHostsAndRejectsUnsafeForms() {
        assertTrue(
            UpdateUrlPolicy.isAllowedUrl(
                "https://api.github.com/repos/lyldz/yekun/releases/latest".toHttpUrlOrNull()!!
            )
        )
        assertTrue(
            UpdateUrlPolicy.isAllowedUrl(
                "https://github.com/lyldz/yekun/releases.atom".toHttpUrlOrNull()!!
            )
        )
        assertTrue(
            UpdateUrlPolicy.isAllowedUrl(
                "https://objects.githubusercontent.com/x".toHttpUrlOrNull()!!
            )
        )
        assertTrue(
            UpdateUrlPolicy.isAllowedUrl(
                "https://release-assets.githubusercontent.com/x".toHttpUrlOrNull()!!
            )
        )
        assertFalse(UpdateUrlPolicy.isAllowedUrl("http://github.com/x".toHttpUrlOrNull()!!))
        assertFalse(UpdateUrlPolicy.isAllowedUrl("https://evil.example/x".toHttpUrlOrNull()!!))
        assertFalse(
            UpdateUrlPolicy.isAllowedUrl("https://user@github.com/x".toHttpUrlOrNull()!!)
        )
        assertFalse(
            UpdateUrlPolicy.isAllowedUrl("https://github.com:8443/x".toHttpUrlOrNull()!!)
        )

        val error = expectUpdateFailure {
            UpdateUrlPolicy.requireAllowedUrl("not a url", "Mesaj")
        }
        assertTrue(error.message.orEmpty().contains("geçersiz"))
    }

    @Test
    fun apkIdentity_acceptsMatchingNewerIdentity() {
        val installed = installedIdentity()
        val archive = installed.copy(versionCode = 10006L)

        ApkIdentityPolicy.validate(
            archive = archive,
            installed = installed,
            expectedPackageName = installed.packageName,
            currentVersionCode = installed.versionCode
        )
    }

    @Test
    fun apkIdentity_acceptsMultipleSignersRegardlessOfOrder() {
        val installed = installedIdentity().copy(
            signerSha256Digests = setOf("b".repeat(64), "a".repeat(64))
        )
        val archive = installedIdentity().copy(
            versionCode = 10006L,
            signerSha256Digests = setOf("a".repeat(64), "b".repeat(64))
        )

        ApkIdentityPolicy.validate(
            archive = archive,
            installed = installed,
            expectedPackageName = installed.packageName,
            currentVersionCode = installed.versionCode
        )
    }

    @Test
    fun apkIdentity_rejectsPackageAndVersionMismatch() {
        val installed = installedIdentity()
        val errorPackage = expectUpdateFailure {
            ApkIdentityPolicy.validate(
                archive = installed.copy(packageName = "com.evil.app", versionCode = 10006L),
                installed = installed,
                expectedPackageName = installed.packageName,
                currentVersionCode = installed.versionCode
            )
        }
        assertTrue(errorPackage.message.orEmpty().contains("farklı"))

        listOf(10005L, 10004L).forEach { version ->
            val errorVersion = expectUpdateFailure {
                ApkIdentityPolicy.validate(
                    archive = installed.copy(versionCode = version),
                    installed = installed,
                    expectedPackageName = installed.packageName,
                    currentVersionCode = installed.versionCode
                )
            }
            assertTrue(errorVersion.message.orEmpty().contains("yeni değil"))
        }
    }

    @Test
    fun apkIdentity_rejectsMissingAndMismatchedSigners() {
        val installed = installedIdentity()
        val archive = installed.copy(versionCode = 10006L)

        val errorMismatch = expectUpdateFailure {
            ApkIdentityPolicy.validate(
                archive = archive,
                installed = installed.copy(signerSha256Digests = setOf("b".repeat(64))),
                expectedPackageName = installed.packageName,
                currentVersionCode = installed.versionCode
            )
        }
        assertTrue(errorMismatch.message.orEmpty().contains("imza"))

        val errorMissingArchive = expectUpdateFailure {
            ApkIdentityPolicy.validate(
                archive = archive.copy(signerSha256Digests = emptySet()),
                installed = installed,
                expectedPackageName = installed.packageName,
                currentVersionCode = installed.versionCode
            )
        }
        assertTrue(errorMissingArchive.message.orEmpty().contains("imza bilgisi"))

        val errorMissingInstalled = expectUpdateFailure {
            ApkIdentityPolicy.validate(
                archive = archive,
                installed = installed.copy(signerSha256Digests = emptySet()),
                expectedPackageName = installed.packageName,
                currentVersionCode = installed.versionCode
            )
        }
        assertTrue(errorMissingInstalled.message.orEmpty().contains("imza bilgisi"))
    }

    private fun installedIdentity(): ApkIdentity = ApkIdentity(
        packageName = "com.lyldz.yekun",
        versionCode = 10005L,
        signerSha256Digests = setOf("a".repeat(64))
    )

    private fun expectUpdateFailure(block: () -> Unit): UpdateException {
        try {
            block()
        } catch (error: UpdateException) {
            return error
        }
        throw AssertionError("UpdateException bekleniyordu.")
    }
}
