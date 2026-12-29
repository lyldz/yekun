package com.lyldz.yekun.ui

import com.lyldz.yekun.domain.LedgerCalculator
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.UserSettings
import java.time.YearMonth

/** Defter verilerinden saf UI projeksiyonu üretir; state holder'lardan bağımsızdır. */
internal object LedgerUiProjection {

    fun project(
        transactions: List<Transaction>,
        tags: List<Tag>,
        settings: UserSettings,
        query: LedgerQuery
    ): YekunUiState {
        val today = query.currentDate
        val currentYearMonth = YearMonth.from(today)
        val monthKeys = PeriodHelper.lastTwelveMonthKeys(currentYearMonth)
        val summaries = LedgerCalculator.computeLast12MonthsSummaries(currentYearMonth, transactions)
        val activeSummary = LedgerCalculator.computeMonthSummary(query.selectedMonthKey, transactions)
        val balanceStatus = LedgerCalculator.computeBalanceStatus(
            incomeKurus = activeSummary.totalIncomeKurus,
            expenseKurus = activeSummary.totalExpenseKurus
        )

        val resolvedSelectedTagId = if (query.selectedTagId != null && tags.any { it.id == query.selectedTagId }) {
            query.selectedTagId
        } else {
            tags.firstOrNull()?.id
        }

        val resolvedTagFilterId = query.historyTagFilterId?.takeIf { id -> tags.any { it.id == id } }

        val periodTransactionsUnfilteredByTag = LedgerCalculator.filterTransactions(
            allTransactions = transactions,
            selectedMonthKey = query.selectedMonthKey,
            filter = query.historyFilter,
            selectedTagId = null,
            today = today
        )

        val filteredHistory = if (resolvedTagFilterId != null) {
            periodTransactionsUnfilteredByTag.filter { it.tagId == resolvedTagFilterId }
        } else {
            periodTransactionsUnfilteredByTag
        }

        val (historyIncome, historyExpense) = LedgerCalculator.computeTotals(filteredHistory)
        val dayGroups = LedgerCalculator.groupByDay(filteredHistory, today = today)
        val tagBreakdown = LedgerCalculator.computeTagBreakdown(
            transactions = periodTransactionsUnfilteredByTag,
            tags = tags,
            type = TransactionType.EXPENSE
        )
        val periodMeta = LedgerCalculator.computePeriodMeta(
            filter = query.historyFilter,
            selectedMonthKey = query.selectedMonthKey,
            allTransactions = transactions,
            today = today
        )

        return YekunUiState(
            settings = settings,
            today = today,
            selectedMonthKey = query.selectedMonthKey,
            activeMonthPillLabel = PeriodHelper.activeMonthPillLabel(query.selectedMonthKey, today),
            lastTwelveMonthKeys = monthKeys,
            twelveMonthSummaries = summaries,
            activeMonthSummary = activeSummary,
            balanceStatus = balanceStatus,
            tags = tags,
            selectedTagId = resolvedSelectedTagId,
            historyFilter = query.historyFilter,
            historyTagFilterId = resolvedTagFilterId,
            historyPeriodMeta = periodMeta,
            historyIncomeKurus = historyIncome,
            historyExpenseKurus = historyExpense,
            dayGroups = dayGroups,
            reportTagBreakdown = tagBreakdown,
            reportPeriodTransactions = periodTransactionsUnfilteredByTag,
            totalTransactionCount = transactions.size,
            showQuickStartHint = transactions.isEmpty() && !settings.quickStartDismissed,
            isReady = true
        )
    }
}
