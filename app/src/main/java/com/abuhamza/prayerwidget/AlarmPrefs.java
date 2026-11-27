package com.abuhamza.prayerwidget;

import android.content.Context;
import android.content.SharedPreferences;

public class AlarmPrefs {
    private final SharedPreferences p;

    public AlarmPrefs(Context context) {
        p = context.getSharedPreferences("alarm_prefs", Context.MODE_PRIVATE);
    }

    public boolean isEnabled() { return p.getBoolean("enabled", false); }
    public void setEnabled(boolean v) { p.edit().putBoolean("enabled", v).apply(); }

    // Minutes before Fajr that the alarm rings (0 = at Fajr)
    public int getOffsetMinutes() { return p.getInt("offset_min", 0); }
    public void setOffsetMinutes(int m) { p.edit().putInt("offset_min", m).apply(); }
}