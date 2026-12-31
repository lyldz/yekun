package com.lyldz.yekun.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyldz.yekun.domain.MonthSummary
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.theme.YekunTheme

@Composable
fun TwelveMonthChart(
    summaries: List<MonthSummary>,
    selectedMonthKey: String,
    currencySymbol: String,
    onMonthSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val maxValue = summaries.maxOfOrNull { maxOf(it.totalIncomeKurus, it.totalExpenseKurus) }?.coerceAtLeast(1L) ?: 1L
    val selectedSummary = summaries.firstOrNull { it.monthKey == selectedMonthKey }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.elevatedCard)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "12 Aylık Arşiv",
                style = MaterialTheme.typography.titleMedium,
                color = colors.keyContent
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = colors.incomeColor, label = "Gelir")
                LegendDot(color = colors.expenseColor, label = "Gider")
            }
        }

        if (selectedSummary != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${PeriodHelper.monthYearLabel(selectedSummary.monthKey)}: " +
                    "+${TurkishCurrencyFormatter.formatKurus(selectedSummary.totalIncomeKurus, currencySymbol, hideZeroDecimals = true)} / " +
                    "−${TurkishCurrencyFormatter.formatKurus(selectedSummary.totalExpenseKurus, currencySymbol, hideZeroDecimals = true)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (summaries.isNotEmpty()) {
            val incomeBarColor = colors.incomeColor
            val expenseBarColor = colors.expenseColor
            val activeHighlight = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.subtleBorder.copy(alpha = 0.6f)
            val baselineColor = colors.subtleBorder

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .pointerInput(summaries) {
                        detectTapGestures { offset ->
                            val count = summaries.size
                            if (count > 0) {
                                val slotWidth = size.width.toFloat() / count
                                val index = (offset.x / slotWidth).toInt().coerceIn(0, count - 1)
                                onMonthSelected(summaries[index].monthKey)
                            }
                        }
                    }
            ) {
                val count = summaries.size
                val slotWidth = size.width / count
                val bottomPadding = 6.dp.toPx()
                val usableHeight = size.height - bottomPadding - 8.dp.toPx()
                val pairWidth = (slotWidth * 0.64f).coerceAtMost(24.dp.toPx())
                val singleBarWidth = (pairWidth * 0.44f).coerceAtLeast(3.dp.toPx())
                val barGap = (pairWidth - singleBarWidth * 2f).coerceAtLeast(2.dp.toPx())

                // Baseline
                drawLine(
                    color = baselineColor,
                    start = Offset(0f, size.height - bottomPadding),
                    end = Offset(size.width, size.height - bottomPadding),
                    strokeWidth = 1.dp.toPx()
                )

                summaries.forEachIndexed { index, summary ->
                    val slotStart = index * slotWidth
                    val isSelected = summary.monthKey == selectedMonthKey
                    if (isSelected) {
                        drawRoundRect(
                            color = activeHighlight,
                            topLeft = Offset(slotStart + 1.dp.toPx(), 0f),
                            size = Size(slotWidth - 2.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    val center = slotStart + slotWidth / 2f
                    val startX = center - (singleBarWidth * 2f + barGap) / 2f
                    val alpha = if (isSelected) 1f else 0.55f

                    val incomeHeight = if (summary.totalIncomeKurus > 0L) {
                        ((summary.totalIncomeKurus.toDouble() / maxValue.toDouble()) * usableHeight)
                            .toFloat()
                            .coerceAtLeast(5.dp.toPx())
                    } else {
                        3.dp.toPx()
                    }
                    val expenseHeight = if (summary.totalExpenseKurus > 0L) {
                        ((summary.totalExpenseKurus.toDouble() / maxValue.toDouble()) * usableHeight)
                            .toFloat()
                            .coerceAtLeast(5.dp.toPx())
                    } else {
                        3.dp.toPx()
                    }

                    val baseY = size.height - bottomPadding
                    drawRoundRect(
                        color = incomeBarColor.copy(alpha = if (summary.totalIncomeKurus > 0L) alpha else 0.16f),
                        topLeft = Offset(startX, baseY - incomeHeight),
                        size = Size(singleBarWidth, incomeHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = expenseBarColor.copy(alpha = if (summary.totalExpenseKurus > 0L) alpha else 0.16f),
                        topLeft = Offset(startX + singleBarWidth + barGap, baseY - expenseHeight),
                        size = Size(singleBarWidth, expenseHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                summaries.forEach { summary ->
                    val isSelected = summary.monthKey == selectedMonthKey
                    Text(
                        text = PeriodHelper.shortMonthName(summary.monthKey),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 9.sp,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else colors.mutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = YekunTheme.colors.mutedText
        )
    }
}
