package com.lyldz.yekun.domain

/** Döviz çeviricide listelenen para birimi. [code] open.er-api.com ile aynıdır. */
data class Currency(
    val code: String,
    val name: String,
    val symbol: String
)

object SupportedCurrencies {

    val all: List<Currency> = listOf(
        Currency("TRY", "Türk Lirası", "₺"),
        Currency("USD", "ABD Doları", "$"),
        Currency("EUR", "Euro", "€"),
        Currency("GBP", "İngiliz Sterlini", "£"),
        Currency("CHF", "İsviçre Frangı", "CHF"),
        Currency("JPY", "Japon Yeni", "¥"),
        Currency("CNY", "Çin Yuanı", "CN¥"),
        Currency("RUB", "Rus Rublesi", "₽"),
        Currency("AED", "BAE Dirhemi", "د.إ"),
        Currency("SAR", "Suudi Arabistan Riyali", "﷼"),
        Currency("QAR", "Katar Riyali", "QR"),
        Currency("KWD", "Kuveyt Dinarı", "KD"),
        Currency("BHD", "Bahreyn Dinarı", "BD"),
        Currency("CAD", "Kanada Doları", "C$"),
        Currency("AUD", "Avustralya Doları", "A$"),
        Currency("NZD", "Yeni Zelanda Doları", "NZ$"),
        Currency("SEK", "İsveç Kronu", "kr"),
        Currency("NOK", "Norveç Kronu", "kr"),
        Currency("DKK", "Danimarka Kronu", "kr"),
        Currency("PLN", "Polonya Zlotisi", "zł"),
        Currency("CZK", "Çek Korunası", "Kč"),
        Currency("HUF", "Macar Forinti", "Ft"),
        Currency("RON", "Rumen Leyi", "lei"),
        Currency("BGN", "Bulgar Levası", "лв"),
        Currency("UAH", "Ukrayna Grivnası", "₴"),
        Currency("AZN", "Azerbaycan Manatı", "₼"),
        Currency("IRR", "İran Riyali", "﷼"),
        Currency("ILS", "İsrail Şekeli", "₪"),
        Currency("INR", "Hindistan Rupisi", "₹"),
        Currency("PKR", "Pakistan Rupisi", "₨"),
        Currency("IDR", "Endonezya Rupiahı", "Rp"),
        Currency("MYR", "Malezya Ringgiti", "RM"),
        Currency("SGD", "Singapur Doları", "S$"),
        Currency("HKD", "Hong Kong Doları", "HK$"),
        Currency("KRW", "Güney Kore Wonu", "₩"),
        Currency("THB", "Tayland Bahtı", "฿"),
        Currency("ZAR", "Güney Afrika Randı", "R"),
        Currency("BRL", "Brezilya Reali", "R$"),
        Currency("MXN", "Meksika Pesosu", "MX$"),
        Currency("ARS", "Arjantin Pesosu", "AR$")
    )

    private val byCode: Map<String, Currency> = all.associateBy { it.code }

    fun byCode(code: String): Currency = byCode[code] ?: Currency(code, code, code)
}
