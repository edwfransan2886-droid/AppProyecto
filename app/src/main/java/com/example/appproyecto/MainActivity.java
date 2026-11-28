package com.example.appproyecto;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.splashscreen.SplashScreenViewProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    // Tiempo mínimo del splash para que la animación del logo alcance a terminar
    private static final long DURACION_SPLASH_MS = 1400;

    // "Recordarme": si estaba marcado y la sesión sigue abierta, se entra directo a Inicio
    private boolean irDirectoAInicio = false;
    private boolean yaNavego = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        com.google.firebase.auth.FirebaseUser usuarioActual = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        irDirectoAInicio = usuarioActual != null
                && VerificacionCorreo.debeRecordar(this)
                && !VerificacionCorreo.requiereVerificacion(usuarioActual);

        // Splash screen: debe instalarse ANTES de super.onCreate()
        SplashScreen splashScreen = SplashScreen.installSplashScreen(this);
        final long inicioSplash = SystemClock.uptimeMillis();
        splashScreen.setKeepOnScreenCondition(
                () -> SystemClock.uptimeMillis() - inicioSplash < DURACION_SPLASH_MS);

        // Salida: el logo se queda igual y debajo aparece el nombre letra por letra;
        // luego todo se desvanece hacia la pantalla de bienvenida
        splashScreen.setOnExitAnimationListener(splashView -> {
            View vistaSplash = splashView.getView();
            View icono = splashView.getIconView();
            if (!(vistaSplash instanceof ViewGroup) || icono == null) {
                salirDelSplash(splashView, icono);
                return;
            }
            mostrarNombreLetraPorLetra((ViewGroup) vistaSplash, icono,
                    () -> salirDelSplash(splashView, icono));
        });

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            // No padding on root to allow background image to be edge-to-edge
            return insets;
        });

        // Respaldo por si la animación de salida no se ejecuta (por ejemplo al recrear la pantalla)
        if (irDirectoAInicio) {
            findViewById(R.id.main).postDelayed(this::abrirInicioRecordado, 6000);
        }

        findViewById(R.id.btn_login).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, InicioSesion.class));
        });

        findViewById(R.id.btn_signup).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, CrearCuenta.class));
        });
    }
    /** Desvanece la pantalla de carga (igual que antes: el logo crece y se desvanece). */
    private void salirDelSplash(SplashScreenViewProvider splashView, View icono) {
        if (irDirectoAInicio) {
            // Sesión recordada: de la pantalla de carga se pasa directo a Inicio
            abrirInicioRecordado();
            splashView.getView().animate().alpha(0f).setDuration(300).withEndAction(splashView::remove).start();
            return;
        }
        if (icono != null) {
            icono.animate().scaleX(1.6f).scaleY(1.6f).alpha(0f).setDuration(450).start();
        }
        splashView.getView().animate()
                .alpha(0f)
                .setDuration(450)
                .withEndAction(splashView::remove)
                .start();
    }

    /** Escribe el nombre de la app debajo del logo, cada letra salta una tras otra (opción B). */
    private void mostrarNombreLetraPorLetra(ViewGroup contenedor, View icono, Runnable alTerminar) {
        float dp = getResources().getDisplayMetrics().density;
        String nombre = getString(R.string.nombre_app_splash);

        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        contenedor.addView(fila, lp);

        List<TextView> letras = new ArrayList<>();
        for (int i = 0; i < nombre.length(); i++) {
            TextView tv = new TextView(this);
            char c = nombre.charAt(i);
            tv.setText(c == ' ' ? "\u00A0" : String.valueOf(c));
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            tv.setAlpha(0f);
            tv.setTranslationY(16 * dp);
            tv.setScaleX(0.6f);
            tv.setScaleY(0.6f);
            fila.addView(tv);
            letras.add(tv);
        }

        // Ubicar la fila justo debajo del círculo blanco, sin mover el logo
        contenedor.post(() -> {
            int[] posIcono = new int[2];
            int[] posContenedor = new int[2];
            icono.getLocationOnScreen(posIcono);
            contenedor.getLocationOnScreen(posContenedor);
            float centroY = posIcono[1] - posContenedor[1] + icono.getHeight() / 2f;
            // El círculo del logo ocupa 68 de los 108 puntos del dibujo (radio 34)
            float radioCirculo = icono.getHeight() * 34f / 108f;
            fila.setTranslationY(centroY + radioCirculo + 46 * dp);

            long retraso = 120;
            for (TextView tv : letras) {
                tv.animate()
                        .alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                        .setStartDelay(retraso)
                        .setDuration(350)
                        .setInterpolator(new OvershootInterpolator(2.2f))
                        .start();
                retraso += 60;
            }
            // Se deja ver el nombre completo un momento antes de salir
            contenedor.postDelayed(alTerminar, retraso + 350 + 450);
        });
    }
    private void abrirInicioRecordado() {
        if (yaNavego || isFinishing()) return;
        yaNavego = true;
        Intent intent = new Intent(MainActivity.this, Inicio.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
