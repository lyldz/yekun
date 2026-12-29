package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TearScanDomainRegressionTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val today: LocalDate = LocalDate.of(2024, 2, 29)

    private fun ts(date: LocalDate, hour: Int = 0, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun tx(
        uuid: String,
        amountKurus: Long,
        timestampMillis: Long,
        monthKey: String = "2024-02"
    ) = Transaction(
        id = 0L,
        type = TransactionType.EXPENSE,
        amountKurus = amountKurus,
        tagId = 1L,
        tagName = "Market",
        timestampMillis = timestampMillis,
        monthKey = monthKey,
        uuid = uuid
    )

    @Test
    fun filterTransactions_last7AndLast14ExcludeFutureTransactions() {
        val startOfToday = ts(today)
        val tomorrowNoon = ts(today.plusDays(1), 12, 0)
        val farFuture = ts(today.plusDays(10), 12, 0)
        val todayLate = ts(today, 23, 59)
        val oldest7 = ts(today.minusDays(6))
        val oldest14 = ts(today.minusDays(13))
        val tooOld = ts(today.minusDays(14), 23, 59)
        val transactions = listOf(
            tx("today-late", 100L, todayLate),
            tx("tomorrow", 200L, tomorrowNoon),
            tx("far-future", 300L, farFuture),
            tx("oldest-7", 400L, oldest7),
            tx("oldest-14", 500L, oldest14),
            tx("too-old", 600L, tooOld)
        )

        val last7 = LedgerCalculator.filterTransactions(
            allTransactions = transactions,
            selectedMonthKey = "2024-02",
            filter = HistoryFilter.LAST_7_DAYS,
            today = today,
            zoneId = zone
        )
        assertEquals(listOf("today-late", "oldest-7"), last7.map { it.uuid })

        val last14 = LedgerCalculator.filterTransactions(
            allTransactions = transactions,
            selectedMonthKey = "2024-02",
            filter = HistoryFilter.LAST_14_DAYS,
            today = today,
            zoneId = zone
        )
        assertEquals(
            listOf("today-late", "oldest-7", "oldest-14"),
            last14.map { it.uuid }
        )
    }

    @Test
    fun computePeriodMeta_allTimeIgnoresFutureOnlyTransactions() {
        val future = tx("future", 100L, ts(today.plusDays(1), 1, 0), "2024-03")
        val meta = LedgerCalculator.computePeriodMeta(
            filter = HistoryFilter.ALL_TIME,
            selectedMonthKey = "2024-02",
            allTransactions = listOf(future),
            today = today,
            zoneId = zone
        )

        assertEquals("Başlangıçtan Beri", meta.title)
        assertEquals("29 Şub", meta.rangeLabel)
        assertEquals(1, meta.elapsedDays)
    }

    @Test
    fun computePeriodMeta_allTimeUsesEarliestNonFutureTransaction() {
        val past = tx("past", 100L, ts(LocalDate.of(2024, 2, 1), 3, 0))
        val future = tx("future", 100L, ts(today.plusDays(1), 1, 0), "2024-03")
        val meta = LedgerCalculator.computePeriodMeta(
            filter = HistoryFilter.ALL_TIME,
            selectedMonthKey = "2024-02",
            allTransactions = listOf(future, past),
            today = today,
            zoneId = zone
        )

        assertEquals("1 Şub – 29 Şub", meta.rangeLabel)
        assertEquals(29, meta.elapsedDays)
    }

    @Test
    fun filterTransactions_last7DoesNotRegressBoundaryCases() {
        val transactions = listOf(
            tx("cutoff", 100L, ts(today.minusDays(6))),
            tx("before-cutoff", 100L, ts(today.minusDays(6)) - 1L)
        )
        val last7 = LedgerCalculator.filterTransactions(
            allTransactions = transactions,
            selectedMonthKey = "2024-02",
            filter = HistoryFilter.LAST_7_DAYS,
            today = today,
            zoneId = zone
        )
        assertEquals(listOf("cutoff"), last7.map { it.uuid })
        assertFalse(last7.any { it.uuid == "before-cutoff" })
        assertTrue(last7.all { it.timestampMillis >= ts(today.minusDays(6)) })
    }
}
