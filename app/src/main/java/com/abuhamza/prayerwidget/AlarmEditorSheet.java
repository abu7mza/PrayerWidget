
package com.abuhamza.prayerwidget;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

public class AlarmEditorSheet extends DialogFragment {

    public static final String REQUEST_KEY = "alarm_saved";
    private static final String ARG_ID = "id";

    // alarmId = 0 creates a new alarm
    public static AlarmEditorSheet newInstance(int alarmId) {
        AlarmEditorSheet sheet = new AlarmEditorSheet();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, alarmId);
        sheet.setArguments(args);
        return sheet;
    }

    private AlarmStore store;
    private PrayerTimeManager manager;
    private Alarm editing;

    private boolean fajrMode;
    private boolean afterFajr;
    private boolean is24h;

    private int repeatMask;
    private String soundUri;

    private View root, wheelsFixed, wheelsFajr;

    private TextView modeFixed, modeFajr, preview;
    private TextView repeatValue, soundValue, soundReset;
    private TextView offsetDirection;

    private NumberPicker pickerHour, pickerMinute;
    private NumberPicker pickerAmPm, pickerOffset;

    private EditText editLabel;

    private final TextView[] chips = new TextView[7];

    private final ActivityResultLauncher<String[]> pickSound =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri == null) return;

                        try {
                            requireContext().getContentResolver()
                                    .takePersistableUriPermission(
                                            uri,
                                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    );
                        } catch (Exception ignored) { }

                        soundUri = uri.toString();
                        bindSound();
                    }
            );

    @Override
    public int getTheme() {
        return R.style.SheetDialog;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        Context ctx = requireContext();

        store = new AlarmStore(ctx);
        manager = new PrayerTimeManager(ctx);
        is24h = DateFormat.is24HourFormat(ctx);

        int id = requireArguments().getInt(ARG_ID, 0);
        editing = id == 0 ? null : store.get(id);

        root = inflater.inflate(
                R.layout.sheet_alarm_editor,
                container,
                false
        );

        ((TextView) root.findViewById(R.id.editor_title))
                .setText(editing == null ? "New alarm" : "Edit alarm");

        modeFixed = root.findViewById(R.id.mode_fixed);
        modeFajr = root.findViewById(R.id.mode_fajr);

        wheelsFixed = root.findViewById(R.id.wheels_fixed);
        wheelsFajr = root.findViewById(R.id.wheels_fajr);

        preview = root.findViewById(R.id.preview);

        repeatValue = root.findViewById(R.id.repeat_value);
        soundValue = root.findViewById(R.id.sound_value);
        soundReset = root.findViewById(R.id.sound_reset);

        offsetDirection = root.findViewById(R.id.offset_direction);

        editLabel = root.findViewById(R.id.edit_label);

        pickerHour = root.findViewById(R.id.picker_hour);
        pickerMinute = root.findViewById(R.id.picker_minute);
        pickerAmPm = root.findViewById(R.id.picker_ampm);
        pickerOffset = root.findViewById(R.id.picker_offset);

        fajrMode = editing != null
                && editing.type == Alarm.TYPE_FAJR;

        // Negative offset means after Fajr.
        // Positive offset means before Fajr.
        afterFajr = editing != null
                && editing.type == Alarm.TYPE_FAJR
                && editing.offsetMinutes < 0;

        repeatMask = editing != null
                ? editing.repeatMask : 0;

        soundUri = editing != null
                ? editing.soundUri : null;

        setupWheels();
        buildChips();

        editLabel.setText(editing != null ? editing.label : "");

        bindRepeat();
        bindSound();
        bindOffsetDirection();

        setMode(fajrMode, false);

        modeFixed.setOnClickListener(v -> setMode(false, true));
        modeFajr.setOnClickListener(v -> setMode(true, true));

        // Toggle between before and after Fajr.
        offsetDirection.setOnClickListener(v -> {
            afterFajr = !afterFajr;

            bindOffsetDirection();
            updatePreview();
        });

        pickerOffset.setOnValueChangedListener(
                (p, oldVal, newVal) -> updatePreview()
        );

        root.findViewById(R.id.sound_card).setOnClickListener(v ->
                pickSound.launch(new String[]{"audio/*"})
        );

        soundReset.setOnClickListener(v -> {
            soundUri = null;
            bindSound();
        });

        root.findViewById(R.id.btn_close).setOnClickListener(v -> dismiss());

        root.findViewById(R.id.btn_save).setOnClickListener(v -> save());

        Sheets.applyBottomInset(root);

        return root;
    }

    @Override
    public void onStart() {
        super.onStart();

        Sheets.layoutAtBottom(getDialog());

        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            );
        }
    }

    // ---------- wheels ----------

    private void setupWheels() {

        Calendar now = Calendar.getInstance();

        boolean editingFixed = editing != null
                && editing.type == Alarm.TYPE_FIXED;

        int hour24 = editingFixed
                ? editing.hour
                : now.get(Calendar.HOUR_OF_DAY);

        int minute = editingFixed
                ? editing.minute
                : now.get(Calendar.MINUTE);

        String[] hours = new String[is24h ? 24 : 12];

        for (int i = 0; i < hours.length; i++) {
            hours[i] = String.format(
                    Locale.US,
                    "%02d",
                    is24h ? i : i + 1
            );
        }

        setDisplayed(pickerHour, hours);

        String[] minutes = new String[60];

        for (int i = 0; i < 60; i++) {
            minutes[i] = String.format(Locale.US, "%02d", i);
        }

        setDisplayed(pickerMinute, minutes);

        if (is24h) {

            pickerAmPm.setVisibility(View.GONE);
            pickerHour.setValue(hour24);

        } else {

            setDisplayed(pickerAmPm, new String[]{"AM", "PM"});
            pickerAmPm.setWrapSelectorWheel(false);

            int h12 = hour24 % 12;

            if (h12 == 0) h12 = 12;

            pickerHour.setValue(h12 - 1);
            pickerAmPm.setValue(hour24 >= 12 ? 1 : 0);
        }

        pickerMinute.setValue(minute);

        pickerOffset.setMinValue(0);
        pickerOffset.setMaxValue(180);

        // The picker always displays a positive number.
        // Direction is handled separately by afterFajr.
        pickerOffset.setValue(
                editing != null && editing.type == Alarm.TYPE_FAJR
                        ? Math.abs(editing.offsetMinutes)
                        : 10
        );

        for (NumberPicker p : new NumberPicker[]{
                pickerHour,
                pickerMinute,
                pickerAmPm,
                pickerOffset
        }) {
            stylePicker(p);
        }
    }

    private void setDisplayed(NumberPicker p, String[] values) {
        p.setMinValue(0);
        p.setMaxValue(values.length - 1);
        p.setDisplayedValues(values);
    }

    private void stylePicker(NumberPicker p) {
        // Prevent the keyboard from appearing when interacting with the picker.
        p.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    }

    private int selectedHour24() {

        if (is24h) {
            return pickerHour.getValue();
        }

        int h12 = pickerHour.getValue() + 1;

        return (h12 % 12)
                + (pickerAmPm.getValue() == 1 ? 12 : 0);
    }

    // ---------- Fajr direction ----------

    private void bindOffsetDirection() {

        offsetDirection.setText(
                afterFajr
                        ? "min after Fajr"
                        : "min before Fajr"
        );

        offsetDirection.setContentDescription(
                afterFajr
                        ? "Alarm rings minutes after Fajr. Tap to switch to before Fajr."
                        : "Alarm rings minutes before Fajr. Tap to switch to after Fajr."
        );
    }

    // ---------- mode switch ----------

    private void setMode(boolean fajr, boolean animate) {

        if (animate) {
            TransitionManager.beginDelayedTransition((ViewGroup) root);
        }

        fajrMode = fajr;

        wheelsFixed.setVisibility(
                fajr ? View.GONE : View.VISIBLE
        );

        wheelsFajr.setVisibility(
                fajr ? View.VISIBLE : View.GONE
        );

        preview.setVisibility(
                fajr ? View.VISIBLE : View.GONE
        );

        styleMode(modeFixed, !fajr);
        styleMode(modeFajr, fajr);

        if (fajr) {
            updatePreview();
        }
    }

    private void styleMode(TextView t, boolean selected) {

        t.setBackgroundResource(
                selected ? R.drawable.seg_selected : 0
        );

        t.setTextColor(
                ContextCompat.getColor(
                        requireContext(),
                        selected ? R.color.bg : R.color.text_secondary
                )
        );
    }

    // ---------- preview ----------

    // Shows the exact next ring time for the chosen Fajr offset.
    private void updatePreview() {

        if (!fajrMode) return;

        Context ctx = requireContext();

        Alarm tmp = new Alarm();

        tmp.type = Alarm.TYPE_FAJR;

        int offset = pickerOffset.getValue();

        // Positive = before Fajr.
        // Negative = after Fajr.
        tmp.offsetMinutes = afterFajr ? -offset : offset;

        tmp.repeatMask = repeatMask;

        SimpleDateFormat dateFmt =
                new SimpleDateFormat("dd-MM-yyyy", Locale.US);

        long t = AlarmTimes.nextTrigger(
                tmp,
                System.currentTimeMillis(),
                day -> {
                    HashMap<String, String> times =
                            manager.getCachedPrayerTimes(
                                    dateFmt.format(day.getTime())
                            );

                    return times == null ? null : times.get("Fajr");
                },
                AlarmScheduler.DAYS
        );

        if (t < 0) {
            preview.setText(
                    "Fajr times aren't loaded yet. Open the Prayer tab first."
            );
            return;
        }

        String when = DateUtils.isToday(t)
                ? "today"
                : DateUtils.isToday(t - DateUtils.DAY_IN_MILLIS)
                ? "tomorrow"
                : DateFormat.format("EEE d MMM", t).toString();

        String what;

        if (tmp.offsetMinutes == 0) {
            what = "At Fajr";
        } else {
            what = Math.abs(tmp.offsetMinutes)
                    + " min "
                    + (tmp.offsetMinutes < 0
                    ? "after Fajr"
                    : "before Fajr");
        }

        preview.setText(
                what
                        + " · rings at "
                        + DateFormat.getTimeFormat(ctx).format(new Date(t))
                        + " "
                        + when
        );
    }

    // ---------- repeat chips ----------

    private void buildChips() {

        LinearLayout container =
                root.findViewById(R.id.chips_container);

        String[] letters = {
                "M", "T", "W", "T", "F", "S", "S"
        };

        String[] names = {
                "Monday",
                "Tuesday",
                "Wednesday",
                "Thursday",
                "Friday",
                "Saturday",
                "Sunday"
        };

        float d = getResources().getDisplayMetrics().density;

        for (int i = 0; i < 7; i++) {

            FrameLayout cell = new FrameLayout(requireContext());

            cell.setLayoutParams(
                    new LinearLayout.LayoutParams(
                            0,
                            (int) (40 * d),
                            1f
                    )
            );

            TextView chip = new TextView(requireContext());

            chip.setLayoutParams(
                    new FrameLayout.LayoutParams(
                            (int) (40 * d),
                            (int) (40 * d),
                            Gravity.CENTER
                    )
            );

            chip.setGravity(Gravity.CENTER);
            chip.setText(letters[i]);
            chip.setTextSize(14);
            chip.setTypeface(null, android.graphics.Typeface.BOLD);
            chip.setContentDescription(names[i]);

            final int bit = 1 << i;

            chip.setOnClickListener(v -> {

                repeatMask ^= bit;

                styleChips();
                bindRepeat();
                updatePreview();
            });

            chips[i] = chip;

            cell.addView(chip);
            container.addView(cell);
        }

        styleChips();
    }

    private void styleChips() {

        Context ctx = requireContext();

        for (int i = 0; i < 7; i++) {

            boolean on = (repeatMask & (1 << i)) != 0;

            chips[i].setBackgroundResource(
                    on ? R.drawable.chip_on : R.drawable.chip_off
            );

            chips[i].setTextColor(
                    ContextCompat.getColor(
                            ctx,
                            on ? R.color.bg : R.color.text_secondary
                    )
            );
        }
    }

    private void bindRepeat() {

        Alarm tmp = new Alarm();
        tmp.repeatMask = repeatMask;

        repeatValue.setText(tmp.repeatSummary());
    }

    // ---------- sound ----------

    private void bindSound() {

        soundValue.setText(
                soundUri == null ? "Default" : displayName(soundUri)
        );

        soundReset.setVisibility(
                soundUri == null ? View.GONE : View.VISIBLE
        );
    }

    private String displayName(String uriString) {

        try (Cursor c = requireContext()
                .getContentResolver()
                .query(Uri.parse(uriString), null, null, null, null)) {

            if (c != null && c.moveToFirst()) {

                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);

                if (i >= 0) {
                    return c.getString(i);
                }
            }

        } catch (Exception ignored) { }

        return "Custom sound";
    }

    // ---------- save ----------

    private void save() {

        Alarm a = editing != null ? editing : new Alarm();

        a.type = fajrMode
                ? Alarm.TYPE_FAJR
                : Alarm.TYPE_FIXED;

        if (fajrMode) {

            int offset = pickerOffset.getValue();

            // Save the direction as part of the signed offset.
            a.offsetMinutes = afterFajr ? -offset : offset;

        } else {

            a.hour = selectedHour24();
            a.minute = pickerMinute.getValue();
        }

        a.repeatMask = repeatMask;

        a.label = editLabel.getText()
                .toString()
                .trim();

        a.soundUri = soundUri;

        a.enabled = true;

        if (editing == null) {
            store.add(a);
        } else {
            store.update(a);
        }

        AlarmScheduler.rescheduleAll(requireContext());

        getParentFragmentManager().setFragmentResult(
                REQUEST_KEY,
                new Bundle()
        );

        dismiss();
    }
}
