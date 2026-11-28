package com.abuhamza.prayerwidget;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AlarmStore {
    private static final Object LOCK = new Object();
    private static final Gson GSON = new Gson();
    private final SharedPreferences p;

    public AlarmStore(Context context) {
        p = context.getApplicationContext()
                .getSharedPreferences("alarm_store", Context.MODE_PRIVATE);
    }

    public List<Alarm> getAll() {
        synchronized (LOCK) {
            String json = p.getString("alarms", null);
            Alarm[] arr = json == null ? null : GSON.fromJson(json, Alarm[].class);
            return arr == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(arr));
        }
    }

    public Alarm get(int id) {
        for (Alarm a : getAll()) if (a.id == id) return a;
        return null;
    }

    // Ids go 1, 2, 3... and must stay under ~2000 (they're packed into request codes)
    public Alarm add(Alarm a) {
        synchronized (LOCK) {
            a.id = p.getInt("next_id", 1);
            p.edit().putInt("next_id", a.id + 1).apply();
            List<Alarm> list = getAll();
            list.add(a);
            save(list);
            return a;
        }
    }

    public void update(Alarm a) {
        synchronized (LOCK) {
            List<Alarm> list = getAll();
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id == a.id) list.set(i, a);
            }
            save(list);
        }
    }

    public void delete(int id) {
        synchronized (LOCK) {
            List<Alarm> list = getAll();
            list.removeIf(a -> a.id == id);
            save(list);
        }
    }

    private void save(List<Alarm> list) {
        p.edit().putString("alarms", GSON.toJson(list)).apply();
    }
}