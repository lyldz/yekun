package com.lyldz.yekun.domain

import java.time.LocalDate
import java.math.BigInteger
import java.util.UUID

enum class TransactionType(val storageValue: String) {
    EXPENSE("EXPENSE"),
    INCOME("INCOME");

    companion object {
        fun fromStorage(value: String): TransactionType =
            if (value.equals(INCOME.storageValue, ignoreCase = true)) INCOME else EXPENSE
    }
}

enum class TagKind {
    EXPENSE,
    INCOME;

    companion object {
        fun fromStorage(value: String): TagKind =
            if (value.equals(INCOME.name, ignoreCase = true)) INCOME else EXPENSE
    }
}

fun TransactionType.toTagKind(): TagKind =
    if (this == TransactionType.INCOME) TagKind.INCOME else TagKind.EXPENSE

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
    val sortOrder: Int = 0,
    val kind: TagKind = TagKind.EXPENSE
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
    val balanceKurus: Long get() = safeBalance(totalIncomeKurus, totalExpenseKurus)
    val spentPercent: Int
        get() = if (totalIncomeKurus <= 0L) {
            if (totalExpenseKurus > 0L) 100 else 0
        } else {
            BigInteger.valueOf(totalExpenseKurus)
                .multiply(BigInteger.valueOf(100L))
                .divide(BigInteger.valueOf(totalIncomeKurus))
                .toLong()
                .coerceIn(0L, 999L)
                .toInt()
        }
    val remainingPercent: Int
        get() = if (totalIncomeKurus <= 0L) {
            0
        } else {
            BigInteger.valueOf(balanceKurus)
                .multiply(BigInteger.valueOf(100L))
                .divide(BigInteger.valueOf(totalIncomeKurus))
                .toLong()
                .coerceIn(0L, 100L)
                .toInt()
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
    val netKurus: Long get() = safeBalance(totalIncomeKurus, totalExpenseKurus)
}

private fun safeBalance(income: Long, expense: Long): Long = when {
    income >= expense -> income - expense
    else -> -kotlin.math.min(expense - income, Long.MAX_VALUE)
}

data class PeriodMeta(
    val title: String,
    val rangeLabel: String,
    val elapsedDays: Int
)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.OLED_DARK,
    val glowEnabled: Boolean = false,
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
        Tag(name = "Diğer", colorHex = 0xFF94A3B8L, isDefault = true, sortOrder = 7),
        Tag(
            name = "Maaş",
            colorHex = 0xFF2DD4BFL,
            isDefault = true,
            sortOrder = 8,
            kind = TagKind.INCOME
        ),
        Tag(
            name = "Ek Gelir",
            colorHex = 0xFFA3E635L,
            isDefault = true,
            sortOrder = 9,
            kind = TagKind.INCOME
        ),
        Tag(
            name = "Diğer Gelir",
            colorHex = 0xFF94A3B8L,
            isDefault = true,
            sortOrder = 10,
            kind = TagKind.INCOME
        )
    )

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
