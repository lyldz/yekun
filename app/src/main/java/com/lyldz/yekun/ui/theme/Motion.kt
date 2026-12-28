package com.lyldz.yekun.ui.theme

/**
 * Single source of truth for Yekun motion timings and scales (U-07).
 *
 * Budget (STANDARDS §3): page/layer transitions ≤ 280–300 ms, component
 * transitions 180–250 ms, color changes ≤ 220 ms, springs critically damped
 * (no bouncy overshoot). `MotionBudgetTest` guards these limits.
 *
 * All specs are driven by Compose animation APIs, so the system
 * "remove animations" scale (`Settings.Global.animator_duration_scale`) keeps
 * being honored automatically.
 */
object YekunMotion {
    /** Full-screen layer slide (History / Settings). */
    const val SheetSlideMs = 240

    /** Layer fade-in; shorter than the slide so the slide dominates. */
    const val SheetFadeInMs = 180

    /** Layer fade-out. */
    const val SheetFadeOutMs = 140

    /** Balance accent color transition. */
    const val BalanceColorMs = 220

    /** Confirm key background color transition. */
    const val ConfirmColorMs = 200

    /** Scale applied to the balance on a ledger event (settles back to 1f). */
    const val BalancePulseScale = 1.04f

    /** Pressed scale of a keypad key (settles back to 1f). */
    const val KeyPressScale = 0.97f

    /** Upper bound for full-screen layer transitions. */
    const val LayerBudgetMs = 280

    /** Global upper bound for any non-loading transition. */
    const val GlobalBudgetMs = 300
}
