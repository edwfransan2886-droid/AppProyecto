package com.example.appproyecto;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class Notificaciones extends AppCompatActivity {

    private SwitchMaterial switchExpiry, switchPlan;
    private SharedPreferences prefs;

    private ActivityResultLauncher<String> requestPermissionLauncher;
    private int pendingSwitchType = 0; // 1 = Expiry, 2 = Plan

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_notificaciones);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initPermissionLauncher();
        initViews();
    }

    private void initPermissionLauncher() {
        requestPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        activarNotificacionPending();
                    } else {
                        desactivarNotificacionPending();
                        new MaterialAlertDialogBuilder(this)
                                .setTitle(R.string.notif_perm_denied_title)
                                .setMessage(R.string.notif_perm_denied_msg)
                                .setPositiveButton(R.string.btn_accept, null)
                                .show();
                    }
                }
        );
    }

    private void activarNotificacionPending() {
        if (pendingSwitchType == 1) {
            if (switchExpiry != null) switchExpiry.setChecked(true);
            prefs.edit().putBoolean("notif_expiry", true).apply();
            NotificationScheduler.programarAlimentosVencer(this);
        } else if (pendingSwitchType == 2) {
            if (switchPlan != null) switchPlan.setChecked(true);
            prefs.edit().putBoolean("notif_plan", true).apply();
            NotificationScheduler.programarPlanDia(this);
        }
        Snackbar.make(findViewById(R.id.main), "Notificación activada", Snackbar.LENGTH_SHORT).show();
    }

    private void desactivarNotificacionPending() {
        if (pendingSwitchType == 1) {
            if (switchExpiry != null) switchExpiry.setChecked(false);
            prefs.edit().putBoolean("notif_expiry", false).apply();
            NotificationScheduler.cancelarAlimentosVencer(this);
        } else if (pendingSwitchType == 2) {
            if (switchPlan != null) switchPlan.setChecked(false);
            prefs.edit().putBoolean("notif_plan", false).apply();
            NotificationScheduler.cancelarPlanDia(this);
        }
    }

    private void initViews() {
        findViewById(R.id.btn_back_notificaciones).setOnClickListener(v -> finish());

        switchExpiry = findViewById(R.id.switch_expiry);
        switchPlan = findViewById(R.id.switch_plan);

        prefs = getSharedPreferences("notif_prefs", MODE_PRIVATE);

        if (switchExpiry != null) {
            switchExpiry.setChecked(prefs.getBoolean("notif_expiry", false));
            switchExpiry.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    pendingSwitchType = 1;
                    validarYActivarNotificacion();
                } else {
                    prefs.edit().putBoolean("notif_expiry", false).apply();
                    NotificationScheduler.cancelarAlimentosVencer(this);
                    Snackbar.make(findViewById(R.id.main), "Notificación desactivada", Snackbar.LENGTH_SHORT).show();
                }
            });
        }

        if (switchPlan != null) {
            switchPlan.setChecked(prefs.getBoolean("notif_plan", false));
            switchPlan.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    pendingSwitchType = 2;
                    validarYActivarNotificacion();
                } else {
                    prefs.edit().putBoolean("notif_plan", false).apply();
                    NotificationScheduler.cancelarPlanDia(this);
                    Snackbar.make(findViewById(R.id.main), "Notificación desactivada", Snackbar.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void validarYActivarNotificacion() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            if (pendingSwitchType == 1 && switchExpiry != null) switchExpiry.setChecked(false);
            if (pendingSwitchType == 2 && switchPlan != null) switchPlan.setChecked(false);
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            activarNotificacionPending();
        }
    }
}
