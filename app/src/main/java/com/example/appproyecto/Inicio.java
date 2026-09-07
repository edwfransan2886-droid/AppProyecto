package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class Inicio extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_inicio);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, systemBars.bottom);
            return insets;
        });

        setupHeader();
        setupBottomNav();
    }

    private void setupHeader() {
        TextView tvDate = findViewById(R.id.tv_date);
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, d MMMM", new Locale("es", "ES"));
        String currentDate = sdf.format(new Date());
        currentDate = currentDate.substring(0, 1).toUpperCase() + currentDate.substring(1);
        tvDate.setText(currentDate);

        TextView tvGreeting = findViewById(R.id.tv_greeting);
        String userName = getIntent().getStringExtra("USER_NAME");
        if (userName == null || userName.isEmpty()) {
            userName = "Ana";
        }
        tvGreeting.setText(getString(R.string.greeting_hola, userName));
    }

    private void setupBottomNav() {
        findViewById(R.id.btn_nav_inicio).setOnClickListener(v -> {
            // Already here
        });

        findViewById(R.id.btn_nav_nevera).setOnClickListener(v -> {
            startActivity(new Intent(this, Nevera.class));
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_recetas).setOnClickListener(v -> {
            startActivity(new Intent(this, Recetas.class));
            overridePendingTransition(0, 0);
        });

        findViewById(R.id.btn_nav_perfil).setOnClickListener(v -> {
            startActivity(new Intent(this, Perfil.class));
            overridePendingTransition(0, 0);
        });
    }
}