package com.abuhamza.prayerwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import android.content.SharedPreferences;
import android.provider.Settings;

public class AlarmScheduler {
    private static final String TAG = "AlarmScheduler";
    public static final String ACTION_ALARM = "com.abuhamza.prayerwidget.ALARM_FIRE";
    public static final String EXTRA_ALARM_ID = "alarm_id";
    public static final String EXTRA_TEST = "test";
    public static final String EXTRA_SNOOZE = "snooze";
    public static final int DAYS = 14;
    private static final int TEST_REQUEST_CODE = 1;
    private static final int SNOOZE_REQUEST_CODE = 2;

    private static class Planned {
        final int alarmId, requestCode;
        final long trigger;
        Planned(int alarmId, int requestCode, long trigger) {
            this.alarmId = alarmId;
            this.requestCode = requestCode;
            this.trigger = trigger;
        }
    }

    private static int bootCount(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }

    private static void recordReschedule(Context context) {
        context.getSharedPreferences("alarm_prefs", Context.MODE_PRIVATE).edit()
                .putLong("last_reschedule", System.currentTimeMillis())
                .putInt("last_boot", bootCount(context))
                .apply();
    }

    // Cheap safety net for places that run often (widget refreshes, opening the app):
// reschedules only after a reboot, or if it hasn't happened for 12 hours.
    public static void rescheduleIfNeeded(Context context) {
        SharedPreferences sp = context.getSharedPreferences("alarm_prefs", Context.MODE_PRIVATE);
        boolean rebooted = bootCount(context) != sp.getInt("last_boot", -2);
        boolean stale = System.currentTimeMillis() - sp.getLong("last_reschedule", 0) > 12 * 3600_000L;
        if (rebooted || stale) rescheduleAll(context);
    }

    // Safe from the main thread: the work runs on a background thread.
    public static void rescheduleAll(Context context) {
        final Context app = context.getApplicationContext();
        new Thread(() -> rescheduleAllBlocking(app)).start();
    }

    // Returns a short summary, handy for a Toast while testing.
    public static synchronized String rescheduleAllBlocking(Context context) {

        AlarmStore store = new AlarmStore(context);
        List<Alarm> alarms = store.getAll();

        boolean needsFajr = false;
        for (Alarm a : alarms) {
            if (a.enabled && a.type == Alarm.TYPE_FAJR) needsFajr = true;
        }
        PrayerTimeManager manager = new PrayerTimeManager(context);
        if (needsFajr) manager.prefetchRange(DAYS);

        // Step 1 (may use the network): work out every trigger time
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd-MM-yyyy", Locale.US);
        long now = System.currentTimeMillis();
        List<Planned> plan = new ArrayList<>();

        for (Alarm a : alarms) {
            if (!a.enabled) continue;
            boolean oneTime = a.repeatMask == 0;

            for (int i = 0; i < DAYS; i++) {
                Calendar day = Calendar.getInstance();
                day.add(Calendar.DAY_OF_YEAR, i);
                if (!oneTime && !a.repeatsOn(day.get(Calendar.DAY_OF_WEEK))) continue;

                String fajr = null;
                if (a.type == Alarm.TYPE_FAJR) {
                    HashMap<String, String> times =
                            manager.getCachedPrayerTimes(dateFmt.format(day.getTime()));
                    if (times == null) continue;
                    fajr = times.get("Fajr");
                }

                long trigger = AlarmTimes.triggerMillis(a, day, fajr);
                if (trigger <= now) continue; // passed (or couldn't be computed)

                plan.add(new Planned(a.id, requestCode(a.id, day), trigger));
                if (oneTime) break; // a one-time alarm only needs its next occurrence
            }
        }

        // Step 2 (fast): replace the old schedule with the new one
        for (Alarm a : alarms) cancelAlarm(context, a.id);

        int count = 0;
        long next = Long.MAX_VALUE;
        for (Planned p : plan) {
            if (schedule(context, p.trigger, p.requestCode, p.alarmId, false, false)) {
                count++;
                next = Math.min(next, p.trigger);
            }
        }

        recordReschedule(context);

        if (count == 0) return "No alarms scheduled";
        return count + " alarms scheduled. Next: "
                + new SimpleDateFormat("EEE d MMM HH:mm", Locale.US).format(new Date(next));
    }

    // Cancels every scheduled occurrence of one alarm (use when deleting/disabling it)
    public static void cancelAlarm(Context context, int alarmId) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        for (int i = 0; i < DAYS + 2; i++) {
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_YEAR, i);
            cancelCode(context, am, requestCode(alarmId, day));
        }
    }

    // TEMPORARY test helper: rings `seconds` from now
    public static void scheduleTest(Context context, int seconds) {
        schedule(context, System.currentTimeMillis() + seconds * 1000L,
                TEST_REQUEST_CODE, 0, true, false);
    }

    public static void scheduleSnooze(Context context, int minutes, int alarmId) {
        schedule(context, System.currentTimeMillis() + minutes * 60_000L,
                SNOOZE_REQUEST_CODE, alarmId, false, true);
    }

    // alarm id * 1,000,000 + yyMMdd. The widget uses code 0; test/snooze use 1 and 2.
    private static int requestCode(int alarmId, Calendar day) {
        String ymd = new SimpleDateFormat("yyMMdd", Locale.US).format(day.getTime());
        return alarmId * 1_000_000 + Integer.parseInt(ymd);
    }

    private static void cancelCode(Context context, AlarmManager am, int code) {
        PendingIntent pi = PendingIntent.getBroadcast(context, code,
                new Intent(context, AlarmReceiver.class).setAction(ACTION_ALARM),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    private static boolean schedule(Context context, long triggerAtMillis, int requestCode,
                                    int alarmId, boolean isTest, boolean isSnooze) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent fire = new Intent(context, AlarmReceiver.class)
                .setAction(ACTION_ALARM)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_TEST, isTest)
                .putExtra(EXTRA_SNOOZE, isSnooze);
        PendingIntent firePi = PendingIntent.getBroadcast(context, requestCode, fire,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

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