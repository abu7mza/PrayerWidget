package com.abuhamza.prayerwidget;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class Sheets {

    // Full width, as tall as its content, stuck to the bottom of the screen
    public static void layoutAtBottom(Dialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        Window w = dialog.getWindow();
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
    }

    // Adds the navigation-bar height to the sheet's bottom padding
    public static void applyBottomInset(View root) {
        final int base = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(),
                    base + bars.bottom);
            return insets;
        });
    }
}