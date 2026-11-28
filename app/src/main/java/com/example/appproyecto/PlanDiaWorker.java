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

import java.util.Calendar;

public class PlanDiaWorker extends Worker {

    public PlanDiaWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return Result.success();

        String uid = user.getUid();
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("planes");

        try {
            DataSnapshot snapshot = Tasks.await(ref.get());
            if (snapshot.exists()) {
                Calendar cal = Calendar.getInstance();
                int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
                int hoyIndex;
                switch (dayOfWeek) {
                    case Calendar.MONDAY: hoyIndex = 1; break;
                    case Calendar.TUESDAY: hoyIndex = 2; break;
                    case Calendar.WEDNESDAY: hoyIndex = 3; break;
                    case Calendar.THURSDAY: hoyIndex = 4; break;
                    case Calendar.FRIDAY: hoyIndex = 5; break;
                    case Calendar.SATURDAY: hoyIndex = 6; break;
                    case Calendar.SUNDAY: default: hoyIndex = 7; break;
                }

                boolean tienePlanHoy = false;
                for (DataSnapshot child : snapshot.getChildren()) {
                    Long dia = child.child("dia").getValue(Long.class);
                    if (dia != null && dia.intValue() == hoyIndex) {
                        tienePlanHoy = true;
                        break;
                    }
                    String key = child.getKey();
                    if (key != null && key.startsWith(hoyIndex + "_")) {
                        tienePlanHoy = true;
                        break;
                    }
                }

                if (tienePlanHoy) {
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

        Intent intent = new Intent(context, Plan_semanal.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notificacion)
                .setContentTitle(context.getString(R.string.notif_plan_title))
                .setContentText(context.getString(R.string.notif_plan_body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED || Build.VERSION.SDK_INT < 33) {
            notificationManager.notify(1002, builder.build());
        }
    }
}
