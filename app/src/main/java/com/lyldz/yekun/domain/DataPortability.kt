package com.lyldz.yekun.domain

import java.time.ZoneId

object DataPortability {

    private const val UTF8_BOM = "\uFEFF"

    /**
     * Generates Excel-compatible UTF-8 BOM CSV with semicolon delimiter for Turkish locale.
     */
    fun exportToCsv(
        transactions: List<Transaction>,
        currencySymbol: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine("Tarih;Ay;Tür;Etiket;Tutar ($currencySymbol);Tutar (Kuruş);Not")
        for (tx in transactions.sortedByDescending { it.timestampMillis }) {
            val dateStr = PeriodHelper.formatCsvDate(tx.timestampMillis, zoneId)
            val typeLabel = if (tx.type == TransactionType.INCOME) "Gelir" else "Gider"
            val signedKurus = if (tx.type == TransactionType.INCOME) tx.amountKurus else -tx.amountKurus
            val amountStr = TurkishCurrencyFormatter.formatKurusPlain(signedKurus)
            sb.append(csvEscape(dateStr)).append(';')
                .append(csvEscape(tx.monthKey)).append(';')
                .append(csvEscape(typeLabel)).append(';')
                .append(csvEscape(tx.tagName)).append(';')
                .append(csvEscape(amountStr)).append(';')
                .append(signedKurus).append(';')
                .append(csvEscape(tx.note))
                .append('\n')
        }
        return sb.toString()
    }

    fun buildPeriodSummaryText(
        periodTitle: String,
        rangeLabel: String,
        incomeKurus: Long,
        expenseKurus: Long,
        breakdown: List<TagBreakdown>,
        currencySymbol: String
    ): String {
        val balance = incomeKurus - expenseKurus
        val sb = StringBuilder()
        sb.appendLine("Yekün — $periodTitle")
        sb.appendLine("Dönem: $rangeLabel")
        sb.appendLine("━━━━━━━━━━━━━━━━━━")
        sb.appendLine("Toplam Gelir: ${TurkishCurrencyFormatter.formatKurus(incomeKurus, currencySymbol)}")
        sb.appendLine("Toplam Gider: ${TurkishCurrencyFormatter.formatKurus(expenseKurus, currencySymbol)}")
        sb.appendLine("Kasada Kalan: ${TurkishCurrencyFormatter.formatKurus(balance, currencySymbol)}")
        if (breakdown.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Etiket Dağılımı:")
            for (item in breakdown.take(8)) {
                val amt = TurkishCurrencyFormatter.formatKurus(item.totalKurus, currencySymbol)
                sb.appendLine("• ${item.tagName}: $amt (%${item.percent})")
            }
        }
        return sb.toString().trimEnd()
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(';') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
