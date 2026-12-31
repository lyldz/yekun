package com.lyldz.yekun.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupValidatorTest {

    private fun validTag(
        name: String = "Market",
        colorHex: Long = 0xFF34D399L,
        isDefault: Boolean = true,
        sortOrder: Int = 0
    ) = BackupTagDto(
        name = name,
        colorHex = colorHex,
        isDefault = isDefault,
        sortOrder = sortOrder
    )

    private fun validTransaction(
        uuid: String = "uuid-1",
        type: String = "EXPENSE",
        amountKurus: Long = 123450L,
        tagName: String = "Market",
        note: String = "Not",
        timestampMillis: Long = 1_700_000_000_000L,
        monthKey: String = "2026-12"
    ) = BackupTransactionDto(
        uuid = uuid,
        type = type,
        amountKurus = amountKurus,
        tagName = tagName,
        note = note,
        timestampMillis = timestampMillis,
        monthKey = monthKey
    )

    private fun validPayload(
        schemaVersion: Int = CURRENT_BACKUP_SCHEMA_VERSION,
        appVersion: String = "1.0.0",
        exportedAtEpochMillis: Long = 1_700_000_000_000L,
        currencyCode: String = "TRY",
        tags: List<BackupTagDto> = listOf(validTag()),
        transactions: List<BackupTransactionDto> = listOf(validTransaction())
    ) = YekunBackupPayload(
        schemaVersion = schemaVersion,
        appVersion = appVersion,
        exportedAtEpochMillis = exportedAtEpochMillis,
        currencyCode = currencyCode,
        tags = tags,
        transactions = transactions
    )

    private fun assertFailureContains(result: Result<YekunBackupPayload>, vararg expected: String) {
        assertTrue("Expected failure but got success: $result", result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue("Expected exception but was null", error != null)
        val message = error?.message.orEmpty()
        expected.forEach { token ->
            assertTrue(
                "Expected message to contain '$token' but was: '$message'",
                message.contains(token)
            )
        }
    }

    @Test
    fun encodeDecode_roundTripsTurkishCharactersAndExactLongKurus() {
        val turkishText = "ğüşiöçİĞÜŞİÖÇ"
        val payload = validPayload(
            tags = listOf(validTag(name = "Kırtasiye $turkishText", colorHex = 0xFFA78BFAL)),
            transactions = listOf(
                validTransaction(
                    uuid = "uuid-turkish",
                    amountKurus = 999_999_999_99L,
                    tagName = "Kırtasiye $turkishText",
                    note = "Öğle yemeği: $turkishText — şeker, çay"
                )
            )
        )

        val json = BackupValidator.encode(payload)
        assertTrue(json.contains(turkishText))

        val decoded = BackupValidator.decodeAndValidate(json).getOrThrow()

        assertEquals(payload, decoded)
        assertEquals("Kırtasiye $turkishText", decoded.tags.single().name)
        assertEquals("Öğle yemeği: $turkishText — şeker, çay", decoded.transactions.single().note)
        assertEquals(999_999_999_99L, decoded.transactions.single().amountKurus)
    }

    @Test
    fun decodeAndValidate_acceptsUtf8BomPrefixedJson() {
        val payload = validPayload(
            tags = listOf(validTag(name = "Sağlık")),
            transactions = listOf(validTransaction(uuid = "uuid-bom", tagName = "Sağlık"))
        )
        val jsonWithBom = "\uFEFF" + BackupValidator.encode(payload)

        val decoded = BackupValidator.decodeAndValidate(jsonWithBom).getOrThrow()

        assertEquals(payload, decoded)
    }

    @Test
    fun decodeAndValidate_rejectsBlankAndMalformedJson() {
        val blank = BackupValidator.decodeAndValidate("   \n\t  ")
        assertFailureContains(blank, "boş")

        val malformed = BackupValidator.decodeAndValidate("{ bu geçerli json değil")
        assertFailureContains(malformed, "okunamadı")
    }

    @Test
    fun decodeAndValidate_rejectsSchemaVersionZeroAndFutureVersions() {
        val zero = BackupValidator.decodeAndValidate(
            BackupValidator.encode(validPayload(schemaVersion = 0))
        )
        assertFailureContains(zero, "şema")

        val future = BackupValidator.decodeAndValidate(
            BackupValidator.encode(validPayload(schemaVersion = 99))
        )
        assertFailureContains(future, "daha yeni", "şema", "99")
    }

    @Test
    fun decodeAndValidate_rejectsInvalidExportedAt() {
        listOf(0L, -1L).forEach { exportedAt ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(validPayload(exportedAtEpochMillis = exportedAt))
            )
            assertFailureContains(result, "tarih")
        }
    }

    @Test
    fun decodeAndValidate_rejectsNonPositiveAmounts() {
        listOf(0L, -1L, Long.MIN_VALUE).forEach { amount ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(
                    validPayload(transactions = listOf(validTransaction(amountKurus = amount)))
                )
            )
            assertFailureContains(result, "tutar")
        }
    }

    @Test
    fun decodeAndValidate_rejectsInvalidTransactionTimestamp() {
        listOf(0L, -5L).forEach { timestamp ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(
                    validPayload(transactions = listOf(validTransaction(timestampMillis = timestamp)))
                )
            )
            assertFailureContains(result, "tarih")
        }
    }

    @Test
    fun decodeAndValidate_rejectsBlankUuid() {
        listOf("", "   ").forEach { uuid ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(
                    validPayload(transactions = listOf(validTransaction(uuid = uuid)))
                )
            )
            assertFailureContains(result, "uuid")
        }
    }

    @Test
    fun decodeAndValidate_rejectsUnsupportedTransactionType() {
        val result = BackupValidator.decodeAndValidate(
            BackupValidator.encode(
                validPayload(transactions = listOf(validTransaction(type = "TRANSFER")))
            )
        )
        assertFailureContains(result, "desteklenmiyor")
    }

    @Test
    fun decodeAndValidate_rejectsInvalidMonthKey() {
        listOf("2026-1", "2026/12", "202612", "bozuk").forEach { monthKey ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(
                    validPayload(transactions = listOf(validTransaction(monthKey = monthKey)))
                )
            )
            assertFailureContains(result, "YYYY-AA")
        }
    }

    @Test
    fun decodeAndValidate_rejectsDuplicateUuids() {
        val result = BackupValidator.decodeAndValidate(
            BackupValidator.encode(
                validPayload(
                    transactions = listOf(
                        validTransaction(uuid = "ayni-uuid"),
                        validTransaction(uuid = "ayni-uuid", monthKey = "2026-11")
                    )
                )
            )
        )
        assertFailureContains(result, "uuid", "tekrar")
    }

    @Test
    fun decodeAndValidate_rejectsUuidWithSurroundingWhitespace() {
        listOf(" uuid-1", "uuid-1 ", " uuid-1 ").forEach { uuid ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(
                    validPayload(transactions = listOf(validTransaction(uuid = uuid)))
                )
            )
            assertFailureContains(result, "uuid", "boşluk")
        }
    }

    @Test
    fun decodeAndValidate_rejectsOutOfRangeMonth() {
        listOf("2026-00", "2026-13", "2026-99").forEach { monthKey ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(
                    validPayload(transactions = listOf(validTransaction(monthKey = monthKey)))
                )
            )
            assertFailureContains(result, "YYYY-AA")
        }
    }

    @Test
    fun decodeAndValidate_rejectsUnsupportedCurrencyAndTheme() {
        val badCurrency = BackupValidator.decodeAndValidate(
            BackupValidator.encode(validPayload(currencyCode = "XYZ"))
        )
        assertFailureContains(badCurrency, "para birimi")

        val badTheme = BackupValidator.decodeAndValidate(
            BackupValidator.encode(validPayload().copy(themeMode = "NEON"))
        )
        assertFailureContains(badTheme, "tema")
    }

    @Test
    fun decodeAndValidate_rejectsBlankTagName() {
        listOf("", "   ").forEach { name ->
            val result = BackupValidator.decodeAndValidate(
                BackupValidator.encode(validPayload(tags = listOf(validTag(name = name))))
            )
            assertFailureContains(result, "etiket")
        }
    }

    @Test
    fun decodeAndValidate_enforcesTagNameMaxLength24() {
        val exact24 = "a".repeat(24)
        val ok = BackupValidator.decodeAndValidate(
            BackupValidator.encode(validPayload(tags = listOf(validTag(name = exact24))))
        )
        assertTrue(ok.isSuccess)

        val tooLong = "a".repeat(25)
        val failed = BackupValidator.decodeAndValidate(
            BackupValidator.encode(validPayload(tags = listOf(validTag(name = tooLong))))
        )
        assertFailureContains(failed, "24")
    }

    @Test
    fun decodeAndValidate_rejectsTurkishCaseInsensitiveDuplicateTags() {
        val dottedI = BackupValidator.decodeAndValidate(
            BackupValidator.encode(
                validPayload(
                    tags = listOf(
                        validTag(name = "İçecek", sortOrder = 0),
                        validTag(name = "içecek", sortOrder = 1)
                    )
                )
            )
        )
        assertFailureContains(dottedI, "tekrar")

        val dotlessI = BackupValidator.decodeAndValidate(
            BackupValidator.encode(
                validPayload(
                    tags = listOf(
                        validTag(name = "Işık", sortOrder = 0),
                        validTag(name = "ışık", sortOrder = 1)
                    )
                )
            )
        )
        assertFailureContains(dotlessI, "tekrar")
    }

    @Test
    fun buildPreview_reportsCounts() {
        val payload = validPayload(
            appVersion = "2.3.4",
            currencyCode = "USD",
            tags = listOf(
                validTag(name = "Market"),
                validTag(name = "Fatura", colorHex = 0xFF38BDF8L, sortOrder = 1)
            ),
            transactions = listOf(
                validTransaction(uuid = "1", monthKey = "2026-12"),
                validTransaction(uuid = "2", monthKey = "2026-12"),
                validTransaction(uuid = "3", monthKey = "2026-11")
            )
        )

        val preview = BackupValidator.buildPreview(payload)

        assertEquals(CURRENT_BACKUP_SCHEMA_VERSION, preview.schemaVersion)
        assertEquals("2.3.4", preview.appVersion)
        assertEquals(1_700_000_000_000L, preview.exportedAtEpochMillis)
        assertEquals("USD", preview.currencyCode)
        assertEquals(3, preview.transactionCount)
        assertEquals(2, preview.tagCount)
        assertEquals(2, preview.monthCount)
    }

    @Test
    fun defaultBackupFileName_formatsIsoDate() {
        assertEquals(
            "yekun-yedek-2026-12-24.json",
            BackupValidator.defaultBackupFileName(LocalDate.of(2026, 12, 24))
        )
    }
}
