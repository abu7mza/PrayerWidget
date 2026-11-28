package com.abuhamza.prayerwidget;

import android.content.Context;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.RelativeSizeSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class AlarmsFragment extends Fragment {

    private static class Item {
        final Alarm alarm;
        final long trigger;
        Item(Alarm alarm, long trigger) { this.alarm = alarm; this.trigger = trigger; }

        int timeOfDay() { // sort key: by time of day, like the iOS list
            if (trigger < 0) return Integer.MAX_VALUE;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(trigger);
            return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        }
    }

    private LinearLayout listContainer;
    private TextView emptyText;
    private AlarmStore store;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_alarms, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        listContainer = view.findViewById(R.id.alarm_list_container);
        emptyText = view.findViewById(R.id.empty_text);
        store = new AlarmStore(requireContext());

        view.findViewById(R.id.btn_add_alarm).setOnClickListener(v -> openEditor(0));

        getParentFragmentManager().setFragmentResultListener(AlarmEditorSheet.REQUEST_KEY,
                getViewLifecycleOwner(), (key, result) -> refresh());
        // The delete sheet reports back through this
        getParentFragmentManager().setFragmentResultListener(DeleteSheet.REQUEST_KEY,
                getViewLifecycleOwner(), (key, result) -> {
                    int id = result.getInt(DeleteSheet.RESULT_ID);
                    AlarmScheduler.cancelAlarm(requireContext(), id);
                    store.delete(id);
                    refresh();
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (getView() == null) return;
        Context ctx = requireContext();
        PrayerTimeManager manager = new PrayerTimeManager(ctx);
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd-MM-yyyy", Locale.US);
        long now = System.currentTimeMillis();

        List<Item> items = new ArrayList<>();
        for (Alarm a : store.getAll()) {
            long t = AlarmTimes.nextTrigger(a, now, day -> {
                HashMap<String, String> times =
                        manager.getCachedPrayerTimes(dateFmt.format(day.getTime()));
                return times == null ? null : times.get("Fajr");
            }, AlarmScheduler.DAYS);
            items.add(new Item(a, t));
        }
        Collections.sort(items, (x, y) -> Integer.compare(x.timeOfDay(), y.timeOfDay()));

        listContainer.removeAllViews();
        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(ctx);
        for (Item item : items) listContainer.addView(buildRow(inflater, item));
    }

    private View buildRow(LayoutInflater inflater, Item item) {
        final Alarm a = item.alarm;
        final Context ctx = requireContext();
        View row = inflater.inflate(R.layout.item_alarm, listContainer, false);
        TextView tvTime = row.findViewById(R.id.alarm_time);
        TextView tvSub = row.findViewById(R.id.alarm_sub);
        TextView tvPill = row.findViewById(R.id.alarm_pill);
        SwitchCompat sw = row.findViewById(R.id.alarm_switch);

        CharSequence timeText = formatTime(ctx, item.trigger);
        tvTime.setText(timeText);
        tvSub.setText(a.label.isEmpty() ? a.repeatSummary() : a.label + ", " + a.repeatSummary());

        String pill = a.pillText();
        if (pill != null) {
            tvPill.setText(pill);
            tvPill.setVisibility(View.VISIBLE);
        }

        sw.setThumbTintList(ContextCompat.getColorStateList(ctx, R.color.switch_thumb));
        sw.setTrackTintList(ContextCompat.getColorStateList(ctx, R.color.switch_track));
        sw.setChecked(a.enabled);
        setDimmed(row, !a.enabled);
        sw.setOnCheckedChangeListener((button, checked) -> {
            a.enabled = checked;
            store.update(a);
            setDimmed(row, !checked);
            AlarmScheduler.rescheduleAll(ctx);
        });

        row.setOnClickListener(v -> openEditor(a.id));

        row.setOnLongClickListener(v -> {
            String summary = timeText.toString()
                    + (a.label.isEmpty() ? "" : " · " + a.label)
                    + " · " + a.repeatSummary();
            DeleteSheet.newInstance(a.id, summary)
                    .show(getParentFragmentManager(), "delete");
            return true;
        });
        return row;
    }

    private void setDimmed(View row, boolean dimmed) {
        float alpha = dimmed ? 0.45f : 1f;
        row.findViewById(R.id.alarm_time).setAlpha(alpha);
        row.findViewById(R.id.alarm_sub).setAlpha(alpha);
        row.findViewById(R.id.alarm_pill).setAlpha(alpha);
    }

    private CharSequence formatTime(Context ctx, long trigger) {
        if (trigger < 0) return "--:--";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(trigger);
        if (DateFormat.is24HourFormat(ctx)) {
            return String.format(Locale.US, "%02d:%02d",
                    c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        }
        int h = c.get(Calendar.HOUR);
        if (h == 0) h = 12;
        String main = String.format(Locale.US, "%d:%02d", h, c.get(Calendar.MINUTE));
        String text = main + (c.get(Calendar.AM_PM) == Calendar.AM ? " AM" : " PM");
        SpannableString s = new SpannableString(text);
        s.setSpan(new RelativeSizeSpan(0.4f), main.length(), text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    // TEMP until the editor exists: each tap adds a daily alarm 10, 20, 30... min before Fajr
    private void openEditor(int alarmId) {
        AlarmEditorSheet.newInstance(alarmId).show(getParentFragmentManager(), "editor");
    }
}