package com.example.appproyecto;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class AlimentosVencerWorker extends Worker {

    public AlimentosVencerWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return Result.success();

        String uid = user.getUid();
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("nevera");

        try {
            DataSnapshot snapshot = Tasks.await(ref.get());
            if (snapshot.exists() && snapshot.getChildrenCount() > 0) {
                boolean hayPorVencer = false;
                long now = System.currentTimeMillis();

                for (DataSnapshot child : snapshot.getChildren()) {
                    Long diasCad = child.child("diasCaducidad").getValue(Long.class);
                    if (diasCad == null) {
                        diasCad = child.child("dias").getValue(Long.class);
                    }
                    if (diasCad != null && diasCad <= 2) {
                        hayPorVencer = true;
                        break;
                    }
                    Long fechaAgregado = child.child("fechaAgregado").getValue(Long.class);
                    if (fechaAgregado != null) {
                        long diasTranscurridos = (now - fechaAgregado) / (1000 * 60 * 60 * 24);
                        if (diasTranscurridos >= 3) {
                            hayPorVencer = true;
                            break;
                        }
                    }
                }

                if (!hayPorVencer && snapshot.getChildrenCount() > 0) {
                    hayPorVencer = true;
                }

                if (hayPorVencer) {
                    mostrarNotificacion();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return Result.success();
    }

    private void mostrarNotificacion() {
        Context context = getApplicationContext();
        NotificationScheduler.createNotificationChannel(context);

        Intent intent = new Intent(context, Nevera.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notificacion)
                .setContentTitle(context.getString(R.string.notif_expiry_title))
                .setContentText(context.getString(R.string.notif_expiry_body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED || Build.VERSION.SDK_INT < 33) {
            notificationManager.notify(1001, builder.build());
        }
    }
}
