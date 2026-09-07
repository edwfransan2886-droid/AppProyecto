package com.example.appproyecto;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class CrearCuenta extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_crear_cuenta);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_footer_login).setOnClickListener(v -> finish());

        // Register action
        findViewById(R.id.btn_register_submit).setOnClickListener(v -> {
            EditText etName = findViewById(R.id.et_name);
            String name = etName.getText().toString();
            Intent intent = new Intent(CrearCuenta.this, Inicio.class);
            intent.putExtra("USER_NAME", name);
            startActivity(intent);
        });

        configurarTerminosEstilizados();
    }

    private void configurarTerminosEstilizados() {
        TextView tvTerms = findViewById(R.id.tv_terms);
        String termsText = getString(R.string.terms_full_text);
        SpannableString ssTerms = new SpannableString(termsText);
        
        int greenColor = Color.parseColor("#2D8A45");
        
        // "Términos de servicio"
        String termsLink = "Términos de servicio";
        int startTerms = termsText.indexOf(termsLink);
        if (startTerms != -1) {
            int endTerms = startTerms + termsLink.length();
            ssTerms.setSpan(new ForegroundColorSpan(greenColor), startTerms, endTerms, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssTerms.setSpan(new StyleSpan(Typeface.BOLD), startTerms, endTerms, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        
        // "Política de privacidad"
        String privacyLink = "Política de privacidad";
        int startPrivacy = termsText.indexOf(privacyLink);
        if (startPrivacy != -1) {
            int endPrivacy = startPrivacy + privacyLink.length();
            ssTerms.setSpan(new ForegroundColorSpan(greenColor), startPrivacy, endPrivacy, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssTerms.setSpan(new StyleSpan(Typeface.BOLD), startPrivacy, endPrivacy, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        
        tvTerms.setText(ssTerms);
    }
}