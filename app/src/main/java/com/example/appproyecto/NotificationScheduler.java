package com.example.appproyecto;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public class NotificationScheduler {

    public static final String WORK_EXPIRY = "WorkExpiryNotifications";
    public static final String WORK_PLAN = "WorkPlanNotifications";
    public static final String CHANNEL_ID = "que_cocino_notifications";

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Notificaciones de ¿Qué Cocino?",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Avisos de alimentos por vencer y plan de comidas del día.");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static void programarAlimentosVencer(Context context) {
        createNotificationChannel(context);
        long delay = calcularDelayHastaHora(9, 0); // 9:00 AM
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(AlimentosVencerWorker.class, 24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_EXPIRY,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
        );
    }

    public static void cancelarAlimentosVencer(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_EXPIRY);
    }

    public static void programarPlanDia(Context context) {
        createNotificationChannel(context);
        long delay = calcularDelayHastaHora(8, 0); // 8:00 AM
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(PlanDiaWorker.class, 24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_PLAN,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
        );
    }

    public static void cancelarPlanDia(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_PLAN);
    }

    private static long calcularDelayHastaHora(int targetHour, int targetMinute) {
        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();
        target.set(Calendar.HOUR_OF_DAY, targetHour);
        target.set(Calendar.MINUTE, targetMinute);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        if (target.before(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1);
        }
        return target.getTimeInMillis() - now.getTimeInMillis();
    }
}
