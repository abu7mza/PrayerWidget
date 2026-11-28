package com.abuhamza.prayerwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.content.ContextCompat;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 0);
        boolean isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_TEST, false);
        boolean isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false);

        Intent svc = new Intent(context, AlarmService.class)
                .setAction(AlarmService.ACTION_START)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                .putExtra(AlarmScheduler.EXTRA_TEST, isTest);
        ContextCompat.startForegroundService(context, svc);

        if (!isTest && !isSnooze) {
            AlarmStore store = new AlarmStore(context);
            Alarm a = store.get(alarmId);
            if (a != null && a.repeatMask == 0) { // one-time alarm: turn it off
                a.enabled = false;
                store.update(a);
            }
            AlarmScheduler.rescheduleAll(context); // keep the 14-day window full
        }
    }
}