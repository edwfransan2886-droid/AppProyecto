package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class InicioSesion extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnLoginSubmit;
    private FirebaseAuth mAuth;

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

        mAuth = FirebaseAuth.getInstance();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        
        findViewById(R.id.btn_footer_signup).setOnClickListener(v -> {
            startActivity(new Intent(InicioSesion.this, CrearCuenta.class));
        });

        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        btnLoginSubmit = findViewById(R.id.btn_login_submit);


        // Login action
        btnLoginSubmit.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString();

            boolean isValid = true;
            if (TextUtils.isEmpty(email)) {
                etEmail.setError("Ingresa tu correo electrónico");
                isValid = false;
            }
            if (TextUtils.isEmpty(password)) {
                etPassword.setError("Ingresa tu contraseña");
                isValid = false;
            }

            if (!isValid) {
                return;
            }

            // Disable button and show loading state
            btnLoginSubmit.setEnabled(false);

            mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            String uid = firebaseUser.getUid();
                            DatabaseReference userRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid);
                            userRef.addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot snapshot) {
                                    btnLoginSubmit.setEnabled(true);
                                    String userName = "Usuario";
                                    Usuario usuario = snapshot.getValue(Usuario.class);
                                    if (usuario != null && usuario.getNombre() != null) {
                                        userName = usuario.getNombre();
                                    }

                                    Intent intent = new Intent(InicioSesion.this, Inicio.class);
                                    intent.putExtra("USER_NAME", userName);
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                    startActivity(intent);
                                    finish();
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    btnLoginSubmit.setEnabled(true);
                                    // Even if DB read fails, proceed to Inicio with default name
                                    Intent intent = new Intent(InicioSesion.this, Inicio.class);
                                    intent.putExtra("USER_NAME", "Usuario");
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                    startActivity(intent);
                                    finish();
                                }
                            });
                        } else {
                            btnLoginSubmit.setEnabled(true);
                        }
                    } else {
                        btnLoginSubmit.setEnabled(true);
                        Exception exception = task.getException();
                        if (exception instanceof FirebaseAuthInvalidUserException) {
                            Snackbar.make(findViewById(R.id.main), "No encontramos una cuenta con este correo", Snackbar.LENGTH_LONG)
                                    .setAction("Crear cuenta", view -> {
                                        startActivity(new Intent(InicioSesion.this, CrearCuenta.class));
                                    })
                                    .setActionTextColor(ContextCompat.getColor(InicioSesion.this, R.color.light_green))
                                    .show();
                        } else if (exception instanceof FirebaseAuthInvalidCredentialsException) {
                            etPassword.setError("Contraseña incorrecta");
                        } else {
                            Toast.makeText(InicioSesion.this, "Ocurrió un error, intenta de nuevo", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
        });
    }
}
