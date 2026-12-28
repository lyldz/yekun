package com.lyldz.yekun.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-JUnit WCAG 2.x guard for the UI tokens (U-03 / U-04 / U-06 / U-11).
 *
 * It reads the real [BuckwheatLightExtras], [OledDarkExtras] and the output of
 * [buildDynamicExtras] for tone-accurate representative dynamic schemes, so any
 * future token edit that drops body-size text below 4.5:1 (or UI indicators below
 * 3:1 where noted) fails the build without needing Compose/Android runtime.
 */
class ThemeContrastTest {

    // --- Representative Material You dynamic schemes (tone-accurate) ----------
    // Light: surfaceContainerLowest ~tone 100, Low ~tone 96 (cards), Container
    // ~tone 94 (canvas), High ~tone 92 (dialog). Error ramp is fixed by Material.
    private val dynamicLightScheme = lightColorScheme(
        primary = Color(0xFF8E4A5B),
        onPrimary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF4DDE2),
        onSecondaryContainer = Color(0xFF3A0716),
        surfaceContainerLowest = Color(0xFFFFFBFA),
        surfaceContainerLow = Color(0xFFF7F2F0),
        surfaceContainer = Color(0xFFF0EAE8),
        surfaceContainerHigh = Color(0xFFEAE4E2),
        surfaceContainerHighest = Color(0xFFE4DEDC),
        onSurface = Color(0xFF1D1B1E),
        onSurfaceVariant = Color(0xFF4A4548),
        outline = Color(0xFF857375),
        outlineVariant = Color(0xFFD8C2C4),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002)
    )

    // Dark: Low ~tone 10 (cards), Container ~tone 12 (elevated), High ~tone 17
    // (key surface / dialog), Lowest ~tone 4 (canvas).
    private val dynamicDarkScheme = darkColorScheme(
        primary = Color(0xFFFFB1C1),
        onPrimary = Color(0xFF561D2B),
        secondaryContainer = Color(0xFF5E2A38),
        onSecondaryContainer = Color(0xFFFFD9E0),
        surfaceContainerLowest = Color(0xFF141012),
        surfaceContainerLow = Color(0xFF1F1B1D),
        surfaceContainer = Color(0xFF231F21),
        surfaceContainerHigh = Color(0xFF2E2A2C),
        surfaceContainerHighest = Color(0xFF393537),
        onSurface = Color(0xFFE9E0E2),
        onSurfaceVariant = Color(0xFFD5C2C5),
        outline = Color(0xFF9F8C8F),
        outlineVariant = Color(0xFF524345),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6)
    )

    private val dynamicLight: YekunColors
        get() = buildDynamicExtras(isDark = false, colorScheme = dynamicLightScheme)

    private val dynamicDark: YekunColors
        get() = buildDynamicExtras(isDark = true, colorScheme = dynamicDarkScheme)

    // --- Light (Buckwheat) ---------------------------------------------------

    @Test
    fun lightTheme_bodyTextAndSemanticPairsMeetAA() {
        val e = BuckwheatLightExtras
        val s = BuckwheatLightScheme

        assertPair("keyContent/topCard", e.keyContent, e.topCardSurface)
        assertPair("keyContent/elevatedCard", e.keyContent, e.elevatedCard)
        assertPair("keyContent/canvas", e.keyContent, e.canvasBackground)
        assertPair("keyContent/keySurface", e.keyContent, e.keySurface)
        assertPair("mutedText/topCard", e.mutedText, e.topCardSurface)
        assertPair("mutedText/elevatedCard", e.mutedText, e.elevatedCard)
        assertPair("mutedText/canvas", e.mutedText, e.canvasBackground)
        assertPair("mutedText/dialog", e.mutedText, s.surfaceContainerHigh)
        assertPair("mutedText/bottomSheet", e.mutedText, s.surfaceContainerLow)

        // L12/L13: income on cards and income confirm ink (opaque, full-alpha use).
        assertPair("incomeColor/topCard", e.incomeColor, e.topCardSurface)
        assertPair("incomeColor/elevatedCard", e.incomeColor, e.elevatedCard)
        assertPair("incomeOnColor/incomeColor", e.incomeOnColor, e.incomeColor)
        assertPair("confirmContent/confirmSurface", e.confirmContent, e.confirmSurface)
        assertPair("expenseColor/topCard", e.expenseColor, e.topCardSurface)
        assertPair("expenseColor/elevatedCard", e.expenseColor, e.elevatedCard)
        assertPair("expenseColor/canvas", e.expenseColor, e.canvasBackground)

        // Balance accents + warning text.
        assertPair("glowHealthy/topCard", e.glowHealthy, e.topCardSurface)
        assertPair("glowHealthy/elevatedCard", e.glowHealthy, e.elevatedCard)
        assertPair("glowWarning/topCard", e.glowWarning, e.topCardSurface)
        assertPair("glowWarning/elevatedCard", e.glowWarning, e.elevatedCard)
        assertPair("glowNegative/topCard", e.glowNegative, e.topCardSurface)
        assertPair("glowNegative/elevatedCard", e.glowNegative, e.elevatedCard)
        assertPair("warningText/topCard", e.warningText, e.topCardSurface)
        assertPair("warningText/elevatedCard", e.warningText, e.elevatedCard)
        assertPair("warningText/dialog", e.warningText, s.surfaceContainerHigh)

        // Pills, keys and chips.
        assertPair(
            "warningPillContent/warningPillContainer",
            e.warningPillContent,
            e.warningPillContainer
        )
        assertPair("backspaceContent/backspaceSurface", e.backspaceContent, e.backspaceSurface)
        assertPair("chipUnselectedFg/chipUnselectedBg", e.chipUnselectedFg, e.chipUnselectedBg)
        assertPair("chipSelectedFg/chipSelectedBg", e.chipSelectedFg, e.chipSelectedBg)
    }

    @Test
    fun lightTheme_errorAndReportBadgesMeetAA() {
        val e = BuckwheatLightExtras
        val s = BuckwheatLightScheme

        // L28: restore REPLACE_ALL warning sits on M3 AlertDialog surfaceContainerHigh.
        assertPair("error/dialog", s.error, s.surfaceContainerHigh)
        assertPair("error/elevatedCard", s.error, e.elevatedCard)
        assertPair("error/bottomSheet", s.error, s.surfaceContainerLow)
        assertPair("onError/error", s.onError, s.error)
        // M3 FilterChip selected label/container (U-18 surface).
        assertPair(
            "onSecondaryContainer/secondaryContainer",
            s.onSecondaryContainer,
            s.secondaryContainer
        )

        // L19/L20/L21: 15 % accent badges in the report hero card.
        assertBadge("report 'Harcanan' badge", e.expenseColor, e.elevatedCard)
        assertBadge("report 'Kalan' healthy badge", e.glowHealthy, e.elevatedCard)
        assertBadge("report 'Kalan' warning badge", e.glowWarning, e.elevatedCard)
        assertBadge("report 'Kalan' negative badge", e.glowNegative, e.elevatedCard)
    }

    // --- Dark (OLED): already AA, pinned so U-04 does not regress it ---------

    @Test
    fun darkTheme_bodyTextAndSemanticPairsMeetAA() {
        val e = OledDarkExtras
        val s = OledDarkScheme

        assertPair("keyContent/topCard", e.keyContent, e.topCardSurface)
        assertPair("keyContent/elevatedCard", e.keyContent, e.elevatedCard)
        assertPair("keyContent/canvas", e.keyContent, e.canvasBackground)
        assertPair("keyContent/keySurface", e.keyContent, e.keySurface)
        assertPair("mutedText/topCard", e.mutedText, e.topCardSurface)
        assertPair("mutedText/elevatedCard", e.mutedText, e.elevatedCard)
        assertPair("mutedText/canvas", e.mutedText, e.canvasBackground)
        assertPair("mutedText/dialog", e.mutedText, s.surfaceContainerHigh)
        assertPair("mutedText/bottomSheet", e.mutedText, s.surfaceContainerLow)

        assertPair("incomeColor/topCard", e.incomeColor, e.topCardSurface)
        assertPair("incomeColor/elevatedCard", e.incomeColor, e.elevatedCard)
        assertPair("incomeOnColor/incomeColor", e.incomeOnColor, e.incomeColor)
        assertPair("confirmContent/confirmSurface", e.confirmContent, e.confirmSurface)
        assertPair("expenseColor/topCard", e.expenseColor, e.topCardSurface)
        assertPair("expenseColor/elevatedCard", e.expenseColor, e.elevatedCard)
        assertPair("expenseColor/canvas", e.expenseColor, e.canvasBackground)

        assertPair("glowHealthy/topCard", e.glowHealthy, e.topCardSurface)
        assertPair("glowHealthy/elevatedCard", e.glowHealthy, e.elevatedCard)
        assertPair("glowWarning/topCard", e.glowWarning, e.topCardSurface)
        assertPair("glowWarning/elevatedCard", e.glowWarning, e.elevatedCard)
        assertPair("glowWarning/dialog", e.glowWarning, s.surfaceContainerHigh)
        assertPair("glowNegative/topCard", e.glowNegative, e.topCardSurface)
        assertPair("glowNegative/elevatedCard", e.glowNegative, e.elevatedCard)
        assertPair("warningText/topCard", e.warningText, e.topCardSurface)
        assertPair("warningText/elevatedCard", e.warningText, e.elevatedCard)
        assertPair("warningText/dialog", e.warningText, s.surfaceContainerHigh)

        assertPair(
            "warningPillContent/warningPillContainer",
            e.warningPillContent,
            e.warningPillContainer
        )
        assertPair("backspaceContent/backspaceSurface", e.backspaceContent, e.backspaceSurface)
        assertPair("chipUnselectedFg/chipUnselectedBg", e.chipUnselectedFg, e.chipUnselectedBg)
        assertPair("chipSelectedFg/chipSelectedBg", e.chipSelectedFg, e.chipSelectedBg)

        assertPair("error/dialog", s.error, s.surfaceContainerHigh)
        assertPair("error/elevatedCard", s.error, e.elevatedCard)
        assertPair("error/bottomSheet", s.error, s.surfaceContainerLow)
        assertPair("onError/error", s.onError, s.error)
        assertPair(
            "onSecondaryContainer/secondaryContainer",
            s.onSecondaryContainer,
            s.secondaryContainer
        )

        assertBadge("report 'Harcanan' badge", e.expenseColor, e.elevatedCard)
        assertBadge("report 'Kalan' healthy badge", e.glowHealthy, e.elevatedCard)
        assertBadge("report 'Kalan' warning badge", e.glowWarning, e.elevatedCard)
        assertBadge("report 'Kalan' negative badge", e.glowNegative, e.elevatedCard)
    }

    // --- Dynamic light -------------------------------------------------------

    @Test
    fun dynamicLight_bodyTextAndSemanticPairsMeetAA() {
        val e = dynamicLight
        val s = dynamicLightScheme

        assertFalse("dynamic light must not be dark", e.isDark)
        assertFalse("dynamic must not claim OLED", e.isOled)

        assertPair("keyContent/topCard", e.keyContent, e.topCardSurface)
        assertPair("keyContent/elevatedCard", e.keyContent, e.elevatedCard)
        assertPair("keyContent/canvas", e.keyContent, e.canvasBackground)
        assertPair("keyContent/keySurface", e.keyContent, e.keySurface)
        assertPair("mutedText/topCard", e.mutedText, e.topCardSurface)
        assertPair("mutedText/elevatedCard", e.mutedText, e.elevatedCard)
        assertPair("mutedText/canvas", e.mutedText, e.canvasBackground)
        assertPair("mutedText/keySurface", e.mutedText, e.keySurface)
        assertPair("mutedText/dialog", e.mutedText, s.surfaceContainerHigh)

        assertPair("incomeColor/topCard", e.incomeColor, e.topCardSurface)
        assertPair("incomeColor/elevatedCard", e.incomeColor, e.elevatedCard)
        assertPair("incomeOnColor/incomeColor", e.incomeOnColor, e.incomeColor)
        assertPair("confirmContent/confirmSurface", e.confirmContent, e.confirmSurface)
        assertPair("chipSelectedFg/chipSelectedBg", e.chipSelectedFg, e.chipSelectedBg)
        assertPair("chipUnselectedFg/chipUnselectedBg", e.chipUnselectedFg, e.chipUnselectedBg)

        assertPair("expenseColor/topCard", e.expenseColor, e.topCardSurface)
        assertPair("expenseColor/elevatedCard", e.expenseColor, e.elevatedCard)
        assertPair("expenseColor/canvas", e.expenseColor, e.canvasBackground)
        assertPair("glowHealthy/topCard", e.glowHealthy, e.topCardSurface)
        assertPair("glowHealthy/elevatedCard", e.glowHealthy, e.elevatedCard)
        assertPair("glowWarning/topCard", e.glowWarning, e.topCardSurface)
        assertPair("glowWarning/elevatedCard", e.glowWarning, e.elevatedCard)
        assertPair("glowNegative/topCard", e.glowNegative, e.topCardSurface)
        assertPair("glowNegative/elevatedCard", e.glowNegative, e.elevatedCard)
        assertPair("warningText/topCard", e.warningText, e.topCardSurface)
        assertPair("warningText/elevatedCard", e.warningText, e.elevatedCard)
        assertPair("warningText/dialog", e.warningText, s.surfaceContainerHigh)

        assertPair(
            "warningPillContent/warningPillContainer",
            e.warningPillContent,
            e.warningPillContainer
        )
        assertPair("backspaceContent/backspaceSurface", e.backspaceContent, e.backspaceSurface)

        assertPair("error/dialog", s.error, s.surfaceContainerHigh)
        assertPair("error/elevatedCard", s.error, e.elevatedCard)
        assertPair("onError/error", s.onError, s.error)
        assertPair(
            "onSecondaryContainer/secondaryContainer",
            s.onSecondaryContainer,
            s.secondaryContainer
        )

        assertBadge("report 'Harcanan' badge", e.expenseColor, e.elevatedCard)
        assertBadge("report 'Kalan' healthy badge", e.glowHealthy, e.elevatedCard)
        assertBadge("report 'Kalan' warning badge", e.glowWarning, e.elevatedCard)
        assertBadge("report 'Kalan' negative badge", e.glowNegative, e.elevatedCard)
    }

    // --- Dynamic dark (U-03 regression: no OLED tokens leaking in) -----------

    @Test
    fun dynamicDark_bodyTextAndSemanticPairsMeetAA() {
        val e = dynamicDark
        val s = dynamicDarkScheme

        assertTrue("dynamic dark must be dark", e.isDark)
        assertFalse("dynamic must not claim OLED", e.isOled)

        assertPair("keyContent/topCard", e.keyContent, e.topCardSurface)
        assertPair("keyContent/elevatedCard", e.keyContent, e.elevatedCard)
        assertPair("keyContent/canvas", e.keyContent, e.canvasBackground)
        assertPair("keyContent/keySurface", e.keyContent, e.keySurface)
        assertPair("mutedText/topCard", e.mutedText, e.topCardSurface)
        assertPair("mutedText/elevatedCard", e.mutedText, e.elevatedCard)
        assertPair("mutedText/canvas", e.mutedText, e.canvasBackground)
        assertPair("mutedText/keySurface", e.mutedText, e.keySurface)
        assertPair("mutedText/dialog", e.mutedText, s.surfaceContainerHigh)

        assertPair("incomeColor/topCard", e.incomeColor, e.topCardSurface)
        assertPair("incomeColor/elevatedCard", e.incomeColor, e.elevatedCard)
        assertPair("incomeColor/canvas", e.incomeColor, e.canvasBackground)
        assertPair("incomeOnColor/incomeColor", e.incomeOnColor, e.incomeColor)
        assertPair("confirmContent/confirmSurface", e.confirmContent, e.confirmSurface)
        assertPair("chipSelectedFg/chipSelectedBg", e.chipSelectedFg, e.chipSelectedBg)
        assertPair("chipUnselectedFg/chipUnselectedBg", e.chipUnselectedFg, e.chipUnselectedBg)

        assertPair("expenseColor/topCard", e.expenseColor, e.topCardSurface)
        assertPair("expenseColor/elevatedCard", e.expenseColor, e.elevatedCard)
        assertPair("expenseColor/canvas", e.expenseColor, e.canvasBackground)
        assertPair("glowHealthy/topCard", e.glowHealthy, e.topCardSurface)
        assertPair("glowHealthy/elevatedCard", e.glowHealthy, e.elevatedCard)
        assertPair("glowWarning/topCard", e.glowWarning, e.topCardSurface)
        assertPair("glowWarning/elevatedCard", e.glowWarning, e.elevatedCard)
        assertPair("glowWarning/dialog", e.glowWarning, s.surfaceContainerHigh)
        assertPair("glowNegative/topCard", e.glowNegative, e.topCardSurface)
        assertPair("glowNegative/elevatedCard", e.glowNegative, e.elevatedCard)
        assertPair("warningText/topCard", e.warningText, e.topCardSurface)
        assertPair("warningText/elevatedCard", e.warningText, e.elevatedCard)
        assertPair("warningText/dialog", e.warningText, s.surfaceContainerHigh)

        assertPair(
            "warningPillContent/warningPillContainer",
            e.warningPillContent,
            e.warningPillContainer
        )
        assertPair("backspaceContent/backspaceSurface", e.backspaceContent, e.backspaceSurface)

        assertPair("error/dialog", s.error, s.surfaceContainerHigh)
        assertPair("error/elevatedCard", s.error, e.elevatedCard)
        assertPair("error/canvas", s.error, e.canvasBackground)
        assertPair("onError/error", s.onError, s.error)
        assertPair(
            "onSecondaryContainer/secondaryContainer",
            s.onSecondaryContainer,
            s.secondaryContainer
        )

        assertBadge("report 'Harcanan' badge", e.expenseColor, e.elevatedCard)
        assertBadge("report 'Kalan' healthy badge", e.glowHealthy, e.elevatedCard)
        assertBadge("report 'Kalan' warning badge", e.glowWarning, e.elevatedCard)
        assertBadge("report 'Kalan' negative badge", e.glowNegative, e.elevatedCard)
    }

    // --- U-03: income confirm ink in all four modes --------------------------

    @Test
    fun incomeConfirmInkAndAccentPairsMeetAAInEveryMode() {
        val modes = listOf(
            "light" to BuckwheatLightExtras,
            "oled-dark" to OledDarkExtras,
            "dynamic-light" to dynamicLight,
            "dynamic-dark" to dynamicDark
        )
        modes.forEach { (name, e) ->
            // F-Y1a/F-Y1b: income confirm key (mint bg + dark ink in dark modes,
            // deep green bg + white ink in light modes) must clear AA, not 3:1.
            assertPair("$name incomeOnColor/incomeColor", e.incomeOnColor, e.incomeColor)
            assertPair("$name confirmContent/confirmSurface", e.confirmContent, e.confirmSurface)
            assertPair("$name chipSelectedFg/chipSelectedBg", e.chipSelectedFg, e.chipSelectedBg)
        }
        // Regression for Y1 (white/#18E299 = 1.70:1 in dynamic dark): dynamic
        // dark now carries dark ink, the same as OLED.
        assertEquals(Color(0xFF18E299), dynamicDark.incomeColor)
        assertEquals(Color(0xFF021F13), dynamicDark.incomeOnColor)
        assertEquals(Color(0xFFFFFFFF), BuckwheatLightExtras.incomeOnColor)
        assertEquals(Color(0xFFFFFFFF), dynamicLight.incomeOnColor)
        assertEquals(Color(0xFF021F13), OledDarkExtras.incomeOnColor)
    }

    // --- U-03: dynamic branches follow the scheme for surface-coupled tokens --

    @Test
    fun dynamicBranchesDeriveSurfaceCoupledTokensFromScheme() {
        val light = dynamicLight
        val lightScheme = dynamicLightScheme
        assertEquals(lightScheme.onSurfaceVariant, light.mutedText)
        assertEquals(lightScheme.errorContainer, light.warningPillContainer)
        assertEquals(lightScheme.onErrorContainer, light.warningPillContent)
        assertEquals(lightScheme.errorContainer, light.backspaceSurface)
        assertEquals(lightScheme.onErrorContainer, light.backspaceContent)
        assertEquals(lightScheme.primary, light.confirmSurface)
        assertEquals(lightScheme.onPrimary, light.confirmContent)
        assertEquals(lightScheme.onSurface, light.keyContent)
        assertEquals(lightScheme.surfaceContainerLow, light.elevatedCard)
        assertEquals(lightScheme.surfaceContainerLowest, light.topCardSurface)
        assertEquals(lightScheme.surfaceContainer, light.canvasBackground)
        assertEquals(BuckwheatLightExtras.expenseColor, light.expenseColor)
        assertEquals(BuckwheatLightExtras.glowNegative, light.glowNegative)
        assertEquals(BuckwheatLightExtras.incomeColor, light.incomeColor)
        assertEquals(BuckwheatLightExtras.glowHealthy, light.glowHealthy)
        assertEquals(light.warningText, light.glowWarning)

        val dark = dynamicDark
        val darkScheme = dynamicDarkScheme
        assertEquals(darkScheme.onSurfaceVariant, dark.mutedText)
        assertEquals(darkScheme.errorContainer, dark.warningPillContainer)
        assertEquals(darkScheme.onErrorContainer, dark.warningPillContent)
        assertEquals(darkScheme.errorContainer, dark.backspaceSurface)
        assertEquals(darkScheme.onErrorContainer, dark.backspaceContent)
        assertEquals(darkScheme.primary, dark.confirmSurface)
        assertEquals(darkScheme.onPrimary, dark.confirmContent)
        assertEquals(darkScheme.onSurface, dark.keyContent)
        assertEquals(darkScheme.surfaceContainer, dark.elevatedCard)
        assertEquals(darkScheme.surfaceContainerLow, dark.topCardSurface)
        assertEquals(darkScheme.surfaceContainerLowest, dark.canvasBackground)
        // Dynamic dark derives expense/negative from the scheme error ramp (the
        // OLED coral would drop below AA on the lighter dynamic-dark badge tint).
        assertEquals(darkScheme.error, dark.expenseColor)
        assertEquals(darkScheme.error, dark.glowNegative)
        assertEquals(OledDarkExtras.incomeColor, dark.incomeColor)
        assertEquals(OledDarkExtras.incomeOnColor, dark.incomeOnColor)
        assertEquals(OledDarkExtras.warningText, dark.warningText)
        assertEquals(OledDarkExtras.glowWarning, dark.glowWarning)
    }

    // --- Dynamic fallback (API < 31) -----------------------------------------

    @Test
    fun dynamicFallbackSchemesBeforeAndroid12StillMeetAA() {
        // On API < 31 SYSTEM_DYNAMIC falls back to the static Buckwheat/OLED
        // schemes; buildDynamicExtras must still produce legible dynamic tokens.
        val dark = buildDynamicExtras(isDark = true, colorScheme = OledDarkScheme)
        val light = buildDynamicExtras(isDark = false, colorScheme = BuckwheatLightScheme)

        listOf(
            "dynamic-dark fallback" to dark,
            "dynamic-light fallback" to light
        ).forEach { (name, e) ->
            assertPair("$name incomeOnColor/incomeColor", e.incomeOnColor, e.incomeColor)
            assertPair("$name confirmContent/confirmSurface", e.confirmContent, e.confirmSurface)
            assertPair("$name chipSelectedFg/chipSelectedBg", e.chipSelectedFg, e.chipSelectedBg)
            assertPair("$name keyContent/topCard", e.keyContent, e.topCardSurface)
            assertPair("$name keyContent/elevatedCard", e.keyContent, e.elevatedCard)
            assertPair("$name mutedText/topCard", e.mutedText, e.topCardSurface)
            assertPair("$name mutedText/elevatedCard", e.mutedText, e.elevatedCard)
            assertPair("$name incomeColor/topCard", e.incomeColor, e.topCardSurface)
            assertPair("$name expenseColor/topCard", e.expenseColor, e.topCardSurface)
            assertPair("$name glowHealthy/topCard", e.glowHealthy, e.topCardSurface)
            assertPair("$name glowWarning/topCard", e.glowWarning, e.topCardSurface)
            assertPair("$name glowNegative/topCard", e.glowNegative, e.topCardSurface)
            assertPair("$name warningText/topCard", e.warningText, e.topCardSurface)
            assertPair(
                "$name warningPillContent/warningPillContainer",
                e.warningPillContent,
                e.warningPillContainer
            )
            assertPair(
                "$name backspaceContent/backspaceSurface",
                e.backspaceContent,
                e.backspaceSurface
            )
            assertBadge("$name report expense badge", e.expenseColor, e.elevatedCard)
            assertBadge("$name report healthy badge", e.glowHealthy, e.elevatedCard)
            assertBadge("$name report warning badge", e.glowWarning, e.elevatedCard)
            assertBadge("$name report negative badge", e.glowNegative, e.elevatedCard)
        }
    }

    // --- U-04: pinned light/dark tokens --------------------------------------

    @Test
    fun u04LightTokensArePinned() {
        val e = BuckwheatLightExtras
        assertEquals(Color(0xFF1D7A4C), e.incomeColor)
        assertEquals(Color(0xFFB42336), e.expenseColor)
        assertEquals(Color(0xFFB42336), e.glowNegative)
        assertEquals(Color(0xFF17633E), e.glowHealthy)
        assertEquals(Color(0xFF8A5A12), e.glowWarning)
        assertEquals(Color(0xFF8A5A12), e.warningText)
        assertEquals(Color(0xFFFFFFFF), e.incomeOnColor)
        assertEquals(Color(0xFFB42336), BuckwheatLightScheme.error)
        assertEquals(Color(0xFFFFFFFF), BuckwheatLightScheme.onError)
    }

    @Test
    fun darkTokensArePinned() {
        assertEquals(Color(0xFF18E299), OledDarkExtras.incomeColor)
        assertEquals(Color(0xFF021F13), OledDarkExtras.incomeOnColor)
        assertEquals(Color(0xFFFFB627), OledDarkExtras.glowWarning)
        assertEquals(Color(0xFFFFB627), OledDarkExtras.warningText)
        assertEquals(Color(0xFFFF4D6D), OledDarkScheme.error)
        assertEquals(Color(0xFF2B000A), OledDarkScheme.onError)
    }

    // --- U-04 full-opacity tokens (no hidden alpha in the palette) -----------

    @Test
    fun everyTokenIsFullyOpaqueInEveryMode() {
        val modes = listOf(
            "light" to BuckwheatLightExtras,
            "oled-dark" to OledDarkExtras,
            "dynamic-light" to dynamicLight,
            "dynamic-dark" to dynamicDark
        )
        val tokens: List<Pair<String, (YekunColors) -> Color>> = listOf(
            "canvasBackground" to { c -> c.canvasBackground },
            "topCardSurface" to { c -> c.topCardSurface },
            "elevatedCard" to { c -> c.elevatedCard },
            "keySurface" to { c -> c.keySurface },
            "keyPressedSurface" to { c -> c.keyPressedSurface },
            "keyContent" to { c -> c.keyContent },
            "backspaceSurface" to { c -> c.backspaceSurface },
            "backspaceContent" to { c -> c.backspaceContent },
            "confirmSurface" to { c -> c.confirmSurface },
            "confirmContent" to { c -> c.confirmContent },
            "incomeColor" to { c -> c.incomeColor },
            "incomeOnColor" to { c -> c.incomeOnColor },
            "expenseColor" to { c -> c.expenseColor },
            "glowHealthy" to { c -> c.glowHealthy },
            "glowWarning" to { c -> c.glowWarning },
            "glowNegative" to { c -> c.glowNegative },
            "warningText" to { c -> c.warningText },
            "warningPillContainer" to { c -> c.warningPillContainer },
            "warningPillContent" to { c -> c.warningPillContent },
            "subtleBorder" to { c -> c.subtleBorder },
            "handleColor" to { c -> c.handleColor },
            "mutedText" to { c -> c.mutedText },
            "chipSelectedBg" to { c -> c.chipSelectedBg },
            "chipSelectedFg" to { c -> c.chipSelectedFg },
            "chipUnselectedBg" to { c -> c.chipUnselectedBg },
            "chipUnselectedFg" to { c -> c.chipUnselectedFg }
        )
        modes.forEach { (modeName, colors) ->
            tokens.forEach { (tokenName, get) ->
                val alpha = get(colors).alpha
                assertEquals("$modeName.$tokenName must be fully opaque", 1f, alpha, 0f)
            }
        }
    }

    // --- helpers -------------------------------------------------------------

    private fun assertPair(
        label: String,
        fg: Color,
        bg: Color,
        min: Double = AA_TEXT
    ) {
        val ratio = contrast(fg, bg)
        assertTrue(
            "$label: ${hex(fg)} on ${hex(bg)} = ${fmt(ratio)}:1, expected ≥ ${fmt(min)}:1",
            ratio >= min
        )
    }

    /** Report hero percentage badge: accent text over its own 15 % tint on the card. */
    private fun assertBadge(
        label: String,
        accent: Color,
        card: Color,
        min: Double = AA_TEXT
    ) {
        val tint = tintedOver(accent, card, BADGE_ALPHA)
        assertPair("$label (15% tint ${hex(tint)})", accent, tint, min)
    }

    private fun contrast(fg: Color, bg: Color): Double {
        val a = luminance(fg)
        val b = luminance(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun luminance(color: Color): Double =
        RELATIVE_LUMINANCE_R * toLinear(color.red) +
            RELATIVE_LUMINANCE_G * toLinear(color.green) +
            RELATIVE_LUMINANCE_B * toLinear(color.blue)

    private fun toLinear(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** sRGB alpha composite of [accent] at [alpha] over [surface] (how Compose draws a tint). */
    private fun tintedOver(accent: Color, surface: Color, alpha: Float): Color {
        fun blend(f: Float, b: Float): Int =
            ((f * alpha + b * (1f - alpha)) * 255f).roundToInt().coerceIn(0, 255)

        val r = blend(accent.red, surface.red)
        val g = blend(accent.green, surface.green)
        val b = blend(accent.blue, surface.blue)
        return Color(0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
    }

    private fun hex(color: Color): String = String.format(
        Locale.ROOT,
        "#%02X%02X%02X",
        (color.red * 255f).roundToInt().coerceIn(0, 255),
        (color.green * 255f).roundToInt().coerceIn(0, 255),
        (color.blue * 255f).roundToInt().coerceIn(0, 255)
    )

    private fun fmt(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

    private companion object {
        const val AA_TEXT = 4.5
        const val BADGE_ALPHA = 0.15f
        const val RELATIVE_LUMINANCE_R = 0.2126
        const val RELATIVE_LUMINANCE_G = 0.7152
        const val RELATIVE_LUMINANCE_B = 0.0722
    }
}
