package com.lyldz.yekun.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.lyldz.yekun.domain.AppThemeMode

@Immutable
data class YekunColors(
    val isDark: Boolean,
    val isOled: Boolean,
    val canvasBackground: Color,
    val topCardSurface: Color,
    val elevatedCard: Color,
    val keySurface: Color,
    val keyPressedSurface: Color,
    val keyContent: Color,
    val backspaceSurface: Color,
    val backspaceContent: Color,
    val confirmSurface: Color,
    val confirmContent: Color,
    val incomeColor: Color,
    /** Foreground (check icon) drawn on [incomeColor] when INCOME is the confirm key. */
    val incomeOnColor: Color,
    val expenseColor: Color,
    val glowHealthy: Color,
    val glowWarning: Color,
    val glowNegative: Color,
    /**
     * Readable foreground for warning/offline/percentage text on normal surfaces
     * (Buckwheat light `#8A5A12`, dynamic light `#7E5110`, dark `#FFB627`).
     * Decoupled from [glowWarning] so large balance accents and body-size warning
     * text can be tuned independently.
     */
    val warningText: Color,
    val warningPillContainer: Color,
    val warningPillContent: Color,
    val subtleBorder: Color,
    val handleColor: Color,
    val mutedText: Color,
    val chipSelectedBg: Color,
    val chipSelectedFg: Color,
    val chipUnselectedBg: Color,
    val chipUnselectedFg: Color
)

internal val BuckwheatLightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF3E6B4C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDE6D1),
    onPrimaryContainer = Color(0xFF102A1A),
    secondary = Color(0xFF5D6F5A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E9D8),
    onSecondaryContainer = Color(0xFF1B241A),
    tertiary = Color(0xFF8C6D3F),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFEBEEDF),
    onBackground = Color(0xFF192018),
    surface = Color(0xFFF6F7EE),
    onSurface = Color(0xFF192018),
    surfaceVariant = Color(0xFFE2E6D5),
    onSurfaceVariant = Color(0xFF4A5346),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F7EE),
    surfaceContainer = Color(0xFFECEFE1),
    surfaceContainerHigh = Color(0xFFE3E7D6),
    surfaceContainerHighest = Color(0xFFDADFC9),
    outline = Color(0xFF7B8575),
    outlineVariant = Color(0xFFCFD5C2),
    error = Color(0xFFB42336),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADADF),
    onErrorContainer = Color(0xFF5B0B17)
)

internal val BuckwheatLightExtras = YekunColors(
    isDark = false,
    isOled = false,
    canvasBackground = Color(0xFFE5E9D6),
    topCardSurface = Color(0xFFF6F7EE),
    elevatedCard = Color(0xFFFFFFFF),
    keySurface = Color(0xFFF6F7EE),
    keyPressedSurface = Color(0xFFDCE2CB),
    keyContent = Color(0xFF192018),
    backspaceSurface = Color(0xFFF0DDD6),
    backspaceContent = Color(0xFF7E3122),
    confirmSurface = Color(0xFF3E6B4C),
    confirmContent = Color(0xFFFFFFFF),
    incomeColor = Color(0xFF1D7A4C),
    incomeOnColor = Color(0xFFFFFFFF),
    expenseColor = Color(0xFFB42336),
    glowHealthy = Color(0xFF17633E),
    glowWarning = Color(0xFF8A5A12),
    glowNegative = Color(0xFFB42336),
    warningText = Color(0xFF8A5A12),
    warningPillContainer = Color(0xFFFBE1E4),
    warningPillContent = Color(0xFF9E1F32),
    subtleBorder = Color(0xFFD6DCC8),
    handleColor = Color(0xFFB7BFA9),
    mutedText = Color(0xFF5E6859),
    chipSelectedBg = Color(0xFF3E6B4C),
    chipSelectedFg = Color(0xFFFFFFFF),
    chipUnselectedBg = Color(0xFFE9EDE0),
    chipUnselectedFg = Color(0xFF2E382B)
)

