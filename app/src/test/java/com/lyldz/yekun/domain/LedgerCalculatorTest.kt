package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class LedgerCalculatorTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val today: LocalDate = LocalDate.of(2026, 12, 24)

    private fun ts(date: LocalDate, hour: Int = 0, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun tx(
        uuid: String,
        type: TransactionType,
        amountKurus: Long,
        timestampMillis: Long,
        monthKey: String,
        tagId: Long? = null,
        tagName: String = "Diğer",
        note: String = ""
    ): Transaction = Transaction(
        id = 0L,
        type = type,
        amountKurus = amountKurus,
        tagId = tagId,
        tagName = tagName,
        note = note,
        timestampMillis = timestampMillis,
        monthKey = monthKey,
        uuid = uuid
    )

    @Test
    fun computeBalanceStatus_handlesEmptyHealthyWarningAndNegative() {
        assertEquals(BalanceStatus.HEALTHY, LedgerCalculator.computeBalanceStatus(0L, 0L))
        assertEquals(BalanceStatus.HEALTHY, LedgerCalculator.computeBalanceStatus(100000L, 50000L))
        // 21% remaining -> HEALTHY
        assertEquals(BalanceStatus.HEALTHY, LedgerCalculator.computeBalanceStatus(100000L, 79000L))
        // exactly 20% remaining -> WARNING
        assertEquals(BalanceStatus.WARNING, LedgerCalculator.computeBalanceStatus(100000L, 80000L))
        assertEquals(BalanceStatus.WARNING, LedgerCalculator.computeBalanceStatus(100000L, 95000L))
        // exactly zero remaining -> NEGATIVE
        assertEquals(BalanceStatus.NEGATIVE, LedgerCalculator.computeBalanceStatus(100000L, 100000L))
        assertEquals(BalanceStatus.NEGATIVE, LedgerCalculator.computeBalanceStatus(100000L, 120000L))
        assertEquals(BalanceStatus.NEGATIVE, LedgerCalculator.computeBalanceStatus(0L, 100L))
    }

    @Test
    fun computeMonthSummary_sumsOnlySelectedMonth() {
        val transactions = listOf(
            tx("1", TransactionType.INCOME, 200000L, ts(today), "2026-12"),
            tx("2", TransactionType.EXPENSE, 120000L, ts(today), "2026-12"),
            tx("3", TransactionType.EXPENSE, 30000L, ts(today), "2026-12"),
            tx("4", TransactionType.INCOME, 999999L, ts(today), "2026-11")
        )

        val summary = LedgerCalculator.computeMonthSummary("2026-12", transactions)

        assertEquals("2026-12", summary.monthKey)
        assertEquals(200000L, summary.totalIncomeKurus)
        assertEquals(150000L, summary.totalExpenseKurus)
        assertEquals(3, summary.transactionCount)
        assertEquals(50000L, summary.balanceKurus)
        assertEquals(75, summary.spentPercent)
        assertEquals(25, summary.remainingPercent)
    }

    @Test
    fun computeMonthSummary_percentagesWithNoIncome() {
        val expenseOnly = listOf(
            tx("1", TransactionType.EXPENSE, 500L, ts(today), "2026-12")
        )
        val expenseSummary = LedgerCalculator.computeMonthSummary("2026-12", expenseOnly)
        assertEquals(-500L, expenseSummary.balanceKurus)
        assertEquals(100, expenseSummary.spentPercent)
        assertEquals(0, expenseSummary.remainingPercent)

        val emptySummary = LedgerCalculator.computeMonthSummary("2026-12", emptyList())
        assertEquals(0L, emptySummary.balanceKurus)
        assertEquals(0, emptySummary.spentPercent)
        assertEquals(0, emptySummary.remainingPercent)
    }

    @Test
    fun computeLast12MonthsSummaries_returnsTwelveChronologicalMonthsEndingAtAnchor() {
        val anchor = YearMonth.of(2026, 2)
        val transactions = listOf(
            tx("jan", TransactionType.INCOME, 100000L, ts(LocalDate.of(2026, 1, 5)), "2026-01"),
            tx("feb", TransactionType.EXPENSE, 25000L, ts(LocalDate.of(2026, 2, 3)), "2026-02"),
            tx("outside", TransactionType.INCOME, 999999L, ts(LocalDate.of(2025, 2, 28)), "2025-02")
        )

        val summaries = LedgerCalculator.computeLast12MonthsSummaries(anchor, transactions)

        assertEquals(12, summaries.size)
        assertEquals(
            listOf(
                "2025-03", "2025-04", "2025-05", "2025-06",
                "2025-07", "2025-08", "2025-09", "2025-10",
                "2025-11", "2025-12", "2026-01", "2026-02"
            ),
            summaries.map { it.monthKey }
        )

        val january = summaries.first { it.monthKey == "2026-01" }
        assertEquals(100000L, january.totalIncomeKurus)
        assertEquals(0L, january.totalExpenseKurus)
        assertEquals(1, january.transactionCount)

        val february = summaries.last()
        assertEquals("2026-02", february.monthKey)
        assertEquals(0L, february.totalIncomeKurus)
        assertEquals(25000L, february.totalExpenseKurus)
        assertEquals(1, february.transactionCount)

        assertEquals(0, summaries.first { it.monthKey == "2025-12" }.transactionCount)
        assertEquals(12, summaries.map { it.monthKey }.distinct().size)
    }

    @Test
    fun filterTransactions_filtersByPeriodAndTagAndSortsDescending() {
        val dec10 = ts(LocalDate.of(2026, 12, 10), 12, 0)
        val dec11 = ts(LocalDate.of(2026, 12, 11), 0, 0)
        val dec17 = ts(LocalDate.of(2026, 12, 17), 23, 59)
        val dec18 = ts(LocalDate.of(2026, 12, 18), 0, 0)
        val dec24 = ts(LocalDate.of(2026, 12, 24), 10, 0)
        val nov5 = ts(LocalDate.of(2026, 11, 5), 9, 0)

        val t1 = tx("t1", TransactionType.EXPENSE, 100L, dec10, "2026-12", tagId = 1L)
        val t2 = tx("t2", TransactionType.EXPENSE, 200L, dec11, "2026-12", tagId = 2L)
        val t3 = tx("t3", TransactionType.EXPENSE, 300L, dec17, "2026-12", tagId = 1L)
        val t4 = tx("t4", TransactionType.EXPENSE, 400L, dec18, "2026-12", tagId = 2L)
        val t5 = tx("t5", TransactionType.EXPENSE, 500L, dec24, "2026-12", tagId = 1L)
        val t6 = tx("t6", TransactionType.EXPENSE, 600L, nov5, "2026-11", tagId = 2L)
        val all = listOf(t3, t1, t6, t5, t2, t4)

        val activeMonth = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.ACTIVE_MONTH, today = today, zoneId = zone
        )
        assertEquals(listOf("t5", "t4", "t3", "t2", "t1"), activeMonth.map { it.uuid })

        val previousMonth = LedgerCalculator.filterTransactions(
            all, "2026-11", HistoryFilter.ACTIVE_MONTH, today = today, zoneId = zone
        )
        assertEquals(listOf("t6"), previousMonth.map { it.uuid })

        val last7 = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.LAST_7_DAYS, today = today, zoneId = zone
        )
        assertEquals(listOf("t5", "t4"), last7.map { it.uuid })

        val last14 = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.LAST_14_DAYS, today = today, zoneId = zone
        )
        assertEquals(listOf("t5", "t4", "t3", "t2"), last14.map { it.uuid })

        val allTime = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.ALL_TIME, today = today, zoneId = zone
        )
        assertEquals(listOf("t5", "t4", "t3", "t2", "t1", "t6"), allTime.map { it.uuid })

        val activeTag1 = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.ACTIVE_MONTH,
            selectedTagId = 1L, today = today, zoneId = zone
        )
        assertEquals(listOf("t5", "t3", "t1"), activeTag1.map { it.uuid })

        val allTag2 = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.ALL_TIME,
            selectedTagId = 2L, today = today, zoneId = zone
        )
        assertEquals(listOf("t4", "t2", "t6"), allTag2.map { it.uuid })

        val noMatch = LedgerCalculator.filterTransactions(
            all, "2026-12", HistoryFilter.ACTIVE_MONTH,
            selectedTagId = 999L, today = today, zoneId = zone
        )
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun groupByDay_groupsChronologicallyDescendingWithAccurateNetTotals() {
        val dec24 = LocalDate.of(2026, 12, 24)
        val dec23 = LocalDate.of(2026, 12, 23)
        val transactions = listOf(
            tx("a", TransactionType.EXPENSE, 1000L, ts(dec23, 9, 0), "2026-12"),
            tx("b", TransactionType.EXPENSE, 2000L, ts(dec24, 8, 0), "2026-12"),
            tx("c", TransactionType.INCOME, 5000L, ts(dec24, 10, 0), "2026-12"),
            tx("d", TransactionType.EXPENSE, 500L, ts(dec24, 7, 0), "2026-12")
        )

        val groups = LedgerCalculator.groupByDay(transactions, today = today, zoneId = zone)

        assertEquals(2, groups.size)
        assertEquals(dec24, groups[0].date)
        assertEquals(dec23, groups[1].date)
        assertEquals("Bugün", groups[0].label)
        assertEquals("Dün", groups[1].label)

        val todayGroup = groups[0]
        assertEquals(listOf("c", "b", "d"), todayGroup.transactions.map { it.uuid })
        assertEquals(5000L, todayGroup.totalIncomeKurus)
        assertEquals(2500L, todayGroup.totalExpenseKurus)
        assertEquals(2500L, todayGroup.netKurus)

        val yesterdayGroup = groups[1]
        assertEquals(listOf("a"), yesterdayGroup.transactions.map { it.uuid })
        assertEquals(0L, yesterdayGroup.totalIncomeKurus)
        assertEquals(1000L, yesterdayGroup.totalExpenseKurus)
        assertEquals(-1000L, yesterdayGroup.netKurus)
    }

    @Test
    fun computeTagBreakdown_sortsByTotalAndExcludesOppositeType() {
        val tags = listOf(
            Tag(id = 1L, name = "Market", colorHex = 0xFF34D399L),
            Tag(id = 2L, name = "Fatura", colorHex = 0xFF38BDF8L)
        )
        val transactions = listOf(
            tx("1", TransactionType.EXPENSE, 30000L, 1000L, "2026-12", tagId = 1L, tagName = "Market"),
            tx("2", TransactionType.EXPENSE, 30000L, 2000L, "2026-12", tagId = 1L, tagName = "Market"),
            tx("3", TransactionType.EXPENSE, 40000L, 3000L, "2026-12", tagId = 2L, tagName = "Fatura"),
            tx("4", TransactionType.INCOME, 999999L, 4000L, "2026-12", tagId = 1L, tagName = "Market")
        )

        val breakdown = LedgerCalculator.computeTagBreakdown(
            transactions = transactions,
            tags = tags,
            type = TransactionType.EXPENSE
        )

        assertEquals(2, breakdown.size)
        val market = breakdown[0]
        assertEquals(1L, market.tagId)
        assertEquals("Market", market.tagName)
        assertEquals(0xFF34D399L, market.colorHex)
        assertEquals(60000L, market.totalKurus)
        assertEquals(2, market.count)
        assertEquals(60, market.percent)
        assertEquals(0.6f, market.fraction, 0.0001f)

        val fatura = breakdown[1]
        assertEquals(2L, fatura.tagId)
        assertEquals("Fatura", fatura.tagName)
        assertEquals(0xFF38BDF8L, fatura.colorHex)
        assertEquals(40000L, fatura.totalKurus)
        assertEquals(1, fatura.count)
        assertEquals(40, fatura.percent)
        assertEquals(0.4f, fatura.fraction, 0.0001f)
    }

    @Test
    fun computeTagBreakdown_returnsEmptyWhenNoMatchingTransactions() {
        val result = LedgerCalculator.computeTagBreakdown(
            transactions = listOf(
                tx("1", TransactionType.INCOME, 10000L, 1000L, "2026-12", tagId = 1L, tagName = "Market")
            ),
            tags = listOf(Tag(id = 1L, name = "Market", colorHex = 0xFF34D399L)),
            type = TransactionType.EXPENSE
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun reportPeriodSummary_matchesTagBreakdownTotalsForLast7DaysAndAllTime() {
        val tags = listOf(
            Tag(id = 1L, name = "Market", colorHex = 0xFF34D399L),
            Tag(id = 2L, name = "Fatura", colorHex = 0xFF38BDF8L)
        )
        val transactions = listOf(
            tx("old-nov", TransactionType.EXPENSE, 40000L, ts(LocalDate.of(2026, 11, 10), 12, 0), "2026-11", tagId = 2L, tagName = "Fatura"),
            tx("early-dec", TransactionType.EXPENSE, 15000L, ts(LocalDate.of(2026, 12, 5), 10, 0), "2026-12", tagId = 1L, tagName = "Market"),
            tx("recent-exp", TransactionType.EXPENSE, 25000L, ts(today, 11, 0), "2026-12", tagId = 1L, tagName = "Market"),
            tx("recent-inc", TransactionType.INCOME, 100000L, ts(today, 9, 0), "2026-12", tagId = null, tagName = "Maaş")
        )

        val last7 = com.lyldz.yekun.ui.LedgerUiProjection.project(
            transactions = transactions,
            tags = tags,
            settings = UserSettings(),
            query = com.lyldz.yekun.ui.LedgerQuery(
                selectedMonthKey = "2026-12",
                currentDate = today,
                selectedExpenseTagId = 1L,
                selectedIncomeTagId = -1L,
                historyFilter = HistoryFilter.LAST_7_DAYS,
                historyTagFilter = null
            )
        )
        assertEquals(last7.reportPeriodSummary.totalExpenseKurus, last7.reportTagBreakdown.sumOf { it.totalKurus })
        assertEquals(25000L, last7.reportPeriodSummary.totalExpenseKurus)
        assertEquals(100000L, last7.reportPeriodSummary.totalIncomeKurus)

        val allTime = com.lyldz.yekun.ui.LedgerUiProjection.project(
            transactions = transactions,
            tags = tags,
            settings = UserSettings(),
            query = com.lyldz.yekun.ui.LedgerQuery(
                selectedMonthKey = "2026-12",
                currentDate = today,
                selectedExpenseTagId = 1L,
                selectedIncomeTagId = -1L,
                historyFilter = HistoryFilter.ALL_TIME,
                historyTagFilter = null
            )
        )
        assertEquals(allTime.reportPeriodSummary.totalExpenseKurus, allTime.reportTagBreakdown.sumOf { it.totalKurus })
        assertEquals(80000L, allTime.reportPeriodSummary.totalExpenseKurus)
        assertEquals(100000L, allTime.reportPeriodSummary.totalIncomeKurus)
        assertEquals(4, allTime.reportPeriodSummary.transactionCount)
    }
}
