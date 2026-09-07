package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class InicioSesion extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_inicio_sesion);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        
        findViewById(R.id.btn_footer_signup).setOnClickListener(v -> {
            startActivity(new Intent(InicioSesion.this, CrearCuenta.class));
        });

        // Login action
        findViewById(R.id.btn_login_submit).setOnClickListener(v -> {
            Intent intent = new Intent(InicioSesion.this, Inicio.class);
            intent.putExtra("USER_NAME", "Ana"); // Placeholder for now
            startActivity(intent);
        });
    }
}