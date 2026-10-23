package com.example.appproyecto

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object RecetasIaBridge {

    interface RecetasCallback {
        fun onResultado(recetas: List<RecipeModel>?)
    }

    interface PasosCallback {
        fun onResultado(pasos: List<String>?)
    }

    @JvmStatic
    fun cargarRecetas(
        lifecycleOwner: LifecycleOwner,
        uid: String,
        ingredientes: List<String>,
        forceRefresh: Boolean,
        callback: RecetasCallback
    ) {
        lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val res = RecetasIaRepository.obtenerRecetasIa(uid, ingredientes, forceRefresh)
            withContext(Dispatchers.Main) {
                callback.onResultado(res)
            }
        }
    }

    @JvmStatic
    fun cargarPasos(
        lifecycleOwner: LifecycleOwner,
        uid: String,
        receta: RecipeModel,
        callback: PasosCallback
    ) {
        lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val res = RecetasIaRepository.obtenerPasosReceta(uid, receta)
            withContext(Dispatchers.Main) {
                callback.onResultado(res)
            }
        }
    }
}
