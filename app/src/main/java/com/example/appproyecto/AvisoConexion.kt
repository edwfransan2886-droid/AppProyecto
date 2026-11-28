package com.example.appproyecto

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

/**
 * Vigila la conexión a internet en toda la app.
 * - Al perderse (o al abrir la app sin internet) muestra UNA vez la ventana "¡Ups! Sin conexión".
 * - Al volver, muestra un aviso verde corto: "Conexión restablecida".
 */
object AvisoConexion {

    private const val ESPERA_ANTES_DE_AVISAR_MS = 1500L   // evita avisos por cortes de un segundo
    private const val ESPERA_SPLASH_MS = 1800L            // no tapar la pantalla de carga

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var actividadActual: Activity? = null
    private var dialogo: AlertDialog? = null

    @Volatile private var sinConexion = false
    private var avisoYaMostrado = false   // "Seguir sin conexión" lo cierra hasta el próximo corte
    private var huboCorte = false

    @JvmStatic
    fun iniciar(app: Application) {
        appContext = app.applicationContext
        // Al arrancar la verificación de Android puede tardar un instante: solo se marca "sin conexión"
        // si no hay ninguna red; si la red no tiene internet real, el aviso llega por onCapabilitiesChanged.
        sinConexion = !hayRed()
        huboCorte = sinConexion

        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                actividadActual = activity
                if (sinConexion && !avisoYaMostrado) {
                    val espera = if (activity is MainActivity) ESPERA_SPLASH_MS else 300L
                    handler.postDelayed({ mostrarDialogo(activity) }, espera)
                }
            }

            override fun onActivityPaused(activity: Activity) {
                if (actividadActual === activity) actividadActual = null
                // Si la ventana estaba abierta al cambiar de pantalla, se vuelve a mostrar en la nueva
                if (dialogo?.isShowing == true && dialogo?.ownerActivity === activity) {
                    dialogo?.dismiss()
                    dialogo = null
                    avisoYaMostrado = false
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val ok = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (ok) handler.post { alRecuperarConexion() } else handler.post { alPerderConexion() }
            }

            override fun onLost(network: Network) {
                handler.post { alPerderConexion() }
            }
        })
    }

    /** true si hay una red con internet comprobado. */
    @JvmStatic
    fun hayInternetVerificado(): Boolean {
        val ctx = appContext ?: return true
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /** true si al menos hay una red conectada (sin esperar la verificación). Útil para no gastar tiempo en llamadas imposibles. */
    @JvmStatic
    fun hayRed(): Boolean {
        val ctx = appContext ?: return true
        return NetworkUtils.isInternetAvailable(ctx)
    }

    private fun alPerderConexion() {
        if (sinConexion) return
        handler.postDelayed({
            if (!hayInternetVerificado() && !sinConexion) {
                sinConexion = true
                huboCorte = true
                avisoYaMostrado = false
                actividadActual?.let { mostrarDialogo(it) }
            }
        }, ESPERA_ANTES_DE_AVISAR_MS)
    }

    private fun alRecuperarConexion() {
        if (!sinConexion) return
        sinConexion = false
        avisoYaMostrado = false
        dialogo?.dismiss()
        dialogo = null
        if (huboCorte) {
            huboCorte = false
            actividadActual?.let { mostrarConexionRestablecida(it) }
        }
    }

    /**
     * Muestra la ventana "¡Ups! Sin conexión" a pedido (por ejemplo al tocar "Iniciar sesión" sin internet),
     * aunque antes se haya cerrado con "Seguir sin conexión".
     */
    @JvmStatic
    fun mostrarSinConexion(activity: Activity) {
        sinConexion = true
        huboCorte = true
        avisoYaMostrado = false
        actividadActual = activity
        mostrarDialogo(activity)
    }

    private fun mostrarDialogo(activity: Activity) {
        if (!sinConexion || avisoYaMostrado) return
        if (activity.isFinishing || activity.isDestroyed || actividadActual !== activity) return
        if (dialogo?.isShowing == true) return

        val vista = LayoutInflater.from(activity).inflate(R.layout.dialogo_sin_conexion, null)
        val tvDetalle = vista.findViewById<TextView>(R.id.tv_conexion_detalle)
        val circulo = vista.findViewById<View>(R.id.circulo_icono_conexion)
        val btnSeguir = vista.findViewById<MaterialButton>(R.id.btn_conexion_seguir)

        // Antes de iniciar sesión no se puede usar la app sin internet: el mensaje lo dice claro
        val antesDeEntrar = activity is MainActivity || activity is InicioSesion || activity is CrearCuenta ||
                FirebaseAuth.getInstance().currentUser == null
        if (antesDeEntrar) {
            tvDetalle.setText(R.string.sin_conexion_detalle_login)
            btnSeguir.setText(R.string.sin_conexion_cerrar)
        } else {
            tvDetalle.setText(R.string.sin_conexion_detalle)
            btnSeguir.setText(R.string.sin_conexion_seguir)
        }

        val d = AlertDialog.Builder(activity)
            .setView(vista)
            .setCancelable(true)
            .create()
        d.setOwnerActivity(activity)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.setOnCancelListener { avisoYaMostrado = true }

        vista.findViewById<MaterialButton>(R.id.btn_conexion_reintentar).setOnClickListener {
            if (hayInternetVerificado()) {
                alRecuperarConexion()
            } else {
                tvDetalle.setText(R.string.sin_conexion_sigue)
                circulo.animate().translationX(14f).setDuration(60).withEndAction {
                    circulo.animate().translationX(-14f).setDuration(60).withEndAction {
                        circulo.animate().translationX(0f).setDuration(60).start()
                    }.start()
                }.start()
            }
        }
        btnSeguir.setOnClickListener {
            avisoYaMostrado = true
            d.dismiss()
        }

        avisoYaMostrado = true
        dialogo = d
        d.show()
    }

    private fun mostrarConexionRestablecida(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        val raiz = activity.findViewById<View>(android.R.id.content) ?: return
        Snackbar.make(raiz, R.string.conexion_restablecida, 2000)
            .setBackgroundTint(ContextCompat.getColor(activity, R.color.primary_green))
            .setTextColor(ContextCompat.getColor(activity, R.color.white))
            .show()
    }
}
