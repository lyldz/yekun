package com.lyldz.yekun.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.math.BigInteger

object LedgerCalculator {

    fun computeBalanceStatus(incomeKurus: Long, expenseKurus: Long): BalanceStatus {
        val remaining = safeBalance(incomeKurus, expenseKurus)
        return when {
            incomeKurus == 0L && expenseKurus == 0L -> BalanceStatus.HEALTHY
            remaining <= 0L -> BalanceStatus.NEGATIVE
            incomeKurus <= 0L -> BalanceStatus.NEGATIVE
            BigInteger.valueOf(remaining)
                .multiply(BigInteger.valueOf(100L))
                .divide(BigInteger.valueOf(incomeKurus)) <= BigInteger.valueOf(20L) ->
                BalanceStatus.WARNING
            else -> BalanceStatus.HEALTHY
        }
    }

    private fun safeBalance(income: Long, expense: Long): Long = when {
        income >= expense -> income - expense
        else -> -kotlin.math.min(expense - income, Long.MAX_VALUE)
    }

    private fun saturatedAdd(a: Long, b: Long): Long =
        if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b

    fun computeMonthSummary(
        monthKey: String,
        transactions: List<Transaction>
    ): MonthSummary {
        var income = 0L
        var expense = 0L
        var count = 0
        for (tx in transactions) {
            if (tx.monthKey == monthKey) {
                if (tx.type == TransactionType.INCOME) {
                    income = saturatedAdd(income, tx.amountKurus)
                } else {
                    expense = saturatedAdd(expense, tx.amountKurus)
                }
                count++
            }
        }
        return MonthSummary(
            monthKey = monthKey,
            totalIncomeKurus = income,
            totalExpenseKurus = expense,
            transactionCount = count
        )
    }

    fun computeLast12MonthsSummaries(
        anchor: YearMonth,
        allTransactions: List<Transaction>
    ): List<MonthSummary> {
        val keys = PeriodHelper.lastTwelveMonthKeys(anchor)
        val grouped = allTransactions.groupBy { it.monthKey }
        return keys.map { key ->
            computeMonthSummary(key, grouped[key].orEmpty())
        }
    }

    fun filterTransactions(
        allTransactions: List<Transaction>,
        selectedMonthKey: String,
        filter: HistoryFilter,
        selectedTagId: Long? = null,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Transaction> {
        val byPeriod = when (filter) {
            HistoryFilter.ACTIVE_MONTH -> allTransactions.filter { it.monthKey == selectedMonthKey }
            HistoryFilter.LAST_7_DAYS -> {
                val cutoff = today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
                allTransactions.filter { it.timestampMillis >= cutoff }
            }
            HistoryFilter.LAST_14_DAYS -> {
                val cutoff = today.minusDays(13).atStartOfDay(zoneId).toInstant().toEpochMilli()
                allTransactions.filter { it.timestampMillis >= cutoff }
            }
            HistoryFilter.ALL_TIME -> allTransactions
        }

        val byTag = if (selectedTagId != null) {
            byPeriod.filter { it.tagId == selectedTagId }
        } else {
            byPeriod
        }

        return byTag.sortedByDescending { it.timestampMillis }
    }

    fun computeTotals(transactions: List<Transaction>): Pair<Long, Long> {
        var income = 0L
        var expense = 0L
        for (tx in transactions) {
            if (tx.type == TransactionType.INCOME) {
                income = saturatedAdd(income, tx.amountKurus)
            } else {
                expense = saturatedAdd(expense, tx.amountKurus)
            }
        }
        return income to expense
    }

    fun groupByDay(
        transactions: List<Transaction>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DayGroup> {
        return transactions
            .groupBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate() }
            .entries
            .sortedByDescending { it.key }
            .map { (date, items) ->
                val sorted = items.sortedByDescending { it.timestampMillis }
                val (income, expense) = computeTotals(sorted)
                DayGroup(
                    date = date,
                    label = PeriodHelper.formatDayHeader(date, today),
                    transactions = sorted,
                    totalExpenseKurus = expense,
                    totalIncomeKurus = income
                )
            }
    }

    fun computeTagBreakdown(
        transactions: List<Transaction>,
        tags: List<Tag>,
        type: TransactionType = TransactionType.EXPENSE
    ): List<TagBreakdown> {
        val matching = transactions.filter { it.type == type }
        val total = matching.fold(0L) { acc, tx -> saturatedAdd(acc, tx.amountKurus) }
        if (total <= 0L) return emptyList()

        val tagMap = tags.associateBy { it.id }

        return matching
            .groupBy { tx -> tx.tagId to tx.tagName.ifBlank { "Diğer" } }
            .map { (key, list) ->
                val (tagId, tagName) = key
                val sum = list.fold(0L) { acc, tx -> saturatedAdd(acc, tx.amountKurus) }
                val percent = BigInteger.valueOf(sum)
                    .multiply(BigInteger.valueOf(100L))
                    .add(BigInteger.valueOf(total / 2L))
                    .divide(BigInteger.valueOf(total))
                    .toInt()
                    .coerceIn(0, 100)
                val fraction = (sum.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
                val colorHex = tagId?.let { tagMap[it]?.colorHex } ?: 0xFF94A3B8L
                TagBreakdown(
                    tagId = tagId,
                    tagName = tagName,
                    colorHex = colorHex,
                    totalKurus = sum,
                    count = list.size,
                    percent = percent,
                    fraction = fraction
                )
            }
            .sortedByDescending { it.totalKurus }
    }

    fun computePeriodMeta(
        filter: HistoryFilter,
        selectedMonthKey: String,
        allTransactions: List<Transaction>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PeriodMeta = when (filter) {
        HistoryFilter.ACTIVE_MONTH -> {
            val ym = PeriodHelper.parseYearMonth(selectedMonthKey)
            val start = ym.atDay(1)
            val end = ym.atEndOfMonth()
            val elapsed = PeriodHelper.elapsedDaysInMonth(selectedMonthKey, today)
            PeriodMeta(
                title = PeriodHelper.monthYearLabel(selectedMonthKey),
                rangeLabel = "${PeriodHelper.formatShortDate(start)} – ${PeriodHelper.formatShortDate(end)}",
                elapsedDays = elapsed
            )
        }
        HistoryFilter.LAST_7_DAYS -> {
            val start = today.minusDays(6)
            PeriodMeta(
                title = "Son 7 Gün",
                rangeLabel = "${PeriodHelper.formatShortDate(start)} – ${PeriodHelper.formatShortDate(today)}",
                elapsedDays = 7
            )
        }
        HistoryFilter.LAST_14_DAYS -> {
            val start = today.minusDays(13)
            PeriodMeta(
                title = "Son 14 Gün",
                rangeLabel = "${PeriodHelper.formatShortDate(start)} – ${PeriodHelper.formatShortDate(today)}",
                elapsedDays = 14
            )
        }
        HistoryFilter.ALL_TIME -> {
            val earliest = allTransactions.minOfOrNull { it.timestampMillis }
            if (earliest == null) {
                PeriodMeta(
                    title = "Başlangıçtan Beri",
                    rangeLabel = PeriodHelper.formatShortDate(today),
                    elapsedDays = 1
                )
            } else {
                val startDate = Instant.ofEpochMilli(earliest).atZone(zoneId).toLocalDate()
                PeriodMeta(
                    title = "Başlangıçtan Beri",
                    rangeLabel = "${PeriodHelper.formatShortDate(startDate)} – ${PeriodHelper.formatShortDate(today)}",
                    elapsedDays = PeriodHelper.daysBetweenInclusive(startDate, today)
                )
            }
        }
    }
}
