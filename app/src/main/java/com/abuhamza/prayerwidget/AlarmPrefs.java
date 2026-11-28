package com.abuhamza.prayerwidget;

import android.content.Context;
import android.content.SharedPreferences;

public class AlarmPrefs {
    private final SharedPreferences p;

    public AlarmPrefs(Context context) {
        p = context.getSharedPreferences("alarm_prefs", Context.MODE_PRIVATE);
    }

    // Default sound for alarms that don't have their own (null = phone's alarm tone)
    public String getSoundUri() { return p.getString("sound_uri", null); }
    public void setSoundUri(String uri) { p.edit().putString("sound_uri", uri).apply(); }

    // TEMP default of 1 for testing; make it 5 once the settings UI exists
    public int getSnoozeMinutes() { return p.getInt("snooze_min", 1); }
    public void setSnoozeMinutes(int m) { p.edit().putInt("snooze_min", m).apply(); }
}