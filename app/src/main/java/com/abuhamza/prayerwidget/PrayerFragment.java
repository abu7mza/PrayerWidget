package com.abuhamza.prayerwidget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;

public class PrayerFragment extends Fragment {

    private TextView tvMainTimer, tvStatusLabel, tvGregorian, tvHijri;
    private LinearLayout prayerListContainer;
    private HashMap<String, String> currentTimes;

    private String selectedPrayerKey = "Fajr";
    private final String[] PRAYER_KEYS = {"Fajr", "Shurouk", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private final String[] PRAYER_NAMES = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final View[] rowViews = new View[6];

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_prayer, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        tvMainTimer = view.findViewById(R.id.tv_main_timer);
        tvStatusLabel = view.findViewById(R.id.tv_status_label);
        tvGregorian = view.findViewById(R.id.tv_gregorian_date);
        tvHijri = view.findViewById(R.id.tv_hijri_date);
        prayerListContainer = view.findViewById(R.id.prayer_list_container);

        view.findViewById(R.id.btn_settings).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LocationActivity.class)));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadDataAndBuildUI();
    }

    @Override
    public void onPause() {
        super.onPause();
        timerHandler.removeCallbacks(timerRunnable);
    }

    private void loadDataAndBuildUI() {
        final Context app = requireContext().getApplicationContext();
        new Thread(() -> {
            PrayerTimeManager manager = new PrayerTimeManager(app);
            HashMap<String, String> times =
                    manager.getPrayerTimes(PrayerTimeManager.getTodayDateString());
            Activity activity = getActivity();
            if (activity == null) return;
            activity.runOnUiThread(() -> {
                if (!isAdded()) return;
                currentTimes = times;
                if (currentTimes != null) {
                    tvGregorian.setText(currentTimes.get("GregorianDate"));
                    tvHijri.setText(currentTimes.get("HijriDate"));
                    buildTable();
                    autoSelectNextPrayer();
                    startTimer();
                } else {
                    Toast.makeText(requireContext(), "Failed to load times. Set location.",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    private void buildTable() {
        prayerListContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (int i = 0; i < PRAYER_KEYS.length; i++) {
            final String key = PRAYER_KEYS[i];

            View row = inflater.inflate(R.layout.item_prayer_row, prayerListContainer, false);
            ((TextView) row.findViewById(R.id.row_name)).setText(PRAYER_NAMES[i]);
            ((TextView) row.findViewById(R.id.row_time)).setText(TimeFormat.to12h(currentTimes.get(key)));
            row.setOnClickListener(v -> selectPrayer(key));

            rowViews[i] = row;
            prayerListContainer.addView(row);
        }
    }

    private void autoSelectNextPrayer() {
        long now = System.currentTimeMillis();
        selectedPrayerKey = "Isha"; // default if all passed

        for (String key : PRAYER_KEYS) {
            if (getPrayerTimeMillis(currentTimes.get(key)) > now) {
                selectedPrayerKey = key;
                break;
            }
        }
        selectPrayer(selectedPrayerKey);
    }

    private void selectPrayer(String key) {
        selectedPrayerKey = key;
        for (int i = 0; i < PRAYER_KEYS.length; i++) {
            if (rowViews[i] == null) continue;
            if (PRAYER_KEYS[i].equals(key)) {
                rowViews[i].setBackgroundResource(R.drawable.row_selected_bg);
            } else {
                rowViews[i].setBackground(null);
            }
        }
        updateTimerUI();
    }

    private void startTimer() {
        timerHandler.removeCallbacks(timerRunnable);
        timerHandler.post(timerRunnable);
    }

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentTimes != null) updateTimerUI();
            timerHandler.postDelayed(this, 1000);
        }
    };

    private void updateTimerUI() {
        if (currentTimes == null) return;
        String timeStr = currentTimes.get(selectedPrayerKey);
        if (timeStr == null) return;

        long diff = getPrayerTimeMillis(timeStr) - System.currentTimeMillis();
        if (diff > 0) {
            tvStatusLabel.setText("Time left for " + getDisplayName(selectedPrayerKey));
            tvMainTimer.setText(formatDuration(diff));
        } else {
            tvStatusLabel.setText(getDisplayName(selectedPrayerKey) + " Passed");
            tvMainTimer.setText(formatDuration(-diff));
        }
    }

    private long getPrayerTimeMillis(String timeString) {
        Calendar cal = Calendar.getInstance();
        String[] parts = timeString.split(":");
        cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
        cal.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
        cal.set(Calendar.SECOND, 0);
        return cal.getTimeInMillis();
    }

    private String formatDuration(long millis) {
        long seconds = (millis / 1000) % 60;
        long minutes = (millis / (1000 * 60)) % 60;
        long hours = (millis / (1000 * 60 * 60)) % 24;
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    private String getDisplayName(String key) {
        for (int i = 0; i < PRAYER_KEYS.length; i++) {
            if (PRAYER_KEYS[i].equals(key)) return PRAYER_NAMES[i];
        }
        return key;
    }
}