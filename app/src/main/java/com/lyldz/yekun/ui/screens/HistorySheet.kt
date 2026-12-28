package com.lyldz.yekun.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyldz.yekun.domain.DayGroup
import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.PeriodMeta
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.YekunUiEvent
import com.lyldz.yekun.ui.YekunUiState
import com.lyldz.yekun.ui.theme.YekunTheme

@Composable
fun HistorySheet(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val currencySymbol = state.settings.currency.symbol
    val tagsById = remember(state.tags) { state.tags.associateBy { it.id } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            HistoryHeader(
                tagFilterName = state.historyTagFilterName,
                onClearTagFilter = { onEvent(YekunUiEvent.FilterHistoryByTag(null)) },
                onClose = onClose
            )

            MonthSelectorRow(
                monthKeys = state.lastTwelveMonthKeys,
                selectedMonthKey = state.selectedMonthKey,
                onMonthSelected = { monthKey -> onEvent(YekunUiEvent.SelectMonth(monthKey)) }
            )

            PeriodSummaryCard(
                meta = state.historyPeriodMeta,
                incomeKurus = state.historyIncomeKurus,
                expenseKurus = state.historyExpenseKurus,
                currencySymbol = currencySymbol,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )

            HistoryFilterRow(
                selectedFilter = state.historyFilter,
                onFilterSelected = { filter -> onEvent(YekunUiEvent.SelectHistoryFilter(filter)) }
            )

            HistoryDayList(
                dayGroups = state.dayGroups,
                tagsById = tagsById,
                currencySymbol = currencySymbol,
                tagFilterActive = state.historyTagFilterId != null,
                onAddRecord = onClose,
                onClearTagFilter = { onEvent(YekunUiEvent.FilterHistoryByTag(null)) },
                onTransactionClick = { tx -> onEvent(YekunUiEvent.SetEditingTransaction(tx)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }

        FloatingActionButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(16.dp),
            shape = CircleShape,
            containerColor = colors.chipSelectedBg,
            contentColor = colors.chipSelectedFg
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Geçmişi kapat",
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun HistoryHeader(
    tagFilterName: String?,
    onClearTagFilter: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Geçmiş",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.keyContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (tagFilterName != null) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.chipSelectedBg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Etiket: $tagFilterName",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.chipSelectedFg,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(start = 12.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // U-08: 14 dp ikon için 48 dp tıklama hedefi.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onClearTagFilter),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Etiket filtresini temizle",
                            tint = colors.chipSelectedFg,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        SheetCloseButton(onClick = onClose)
    }
}

@Composable
private fun SheetCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    // U-08: 40 dp görsel daire korunur, tıklama hedefi 48 dp.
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
                imageVector = Icons.Rounded.Close,
                contentDescription = "Geçmişi kapat",
                tint = colors.keyContent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MonthSelectorRow(
    monthKeys: List<String>,
    selectedMonthKey: String,
    onMonthSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val lastYear = remember(monthKeys) {
        PeriodHelper.parseYearMonth(monthKeys.lastOrNull() ?: selectedMonthKey).year
    }
    val initialIndex = (monthKeys.indexOf(selectedMonthKey).coerceAtLeast(0) - 1).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    LaunchedEffect(selectedMonthKey, monthKeys) {
        val index = monthKeys.indexOf(selectedMonthKey)
        if (index >= 0) {
            listState.animateScrollToItem((index - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items = monthKeys, key = { it }) { monthKey ->
            val year = PeriodHelper.parseYearMonth(monthKey).year
            val yearSuffix = if (year != lastYear) {
                " " + (year % 100).toString().padStart(2, '0')
            } else {
                ""
            }
            val label = PeriodHelper.shortMonthName(monthKey) + yearSuffix
            val isSelected = monthKey == selectedMonthKey
            // U-08/U-09: 36 dp görsel çip, 48 dp hedef; seçili ay semantiği.
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onMonthSelected(monthKey) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg
                        )
                        .then(
                            if (!isSelected && colors.isOled) {
                                Modifier.border(1.dp, colors.subtleBorder, RoundedCornerShape(50))
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 14.dp),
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
    }
}

@Composable
private fun PeriodSummaryCard(
    meta: PeriodMeta,
    incomeKurus: Long,
    expenseKurus: Long,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val netKurus = incomeKurus - expenseKurus
    val fontScale = LocalDensity.current.fontScale
    val incomeText = "+" + TurkishCurrencyFormatter.formatKurus(
        kurus = incomeKurus,
        currencySymbol = currencySymbol,
        hideZeroDecimals = true
    )
    val expenseText = "−" + TurkishCurrencyFormatter.formatKurus(
        kurus = expenseKurus,
        currencySymbol = currencySymbol,
        hideZeroDecimals = true
    )
    val netText = TurkishCurrencyFormatter.formatKurus(
        kurus = netKurus,
        currencySymbol = currencySymbol,
        hideZeroDecimals = true
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .then(
                if (colors.isOled) {
                    Modifier.border(1.dp, colors.subtleBorder, shape)
                } else {
                    Modifier
                }
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = meta.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.keyContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = meta.rangeLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "${meta.elapsedDays} gün",
                style = MaterialTheme.typography.labelMedium,
                color = colors.chipUnselectedFg,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.chipUnselectedBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // U-16: tutarlar asla ellipsis'e düşmesin. Büyük yazı tipinde üç özet alt alta;
        // dar ekranda gelir/gider iki sütun, "Kalan" tam satır; geniş ekranda üç sütun.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val largeFont = fontScale > 1.15f
            val narrow = maxWidth < 360.dp
            when {
                largeFont -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryStat(
                            label = "Toplam Gelir",
                            value = incomeText,
                            valueColor = colors.incomeColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SummaryStat(
                            label = "Toplam Gider",
                            value = expenseText,
                            valueColor = colors.expenseColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SummaryStat(
                            label = "Kalan",
                            value = netText,
                            valueColor = if (netKurus < 0L) colors.expenseColor else colors.keyContent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                narrow -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStat(
                                label = "Toplam Gelir",
                                value = incomeText,
                                valueColor = colors.incomeColor,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStat(
                                label = "Toplam Gider",
                                value = expenseText,
                                valueColor = colors.expenseColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        SummaryStat(
                            label = "Kalan",
                            value = netText,
                            valueColor = if (netKurus < 0L) colors.expenseColor else colors.keyContent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryStat(
                            label = "Toplam Gelir",
                            value = incomeText,
                            valueColor = colors.incomeColor,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            label = "Toplam Gider",
                            value = expenseText,
                            valueColor = colors.expenseColor,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            label = "Kalan",
                            value = netText,
                            valueColor = if (netKurus < 0L) colors.expenseColor else colors.keyContent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoryFilterRow(
    selectedFilter: HistoryFilter,
    onFilterSelected: (HistoryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items = HistoryFilter.entries, key = { it.name }) { filter ->
            val isSelected = filter == selectedFilter
            // U-08/U-09: 34 dp görsel çip, 48 dp hedef; seçili filtre semantiği.
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onFilterSelected(filter) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg
                        )
                        .then(
                            if (!isSelected && colors.isOled) {
                                Modifier.border(1.dp, colors.subtleBorder, RoundedCornerShape(50))
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) colors.chipSelectedFg else colors.chipUnselectedFg,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryDayList(
    dayGroups: List<DayGroup>,
    tagsById: Map<Long, Tag>,
    currencySymbol: String,
    tagFilterActive: Boolean,
    onAddRecord: () -> Unit,
    onClearTagFilter: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (dayGroups.isEmpty()) {
            item(key = "history_empty_state") {
                EmptyHistoryCard(
                    tagFilterActive = tagFilterActive,
                    onAddRecord = onAddRecord,
                    onClearTagFilter = onClearTagFilter
                )
            }
        } else {
            dayGroups.forEach { group ->
                val dateKey = group.date.toString()
                item(key = "day_header_$dateKey") {
                    DayHeader(label = group.label)
                }
                items(
                    items = group.transactions,
                    key = { transaction -> "tx_${dateKey}_${transaction.id}" }
                ) { transaction ->
                    TransactionRow(
                        transaction = transaction,
                        dotColor = transaction.tagId?.let { tagsById[it] }?.let { tag ->
                            Color(tag.colorHex)
                        } ?: Color(0xFF94A3B8),
                        currencySymbol = currencySymbol,
                        onClick = { onTransactionClick(transaction) }
                    )
                }
                item(key = "day_total_$dateKey") {
                    DayTotalRow(
                        netKurus = group.netKurus,
                        currencySymbol = currencySymbol
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(
    tagFilterActive: Boolean,
    onAddRecord: () -> Unit,
    onClearTagFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(20.dp)

    // U-12: boş durum tek cümle yönlendirme + tek aksiyon sunar.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(shape)
            .background(colors.elevatedCard)
            .then(
                if (colors.isOled) {
                    Modifier.border(1.dp, colors.subtleBorder, shape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (tagFilterActive) "Bu etikette kayıt yok." else "Bu dönemde kayıt yok.",
            style = MaterialTheme.typography.titleMedium,
            color = colors.keyContent,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (tagFilterActive) {
                "Filtreyi temizleyip tüm kayıtları görebilirsin."
            } else {
                "Ana ekranda tutar girip ✓ ile ilk kaydını ekle."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = if (tagFilterActive) onClearTagFilter else onAddRecord,
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = if (tagFilterActive) "Filtreyi temizle" else "Kayıt ekle",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DayHeader(
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    Text(
        text = label,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, start = 2.dp),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.4.sp),
        color = colors.mutedText,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun TransactionRow(
    transaction: Transaction,
    dotColor: Color,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val isIncome = transaction.type == TransactionType.INCOME
    val amountText = (if (isIncome) "+" else "−") +
        TurkishCurrencyFormatter.formatKurus(transaction.amountKurus, currencySymbol)
    val amountColor = if (isIncome) colors.incomeColor else colors.expenseColor
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .then(
                if (colors.isOled) {
                    Modifier.border(1.dp, colors.subtleBorder, shape)
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // U-16: büyük yazı tipi/dar ekranda tutar ikinci satıra iner; para verisi kesilmez.
        val stacked = fontScale > 1.5f || maxWidth < 280.dp
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    TransactionDetails(
                        transaction = transaction,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = amountText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    color = amountColor,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                TransactionDetails(
                    transaction = transaction,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    color = amountColor,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TransactionDetails(
    transaction: Transaction,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = transaction.tagName.ifBlank { "Diğer" },
            style = MaterialTheme.typography.titleMedium,
            color = colors.keyContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (transaction.note.isNotBlank()) {
            Text(
                text = transaction.note,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = PeriodHelper.formatTimestampShort(transaction.timestampMillis),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayTotalRow(
    netKurus: Long,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val totalText = TurkishCurrencyFormatter.formatKurus(
        kurus = netKurus,
        currencySymbol = currencySymbol,
        showSign = true
    )
    val totalColor = when {
        netKurus < 0L -> colors.expenseColor
        // U-04: incomeColor canvas üzerinde 4.30 (<4.5); pozitif gün toplamı glowHealthy kullanır.
        netKurus > 0L -> colors.glowHealthy
        else -> colors.mutedText
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Gün toplamı",
            style = MaterialTheme.typography.labelMedium,
            color = colors.mutedText,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = totalText,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = totalColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
