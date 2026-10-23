package com.example.appproyecto

import android.content.Context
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
        if (context != null && !NetworkUtils.isInternetAvailable(context)) {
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

    suspend fun ejecutarLlamadaMultimodal(
        base64Image: String,
        prompt: String,
        apiKey: String
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val modelos = listOf(GeminiConfig.MODELO_PRINCIPAL, GeminiConfig.MODELO_RESPALDO)

        for ((modeloIndex, modelName) in modelos.withIndex()) {
            for (intento in 1..GeminiConfig.MAX_RETRIES) {
                try {
                    val url = "${GeminiConfig.BASE_URL}/$modelName:generateContent"

                    val inlineData = JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", base64Image)
                    }
                    val partData = JSONObject().apply {
                        put("inline_data", inlineData)
                    }
                    val partText = JSONObject().apply {
                        put("text", prompt)
                    }

                    val partsArray = JSONArray().apply {
                        put(partText)
                        put(partData)
                    }

                    val contentObj = JSONObject().apply {
                        put("parts", partsArray)
                    }

                    val rootBody = JSONObject().apply {
                        put("contents", JSONArray().put(contentObj))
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

                    if (code in 200..299) {
                        extraerTextoYLogearTokens(bodyStr)
                        return@withContext Pair(code, bodyStr)
                    }

                    if (code == 404) break

                    if (code == 401 || code == 403 || code == 400) {
                        return@withContext Pair(code, bodyStr)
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
                    if (e is IOException && intento < GeminiConfig.MAX_RETRIES) {
                        val baseDelay = GeminiConfig.BASE_DELAYS_MS.getOrElse(intento - 1) { 2000L }
                        val jitter = Random.nextLong(0, 500)
                        delay(baseDelay + jitter)
                        continue
                    }
                }
            }
        }
        Pair(500, "")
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
