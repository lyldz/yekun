package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class DataPortabilityTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val timestamp = 1_796_500_000_000L // 2026-12-05T22:46:40Z

    private fun tx(
        type: TransactionType = TransactionType.EXPENSE,
        amount: Long = 123_450L,
        tagName: String = "Market",
        note: String = "Not",
        uuid: String = "uuid-1"
    ) = Transaction(
        type = type,
        amountKurus = amount,
        tagId = 1L,
        tagName = tagName,
        note = note,
        timestampMillis = timestamp,
        monthKey = "2026-12",
        uuid = uuid
    )

    @Test
    fun exportToCsv_hasUtf8BomHeaderAndNumericAmounts() {
        val csv = DataPortability.exportToCsv(
            transactions = listOf(tx()),
            currencySymbol = "₺",
            zoneId = zone
        )

        assertTrue(csv.startsWith("\uFEFF"))
        val header = csv.removePrefix("\uFEFF").lineSequence().first()
        assertEquals("Tarih;Ay;Tür;Etiket;Tutar (₺);Tutar (Kuruş);Not", header)

        val row = csv.removePrefix("\uFEFF").lineSequence().drop(1).first()
        val cells = row.split(';')
        assertEquals("2026-12-05 19:46", cells[0])
        assertEquals("2026-12", cells[1])
        assertEquals("Gider", cells[2])
        assertEquals("Market", cells[3])
        assertEquals("-1234,50", cells[4])
        assertEquals("-123450", cells[5])
        assertEquals("Not", cells[6])
    }

    @Test
    fun exportToCsv_escapesQuotesSemicolonsAndNewlines() {
        val csv = DataPortability.exportToCsv(
            transactions = listOf(tx(note = "a;b \"c\"\nd")),
            currencySymbol = "₺",
            zoneId = zone
        )
        assertTrue(csv.contains("\"a;b \"\"c\"\"\nd\""))
    }

    @Test
    fun exportToCsv_prefixesFormulaLikeTextCellsButNotNumericColumns() {
        val csv = DataPortability.exportToCsv(
            transactions = listOf(
                tx(
                    tagName = "=HYPERLINK(\"https://evil.example\",\"Tıkla\")",
                    note = "=1+1",
                    uuid = "uuid-formula"
                ),
                tx(
                    type = TransactionType.INCOME,
                    amount = 5L,
                    tagName = "+Ekle",
                    note = "@SUM(A1)",
                    uuid = "uuid-formula-2"
                )
            ),
            currencySymbol = "₺",
            zoneId = zone
        )
        val rows = csv.removePrefix("\uFEFF").lineSequence().drop(1).toList()
        val expenseRow = rows.first { it.contains("HYPERLINK") }
        assertTrue(expenseRow.contains("'=HYPERLINK"))
        assertTrue(expenseRow.contains("'=1+1"))
        assertTrue(expenseRow.contains(";-1234,50;-123450;"))

        val incomeRow = rows.first { it.contains("+Ekle") }
        assertTrue(incomeRow.contains("'+Ekle"))
        assertTrue(incomeRow.contains("'@SUM(A1)"))
        assertTrue(incomeRow.contains(";0,05;5;"))
    }

    @Test
    fun exportToCsv_keepsNormalTextUnchanged() {
        val csv = DataPortability.exportToCsv(
            transactions = listOf(tx(tagName = "Sağlık", note = "Öğle yemeği")),
            currencySymbol = "₺",
            zoneId = zone
        )
        val row = csv.removePrefix("\uFEFF").lineSequence().drop(1).first()
        assertTrue(row.contains(";Sağlık;"))
        assertTrue(row.endsWith(";Öğle yemeği"))
        assertFalse(row.contains("'"))
    }
}
