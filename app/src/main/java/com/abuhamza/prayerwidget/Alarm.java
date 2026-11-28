package com.abuhamza.prayerwidget;

public class Alarm {
    public static final int TYPE_FIXED = 0;
    public static final int TYPE_FAJR = 1;      // follows the daily shifting Fajr time
    public static final int EVERY_DAY = 0x7F;

    public int id;                // assigned by AlarmStore
    public String label = "";
    public int type = TYPE_FIXED;
    public int hour;              // TYPE_FIXED only
    public int minute;            // TYPE_FIXED only
    public int offsetMinutes;     // TYPE_FAJR only: minutes BEFORE Fajr (0 = at Fajr)
    public int repeatMask;        // bit 0 = Monday ... bit 6 = Sunday; 0 = one-time
    public boolean enabled = true;
    public String soundUri;       // null = use the default sound

    // calendarDow is Calendar.SUNDAY (1) ... Calendar.SATURDAY (7)
    public boolean repeatsOn(int calendarDow) {
        return (repeatMask & (1 << ((calendarDow + 5) % 7))) != 0;
    }
}