package com.lyldz.yekun.domain

/**
 * Pure Long-kuruş currency formatter and calculator keypad state machine.
 * Never uses Double/Float for money parsing, storage, or formatting to avoid rounding errors.
 */
object TurkishCurrencyFormatter {

    private const val MAX_INTEGER_DIGITS = 10
    private const val MAX_DECIMAL_DIGITS = 2
    private const val MAX_DIALOG_INPUT_LENGTH = 24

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

    /**
     * Filters free-text amount input to digits and the two decimal separators.
     * The parser enforces the actual 10 integer / 2 decimal limits and reports
     * invalid input as `null` instead of silently truncating it.
     */
    fun filterAmountInput(input: String): String =
        input.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_DIALOG_INPUT_LENGTH)

    fun backspace(current: String): String {
        val sanitized = sanitizeRaw(current)
        if (sanitized.isEmpty()) return ""
        return sanitized.dropLast(1)
    }

    /**
     * Parses a keypad string like "1234,5" or "1234,50" into kuruş (123450L).
     *
     * Safe for all inputs: values outside the keypad's 10-integer/2-decimal
     * limits or otherwise invalid return `0L` instead of throwing.
     */
    fun parseToKurus(raw: String): Long {
        val sanitized = sanitizeRaw(raw)
        if (sanitized.isEmpty()) return 0L

        val commaIndex = sanitized.indexOf(',')
        val integerPart = if (commaIndex >= 0) sanitized.substring(0, commaIndex) else sanitized
        val decimalPart = if (commaIndex >= 0) sanitized.substring(commaIndex + 1) else ""

        val lira = if (integerPart.isEmpty()) 0L else integerPart.toLongOrNull() ?: return 0L
        if (integerPart.length > MAX_INTEGER_DIGITS || lira < 0L) return 0L
        val kurusStr = decimalPart.take(2).padEnd(2, '0')
        val kurus = kurusStr.toLongOrNull() ?: 0L

        return lira * 100L + kurus
    }

    /**
     * Parses user-entered free-text amounts in the Turkish (`1.234,56`) or
     * common English (`1,234.56`) convention.
     *
     * Returns `null` when the input is ambiguous, malformed, or exceeds the
     * 10 integer / 2 decimal limits. Never throws and never silently truncates.
     * Single-dot values with exactly three decimals and 1–3 leading digits
     * (e.g. `45.000`) are treated as Turkish thousands separators.
     */
    fun parseDialogAmount(raw: String): Long? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (text.any { !it.isDigit() && it != '.' && it != ',' }) return null

        val lastComma = text.lastIndexOf(',')
        val lastDot = text.lastIndexOf('.')
        var integerPart: String
        var decimalPart = ""

        when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    val intRaw = text.substring(0, lastComma)
                    if (!isGroupedInteger(intRaw, '.')) return null
                    integerPart = intRaw.replace(".", "")
                    decimalPart = text.substring(lastComma + 1)
                } else {
                    val intRaw = text.substring(0, lastDot)
                    if (!isGroupedInteger(intRaw, ',')) return null
                    integerPart = intRaw.replace(",", "")
                    decimalPart = text.substring(lastDot + 1)
                }
            }
            lastComma >= 0 -> {
                if (text.indexOf(',') != lastComma) return null
                integerPart = text.substring(0, lastComma)
                decimalPart = text.substring(lastComma + 1)
            }
            lastDot >= 0 -> {
                val dotCount = text.count { it == '.' }
                if (dotCount > 1) {
                    if (!isGroupedInteger(text, '.')) return null
                    integerPart = text.replace(".", "")
                } else {
                    val intRaw = text.substring(0, lastDot)
                    val dec = text.substring(lastDot + 1)
                    if (!dec.all { it.isDigit() }) return null
                    if (dec.length == 3 && intRaw.length in 1..3 &&
                        !intRaw.startsWith("0") && intRaw.all { it.isDigit() }
                    ) {
                        // Turkish thousands shorthand: 45.000 -> 45.000,00
                        integerPart = intRaw + dec
                    } else {
                        integerPart = intRaw
                        decimalPart = dec
                    }
                }
            }
            else -> integerPart = text
        }

        if (integerPart.isEmpty()) integerPart = "0"
        if (!integerPart.all { it.isDigit() } || !decimalPart.all { it.isDigit() }) return null
        if (decimalPart.length > MAX_DECIMAL_DIGITS) return null

        val normalizedInteger = integerPart.trimStart('0').ifEmpty { "0" }
        if (normalizedInteger.length > MAX_INTEGER_DIGITS) return null
        val lira = normalizedInteger.toLongOrNull() ?: return null
        val kurus = decimalPart.padEnd(2, '0').toLongOrNull() ?: return null
        return lira * 100L + kurus
    }

    private fun isGroupedInteger(value: String, separator: Char): Boolean {
        if (value.isEmpty() || value.any { !it.isDigit() && it != separator }) return false
        val groups = value.split(separator)
        if (groups.isEmpty() || groups.first().length !in 1..3) return false
        if (groups.first().length > 1 && groups.first().startsWith("0")) return false
        return groups.drop(1).all { it.length == 3 && it.all(Char::isDigit) }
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
        val absKurus = if (kurus == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(kurus)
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
