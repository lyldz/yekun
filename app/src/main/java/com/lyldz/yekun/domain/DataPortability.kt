package com.lyldz.yekun.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId

object DataPortability {

    private const val UTF8_BOM = "\uFEFF"
    private const val BACKUP_VERSION = 1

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

    fun exportToJson(
        tags: List<Tag>,
        transactions: List<Transaction>,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("app", "Yekün")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAtMillis", exportedAtMillis)

        val tagsArray = JSONArray()
        for (tag in tags) {
            tagsArray.put(
                JSONObject().apply {
                    put("id", tag.id)
                    put("name", tag.name)
                    put("colorHex", tag.colorHex)
                    put("isDefault", tag.isDefault)
                    put("sortOrder", tag.sortOrder)
                }
            )
        }
        root.put("tags", tagsArray)

        val txArray = JSONArray()
        for (tx in transactions.sortedBy { it.timestampMillis }) {
            txArray.put(
                JSONObject().apply {
                    put("type", tx.type.storageValue)
                    put("amountKurus", tx.amountKurus)
                    if (tx.tagId != null) put("tagId", tx.tagId) else put("tagId", JSONObject.NULL)
                    put("tagName", tx.tagName)
                    put("note", tx.note)
                    put("timestampMillis", tx.timestampMillis)
                    put("monthKey", tx.monthKey)
                }
            )
        }
        root.put("transactions", txArray)
        return root.toString(2)
    }

    fun importFromJson(jsonText: String): Result<BackupPayload> = runCatching {
        val cleaned = jsonText.removePrefix(UTF8_BOM).trim()
        require(cleaned.isNotEmpty()) { "Yedek dosyası boş." }
        val root = JSONObject(cleaned)
        val version = root.optInt("version", 1)
        require(version in 1..BACKUP_VERSION) { "Desteklenmeyen yedek sürümü: $version" }

        val tagsJson = root.optJSONArray("tags") ?: JSONArray()
        val tags = mutableListOf<Tag>()
        for (i in 0 until tagsJson.length()) {
            val obj = tagsJson.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isEmpty()) continue
            tags.add(
                Tag(
                    id = obj.optLong("id", 0L),
                    name = name,
                    colorHex = obj.optLong("colorHex", 0xFF94A3B8L),
                    isDefault = obj.optBoolean("isDefault", false),
                    sortOrder = obj.optInt("sortOrder", i)
                )
            )
        }

        val txJson = root.optJSONArray("transactions") ?: JSONArray()
        val transactions = mutableListOf<Transaction>()
        for (i in 0 until txJson.length()) {
            val obj = txJson.getJSONObject(i)
            val amountKurus = obj.optLong("amountKurus", 0L)
            if (amountKurus <= 0L) continue
            val ts = obj.optLong("timestampMillis", 0L)
            if (ts <= 0L) continue
            val monthKey = obj.optString("monthKey").ifBlank { PeriodHelper.monthKeyOf(ts) }
            val tagId = if (obj.isNull("tagId")) null else obj.optLong("tagId")
            transactions.add(
                Transaction(
                    type = TransactionType.fromStorage(obj.optString("type", "EXPENSE")),
                    amountKurus = amountKurus,
                    tagId = tagId,
                    tagName = obj.optString("tagName", "Diğer").ifBlank { "Diğer" },
                    note = obj.optString("note", ""),
                    timestampMillis = ts,
                    monthKey = monthKey
                )
            )
        }

        BackupPayload(
            version = version,
            exportedAtMillis = root.optLong("exportedAtMillis", 0L),
            tags = tags,
            transactions = transactions
        )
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
