package com.example.appproyecto

object GeminiConfig {
    const val MODELO_PRINCIPAL = "gemini-3.8-flash"
    const val MODELO_RESPALDO = "gemini-3.5-flash-lite"
    const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    const val CONNECT_TIMEOUT_SEC = 30L
    const val WRITE_TIMEOUT_SEC = 60L
    const val READ_TIMEOUT_SEC = 45L
    const val CALL_TIMEOUT_SEC = 60L

    const val TOTAL_TIMEOUT_MS = 120_000L

    const val MAX_RETRIES = 3
    val BASE_DELAYS_MS = listOf(2000L, 4000L, 8000L)
}
