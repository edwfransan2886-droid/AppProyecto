package com.example.appproyecto

import android.content.Context
import android.graphics.Color
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

sealed class ScannerUiState {
    object Idle : ScannerUiState()
    data class Loading(val message: String) : ScannerUiState()
    data class Success(val items: List<EscanerIa.DetectedFoodItem>) : ScannerUiState()
    data class Error(val result: GeminiResult) : ScannerUiState()
}

class EscanerIaViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<ScannerUiState>(ScannerUiState.Idle)
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var cachedBase64Image: String? = null
    private var cachedItems: List<EscanerIa.DetectedFoodItem>? = null

    fun resetState() {
        _uiState.value = ScannerUiState.Idle
    }

    fun analizarImagen(rawBytes: ByteArray, context: Context, forzarReintento: Boolean = false) {
        if (_uiState.value is ScannerUiState.Loading) return

        if (forzarReintento) {
            cachedBase64Image = null
            cachedItems = null
        }

        viewModelScope.launch {
            if (!NetworkUtils.isInternetAvailable(context)) {
                _uiState.value = ScannerUiState.Error(GeminiResult.ErrorSinInternet())
                return@launch
            }

            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank()) {
                _uiState.value = ScannerUiState.Error(GeminiResult.ErrorClaveInvalida())
                return@launch
            }

            _uiState.value = ScannerUiState.Loading("Procesando imagen...")

            val base64Image = try {
                ImageUtils.processAndOptimizeImage(rawBytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("EscanerIA_Debug", "Error al procesar la imagen: ${e.message}", e)
                _uiState.value = ScannerUiState.Error(GeminiResult.ErrorDesconocido("No se pudo optimizar la imagen capturada."))
                return@launch
            }

            if (!forzarReintento && base64Image == cachedBase64Image && cachedItems != null) {
                Log.d("EscanerIA_Debug", "Resultado servido desde la caché local.")
                _uiState.value = ScannerUiState.Success(cachedItems!!)
                return@launch
            }

            _uiState.value = ScannerUiState.Loading("Analizando alimentos...")

            val resultCompleted = withTimeoutOrNull(GeminiConfig.SCANNER_TOTAL_TIMEOUT_MS) {
                ejecutarFlujoAnalisis(base64Image, apiKey)
            }

            if (resultCompleted == null) {
                Log.e("EscanerIA_Debug", "Tiempo límite alcanzado en el proceso de análisis.")
                _uiState.value = ScannerUiState.Error(GeminiResult.ErrorTimeout())
            }
        }
    }

    private suspend fun ejecutarFlujoAnalisis(base64Image: String, apiKey: String) {
        val prompt = "Identifica todos los alimentos, frutas y verduras visibles en esta imagen. " +
            "Devuelve UNA entrada por cada TIPO de alimento (por ejemplo, una sola entrada \"Manzana\" aunque haya 6). " +
            "El nombre va en español, en singular y genérico. " +
            "\"categoria\" debe ser UNA de: Frutas, Verduras, Lácteos, Carnes, Granos y cereales, Bebidas, Condimentos y salsas, Otros. " +
            "\"confianza\" es un entero de 0 a 100. " +
            "\"cantidad\" es el número de unidades o piezas visibles de ese alimento. " +
            "\"boxes\" tiene UN recuadro por CADA unidad (tantos como la cantidad), cada uno [ymin, xmin, ymax, xmax] normalizado de 0 a 1000. " +
            "No inventes alimentos que no se vean con claridad."

        val (code, responseBody) = GeminiClient.ejecutarLlamadaMultimodal(base64Image, prompt, apiKey, esquemaRespuesta())

        if (code in 200..299) {
            val items = parsearRespuestaGemini(responseBody)
            if (items.isEmpty()) {
                _uiState.value = ScannerUiState.Error(
                    GeminiResult.ErrorDesconocido("No se detectaron alimentos en la foto. Intenta con mejor iluminación o enfoca más de cerca.")
                )
            } else {
                cachedBase64Image = base64Image
                cachedItems = items
                _uiState.value = ScannerUiState.Success(items)
            }
            return
        }

        if (code == 408) {
            _uiState.value = ScannerUiState.Error(GeminiResult.ErrorTimeout())
            return
        }

        if (code == 401 || code == 403) {
            _uiState.value = ScannerUiState.Error(GeminiResult.ErrorClaveInvalida())
            return
        }

        if (code == 400) {
            _uiState.value = ScannerUiState.Error(GeminiResult.ErrorDesconocido("Error en la solicitud ($code)."))
            return
        }

        _uiState.value = ScannerUiState.Error(GeminiResult.ErrorServicioSaturado())
    }

    /** Esquema JSON obligatorio: la IA siempre responde en el formato exacto que la app sabe leer. */
    private fun esquemaRespuesta(): JSONObject {
        val categorias = org.json.JSONArray(listOf(
            "Frutas", "Verduras", "Lácteos", "Carnes", "Granos y cereales",
            "Bebidas", "Condimentos y salsas", "Otros"
        ))
        val item = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("nombre", JSONObject().apply { put("type", "STRING") })
                put("categoria", JSONObject().apply { put("type", "STRING"); put("enum", categorias) })
                put("confianza", JSONObject().apply { put("type", "INTEGER") })
                put("cantidad", JSONObject().apply { put("type", "INTEGER") })
                put("boxes", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().apply { put("type", "INTEGER") })
                    })
                })
            })
            put("required", org.json.JSONArray(listOf("nombre", "categoria", "confianza", "cantidad", "boxes")))
        }
        return JSONObject().apply {
            put("type", "OBJECT")
            put("properties", JSONObject().apply {
                put("alimentos", JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", item)
                })
            })
            put("required", org.json.JSONArray(listOf("alimentos")))
        }
    }

    private fun parsearRespuestaGemini(resStr: String): List<EscanerIa.DetectedFoodItem> {
        val parsedItems = mutableListOf<EscanerIa.DetectedFoodItem>()
        try {
            val rootJson = JSONObject(resStr)
            val candidates = rootJson.optJSONArray("candidates") ?: return emptyList()
            if (candidates.length() > 0) {
                val candidate = candidates.getJSONObject(0)
                val content = candidate.optJSONObject("content") ?: return emptyList()
                val parts = content.optJSONArray("parts") ?: return emptyList()
                if (parts.length() > 0) {
                    var text = parts.getJSONObject(0).getString("text")
                    text = text.replace("```json", "").replace("```", "").trim()

                    val jsonResp = JSONObject(text)
                    val alimentos = jsonResp.optJSONArray("alimentos") ?: return emptyList()

                    val colorMap = mutableMapOf<String, Int>()
                    val boxColors = intArrayOf(
                        Color.RED,
                        Color.GREEN,
                        Color.BLUE,
                        Color.rgb(255, 165, 0),
                        Color.MAGENTA,
                        Color.CYAN
                    )

                    for (i in 0 until alimentos.length()) {
                        val item = alimentos.getJSONObject(i)
                        val nombre = item.getString("nombre")
                        val catRaw = if (item.has("categoria") && !item.isNull("categoria")) item.optString("categoria") else null
                        val confianza = item.optInt("confianza", 80)

                        val claveNorm = NeveraUtils.normalizarClave(nombre)
                        val color = colorMap.getOrPut(claveNorm) {
                            boxColors[colorMap.size % boxColors.size]
                        }

                        // Formato agrupado: una entrada por alimento con un recuadro por unidad.
                        // Se separa pieza por pieza para que el resto de la app funcione igual que antes.
                        val recuadros = mutableListOf<org.json.JSONArray>()
                        item.optJSONArray("boxes")?.let { arr ->
                            for (b in 0 until arr.length()) {
                                arr.optJSONArray(b)?.takeIf { it.length() >= 4 }?.let { recuadros.add(it) }
                            }
                        }
                        item.optJSONArray("box")?.takeIf { it.length() >= 4 }?.let { recuadros.add(it) } // formato anterior

                        if (recuadros.isEmpty()) {
                            val unidades = item.optInt("cantidad", 1).coerceIn(1, 50)
                            repeat(unidades) {
                                parsedItems.add(EscanerIa.DetectedFoodItem(nombre, confianza, 0f, 0f, 0f, 0f, color, catRaw))
                            }
                        } else {
                            for (boxArr in recuadros) {
                                val yMin = boxArr.getDouble(0).toFloat()
                                val xMin = boxArr.getDouble(1).toFloat()
                                val yMax = boxArr.getDouble(2).toFloat()
                                val xMax = boxArr.getDouble(3).toFloat()
                                parsedItems.add(EscanerIa.DetectedFoodItem(nombre, confianza, yMin, xMin, yMax, xMax, color, catRaw))
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("EscanerIA_Debug", "Error al parsear el JSON recibido de Gemini: ${e.message}", e)
        }
        return parsedItems
    }
}
