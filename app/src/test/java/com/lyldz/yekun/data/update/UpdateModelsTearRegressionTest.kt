package com.lyldz.yekun.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateModelsTearRegressionTest {

    @Test
    fun appVersionParse_rejectsVersionCodeOverflow() {
        listOf("21474837.48", "99999999.99", "1.2147483647", "1.21474836.48").forEach { raw ->
            assertNull("Expected overflow rejection for $raw", AppVersion.parse(raw))
        }
    }

    @Test
    fun appVersionParse_keepsInRangeVersionCodes() {
        val version = AppVersion.parse("v100.06")
        assertNotNull(version)
        assertEquals(listOf(100, 6), version!!.parts)
        assertEquals(10006, version.versionCode)
    }

    @Test
    fun parseSha256File_acceptsUtf8Bom() {
        val hex = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(hex, parseSha256File("\uFEFF$hex  yekun-v100.06-release.apk\n"))
    }

    @Test
    fun htmlToPlainText_decodesUppercaseHexEntityAndRejectsInvalidCodePoints() {
        val plain = htmlToPlainText("A &#X41; B &#0; C &#xD800;")
        assertTrue("Uppercase hex entity should decode", plain.contains("A A B"))
        assertFalse("NUL must not be emitted", plain.contains('\u0000'))
        assertFalse("Surrogate must not be emitted", plain.any { it.isSurrogate() })
    }

    @Test
    fun htmlToPlainText_startsParagraphsOnNewLineWithoutDoublingExistingBreaks() {
        assertEquals("a\nb\nc", htmlToPlainText("<br>a<br/>b<p>c</p>"))
        assertEquals(
            "Fixes & changes\nUse <b> safely.\n\n• One\n• Two",
            htmlToPlainText(
                "<h2>Fixes &amp; changes</h2><p>Use <code>&lt;b&gt;</code> &nbsp; safely.</p>" +
                    "<ul><li>One</li><li>Two</li></ul>"
            )
        )
    }
}
