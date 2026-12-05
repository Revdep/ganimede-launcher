package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;

import java.util.List;

/** The words a screen reader gets for the drawn clock, where the date tap goes. */
public class ClockTextTest {
    /** Rule 27: the mark is outside SettingsZoom, so its width is already in miniature pixels (368 * .65 = 239). */
    public static void testEachClockFontDrawsOnlyTheTimeAndItsPreviewMarkKeepsTheHomeProportions() {
        String[] styles = {"electroharmonix", "bebas-neue", "blackout", "big3", "ios4", "ios5", "ios6"};
        String[] files = {"Electroharmonix.otf", "BebasNeue-Regular.ttf", "BlackoutMidnight.ttf", "outward-block.ttf",
                "TulpenOne-Regular.ttf", "outward-block.ttf", "SairaExtraCondensed-ExtraBold.ttf"};
        for (int i = 0; i < styles.length; i++) {
            String style = styles[i];
            eq("fonts/" + files[i], Fonts.clock(style).orElseThrow().asset(), style + " uses its own bundled face");
            eq(false, ClockFit.drawsDate(style), style + " leaves the date in the weather line");
            eq(style.equals("big3") ? new String[]{"18", "08"} : new String[]{"18:08"},
                    ClockText.timeLines(style, "18", "08"), style + " draws the complete time");
            int height = 72 * ClockText.timeRows(style);
            eq(new int[]{16, 40, 368, height}, Bricks.previewMark(16, 40, 368, height, 1), style + " at Home scale");
            eq(new int[]{10, 26, 239, style.equals("big3") ? 94 : 47},
                    Bricks.previewMark(16, 40, 368, height, .65f), style + " in a 65% miniature");
            eq(new int[]{5, 12, 110, style.equals("big3") ? 43 : 22},
                    Bricks.previewMark(16, 40, 368, height, .3f), style + " in a 30% miniature");
        }
    }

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

    public static void testTheApprovedStylesFollowTheFontStylesOf187() {
        eq(List.of("overlap=Overlap", "basic=Basic", "dayofweek=Day of week", "vertical=Vertical", "horizontal=Horizontal",
                "electroharmonix=Electroharmonix", "bebas-neue=Bebas Neue", "blackout=Blackout", "big3=Big 3",
                "ios4=iOS 4", "ios5=iOS 5", "ios6=iOS 6", "words=Words", "flip=Flip", "analog=Analog", "none=No clock"),
                FontsTest.pairs(ClockText.STYLES, ClockText.NAMES), "the carousel's saved values and labels, without a second Samurai");
    }

    public static void testBig3PutsTheHoursAboveTheMinutesWithoutAColonOrDate() {
        eq(new String[]{"18", "08"}, ClockText.timeLines("big3", "18", "08"), "hours first, padded minutes second");
        eq(new String[]{"9", "07"}, ClockText.timeLines("big3", "9", "07"), "12-hour time keeps its unpadded hour");
        eq(2, ClockText.timeRows("big3"), "measurement reserves both lines");
        near(144, 70 * ClockText.timeRows("big3") * ClockText.scale(72), "the user's 72 dp size has a 144 sp two-line box");
        for (String style : new String[]{"electroharmonix", "bebas-neue", "blackout", "ios4", "ios5", "ios6"}) {
            eq(new String[]{"18:08"}, ClockText.timeLines(style, "18", "08"), style + " draws the time on one line");
            eq(1, ClockText.timeRows(style), style + " keeps Basic's height");
        }
        for (String style : new String[]{"big3", "ios4", "ios5", "ios6"})
            eq(false, ClockFit.drawsDate(style), style + " leaves the date in the date/weather line");
    }
}
