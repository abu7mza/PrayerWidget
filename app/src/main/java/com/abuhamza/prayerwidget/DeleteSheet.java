package com.abuhamza.prayerwidget;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

public class DeleteSheet extends DialogFragment {
    public static final String REQUEST_KEY = "delete_alarm";
    public static final String RESULT_ID = "alarm_id";
    private static final String ARG_ID = "id";
    private static final String ARG_SUMMARY = "summary";

    public static DeleteSheet newInstance(int alarmId, String summary) {
        DeleteSheet sheet = new DeleteSheet();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, alarmId);
        args.putString(ARG_SUMMARY, summary);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public int getTheme() { return R.style.SheetDialog; }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.sheet_delete, container, false);
        Bundle args = requireArguments();

        ((TextView) v.findViewById(R.id.sheet_subtitle)).setText(args.getString(ARG_SUMMARY));
        v.findViewById(R.id.btn_cancel).setOnClickListener(x -> dismiss());
        v.findViewById(R.id.btn_delete).setOnClickListener(x -> {
            Bundle result = new Bundle();
            result.putInt(RESULT_ID, args.getInt(ARG_ID));
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
            dismiss();
        });

        Sheets.applyBottomInset(v);
        return v;
    }

    @Override
    public void onStart() {
        super.onStart();
        Sheets.layoutAtBottom(getDialog());
    }
}