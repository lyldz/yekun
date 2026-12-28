package com.lyldz.yekun.data.backup

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException

private const val DRIVE_FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
private const val DRIVE_UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"
private const val NETWORK_ERROR_MESSAGE =
    "İnternet bağlantısı kurulamadı. Lütfen bağlantınızı kontrol edin."

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val MULTIPART_RELATED_MEDIA_TYPE = "multipart/related".toMediaType()

sealed class DriveClientException(message: String) : Exception(message) {
    class Unauthorized(message: String) : DriveClientException(message)
    class NotFound(message: String) : DriveClientException(message)
    class Network(message: String) : DriveClientException(message)
    class ApiError(val code: Int, message: String) : DriveClientException(message)
}

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileDto> = emptyList()
)

@Serializable
private data class DriveFileDto(
    val id: String,
    val name: String = DRIVE_BACKUP_FILE_NAME,
    val modifiedTime: String? = null,
    val size: String? = null
)

@Serializable
private data class DriveUploadMetadata(
    val name: String,
    val parents: List<String>,
    val mimeType: String
)

@Serializable
private data class DriveErrorEnvelope(
    val error: DriveErrorDetail? = null
)

@Serializable
private data class DriveErrorDetail(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
    val errors: List<DriveErrorItem> = emptyList()
)

@Serializable
private data class DriveErrorItem(
    val reason: String? = null,
    val message: String? = null
)

class GoogleDriveBackupClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = YekunBackupJson
) {

    suspend fun findLatestBackup(accessToken: String): Result<DriveBackupMetadata?> {
        val url = DRIVE_FILES_ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("spaces", "appDataFolder")
            .addQueryParameter("q", "name='$DRIVE_BACKUP_FILE_NAME' and trashed=false")
            .addQueryParameter("fields", "files(id,name,modifiedTime,size)")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "5")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        return executeRequest(request).mapCatching { body ->
            val response = decodeDriveJson<DriveFileListResponse>(body)
            response.files.firstOrNull()?.toMetadata()
        }
    }

    suspend fun uploadBackup(
        accessToken: String,
        jsonContent: String,
        existingFileId: String? = null
    ): Result<DriveBackupMetadata> {
        val request = if (existingFileId != null) {
            val url = DRIVE_UPLOAD_ENDPOINT.toHttpUrl().newBuilder()
                .addPathSegment(existingFileId)
                .addQueryParameter("uploadType", "media")
                .addQueryParameter("fields", "id,name,modifiedTime,size")
                .build()
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .patch(jsonContent.toRequestBody(JSON_MEDIA_TYPE))
                .build()
        } else {
            val metadata = Json.encodeToString(
                DriveUploadMetadata(
                    name = DRIVE_BACKUP_FILE_NAME,
                    parents = listOf("appDataFolder"),
                    mimeType = "application/json"
                )
            )
            val multipartBody = MultipartBody.Builder()
                .setType(MULTIPART_RELATED_MEDIA_TYPE)
                .addPart(metadata.toRequestBody(JSON_MEDIA_TYPE))
                .addPart(jsonContent.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val url = DRIVE_UPLOAD_ENDPOINT.toHttpUrl().newBuilder()
                .addQueryParameter("uploadType", "multipart")
                .addQueryParameter("fields", "id,name,modifiedTime,size")
                .build()
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()
        }

        return executeRequest(request).mapCatching { body ->
            val file = decodeDriveJson<DriveFileDto>(body)
            if (file.id.isBlank()) {
                throw DriveClientException.ApiError(0, "Google Drive dosya bilgisi alınamadı.")
            }
            file.toMetadata()
        }
    }

    suspend fun downloadBackup(accessToken: String, fileId: String): Result<String> {
        val url = DRIVE_FILES_ENDPOINT.toHttpUrl().newBuilder()
            .addPathSegment(fileId)
            .addQueryParameter("alt", "media")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        return executeRequest(request)
    }

    private suspend fun executeRequest(request: Request): Result<String> = withContext(Dispatchers.IO) {
        try {
            httpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.let { readLimitedBody(it) }.orEmpty()
                if (response.isSuccessful) {
                    Result.success(bodyText)
                } else {
                    Result.failure(mapHttpError(response.code, bodyText))
                }
            }
        } catch (e: DriveClientException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(DriveClientException.Network(NETWORK_ERROR_MESSAGE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                DriveClientException.ApiError(
                    code = 0,
                    message = "Google Drive işlemi sırasında beklenmeyen bir hata oluştu: " +
                        (e.message ?: e.javaClass.simpleName)
                )
            )
        }
    }

    private fun readLimitedBody(body: okhttp3.ResponseBody): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        body.byteStream().use { input ->
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_BACKUP_BYTES) {
                    throw DriveClientException.ApiError(
                        code = 0,
                        message = "Google Drive yanıtı çok büyük (en fazla 10 MB)."
                    )
                }
                output.write(buffer, 0, read)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private inline fun <reified T> decodeDriveJson(body: String): T =
        try {
            json.decodeFromString<T>(body)
        } catch (e: SerializationException) {
            throw DriveClientException.ApiError(0, "Google Drive yanıtı okunamadı.")
        } catch (e: IllegalArgumentException) {
            throw DriveClientException.ApiError(0, "Google Drive yanıtı okunamadı.")
        }

    private fun mapHttpError(code: Int, bodyText: String): DriveClientException = when (code) {
        401 -> DriveClientException.Unauthorized(
            "Google erişim izni geçersiz veya süresi dolmuş. " +
                "Lütfen Google hesabınıza yeniden bağlanın."
        )
        403 -> mapForbiddenError(bodyText)
        404 -> DriveClientException.NotFound(
            "Google Drive üzerinde yedek dosyası bulunamadı."
        )
        429 -> DriveClientException.ApiError(
            code = 429,
            message = "Google Drive istek sınırı aşıldı. Lütfen biraz sonra tekrar deneyin."
        )
        in 500..599 -> DriveClientException.ApiError(
            code = code,
            message = "Google Drive sunucusu geçici bir hata döndü (HTTP $code). " +
                "Lütfen tekrar deneyin."
        )
        else -> DriveClientException.ApiError(
            code = code,
            message = "Google Drive işlemi başarısız oldu (HTTP $code)."
        )
    }

    private fun mapForbiddenError(bodyText: String): DriveClientException {
        val error = runCatching {
            json.decodeFromString<DriveErrorEnvelope>(bodyText)
        }.getOrNull()?.error

        val reason = error?.errors?.firstOrNull()?.reason
        val detailMessage = error?.message
        val itemMessage = error?.errors?.firstOrNull()?.message
        val combinedText = listOfNotNull(reason, detailMessage, itemMessage)
            .joinToString(" ")
            .lowercase()
        val mentionsScopes = combinedText.contains("scope") ||
            combinedText.contains("insufficient")

        val message = when {
            reason == "accessNotConfigured" ||
                detailMessage?.contains("has not been used in project", ignoreCase = true) == true ||
                detailMessage?.contains("disabled", ignoreCase = true) == true ->
                "Google Drive API bu Google Cloud projesinde henüz etkinleştirilmemiş (403). " +
                    "Google Cloud Console → APIs & Services → Library → Google Drive API → " +
                    "Enable yapıp birkaç dakika sonra tekrar deneyin."
            reason == "insufficientPermissions" ||
                reason == "insufficientFilePermissions" ||
                (error?.status == "PERMISSION_DENIED" && mentionsScopes) ->
                "Google Drive izni (drive.appdata) eksik veya onaylanmamış (403). " +
                    "Bağlantıyı Kes deyip tekrar bağlanarak Drive iznini onaylayın."
            reason == "storageQuotaExceeded" ->
                "Google Drive depolama alanı kotanız dolmuş (403)."
            reason == "userRateLimitExceeded" || reason == "rateLimitExceeded" ->
                "Google Drive istek sınırı aşıldı (403). Biraz sonra tekrar deneyin."
            else -> {
                val detail = (reason ?: detailMessage ?: itemMessage)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(160)
                if (detail != null) {
                    "Google Drive erişimi reddedildi (403: $detail)."
                } else {
                    "Google Drive erişimi reddedildi veya depolama alanı kotası doldu. " +
                        "Lütfen Google hesabınızın izinlerini ve Drive kotanızı kontrol edin."
                }
            }
        }

        return DriveClientException.ApiError(code = 403, message = message)
    }

    private fun DriveFileDto.toMetadata(): DriveBackupMetadata = DriveBackupMetadata(
        fileId = id,
        name = name,
        modifiedTimeIso = modifiedTime,
        sizeBytes = size?.toLongOrNull() ?: 0L
    )
}
