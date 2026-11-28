package com.example.appproyecto

import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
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

    /** Cliente del escáner: misma conexión, pero espera más mientras Gemini genera la respuesta. */
    val scannerClient: OkHttpClient by lazy {
        client.newBuilder()
            .readTimeout(GeminiConfig.SCANNER_HTTP_TIMEOUT_SEC, TimeUnit.SECONDS)
            .callTimeout(GeminiConfig.SCANNER_HTTP_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Abre la conexión con Google (DNS + TLS) por adelantado, mientras el usuario apunta la cámara.
     * Así la petición real reutiliza la conexión y no espera ese "saludo" inicial.
     */
    fun precalentarConexion() {
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/")
            .head()
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { /* sin importancia */ }
            override fun onResponse(call: Call, response: Response) { response.close() }
        })
    }
}
