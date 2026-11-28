package com.abuhamza.prayerwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

public class RescheduleReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // Fires on boot, time change, time zone change and app update
        final PendingResult result = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                String summary = AlarmScheduler.rescheduleAllBlocking(app);
                // TEMP: visible confirmation while testing (remove later)
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(app, "Rescheduled: " + summary, Toast.LENGTH_LONG).show());
            } finally {
                result.finish();
            }
        }).start();
    }
}