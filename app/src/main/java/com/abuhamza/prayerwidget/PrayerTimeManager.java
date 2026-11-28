package com.abuhamza.prayerwidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.util.Calendar;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class PrayerTimeManager {
    private static final String TAG = "PrayerTimeManager";
    private static final String PREFS_NAME = "prayer_times_cache";
    private static final String CACHE_KEY = "prayer_times_";
    private static final int METHOD = 5; // Egyptian General Authority method

    private Context context;
    private SharedPreferences cachePrefs;
    private OkHttpClient httpClient;

    public PrayerTimeManager(Context context) {
        this.context = context;
        this.cachePrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.httpClient = new OkHttpClient();
    }

    public HashMap<String, String> getPrayerTimes(String dateString) {
        String cachedData = cachePrefs.getString(CACHE_KEY + dateString, null);
        if (cachedData != null) {
            Log.d(TAG, "Using cached prayer times for " + dateString);
            return parsePrayerTimesJson(cachedData);
        }

        Log.d(TAG, "Fetching prayer times for " + dateString + " from API");
        return fetchFromAPI(dateString);
    }

    private HashMap<String, String> fetchFromAPI(String dateString) {
        try {
            SharedPreferences locPrefs = context.getSharedPreferences("location_prefs", Context.MODE_PRIVATE);
            String inputMode = locPrefs.getString("input_mode", "manual");
            String url;

            if ("gps".equals(inputMode)) {
                // GPS Mode: Use precise Latitude and Longitude
                float lat = locPrefs.getFloat("lat", 30.0056f);
                float lng = locPrefs.getFloat("lng", 31.4778f);
                url = String.format(Locale.US,
                        "https://api.aladhan.com/v1/timings/%s?latitude=%f&longitude=%f&method=%d",
                        dateString, lat, lng, METHOD
                );
            } else {
                // Manual Text Mode: Use City and Country
                String displayLoc = locPrefs.getString("display_location", "New Cairo City, Egypt");
                String[] parts = displayLoc.split(",");
                String city = parts[0].trim();
                String country = parts.length > 1 ? parts[1].trim() : "";

                // URL encode the strings just in case there are spaces (e.g. "New York")
                String encodedCity = URLEncoder.encode(city, "UTF-8");
                String encodedCountry = URLEncoder.encode(country, "UTF-8");

                url = String.format(Locale.US,
                        "https://api.aladhan.com/v1/timingsByCity/%s?city=%s&country=%s&method=%d",
                        dateString, encodedCity, encodedCountry, METHOD
                );
            }

            Log.d(TAG, "Requesting URL: " + url);

            Request request = new Request.Builder()
                    .url(url)
                    .build();

            Response response = httpClient.newCall(request).execute();

            if (response.isSuccessful() && response.body() != null) {
                String responseBody = response.body().string();
                cachePrefs.edit().putString(CACHE_KEY + dateString, responseBody).apply();
                Log.d(TAG, "Prayer times cached for " + dateString);
                return parsePrayerTimesJson(responseBody);
            } else {
                Log.e(TAG, "API Error: " + response.code());
                return null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Network error: " + e.getMessage());
            return null;
        }
    }

    private HashMap<String, String> parsePrayerTimesJson(String jsonResponse) {
        return AladhanParser.parseDayResponse(jsonResponse);
    }

    public static String getTodayDateString() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy", Locale.US);
        return sdf.format(new Date());
    }

    public void clearCache() {
        cachePrefs.edit().clear().apply();
        Log.d(TAG, "Cache cleared");
    }

    // Call on a background thread. Returns how many of the next `days` days are cached.
    public int prefetchRange(int days) {
        Calendar start = Calendar.getInstance();
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_YEAR, days - 1);

        fetchMonth(start.get(Calendar.YEAR), start.get(Calendar.MONTH) + 1);
        if (end.get(Calendar.MONTH) != start.get(Calendar.MONTH)) {
            fetchMonth(end.get(Calendar.YEAR), end.get(Calendar.MONTH) + 1);
        }

        SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy", Locale.US);
        Calendar day = (Calendar) start.clone();
        int cached = 0;
        for (int i = 0; i < days; i++) {
            if (cachePrefs.contains(CACHE_KEY + sdf.format(day.getTime()))) cached++;
            day.add(Calendar.DAY_OF_YEAR, 1);
        }
        Log.d(TAG, "Prefetch: " + cached + "/" + days + " days cached");
        return cached;
    }

    private void fetchMonth(int year, int month) {
        try {
            SharedPreferences locPrefs = context.getSharedPreferences("location_prefs", Context.MODE_PRIVATE);
            String url;
            if ("gps".equals(locPrefs.getString("input_mode", "manual"))) {
                float lat = locPrefs.getFloat("lat", 30.0056f);
                float lng = locPrefs.getFloat("lng", 31.4778f);
                url = String.format(Locale.US,
                        "https://api.aladhan.com/v1/calendar/%d/%d?latitude=%f&longitude=%f&method=%d",
                        year, month, lat, lng, METHOD);
            } else {
                String displayLoc = locPrefs.getString("display_location", "New Cairo City, Egypt");
                String[] parts = displayLoc.split(",");
                String city = URLEncoder.encode(parts[0].trim(), "UTF-8");
                String country = URLEncoder.encode(parts.length > 1 ? parts[1].trim() : "", "UTF-8");
                url = String.format(Locale.US,
                        "https://api.aladhan.com/v1/calendarByCity/%d/%d?city=%s&country=%s&method=%d",
                        year, month, city, country, METHOD);
            }
            Log.d(TAG, "Prefetching: " + url);

            Request request = new Request.Builder().url(url).build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    Map<String, String> perDay = AladhanParser.splitCalendar(response.body().string());
                    SharedPreferences.Editor editor = cachePrefs.edit();
                    for (Map.Entry<String, String> e : perDay.entrySet()) {
                        editor.putString(CACHE_KEY + e.getKey(), e.getValue());
                    }
                    editor.apply();
                } else {
                    Log.e(TAG, "Calendar API error: " + response.code());
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Calendar fetch failed: " + e.getMessage());
        }
    }

    public HashMap<String, String> getCachedPrayerTimes(String dateString) {
        String cached = cachePrefs.getString(CACHE_KEY + dateString, null);
        return cached == null ? null : parsePrayerTimesJson(cached);
    }
}