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
}
