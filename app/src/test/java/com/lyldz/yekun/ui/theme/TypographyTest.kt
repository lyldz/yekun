package com.lyldz.yekun.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JUnit guard for U-11: all 15 M3 styles are explicitly defined with
 * `tnum`, the single SansSerif family, 400–700 weights and a ≥12 sp label.
 */
class TypographyTest {

    private val styles: List<Pair<String, TextStyle>> = listOf(
        "displayLarge" to YekunTypography.displayLarge,
        "displayMedium" to YekunTypography.displayMedium,
        "displaySmall" to YekunTypography.displaySmall,
        "headlineLarge" to YekunTypography.headlineLarge,
        "headlineMedium" to YekunTypography.headlineMedium,
        "headlineSmall" to YekunTypography.headlineSmall,
        "titleLarge" to YekunTypography.titleLarge,
        "titleMedium" to YekunTypography.titleMedium,
        "titleSmall" to YekunTypography.titleSmall,
        "bodyLarge" to YekunTypography.bodyLarge,
        "bodyMedium" to YekunTypography.bodyMedium,
        "bodySmall" to YekunTypography.bodySmall,
        "labelLarge" to YekunTypography.labelLarge,
        "labelMedium" to YekunTypography.labelMedium,
        "labelSmall" to YekunTypography.labelSmall
    )

    @Test
    fun everyM3StyleIsExplicitlyDefinedAndEnablesTabularFigures() {
        assertEquals("all 15 M3 styles must be listed", 15, styles.size)
        styles.forEach { (name, style) ->
            assertEquals("$name must enable tnum", "tnum", style.fontFeatureSettings)
        }
    }

    @Test
    fun everyStyleUsesTheSingleSansSerifFamily() {
        styles.forEach { (name, style) ->
            assertNotNull("$name fontFamily must be explicit", style.fontFamily)
            assertEquals("$name must use SansSerif", FontFamily.SansSerif, style.fontFamily)
        }
    }

    @Test
    fun weightsStayWithin400To700() {
        styles.forEach { (name, style) ->
            val weight = style.fontWeight
            assertNotNull("$name fontWeight must be explicit", weight)
            val actualWeight = weight ?: FontWeight.Normal
            assertTrue(
                "$name weight ${actualWeight.weight} is outside the 400–700 band",
                actualWeight.weight in 400..700
            )
            assertTrue("$name must not use ExtraBold (800)", actualWeight != FontWeight.ExtraBold)
        }
    }

    @Test
    fun everyStyleHasExplicitReadableFontSizeAndLineHeight() {
        styles.forEach { (name, style) ->
            assertTrue("$name fontSize must be explicit", style.fontSize.value > 0f && !style.fontSize.value.isNaN())
            assertTrue("$name lineHeight must be explicit", style.lineHeight.value > 0f && !style.lineHeight.value.isNaN())
            assertTrue(
                "$name lineHeight ${style.lineHeight.value} < fontSize ${style.fontSize.value}",
                style.lineHeight.value >= style.fontSize.value
            )
        }
    }

    @Test
    fun smallestLabelIsAtLeast12sp() {
        val labelSmall = YekunTypography.labelSmall
        assertTrue(
            "labelSmall is ${labelSmall.fontSize.value} sp; must be ≥ 12 sp",
            labelSmall.fontSize.value >= 12f
        )
        assertTrue(
            "labelSmall lineHeight ${labelSmall.lineHeight.value} must be ≥ 16 sp",
            labelSmall.lineHeight.value >= 16f
        )
    }

    @Test
    fun previouslyMissingStylesAreNoLongerM3Defaults() {
        // M3 defaults for these styles have fontFeatureSettings = null; defining
        // them here with tnum proves they no longer fall back to the M3 default.
        listOf(
            "displaySmall" to YekunTypography.displaySmall,
            "headlineLarge" to YekunTypography.headlineLarge,
            "titleSmall" to YekunTypography.titleSmall,
            "bodySmall" to YekunTypography.bodySmall
        ).forEach { (name, style) ->
            assertEquals("$name must carry tnum", "tnum", style.fontFeatureSettings)
            assertEquals("$name must use SansSerif", FontFamily.SansSerif, style.fontFamily)
        }
    }
}
