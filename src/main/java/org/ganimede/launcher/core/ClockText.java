package org.ganimede.launcher.core;

import java.util.Locale;

/** What the drawn clock says to a screen reader, where its date goes, and its size. */
public final class ClockText {
    public enum DateTarget { AGENDA, CALENDAR }

    /** "HH:MM · day, date" for the hour of day h (0-23); the 12 h clock shows 12 for midnight and noon and no leading zero. */
    public static String a11y(int h, int m, boolean h24, String day, String date) {
        int shown = h24 ? h : (h % 12 == 0 ? 12 : h % 12);
        String hs = h24 ? String.format(Locale.ROOT, "%02d", shown) : String.valueOf(shown);
        return hs + ":" + String.format(Locale.ROOT, "%02d", m) + " · " + day + ", " + date;
    }

    public static DateTarget dateTarget(boolean agendaOn) {
        return agendaOn ? DateTarget.AGENDA : DateTarget.CALENDAR;
    }

    /** The clock's size in dp (clock_dp, issue 184) is the height of the plain style; the other styles keep their proportions. */
    public static float scale(int dp) {
        return dp / 70f;
    }

    private ClockText() {}
}
