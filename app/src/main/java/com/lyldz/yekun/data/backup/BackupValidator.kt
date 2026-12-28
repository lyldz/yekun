package com.lyldz.yekun.data.backup

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object BackupValidator {

    private const val UTF8_BOM = "\uFEFF"
    private val MONTH_KEY_REGEX = Regex("^(\\d{4})-(\\d{2})$")
    private val ALLOWED_TRANSACTION_TYPES = setOf("INCOME", "EXPENSE")
    private val ALLOWED_TAG_KINDS = setOf("INCOME", "EXPENSE")
    private const val MIN_YEAR = 2000
    private const val MAX_YEAR = 2100

    fun encode(payload: YekunBackupPayload): String =
        YekunBackupJson.encodeToString(payload)

    fun decodeAndValidate(
        rawJson: String,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Result<YekunBackupPayload> {
        val byteSize = rawJson.toByteArray(Charsets.UTF_8).size
        if (byteSize > MAX_BACKUP_BYTES) {
            return fail("Yedek dosyası çok büyük (en fazla 10 MB olabilir).")
        }

        val cleaned = rawJson.trim().removePrefix(UTF8_BOM).trim()
        if (cleaned.isEmpty()) {
            return fail("Yedek dosyası boş.")
        }

        val payload = try {
            YekunBackupJson.decodeFromString<YekunBackupPayload>(cleaned)
        } catch (e: SerializationException) {
            return fail("Yedek dosyası okunamadı veya bozuk JSON biçiminde.")
        } catch (e: IllegalArgumentException) {
            return fail("Yedek dosyası okunamadı veya bozuk JSON biçiminde.")
        }

        return validate(payload, nowMillis, zoneId)
    }

    fun buildPreview(payload: YekunBackupPayload): BackupPreview = BackupPreview(
        schemaVersion = payload.schemaVersion,
        appVersion = payload.appVersion,
        exportedAtEpochMillis = payload.exportedAtEpochMillis,
        currencyCode = payload.currencyCode,
        transactionCount = payload.transactions.size,
        tagCount = payload.tags.size,
        monthCount = payload.transactions.map { it.monthKey }.distinct().size
    )

    fun defaultBackupFileName(date: LocalDate = LocalDate.now()): String =
        "yekun-yedek-${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"

    private fun validate(
        payload: YekunBackupPayload,
        nowMillis: Long,
        zoneId: ZoneId
    ): Result<YekunBackupPayload> {
        if (payload.schemaVersion <= 0) {
            return fail("Geçersiz yedek şema sürümü.")
        }
        if (payload.schemaVersion > CURRENT_BACKUP_SCHEMA_VERSION) {
            return fail(
                "Bu yedek daha yeni bir Yekün sürümüyle oluşturulmuş " +
                    "(şema v${payload.schemaVersion}). Lütfen uygulamayı güncelleyin."
            )
        }
        if (payload.exportedAtEpochMillis <= 0L) {
            return fail("Yedek tarih bilgisi eksik veya geçersiz.")
        }
        if (payload.exportedAtEpochMillis > nowMillis + MAX_BACKUP_FUTURE_SKEW_MILLIS) {
            return fail("Yedek tarih bilgisi gelecekte olamaz.")
        }
        if (payload.appVersion.length > MAX_BACKUP_APP_VERSION_LENGTH) {
            return fail("Yedekteki uygulama sürümü bilgisi geçersiz.")
        }
        if (payload.tags.size > MAX_BACKUP_TAGS) {
            return fail(
                "Yedekte çok fazla etiket var (en fazla $MAX_BACKUP_TAGS)."
            )
        }
        if (payload.transactions.size > MAX_BACKUP_TRANSACTIONS) {
            return fail(
                "Yedekte çok fazla işlem var (en fazla $MAX_BACKUP_TRANSACTIONS)."
            )
        }

        val seenUuids = HashSet<String>(payload.transactions.size)
        payload.transactions.forEachIndexed { index, transaction ->
            val rowNumber = index + 1
            if (transaction.amountKurus <= 0L) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: tutar sıfırdan büyük olmalıdır.")
            }
            if (transaction.amountKurus > MAX_BACKUP_AMOUNT_KURUS) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: tutar en fazla 10 tam hane olabilir."
                )
            }
            if (transaction.timestampMillis <= 0L) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: tarih bilgisi eksik veya geçersiz.")
            }
            if (transaction.timestampMillis > nowMillis + MAX_BACKUP_FUTURE_SKEW_MILLIS) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: tarih bilgisi gelecekte olamaz.")
            }
            if (transaction.uuid.isBlank()) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: işlem kimliği (uuid) boş olamaz.")
            }
            if (transaction.uuid.length > MAX_BACKUP_UUID_LENGTH) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: işlem kimliği (uuid) çok uzun.")
            }
            if (!seenUuids.add(transaction.uuid)) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: işlem kimliği (uuid) " +
                        "birden fazla kez kullanılmış."
                )
            }
            val normalizedType = transaction.type.uppercase(Locale.ROOT)
            if (normalizedType !in ALLOWED_TRANSACTION_TYPES) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: işlem türü " +
                        "'${transaction.type}' desteklenmiyor."
                )
            }
            val monthMatch = MONTH_KEY_REGEX.matchEntire(transaction.monthKey)
                ?: return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: ay bilgisi YYYY-AA biçiminde olmalıdır."
                )
            val year = monthMatch.groupValues[1].toIntOrNull()
            val month = monthMatch.groupValues[2].toIntOrNull()
            if (year == null || month == null || month !in 1..12 || year !in MIN_YEAR..MAX_YEAR) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: ay bilgisi geçersiz " +
                        "(YYYY-AA, ay 01-12 olmalıdır)."
                )
            }
            if (!isMonthConsistentWithTimestamp(year, month, transaction.timestampMillis, zoneId)) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: ay bilgisi tarihle uyuşmuyor."
                )
            }
            if (transaction.note.length > MAX_BACKUP_NOTE_LENGTH) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: not en fazla " +
                        "$MAX_BACKUP_NOTE_LENGTH karakter olabilir."
                )
            }
            if (transaction.tagName.length > MAX_BACKUP_TAG_NAME_LENGTH) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: etiket adı en fazla " +
                        "$MAX_BACKUP_TAG_NAME_LENGTH karakter olabilir."
                )
            }
        }

        payload.tags.forEachIndexed { index, tag ->
            if (tag.name.trim().isEmpty()) {
                return fail("Yedekteki ${index + 1}. etiket geçersiz: etiket adı boş olamaz.")
            }
            if (tag.kind.uppercase(Locale.ROOT) !in ALLOWED_TAG_KINDS) {
                return fail(
                    "Yedekteki ${index + 1}. etiket geçersiz: etiket türü " +
                        "'${tag.kind}' desteklenmiyor."
                )
            }
            if (tag.name.trim().length > MAX_BACKUP_TAG_NAME_LENGTH) {
                return fail(
                    "Yedekteki ${index + 1}. etiket geçersiz: etiket adı en fazla " +
                        "$MAX_BACKUP_TAG_NAME_LENGTH karakter olabilir."
                )
            }
        }

        return Result.success(payload)
    }

    /**
     * A backup created in another timezone can legitimately carry the adjacent
     * month key only when the timestamp falls on the first/last day of the month.
     * Anything else is a real month/timestamp mismatch and is rejected.
     */
    private fun isMonthConsistentWithTimestamp(
        year: Int,
        month: Int,
        timestampMillis: Long,
        zoneId: ZoneId
    ): Boolean {
        val zoned = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
        val expected = YearMonth.from(zoned)
        val declared = YearMonth.of(year, month)
        if (declared == expected) return true
        val day = zoned.dayOfMonth
        return (day == 1 && declared == expected.minusMonths(1)) ||
            (day == expected.lengthOfMonth() && declared == expected.plusMonths(1))
    }

    private fun fail(message: String): Result<YekunBackupPayload> =
        Result.failure(IllegalArgumentException(message))
}
