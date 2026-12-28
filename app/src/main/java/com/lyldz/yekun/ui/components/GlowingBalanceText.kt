package com.lyldz.yekun.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyldz.yekun.domain.BalanceStatus
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.theme.YekunMotion
import com.lyldz.yekun.ui.theme.YekunTheme

@Composable
fun GlowingBalanceText(
    balanceKurus: Long,
    currencySymbol: String,
    balanceStatus: BalanceStatus,
    glowEnabled: Boolean,
    pulseTick: Int,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val targetAccent = when (balanceStatus) {
        BalanceStatus.HEALTHY -> colors.glowHealthy
        BalanceStatus.WARNING -> colors.glowWarning
        BalanceStatus.NEGATIVE -> colors.glowNegative
    }

    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = YekunMotion.BalanceColorMs),
        label = "balanceAccentColor"
    )

    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(pulseTick) {
        if (pulseTick > 0) {
            pulseScale.snapTo(YekunMotion.BalancePulseScale)
            pulseScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val formattedText = remember(balanceKurus, currencySymbol) {
        TurkishCurrencyFormatter.formatKurus(balanceKurus, currencySymbol)
    }
    // The glow is an OLED identity effect: only OLED dark surfaces are pure black
    // enough for the radial aura + gradient text to read as intended (U-06/U-23).
    // Dynamic dark uses `animatedAccent` as plain text instead.
    val useOledGlow = glowEnabled && colors.isOled
    val textColor = when {
        useOledGlow -> Color.White
        colors.isDark -> animatedAccent
        balanceStatus == BalanceStatus.NEGATIVE -> colors.glowNegative
        balanceStatus == BalanceStatus.WARNING -> colors.glowWarning
        else -> colors.keyContent
    }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fontScale = density.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val availableWidthPx = with(density) { (maxWidth - 16.dp).toPx() }.coerceAtLeast(1f)

        val fittedFontSize = remember(formattedText, availableWidthPx, fontScale) {
            val maxSp = 54f
            val minSp = 22f
            var currentSp = maxSp
            while (currentSp > minSp) {
                val style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = currentSp.sp,
                    letterSpacing = (-1.4).sp,
                    fontFeatureSettings = "tnum"
                )
                val measured = textMeasurer.measure(text = formattedText, style = style, maxLines = 1)
                if (measured.size.width <= availableWidthPx) {
                    break
                }
                currentSp -= 2f
            }
            currentSp.sp
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .graphicsLayer {
                    scaleX = pulseScale.value
                    scaleY = pulseScale.value
                },
            contentAlignment = Alignment.Center
        ) {
            if (useOledGlow) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = (size.width * 0.50f).coerceAtLeast(size.height * 1.4f)
                    // Layer 1: wide ambient radial aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = 0.24f),
                                animatedAccent.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = outerRadius
                        ),
                        radius = outerRadius,
                        center = center
                    )
                    // Layer 2: tight bright inner core
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = 0.34f),
                                animatedAccent.copy(alpha = 0.0f)
                            ),
                            center = center,
                            radius = outerRadius * 0.48f
                        ),
                        radius = outerRadius * 0.48f,
                        center = center
                    )
                }
            }

            val textBrush = if (useOledGlow) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White,
                        animatedAccent.copy(alpha = 0.92f)
                    )
                )
            } else {
                null
            }

            val baseStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = fittedFontSize,
                letterSpacing = (-1.4).sp,
                fontFeatureSettings = "tnum",
                textAlign = TextAlign.Center,
                shadow = if (useOledGlow) {
                    Shadow(
                        color = animatedAccent.copy(alpha = 0.72f),
                        offset = Offset.Zero,
                        blurRadius = 16f
                    )
                } else {
                    Shadow.None
                }
            )

            if (textBrush != null) {
                Text(
                    text = formattedText,
                    maxLines = 1,
                    softWrap = false,
                    style = baseStyle.copy(brush = textBrush)
                )
            } else {
                Text(
                    text = formattedText,
                    maxLines = 1,
                    softWrap = false,
                    color = textColor,
                    style = baseStyle
                )
            }
        }
    }
}
