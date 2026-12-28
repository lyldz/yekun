package com.lyldz.yekun.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyldz.yekun.domain.BalanceStatus
import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.MonthSummary
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.TagBreakdown
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.YekunUiEvent
import com.lyldz.yekun.ui.YekunUiState
import com.lyldz.yekun.ui.components.TwelveMonthChart
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBottomSheet(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val subtitle = state.historyPeriodMeta.title.ifBlank {
        PeriodHelper.monthYearLabel(state.selectedMonthKey)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "report_header") {
                ReportHeader(
                    subtitle = subtitle,
                    onDismiss = onDismiss
                )
            }
            item(key = "report_hero") {
                ReportHeroCard(state = state)
            }
            item(key = "report_summary_row") {
                ReportSummaryRow(state = state)
            }
            item(key = "report_tag_title") {
                Text(
                    text = "Etiket Dağılımı",
                    style = MaterialTheme.typography.titleMedium,
                    color = YekunTheme.colors.keyContent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (state.reportTagBreakdown.isEmpty()) {
                item(key = "report_tag_empty") {
                    EmptyBreakdownCard(
                        onAddExpense = {
                            onEvent(YekunUiEvent.InputTypeChanged(TransactionType.EXPENSE))
                            onDismiss()
                        }
                    )
                }
            } else {
                items(
                    items = state.reportTagBreakdown,
                    key = { item -> "report_tag_${item.tagId}_${item.tagName}" }
                ) { item ->
                    // P-12: etiketsiz (null) veya silinmiş etiket satırı ölü tıklama üretmesin.
                    val tagFilterId = item.tagId?.takeIf { id -> state.tags.any { it.id == id } }
                    TagBreakdownRow(
                        item = item,
                        currencySymbol = state.settings.currency.symbol,
                        onClick = tagFilterId?.let { id ->
                            { onEvent(YekunUiEvent.FilterHistoryByTag(id)) }
                        }
                    )
                }
            }
            item(key = "report_chart") {
                TwelveMonthChart(
                    summaries = state.twelveMonthSummaries,
                    selectedMonthKey = state.selectedMonthKey,
                    currencySymbol = state.settings.currency.symbol,
                    onMonthSelected = { monthKey ->
                        onEvent(YekunUiEvent.SelectMonth(monthKey))
                    }
                )
            }
            item(key = "report_actions") {
                ReportActionsRow(
                    onShowPeriodSummary = {
                        onEvent(YekunUiEvent.SetPeriodSummaryDialogVisible(true))
                    },
                    onExportCsv = {
                        onEvent(YekunUiEvent.RequestExportReportCsv)
                    }
                )
            }
        }
    }
}

@Composable
private fun balanceAccentColor(status: BalanceStatus): Color {
    val colors = YekunTheme.colors
    return when (status) {
        BalanceStatus.HEALTHY -> colors.glowHealthy
        BalanceStatus.WARNING -> colors.glowWarning
        BalanceStatus.NEGATIVE -> colors.glowNegative
    }
}

/** U-04: gövde boyutundaki yüzde/uyarı metinleri için okunaklı ön plan rengi. */
@Composable
private fun percentTextColor(status: BalanceStatus): Color {
    val colors = YekunTheme.colors
    return when (status) {
        BalanceStatus.HEALTHY -> colors.glowHealthy
        BalanceStatus.WARNING -> colors.warningText
        BalanceStatus.NEGATIVE -> colors.glowNegative
    }
}

@Composable
private fun ReportHeader(
    subtitle: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Bütçe ve Rapor",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.keyContent,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // U-08: 40 dp görsel daire korunur, tıklama hedefi 48 dp.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss),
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
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Raporu kapat",
                    tint = colors.keyContent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ReportHeroCard(
    state: YekunUiState,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val summary = state.reportSummary
    val currencySymbol = state.settings.currency.symbol
    val remainingAccent = balanceAccentColor(state.reportBalanceStatus)
    val shape = RoundedCornerShape(24.dp)

    var showRemaining by remember { mutableStateOf(false) }
    val swipeThreshold = with(LocalDensity.current) { 48.dp.toPx() }
    val heroStateDescription = if (showRemaining) "Kalan görünümü" else "Harcanan görünümü"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            // U-09: durum geçişi ekran okuyucuya stateDescription + onClickLabel ile duyurulur.
            .semantics { stateDescription = heroStateDescription }
            .clickable(
                role = Role.Button,
                onClickLabel = "Görünümü değiştir"
            ) { showRemaining = !showRemaining }
            .pointerInput(swipeThreshold) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDragCancel = { totalDrag = 0f },
                    onDragEnd = {
                        if (abs(totalDrag) >= swipeThreshold) {
                            showRemaining = !showRemaining
                        }
                        totalDrag = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    }
                )
            }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = showRemaining,
            transitionSpec = {
                if (targetState) {
                    val enter = slideInHorizontally(animationSpec = tween(220)) { it / 3 } +
                        fadeIn(tween(180))
                    val exit = slideOutHorizontally(animationSpec = tween(180)) { -it / 3 } +
                        fadeOut(tween(140))
                    enter togetherWith exit
                } else {
                    val enter = slideInHorizontally(animationSpec = tween(220)) { -it / 3 } +
                        fadeIn(tween(180))
                    val exit = slideOutHorizontally(animationSpec = tween(180)) { it / 3 } +
                        fadeOut(tween(140))
                    enter togetherWith exit
                }
            },
            label = "reportHeroToggle"
        ) { isRemaining ->
            val itemAccent = if (isRemaining) remainingAccent else colors.expenseColor
            // U-04: % rozet metni uyarı durumunda warningText; diğer durumlarda accent.
            val percentColor = if (isRemaining) {
                percentTextColor(state.reportBalanceStatus)
            } else {
                colors.expenseColor
            }
            val percent = if (isRemaining) summary.remainingPercent else summary.spentPercent
            val amountText = if (isRemaining) {
                TurkishCurrencyFormatter.formatKurus(
                    kurus = summary.balanceKurus,
                    currencySymbol = currencySymbol,
                    hideZeroDecimals = true
                )
            } else {
                TurkishCurrencyFormatter.formatKurus(
                    kurus = summary.totalExpenseKurus,
                    currencySymbol = currencySymbol,
                    hideZeroDecimals = true
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isRemaining) "Kalan" else "Harcanan",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                        color = colors.mutedText,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "%$percent",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = percentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(itemAccent.copy(alpha = 0.15f))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (isRemaining) itemAccent else colors.keyContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = "Değiştirmek için dokun",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText
        )
    }
}

