package com.lyldz.yekun.domain

import java.time.LocalDate
import java.util.Locale
import java.util.UUID

const val MAX_TAG_NAME_LENGTH = 24

private val TURKISH_LOCALE: Locale = Locale.forLanguageTag("tr-TR")

fun normalizeTurkishTagName(name: String): String =
    name.trim().lowercase(TURKISH_LOCALE)

enum class TransactionType(val storageValue: String) {
    EXPENSE("EXPENSE"),
    INCOME("INCOME");

    companion object {
        fun fromStorage(value: String): TransactionType =
            if (value.equals(INCOME.storageValue, ignoreCase = true)) INCOME else EXPENSE
    }
}

enum class BalanceStatus {
    HEALTHY,
    WARNING,
    NEGATIVE
}

enum class AppThemeMode(val label: String, val description: String) {
    BUCKWHEAT_LIGHT(
        label = "Buckwheat Açık",
        description = "Sıcak krem zemin, adaçayı yeşili vurgu"
    ),
    OLED_DARK(
        label = "Işıl Işıl OLED Koyu",
        description = "Saf siyah #000000 zemin, parlayan bakiye"
    ),
    SYSTEM_DYNAMIC(
        label = "Sistem / Dinamik",
        description = "Android duvar kağıdı renkleriyle uyumlu"
    )
}

enum class CurrencyOption(val symbol: String, val label: String) {
    TRY("₺", "Türk Lirası (₺)"),
    USD("$", "ABD Doları ($)"),
    EUR("€", "Euro (€)"),
    GBP("£", "İngiliz Sterlini (£)");

    companion object {
        fun fromSymbol(symbol: String): CurrencyOption =
            entries.firstOrNull { it.symbol == symbol } ?: TRY
    }
}

enum class HistoryFilter(val label: String) {
    ACTIVE_MONTH("Aktif Ay"),
    LAST_7_DAYS("Son 7 Gün"),
    LAST_14_DAYS("Son 14 Gün"),
    ALL_TIME("Başlangıçtan Beri")
}

data class Tag(
    val id: Long = 0L,
    val name: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

data class Transaction(
    val id: Long = 0L,
    val type: TransactionType,
    val amountKurus: Long,
    val tagId: Long?,
    val tagName: String,
    val note: String = "",
    val timestampMillis: Long,
    val monthKey: String,
    val uuid: String = UUID.randomUUID().toString()
)

data class MonthSummary(
    val monthKey: String,
    val totalIncomeKurus: Long,
    val totalExpenseKurus: Long,
    val transactionCount: Int
) {
    val balanceKurus: Long get() = totalIncomeKurus - totalExpenseKurus
    val spentPercent: Int
        get() = if (totalIncomeKurus <= 0L) {
            if (totalExpenseKurus > 0L) 100 else 0
        } else {
            ((totalExpenseKurus * 100L) / totalIncomeKurus).coerceIn(0L, 999L).toInt()
        }
    val remainingPercent: Int
        get() = if (totalIncomeKurus <= 0L) {
            0
        } else {
            ((balanceKurus * 100L) / totalIncomeKurus).coerceIn(0L, 100L).toInt()
        }
}

data class TagBreakdown(
    val tagId: Long?,
    val tagName: String,
    val colorHex: Long,
    val totalKurus: Long,
    val count: Int,
    val percent: Int,
    val fraction: Float
)

data class DayGroup(
    val date: LocalDate,
    val label: String,
    val transactions: List<Transaction>,
    val totalExpenseKurus: Long,
    val totalIncomeKurus: Long
) {
    val netKurus: Long get() = totalIncomeKurus - totalExpenseKurus
}

data class PeriodMeta(
    val title: String,
    val rangeLabel: String,
    val elapsedDays: Int
)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.OLED_DARK,
    val glowEnabled: Boolean = true,
    val currency: CurrencyOption = CurrencyOption.TRY,
    val hapticsEnabled: Boolean = true,
    val quickStartDismissed: Boolean = false
)

object DefaultTags {
    val list: List<Tag> = listOf(
        Tag(name = "Market", colorHex = 0xFF34D399L, isDefault = true, sortOrder = 0),
        Tag(name = "Fatura", colorHex = 0xFF38BDF8L, isDefault = true, sortOrder = 1),
        Tag(name = "Yemek", colorHex = 0xFFFB923CL, isDefault = true, sortOrder = 2),
        Tag(name = "Ulaşım", colorHex = 0xFFFBBF24L, isDefault = true, sortOrder = 3),
        Tag(name = "Kırtasiye", colorHex = 0xFFA78BFAL, isDefault = true, sortOrder = 4),
        Tag(name = "Sağlık", colorHex = 0xFFFB7185L, isDefault = true, sortOrder = 5),
        Tag(name = "Giyim", colorHex = 0xFFF472B6L, isDefault = true, sortOrder = 6),
        Tag(name = "Diğer", colorHex = 0xFF94A3B8L, isDefault = true, sortOrder = 7)
    )

    val incomeSuggestions: List<Pair<String, Long>> = listOf(
        "Maaş" to 0xFF18E299L,
        "Ek Gelir" to 0xFF34D399L,
        "İade" to 0xFF38BDF8L,
        "Hediye" to 0xFFFBBF24L,
        "Diğer" to 0xFF94A3B8L
    )

    /**
     * Gelir modu için Room şemasını değiştirmeden gelir odaklı etiket listesi üretir.
     * Veritabanında aynı isimde etiket varsa onu kullanır; yoksa negatif sanal kimlikle öneri döner.
     */
    fun buildIncomeTags(dbTags: List<Tag>): List<Tag> {
        val dbByKey = dbTags.associateBy { normalizeTurkishTagName(it.name) }
        val seenKeys = mutableSetOf<String>()
        val result = mutableListOf<Tag>()
        incomeSuggestions.forEachIndexed { index, (name, colorHex) ->
            val key = normalizeTurkishTagName(name)
            seenKeys.add(key)
            val existing = dbByKey[key]
            result.add(
                existing ?: Tag(
                    id = -(index + 1L),
                    name = name,
                    colorHex = colorHex,
                    isDefault = true,
                    sortOrder = index
                )
            )
        }
        dbTags.filter { !it.isDefault }.forEach { custom ->
            if (seenKeys.add(normalizeTurkishTagName(custom.name))) {
                result.add(custom)
            }
        }
        return result
    }

    val customColorPalette: List<Long> = listOf(
        0xFF34D399L,
        0xFF38BDF8L,
        0xFFFB923CL,
        0xFFFBBF24L,
        0xFFA78BFAL,
        0xFFFB7185L,
        0xFFF472B6L,
        0xFF2DD4BFL,
        0xFF818CF8L,
        0xFFA3E635L
    )
}
