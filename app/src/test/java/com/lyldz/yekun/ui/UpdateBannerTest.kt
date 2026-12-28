package com.lyldz.yekun.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateBannerTest {

    @Test
    fun shouldShowUpdateBanner_forAvailableErrorAndReadyWithBannerFlag() {
        val available = UpdateUiState(phase = UpdatePhase.AVAILABLE, showBanner = true)
        assertTrue(shouldShowUpdateBanner(available))
        assertTrue(shouldShowUpdateBanner(available.copy(phase = UpdatePhase.ERROR)))
        assertTrue(shouldShowUpdateBanner(available.copy(phase = UpdatePhase.READY_TO_INSTALL)))
        assertFalse(shouldShowUpdateBanner(available.copy(showBanner = false)))
        assertFalse(shouldShowUpdateBanner(available.copy(phase = UpdatePhase.DOWNLOADING)))
        assertFalse(shouldShowUpdateBanner(available.copy(phase = UpdatePhase.IDLE)))
    }

    @Test
    fun formatLatestVersion_normalizesOptionalLeadingV() {
        assertEquals("v100.03", formatLatestVersion("100.03"))
        assertEquals("v100.03", formatLatestVersion("v100.03"))
        assertNull(formatLatestVersion(null))
        assertNull(formatLatestVersion("   "))
    }

    @Test
    fun updateProgressPercent_clampsAndRounds() {
        assertEquals(0, updateProgressPercent(-1f))
        assertEquals(0, updateProgressPercent(0f))
        assertEquals(43, updateProgressPercent(0.425f))
        assertEquals(100, updateProgressPercent(1f))
        assertEquals(100, updateProgressPercent(5f))
    }

    @Test
    fun markdownToPlainText_stripsCommonReleaseNoteMarkers() {
        val markdown = """
            ## Değişiklikler
            - **Yeni** özellik
            - `kod` düzeltmesi
            __Kalın__
        """.trimIndent()

        assertEquals(
            "Değişiklikler\n• Yeni özellik\n• kod düzeltmesi\nKalın",
            markdownToPlainText(markdown)
        )
    }
}
