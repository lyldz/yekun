package com.lyldz.yekun.ui

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

internal fun fakeHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .addInterceptor { chain ->
        val body = if (chain.request().url.host == "api.github.com") {
            """{"tag_name":"v1.0.0","assets":[]}"""
        } else {
            """{"result":"success","base_code":"TRY","rates":{"TRY":1,"USD":0.025}}"""
        }
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody())
            .build()
    }
    .build()
