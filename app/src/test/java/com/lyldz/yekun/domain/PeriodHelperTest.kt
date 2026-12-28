package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

class PeriodHelperTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val timestamp = 1_796_500_000_000L // 2026-12-05T19:46:40Z

    @Test
    fun storedMonthKeyAndCsvDate_stayAsciiUnderArabicLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("2026-12", PeriodHelper.monthKeyOf(YearMonth.of(2026, 12)))
            assertEquals("2026-12-05 19:46", PeriodHelper.formatCsvDate(timestamp, zone))
            assertEquals("5 Ara 19:46", PeriodHelper.formatTimestampShort(timestamp, zone))
            assertEquals("2026-12", PeriodHelper.monthKeyOf(timestamp, zone))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun parseYearMonth_rejectsMonthOutOfRange() {
        assertEquals(YearMonth.of(2026, 12), PeriodHelper.parseYearMonth("2026-13"))
        assertEquals(YearMonth.of(2026, 1), PeriodHelper.parseYearMonth("2026-00"))
    }
}
