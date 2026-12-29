package com.lyldz.yekun.data.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpClientFactoryTest {

    @Test
    fun clients_disallowHttpsToHttpRedirects() {
        listOf(
            HttpClientFactory.apiClient(),
            HttpClientFactory.downloadClient(),
            HttpClientFactory.ratesClient(),
            HttpClientFactory.driveClient()
        ).forEach { client ->
            assertFalse("followSslRedirects kapalı olmalı", client.followSslRedirects)
            assertTrue("HTTPS->HTTPS yönlendirmeleri açık kalmalı", client.followRedirects)
        }
    }
}
