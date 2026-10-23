package com.example.appproyecto

sealed class GeminiResult(open val mensaje: String) {
    data class Exito(val items: List<EscanerIa.DetectedFoodItem>) : GeminiResult("Alimentos detectados exitosamente")
    data class ErrorServicioSaturado(override val mensaje: String = "El servicio de IA está saturado temporalmente. Intenta de nuevo en unos momentos.") : GeminiResult(mensaje)
    data class ErrorSinInternet(override val mensaje: String = "Revisa tu conexión a internet e intenta nuevamente.") : GeminiResult(mensaje)
    data class ErrorClaveInvalida(override val mensaje: String = "API Key de Gemini no configurada o inválida en local.properties.") : GeminiResult(mensaje)
    data class ErrorTimeout(override val mensaje: String = "El análisis tardó más del tiempo límite permitido. Intenta de nuevo.") : GeminiResult(mensaje)
    data class ErrorDesconocido(override val mensaje: String = "No se pudo conectar con el servicio de IA. Intenta de nuevo.") : GeminiResult(mensaje)
}
