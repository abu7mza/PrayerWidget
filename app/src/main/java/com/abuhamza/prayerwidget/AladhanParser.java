package com.abuhamza.prayerwidget;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class AladhanParser {

    // Single-day response: {"data": {timings, date, ...}}
    public static HashMap<String, String> parseDayResponse(String json) {
        try {
            JsonObject root = new Gson().fromJson(json, JsonObject.class);
            if (root == null || !root.has("data")) return null;
            return parseDay(root.getAsJsonObject("data"));
        } catch (Exception e) {
            return null;
        }
    }

    // Calendar response: {"data": [ day, day, ... ]}
    // Returns one single-day JSON string per date (key = dd-MM-yyyy),
    // in the same shape the cache already stores.
    public static Map<String, String> splitCalendar(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        try {
            JsonObject root = new Gson().fromJson(json, JsonObject.class);
            if (root == null || !root.has("data")) return result;
            JsonArray days = root.getAsJsonArray("data");
            for (JsonElement el : days) {
                JsonObject day = el.getAsJsonObject();
                String date = day.getAsJsonObject("date")
                        .getAsJsonObject("gregorian").get("date").getAsString();
                JsonObject wrapper = new JsonObject();
                wrapper.add("data", day);
                result.put(date, wrapper.toString());
            }
        } catch (Exception ignored) { }
        return result;
    }

    private static HashMap<String, String> parseDay(JsonObject data) {
        try {
            JsonObject timings = data.getAsJsonObject("timings");
            JsonObject dateInfo = data.getAsJsonObject("date");

            HashMap<String, String> t = new HashMap<>();
            t.put("Fajr", timings.get("Fajr").getAsString().substring(0, 5));
            t.put("Shurouk", timings.get("Sunrise").getAsString().substring(0, 5));
            t.put("Dhuhr", timings.get("Dhuhr").getAsString().substring(0, 5));
            t.put("Asr", timings.get("Asr").getAsString().substring(0, 5));
            t.put("Maghrib", timings.get("Maghrib").getAsString().substring(0, 5));
            t.put("Isha", timings.get("Isha").getAsString().substring(0, 5));

            JsonObject hijri = dateInfo.getAsJsonObject("hijri");
            t.put("HijriDate", hijri.get("day").getAsString() + " " +
                    hijri.getAsJsonObject("month").get("en").getAsString() + " " +
                    hijri.get("year").getAsString() + " AH");

            JsonObject greg = dateInfo.getAsJsonObject("gregorian");
            t.put("GregorianDate", greg.getAsJsonObject("weekday").get("en").getAsString() + ", " +
                    greg.get("day").getAsString() + " " +
                    greg.getAsJsonObject("month").get("en").getAsString());

            return t;
        } catch (Exception e) {
            return null;
        }
    }
}