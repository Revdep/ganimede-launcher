package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Issue 111: which events the home's calendar section lists, how each is labelled, how many rows it takes. */
public class EventListTest {
    private static final long M = 60_000L, H = 60 * M, DAY = 24 * H;
    /** 09:00 of a day whose midnight is dayStart. */
    private static final long DAY_START = 5 * DAY, NOW = DAY_START + 9 * H;

    /** Input in no particular order: 0 D, 1 E (over), 2 A, 3 C, 4 B. */
    public static void testKeepsEveryEventNotYetOverInStartOrder() {
        long[] begin = {NOW + 5 * H, NOW - 2 * H, NOW - 10 * M, NOW + 3 * H, NOW - 5 * M};
        long[] end = {NOW + 6 * H, NOW - H, NOW + 50 * M, NOW + 4 * H, NOW + 55 * M};
        boolean[] allDay = new boolean[5];
        eq(new int[]{2, 4, 3, 0}, EventList.keep(begin, end, allDay, NOW),
                "A, B (running), C, D by start; E is over; no cut at three (the section scrolls)");
    }

    public static void testAnEventEndingExactlyNowIsOver() {
        eq(new int[0], EventList.keep(new long[]{NOW - H}, new long[]{NOW}, new boolean[1], NOW), "end == now: over");
    }

    public static void testNothingToKeep() {
        eq(new int[0], EventList.keep(new long[0], new long[0], new boolean[0], NOW), "no events, no rows");
    }

    public static void testAllDayEventsOfTodayAndTomorrowAreKept() {
        long[] begin = {DAY_START + DAY, DAY_START};
        long[] end = {DAY_START + 2 * DAY, DAY_START + DAY};
        eq(new int[]{1, 0}, EventList.keep(begin, end, new boolean[]{true, true}, NOW),
                "today's all-day event first, then tomorrow's: the window is 14 days, not the rest of today");
    }

    public static void testLabels() {
        eq("Now", EventList.label(false, NOW - 10 * M, NOW, DAY_START), "started 10 minutes ago");
        eq("Now", EventList.label(false, DAY_START - H, NOW, DAY_START), "started yesterday and still going");
        eq(null, EventList.label(false, NOW + 3 * H, NOW, DAY_START), "later today: the caller shows the time");
        eq("Today", EventList.label(true, DAY_START, NOW, DAY_START), "all day, today");
        eq("Tomorrow", EventList.label(true, DAY_START + DAY, NOW, DAY_START), "all day, tomorrow");
        eq("Tomorrow", EventList.label(false, NOW + 20 * H, NOW, DAY_START), "timed, 05:00 tomorrow");
        eq(null, EventList.label(false, NOW + 3 * DAY, NOW, DAY_START), "three days away: the caller shows the date");
    }

    public static void testDaysAhead() {
        eq(0, EventList.daysAhead(DAY_START, DAY_START), "first millisecond of today");
        eq(0, EventList.daysAhead(DAY_START + DAY - 1, DAY_START), "last millisecond of today");
        eq(1, EventList.daysAhead(DAY_START + DAY, DAY_START), "first millisecond of tomorrow");
        eq(3, EventList.daysAhead(DAY_START + 3 * DAY + 5 * H, DAY_START), "three days on");
        eq(0, EventList.daysAhead(DAY_START - H, DAY_START), "started yesterday: counts as today");
    }

    public static void testVisibleRowsAreAtMostThree() {
        int[] want = {0, 1, 2, 3, 3};
        int[] have = {0, 1, 2, 3, 7};
        for (int i = 0; i < have.length; i++) eq(want[i], EventList.rows(have[i]), "rows for " + have[i] + " events");
        eq(0, EventList.rows(-1), "a negative count is no rows");
    }

    /** The names Settings, Home and Backup share; the same strings are written by the instrumented flows. */
    public static void testTheLookKeys() {
        eq("event_bg", EventList.BACKGROUND_KEY, "background colour key");
        eq("event_alpha", EventList.ALPHA_KEY, "background opacity key");
    }
}