@Composable
private fun ReportSummaryRow(
    state: YekunUiState,
    modifier: Modifier = Modifier
) {
    val summary = state.reportSummary
    val currencySymbol = state.settings.currency.symbol
    val periodTitle = state.historyPeriodMeta.title.ifBlank {
        PeriodHelper.monthYearLabel(state.selectedMonthKey)
    }
    val elapsedDays = state.historyPeriodMeta.elapsedDays.coerceAtLeast(1)
    val totalDays = if (state.historyFilter == HistoryFilter.ACTIVE_MONTH) {
        PeriodHelper.parseYearMonth(state.selectedMonthKey).lengthOfMonth()
    } else {
        elapsedDays
    }
    val accent = balanceAccentColor(state.reportBalanceStatus)
    val ringPercentColor = percentTextColor(state.reportBalanceStatus)
    val fontScale = LocalDensity.current.fontScale

    // U-16: dar ekranda veya büyük yazı tipinde özet kartları üst üste dizilir;
    // gelir tutarı ellipsis'e düşüp kesilmez.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 360 dp ve altı ile büyük yazı tipinde iki özet kartı alt alta; tutarlar kesilmez.
        val stacked = maxWidth < 340.dp || fontScale > 1.15f
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ReportIncomeSummaryCard(
                    summary = summary,
                    currencySymbol = currencySymbol,
                    periodTitle = periodTitle,
                    modifier = Modifier.fillMaxWidth()
                )
                ReportRingSummaryCard(
                    summary = summary,
                    accent = accent,
                    ringPercentColor = ringPercentColor,
                    elapsedDays = elapsedDays,
                    totalDays = totalDays,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ReportIncomeSummaryCard(
                    summary = summary,
                    currencySymbol = currencySymbol,
                    periodTitle = periodTitle,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                ReportRingSummaryCard(
                    summary = summary,
                    accent = accent,
                    ringPercentColor = ringPercentColor,
                    elapsedDays = elapsedDays,
                    totalDays = totalDays,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ReportIncomeSummaryCard(
    summary: MonthSummary,
    currencySymbol: String,
    periodTitle: String,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(15.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Toplam Gelir",
            style = MaterialTheme.typography.labelMedium,
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "+" + TurkishCurrencyFormatter.formatKurus(
                    kurus = summary.totalIncomeKurus,
                    currencySymbol = currencySymbol,
                    hideZeroDecimals = true
                ),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = colors.incomeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = periodTitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportRingSummaryCard(
    summary: MonthSummary,
    accent: Color,
    ringPercentColor: Color,
    elapsedDays: Int,
    totalDays: Int,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier.size(88.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 8.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(inset, inset)
                // U-13/G20-G21: halka rayı açık ve koyu temada >=3:1 (mutedText %70).
                val trackColor = colors.mutedText.copy(alpha = 0.7f)

                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                val fraction = summary.remainingPercent.coerceIn(0, 100) / 100f
                if (fraction > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = "%${summary.remainingPercent}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                // U-04: uyarı durumunda halka % metni warningText.
                color = ringPercentColor,
                maxLines = 1
            )
        }
        Text(
            text = "$elapsedDays/$totalDays. gün",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TagBreakdownRow(
    item: TagBreakdown,
    currencySymbol: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val tagColor = Color(item.colorHex)
    val fraction = item.fraction.coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            // P-12: yalnız filtrelenebilir (mevcut) etiket satırı tıklanabilir.
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = "Bu etiketle geçmişi filtrele",
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tagColor)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.tagName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.keyContent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.count} işlem",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    maxLines = 1
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = TurkishCurrencyFormatter.formatKurus(
                        kurus = item.totalKurus,
                        currencySymbol = currencySymbol,
                        hideZeroDecimals = true
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.keyContent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "%${item.percent}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.mutedText,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                // U-13/G22: oran çubuğu rayı açık/koyu temada >=3:1 (mutedText %70).
                .background(colors.mutedText.copy(alpha = 0.7f))
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(tagColor)
                )
            }
        }
    }
}

@Composable
private fun EmptyBreakdownCard(
    onAddExpense: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)
    // U-12: boş durum tek cümle yönlendirme + tek aksiyon sunar.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Bu dönemde gider kaydı yok.",
            style = MaterialTheme.typography.titleMedium,
            color = colors.keyContent,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Gider ekleyince etiket dağılımı burada görünür.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onAddExpense,
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Gider ekle",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ReportActionsRow(
    onShowPeriodSummary: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onShowPeriodSummary,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = YekunIcons.Summary,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Dönem Özeti",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = onExportCsv,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = YekunIcons.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "CSV'ye Aktar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
