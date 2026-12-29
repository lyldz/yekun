package com.lyldz.yekun.data.backup

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GoogleDriveBackupClientTest {

    @Test
    fun findLatestBackup_requestsNewestFilesFirst() = runBlocking {
        var capturedUrl: HttpUrl? = null
        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                capturedUrl = chain.request().url
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        (
                            """{"files":[{"id":"file-1","name":"yekun_backup_v1.json",""" +
                                """"modifiedTime":"2026-12-24T10:00:00.000Z","size":"123"}]}"""
                            ).toResponseBody("application/json; charset=utf-8".toMediaType())
                    )
                    .build()
            }
            .build()

        val result = GoogleDriveBackupClient(httpClient = httpClient)
            .findLatestBackup("test-token")

        val metadata = result.getOrNull()
        assertNotNull(metadata)
        assertEquals("file-1", metadata!!.fileId)
        assertEquals(123L, metadata.sizeBytes)
        assertEquals("modifiedTime desc", capturedUrl?.queryParameter("orderBy"))
        assertEquals("appDataFolder", capturedUrl?.queryParameter("spaces"))
    }
}
