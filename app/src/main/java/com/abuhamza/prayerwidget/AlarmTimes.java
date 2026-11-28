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
}