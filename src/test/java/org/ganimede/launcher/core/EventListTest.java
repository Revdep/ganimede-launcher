package org.ganimede.launcher.core;

import static java.util.Calendar.MARCH;
import static java.util.Calendar.OCTOBER;
import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.inZone;
import static org.ganimede.launcher.Expect.local;

/** Issue 111: which events the home's calendar section lists, how each is labelled, how many rows it takes. */
public class EventListTest {
    private static final long M = 60_000L, H = 60 * M, DAY = 24 * H;
    /** keep() only compares instants: any fixed now will do, no time zone involved. */
    private static final long NOW = 5 * DAY + 9 * H;

    /** Input in no particular order: 0 D, 1 E (over), 2 A, 3 C, 4 B. */
    public static void testKeepsEveryEventNotYetOverInStartOrder() {
        long[] begin = {NOW + 5 * H, NOW - 2 * H, NOW - 10 * M, NOW + 3 * H, NOW - 5 * M};
        long[] end = {NOW + 6 * H, NOW - H, NOW + 50 * M, NOW + 4 * H, NOW + 55 * M};
        eq(new int[]{2, 4, 3, 0}, EventList.keep(begin, end, NOW),
                "A, B (running), C, D by start; E is over; no cut here: the pop-up lists them all, the home shows rows(n)");
    }

    public static void testAnEventEndingExactlyNowIsOver() {
        eq(new int[0], EventList.keep(new long[]{NOW - H}, new long[]{NOW}, NOW), "end == now: over");
    }

    public static void testNothingToKeep() {
        eq(new int[0], EventList.keep(new long[0], new long[0], NOW), "no events, no rows");
    }

    /** All-day events are already in local days (Agenda), so the same end > now rule keeps them. */
    public static void testAllDayEventsOfTodayAndTomorrowAreKept() {
        long dayStart = 5 * DAY;
        long[] begin = {dayStart + DAY, dayStart};
        long[] end = {dayStart + 2 * DAY, dayStart + DAY};
        eq(new int[]{1, 0}, EventList.keep(begin, end, NOW),
                "today's all-day event first, then tomorrow's: the window is 14 days, not the rest of today");
    }

    /** Thursday 5 March 2026, 09:00 in Rome; days are calendar days (Wx.daysBetween), never 24-hour blocks. */
    public static void testLabels() {
        inZone("Europe/Rome", () -> {
            long now = local(MARCH, 5, 9, 0);
            eq("Now", EventList.label(false, now - 10 * M, now), "started 10 minutes ago");
            eq("Now", EventList.label(false, local(MARCH, 4, 20, 0), now), "started yesterday evening and still going");
            eq(null, EventList.label(false, now + 3 * H, now), "later today: the caller shows the time");
            eq("Today", EventList.label(true, local(MARCH, 5, 0, 0), now), "all day, today");
            eq("Today", EventList.label(true, local(MARCH, 4, 0, 0), now), "all day from yesterday, still on today");
            eq("Tomorrow", EventList.label(true, local(MARCH, 6, 0, 0), now), "all day, tomorrow");
            eq("Tomorrow", EventList.label(false, local(MARCH, 6, 5, 0), now), "timed, 05:00 tomorrow");
            eq(null, EventList.label(false, local(MARCH, 8, 9, 0), now), "three days away: the caller shows the date");
        });
    }

    /** Clocks go back on Sunday 25 October 2026 in Rome: that day has 25 hours. */
    public static void testTomorrowAcrossTheAutumnChange() {
        inZone("Europe/Rome", () -> {
            long now = local(OCTOBER, 24, 9, 0);
            eq("Tomorrow", EventList.label(false, local(OCTOBER, 25, 23, 30), now),
                    "23:30 on the 25-hour Sunday is tomorrow, though 48.5 hours after Saturday's midnight");
        });
    }

    /** Clocks go forward on Sunday 29 March 2026 in Rome: that day has 23 hours. */
    public static void testTomorrowAcrossTheSpringChange() {
        inZone("Europe/Rome", () -> {
            long now = local(MARCH, 29, 9, 0);
            eq("Tomorrow", EventList.label(false, local(MARCH, 30, 0, 30), now),
                    "00:30 on Monday is tomorrow, though only 23.5 hours after Sunday's midnight");
            eq("Tomorrow", EventList.label(true, local(MARCH, 30, 0, 0), now),
                    "Monday's all-day event is tomorrow, though it starts 23 hours after Sunday's midnight");
        });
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

    /**
     * Review of 111 (platform P1): white home text on a white opaque background is unreadable. From half opacity up the
     * background decides the text colour (FolderLook.text(), as folders and the widget panel do) and the home's shadow goes.
     */
    public static void testTheBackgroundDecidesTheTextOnceItCovers() {
        eq(50, EventList.COVERS, "half opaque: from here the background is what the text sits on");
        eq(Colors.WHITE, EventList.textColor(0, Colors.WHITE, Colors.INK), "see-through: the home's own text colour");
        eq(Colors.WHITE, EventList.textColor(49, Colors.WHITE, Colors.INK), "49 %: still the home's text colour");
        eq(Colors.INK, EventList.textColor(50, Colors.WHITE, Colors.INK), "50 %: the colour readable on the background");
        eq(Colors.INK, EventList.textColor(100, Colors.WHITE, Colors.INK), "opaque: the colour readable on the background");
    }

    public static void testTheHomeShadowOnlyOnTheWallpaper() {
        eq(true, EventList.shadowed(0, true), "see-through, light home text: the home's shadow");
        eq(true, EventList.shadowed(49, true), "49 %: still over the wallpaper");
        eq(false, EventList.shadowed(50, true), "50 %: no shadow on the background");
        eq(false, EventList.shadowed(0, false), "dark home text never had a shadow");
    }
}
