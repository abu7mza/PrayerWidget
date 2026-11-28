
package com.abuhamza.prayerwidget;

public class Alarm {

    public static final int TYPE_FIXED = 0;
    public static final int TYPE_FAJR = 1;

    public static final int EVERY_DAY = 0x7F;

    public int id;
    public String label = "";

    public int type = TYPE_FIXED;

    public int hour;
    public int minute;

    // TYPE_FAJR:
    // Positive = minutes BEFORE Fajr.
    // Negative = minutes AFTER Fajr.
    // Zero = exactly at Fajr.
    public int offsetMinutes;

    public int repeatMask;

    public boolean enabled = true;

    public String soundUri;

    // calendarDow is Calendar.SUNDAY (1) ... Calendar.SATURDAY (7)
    public boolean repeatsOn(int calendarDow) {
        return (repeatMask & (1 << ((calendarDow + 5) % 7))) != 0;
    }

    public String repeatSummary() {

        if (repeatMask == 0) return "Once";

        if (repeatMask == EVERY_DAY) return "Every day";

        if (repeatMask == 31) return "Weekdays";

        if (repeatMask == 96) return "Weekends";

        String[] names = {
                "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
        };

        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < 7; i++) {

            if ((repeatMask & (1 << i)) != 0) {

                if (sb.length() > 0) {
                    sb.append(", ");
                }

                sb.append(names[i]);
            }
        }

        return sb.toString();
    }

    // Text for the "follows Fajr" pill, or null for fixed-time alarms.
    public String pillText() {

        if (type != TYPE_FAJR) return null;

        if (offsetMinutes == 0) {
            return "Follows Fajr · at Fajr";
        }

        String direction = offsetMinutes < 0
                ? "after"
                : "before";

        return "Follows Fajr · "
                + Math.abs(offsetMinutes)
                + " min "
                + direction;
    }
}
