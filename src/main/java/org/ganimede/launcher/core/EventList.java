package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The home's calendar section: which events it lists, how each is labelled and how many rows it is high. */
public final class EventList {
    /** Shared by Settings, Home and Backup: the section's background colour and its opacity (0-100). */
    public static final String BACKGROUND_KEY = "event_bg", ALPHA_KEY = "event_alpha";
    /** The section starts see-through, as the line it replaces was. */
    public static final int DEFAULT_ALPHA = 0;
    /** Rows the section shows at once; the pop-up agenda lists the rest. */
    public static final int MAX_ROWS = 3;
    /** The days the home reads, as the agenda pop-up does. */
    public static final int DAYS = 14;

    /** From this opacity (%) the background, not the wallpaper, is what the text sits on. */
    public static final int COVERS = 50;

    /** The events not over yet (end > now, the one place that decides), as indexes in order of start. */
    public static int[] keep(long[] begin, long[] end, long now) {
        List<Integer> kept = new ArrayList<>();
        for (int i = 0; i < begin.length; i++) if (end[i] > now) kept.add(i);
        kept.sort(Comparator.comparingLong(i -> begin[i])); // stable: events starting together keep their order
        return kept.stream().mapToInt(Integer::intValue).toArray();
    }

    /** "Now", "Today" or "Tomorrow" before the title (calendar days, never 24-hour blocks); null when the caller shows the date and time. */
    public static String label(boolean allDay, long begin, long now) {
        int ahead = Wx.daysBetween(now, begin);
        if (ahead <= 0) return allDay ? "Today" : begin <= now ? "Now" : null;
        return ahead == 1 ? "Tomorrow" : null;
    }

    /** The text colour: the home's own over the wallpaper, the one readable on the background once it covers. */
    public static int textColor(int alpha, int homeText, int backgroundText) {
        return alpha >= COVERS ? backgroundText : homeText;
    }

    /** The home's text shadow only helps over the wallpaper. */
    public static boolean shadowed(int alpha, boolean homeShadow) {
        return homeShadow && alpha < COVERS;
    }

    /** How many rows the section is high for n events. */
    public static int rows(int n) { return Math.max(0, Math.min(MAX_ROWS, n)); }

    private EventList() {}
}
