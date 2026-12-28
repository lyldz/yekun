package com.lyldz.yekun

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YekunApplicationTest {

    @Test
    fun clearLocalArtifacts_removesExportsAndUpdates_keepsOtherFiles() {
        val app = ApplicationProvider.getApplicationContext<YekunApplication>()
        val exportsDir = File(app.cacheDir, "exports").apply { mkdirs() }
        val exportFile = File(exportsDir, "yekun_kasa_tum.csv").apply { writeText("a,b") }
        val updatesDir = File(app.filesDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "yekun-v100.06.apk").apply { writeText("apk") }
        val otherCache = File(app.cacheDir, "keep.txt").apply { writeText("keep") }
        val otherFiles = File(app.filesDir, "yekun_other.txt").apply { writeText("keep") }

        app.clearLocalArtifacts()

        assertFalse(exportsDir.exists())
        assertFalse(exportFile.exists())
        assertFalse(updatesDir.exists())
        assertFalse(apkFile.exists())
        assertTrue(otherCache.exists())
        assertTrue(otherFiles.exists())

        // Dizinler yokken tekrar çağrı güvenli olmalı.
        app.clearLocalArtifacts()
    }
}
