package com.lyldz.yekun.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.ZoneId

class CurrencyConverterTest {

    /** 1 TRY karşılığı birim. */
    private val rates = mapOf(
        "TRY" to BigDecimal("1"),
        "USD" to BigDecimal("0.025"),
        "EUR" to BigDecimal("0.02")
    )

    private fun convert(amount: String, from: String, to: String): BigDecimal? =
        CurrencyConverter.convert(BigDecimal(amount), from, to, rates)

    private fun assertDecimal(expected: String, actual: BigDecimal?) {
        assertTrue("beklenen $expected, gelen $actual", actual?.compareTo(BigDecimal(expected)) == 0)
    }

    @Test
    fun convert_fromAndToBase() {
        assertDecimal("2.5", convert("100", "TRY", "USD"))
        assertDecimal("4000", convert("100", "USD", "TRY"))
    }

    @Test
    fun convert_crossRate() {
        assertDecimal("80", convert("100", "USD", "EUR"))
        assertDecimal("125", convert("100", "EUR", "USD"))
    }

    @Test
    fun convert_sameCurrencyKeepsAmountEvenWithoutRate() {
        assertDecimal("12.34", convert("12.34", "USD", "USD"))
        assertDecimal("12.34", convert("12.34", "XYZ", "XYZ"))
    }

    @Test
    fun convert_missingRateReturnsNull() {
        assertNull(convert("1", "TRY", "XYZ"))
        assertNull(convert("1", "XYZ", "TRY"))
    }

    @Test
    fun parseAmount_acceptsCommaAndDot() {
        assertDecimal("1234.5", CurrencyConverter.parseAmount("1234,5"))
        assertDecimal("1234.56", CurrencyConverter.parseAmount("1234.56"))
        assertDecimal("12", CurrencyConverter.parseAmount("12,"))
        assertDecimal("0.5", CurrencyConverter.parseAmount(",5"))
    }

    @Test
    fun parseAmount_rejectsInvalidText() {
        for (text in listOf("", ",", "abc", "-1", "1,234", "1.234,56", "1e5", "1234567890123456")) {
            assertNull(text, CurrencyConverter.parseAmount(text))
        }
    }

    @Test
    fun isValidAmountInput_allowsPartialTypingOnly() {
        for (text in listOf("", "1", "1,", "1.", "1,23", ",")) {
            assertTrue(text, CurrencyConverter.isValidAmountInput(text))
        }
        for (text in listOf("1,234", "1,2,3", "a", "-", "1 000")) {
            assertFalse(text, CurrencyConverter.isValidAmountInput(text))
        }
    }

    @Test
    fun formatAmount_usesTurkishGroupingAndTwoDecimals() {
        assertEquals("1.234.567,89", CurrencyConverter.formatAmount(BigDecimal("1234567.885")))
        assertEquals("100,00", CurrencyConverter.formatAmount(BigDecimal("100")))
        assertEquals("0,02", CurrencyConverter.formatAmount(BigDecimal("0.0237")))
    }

    @Test
    fun formatRate_usesFourDecimalsAndAdaptsForSmallValues() {
        assertEquals("42,1567", CurrencyConverter.formatRate(BigDecimal("42.15673")))
        assertEquals("1,0000", CurrencyConverter.formatRate(BigDecimal.ONE))
        assertEquals("0,0237", CurrencyConverter.formatRate(BigDecimal("0.0237")))
        assertEquals("0,02372", CurrencyConverter.formatRate(BigDecimal("0.02371549")))
        assertEquals("0,00002372", CurrencyConverter.formatRate(BigDecimal("0.00002371549")))
        assertEquals("137.000,0000", CurrencyConverter.formatRate(BigDecimal("137000")))
    }

    @Test
    fun toRawInput_roundsHalfUpToTwoDecimals() {
        assertEquals("1234,56", CurrencyConverter.toRawInput(BigDecimal("1234.555")))
        assertEquals("5,00", CurrencyConverter.toRawInput(BigDecimal("5")))
        assertEquals("0,00", CurrencyConverter.toRawInput(BigDecimal("0.004")))
    }

    @Test
    fun toRawInput_rejectsMoreThanTenIntegerDigits() {
        assertEquals("9999999999,99", CurrencyConverter.toRawInput(BigDecimal("9999999999.99")))
        assertNull(CurrencyConverter.toRawInput(BigDecimal("9999999999.995")))
        assertNull(CurrencyConverter.toRawInput(BigDecimal("10000000000")))
    }

    @Test
    fun initialAmount_usesPositiveCalculatorInputOtherwiseOne() {
        assertEquals("1234,5", CurrencyConverter.initialAmount("1234,5"))
        assertEquals("12", CurrencyConverter.initialAmount("12,"))
        assertEquals("1", CurrencyConverter.initialAmount(""))
        assertEquals("1", CurrencyConverter.initialAmount("0,00"))
    }

    @Test
    fun defaultTarget_isUsdUnlessSourceIsUsd() {
        assertEquals("USD", CurrencyConverter.defaultTarget("TRY"))
        assertEquals("EUR", CurrencyConverter.defaultTarget("USD"))
    }

    @Test
    fun formatUpdatedAt_usesDayMonthYearAndTime() {
        // 2026-12-25T13:00:00Z
        assertEquals(
            "25.12.2026 16:00",
            CurrencyConverter.formatUpdatedAt(1_798_203_600_000L, ZoneId.of("Europe/Istanbul"))
        )
    }

    @Test
    fun supportedCurrencies_containRequiredCodesOnce() {
        val required = ("TRY USD EUR GBP CHF JPY CNY RUB AED SAR QAR KWD BHD CAD AUD NZD SEK NOK DKK " +
            "PLN CZK HUF RON BGN UAH AZN IRR ILS INR PKR IDR MYR SGD HKD KRW THB ZAR BRL MXN ARS")
            .split(" ")
        val codes = SupportedCurrencies.all.map { it.code }

        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.containsAll(required))
        assertTrue(SupportedCurrencies.all.all { it.name.isNotBlank() && it.symbol.isNotBlank() })
    }
}
