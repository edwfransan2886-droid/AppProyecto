package com.example.appproyecto

import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import kotlin.random.Random

object GeminiClient {

    private const val TAG = "RecetasIA"
    @Volatile
    private var enableThinkingConfig = true

    suspend fun generarTexto(
        prompt: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int,
        context: Context? = null
    ): String? = withContext(Dispatchers.IO) {
        if ((context != null && !NetworkUtils.isInternetAvailable(context)) || !AvisoConexion.hayRed()) {
            Log.w(TAG, "Sin conexión a internet")
            return@withContext null
        }

        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) {
            Log.e(TAG, "GEMINI_API_KEY no configurada en local.properties")
            return@withContext null
        }

        val modelos = listOf(GeminiConfig.MODELO_PRINCIPAL, GeminiConfig.MODELO_RESPALDO)

        for ((modeloIndex, modelName) in modelos.withIndex()) {
            val esRespaldo = modeloIndex > 0
            val tagModelo = if (esRespaldo) "Modelo respaldo ($modelName)" else "Modelo principal ($modelName)"

            for (intento in 1..GeminiConfig.MAX_RETRIES) {
                try {
                    val (code, responseBody) = hacerLlamadaTexto(
                        modelName = modelName,
                        prompt = prompt,
                        responseSchema = responseSchema,
                        maxOutputTokens = maxOutputTokens,
                        apiKey = apiKey,
                        useThinking = enableThinkingConfig
                    )

                    if (code in 200..299 && responseBody.isNotBlank()) {
                        val text = extraerTextoYLogearTokens(responseBody)
                        if (!text.isNullOrBlank()) {
                            return@withContext text
                        }
                    }

                    Log.e(TAG, "HTTP $code en $tagModelo (intento $intento). Body: $responseBody")

                    if (code == 400 && enableThinkingConfig) {
                        Log.w(TAG, "HTTP 400 recibido. Reintentando una vez sin thinkingConfig y deshabilitándolo...")
                        enableThinkingConfig = false
                        val (codeNoThink, bodyNoThink) = hacerLlamadaTexto(
                            modelName = modelName,
                            prompt = prompt,
                            responseSchema = responseSchema,
                            maxOutputTokens = maxOutputTokens,
                            apiKey = apiKey,
                            useThinking = false
                        )
                        if (codeNoThink in 200..299 && bodyNoThink.isNotBlank()) {
                            val text = extraerTextoYLogearTokens(bodyNoThink)
                            if (!text.isNullOrBlank()) {
                                return@withContext text
                            }
                        }
                        return@withContext null
                    }

                    if (code == 404) {
                        Log.w(TAG, "Modelo $modelName no encontrado (404). Probando modelo de respaldo...")
                        break
                    }

                    if (code == 401 || code == 403 || code == 400) {
                        return@withContext null
                    }

                    val esErrorReintentable = code in listOf(503, 429, 500, 504)
                    if (esErrorReintentable && intento < GeminiConfig.MAX_RETRIES) {
                        val baseDelay = GeminiConfig.BASE_DELAYS_MS.getOrElse(intento - 1) { 2000L }
                        val jitter = Random.nextLong(0, 500)
                        delay(baseDelay + jitter)
                        continue
                    }

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Excepción en $tagModelo (intento $intento): ${e.message}")
                    if (e is IOException && intento < GeminiConfig.MAX_RETRIES) {
                        val baseDelay = GeminiConfig.BASE_DELAYS_MS.getOrElse(intento - 1) { 2000L }
                        val jitter = Random.nextLong(0, 500)
                        delay(baseDelay + jitter)
                        continue
                    }
                }
            }
        }
        null
    }

    private fun hacerLlamadaTexto(
        modelName: String,
        prompt: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int,
        apiKey: String,
        useThinking: Boolean
    ): Pair<Int, String> {
        val url = "${GeminiConfig.BASE_URL}/$modelName:generateContent"

        val partText = JSONObject().apply {
            put("text", prompt)
        }

        val contentObj = JSONObject().apply {
            put("parts", JSONArray().put(partText))
        }

        val genConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", responseSchema)
            put("maxOutputTokens", maxOutputTokens)
            put("temperature", 0.7)
            if (useThinking) {
                put("thinkingConfig", JSONObject().apply {
                    put("thinkingBudget", 0)
                })
            }
        }

        val rootBody = JSONObject().apply {
            put("contents", JSONArray().put(contentObj))
            put("generationConfig", genConfig)
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = rootBody.toString().toRequestBody(mediaType)

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(requestBody)
            .build()

        val response = OkHttpProvider.client.newCall(request).execute()
        val code = response.code
        val bodyStr = response.body?.string() ?: ""
        return Pair(code, bodyStr)
    }

    @Volatile
    private var multimodalThinkingLevel = true

    suspend fun ejecutarLlamadaMultimodal(
        base64Image: String,
        prompt: String,
        apiKey: String,
        responseSchema: JSONObject? = null
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val modelos = listOf(GeminiConfig.MODELO_PRINCIPAL, GeminiConfig.MODELO_RESPALDO)

        for (modelName in modelos) {
            var intento = 1
            while (intento <= GeminiConfig.SCANNER_MAX_RETRIES) {
                try {
                    val usarThinking = multimodalThinkingLevel
                    val (code, bodyStr) = hacerLlamadaMultimodal(
                        modelName, base64Image, prompt, apiKey, responseSchema, usarThinking
                    )

                    if (code in 200..299) {
                        extraerTextoYLogearTokens(bodyStr)
                        return@withContext Pair(code, bodyStr)
                    }

                    Log.e(TAG, "Escáner: HTTP $code con $modelName (intento $intento). Body: ${bodyStr.take(300)}")

                    // Si el modelo no acepta thinkingLevel, se repite al instante sin ese ajuste
                    if (code == 400 && usarThinking) {
                        Log.w(TAG, "Escáner: el modelo no aceptó thinkingLevel; se reintenta sin él.")
                        multimodalThinkingLevel = false
                        continue
                    }

                    if (code == 404) break

                    if (code == 401 || code == 403 || code == 400) {
                        return@withContext Pair(code, bodyStr)
                    }

                    val esErrorReintentable = code in listOf(503, 429, 500, 504)
                    if (esErrorReintentable && intento < GeminiConfig.SCANNER_MAX_RETRIES) {
                        delay(GeminiConfig.SCANNER_DELAYS_MS.getOrElse(intento - 1) { 1000L } + Random.nextLong(0, 300))
                        intento++
                        continue
                    }
                    break // pasa rápido al modelo de respaldo

                } catch (e: CancellationException) {
                    throw e
                } catch (e: InterruptedIOException) {
                    // Se agotó la espera: repetir desde cero solo duplicaría el tiempo
                    Log.e(TAG, "Escáner: tiempo de espera agotado con $modelName: ${e.message}")
                    return@withContext Pair(408, "")
                } catch (e: Exception) {
                    Log.e(TAG, "Escáner: excepción con $modelName (intento $intento): ${e.message}")
                    if (e is IOException && intento < GeminiConfig.SCANNER_MAX_RETRIES) {
                        delay(GeminiConfig.SCANNER_DELAYS_MS.getOrElse(intento - 1) { 1000L } + Random.nextLong(0, 300))
                        intento++
                        continue
                    }
                    break
                }
            }
        }
        Pair(500, "")
    }

    private fun hacerLlamadaMultimodal(
        modelName: String,
        base64Image: String,
        prompt: String,
        apiKey: String,
        responseSchema: JSONObject?,
        usarThinking: Boolean
    ): Pair<Int, String> {
        val url = "${GeminiConfig.BASE_URL}/$modelName:generateContent"

        val inlineData = JSONObject().apply {
            put("mime_type", "image/jpeg")
            put("data", base64Image)
        }
        val partsArray = JSONArray().apply {
            put(JSONObject().apply { put("text", prompt) })
            put(JSONObject().apply { put("inline_data", inlineData) })
        }
        val contentObj = JSONObject().apply { put("parts", partsArray) }

        val genConfig = JSONObject().apply {
            put("temperature", GeminiConfig.SCANNER_TEMPERATURE)
            put("maxOutputTokens", GeminiConfig.SCANNER_MAX_OUTPUT_TOKENS)
            if (responseSchema != null) {
                put("responseMimeType", "application/json")
                put("responseSchema", responseSchema)
            }
            if (usarThinking) {
                put("thinkingConfig", JSONObject().apply {
                    put("thinkingLevel", GeminiConfig.SCANNER_THINKING_LEVEL)
                })
            }
        }

        val rootBody = JSONObject().apply {
            put("contents", JSONArray().put(contentObj))
            put("generationConfig", genConfig)
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(rootBody.toString().toRequestBody(mediaType))
            .build()

        val inicio = SystemClock.elapsedRealtime()
        OkHttpProvider.scannerClient.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: ""
            val segundos = (SystemClock.elapsedRealtime() - inicio) / 1000.0
            Log.d(TAG, "Escáner: $modelName respondió HTTP ${response.code} en ${"%.1f".format(segundos)} s " +
                    "(imagen ${base64Image.length / 1024} KB en base64, respuesta ${body.length / 1024} KB, thinking=$usarThinking)")
            return Pair(response.code, body)
        }
    }

    private fun extraerTextoYLogearTokens(resStr: String): String? {
        try {
            val rootJson = JSONObject(resStr)

            val usageMetadata = rootJson.optJSONObject("usageMetadata")
            if (usageMetadata != null) {
                val totalTokens = usageMetadata.optInt("totalTokenCount", -1)
                if (totalTokens >= 0) {
                    Log.d(TAG, "Tokens usados (usageMetadata.totalTokenCount): $totalTokens")
                }
            }

            val candidates = rootJson.optJSONArray("candidates") ?: return null
            if (candidates.length() > 0) {
                val candidate = candidates.getJSONObject(0)
                val content = candidate.optJSONObject("content") ?: return null
                val parts = content.optJSONArray("parts") ?: return null
                if (parts.length() > 0) {
                    val text = parts.getJSONObject(0).optString("text", "")
                    return text.replace("```json", "").replace("```", "").trim()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error extrayendo texto o tokens de la respuesta: ${e.message}")
        }
        return null
    }
}
