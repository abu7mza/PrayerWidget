package com.abuhamza.prayerwidget;

import android.animation.ArgbEvaluator;
import android.app.Activity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;

public class BottomBar {

    public static void setup(Activity activity, ViewPager2 pager) {
        View bar = activity.findViewById(R.id.bottom_bar_content);
        View pill = activity.findViewById(R.id.tab_pill);
        ImageView[] icons = {
                activity.findViewById(R.id.icon_prayer), activity.findViewById(R.id.icon_alarms)};
        TextView[] labels = {
                activity.findViewById(R.id.label_prayer), activity.findViewById(R.id.label_alarms)};

        int active = ContextCompat.getColor(activity, R.color.accent);
        int inactive = ContextCompat.getColor(activity, R.color.text_muted);
        ArgbEvaluator evaluator = new ArgbEvaluator();

        final float[] pos = {pager.getCurrentItem()}; // e.g. 0.4 = 40% of the way to tab 1

        Runnable update = () -> {
            float tabWidth = bar.getWidth() / 2f;
            pill.setTranslationX(pos[0] * tabWidth + (tabWidth - pill.getWidth()) / 2f);
            for (int i = 0; i < 2; i++) {
                float closeness = Math.max(0f, 1f - Math.abs(pos[0] - i));
                int color = (Integer) evaluator.evaluate(closeness, inactive, active);
                icons[i].setColorFilter(color);
                labels[i].setTextColor(color);
            }
        };

        bar.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> update.run());
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageScrolled(int position, float offset, int offsetPixels) {
                pos[0] = position + offset;
                update.run();
            }
        });

        activity.findViewById(R.id.tab_prayer).setOnClickListener(v -> pager.setCurrentItem(0, true));
        activity.findViewById(R.id.tab_alarms).setOnClickListener(v -> pager.setCurrentItem(1, true));

        // Keep the bar above the system navigation bar
        View root = activity.findViewById(R.id.bottom_bar_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}