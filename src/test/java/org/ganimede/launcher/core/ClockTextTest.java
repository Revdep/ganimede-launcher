package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;

/** The words a screen reader gets for the drawn clock, where the date tap goes. */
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

    public static void testTheClockFollowsItsSizeSetting() {
        near(1f, ClockText.scale(70), "70 dp: the plain clock's own 70 sp height");
        near(40 / 70f, ClockText.scale(40), "at 40 dp");
        near(160 / 70f, ClockText.scale(160), "at 160 dp");
    }
}
