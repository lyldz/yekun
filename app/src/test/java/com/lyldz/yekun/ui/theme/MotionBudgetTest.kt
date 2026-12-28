package com.lyldz.yekun.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JUnit guard for U-07: every animation constant used by
 * `YekunApp`, `GlowingBalanceText` and `CalculatorKeypad` stays inside the
 * STANDARDS §3 budget (pages ≤ 280–300 ms, components ≤ 250 ms, colors ≤ 220 ms)
 * and the scales stay calm (no bouncy overshoot).
 */
class MotionBudgetTest {

    @Test
    fun layerTransitionsFitPageBudget() {
        assertTrue("SheetSlideMs must be positive", YekunMotion.SheetSlideMs > 0)
        assertTrue(
            "SheetSlideMs=${YekunMotion.SheetSlideMs} exceeds layer budget ${YekunMotion.LayerBudgetMs} ms",
            YekunMotion.SheetSlideMs <= YekunMotion.LayerBudgetMs
        )
        assertTrue(
            "layer budget ${YekunMotion.LayerBudgetMs} ms exceeds global ${YekunMotion.GlobalBudgetMs} ms",
            YekunMotion.LayerBudgetMs <= YekunMotion.GlobalBudgetMs
        )
        assertTrue(
            "global budget ${YekunMotion.GlobalBudgetMs} ms must stay within the 300 ms standard",
            YekunMotion.GlobalBudgetMs <= 300
        )
    }

    @Test
    fun fadesAreShorterThanTheSlide() {
        assertTrue("SheetFadeInMs must be positive", YekunMotion.SheetFadeInMs > 0)
        assertTrue("SheetFadeOutMs must be positive", YekunMotion.SheetFadeOutMs > 0)
        assertTrue(
            "fade-in ${YekunMotion.SheetFadeInMs} ms should not outlast the slide ${YekunMotion.SheetSlideMs} ms",
            YekunMotion.SheetFadeInMs <= YekunMotion.SheetSlideMs
        )
        assertTrue(
            "fade-out ${YekunMotion.SheetFadeOutMs} ms should not outlast the fade-in ${YekunMotion.SheetFadeInMs} ms",
            YekunMotion.SheetFadeOutMs <= YekunMotion.SheetFadeInMs
        )
        assertTrue(
            "fade-in ${YekunMotion.SheetFadeInMs} ms must stay within the 200 ms component budget",
            YekunMotion.SheetFadeInMs <= 200
        )
    }

    @Test
    fun colorTransitionsFitColorBudget() {
        assertTrue("BalanceColorMs must be positive", YekunMotion.BalanceColorMs > 0)
        assertTrue("ConfirmColorMs must be positive", YekunMotion.ConfirmColorMs > 0)
        assertTrue(
            "BalanceColorMs=${YekunMotion.BalanceColorMs} ms exceeds 220 ms",
            YekunMotion.BalanceColorMs <= 220
        )
        assertTrue(
            "ConfirmColorMs=${YekunMotion.ConfirmColorMs} ms exceeds 220 ms",
            YekunMotion.ConfirmColorMs <= 220
        )
        assertTrue(
            "confirm color ${YekunMotion.ConfirmColorMs} ms must stay in the 180–220 ms band",
            YekunMotion.ConfirmColorMs in 180..220
        )
    }

    @Test
    fun motionScalesStayCalmAndNonBouncy() {
        // Balance pulse: a gentle 4 % pop, not the old 6 % bouncy jelly.
        assertTrue(
            "BalancePulseScale=${YekunMotion.BalancePulseScale} must stay in (1.0, 1.05]",
            YekunMotion.BalancePulseScale > 1f && YekunMotion.BalancePulseScale <= 1.05f
        )
        // Key press: a subtle 3 % press, not the old 7 % squash.
        assertTrue(
            "KeyPressScale=${YekunMotion.KeyPressScale} must stay in [0.95, 1.0)",
            YekunMotion.KeyPressScale >= 0.95f && YekunMotion.KeyPressScale < 1f
        )
    }
}
