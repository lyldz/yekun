package com.lyldz.yekun.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkPackageVerifierTest {

    @Test
    fun validate_acceptsMatchingPackageAndVersion() {
        assertNull(
            ApkPackageVerifier.validate(
                packageName = "com.lyldz.yekun",
                versionCode = 10006L,
                expectedPackageName = "com.lyldz.yekun",
                expectedVersionCode = 10006L
            )
        )
    }

    @Test
    fun validate_rejectsDifferentPackage() {
        val error = ApkPackageVerifier.validate(
            packageName = "com.example.other",
            versionCode = 10006L,
            expectedPackageName = "com.lyldz.yekun",
            expectedVersionCode = 10006L
        )
        assertTrue(error.orEmpty().contains("farklı bir uygulamaya"))
    }

    @Test
    fun validate_rejectsDifferentVersionCode() {
        val error = ApkPackageVerifier.validate(
            packageName = "com.lyldz.yekun",
            versionCode = 10005L,
            expectedPackageName = "com.lyldz.yekun",
            expectedVersionCode = 10006L
        )
        assertEquals("İndirilen APK sürümü beklenen sürümle eşleşmiyor.", error)
    }

    @Test
    fun validateSignatures_acceptsMatchingAndRejectsMismatchOrMissing() {
        val certA = "a".repeat(64)
        val certB = "b".repeat(64)

        assertNull(ApkPackageVerifier.validateSignatures(setOf(certA), setOf(certA)))
        assertNull(
            ApkPackageVerifier.validateSignatures(
                apkSignerSha256s = setOf(certA, certB),
                expectedSignerSha256s = setOf(certA),
                apkHasMultipleSigners = false
            )
        )
        assertTrue(
            ApkPackageVerifier.validateSignatures(setOf(certB), setOf(certA))
                .orEmpty()
                .contains("imza sertifikası")
        )
        assertTrue(
            ApkPackageVerifier.validateSignatures(emptySet(), setOf(certA))
                .orEmpty()
                .contains("APK imza bilgisi")
        )
        assertTrue(
            ApkPackageVerifier.validateSignatures(setOf(certA), emptySet())
                .orEmpty()
                .contains("Kurulu uygulamanın imza bilgisi")
        )
        assertTrue(
            ApkPackageVerifier.validateSignatures(
                apkSignerSha256s = setOf(certA, certB),
                expectedSignerSha256s = setOf(certA),
                apkHasMultipleSigners = true
            ).orEmpty().contains("imza sertifikası")
        )
    }

    @Test
    fun validateArchive_checksPackageVersionAndSignature() {
        val certA = "a".repeat(64)
        val certB = "b".repeat(64)

        assertNull(
            ApkPackageVerifier.validateArchive(
                packageName = "com.lyldz.yekun",
                versionCode = 10007L,
                expectedPackageName = "com.lyldz.yekun",
                expectedVersionCode = 10007L,
                apkSignerSha256s = setOf(certA),
                expectedSignerSha256s = setOf(certA)
            )
        )
        assertTrue(
            ApkPackageVerifier.validateArchive(
                packageName = "com.lyldz.yekun",
                versionCode = 10007L,
                expectedPackageName = "com.lyldz.yekun",
                expectedVersionCode = 10007L,
                apkSignerSha256s = setOf(certB),
                expectedSignerSha256s = setOf(certA)
            ).orEmpty().contains("imza sertifikası")
        )
    }

    @Test
    fun sha256Hex_computesExpectedLowercaseHexDigest() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            ApkPackageVerifier.sha256Hex(ByteArray(0))
        )
    }
}
