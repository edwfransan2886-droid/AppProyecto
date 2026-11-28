package com.example.appproyecto

import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.launch

/**
 * "Continuar con Google": abre el selector de cuentas de Google del teléfono,
 * inicia sesión en Firebase y, si es la primera vez, crea el perfil del usuario.
 */
object GoogleAuthHelper {

    private const val TAG = "GoogleAuth"

    interface Callback {
        fun onExito(user: FirebaseUser)
        fun onError(mensaje: String)
        fun onCancelado()
    }

    @JvmStatic
    fun iniciar(activity: AppCompatActivity, callback: Callback) {
        if (!AvisoConexion.hayInternetVerificado()) {
            AvisoConexion.mostrarSinConexion(activity)
            callback.onCancelado()
            return
        }

        // El ID web lo genera el plugin de Google a partir de google-services.json
        val idRes = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        if (idRes == 0) {
            callback.onError(activity.getString(R.string.google_no_configurado))
            return
        }

        val opcionGoogle = GetSignInWithGoogleOption.Builder(activity.getString(idRes)).build()
        val solicitud = GetCredentialRequest.Builder()
            .addCredentialOption(opcionGoogle)
            .build()

        activity.lifecycleScope.launch {
            try {
                val resultado = CredentialManager.create(activity).getCredential(activity, solicitud)
                val credencial = resultado.credential
                if (credencial is CustomCredential &&
                    credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val google = GoogleIdTokenCredential.createFrom(credencial.data)
                    val firebaseCred = GoogleAuthProvider.getCredential(google.idToken, null)
                    FirebaseAuth.getInstance().signInWithCredential(firebaseCred)
                        .addOnCompleteListener(activity) { tarea ->
                            val user = tarea.result?.user
                            if (tarea.isSuccessful && user != null) {
                                asegurarPerfil(user, google.displayName) { callback.onExito(user) }
                            } else {
                                Log.e(TAG, "Firebase rechazó la credencial", tarea.exception)
                                callback.onError(activity.getString(R.string.google_error))
                            }
                        }
                } else {
                    callback.onError(activity.getString(R.string.google_error))
                }
            } catch (e: GetCredentialCancellationException) {
                callback.onCancelado()
            } catch (e: NoCredentialException) {
                callback.onError(activity.getString(R.string.google_sin_cuentas))
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Error del selector de cuentas", e)
                callback.onError(activity.getString(R.string.google_error))
            } catch (e: Exception) {
                Log.e(TAG, "Error inesperado", e)
                callback.onError(activity.getString(R.string.google_error))
            }
        }
    }

    /** Si el usuario entra con Google por primera vez, se guarda su perfil (nombre y correo). */
    private fun asegurarPerfil(user: FirebaseUser, nombreGoogle: String?, alTerminar: () -> Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("usuarios").child(user.uid)
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.child("nombre").exists()) {
                    val nombre = nombreGoogle ?: user.displayName ?: "Usuario"
                    ref.child("uid").setValue(user.uid)
                    ref.child("nombre").setValue(nombre)
                    ref.child("email").setValue(user.email ?: "")
                }
                alTerminar()
            }

            override fun onCancelled(error: DatabaseError) {
                alTerminar()
            }
        })
    }
}
