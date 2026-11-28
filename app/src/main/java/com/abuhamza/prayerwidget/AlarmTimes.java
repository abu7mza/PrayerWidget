package com.abuhamza.prayerwidget;

import java.util.Calendar;

public class AlarmTimes {
    // Trigger time of `a` on the given day, or -1 if it can't be worked out.
    // fajrHm is that day's Fajr as "HH:mm" (only needed for TYPE_FAJR).
    public static long triggerMillis(Alarm a, Calendar day, String fajrHm) {
        Calendar c = (Calendar) day.clone();
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);

        if (a.type == Alarm.TYPE_FAJR) {
            if (fajrHm == null) return -1;
            String[] hm = fajrHm.split(":");
            c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
            c.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
            c.add(Calendar.MINUTE, -a.offsetMinutes);
        } else {
            c.set(Calendar.HOUR_OF_DAY, a.hour);
            c.set(Calendar.MINUTE, a.minute);
        }
        return c.getTimeInMillis();
    }

    public interface FajrSource {
        String fajrFor(Calendar day); // "HH:mm", or null if unknown
    }

    // First trigger after `now` within the next `days` days, or -1 if none
    public static long nextTrigger(Alarm a, long now, FajrSource src, int days) {
        for (int i = 0; i < days; i++) {
            Calendar day = Calendar.getInstance();
            day.setTimeInMillis(now);
            day.add(Calendar.DAY_OF_YEAR, i);
            if (a.repeatMask != 0 && !a.repeatsOn(day.get(Calendar.DAY_OF_WEEK))) continue;

            String fajr = a.type == Alarm.TYPE_FAJR ? src.fajrFor(day) : null;
            long t = triggerMillis(a, day, fajr); // -1 when Fajr is unknown
            if (t > now) return t;
        }
        return -1;
    }
}