internal val OledDarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF18E299),
    onPrimary = Color(0xFF002114),
    primaryContainer = Color(0xFF073B28),
    onPrimaryContainer = Color(0xFFA7F9D4),
    secondary = Color(0xFF7CE8BE),
    onSecondary = Color(0xFF002114),
    secondaryContainer = Color(0xFF141B19),
    onSecondaryContainer = Color(0xFFCBECE0),
    tertiary = Color(0xFFFFB020),
    onTertiary = Color(0xFF2B1800),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F7F5),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF4F7F5),
    surfaceVariant = Color(0xFF14171A),
    onSurfaceVariant = Color(0xFF9AA3AD),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF090B0D),
    surfaceContainer = Color(0xFF101316),
    surfaceContainerHigh = Color(0xFF171B1F),
    surfaceContainerHighest = Color(0xFF1F242A),
    outline = Color(0xFF2D333B),
    outlineVariant = Color(0xFF1E2328),
    error = Color(0xFFFF4D6D),
    onError = Color(0xFF2B000A),
    errorContainer = Color(0xFF3D0C17),
    onErrorContainer = Color(0xFFFFC8D2)
)

internal val OledDarkExtras = YekunColors(
    isDark = true,
    isOled = true,
    canvasBackground = Color(0xFF000000),
    topCardSurface = Color(0xFF07090B),
    elevatedCard = Color(0xFF111418),
    keySurface = Color(0xFF121519),
    keyPressedSurface = Color(0xFF20252C),
    keyContent = Color(0xFFF5F7F9),
    backspaceSurface = Color(0xFF261217),
    backspaceContent = Color(0xFFFF6E87),
    confirmSurface = Color(0xFF18E299),
    confirmContent = Color(0xFF021F13),
    incomeColor = Color(0xFF18E299),
    incomeOnColor = Color(0xFF021F13),
    expenseColor = Color(0xFFFF5A76),
    glowHealthy = Color(0xFF18F0A0),
    glowWarning = Color(0xFFFFB627),
    glowNegative = Color(0xFFFF4263),
    warningText = Color(0xFFFFB627),
    warningPillContainer = Color(0xFF351018),
    warningPillContent = Color(0xFFFF8CA0),
    subtleBorder = Color(0xFF1C2126),
    handleColor = Color(0xFF374049),
    mutedText = Color(0xFF8B95A1),
    chipSelectedBg = Color(0xFF18E299),
    chipSelectedFg = Color(0xFF032115),
    chipUnselectedBg = Color(0xFF12161A),
    chipUnselectedFg = Color(0xFFD5DCE3)
)

private val LocalYekunColors = staticCompositionLocalOf { OledDarkExtras }

/**
 * Dynamic-light cards (M3 `surfaceContainerLow`, tone 96) are slightly darker
 * than Buckwheat's white cards, which costs ~0.4 of contrast on the 15 % warning
 * badge tint (`#8A5A12` → 4.34:1). A deeper amber keeps the badge at ~5.0:1 on
 * every dynamic-light surface while remaining a warm warning color.
 */
private val DynamicLightWarningText = Color(0xFF7E5110)

/**
 * Builds the token set for SYSTEM_DYNAMIC from the (dynamic or fallback) M3 scheme.
 *
 * Surface-coupled tokens (key/chip/backspace/warning-pill/muted text) follow the
 * scheme so they stay legible on wallpaper-derived surfaces. Semantic finance
 * colors stay wallpaper-independent so "income = green, expense = red,
 * warning = amber" never flips with the wallpaper:
 *  - [YekunColors.incomeColor], [YekunColors.incomeOnColor], [YekunColors.glowHealthy],
 *    [YekunColors.glowWarning] and [YekunColors.warningText] are fixed per
 *    brightness; dynamic light deepens the warning amber to [DynamicLightWarningText]
 *    for its tone-96 cards;
 *  - dynamic-light [YekunColors.expenseColor]/[YekunColors.glowNegative] reuse the
 *    fixed light red `#B42336` (4.60:1 on the 15 % badge tint), while dynamic-dark
 *    uses `colorScheme.error` (the fixed Material error tone 80): the OLED coral
 *    `#FF5A76` is tuned for pure-black cards and drops to ~4.4:1 on the lighter
 *    dynamic-dark 15 % badge tint.
 *
 * Exposed as `internal` so pure-JUnit contrast tests can validate all four modes.
 */
