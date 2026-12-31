package com.lyldz.yekun.ui

import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.LedgerCalculator
import com.lyldz.yekun.domain.MonthSummary
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.domain.UserSettings
import com.lyldz.yekun.domain.normalizeTurkishTagName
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

        val incomeTags = DefaultTags.buildIncomeTags(tags)
        val resolvedSelectedExpenseTagId =
            if (query.selectedExpenseTagId != null && tags.any { it.id == query.selectedExpenseTagId }) {
                query.selectedExpenseTagId
            } else {
                tags.firstOrNull()?.id
            }
        val resolvedSelectedIncomeTagId = when {
            query.selectedIncomeTagId != null &&
                (incomeTags.any { it.id == query.selectedIncomeTagId } ||
                    tags.any { it.id == query.selectedIncomeTagId }) -> query.selectedIncomeTagId
            else -> incomeTags.firstOrNull()?.id
        }

        val resolvedTagFilter = query.historyTagFilter?.takeIf { filter ->
            filter.tagId == null || tags.any { it.id == filter.tagId }
        }

        val periodTransactionsUnfilteredByTag = LedgerCalculator.filterTransactions(
            allTransactions = transactions,
            selectedMonthKey = query.selectedMonthKey,
            filter = query.historyFilter,
            selectedTagId = null,
            today = today
        )

        val (reportIncome, reportExpense) = LedgerCalculator.computeTotals(periodTransactionsUnfilteredByTag)
        val reportPeriodSummary = MonthSummary(
            monthKey = query.selectedMonthKey,
            totalIncomeKurus = reportIncome,
            totalExpenseKurus = reportExpense,
            transactionCount = periodTransactionsUnfilteredByTag.size
        )
        val reportBalanceStatus = LedgerCalculator.computeBalanceStatus(
            incomeKurus = reportIncome,
            expenseKurus = reportExpense
        )

        val filteredByTag = if (resolvedTagFilter != null) {
            if (resolvedTagFilter.tagId != null) {
                periodTransactionsUnfilteredByTag.filter { it.tagId == resolvedTagFilter.tagId }
            } else {
                val targetName = normalizeTurkishTagName(resolvedTagFilter.tagName.ifBlank { "Diğer" })
                periodTransactionsUnfilteredByTag.filter { tx ->
                    tx.tagId == null && normalizeTurkishTagName(tx.tagName.ifBlank { "Diğer" }) == targetName
                }
            }
        } else {
            periodTransactionsUnfilteredByTag
        }

        val normalizedSearch = normalizeTurkishTagName(query.historySearchQuery)
        val filteredHistory = if (normalizedSearch.isNotEmpty()) {
            filteredByTag.filter { tx ->
                val noteMatches = normalizeTurkishTagName(tx.note).contains(normalizedSearch)
                val tagMatches = normalizeTurkishTagName(tx.tagName).contains(normalizedSearch)
                val formattedAmount = TurkishCurrencyFormatter.formatKurus(
                    tx.amountKurus,
                    settings.currency.symbol
                )
                val plainAmount = TurkishCurrencyFormatter.formatKurusPlain(tx.amountKurus)
                val amountMatches = normalizeTurkishTagName(formattedAmount).contains(normalizedSearch) ||
                    normalizeTurkishTagName(plainAmount).contains(normalizedSearch)
                noteMatches || tagMatches || amountMatches
            }
        } else {
            filteredByTag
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
            reportPeriodSummary = reportPeriodSummary,
            balanceStatus = balanceStatus,
            reportBalanceStatus = reportBalanceStatus,
            tags = tags,
            incomeTags = incomeTags,
            selectedTagId = resolvedSelectedExpenseTagId,
            selectedIncomeTagId = resolvedSelectedIncomeTagId,
            historyFilter = query.historyFilter,
            historyTagFilter = resolvedTagFilter,
            historySearchQuery = query.historySearchQuery,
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
