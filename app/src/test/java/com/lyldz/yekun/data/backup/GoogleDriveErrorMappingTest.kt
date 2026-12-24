package com.lyldz.yekun.data.backup

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveErrorMappingTest {

    private fun clientReturning403(body: String): GoogleDriveBackupClient {
        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(403)
                    .message("Forbidden")
                    .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            .build()
        return GoogleDriveBackupClient(httpClient = httpClient)
    }

    private fun errorMessageFor(body: String): String = runBlocking {
        val result = clientReturning403(body).downloadBackup("test-token", "file-id")
        assertTrue(result.isFailure)
        result.exceptionOrNull()?.message.orEmpty()
    }

    @Test
    fun accessNotConfigured403_mapsToApiNotEnabledMessage() {
        val body = """{"error":{"code":403,"message":"Google Drive API has not been used in project 12345 before or it is disabled.","status":"PERMISSION_DENIED","errors":[{"reason":"accessNotConfigured","message":"Google Drive API has not been used"}]}}"""
        assertEquals(
            "Google Drive API bu Google Cloud projesinde henüz etkinleştirilmemiş (403). " +
                "Google Cloud Console → APIs & Services → Library → Google Drive API → " +
                "Enable yapıp birkaç dakika sonra tekrar deneyin.",
            errorMessageFor(body)
        )
    }

    @Test
    fun insufficientPermissions403_mapsToScopeConsentMessage() {
        val body = """{"error":{"code":403,"message":"Request had insufficient authentication scopes.","status":"PERMISSION_DENIED","errors":[{"reason":"insufficientPermissions","message":"Insufficient Permission"}]}}"""
        assertEquals(
            "Google Drive izni (drive.appdata) eksik veya onaylanmamış (403). " +
                "Bağlantıyı Kes deyip tekrar bağlanarak Drive iznini onaylayın.",
            errorMessageFor(body)
        )
    }

    @Test
    fun storageQuotaExceeded403_mapsToQuotaMessage() {
        val body = """{"error":{"code":403,"message":"The user's Drive storage quota has been exceeded.","status":"PERMISSION_DENIED","errors":[{"reason":"storageQuotaExceeded","message":"Storage quota exceeded"}]}}"""
        assertEquals(
            "Google Drive depolama alanı kotanız dolmuş (403).",
            errorMessageFor(body)
        )
    }
}
