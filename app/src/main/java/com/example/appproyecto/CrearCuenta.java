package com.example.appproyecto;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class CrearCuenta extends AppCompatActivity {

    private TextInputLayout tilName, tilEmail, tilPassword, tilConfirmPassword;
    private EditText etName, etEmail, etPassword, etConfirmPassword;
    private View btnRegisterSubmit;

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

        tilName = findViewById(R.id.til_name);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilConfirmPassword = findViewById(R.id.til_confirm_password);

        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);
        btnRegisterSubmit = findViewById(R.id.btn_register_submit);

        setupErrorClearing(etName, tilName);
        setupErrorClearing(etEmail, tilEmail);
        setupErrorClearing(etPassword, tilPassword);
        setupErrorClearing(etConfirmPassword, tilConfirmPassword);

        // Register action
        if (btnRegisterSubmit != null) {
            btnRegisterSubmit.setOnClickListener(v -> {
                Log.d("DEBUG_REGISTRO", "Botón presionado");

                String name = etName != null ? etName.getText().toString().trim() : "";
                String email = etEmail != null ? etEmail.getText().toString().trim() : "";
                String password = etPassword != null ? etPassword.getText().toString() : "";
                String confirmPassword = etConfirmPassword != null ? etConfirmPassword.getText().toString() : "";

                boolean isValid = true;

                if (TextUtils.isEmpty(name)) {
                    if (tilName != null) tilName.setError("Ingresa tu nombre");
                    isValid = false;
                }

                if (TextUtils.isEmpty(email)) {
                    if (tilEmail != null) tilEmail.setError("Ingresa tu correo electrónico");
                    isValid = false;
                } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    if (tilEmail != null) tilEmail.setError("Correo electrónico inválido");
                    isValid = false;
                }

                if (TextUtils.isEmpty(password)) {
                    if (tilPassword != null) tilPassword.setError("Ingresa tu contraseña");
                    isValid = false;
                } else if (password.length() < 8) {
                    if (tilPassword != null) tilPassword.setError("La contraseña debe tener al menos 8 caracteres");
                    isValid = false;
                }

                if (TextUtils.isEmpty(confirmPassword)) {
                    if (tilConfirmPassword != null) tilConfirmPassword.setError("Confirma tu contraseña");
                    isValid = false;
                } else if (!password.equals(confirmPassword)) {
                    if (tilConfirmPassword != null) tilConfirmPassword.setError("Las contraseñas no coinciden");
                    isValid = false;
                }

                if (!isValid) {
                    return;
                }

                v.setEnabled(false);

                Log.d("DEBUG_REGISTRO", "Intentando crear usuario: " + email);

                FirebaseAuth mAuth = FirebaseAuth.getInstance();
                mAuth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        Log.d("DEBUG_REGISTRO", "Auth completó. Exitoso: " + task.isSuccessful() + (task.getException() != null ? " Error: " + task.getException().getMessage() : ""));
                        if (task.isSuccessful()) {
                            FirebaseUser firebaseUser = mAuth.getCurrentUser();
                            if (firebaseUser != null) {
                                String uid = firebaseUser.getUid();
                                Usuario nuevoUsuario = new Usuario(uid, name, email);

                                DatabaseReference mDatabase = FirebaseDatabase.getInstance().getReference();
                                mDatabase.child("usuarios").child(uid).setValue(nuevoUsuario)
                                    .addOnCompleteListener(dbTask -> {
                                        Log.d("DEBUG_REGISTUP", "Database completó. Exitoso: " + dbTask.isSuccessful() + (dbTask.getException() != null ? " Error: " + dbTask.getException().getMessage() : ""));
                                        if (dbTask.isSuccessful()) {
                                            Toast.makeText(CrearCuenta.this, "Cuenta creada correctamente. Inicia sesión.", Toast.LENGTH_SHORT).show();
                                            Intent intent = new Intent(CrearCuenta.this, InicioSesion.class);
                                            startActivity(intent);
                                            finish();
                                        } else {
                                            v.setEnabled(true);
                                            String errorMsg = dbTask.getException() != null ? dbTask.getException().getMessage() : "Error al guardar datos";
                                            Toast.makeText(CrearCuenta.this, "Error base de datos: " + errorMsg, Toast.LENGTH_LONG).show();
                                        }
                                    });
                            }
                        } else {
                            v.setEnabled(true);
                            String errorMsg = task.getException() != null ? task.getException().getMessage() : "Error en la autenticación";
                            Toast.makeText(CrearCuenta.this, "Error de registro: " + errorMsg, Toast.LENGTH_LONG).show();
                        }
                    });
            });
        }

        configurarTerminosEstilizados();
    }

    private void setupErrorClearing(EditText editText, TextInputLayout inputLayout) {
        if (editText == null || inputLayout == null) return;
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                inputLayout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void configurarTerminosEstilizados() {
        TextView tvTerms = findViewById(R.id.tv_terms);
        if (tvTerms == null) return;
        String termsText = getString(R.string.terms_full_text);
        SpannableString ssTerms = new SpannableString(termsText);

        int greenColor = Color.parseColor("#2A8241");

        String termsLink = "Términos de servicio";
        int startTerms = termsText.indexOf(termsLink);
        if (startTerms != -1) {
            int endTerms = startTerms + termsLink.length();
            ssTerms.setSpan(new ForegroundColorSpan(greenColor), startTerms, endTerms, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssTerms.setSpan(new StyleSpan(Typeface.BOLD), startTerms, endTerms, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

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
