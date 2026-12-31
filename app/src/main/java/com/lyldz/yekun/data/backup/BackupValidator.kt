package com.lyldz.yekun.data.backup

import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.MAX_TAG_NAME_LENGTH
import com.lyldz.yekun.domain.normalizeTurkishTagName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object BackupValidator {

    private const val UTF8_BOM = "\uFEFF"
    private val MONTH_KEY_REGEX = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    private val ALLOWED_TRANSACTION_TYPES = setOf("INCOME", "EXPENSE")
    private val ALLOWED_CURRENCY_CODES = CurrencyOption.entries.map { it.name }.toSet()
    private val ALLOWED_THEME_MODES = AppThemeMode.entries.map { it.name }.toSet()

    fun encode(payload: YekunBackupPayload): String =
        YekunBackupJson.encodeToString(payload)

    fun decodeAndValidate(rawJson: String): Result<YekunBackupPayload> {
        val cleaned = rawJson.trim().removePrefix(UTF8_BOM).trim()
        if (cleaned.isEmpty()) {
            return fail("Yedek dosyası boş.")
        }

        val root = try {
            YekunBackupJson.parseToJsonElement(cleaned)
        } catch (e: SerializationException) {
            return fail("Yedek dosyası okunamadı veya bozuk JSON biçiminde.")
        } catch (e: IllegalArgumentException) {
            return fail("Yedek dosyası okunamadı veya bozuk JSON biçiminde.")
        }
        BackupJsonStrictGuard.validate(root)?.let { error ->
            return fail(error)
        }

        val payload = try {
            YekunBackupJson.decodeFromString<YekunBackupPayload>(cleaned)
        } catch (e: SerializationException) {
            return fail("Yedek dosyası okunamadı veya bozuk JSON biçiminde.")
        } catch (e: IllegalArgumentException) {
            return fail("Yedek dosyası okunamadı veya bozuk JSON biçiminde.")
        }

        return validate(payload)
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

    private fun validate(payload: YekunBackupPayload): Result<YekunBackupPayload> {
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
        if (payload.currencyCode.uppercase(Locale.ROOT) !in ALLOWED_CURRENCY_CODES) {
            return fail(
                "Yedekteki para birimi '${payload.currencyCode}' desteklenmiyor."
            )
        }
        if (payload.themeMode.uppercase(Locale.ROOT) !in ALLOWED_THEME_MODES) {
            return fail(
                "Yedekteki tema '${payload.themeMode}' desteklenmiyor."
            )
        }

        val seenUuids = mutableSetOf<String>()
        payload.transactions.forEachIndexed { index, transaction ->
            val rowNumber = index + 1
            if (transaction.amountKurus <= 0L) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: tutar sıfırdan büyük olmalıdır.")
            }
            if (transaction.timestampMillis <= 0L) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: tarih bilgisi eksik veya geçersiz.")
            }
            val uuid = transaction.uuid.trim()
            if (uuid.isEmpty()) {
                return fail("Yedekteki $rowNumber. işlem geçersiz: işlem kimliği (uuid) boş olamaz.")
            }
            if (uuid != transaction.uuid) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: işlem kimliği (uuid) " +
                        "başında veya sonunda boşluk olamaz."
                )
            }
            if (!seenUuids.add(uuid)) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: işlem kimliği (uuid) " +
                        "başka bir kayıtla tekrar ediyor."
                )
            }
            val normalizedType = transaction.type.uppercase(Locale.ROOT)
            if (normalizedType !in ALLOWED_TRANSACTION_TYPES) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: işlem türü " +
                        "'${transaction.type}' desteklenmiyor."
                )
            }
            if (!MONTH_KEY_REGEX.matches(transaction.monthKey)) {
                return fail(
                    "Yedekteki $rowNumber. işlem geçersiz: ay bilgisi YYYY-AA biçiminde " +
                        "ve 01-12 arasında olmalıdır."
                )
            }
        }

        val seenTagNames = mutableSetOf<String>()
        payload.tags.forEachIndexed { index, tag ->
            val rowNumber = index + 1
            val trimmedName = tag.name.trim()
            if (trimmedName.isEmpty()) {
                return fail("Yedekteki $rowNumber. etiket geçersiz: etiket adı boş olamaz.")
            }
            if (trimmedName.length > MAX_TAG_NAME_LENGTH) {
                return fail(
                    "Yedekteki $rowNumber. etiket geçersiz: etiket adı en fazla " +
                        "$MAX_TAG_NAME_LENGTH karakter olabilir."
                )
            }
            val normalizedKey = normalizeTurkishTagName(trimmedName)
            if (!seenTagNames.add(normalizedKey)) {
                return fail(
                    "Yedekteki $rowNumber. etiket geçersiz: \"$trimmedName\" etiketi " +
                        "başka bir etiketle tekrar ediyor."
                )
            }
        }

        return Result.success(payload)
    }

    private fun fail(message: String): Result<YekunBackupPayload> =
        Result.failure(IllegalArgumentException(message))
}
