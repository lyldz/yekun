package com.lyldz.yekun.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunMotion
import com.lyldz.yekun.ui.theme.YekunTheme

@Composable
fun CalculatorKeypad(
    inputType: TransactionType,
    hasValidAmount: Boolean,
    hapticsEnabled: Boolean,
    onDigit: (Char) -> Unit,
    onComma: () -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val gap = 10.dp

    val confirmBg by animateColorAsState(
        targetValue = when {
            !hasValidAmount -> if (colors.isDark) Color(0xFF1A1F24) else Color(0xFFC9D0B9)
            inputType == TransactionType.INCOME -> colors.incomeColor
            else -> colors.confirmSurface
        },
        animationSpec = tween(durationMillis = YekunMotion.ConfirmColorMs),
        label = "confirmBg"
    )
    val confirmFg = when {
        !hasValidAmount -> colors.mutedText
        // Income confirm uses the income accent as its surface in every mode, so
        // the check ink must come from the token (dark ink on mint in dark /
        // dynamic-dark, white on deep green in light / dynamic-light). Using
        // `isOled` here left dynamic-dark on white/#18E299 = 1.70:1 (U-03/Y1).
        inputType == TransactionType.INCOME -> colors.incomeOnColor
        else -> colors.confirmContent
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Row 1: 7 | 8 | 9 | ⌫
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            DigitKey('7', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
            DigitKey('8', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
            DigitKey('9', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
            BackspaceKey(
                hapticsEnabled = hapticsEnabled,
                onBackspace = onBackspace,
                onClearAll = onClearAll,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Rows 2..4: left 3 columns + tall ✓ pill spanning 3 rows
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(3f),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            Column(
                modifier = Modifier
                    .weight(3f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    DigitKey('4', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
                    DigitKey('5', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
                    DigitKey('6', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    DigitKey('1', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
                    DigitKey('2', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
                    DigitKey('3', hapticsEnabled, onDigit, Modifier.weight(1f).fillMaxHeight())
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    DigitKey('0', hapticsEnabled, onDigit, Modifier.weight(2f).fillMaxHeight())
                    CommaKey(hapticsEnabled, onComma, Modifier.weight(1f).fillMaxHeight())
                }
            }

            ConfirmPillKey(
                background = confirmBg,
                contentColor = confirmFg,
                isEnabled = hasValidAmount,
                hapticsEnabled = hapticsEnabled,
                onClick = onConfirm,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun DigitKey(
    digit: Char,
    hapticsEnabled: Boolean,
    onDigit: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    KeypadPill(
        containerColor = colors.keySurface,
        pressedColor = colors.keyPressedSurface,
        borderColor = if (colors.isOled) colors.subtleBorder else Color.Transparent,
        hapticsEnabled = hapticsEnabled,
        onClick = { onDigit(digit) },
        contentDescription = digit.toString(),
        modifier = modifier
    ) {
        Text(
            text = digit.toString(),
            color = colors.keyContent,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.SansSerif
        )
    }
}

@Composable
private fun CommaKey(
    hapticsEnabled: Boolean,
    onComma: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    KeypadPill(
        containerColor = colors.keySurface,
        pressedColor = colors.keyPressedSurface,
        borderColor = if (colors.isOled) colors.subtleBorder else Color.Transparent,
        hapticsEnabled = hapticsEnabled,
        onClick = onComma,
        contentDescription = "Virgül",
        modifier = modifier
    ) {
        Text(
            text = ",",
            color = colors.keyContent,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.SansSerif
        )
    }
}

@Composable
private fun BackspaceKey(
    hapticsEnabled: Boolean,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    KeypadPill(
        containerColor = colors.backspaceSurface,
        pressedColor = colors.backspaceSurface.copy(alpha = 0.72f),
        borderColor = if (colors.isOled) colors.expenseColor.copy(alpha = 0.18f) else Color.Transparent,
        hapticsEnabled = hapticsEnabled,
        onClick = onBackspace,
        onLongClick = onClearAll,
        contentDescription = "Sil, uzun basınca temizle",
        modifier = modifier
    ) {
        Icon(
            imageVector = YekunIcons.Backspace,
            contentDescription = null,
            tint = colors.backspaceContent,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun ConfirmPillKey(
    background: Color,
    contentColor: Color,
    isEnabled: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    KeypadPill(
        containerColor = background,
        pressedColor = background.copy(alpha = 0.80f),
        borderColor = if (colors.isOled && isEnabled) contentColor.copy(alpha = 0.18f) else Color.Transparent,
        hapticsEnabled = hapticsEnabled,
        onClick = onClick,
        contentDescription = "İşlemi kaydet",
        cornerRadiusDp = 34,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(38.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadPill(
    containerColor: Color,
    pressedColor: Color,
    borderColor: Color,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 28,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed) YekunMotion.KeyPressScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "keyScale"
    )

    val bgColor = if (isPressed) pressedColor else containerColor
    val shape = RoundedCornerShape(cornerRadiusDp.dp)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(width = 1.dp, color = borderColor, shape = shape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
                onLongClick = onLongClick?.let { handler ->
                    {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        handler()
                    }
                }
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            content()
        }
    }
}
