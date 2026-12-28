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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.domain.MonthSummary
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.theme.YekunTheme

/** U-13: 12 ay için tekil iki harfli kısaltmalar (`M/A/E` çakışması giderilir). */
private val ChartMonthLabels = listOf(
    "Oc", "Şu", "Ma", "Ni", "My", "Ha", "Te", "Ağ", "Ey", "Ek", "Ka", "Ar"
)

private fun chartMonthLabel(monthKey: String): String {
    val month = PeriodHelper.parseYearMonth(monthKey).monthValue
    return ChartMonthLabels.getOrElse(month - 1) {
        PeriodHelper.shortMonthName(monthKey).take(2)
    }
}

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
    val selectedIndex = summaries.indexOfFirst { it.monthKey == selectedMonthKey }
    val previousMonthKey = if (selectedIndex > 0) summaries[selectedIndex - 1].monthKey else null
    val nextMonthKey = if (selectedIndex in 0 until summaries.lastIndex) {
        summaries[selectedIndex + 1].monthKey
    } else {
        null
    }
    val selectedLabel = selectedSummary?.let { PeriodHelper.monthYearLabel(it.monthKey) }
        ?: PeriodHelper.monthYearLabel(selectedMonthKey)
    val chartDescription = buildString {
        append("12 aylık gelir ve gider grafiği. Seçili ay: ")
        append(selectedLabel)
        append(", gelir ")
        append(
            TurkishCurrencyFormatter.formatKurus(
                kurus = selectedSummary?.totalIncomeKurus ?: 0L,
                currencySymbol = currencySymbol,
                hideZeroDecimals = true
            )
        )
        append(", gider ")
        append(
            TurkishCurrencyFormatter.formatKurus(
                kurus = selectedSummary?.totalExpenseKurus ?: 0L,
                currencySymbol = currencySymbol,
                hideZeroDecimals = true
            )
        )
        append(". Ay değiştirmek için Önceki ay veya Sonraki ay erişilebilirlik eylemlerini kullanın.")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.elevatedCard)
            .padding(16.dp)
    ) {
        Text(
            text = "12 Aylık Arşiv",
            style = MaterialTheme.typography.titleMedium,
            color = colors.keyContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        // U-13: renk tek başına kodlama değil — şekil + sol/sağ konum ipucu.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendMarker(
                color = colors.incomeColor,
                shape = CircleShape,
                label = "Gelir (sol)",
                modifier = Modifier.weight(1f)
            )
            LegendMarker(
                color = colors.expenseColor,
                shape = RoundedCornerShape(2.dp),
                label = "Gider (sağ)",
                modifier = Modifier.weight(1f)
            )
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
            // U-13/G12-G13: taban çizgisi her iki temada >=3:1 (mutedText %70).
            val baselineColor = colors.mutedText.copy(alpha = 0.7f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    // U-13: Canvas erişilebilir özet + Önceki/Sonraki ay eylemleri.
                    .semantics(mergeDescendants = true) {
                        contentDescription = chartDescription
                        customActions = listOfNotNull(
                            previousMonthKey?.let { key ->
                                CustomAccessibilityAction("Önceki ay") {
                                    onMonthSelected(key)
                                    true
                                }
                            },
                            nextMonthKey?.let { key ->
                                CustomAccessibilityAction("Sonraki ay") {
                                    onMonthSelected(key)
                                    true
                                }
                            }
                        )
                    }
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
                    val baseY = size.height - bottomPadding

                    // U-13: seçili olmayan çubuklar da tam opak (kontrast 5.33-10.89).
                    // Sıfır aylar için soluk "taslak" çizilmez; çubuk yoksa ay boştur.
                    if (summary.totalIncomeKurus > 0L) {
                        val incomeHeight = ((summary.totalIncomeKurus.toDouble() / maxValue.toDouble()) * usableHeight)
                            .toFloat()
                            .coerceAtLeast(5.dp.toPx())
                        drawRoundRect(
                            color = incomeBarColor,
                            topLeft = Offset(startX, baseY - incomeHeight),
                            size = Size(singleBarWidth, incomeHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (summary.totalExpenseKurus > 0L) {
                        val expenseHeight = ((summary.totalExpenseKurus.toDouble() / maxValue.toDouble()) * usableHeight)
                            .toFloat()
                            .coerceAtLeast(5.dp.toPx())
                        drawRoundRect(
                            color = expenseBarColor,
                            topLeft = Offset(startX + singleBarWidth + barGap, baseY - expenseHeight),
                            size = Size(singleBarWidth, expenseHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // U-08/U-09/U-13: ay etiketleri iki harfli, 48 dp hedefli, seçilebilir sekmeler.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
            ) {
                summaries.forEach { summary ->
                    val isSelected = summary.monthKey == selectedMonthKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = { onMonthSelected(summary.monthKey) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chartMonthLabel(summary.monthKey),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else colors.mutedText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendMarker(
    color: Color,
    shape: Shape,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(shape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = YekunTheme.colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
