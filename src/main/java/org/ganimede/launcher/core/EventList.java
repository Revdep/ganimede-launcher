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
    /** Rows the section shows at once; more events scroll. */
    public static final int MAX_ROWS = 3;
    /** The days the home reads, as the agenda pop-up does. */
    public static final int DAYS = 14;
    private static final long DAY = 86_400_000L;

    /**
     * The events not over yet (all-day ones are already in local days, so the same rule), as indexes in order of start.
     * No cut at {@link #MAX_ROWS}: the section scrolls.
     */
    public static int[] keep(long[] begin, long[] end, boolean[] allDay, long now) {
        List<Integer> kept = new ArrayList<>();
        for (int i = 0; i < begin.length; i++) if (end[i] > now) kept.add(i);
        kept.sort(Comparator.comparingLong(i -> begin[i])); // stable: events starting together keep their order
        return kept.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Whole days from the start of today (dayStart) to an event's start; one already started counts as today. */
    public static int daysAhead(long begin, long dayStart) {
        return begin < dayStart ? 0 : (int) ((begin - dayStart) / DAY);
    }

    /** "Now", "Today" or "Tomorrow" before the title; null when the caller shows the date and time itself. */
    public static String label(boolean allDay, long begin, long now, long dayStart) {
        int ahead = daysAhead(begin, dayStart);
        if (allDay) return ahead == 0 ? "Today" : ahead == 1 ? "Tomorrow" : null;
        return begin <= now ? "Now" : ahead == 1 ? "Tomorrow" : null;
    }

    /** How many rows the section is high for n events. */
    public static int rows(int n) { return Math.max(0, Math.min(MAX_ROWS, n)); }

    private EventList() {}
}
