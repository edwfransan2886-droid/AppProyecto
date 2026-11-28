package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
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
    private CheckBox cbRecordarme;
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
        cbRecordarme = findViewById(R.id.cb_recordarme);
        if (cbRecordarme != null) cbRecordarme.setChecked(VerificacionCorreo.debeRecordar(this));

        View tvOlvide = findViewById(R.id.tv_olvide_contrasena);
        if (tvOlvide != null) tvOlvide.setOnClickListener(v -> abrirDialogoRecuperar());

        View btnGoogle = findViewById(R.id.btn_google);
        if (btnGoogle != null) btnGoogle.setOnClickListener(v -> {
            btnGoogle.setEnabled(false);
            GoogleAuthHelper.iniciar(this, new GoogleAuthHelper.Callback() {
                @Override
                public void onExito(@NonNull FirebaseUser user) {
                    btnGoogle.setEnabled(true);
                    VerificacionCorreo.guardarRecordar(InicioSesion.this, cbRecordarme != null && cbRecordarme.isChecked());
                    abrirInicio();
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

            // Sin internet no se puede iniciar sesión: aviso claro en vez de un error genérico
            if (!AvisoConexion.hayInternetVerificado()) {
                AvisoConexion.mostrarSinConexion(InicioSesion.this);
                return;
            }

            // Disable button and show loading state
            btnLoginSubmit.setEnabled(false);

            mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        // Cuentas nuevas: deben confirmar su correo antes de entrar
                        if (VerificacionCorreo.requiereVerificacion(firebaseUser)) {
                            btnLoginSubmit.setEnabled(true);
                            mostrarDialogoVerificarCorreo(firebaseUser);
                            return;
                        }
                        VerificacionCorreo.guardarRecordar(InicioSesion.this, cbRecordarme != null && cbRecordarme.isChecked());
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
                                    .setActionTextColor(ContextCompat.getColor(InicioSesion.this, R.color.verde_claro_fijo))
                                    .show();
                        } else if (exception instanceof FirebaseAuthInvalidCredentialsException) {
                            etPassword.setError("Contraseña incorrecta");
                        } else if (exception instanceof FirebaseNetworkException) {
                            // La conexión se cayó durante el intento
                            AvisoConexion.mostrarSinConexion(InicioSesion.this);
                        } else {
                            Toast.makeText(InicioSesion.this, "Ocurrió un error, intenta de nuevo", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
        });
    }
    /** Abre Inicio (después de entrar con Google). */
    private void abrirInicio() {
        Intent intent = new Intent(InicioSesion.this, Inicio.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /** La cuenta existe pero el correo no se ha confirmado: no deja entrar y ofrece reenviar el enlace. */
    private void mostrarDialogoVerificarCorreo(FirebaseUser user) {
        String correo = VerificacionCorreo.ocultarCorreo(user.getEmail());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.verifica_titulo)
                .setMessage(getString(R.string.verifica_pendiente, correo))
                .setCancelable(false)
                .setPositiveButton(R.string.entendido, (d, w) -> mAuth.signOut())
                .setNegativeButton(R.string.reenviar_correo, (d, w) ->
                        user.sendEmailVerification().addOnCompleteListener(t -> {
                            mAuth.signOut();
                            Snackbar.make(findViewById(R.id.main),
                                    t.isSuccessful() ? getString(R.string.correo_reenviado) : getString(R.string.enlace_error),
                                    Snackbar.LENGTH_LONG).show();
                        }))
                .show();
    }

    /** ¿Olvidaste tu contraseña? Envía el enlace oficial de Firebase para crear una nueva. */
    private void abrirDialogoRecuperar() {
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        TextInputLayout til = new TextInputLayout(this);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.setHint(getString(R.string.label_email));
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        et.setText(etEmail.getText());
        til.addView(et);
        android.widget.FrameLayout marco = new android.widget.FrameLayout(this);
        marco.setPadding(pad, pad / 2, pad, 0);
        marco.addView(til);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.recuperar_titulo)
                .setMessage(R.string.recuperar_mensaje)
                .setView(marco)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.enviar_enlace, (d, w) -> {
                    String correo = et.getText() != null ? et.getText().toString().trim() : "";
                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
                        Snackbar.make(findViewById(R.id.main), R.string.correo_invalido_firebase, Snackbar.LENGTH_LONG).show();
                        return;
                    }
                    if (!AvisoConexion.hayInternetVerificado()) {
                        AvisoConexion.mostrarSinConexion(InicioSesion.this);
                        return;
                    }
                    mAuth.setLanguageCode("es");
                    mAuth.sendPasswordResetEmail(correo).addOnCompleteListener(t -> {
                        if (t.getException() instanceof FirebaseNetworkException) {
                            AvisoConexion.mostrarSinConexion(InicioSesion.this);
                        } else {
                            // Por seguridad no se revela si el correo está registrado o no
                            Snackbar.make(findViewById(R.id.main), R.string.recuperar_enviado, Snackbar.LENGTH_LONG).show();
                        }
                    });
                })
                .show();
    }
}
