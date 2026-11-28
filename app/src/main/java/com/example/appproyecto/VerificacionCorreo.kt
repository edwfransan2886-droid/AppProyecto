package com.example.appproyecto

import android.content.Context
import com.google.firebase.auth.FirebaseUser

/**
 * Reglas de verificación de correo y de "Recordarme".
 */
object VerificacionCorreo {

    /**
     * Las cuentas creadas con correo DESDE este momento (23 nov 2026, 4:00 p. m. hora Colombia)
     * deben confirmar su correo antes de entrar. Las cuentas anteriores siguen funcionando igual.
     */
    private const val INICIO_VERIFICACION_MS = 1795467600000L

    private const val PREFS = "app_prefs"
    private const val KEY_RECORDAR = "recordar_sesion"

    @JvmStatic
    fun requiereVerificacion(user: FirebaseUser?): Boolean {
        if (user == null || user.isEmailVerified) return false
        val usaCorreo = user.providerData.any { it.providerId == "password" }
        val creada = user.metadata?.creationTimestamp ?: 0L
        return usaCorreo && creada >= INICIO_VERIFICACION_MS
    }

    @JvmStatic
    fun guardarRecordar(context: Context, recordar: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_RECORDAR, recordar).apply()
    }

    @JvmStatic
    fun debeRecordar(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_RECORDAR, false)

    /** "edwar@gmail.com" -> "ed•••@gmail.com" */
    @JvmStatic
    fun ocultarCorreo(correo: String?): String {
        if (correo.isNullOrBlank() || !correo.contains("@")) return correo ?: ""
        val (usuario, dominio) = correo.split("@", limit = 2)
        val visible = usuario.take(2)
        return "$visible•••@$dominio"
    }
}
