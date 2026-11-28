package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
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

        // Continuar con Google
        View btnGoogle = findViewById(R.id.btn_google);
        if (btnGoogle != null) btnGoogle.setOnClickListener(v -> {
            btnGoogle.setEnabled(false);
            GoogleAuthHelper.iniciar(this, new GoogleAuthHelper.Callback() {
                @Override
                public void onExito(@NonNull FirebaseUser user) {
                    btnGoogle.setEnabled(true);
                    Intent intent = new Intent(CrearCuenta.this, Inicio.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                }

                @Override
                public void onError(@NonNull String mensaje) {
                    btnGoogle.setEnabled(true);
                    Snackbar.make(findViewById(R.id.main), mensaje, Snackbar.LENGTH_LONG).show();
                }

                @Override
                public void onCancelado() {
                    btnGoogle.setEnabled(true);
                }
            });
        });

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

                // Sin internet no se puede crear la cuenta: aviso claro en vez de un error técnico
                if (!AvisoConexion.hayInternetVerificado()) {
                    AvisoConexion.mostrarSinConexion(CrearCuenta.this);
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
                                            // Se envía el enlace de verificación: solo los correos reales pueden activar la cuenta
                                            mAuth.setLanguageCode("es");
                                            firebaseUser.sendEmailVerification().addOnCompleteListener(vTask -> {
                                                mAuth.signOut();
                                                mostrarDialogoCuentaCreada(email);
                                            });
                                        } else {
                                            v.setEnabled(true);
                                            String errorMsg = dbTask.getException() != null ? dbTask.getException().getMessage() : "Error al guardar datos";
                                            Toast.makeText(CrearCuenta.this, "Error base de datos: " + errorMsg, Toast.LENGTH_LONG).show();
                                        }
                                    });
                            }
                        } else if (task.getException() instanceof FirebaseNetworkException) {
                            v.setEnabled(true);
                            AvisoConexion.mostrarSinConexion(CrearCuenta.this);
                        } else if (task.getException() instanceof FirebaseAuthUserCollisionException) {
                            v.setEnabled(true);
                            if (tilEmail != null) tilEmail.setError(getString(R.string.correo_ya_registrado));
                        } else if (task.getException() instanceof FirebaseAuthInvalidCredentialsException) {
                            v.setEnabled(true);
                            if (tilEmail != null) tilEmail.setError(getString(R.string.correo_invalido_firebase));
                        } else {
                            v.setEnabled(true);
                            String errorMsg = task.getException() != null ? task.getException().getMessage() : "Error en la autenticación";
                            Toast.makeText(CrearCuenta.this, "Error de registro: " + errorMsg, Toast.LENGTH_LONG).show();
                        }
                    });
            });
        }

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
    /** Cuenta creada: hay que abrir el enlace del correo antes de poder entrar. */
    private void mostrarDialogoCuentaCreada(String email) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.verifica_titulo)
                .setMessage(getString(R.string.verifica_cuenta_creada, VerificacionCorreo.ocultarCorreo(email)))
                .setCancelable(false)
                .setPositiveButton(R.string.entendido, (d, w) -> {
                    Intent intent = new Intent(CrearCuenta.this, InicioSesion.class);
                    startActivity(intent);
                    finish();
                })
                .show();
    }
}
