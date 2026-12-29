package com.lyldz.yekun.data.backup

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Raw JSON tree validation before kotlinx.serialization maps the backup.
 *
 * kotlinx.serialization coerces quoted numbers/booleans and exponent notation
 * into their target primitive types, and ignores unknown fields entirely. This
 * guard rejects such backups instead of silently accepting a different type.
 */
internal object BackupJsonStrictGuard {

    private val JSON_INTEGER = Regex("^-?(0|[1-9][0-9]*)$")
    private val NON_STANDARD_LITERALS = setOf("NaN", "Infinity", "-Infinity", "+Infinity")

    fun validate(root: JsonElement): String? {
        val payload = root as? JsonObject
            ?: return "Yedek dosyası okunamadı veya bozuk JSON biçiminde."
        if (containsNonStandardLiteral(root)) {
            return "Yedek dosyası okunamadı veya bozuk JSON biçiminde."
        }
        integerField(payload, "schemaVersion", "schemaVersion", Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.let { return it }
        stringField(payload, "appVersion", "appVersion")?.let { return it }
        longField(payload, "exportedAtEpochMillis", "exportedAtEpochMillis")?.let { return it }
        stringField(payload, "currencyCode", "currencyCode")?.let { return it }
        stringField(payload, "themeMode", "themeMode")?.let { return it }
        booleanField(payload, "glowEnabled", "glowEnabled")?.let { return it }
        payload["tags"]?.let { element ->
            validateTags(element)?.let { return it }
        }
        payload["transactions"]?.let { element ->
            validateTransactions(element)?.let { return it }
        }
        return null
    }

    private fun validateTags(element: JsonElement): String? {
        val tags = element as? JsonArray
            ?: return invalidType("tags", "dizi")
        tags.forEachIndexed { index, entry ->
            val field = "tags[$index]"
            val tag = entry as? JsonObject
                ?: return invalidType(field, "nesne")
            stringField(tag, "name", "$field.name")?.let { return it }
            longField(tag, "colorHex", "$field.colorHex")?.let { return it }
            booleanField(tag, "isDefault", "$field.isDefault")?.let { return it }
            integerField(
                tag,
                "sortOrder",
                "$field.sortOrder",
                Int.MIN_VALUE.toLong(),
                Int.MAX_VALUE.toLong()
            )?.let { return it }
        }
        return null
    }

    private fun validateTransactions(element: JsonElement): String? {
        val transactions = element as? JsonArray
            ?: return invalidType("transactions", "dizi")
        transactions.forEachIndexed { index, entry ->
            val field = "transactions[$index]"
            val transaction = entry as? JsonObject
                ?: return invalidType(field, "nesne")
            stringField(transaction, "uuid", "$field.uuid")?.let { return it }
            stringField(transaction, "type", "$field.type")?.let { return it }
            longField(transaction, "amountKurus", "$field.amountKurus")?.let { return it }
            stringField(transaction, "tagName", "$field.tagName")?.let { return it }
            stringField(transaction, "note", "$field.note")?.let { return it }
            longField(transaction, "timestampMillis", "$field.timestampMillis")?.let { return it }
            stringField(transaction, "monthKey", "$field.monthKey")?.let { return it }
        }
        return null
    }

    private fun stringField(obj: JsonObject, key: String, field: String): String? {
        val element = obj[key] ?: return null
        val primitive = element as? JsonPrimitive
        if (primitive == null || !primitive.isString) return invalidType(field, "metin")
        return null
    }

    private fun booleanField(obj: JsonObject, key: String, field: String): String? {
        val element = obj[key] ?: return null
        val primitive = element as? JsonPrimitive
        if (primitive == null || primitive.isString) return invalidType(field, "true veya false")
        if (primitive.content != "true" && primitive.content != "false") {
            return invalidType(field, "true veya false")
        }
        return null
    }

    private fun longField(obj: JsonObject, key: String, field: String): String? =
        integerField(obj, key, field, Long.MIN_VALUE, Long.MAX_VALUE)

    private fun integerField(
        obj: JsonObject,
        key: String,
        field: String,
        min: Long,
        max: Long
    ): String? {
        val element = obj[key] ?: return null
        val primitive = element as? JsonPrimitive
        if (primitive == null || primitive.isString) return invalidType(field, "tam sayı")
        val content = primitive.content
        if (!JSON_INTEGER.matches(content)) return invalidType(field, "tam sayı")
        val value = content.toLongOrNull() ?: return invalidType(field, "tam sayı")
        if (value !in min..max) return invalidType(field, "tam sayı")
        return null
    }

    private fun containsNonStandardLiteral(element: JsonElement): Boolean = when (element) {
        is JsonObject -> element.values.any(::containsNonStandardLiteral)
        is JsonArray -> element.any(::containsNonStandardLiteral)
        is JsonPrimitive -> !element.isString && element.content in NON_STANDARD_LITERALS
    }

    private fun invalidType(field: String, expected: String): String =
        "Yedek dosyasındaki '$field' alanı türü geçersiz ($expected bekleniyordu)."
}
