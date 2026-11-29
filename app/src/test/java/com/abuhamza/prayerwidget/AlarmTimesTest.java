package com.abuhamza.prayerwidget;

import static org.junit.Assert.*;

import org.junit.Test;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class AlarmTimesTest {

    private static Alarm fajrAlarm(int offset) {
        Alarm a = new Alarm();
        a.type = Alarm.TYPE_FAJR;
        a.offsetMinutes = offset;
        return a;
    }

    private static Calendar day(int y, int month, int d) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, month, d, 12, 0, 0);
        return c;
    }

    private static String hm(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(millis));
    }

    @Test
    public void offsetStaysConstantWhileFajrShifts() {
        Calendar d1 = day(2026, Calendar.NOVEMBER, 28);
        Calendar d2 = day(2026, Calendar.NOVEMBER, 29);
        assertEquals("04:41", hm(AlarmTimes.triggerMillis(fajrAlarm(10), d1, "04:51")));
        assertEquals("04:43", hm(AlarmTimes.triggerMillis(fajrAlarm(10), d2, "04:53")));
        assertEquals("04:31", hm(AlarmTimes.triggerMillis(fajrAlarm(20), d1, "04:51")));
        assertEquals("04:33", hm(AlarmTimes.triggerMillis(fajrAlarm(20), d2, "04:53")));
    }

    @Test
    public void fixedAlarmIgnoresFajr() {
        Alarm a = new Alarm();
        a.hour = 6;
        a.minute = 30;
        assertEquals("06:30",
                hm(AlarmTimes.triggerMillis(a, day(2026, Calendar.NOVEMBER, 28), "04:51")));
    }

    @Test
    public void missingFajrGivesMinusOne() {
        assertEquals(-1, AlarmTimes.triggerMillis(
                fajrAlarm(10), day(2026, Calendar.NOVEMBER, 28), null));
    }

    @Test
    public void offsetCanCrossMidnight() {
        assertEquals("23:55", hm(AlarmTimes.triggerMillis(
                fajrAlarm(10), day(2026, Calendar.NOVEMBER, 28), "00:05")));
    }

    @Test
    public void repeatMaskMapsWeekdays() {
        Alarm a = new Alarm();
        a.repeatMask = 31; // Monday to Friday
        assertTrue(a.repeatsOn(Calendar.MONDAY));
        assertTrue(a.repeatsOn(Calendar.FRIDAY));
        assertFalse(a.repeatsOn(Calendar.SATURDAY));
        assertFalse(a.repeatsOn(Calendar.SUNDAY));
    }

    @Test
    public void offsetAfterFajrAddsMinutes() {
        Calendar d = day(2026, Calendar.NOVEMBER, 28);
        assertEquals("05:01", hm(AlarmTimes.triggerMillis(fajrAlarm(-10), d, "04:51")));
        assertEquals("04:51", hm(AlarmTimes.triggerMillis(fajrAlarm(0), d, "04:51")));
    }

    @Test
    public void afterOffsetCanCrossMidnightForward() {
        assertEquals("00:05", hm(AlarmTimes.triggerMillis(
                fajrAlarm(-10), day(2026, Calendar.NOVEMBER, 28), "23:55")));
    }

    @Test
    public void pillTextShowsDirection() {
        assertEquals("Follows Fajr · 10 min after", fajrAlarm(-10).pillText());
        assertEquals("Follows Fajr · 20 min before", fajrAlarm(20).pillText());
        assertEquals("Follows Fajr · at Fajr", fajrAlarm(0).pillText());
    }
}
