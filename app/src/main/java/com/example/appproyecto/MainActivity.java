package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            // No padding on root to allow background image to be edge-to-edge
            return insets;
        });

        findViewById(R.id.btn_login).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, InicioSesion.class));
        });

        findViewById(R.id.btn_signup).setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, CrearCuenta.class));
        });
    }
}