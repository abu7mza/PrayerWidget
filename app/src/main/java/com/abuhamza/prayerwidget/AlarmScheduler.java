package com.abuhamza.prayerwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;

public class AlarmScheduler {
    private static final String TAG = "AlarmScheduler";
    public static final String ACTION_ALARM = "com.abuhamza.prayerwidget.ALARM_FIRE";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_TEST = "test";
    public static final int DAYS = 14;
    private static final int TEST_REQUEST_CODE = 1; // real alarms use yyyyMMdd; widget uses 0

    // Safe to call from the main thread: the work runs on a background thread.
    public static void rescheduleAll(Context context) {
        final Context app = context.getApplicationContext();
        new Thread(() -> rescheduleAllBlocking(app)).start();
    }

    public static void rescheduleAllBlocking(Context context) {
        AlarmPrefs prefs = new AlarmPrefs(context);
        if (!prefs.isEnabled()) {
            cancelAll(context);
            return;
        }

        PrayerTimeManager manager = new PrayerTimeManager(context);
        manager.prefetchRange(DAYS);

        SimpleDateFormat dateFmt = new SimpleDateFormat("dd-MM-yyyy", Locale.US);
        SimpleDateFormat codeFmt = new SimpleDateFormat("yyyyMMdd", Locale.US);
        long now = System.currentTimeMillis();

        for (int i = 0; i < DAYS; i++) {
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_YEAR, i);
            String dateStr = dateFmt.format(day.getTime());
            int requestCode = Integer.parseInt(codeFmt.format(day.getTime()));

            HashMap<String, String> times = manager.getPrayerTimes(dateStr);
            if (times == null || times.get("Fajr") == null) continue;

            String[] hm = times.get("Fajr").split(":");
            day.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
            day.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);
            day.add(Calendar.MINUTE, -prefs.getOffsetMinutes());

            long trigger = day.getTimeInMillis();
            if (trigger <= now) continue; // already passed (e.g. today's Fajr)

            schedule(context, trigger, requestCode, dateStr, false);
        }
    }

    public static void cancelAll(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        SimpleDateFormat codeFmt = new SimpleDateFormat("yyyyMMdd", Locale.US);
        for (int i = 0; i < DAYS + 2; i++) {
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_YEAR, i);
            PendingIntent pi = PendingIntent.getBroadcast(context,
                    Integer.parseInt(codeFmt.format(day.getTime())),
                    new Intent(context, AlarmReceiver.class).setAction(ACTION_ALARM),
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pi != null) {
                am.cancel(pi);
                pi.cancel();
            }
        }
    }

    // TEMPORARY test helper: rings `seconds` from now
    public static void scheduleTest(Context context, int seconds) {
        schedule(context, System.currentTimeMillis() + seconds * 1000L,
                TEST_REQUEST_CODE, "test", true);
    }

    private static boolean schedule(Context context, long triggerAtMillis,
                                    int requestCode, String dateStr, boolean isTest) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent fire = new Intent(context, AlarmReceiver.class)
                .setAction(ACTION_ALARM)
                .putExtra(EXTRA_DATE, dateStr)
                .putExtra(EXTRA_TEST, isTest);
        PendingIntent firePi = PendingIntent.getBroadcast(context, requestCode, fire,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Tapping the alarm icon in the status bar / lock screen opens the app
        PendingIntent showPi = PendingIntent.getActivity(context, requestCode,
                new Intent(context, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(triggerAtMillis, showPi), firePi);
            return true;
        } catch (SecurityException e) {
            Log.e(TAG, "Exact alarm not permitted", e);
            return false;
        }
    }
}