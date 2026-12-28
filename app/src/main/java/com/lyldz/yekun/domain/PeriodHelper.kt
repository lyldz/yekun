package com.lyldz.yekun.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

object PeriodHelper {

    private val monthNames = listOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
    )

    private val shortMonthNames = listOf(
        "Oca", "Şub", "Mar", "Nis", "May", "Haz",
        "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
    )

    fun monthKeyOf(date: LocalDate): String = monthKeyOf(YearMonth.from(date))

    fun monthKeyOf(ym: YearMonth): String =
        String.format(Locale.ROOT, "%04d-%02d", ym.year, ym.monthValue)

    fun monthKeyOf(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        monthKeyOf(Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate())

    fun parseYearMonth(monthKey: String): YearMonth {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: YearMonth.now().year
        val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: YearMonth.now().monthValue
        return YearMonth.of(year, month)
    }

    fun monthName(monthKey: String): String {
        val ym = parseYearMonth(monthKey)
        return monthNames[ym.monthValue - 1]
    }

    fun shortMonthName(monthKey: String): String {
        val ym = parseYearMonth(monthKey)
        return shortMonthNames[ym.monthValue - 1]
    }

    fun monthYearLabel(monthKey: String): String {
        val ym = parseYearMonth(monthKey)
        return "${monthNames[ym.monthValue - 1]} ${ym.year}"
    }

    /**
     * Returns the last 12 month keys in chronological order (oldest first, anchor last).
     */
    fun lastTwelveMonthKeys(anchor: YearMonth): List<String> =
        (11 downTo 0).map { offset -> monthKeyOf(anchor.minusMonths(offset.toLong())) }

    fun activeMonthPillLabel(monthKey: String, today: LocalDate): String {
        val selected = parseYearMonth(monthKey)
        val current = YearMonth.from(today)
        return if (selected == current) {
            "${monthNames[selected.monthValue - 1]} · ${today.dayOfMonth}. Gün"
        } else {
            "${monthNames[selected.monthValue - 1]} ${selected.year}"
        }
    }

    fun formatDayHeader(date: LocalDate, today: LocalDate): String = when {
        date == today -> "Bugün"
        date == today.minusDays(1) -> "Dün"
        date.year == today.year -> "${date.dayOfMonth} ${monthNames[date.monthValue - 1]}"
        else -> "${date.dayOfMonth} ${monthNames[date.monthValue - 1]} ${date.year}"
    }

    fun formatShortDate(date: LocalDate): String =
        "${date.dayOfMonth} ${shortMonthNames[date.monthValue - 1]}"

    fun formatTimestampShort(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val month = shortMonthNames[dt.monthValue - 1]
        return String.format(
            Locale.ROOT,
            "%d %s %02d:%02d",
            dt.dayOfMonth,
            month,
            dt.hour,
            dt.minute
        )
    }

    fun formatCsvDate(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return String.format(
            Locale.ROOT,
            "%04d-%02d-%02d %02d:%02d",
            dt.year,
            dt.monthValue,
            dt.dayOfMonth,
            dt.hour,
            dt.minute
        )
    }

    fun elapsedDaysInMonth(monthKey: String, today: LocalDate): Int {
        val ym = parseYearMonth(monthKey)
        val current = YearMonth.from(today)
        return when {
            ym == current -> today.dayOfMonth
            ym.isBefore(current) -> ym.lengthOfMonth()
            else -> 0
        }
    }

    fun daysBetweenInclusive(start: LocalDate, end: LocalDate): Int =
        (ChronoUnit.DAYS.between(start, end) + 1L).coerceAtLeast(1L).toInt()
}
