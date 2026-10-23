package com.example.appproyecto

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object OkHttpProvider {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(GeminiConfig.CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            .writeTimeout(GeminiConfig.WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(GeminiConfig.READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            .callTimeout(GeminiConfig.CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()
    }
}
