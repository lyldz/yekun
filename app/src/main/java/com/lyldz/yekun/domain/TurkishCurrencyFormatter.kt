package com.lyldz.yekun.domain

/**
 * Pure Long-kuruş currency formatter and calculator keypad state machine.
 * Never uses Double/Float for money parsing, storage, or formatting to avoid rounding errors.
 */
object TurkishCurrencyFormatter {

    const val MAX_INTEGER_DIGITS = 10
    const val MAX_DECIMAL_DIGITS = 2

    fun appendDigit(current: String, digit: Char): String {
        if (!digit.isDigit()) return current
        val sanitized = sanitizeRaw(current)
        val commaIndex = sanitized.indexOf(',')
        return if (commaIndex >= 0) {
            val decimals = sanitized.substring(commaIndex + 1)
            if (decimals.length >= MAX_DECIMAL_DIGITS) sanitized else sanitized + digit
        } else {
            when {
                sanitized.isEmpty() -> digit.toString()
                sanitized == "0" -> digit.toString()
                sanitized.length >= MAX_INTEGER_DIGITS -> sanitized
                else -> sanitized + digit
            }
        }
    }

    fun appendComma(current: String): String {
        val sanitized = sanitizeRaw(current)
        if (sanitized.contains(',')) return sanitized
        return if (sanitized.isEmpty()) "0," else "$sanitized,"
    }

    fun backspace(current: String): String {
        val sanitized = sanitizeRaw(current)
        if (sanitized.isEmpty()) return ""
        return sanitized.dropLast(1)
    }

    /**
     * Limits free-form dialog amount input to digits, a single ',' or '.',
     * at most [MAX_INTEGER_DIGITS] integer digits, and at most [MAX_DECIMAL_DIGITS] decimals.
     */
    fun limitAmountInput(raw: String): String {
        val builder = StringBuilder()
        var hasSeparator = false
        var integerDigits = 0
        var decimalDigits = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (!hasSeparator) {
                        if (integerDigits < MAX_INTEGER_DIGITS) {
                            builder.append(ch)
                            integerDigits++
                        }
                    } else if (decimalDigits < MAX_DECIMAL_DIGITS) {
                        builder.append(ch)
                        decimalDigits++
                    }
                }
                (ch == ',' || ch == '.') && !hasSeparator -> {
                    builder.append(ch)
                    hasSeparator = true
                }
            }
        }
        return builder.toString()
    }

    /**
     * Parses a keypad string like "1234,5" or "1234,50" into kuruş (123450L).
     * Returns 0L when empty, malformed, exceeding [MAX_INTEGER_DIGITS] integer digits
     * or [MAX_DECIMAL_DIGITS] decimals, or if the result would overflow [Long].
     */
    fun parseToKurus(raw: String): Long {
        val sanitized = sanitizeRaw(raw)
        if (sanitized.isEmpty()) return 0L

        val commaIndex = sanitized.indexOf(',')
        val integerPart = if (commaIndex >= 0) sanitized.substring(0, commaIndex) else sanitized
        val decimalPart = if (commaIndex >= 0) sanitized.substring(commaIndex + 1) else ""

        val trimmedInteger = integerPart.trimStart('0')
        if (trimmedInteger.length > MAX_INTEGER_DIGITS) return 0L
        if (decimalPart.length > MAX_DECIMAL_DIGITS) return 0L

        val lira = if (trimmedInteger.isEmpty()) 0L else trimmedInteger.toLongOrNull() ?: return 0L
        val kurusStr = decimalPart.padEnd(MAX_DECIMAL_DIGITS, '0')
        val kurus = kurusStr.toLongOrNull() ?: return 0L

        if (lira > (Long.MAX_VALUE - kurus) / 100L) return 0L
        return lira * 100L + kurus
    }

    fun kurusToRawInput(kurus: Long): String {
        val absKurus = kotlin.math.abs(kurus)
        if (absKurus == 0L) return ""
        val lira = absKurus / 100L
        val rem = absKurus % 100L
        return if (rem == 0L) {
            lira.toString()
        } else {
            val dec = rem.toString().padStart(2, '0').trimEnd('0')
            "$lira,$dec"
        }
    }

    /**
     * Formats live calculator input with Turkish dot grouping while preserving trailing comma/digits.
     */
    fun formatLiveInput(raw: String, currencySymbol: String): String {
        val sanitized = sanitizeRaw(raw)
        if (sanitized.isEmpty()) return "0 $currencySymbol"

        val commaIndex = sanitized.indexOf(',')
        val integerPart = if (commaIndex >= 0) sanitized.substring(0, commaIndex) else sanitized
        val groupedInt = groupDigits(if (integerPart.isEmpty()) "0" else integerPart)

        return if (commaIndex >= 0) {
            val decimalPart = sanitized.substring(commaIndex + 1)
            "$groupedInt,$decimalPart $currencySymbol"
        } else {
            "$groupedInt $currencySymbol"
        }
    }

    /**
     * Formats kuruş into Turkish representation, e.g. 1245050L -> "12.450,50 ₺".
     */
    fun formatKurus(
        kurus: Long,
        currencySymbol: String,
        showSign: Boolean = false,
        hideZeroDecimals: Boolean = false
    ): String {
        val isNegative = kurus < 0L
        val absKurus = if (kurus == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(kurus)
        val lira = absKurus / 100L
        val rem = absKurus % 100L

        val groupedLira = groupDigits(lira.toString())
        val number = if (hideZeroDecimals && rem == 0L) {
            groupedLira
        } else {
            "$groupedLira,${rem.toString().padStart(2, '0')}"
        }

        val sign = when {
            isNegative -> "−"
            showSign && kurus > 0L -> "+"
            else -> ""
        }
        return "$sign$number $currencySymbol"
    }

    /**
     * Formats kuruş strictly for CSV export (no symbol, comma decimal, no thousands dot).
     */
    fun formatKurusPlain(kurus: Long): String {
        val isNegative = kurus < 0L
        val absKurus = kotlin.math.abs(kurus)
        val lira = absKurus / 100L
        val rem = absKurus % 100L
        val sign = if (isNegative) "-" else ""
        return "$sign$lira,${rem.toString().padStart(2, '0')}"
    }

    private fun sanitizeRaw(raw: String): String {
        val builder = StringBuilder()
        var hasComma = false
        for (ch in raw) {
            when {
                ch.isDigit() -> builder.append(ch)
                (ch == ',' || ch == '.') && !hasComma -> {
                    builder.append(',')
                    hasComma = true
                }
            }
        }
        return builder.toString()
    }

    private fun groupDigits(digits: String): String {
        val trimmed = digits.trimStart('0').ifEmpty { "0" }
        val result = StringBuilder()
        var count = 0
        for (i in trimmed.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) {
                result.append('.')
            }
            result.append(trimmed[i])
            count++
        }
        return result.reverse().toString()
    }
}
