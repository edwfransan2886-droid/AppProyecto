package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class Recetas extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_recetas);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, systemBars.bottom);
            return insets;
        });

        setupBottomNav();
    }

    private void setupBottomNav() {
        findViewById(R.id.btn_nav_inicio).setOnClickListener(v -> {
            startActivity(new Intent(this, Inicio.class));
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_nevera).setOnClickListener(v -> {
            startActivity(new Intent(this, Nevera.class));
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_recetas).setOnClickListener(v -> {
            // Already here
        });

        findViewById(R.id.btn_nav_perfil).setOnClickListener(v -> {
            startActivity(new Intent(this, Perfil.class));
            overridePendingTransition(0, 0);
        });
    }
}