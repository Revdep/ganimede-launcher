package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;

/** The words a screen reader gets for the drawn clock, where the date tap goes, and which size applies in which mode. */
public class ClockTextTest {
    public static void testTwentyFourHourClockPadsTheHour() {
        eq("00:05 · Friday, November 28", ClockText.a11y(0, 5, true, "Friday", "November 28"), "midnight in 24 h");
        eq("09:30 · Friday, November 28", ClockText.a11y(9, 30, true, "Friday", "November 28"), "a single-digit hour keeps its zero");
    }

    public static void testTwelveHourClockHasNoZeroAndNoZeroHour() {
        eq("12:05 · Friday, November 28", ClockText.a11y(0, 5, false, "Friday", "November 28"), "midnight is 12");
        eq("12:00 · Friday, November 28", ClockText.a11y(12, 0, false, "Friday", "November 28"), "noon is 12");
        eq("9:30 · Friday, November 28", ClockText.a11y(9, 30, false, "Friday", "November 28"), "no leading zero");
        eq("1:07 · Friday, November 28", ClockText.a11y(13, 7, false, "Friday", "November 28"), "afternoon wraps");
    }

    public static void testDateOpensTheAgendaOrElseTheCalendar() {
        eq(ClockText.DateTarget.AGENDA, ClockText.dateTarget(true), "agenda on");
        eq(ClockText.DateTarget.CALENDAR, ClockText.dateTarget(false), "agenda off");
    }

    public static void testClassicIgnoresTheListOnlySize() {
        for (int size : new int[]{40, 100, 160}) near(1f, ClockText.scale(true, size), "classic block at " + size);
        near(0.4f, ClockText.scale(false, 40), "list at 40");
        near(1.6f, ClockText.scale(false, 160), "list at 160");
    }
}
