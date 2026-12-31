package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DataPortabilityTest {

    private val zone = ZoneId.of("Europe/Istanbul")
    private val fixedInstant = Instant.parse("2026-12-24T09:30:00Z").toEpochMilli()

    private fun tx(
        id: Long = 1L,
        type: TransactionType = TransactionType.EXPENSE,
        amountKurus: Long = 1234L,
        tagName: String = "Market",
        note: String = "not",
        timestampMillis: Long = fixedInstant,
        monthKey: String = "2026-12"
    ) = Transaction(
        id = id,
        type = type,
        amountKurus = amountKurus,
        tagId = null,
        tagName = tagName,
        note = note,
        timestampMillis = timestampMillis,
        monthKey = monthKey,
        uuid = "uuid-$id"
    )

    @Test
    fun exportToCsv_startsWithBomAndUsesSemicolonHeader() {
        val csv = DataPortability.exportToCsv(listOf(tx()), "₺", zone)

        assertTrue(csv.startsWith("\uFEFFTarih;Ay;Tür;Etiket;Tutar (₺);Tutar (Kuruş);Not"))
    }

    @Test
    fun exportToCsv_writesSignedAmountsAndEscapesSpecialCharacters() {
        val csv = DataPortability.exportToCsv(
            listOf(
                tx(id = 1L, type = TransactionType.INCOME, amountKurus = 50000L, tagName = "Maaş"),
                tx(
                    id = 2L,
                    type = TransactionType.EXPENSE,
                    amountKurus = 1234L,
                    tagName = "Market;Gıda",
                    note = "çay \"demlik\"\n2 adet",
                    timestampMillis = fixedInstant - 60_000L
                )
            ),
            "₺",
            zone
        )

        val lines = csv.removePrefix("\uFEFF").lineSequence().toList()
        assertEquals(
            "2026-12-24 12:30;2026-12;Gelir;Maaş;500,00;50000;not",
            lines[1]
        )
        assertEquals(
            "2026-12-24 12:29;2026-12;Gider;\"Market;Gıda\";-12,34;-1234;" +
                "\"çay \"\"demlik\"\"\n2 adet\"",
            lines.drop(2).joinToString("\n").trimEnd('\n')
        )
    }

    @Test
    fun buildPeriodSummaryText_includesTotalsAndTopBreakdown() {
        val text = DataPortability.buildPeriodSummaryText(
            periodTitle = "Aralık 2026",
            rangeLabel = "1 Ara – 31 Ara",
            incomeKurus = 100000L,
            expenseKurus = 25000L,
            breakdown = listOf(
                TagBreakdown(
                    tagId = 1L,
                    tagName = "Market",
                    colorHex = 0xFF34D399L,
                    totalKurus = 25000L,
                    count = 2,
                    percent = 100,
                    fraction = 1f
                )
            ),
            currencySymbol = "₺"
        )

        assertTrue(text.contains("Yekün — Aralık 2026"))
        assertTrue(text.contains("Toplam Gelir: 1.000,00 ₺"))
        assertTrue(text.contains("Toplam Gider: 250,00 ₺"))
        assertTrue(text.contains("Kasada Kalan: 750,00 ₺"))
        assertTrue(text.contains("• Market: 250,00 ₺ (%100)"))
    }

    @Test
    fun exportToCsv_escapesFormulaInjectionInTextColumnsWithoutBreakingNegativeAmounts() {
        val prefixes = listOf("=SUM(A1)", "+1+1", "-cmd", "@SUM", "\tfoo", "\rfoo")
        val txs = prefixes.mapIndexed { idx, value ->
            tx(
                id = idx.toLong() + 1L,
                type = TransactionType.EXPENSE,
                amountKurus = 1234L,
                tagName = value,
                note = value,
                timestampMillis = fixedInstant - (idx * 60_000L)
            )
        }

        val csv = DataPortability.exportToCsv(txs, "₺", zone).removePrefix("\uFEFF")
        val lines = csv.lineSequence().drop(1).filter { it.isNotEmpty() }.toList()

        // First 5 have no \r; negative amount columns remain -12,34 and -1234
        assertTrue(lines[0].contains(";'=SUM(A1);-12,34;-1234;'=SUM(A1)"))
        assertTrue(lines[1].contains(";'+1+1;-12,34;-1234;'+1+1"))
        assertTrue(lines[2].contains(";'-cmd;-12,34;-1234;'-cmd"))
        assertTrue(lines[3].contains(";'@SUM;-12,34;-1234;'@SUM"))
        assertTrue(lines[4].contains(";'\tfoo;-12,34;-1234;'\tfoo"))
        assertTrue(csv.contains(";\"'\rfoo\";-12,34;-1234;\"'\rfoo\""))
    }
}
