package com.example.appproyecto

import android.content.Context
import android.util.Log
import java.io.File
import java.text.Normalizer
import java.util.Locale

object ImagenesLocales {

    private const val TAG = "ImagenesLocales"

    fun normalizarTexto(texto: String?): String {
        if (texto.isNullOrBlank()) return ""
        val min = texto.lowercase(Locale.ROOT)
        val sinTildes = Normalizer.normalize(min, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinTildes.replace("ñ", "n")
    }

    fun normalizarNombreParaDrawable(nombre: String?): String {
        if (nombre.isNullOrBlank()) return ""
        val norm = normalizarTexto(nombre)
        val soloAlfanumerico = norm.replace(Regex("[^a-z0-9]+"), "_")
        return soloAlfanumerico.trim('_')
    }

    private fun containsWord(text: String, word: String): Boolean {
        return Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text)
    }

    @JvmStatic
    fun obtenerImagenRes(context: Context, nombreReceta: String?): Int {
        if (nombreReceta.isNullOrBlank()) {
            return getPlaceholderDrawableRes(nombreReceta)
        }

        val textNormalized = normalizarTexto(nombreReceta)
        val nameNormalized = normalizarNombreParaDrawable(nombreReceta)

        // 1. Búsqueda por nombre PROGRESIVA (prueba nombre completo, luego va quitando la última palabra)
        val words = nameNormalized.split("_").filter { it.isNotBlank() }
        if (words.isNotEmpty()) {
            var currentWordCount = words.size
            while (currentWordCount >= 1) {
                val candidateName = words.take(currentWordCount).joinToString("_")
                val resId = context.resources.getIdentifier(candidateName, "drawable", context.packageName)
                if (resId != 0) {
                    return resId
                }
                currentWordCount--
            }
        }

        // 2. Mapa de palabras clave ORDENADO (lo específico primero, coincidencia por palabras completas)
        val hasOmeletteOrTortilla = containsWord(textNormalized, "omelette") || containsWord(textNormalized, "tortilla")
        val hasQueso = containsWord(textNormalized, "queso")

        val resIdKeyword = when {
            hasOmeletteOrTortilla && hasQueso -> R.drawable.omelette_queso_tomate
            containsWord(textNormalized, "omelette") -> R.drawable.omelette_de_tomate
            containsWord(textNormalized, "arroz") && (containsWord(textNormalized, "huevo") || containsWord(textNormalized, "salteado")) -> R.drawable.arroz_huevo
            containsWord(textNormalized, "arroz") && containsWord(textNormalized, "pollo") -> R.drawable.pollo_con_arroz
            containsWord(textNormalized, "pure") && containsWord(textNormalized, "platano") -> R.drawable.pure_platano_macho
            containsWord(textNormalized, "higado") -> R.drawable.higado_encebollado
            containsWord(textNormalized, "sopa") -> R.drawable.sopa_verduras
            containsWord(textNormalized, "patacon") || containsWord(textNormalized, "patacones") -> R.drawable.patacones
            containsWord(textNormalized, "salpicon") -> R.drawable.salpicon
            containsWord(textNormalized, "ternera") -> R.drawable.ternera_verduras
            containsWord(textNormalized, "tortilla") -> R.drawable.tortilla_verduras
            containsWord(textNormalized, "pasta") || containsWord(textNormalized, "espagueti") || containsWord(textNormalized, "macarrones") -> R.drawable.pasta_cremosa
            containsWord(textNormalized, "ensalada") -> R.drawable.ensalada_pollo
            containsWord(textNormalized, "carne") || containsWord(textNormalized, "filete") || containsWord(textNormalized, "res") -> R.drawable.ternera_verduras
            containsWord(textNormalized, "pollo") -> R.drawable.pollo_con_arroz
            else -> 0
        }

        if (resIdKeyword != 0) {
            return resIdKeyword
        }

        // 3. Si nada coincide: placeholder genérico + Log.d
        Log.d("ImagenesLocales", "Sin foto para '$nombreReceta'. Se esperaba archivo: res/drawable/$nameNormalized.jpg")

        return R.drawable.cocina
    }

    @JvmStatic
    fun getPlaceholderDrawableRes(nombreReceta: String?): Int {
        if (nombreReceta.isNullOrBlank()) return R.drawable.cocina
        val norm = normalizarTexto(nombreReceta)

        val hasOmeletteOrTortilla = containsWord(norm, "omelette") || containsWord(norm, "tortilla")
        val hasQueso = containsWord(norm, "queso")

        return when {
            containsWord(norm, "pescado") || containsWord(norm, "mojarra") || containsWord(norm, "fish") -> R.drawable.cocina
            hasOmeletteOrTortilla && hasQueso -> R.drawable.omelette_queso_tomate
            containsWord(norm, "omelette") -> R.drawable.omelette_de_tomate
            containsWord(norm, "arroz") && (containsWord(norm, "huevo") || containsWord(norm, "salteado")) -> R.drawable.arroz_huevo
            containsWord(norm, "arroz") && containsWord(norm, "pollo") -> R.drawable.pollo_con_arroz
            containsWord(norm, "pure") && containsWord(norm, "platano") -> R.drawable.pure_platano_macho
            containsWord(norm, "higado") -> R.drawable.higado_encebollado
            containsWord(norm, "sopa") -> R.drawable.sopa_verduras
            containsWord(norm, "patacon") || containsWord(norm, "patacones") -> R.drawable.patacones
            containsWord(norm, "salpicon") -> R.drawable.salpicon
            containsWord(norm, "ternera") -> R.drawable.ternera_verduras
            containsWord(norm, "tortilla") -> R.drawable.tortilla_verduras
            containsWord(norm, "pasta") || containsWord(norm, "espagueti") || containsWord(norm, "macarrones") -> R.drawable.pasta_cremosa
            containsWord(norm, "ensalada") -> R.drawable.ensalada_pollo
            containsWord(norm, "carne") || containsWord(norm, "filete") || containsWord(norm, "res") -> R.drawable.ternera_verduras
            containsWord(norm, "pollo") -> R.drawable.pollo_con_arroz
            else -> R.drawable.cocina
        }
    }

    @JvmStatic
    fun borrarCacheImagenesAntiguas(context: Context) {
        try {
            val dir = File(context.filesDir, "recetas_img")
            if (dir.exists() && dir.isDirectory) {
                val files = dir.listFiles()
                if (files != null) {
                    for (file in files) {
                        file.delete()
                    }
                }
                dir.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error borrando caché antigua: ${e.message}")
        }
    }
}