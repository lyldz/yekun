package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TurkishCurrencyFormatterTest {

    @Test
    fun appendDigit_ignoresLeadingZeros_andAllowsZeroComma() {
        assertEquals("5", TurkishCurrencyFormatter.appendDigit("0", '5'))
        assertEquals("0", TurkishCurrencyFormatter.appendDigit("", '0'))
        assertEquals("5", TurkishCurrencyFormatter.appendDigit("", '5'))
        assertEquals("0,5", TurkishCurrencyFormatter.appendDigit("0,", '5'))
    }

    @Test
    fun appendDigit_limitsDecimalsToTwo() {
        assertEquals("12,34", TurkishCurrencyFormatter.appendDigit("12,34", '5'))
        assertEquals("12,34", TurkishCurrencyFormatter.appendDigit("12,3", '4'))
        assertEquals("12,5", TurkishCurrencyFormatter.appendDigit("12,", '5'))
        assertEquals("12,04", TurkishCurrencyFormatter.appendDigit("12,0", '4'))
    }

    @Test
    fun appendDigit_limitsIntegerPartToTenDigits() {
        assertEquals("1234567890", TurkishCurrencyFormatter.appendDigit("1234567890", '1'))
        assertEquals("1234567891", TurkishCurrencyFormatter.appendDigit("123456789", '1'))
    }

    @Test
    fun appendDigit_ignoresNonDigitCharacters() {
        assertEquals("12", TurkishCurrencyFormatter.appendDigit("12", 'a'))
        assertEquals("", TurkishCurrencyFormatter.appendDigit("", ' '))
    }

    @Test
    fun appendComma_handlesEmptyAndDuplicates() {
        assertEquals("0,", TurkishCurrencyFormatter.appendComma(""))
        assertEquals("12,", TurkishCurrencyFormatter.appendComma("12"))
        assertEquals("12,", TurkishCurrencyFormatter.appendComma("12,"))
        assertEquals("12,34", TurkishCurrencyFormatter.appendComma("12,34"))
    }

    @Test
    fun backspace_dropsLastCharacterAndIsSafeOnEmpty() {
        assertEquals("12", TurkishCurrencyFormatter.backspace("123"))
        assertEquals("12,3", TurkishCurrencyFormatter.backspace("12,34"))
        assertEquals("", TurkishCurrencyFormatter.backspace("1"))
        assertEquals("", TurkishCurrencyFormatter.backspace(""))
    }

    @Test
    fun parseToKurus_avoidsDoubleRounding() {
        val first = TurkishCurrencyFormatter.parseToKurus("0,10")
        val second = TurkishCurrencyFormatter.parseToKurus("0,20")
        assertEquals(10L, first)
        assertEquals(20L, second)
        assertEquals(30L, first + second)
        assertEquals(123450L, TurkishCurrencyFormatter.parseToKurus("1234,5"))
        assertEquals(12500099L, TurkishCurrencyFormatter.parseToKurus("125000,99"))
        assertEquals(0L, TurkishCurrencyFormatter.parseToKurus(""))
        assertEquals(123400L, TurkishCurrencyFormatter.parseToKurus("1234"))
        assertEquals(123400L, TurkishCurrencyFormatter.parseToKurus("1234,"))
    }

    @Test
    fun kurusToRawInput_roundTripsExactValues() {
        assertEquals("", TurkishCurrencyFormatter.kurusToRawInput(0L))
        assertEquals("0,5", TurkishCurrencyFormatter.kurusToRawInput(50L))
        assertEquals("12,5", TurkishCurrencyFormatter.kurusToRawInput(1250L))
        assertEquals("1234,5", TurkishCurrencyFormatter.kurusToRawInput(123450L))

        listOf(0L, 50L, 1250L, 123450L).forEach { kurus ->
            val raw = TurkishCurrencyFormatter.kurusToRawInput(kurus)
            assertEquals(kurus, TurkishCurrencyFormatter.parseToKurus(raw))
        }
        assertEquals("12,34", TurkishCurrencyFormatter.kurusToRawInput(1234L))
        assertEquals(1234L, TurkishCurrencyFormatter.parseToKurus("12,34"))
    }

    @Test
    fun formatKurus_formatsPositiveNegativeSignsAndGrouping() {
        assertEquals("1.234,50 ₺", TurkishCurrencyFormatter.formatKurus(123450L, "₺"))
        assertEquals("\u22121.234,50 ₺", TurkishCurrencyFormatter.formatKurus(-123450L, "₺"))
        assertEquals("125.000,99 ₺", TurkishCurrencyFormatter.formatKurus(12500099L, "₺"))
        assertEquals("+1.234,50 ₺", TurkishCurrencyFormatter.formatKurus(123450L, "₺", showSign = true))
        assertEquals("\u22121.234,50 ₺", TurkishCurrencyFormatter.formatKurus(-123450L, "₺", showSign = true))
        assertEquals("0,00 ₺", TurkishCurrencyFormatter.formatKurus(0L, "₺", showSign = true))
    }

    @Test
    fun formatKurus_hidesZeroDecimalsOnlyWhenRequested() {
        assertEquals("1.234 ₺", TurkishCurrencyFormatter.formatKurus(123400L, "₺", hideZeroDecimals = true))
        assertEquals("1.234,50 ₺", TurkishCurrencyFormatter.formatKurus(123450L, "₺", hideZeroDecimals = true))
        assertEquals("0 ₺", TurkishCurrencyFormatter.formatKurus(0L, "₺", hideZeroDecimals = true))
        assertEquals("1.234,00 ₺", TurkishCurrencyFormatter.formatKurus(123400L, "₺"))
    }

    @Test
    fun formatLiveInput_preservesTrailingCommaAndGroupsThousands() {
        assertEquals("0 ₺", TurkishCurrencyFormatter.formatLiveInput("", "₺"))
        assertEquals("1.234 ₺", TurkishCurrencyFormatter.formatLiveInput("1234", "₺"))
        assertEquals("1.234, ₺", TurkishCurrencyFormatter.formatLiveInput("1234,", "₺"))
        assertEquals("1.234,5 ₺", TurkishCurrencyFormatter.formatLiveInput("1234,5", "₺"))
        assertEquals("12.500.099 ₺", TurkishCurrencyFormatter.formatLiveInput("12500099", "₺"))
    }

    @Test
    fun formatKurusPlain_usesCsvFriendlyFormat() {
        assertEquals("-1234,50", TurkishCurrencyFormatter.formatKurusPlain(-123450L))
        assertEquals("1234,50", TurkishCurrencyFormatter.formatKurusPlain(123450L))
        assertEquals("0,00", TurkishCurrencyFormatter.formatKurusPlain(0L))
        assertEquals("0,05", TurkishCurrencyFormatter.formatKurusPlain(5L))
    }

    @Test
    fun parseDialogAmount_acceptsTurkishAndEnglishFormattingWithoutSilentTruncation() {
        assertEquals(4_500_000L, TurkishCurrencyFormatter.parseDialogAmount("45.000"))
        assertEquals(123_456L, TurkishCurrencyFormatter.parseDialogAmount("1.234,56"))
        assertEquals(4_500_000L, TurkishCurrencyFormatter.parseDialogAmount("45.000,00"))
        assertEquals(123_456L, TurkishCurrencyFormatter.parseDialogAmount("1234,56"))
        assertEquals(123_456L, TurkishCurrencyFormatter.parseDialogAmount("1234.56"))
        assertEquals(123_456L, TurkishCurrencyFormatter.parseDialogAmount("1,234.56"))
        assertEquals(123_456_700L, TurkishCurrencyFormatter.parseDialogAmount("1.234.567"))
        assertEquals(50L, TurkishCurrencyFormatter.parseDialogAmount(",50"))
        assertEquals(0L, TurkishCurrencyFormatter.parseDialogAmount("0"))
        assertEquals(999_999_999_999L, TurkishCurrencyFormatter.parseDialogAmount("9999999999,99"))
    }

    @Test
    fun parseDialogAmount_rejectsAmbiguousOverflowAndTooManyDecimals() {
        assertNull(TurkishCurrencyFormatter.parseDialogAmount(""))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("45.0000"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("12,345"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("0.500"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("1,2,3"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("1.2.3"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("1.234,567"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("10000000000"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("99999999999999999"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("12a"))
        assertNull(TurkishCurrencyFormatter.parseDialogAmount("-50"))
    }

    @Test
    fun parseToKurus_neverThrowsForHugeOrMalformedInput() {
        assertEquals(0L, TurkishCurrencyFormatter.parseToKurus("99999999999999999"))
        assertEquals(0L, TurkishCurrencyFormatter.parseToKurus("999999999999999999"))
        assertEquals(0L, TurkishCurrencyFormatter.parseToKurus("10000000000"))
        assertEquals(0L, TurkishCurrencyFormatter.parseToKurus(""))
    }

    @Test
    fun filterAmountInput_keepsOnlyAmountCharacters() {
        assertEquals("1.234,56", TurkishCurrencyFormatter.filterAmountInput("1.234,56 ₺"))
        assertEquals("1234,56", TurkishCurrencyFormatter.filterAmountInput("12a34,5b6"))
        assertEquals("", TurkishCurrencyFormatter.filterAmountInput("abc"))
    }
}
