package com.lyldz.yekun.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Saf döviz hesapları. Para için Float/Double kullanılmaz.
 *
 * Kur haritası "1 TRY karşılığı birim" biçimindedir (API tabanı TRY).
 */
object CurrencyConverter {

    private const val BASE_CODE = "TRY"
    private const val MAX_TRANSFER_INTEGER_DIGITS = 10
    private const val RATE_MIN_DECIMALS = 4
    private val RATE_SIGNIFICANT = MathContext(4, RoundingMode.HALF_UP)

    /** En fazla 15 tam hane, isteğe bağlı tek ayraç (virgül/nokta) ve 2 ondalık. */
    private val AMOUNT_INPUT = Regex("""\d{0,15}([.,]\d{0,2})?""")

    private val UPDATED_AT_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    /** [from] → [to] çevirisi; kurlardan biri yoksa `null`. */
    fun convert(
        amount: BigDecimal,
        from: String,
        to: String,
        rates: Map<String, BigDecimal>
    ): BigDecimal? {
        if (from == to) return amount
        val fromRate = rates[from] ?: return null
        if (fromRate.signum() <= 0) return null
        val toRate = rates[to] ?: return null
        if (toRate.signum() <= 0) return null
        return amount.multiply(toRate).divide(fromRate, MathContext.DECIMAL128)
    }

    fun isValidAmountInput(text: String): Boolean = AMOUNT_INPUT.matches(text)

    fun parseAmount(text: String): BigDecimal? {
        if (!isValidAmountInput(text) || text.none { it.isDigit() }) return null
        return BigDecimal(text.replace(',', '.'))
    }

    /** Çevirici açılırken tutar: hesap makinesi girişi pozitifse o, değilse "1". */
    fun initialAmount(rawInput: String): String =
        if (TurkishCurrencyFormatter.parseToKurus(rawInput) > 0L) {
            rawInput.trimEnd(',')
        } else {
            "1"
        }

    fun defaultTarget(from: String): String = if (from == "USD") "EUR" else "USD"

    /** Kur satırında kullanılan kısa etiket: TRY için "₺", diğerleri için kod. */
    fun label(code: String): String = if (code == BASE_CODE) "₺" else code

    /** Türkçe biçim, 2 ondalık: 1234567.885 → "1.234.567,89". */
    fun formatAmount(amount: BigDecimal): String =
        formatTurkish(amount.setScale(2, RoundingMode.HALF_UP))

    /**
     * En az 4 ondalık; 1'den küçük değerlerde 4 anlamlı basamak korunur,
     * böylece çok küçük kurlar "0,0000" görünmez.
     */
    fun formatRate(rate: BigDecimal): String {
        val decimals = if (rate >= BigDecimal.ONE) {
            RATE_MIN_DECIMALS
        } else {
            maxOf(RATE_MIN_DECIMALS, rate.round(RATE_SIGNIFICANT).stripTrailingZeros().scale())
        }
        return formatTurkish(rate.setScale(decimals, RoundingMode.HALF_UP))
    }

    /**
     * Hesap makinesi girişi (`rawInput`) biçimi, ör. "1234,56".
     * 10 tam haneyi aşan tutarlar için `null`.
     */
    fun toRawInput(amount: BigDecimal): String? {
        val rounded = amount.setScale(2, RoundingMode.HALF_UP)
        if (rounded.precision() - rounded.scale() > MAX_TRANSFER_INTEGER_DIGITS) return null
        return rounded.toPlainString().replace('.', ',')
    }

    fun formatUpdatedAt(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        UPDATED_AT_FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    private fun formatTurkish(value: BigDecimal): String {
        val plain = value.abs().toPlainString()
        val integerPart = plain.substringBefore('.')
        val decimalPart = plain.substringAfter('.', "")
        val grouped = integerPart.reversed().chunked(3).joinToString(".").reversed()
        val sign = if (value.signum() < 0) "−" else ""
        return if (decimalPart.isEmpty()) "$sign$grouped" else "$sign$grouped,$decimalPart"
    }
}