internal fun buildDynamicExtras(
    isDark: Boolean,
    colorScheme: ColorScheme
): YekunColors = if (isDark) {
    OledDarkExtras.copy(
        isOled = false,
        canvasBackground = colorScheme.surfaceContainerLowest,
        topCardSurface = colorScheme.surfaceContainerLow,
        elevatedCard = colorScheme.surfaceContainer,
        keySurface = colorScheme.surfaceContainerHigh,
        keyPressedSurface = colorScheme.surfaceContainerHighest,
        keyContent = colorScheme.onSurface,
        confirmSurface = colorScheme.primary,
        confirmContent = colorScheme.onPrimary,
        chipSelectedBg = colorScheme.primary,
        chipSelectedFg = colorScheme.onPrimary,
        chipUnselectedBg = colorScheme.surfaceContainerHigh,
        chipUnselectedFg = colorScheme.onSurface,
        subtleBorder = colorScheme.outlineVariant,
        handleColor = colorScheme.outline,
        incomeColor = OledDarkExtras.incomeColor,
        incomeOnColor = OledDarkExtras.incomeOnColor,
        expenseColor = colorScheme.error,
        glowHealthy = OledDarkExtras.glowHealthy,
        glowWarning = OledDarkExtras.glowWarning,
        glowNegative = colorScheme.error,
        warningText = OledDarkExtras.warningText,
        warningPillContainer = colorScheme.errorContainer,
        warningPillContent = colorScheme.onErrorContainer,
        backspaceSurface = colorScheme.errorContainer,
        backspaceContent = colorScheme.onErrorContainer,
        mutedText = colorScheme.onSurfaceVariant
    )
} else {
    BuckwheatLightExtras.copy(
        canvasBackground = colorScheme.surfaceContainer,
        topCardSurface = colorScheme.surfaceContainerLowest,
        elevatedCard = colorScheme.surfaceContainerLow,
        keySurface = colorScheme.surfaceContainerLowest,
        keyPressedSurface = colorScheme.surfaceContainerHigh,
        keyContent = colorScheme.onSurface,
        confirmSurface = colorScheme.primary,
        confirmContent = colorScheme.onPrimary,
        chipSelectedBg = colorScheme.primary,
        chipSelectedFg = colorScheme.onPrimary,
        chipUnselectedBg = colorScheme.surfaceContainerLow,
        chipUnselectedFg = colorScheme.onSurface,
        subtleBorder = colorScheme.outlineVariant,
        handleColor = colorScheme.outline,
        incomeColor = BuckwheatLightExtras.incomeColor,
        incomeOnColor = BuckwheatLightExtras.incomeOnColor,
        expenseColor = BuckwheatLightExtras.expenseColor,
        glowHealthy = BuckwheatLightExtras.glowHealthy,
        glowWarning = DynamicLightWarningText,
        glowNegative = BuckwheatLightExtras.glowNegative,
        warningText = DynamicLightWarningText,
        warningPillContainer = colorScheme.errorContainer,
        warningPillContent = colorScheme.onErrorContainer,
        backspaceSurface = colorScheme.errorContainer,
        backspaceContent = colorScheme.onErrorContainer,
        mutedText = colorScheme.onSurfaceVariant
    )
}

object YekunTheme {
    val colors: YekunColors
        @Composable
        @ReadOnlyComposable
        get() = LocalYekunColors.current
}

@Composable
fun YekunAppTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current

    val useDark = when (themeMode) {
        AppThemeMode.BUCKWHEAT_LIGHT -> false
        AppThemeMode.OLED_DARK -> true
        AppThemeMode.SYSTEM_DYNAMIC -> systemDark
    }

    val colorScheme = when (themeMode) {
        AppThemeMode.BUCKWHEAT_LIGHT -> BuckwheatLightScheme
        AppThemeMode.OLED_DARK -> OledDarkScheme
        AppThemeMode.SYSTEM_DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) OledDarkScheme else BuckwheatLightScheme
            }
        }
    }

    val extras = when (themeMode) {
        AppThemeMode.BUCKWHEAT_LIGHT -> BuckwheatLightExtras
        AppThemeMode.OLED_DARK -> OledDarkExtras
        AppThemeMode.SYSTEM_DYNAMIC -> buildDynamicExtras(systemDark, colorScheme)
    }

    CompositionLocalProvider(LocalYekunColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = YekunTypography,
            content = content
        )
    }
}
