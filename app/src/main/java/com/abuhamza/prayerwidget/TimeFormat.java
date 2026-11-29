package com.abuhamza.prayerwidget;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;

import java.util.Locale;

public class TimeFormat {

    // "16:53" -> "4:53 PM", with AM/PM drawn smaller so it fits the widget
    public static CharSequence to12h(String hhmm) {
        if (hhmm == null) return "";
        try {
            String[] p = hhmm.split(":");
            int h = Integer.parseInt(p[0].trim());
            int m = Integer.parseInt(p[1].trim().substring(0, 2));
            int h12 = h % 12;
            if (h12 == 0) h12 = 12;

            String main = String.format(Locale.US, "%d:%02d", h12, m);
            String text = main + (h >= 12 ? " PM" : " AM");
            SpannableString s = new SpannableString(text);
            s.setSpan(new RelativeSizeSpan(0.65f), main.length(), text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return s;
        } catch (Exception e) {
            return hhmm;
        }
    }
}