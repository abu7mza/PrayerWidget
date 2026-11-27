package com.abuhamza.prayerwidget;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

public class AlarmReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "alarm_test";

    @Override
    public void onReceive(Context context, Intent intent) {
        // Phase 2 only: prove the alarm fires. Phase 3 replaces this with AlarmService.
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, "Alarm test", NotificationManager.IMPORTANCE_HIGH));
        }

        boolean isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_TEST, false);
        String date = intent.getStringExtra(AlarmScheduler.EXTRA_DATE);

        Notification n = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(isTest ? "Test alarm fired" : "Fajr alarm fired")
                .setContentText(isTest ? "The scheduler works" : "Alarm for " + date)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build();
        nm.notify(1001, n);
    }
}