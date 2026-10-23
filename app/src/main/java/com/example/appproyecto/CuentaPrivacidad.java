package com.example.appproyecto;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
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
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class CuentaPrivacidad extends AppCompatActivity {

    private TextView tvCurrentName, tvCurrentEmail;
    private View rowEditName, rowChangePassword, btnClearData, btnDeleteAccount;
    private DatabaseReference userRef;
    private ValueEventListener userListener;
    private String currentName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_cuenta_privacidad);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        cargarDatosUsuario();
    }

    private void initViews() {
        findViewById(R.id.btn_back_cuenta_privacidad).setOnClickListener(v -> finish());

        tvCurrentName = findViewById(R.id.tv_current_name);
        tvCurrentEmail = findViewById(R.id.tv_current_email);

        rowEditName = findViewById(R.id.row_edit_name);
        rowChangePassword = findViewById(R.id.row_change_password);
        btnClearData = findViewById(R.id.btn_clear_data);
        btnDeleteAccount = findViewById(R.id.btn_delete_account);

        if (rowEditName != null) rowEditName.setOnClickListener(v -> abrirDialogoEditarNombre());
        if (rowChangePassword != null) rowChangePassword.setOnClickListener(v -> abrirDialogoCambiarPassword());
        if (btnClearData != null) btnClearData.setOnClickListener(v -> confirmarBorrarDatos());
        if (btnDeleteAccount != null) btnDeleteAccount.setOnClickListener(v -> confirmarEliminarCuentaPaso1());
    }

    private void cargarDatosUsuario() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        if (tvCurrentEmail != null) {
            tvCurrentEmail.setText(user.getEmail() != null ? user.getEmail() : "");
        }

        String uid = user.getUid();
        userRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nombre");
        userListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String nombre = snapshot.getValue(String.class);
                if (nombre == null || nombre.trim().isEmpty()) {
                    nombre = user.getEmail() != null ? user.getEmail().split("@")[0] : "Usuario";
                }
                currentName = nombre;
                if (tvCurrentName != null) {
                    tvCurrentName.setText(nombre);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        userRef.addValueEventListener(userListener);
    }

    private void abrirDialogoEditarNombre() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setBoxCornerRadii(24, 24, 24, 24);
        inputLayout.setHint(getString(R.string.label_name));

        int paddingPx = (int) (16 * getResources().getDisplayMetrics().density);
        inputLayout.setPadding(paddingPx, paddingPx / 2, paddingPx, 0);

        TextInputEditText editText = new TextInputEditText(inputLayout.getContext());
        editText.setText(currentName);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        inputLayout.addView(editText);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Editar nombre")
                .setView(inputLayout)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String nuevoNombre = editText.getText() != null ? editText.getText().toString().trim() : "";
                    if (nuevoNombre.isEmpty()) {
                        Snackbar.make(findViewById(R.id.main), "El nombre no puede estar vacío", Snackbar.LENGTH_SHORT).show();
                        return;
                    }
                    String uid = user.getUid();
                    FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nombre")
                            .setValue(nuevoNombre)
                            .addOnSuccessListener(aVoid -> Snackbar.make(findViewById(R.id.main), getString(R.string.snack_name_updated), Snackbar.LENGTH_SHORT).show())
                            .addOnFailureListener(e -> Snackbar.make(findViewById(R.id.main), "Error al actualizar nombre", Snackbar.LENGTH_SHORT).show());
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void abrirDialogoCambiarPassword() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        boolean isGoogleUser = false;
        for (UserInfo profile : user.getProviderData()) {
            if ("google.com".equals(profile.getProviderId())) {
                isGoogleUser = true;
                break;
            }
        }

        if (isGoogleUser) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Cambiar contraseña")
                    .setMessage(R.string.google_password_notice)
                    .setPositiveButton(R.string.btn_accept, null)
                    .show();
            return;
        }

        int paddingPx = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(paddingPx, paddingPx / 2, paddingPx, 0);

        TextInputLayout currentLayout = new TextInputLayout(this);
        currentLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        currentLayout.setBoxCornerRadii(24, 24, 24, 24);
        currentLayout.setHint(getString(R.string.label_current_password));
        currentLayout.setPasswordVisibilityToggleEnabled(true);

        TextInputEditText currentEdit = new TextInputEditText(currentLayout.getContext());
        currentEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        currentLayout.addView(currentEdit);

        TextInputLayout newLayout = new TextInputLayout(this);
        newLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        newLayout.setBoxCornerRadii(24, 24, 24, 24);
        newLayout.setHint(getString(R.string.label_new_password));
        newLayout.setHelperText(getString(R.string.hint_password_min));
        newLayout.setPasswordVisibilityToggleEnabled(true);
        newLayout.setPadding(0, paddingPx / 2, 0, 0);

        TextInputEditText newEdit = new TextInputEditText(newLayout.getContext());
        newEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        newLayout.addView(newEdit);

        layout.addView(currentLayout);
        layout.addView(newLayout);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.change_password_title)
                .setView(layout)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String currentPass = currentEdit.getText() != null ? currentEdit.getText().toString().trim() : "";
                    String newPass = newEdit.getText() != null ? newEdit.getText().toString().trim() : "";

                    if (currentPass.isEmpty()) {
                        Snackbar.make(findViewById(R.id.main), "Ingresa tu contraseña actual", Snackbar.LENGTH_SHORT).show();
                        return;
                    }
                    if (newPass.length() < 8) {
                        Snackbar.make(findViewById(R.id.main), "La nueva contraseña debe tener al menos 8 caracteres", Snackbar.LENGTH_SHORT).show();
                        return;
                    }

                    if (user.getEmail() == null) return;
                    AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPass);
                    user.reauthenticate(credential).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            user.updatePassword(newPass).addOnCompleteListener(task2 -> {
                                if (task2.isSuccessful()) {
                                    Snackbar.make(findViewById(R.id.main), getString(R.string.snack_password_updated), Snackbar.LENGTH_SHORT).show();
                                } else {
                                    String msg = task2.getException() != null ? task2.getException().getMessage() : "Error al actualizar contraseña";
                                    Snackbar.make(findViewById(R.id.main), msg, Snackbar.LENGTH_SHORT).show();
                                }
                            });
                        } else {
                            Snackbar.make(findViewById(R.id.main), "La contraseña actual es incorrecta", Snackbar.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void confirmarBorrarDatos() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.clear_data_title)
                .setMessage(R.string.dialog_clear_data_msg)
                .setPositiveButton("Borrar datos", (dialog, which) -> {
                    String uid = user.getUid();
                    DatabaseReference userRoot = FirebaseDatabase.getInstance().getReference("usuarios").child(uid);
                    userRoot.child("nevera").removeValue();
                    userRoot.child("planes").removeValue();
                    userRoot.child("favoritos").removeValue();
                    userRoot.child("lista_compras").removeValue();
                    userRoot.child("recetas_ia").removeValue();

                    Snackbar.make(findViewById(R.id.main), getString(R.string.snack_data_cleared), Snackbar.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void confirmarEliminarCuentaPaso1() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_account_title)
                .setMessage(R.string.dialog_delete_acc_msg1)
                .setPositiveButton("Continuar", (dialog, which) -> confirmarEliminarCuentaPaso2())
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void confirmarEliminarCuentaPaso2() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        new MaterialAlertDialogBuilder(this)
                .setTitle("Confirmación final")
                .setMessage(R.string.dialog_delete_acc_msg2)
                .setPositiveButton("Eliminar definitivamente", (dialog, which) -> {
                    String uid = user.getUid();
                    FirebaseDatabase.getInstance().getReference("usuarios").child(uid).removeValue();
                    user.delete().addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(CuentaPrivacidad.this, R.string.snack_account_deleted, Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(CuentaPrivacidad.this, MainActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } else {
                            String errorMsg = task.getException() != null ? task.getException().getMessage() : "Error al eliminar la cuenta";
                            Snackbar.make(findViewById(R.id.main), errorMsg, Snackbar.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (userRef != null && userListener != null) {
            userRef.removeEventListener(userListener);
        }
    }
}
