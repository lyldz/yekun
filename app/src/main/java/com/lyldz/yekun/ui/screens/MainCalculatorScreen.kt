package com.lyldz.yekun.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyldz.yekun.domain.BalanceStatus
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.YekunUiEvent
import com.lyldz.yekun.ui.YekunUiState
import com.lyldz.yekun.ui.UpdateBanner
import com.lyldz.yekun.ui.components.CalculatorKeypad
import com.lyldz.yekun.ui.components.GlowingBalanceText
import com.lyldz.yekun.ui.components.TagChipRow
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme

@Composable
fun MainCalculatorScreen(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val hasValidAmount = remember(state.rawInput) {
        TurkishCurrencyFormatter.parseToKurus(state.rawInput) > 0L
    }
    val keypadMinHeight = 48.dp * 4 + 10.dp * 3
    val cardShape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBackground)
    ) {
        val fontScale = LocalDensity.current.fontScale
        val landscape = maxWidth > maxHeight * 1.15f
        val compactPortrait = !landscape && (maxHeight < 780.dp || fontScale > 1.3f)

        when {
            landscape -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        UpdateBanner(
                            state = state.update,
                            onDetails = { onEvent(YekunUiEvent.SetReleaseNotesDialogVisible(true)) },
                            onDismiss = { onEvent(YekunUiEvent.DismissUpdateBanner) }
                        )
                        TopBalanceCard(
                            state = state,
                            onEvent = onEvent,
                            onOpenHistory = onOpenHistory,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        CalculatorKeypad(
                            inputType = state.inputType,
                            hasValidAmount = hasValidAmount,
                            hapticsEnabled = state.settings.hapticsEnabled,
                            onDigit = { digit -> onEvent(YekunUiEvent.DigitPressed(digit)) },
                            onComma = { onEvent(YekunUiEvent.CommaPressed) },
                            onBackspace = { onEvent(YekunUiEvent.BackspacePressed) },
                            onClearAll = { onEvent(YekunUiEvent.ClearInput) },
                            onConfirm = { onEvent(YekunUiEvent.SubmitTransaction) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
            compactPortrait -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.topCardSurface)
                    ) {
                        TopBalanceCard(
                            state = state,
                            onEvent = onEvent,
                            onOpenHistory = onOpenHistory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        )
                    }
                    UpdateBanner(
                        state = state.update,
                        onDetails = { onEvent(YekunUiEvent.SetReleaseNotesDialogVisible(true)) },
                        onDismiss = { onEvent(YekunUiEvent.DismissUpdateBanner) }
                    )
                    CalculatorKeypad(
                        inputType = state.inputType,
                        hasValidAmount = hasValidAmount,
                        hapticsEnabled = state.settings.hapticsEnabled,
                        onDigit = { digit -> onEvent(YekunUiEvent.DigitPressed(digit)) },
                        onComma = { onEvent(YekunUiEvent.CommaPressed) },
                        onBackspace = { onEvent(YekunUiEvent.BackspacePressed) },
                        onClearAll = { onEvent(YekunUiEvent.ClearInput) },
                        onConfirm = { onEvent(YekunUiEvent.SubmitTransaction) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .height(keypadMinHeight)
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvasBackground)
                ) {
                    TopBalanceCard(
                        state = state,
                        onEvent = onEvent,
                        onOpenHistory = onOpenHistory,
                        modifier = Modifier.fillMaxWidth()
                    )
                    UpdateBanner(
                        state = state.update,
                        onDetails = { onEvent(YekunUiEvent.SetReleaseNotesDialogVisible(true)) },
                        onDismiss = { onEvent(YekunUiEvent.DismissUpdateBanner) }
                    )
                    CalculatorKeypad(
                        inputType = state.inputType,
                        hasValidAmount = hasValidAmount,
                        hapticsEnabled = state.settings.hapticsEnabled,
                        onDigit = { digit -> onEvent(YekunUiEvent.DigitPressed(digit)) },
                        onComma = { onEvent(YekunUiEvent.CommaPressed) },
                        onBackspace = { onEvent(YekunUiEvent.BackspacePressed) },
                        onClearAll = { onEvent(YekunUiEvent.ClearInput) },
                        onConfirm = { onEvent(YekunUiEvent.SubmitTransaction) },
                        modifier = Modifier
                            .weight(1f)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBalanceCard(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.topCardSurface)
            .then(
                if (colors.isOled) {
                    Modifier.drawWithContent {
                        drawContent()
                        drawLine(
                            color = colors.subtleBorder,
                            start = Offset(0f, size.height - 1.dp.toPx()),
                            end = Offset(size.width, size.height - 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopBar(
            state = state,
            onEvent = onEvent,
            onOpenHistory = onOpenHistory
        )

        if (state.showQuickStartHint) {
            QuickStartPill(
                onEvent = onEvent,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 4.dp)
            )
        }

        CenterDisplay(state = state)

        InputTypeToggle(
            selectedType = state.inputType,
            hapticsEnabled = state.settings.hapticsEnabled,
            onTypeSelected = { type -> onEvent(YekunUiEvent.InputTypeChanged(type)) },
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
        )

        LiveInputReadout(
            rawInput = state.rawInput,
            inputType = state.inputType,
            currencySymbol = state.settings.currency.symbol,
            modifier = Modifier.padding(top = 2.dp)
        )

        TagChipRow(
            tags = state.tagsForInput,
            selectedTagId = state.selectedTagId,
            hapticsEnabled = state.settings.hapticsEnabled,
            onTagSelected = { tagId -> onEvent(YekunUiEvent.TagSelected(tagId)) },
            onAddTagClick = { onEvent(YekunUiEvent.SetAddTagDialogVisible(true)) },
            modifier = Modifier.padding(top = 8.dp)
        )

        DragHandle(
            onOpenHistory = onOpenHistory,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun TopBar(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val isNegative = state.balanceStatus == BalanceStatus.NEGATIVE
    val pillLabel = state.activeMonthPillLabel.ifBlank {
        PeriodHelper.monthYearLabel(state.selectedMonthKey)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // U-08: görsel çip 36 dp kalır, tıklama alanı 48 dp olur.
            Box(
                modifier = Modifier
                    // Dar ekranlarda dönem çipi küçülür, düğmeler boyutunu korur.
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Geçmişi aç",
                        onClick = onOpenHistory
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isNegative) colors.warningPillContainer else colors.chipUnselectedBg
                        )
                        .then(
                            if (!isNegative && colors.isOled) {
                                Modifier.border(1.dp, colors.subtleBorder, RoundedCornerShape(50))
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isNegative) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.warningPillContent)
                        )
                    }
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isNegative) colors.warningPillContent else colors.chipUnselectedFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TopBarIconButton(
                icon = YekunIcons.Wallet,
                contentDescription = "Rapor ve bütçe",
                onClick = { onEvent(YekunUiEvent.SetReportSheetVisible(true)) }
            )

            TopBarIconButton(
                icon = YekunIcons.Exchange,
                contentDescription = "Döviz çevirici",
                onClick = { onEvent(YekunUiEvent.OpenCurrencyConverter) }
            )
        }

        TopBarIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Ayarlar",
            onClick = { onEvent(YekunUiEvent.SetSettingsVisible(true)) }
        )
    }
}

@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    // U-08: 40 dp görsel daire korunur, tıklama hedefi 48 dp'ye genişler.
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.chipUnselectedBg)
                .then(
                    if (colors.isOled) {
                        Modifier.border(1.dp, colors.subtleBorder, CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.keyContent,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun QuickStartPill(
    onEvent: (YekunUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.chipUnselectedBg)
            .then(
                if (colors.isOled) {
                    Modifier.border(1.dp, colors.subtleBorder, shape)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // U-09: iç içe clickable yerine satırın metin kısmı tek hedef, kapat ayrı hedef.
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Maaş ekle"
                ) { onEvent(YekunUiEvent.SetQuickSalaryDialogVisible(true)) }
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Maaşını girerek başla",
                style = MaterialTheme.typography.labelLarge,
                color = colors.chipUnselectedFg,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    onEvent(YekunUiEvent.DismissQuickStartHint)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "İpucunu kapat",
                tint = colors.mutedText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CenterDisplay(
    state: YekunUiState,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val symbol = state.settings.currency.symbol
    val summary = state.activeMonthSummary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "KASADA KALAN",
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
            color = colors.mutedText
        )
        Spacer(modifier = Modifier.height(2.dp))
        GlowingBalanceText(
            balanceKurus = summary.balanceKurus,
            currencySymbol = symbol,
            balanceStatus = state.balanceStatus,
            glowEnabled = state.settings.glowEnabled,
            pulseTick = state.pulseTick,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            Text(
                text = "+" + TurkishCurrencyFormatter.formatKurus(summary.totalIncomeKurus, symbol),
                color = colors.incomeColor,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "−" + TurkishCurrencyFormatter.formatKurus(summary.totalExpenseKurus, symbol),
                color = colors.expenseColor,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InputTypeToggle(
    selectedType: TransactionType,
    hapticsEnabled: Boolean,
    onTypeSelected: (TransactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)

    val handleSelection: (TransactionType) -> Unit = { type ->
        if (hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onTypeSelected(type)
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.chipUnselectedBg)
            .then(
                if (colors.isOled) {
                    Modifier.border(1.dp, colors.subtleBorder, shape)
                } else {
                    Modifier
                }
            )
            .padding(3.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SegmentOption(
            label = "Gider (−)",
            isSelected = selectedType == TransactionType.EXPENSE,
            onClick = { handleSelection(TransactionType.EXPENSE) }
        )
        SegmentOption(
            label = "Gelir (+)",
            isSelected = selectedType == TransactionType.INCOME,
            onClick = { handleSelection(TransactionType.INCOME) }
        )
    }
}

@Composable
private fun SegmentOption(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(50)

    // U-08/U-09: 48 dp dokunma hedefi, görsel segment 32 dp; seçili durum semantiği.
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .then(
                    if (isSelected) {
                        Modifier.background(colors.chipSelectedBg)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) colors.chipSelectedFg else colors.chipUnselectedFg,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LiveInputReadout(
    rawInput: String,
    inputType: TransactionType,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val hasInput = rawInput.isNotEmpty()
    val sign = if (inputType == TransactionType.INCOME) "+" else "−"
    val text = sign + TurkishCurrencyFormatter.formatLiveInput(rawInput, currencySymbol)
    val contentColor = when {
        !hasInput -> colors.mutedText
        inputType == TransactionType.INCOME -> colors.incomeColor
        else -> colors.expenseColor
    }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val availableWidthPx = with(density) { (maxWidth - 8.dp).toPx() }.coerceAtLeast(1f)
        val fontScale = density.fontScale
        val fittedFontSize = remember(text, availableWidthPx, fontScale) {
            val maxSp = 32f
            val minSp = 18f
            var currentSp = maxSp
            while (currentSp > minSp) {
                val style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = currentSp.sp,
                    letterSpacing = (-0.6).sp,
                    fontFeatureSettings = "tnum"
                )
                val measured = textMeasurer.measure(
                    text = text,
                    style = style,
                    maxLines = 1,
                    softWrap = false
                )
                if (measured.size.width <= availableWidthPx) break
                currentSp -= 2f
            }
            currentSp.sp
        }

        Text(
            text = text,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fittedFontSize,
                letterSpacing = (-0.6).sp,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun DragHandle(
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val currentOnOpenHistory by rememberUpdatedState(onOpenHistory)
    val thresholdPx = with(LocalDensity.current) { 40.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onOpenHistory)
            .pointerInput(thresholdPx) {
                var accumulatedDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragEnd = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDrag += dragAmount
                        if (accumulatedDrag > thresholdPx) {
                            accumulatedDrag = 0f
                            currentOnOpenHistory()
                        }
                    }
                )
            }
            .semantics { this.contentDescription = "Geçmişi aç" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.handleColor)
        )
    }
}
