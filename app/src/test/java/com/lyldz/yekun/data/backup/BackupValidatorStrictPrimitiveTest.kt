package com.lyldz.yekun.data.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorStrictPrimitiveTest {

    private val validJson = """
        {
          "schemaVersion": 1,
          "appVersion": "1",
          "exportedAtEpochMillis": 1000,
          "currencyCode": "TRY",
          "themeMode": "OLED_DARK",
          "glowEnabled": true,
          "tags": [
            {"name": "T", "colorHex": 1, "isDefault": false, "sortOrder": 0}
          ],
          "transactions": [
            {
              "uuid": "u",
              "type": "EXPENSE",
              "amountKurus": 100,
              "tagName": "T",
              "note": "",
              "timestampMillis": 1000,
              "monthKey": "2026-12"
            }
          ]
        }
    """.trimIndent()

    private fun replaceLiteral(needle: String, replacement: String): String {
        assertTrue("Needle missing: $needle", validJson.contains(needle))
        return validJson.replaceFirst(needle, replacement)
    }

    @Test
    fun decodeAndValidate_acceptsStrictPrimitiveTypes() {
        assertTrue(BackupValidator.decodeAndValidate(validJson).isSuccess)
    }

    @Test
    fun decodeAndValidate_rejectsQuotedNumbersAndBooleans() {
        val variants = listOf(
            replaceLiteral("\"schemaVersion\": 1", "\"schemaVersion\": \"1\""),
            replaceLiteral("\"exportedAtEpochMillis\": 1000", "\"exportedAtEpochMillis\": \"1000\""),
            replaceLiteral("\"amountKurus\": 100", "\"amountKurus\": \"100\""),
            replaceLiteral("\"timestampMillis\": 1000", "\"timestampMillis\": \"1000\""),
            replaceLiteral("\"colorHex\": 1", "\"colorHex\": \"1\""),
            replaceLiteral("\"sortOrder\": 0", "\"sortOrder\": \"0\""),
            replaceLiteral("\"glowEnabled\": true", "\"glowEnabled\": \"true\""),
            replaceLiteral("\"isDefault\": false", "\"isDefault\": \"false\"")
        )
        variants.forEach { json ->
            val result = BackupValidator.decodeAndValidate(json)
            assertFalse("Wrongly accepted: $json", result.isSuccess)
        }
    }

    @Test
    fun decodeAndValidate_rejectsExponentAndLeadingZeroNumbers() {
        val variants = listOf(
            replaceLiteral("\"schemaVersion\": 1", "\"schemaVersion\": 1e0"),
            replaceLiteral("\"schemaVersion\": 1", "\"schemaVersion\": 01"),
            replaceLiteral("\"exportedAtEpochMillis\": 1000", "\"exportedAtEpochMillis\": 1e3"),
            replaceLiteral("\"amountKurus\": 100", "\"amountKurus\": 1e2")
        )
        variants.forEach { json ->
            val result = BackupValidator.decodeAndValidate(json)
            assertFalse("Wrongly accepted: $json", result.isSuccess)
        }
    }

    @Test
    fun decodeAndValidate_rejectsNonStandardLiteralsInUnknownFields() {
        val withNan = validJson.replace(
            "\"appVersion\": \"1\",",
            "\"appVersion\": \"1\", \"unknownMetric\": NaN,"
        )
        assertFalse(BackupValidator.decodeAndValidate(withNan).isSuccess)

        val withInfinity = validJson.replace(
            "\"appVersion\": \"1\",",
            "\"appVersion\": \"1\", \"unknownNested\": {\"ratio\": Infinity},"
        )
        assertFalse(BackupValidator.decodeAndValidate(withInfinity).isSuccess)
    }

    @Test
    fun decodeAndValidate_stillAllowsUnknownFieldsWithValidJsonTypes() {
        val withExtra = validJson.replace(
            "\"appVersion\": \"1\",",
            "\"appVersion\": \"1\", \"extra\": {\"ratio\": 1.5, \"flag\": true},"
        )
        assertTrue(BackupValidator.decodeAndValidate(withExtra).isSuccess)
    }
}
