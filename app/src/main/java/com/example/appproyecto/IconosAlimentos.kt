package com.example.appproyecto

import android.content.Context
import java.text.Normalizer
import java.util.Locale

object IconosAlimentos {

    fun normalizarTexto(texto: String?): String {
        if (texto.isNullOrBlank()) return ""
        val min = texto.lowercase(Locale.ROOT)
        val sinTildes = Normalizer.normalize(min, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinTildes.replace("ñ", "n")
    }

    fun normalizarNombreParaArchivo(nombre: String?): String {
        if (nombre.isNullOrBlank()) return ""
        val norm = normalizarTexto(nombre)
        val soloAlfanumerico = norm.replace(Regex("[^a-z0-9]+"), "_")
        return soloAlfanumerico.trim('_')
    }

    private fun getDrawableIfExists(context: Context, name: String): Int {
        if (name.isBlank()) return 0
        return context.resources.getIdentifier(name, "drawable", context.packageName)
    }

    private fun containsWord(text: String, word: String): Boolean {
        return Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text)
    }

    @JvmStatic
    fun iconoPara(context: Context, nombreAlimento: String?): Int {
        if (nombreAlimento.isNullOrBlank()) return R.drawable.comida

        val norm = normalizarTexto(nombreAlimento)

        // a) Coincidencia EXACTA por archivo
        val exactName = normalizarNombreParaArchivo(nombreAlimento)
        val exactRes = getDrawableIfExists(context, exactName)
        if (exactRes != 0) return exactRes

        // Variaciones: singular (quitando "s" o "es")
        if (exactName.endsWith("es") && exactName.length > 3) {
            val singEs = exactName.substring(0, exactName.length - 2)
            val resSing = getDrawableIfExists(context, singEs)
            if (resSing != 0) return resSing
        }
        if (exactName.endsWith("s") && exactName.length > 2) {
            val singS = exactName.substring(0, exactName.length - 1)
            val resSing = getDrawableIfExists(context, singS)
            if (resSing != 0) return resSing
        }

        // Plural (agregando "s" o "es")
        val pluralS = getDrawableIfExists(context, "${exactName}s")
        if (pluralS != 0) return pluralS
        val pluralEs = getDrawableIfExists(context, "${exactName}es")
        if (pluralEs != 0) return pluralEs

        // Primera palabra sola
        val words = exactName.split("_").filter { it.isNotBlank() }
        if (words.size > 1) {
            val firstWord = words[0]
            val firstRes = getDrawableIfExists(context, firstWord)
            if (firstRes != 0) return firstRes
            if (firstWord.endsWith("s") && firstWord.length > 2) {
                val firstSing = firstWord.substring(0, firstWord.length - 1)
                val resSing = getDrawableIfExists(context, firstSing)
                if (resSing != 0) return resSing
            }
        }

        // b) Mapa de sinónimos y variantes (lo específico ANTES que lo general, coincidencia por PALABRAS COMPLETAS)
        val pimientoRojoRes = getDrawableIfExists(context, "pimiento_rojo")
        val resPimientoRojo = if (pimientoRojoRes != 0) pimientoRojoRes else R.drawable.comida

        val pimentonAhumadoRes = getDrawableIfExists(context, "pimenton_ahumado")
        val resPimentonAhumado = if (pimentonAhumadoRes != 0) pimentonAhumadoRes else R.drawable.comida

        val repolloRes = getDrawableIfExists(context, "repollo")
        val resRepollo = if (repolloRes != 0) repolloRes else R.drawable.comida

        val cerdoRes = getDrawableIfExists(context, "cerdo")
        val resCerdo = if (cerdoRes != 0) cerdoRes else R.drawable.carne

        when {
            // Cebolla
            containsWord(norm, "cebolla morada") || containsWord(norm, "cebolla roja") -> return R.drawable.cebolla_morada
            containsWord(norm, "cebolla") || containsWord(norm, "cebollas") -> return R.drawable.cebolla

            // Pimientos & Pimentón
            containsWord(norm, "pimiento amarillo") -> return R.drawable.pimiento_amarillo
            containsWord(norm, "pimiento naranja") -> return R.drawable.pimiento_naranja
            containsWord(norm, "pimenton ahumado") || containsWord(norm, "paprika") -> return resPimentonAhumado
            containsWord(norm, "pimiento") || containsWord(norm, "pimientos") || containsWord(norm, "pimenton") ||
                containsWord(norm, "morron") || containsWord(norm, "pimiento rojo") || containsWord(norm, "pimiento morron") -> return resPimientoRojo

            // Manzana
            containsWord(norm, "manzana verde") -> return R.drawable.manzana_verde
            containsWord(norm, "manzana") || containsWord(norm, "manzanas") -> return R.drawable.manzana

            // Repollo
            containsWord(norm, "repollo morado") || containsWord(norm, "col morada") || containsWord(norm, "lombarda") -> return R.drawable.repollo_morado
            containsWord(norm, "repollo") || containsWord(norm, "col") -> return resRepollo

            // Naranja
            containsWord(norm, "naranja") || containsWord(norm, "naranjas") -> return R.drawable.naranja

            // Huevo, Tomate, Zanahoria
            containsWord(norm, "huevo") || containsWord(norm, "huevos") -> return R.drawable.huevo_duro
            containsWord(norm, "tomate") || containsWord(norm, "tomates") -> return R.drawable.tomate
            containsWord(norm, "zanahoria") || containsWord(norm, "zanahorias") -> return R.drawable.zanahorias

            // Plátano, Aceite
            containsWord(norm, "platano") || containsWord(norm, "platanos") || containsWord(norm, "platano verde") || containsWord(norm, "platano maduro") -> return R.drawable.platano
            containsWord(norm, "aceite") || containsWord(norm, "aceite de oliva") -> return R.drawable.aceite_de_oliva

            // Limón, Aguacate, Lechuga, Brócoli, Berenjena
            containsWord(norm, "limon") || containsWord(norm, "limones") -> return R.drawable.limon
            containsWord(norm, "aguacate") -> return R.drawable.aguacate
            containsWord(norm, "lechuga") -> return R.drawable.lechuga
            containsWord(norm, "brocoli") -> return R.drawable.brocoli
            containsWord(norm, "berenjena") -> return R.drawable.berenjena

            // Ajo, Perejil, Papaya, Pera, Ciruela, Coco
            containsWord(norm, "diente de ajo") || containsWord(norm, "ajo") || containsWord(norm, "ajos") -> return R.drawable.ajo
            containsWord(norm, "perejil") -> return R.drawable.perejil
            // Hierbas aromáticas (finas hierbas, albahaca, orégano...) usan la imagen del perejil
            containsWord(norm, "hierba") || containsWord(norm, "hierbas") || containsWord(norm, "albahaca") || containsWord(norm, "oregano") || containsWord(norm, "romero") || containsWord(norm, "tomillo") || containsWord(norm, "hierbabuena") || containsWord(norm, "menta") -> return R.drawable.perejil
            containsWord(norm, "papaya") -> return R.drawable.papaya
            containsWord(norm, "pera") || containsWord(norm, "peras") -> return R.drawable.pera
            containsWord(norm, "ciruela") -> return R.drawable.ciruela
            containsWord(norm, "coco") -> return R.drawable.coco

            // Leche, Queso
            containsWord(norm, "leche") -> return R.drawable.leche
            containsWord(norm, "queso") || containsWord(norm, "mozzarella") || containsWord(norm, "parmesano") || containsWord(norm, "queso costeno") -> return R.drawable.queso

            // Pollo, Carne, Cerdo
            containsWord(norm, "pollo") || containsWord(norm, "pechuga") -> return R.drawable.pollo
            containsWord(norm, "cerdo") -> return resCerdo
            containsWord(norm, "carne") || containsWord(norm, "res") || containsWord(norm, "ternera") || containsWord(norm, "filete") || containsWord(norm, "higado") || containsWord(norm, "carne molida") -> return R.drawable.carne

            // Pescado, Arroz, Pasta
            containsWord(norm, "pescado") || containsWord(norm, "tilapia") || containsWord(norm, "mojarra") || containsWord(norm, "atun") || containsWord(norm, "salmon") -> return R.drawable.pescado
            containsWord(norm, "arroz") -> return R.drawable.arroz
            containsWord(norm, "pasta") || containsWord(norm, "espagueti") || containsWord(norm, "macarrones") -> return R.drawable.pasta

            // Espinaca, Papa, Yuca
            containsWord(norm, "espinaca") || containsWord(norm, "espinacas") -> return R.drawable.espinacas
            containsWord(norm, "papa") || containsWord(norm, "papas") || containsWord(norm, "papa criolla") || containsWord(norm, "papas criollas") -> return R.drawable.papa
            containsWord(norm, "yuca") -> return R.drawable.yuca

            // Maíz, Frijol, Lenteja
            containsWord(norm, "maiz") || containsWord(norm, "mazorca") || containsWord(norm, "choclo") || containsWord(norm, "maiz tierno") -> return R.drawable.maiz
            containsWord(norm, "frijol") || containsWord(norm, "frijoles") || containsWord(norm, "frijoles rojos") -> return R.drawable.frijoles
            containsWord(norm, "lenteja") || containsWord(norm, "lentejas") -> return R.drawable.lentejas

            // Sal, Azúcar
            containsWord(norm, "sal") -> return R.drawable.sal
            containsWord(norm, "azucar") || containsWord(norm, "azucar morena") -> return R.drawable.azucar

            // Pan, Cilantro, Pepino
            containsWord(norm, "pan") || containsWord(norm, "pan tajado") || containsWord(norm, "pan rallado") -> return R.drawable.pan
            containsWord(norm, "cilantro") -> return R.drawable.cilantro
            containsWord(norm, "pepino") || containsWord(norm, "pepinos") -> return R.drawable.pepino

            // Mango, Piña
            containsWord(norm, "mango") || containsWord(norm, "mangos") -> return R.drawable.mango
            containsWord(norm, "pina") || containsWord(norm, "pinas") -> return R.drawable.pina
        }

        // c) Si nada coincide → comida
        return R.drawable.comida
    }
}