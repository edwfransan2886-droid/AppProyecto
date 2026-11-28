package com.example.appproyecto;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        // Copia de los datos en el teléfono: la app funciona sin internet con lo último guardado
        // y lo que se cambie sin conexión se sube solo cuando vuelve.
        try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        } catch (Exception ignored) {
            // Ya estaba activado
        }
        FirebaseAuth.getInstance().addAuthStateListener(auth -> {
            FirebaseUser user = auth.getCurrentUser();
            if (user != null) {
                FirebaseDatabase.getInstance().getReference("usuarios").child(user.getUid()).keepSynced(true);
            }
        });

        // Ventana "¡Ups! Sin conexión" en toda la app
        AvisoConexion.iniciar(this);

        SharedPreferences prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
        if (prefs.contains("modo_oscuro")) {
            boolean modoOscuro = prefs.getBoolean("modo_oscuro", false);
            AppCompatDelegate.setDefaultNightMode(modoOscuro ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        }
    }
}
