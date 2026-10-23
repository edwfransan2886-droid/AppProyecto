package com.example.appproyecto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

object ImagenRecetaRepository {

    fun getLocalImageRes(vararg texts: String?): Int {
        for (text in texts) {
            if (!text.isNullOrBlank()) {
                val res = ImagenesLocales.obtenerImagenRes(null ?: return 0, text)
                if (res != 0) return res
            }
        }
        return 0
    }

    fun getPlaceholderDrawableRes(nombreOQ: String?): Int {
        return ImagenesLocales.getPlaceholderDrawableRes(nombreOQ)
    }

    fun obtenerImagen(
        context: Context,
        recetaId: String,
        q: String?,
        q2: String?,
        q3: String?,
        nombreReceta: String?,
        callback: (Bitmap?) -> Unit
    ) {
        ImagenesLocales.borrarCacheImagenesAntiguas(context)
        val resId = ImagenesLocales.obtenerImagenRes(context, nombreReceta ?: q ?: "")
        try {
            val bitmap = BitmapFactory.decodeResource(context.resources, resId)
            callback(bitmap)
        } catch (e: Exception) {
            callback(null)
        }
    }

    fun obtenerImagen(context: Context, recetaId: String, q: String?, callback: (Bitmap?) -> Unit) {
        obtenerImagen(context, recetaId, q, null, null, null, callback)
    }

    fun obtenerImagen(context: Context, recetaId: String, q: String?, q2: String?, callback: (Bitmap?) -> Unit) {
        obtenerImagen(context, recetaId, q, q2, null, null, callback)
    }

    fun obtenerImagen(context: Context, recetaId: String, q: String?, q2: String?, q3: String?, callback: (Bitmap?) -> Unit) {
        obtenerImagen(context, recetaId, q, q2, q3, null, callback)
    }

    fun forzarNuevaBusquedaImagen(
        context: Context,
        receta: RecipeModel,
        callback: (Bitmap?) -> Unit
    ) {
        obtenerImagen(context, receta.id, receta.q, receta.q2, receta.q3, receta.nombre, callback)
    }

    fun obtenerAtribucion(
        context: Context,
        recetaId: String,
        nombreReceta: String? = null,
        q: String? = null,
        q2: String? = null,
        q3: String? = null,
        callback: (autor: String?, pagina: String?) -> Unit
    ) {
        callback(null, null)
    }

    fun obtenerAtribucion(context: Context, recetaId: String, callback: (autor: String?, pagina: String?) -> Unit) {
        callback(null, null)
    }

    fun obtenerAtribucion(context: Context, recetaId: String, nombreReceta: String?, q: String?, callback: (autor: String?, pagina: String?) -> Unit) {
        callback(null, null)
    }
}
