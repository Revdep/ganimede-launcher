package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.inZone;
import static org.ganimede.launcher.Expect.local;

/** Weather codes, words and dates. */
public class WxTest {
    public static void testRules() {
        eq("13°", Wx.temp(Wx.kelvinToC(285.65), false), "celsius");
        eq("32°", Wx.temp(0, true), "fahrenheit");
        eq("four", Words.hour(4), "hour");
        eq("fifteen", Words.minutes(15), "minutes");
        eq("oh five", Words.minutes(5), "minutes below ten");
        eq("forty-two", Words.number(42), "number");
        eq("o'clock", Words.minutes(0), "full hour");
        eq("midnight", Words.hour(0), "hour 0");
        eq("ventuno", Words.itNumber(21), "Italian 21");
        eq("trentotto", Words.itNumber(38), "Italian 38");
        eq("quarantatré", Words.itNumber(43), "Italian 43");
        eq("quattro", Words.italian(4, 15)[1], "Italian hour");
        eq("e quindici", Words.italian(4, 15)[2], "Italian minutes");
        eq("è l'", Words.italian(1, 0)[0], "Italian one o'clock");
    }

    /**
     * Issue 251, spec 2: "Get Breezy Weather" offers the two builds, each on Breezy's page in the repository that has it: the
     * standard one (the build Breezy's developers recommend, more weather sources) on IzzyOnDroid, the FOSS one (free sources
     * only) on F-Droid. It replaces issue 244's single link (market://, IzzyOnDroid when no store answered): a store link
     * cannot choose the repository.
     */
    public static void testGetBreezyOffersTheStandardBuildOnIzzyOnDroidAndTheFossBuildOnFDroid() {
        eq("https://apt.izzysoft.de/fdroid/index/apk/org.breezyweather", Wx.BREEZY_STANDARD, "the standard build: Breezy's page on IzzyOnDroid");
        eq("https://f-droid.org/packages/org.breezyweather/", Wx.BREEZY_FOSS, "the FOSS build: Breezy's page on F-Droid");
    }

    public static void testOwmCodesMapToTheirKind() {
        int[][] cases = {{199, 3}, {200, 8}, {299, 8}, {300, 5}, {399, 5}, {400, 3}, {500, 6}, {501, 6}, {510, 6}, {511, 7}, {512, 6},
                {599, 6}, {600, 7}, {699, 7}, {700, 4}, {799, 4}, {800, 0}, {801, 1}, {802, 2}, {803, 3}, {804, 3}};
        for (int[] c : cases) eq(c[1], Wx.owmKind(c[0]), "OpenWeatherMap " + c[0]);
    }

    public static void testAllDayEventStartsAtLocalMidnightInAnyZone() {
        // Stored at UTC midnight of 21 Nov 2026: local midnight of 21 Nov, in any time zone.
        for (String tz : new String[]{"America/Los_Angeles", "Europe/Rome", "Pacific/Auckland"})
            inZone(tz, () -> {
                java.util.Calendar l = java.util.Calendar.getInstance();
                l.setTimeInMillis(Wx.allDayToLocal(1795219200000L)); // 2026-11-21T00:00Z
                eq(21, l.get(java.util.Calendar.DAY_OF_MONTH), tz + " day");
                eq(0, l.get(java.util.Calendar.HOUR_OF_DAY), tz + " hour");
            });
    }

    public static void testDaysBetweenAcrossDst() {
        inZone("Europe/Rome", () -> {
            // Clocks go forward on 2026-03-29 (a 23-hour day) and back on 2026-10-25 (25 hours).
            eq(2, Wx.daysBetween(local(java.util.Calendar.MARCH, 28, 0, 0), local(java.util.Calendar.MARCH, 30, 0, 0)), "over the spring change");
            eq(2, Wx.daysBetween(local(java.util.Calendar.OCTOBER, 24, 0, 0), local(java.util.Calendar.OCTOBER, 26, 0, 0)), "over the autumn change");
            eq(1, Wx.daysBetween(local(java.util.Calendar.MARCH, 29, 0, 0), local(java.util.Calendar.MARCH, 29, 23, 0) + 3_600_000L), "the 23-hour day");
            eq(2, Wx.dayShift(local(java.util.Calendar.OCTOBER, 24, 20, 0), local(java.util.Calendar.OCTOBER, 26, 8, 0)), "forecast shift over the change");
        });
    }

    private static long at(int day, int h) { return local(java.util.Calendar.MARCH, day, h, 0); }

    public static void testDaysCountCalendarDaysNotHours() {
        org.ganimede.launcher.Expect.eq(1, Wx.daysBetween(at(5, 23), at(6, 1)), "two hours apart, next day");
        org.ganimede.launcher.Expect.eq(0, Wx.daysBetween(at(5, 1), at(5, 23)), "same day");
        org.ganimede.launcher.Expect.eq(-2, Wx.daysBetween(at(7, 9), at(5, 9)), "backwards");
    }

    public static void testWeatherDayShiftIsTodaysIndexInItsDays() {
        org.ganimede.launcher.Expect.eq(2, Wx.dayShift(at(3, 20), at(5, 8)), "received two days ago");
        org.ganimede.launcher.Expect.eq(0, Wx.dayShift(at(6, 8), at(5, 8)), "a clock set back never goes negative");
    }

    public static void testOnlyBreezyItselfMaySendWeather() {
        org.ganimede.launcher.Expect.yes(Wx.isBreezy("org.breezyweather") && Wx.isBreezy("org.breezyweather.fdroid"), "both builds");
        org.ganimede.launcher.Expect.yes(!Wx.isBreezy("org.breezyweather.evil") && !Wx.isBreezy("org.breezyweatherx")
                && !Wx.isBreezy(null), "a look-alike name");
    }

    public static void testWeatherKindOutOfRangeIsClamped() {
        org.ganimede.launcher.Expect.eq("☀", Wx.sym(-4), "below the table");
        org.ganimede.launcher.Expect.eq("⛈", Wx.sym(99), "above the table");
        org.ganimede.launcher.Expect.eq("Cloudy", Wx.txt(3), "a valid kind");
    }

    public static void testTemperaturesOutside150To350KAreNotWeather() {
        org.ganimede.launcher.Expect.yes(Wx.plausibleKelvin(150) && Wx.plausibleKelvin(293) && Wx.plausibleKelvin(350), "150 to 350 K");
        org.ganimede.launcher.Expect.yes(!Wx.plausibleKelvin(149.9) && !Wx.plausibleKelvin(350.1) && !Wx.plausibleKelvin(Double.NaN), "outside");
    }

    public static void testAnHourIsKeptUntilItIsOver() {
        // One rule for the reading and the pop-up (issue 202, D9): an hourly entry counts until its hour is over.
        long now = at(5, 12), hour = 3_600_000L;
        org.ganimede.launcher.Expect.yes(Wx.hourStillAhead(now - hour + 1, now), "started 59:59.999 ago: still its hour");
        org.ganimede.launcher.Expect.yes(!Wx.hourStillAhead(now - hour, now), "started exactly an hour ago: over");
        org.ganimede.launcher.Expect.yes(Wx.hourStillAhead(now + hour, now), "the next hour");
        long[] ts = {now - hour, now - hour + 1, now + hour};
        org.ganimede.launcher.Expect.eq(java.util.List.of(1, 2), Wx.nextHours(ts, now), "the strip keeps exactly the hours the reading keeps");
    }

    public static void testStaleAfterThreeHours() {
        long now = at(5, 12), hour = 3_600_000L;
        org.ganimede.launcher.Expect.yes(!Wx.stale(now - 3 * hour, now), "exactly three hours is still fresh");
        org.ganimede.launcher.Expect.yes(Wx.stale(now - 3 * hour - 1, now), "just over three hours");
    }

    public static void testDayIndexSkipsPastAndBeyondTheForecast() {
        org.ganimede.launcher.Expect.eq(0, Wx.dayIndex(0, 0, 5), "today");
        org.ganimede.launcher.Expect.eq(3, Wx.dayIndex(2, 1, 5), "shifted by the age of the data");
        org.ganimede.launcher.Expect.eq(-1, Wx.dayIndex(-1, 0, 5), "a day in the past");
        org.ganimede.launcher.Expect.eq(-1, Wx.dayIndex(4, 1, 5), "index equal to the length");
        org.ganimede.launcher.Expect.eq(4, Wx.dayIndex(3, 1, 5), "last day");
    }

    // ---- issue 202: the pop-up "a schede"

    public static void testWeekBarScale() {
        // Week 4-16°, a day 6-15°, a bar 90 wide: (6-4)/12*90 = 15, (15-4)/12*90 = 82.5, now 12° at (12-4)/12*90 = 60.
        org.ganimede.launcher.Expect.near(15f, Wx.barX(6, 4, 16, 90), "the day's min on the week's scale");
        org.ganimede.launcher.Expect.near(82.5f, Wx.barX(15, 4, 16, 90), "the day's max on the week's scale");
        org.ganimede.launcher.Expect.near(60f, Wx.barX(12, 4, 16, 90), "now on today's bar");
        org.ganimede.launcher.Expect.near(0f, Wx.barX(4, 4, 16, 90), "the week's lowest at the start");
        org.ganimede.launcher.Expect.near(90f, Wx.barX(16, 4, 16, 90), "the week's highest at the end");
    }

    public static void testWeekBarWithEveryDayTheSame() {
        float x = Wx.barX(10, 10, 10, 90);
        org.ganimede.launcher.Expect.yes(!Float.isNaN(x) && x >= 0 && x <= 90, "a week of 10-10°: no division by zero, on the bar: " + x);
    }

    public static void testNowOutsideTheWeekStaysOnTheEdge() {
        org.ganimede.launcher.Expect.near(90f, Wx.barX(20, 4, 16, 90), "20° on a 4-16° week: the end");
        org.ganimede.launcher.Expect.near(0f, Wx.barX(-3, 4, 16, 90), "-3° on a 4-16° week: the start");
    }

    public static void testNextRainHour() {
        long now = at(5, 12) + 40 * 60_000L, hour = 3_600_000L, h12 = at(5, 12);
        long[] ts = {h12, h12 + hour, h12 + 2 * hour, h12 + 3 * hour, h12 + 4 * hour};
        org.ganimede.launcher.Expect.eq(3, Wx.rainHour(ts, new int[]{-1, 0, 20, 60, 80}, now), "the first hour at 50% or more: the 60");
        org.ganimede.launcher.Expect.eq(2, Wx.rainHour(ts, new int[]{0, 49, 50, 90, 0}, now), "50% counts, 49% does not");
        org.ganimede.launcher.Expect.eq(-1, Wx.rainHour(ts, new int[]{0, 10, 20, 49, -1}, now), "none at 50%: no rain hour");
        org.ganimede.launcher.Expect.eq(0, Wx.rainHour(ts, new int[]{70, 0, 0, 0, 0}, now), "the hour we are in counts");
    }

    public static void testRainInAnHourAlreadyOverDoesNotCount() {
        long now = at(5, 12) + 40 * 60_000L, hour = 3_600_000L, h11 = at(5, 11);
        org.ganimede.launcher.Expect.eq(-1, Wx.rainHour(new long[]{h11, h11 + hour, h11 + 2 * hour}, new int[]{90, 10, 20}, now),
                "90% at 11:00, seen at 12:40: that hour is over");
    }

    public static void testFirstHourIsNow() {
        long hour = 3_600_000L, h12 = at(5, 12);
        long[] ts = {h12, h12 + hour, h12 + 2 * hour};
        org.ganimede.launcher.Expect.eq(java.util.List.of(0, 1, 2), Wx.nextHours(ts, h12 + 40 * 60_000L), "at 12:40 the strip starts at 12:00");
        org.ganimede.launcher.Expect.yes(Wx.isNow(ts[0], h12 + 40 * 60_000L), "12:00 is «Ora» at 12:40");
        org.ganimede.launcher.Expect.yes(!Wx.isNow(ts[1], h12 + 40 * 60_000L), "13:00 is not «Ora» at 12:40");
        long[] withEleven = {h12 - hour, h12, h12 + hour};
        org.ganimede.launcher.Expect.eq(java.util.List.of(1, 2), Wx.nextHours(withEleven, h12), "at 12:00 the 11:00 hour is over, not «Ora»");
        org.ganimede.launcher.Expect.yes(!Wx.isNow(h12 - hour, h12) && Wx.isNow(h12, h12), "at 12:00 «Ora» is 12:00");
        org.ganimede.launcher.Expect.yes(Wx.isNow(h12, h12 + hour - 1) && !Wx.isNow(h12, h12 + hour), "12:00 is «Ora» until 12:59:59.999");
        org.ganimede.launcher.Expect.yes(!Wx.isNow(h12 + 2 * hour, h12 + 40 * 60_000L), "data starting at 14:00, seen at 12:40: no «Ora»");
    }

    public static void testAtMostTwelveHours() {
        long hour = 3_600_000L, h12 = at(5, 12);
        long[] ts = new long[20];
        for (int i = 0; i < ts.length; i++) ts[i] = h12 + i * hour;
        java.util.List<Integer> twelve = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) twelve.add(i);
        org.ganimede.launcher.Expect.eq(twelve, Wx.nextHours(ts, h12 + 10 * 60_000L), "twenty hours sent: the first twelve");
        org.ganimede.launcher.Expect.eq(java.util.List.of(), Wx.nextHours(new long[0], h12), "no hours: an empty strip");
    }

    public static void testUvLevelOnTheWhoScale() {
        double[] uv = {0, 2, 2.4, 2.5, 3, 5, 5.5, 7, 8, 10, 10.5, 11, 14};
        String[] level = {"Low", "Low", "Low", "Moderate", "Moderate", "Moderate", "High", "High", "Very high", "Very high", "Extreme", "Extreme", "Extreme"};
        for (int i = 0; i < uv.length; i++)
            org.ganimede.launcher.Expect.eq(level[i], Wx.uvTxt(uv[i]), "UV " + uv[i] + ", shown rounded: 0-2 low, 3-5 moderate, 6-7 high, 8-10 very high, 11+ extreme");
    }

    // ---- issue 202, second round

    /** Hue in degrees, for "the same tint, only darker". */
    private static float hue(int c) {
        return java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null)[0] * 360;
    }

    /** The forecast card's ground: the faint fill over the dialog's sheet, over the backdrop worst for the palette's text. */
    private static int cardGround(UiPalette pal) {
        int worst = Colors.luminance(pal.text) > 0.5f ? Colors.WHITE : 0xFF000000;
        return Colors.over(pal.faint, Colors.over(pal.sheet, worst));
    }

    public static void testWarmAndRainStayAsChosenAtNight() {
        UiPalette night = UiPalette.of(true);
        for (boolean text : new boolean[]{true, false}) {
            org.ganimede.launcher.Expect.eq(0xFFF2B66D, Wx.ink(0xFFF2B66D, night, text), "decision e: the warm orange unchanged at night (text " + text + ")");
            org.ganimede.launcher.Expect.eq(0xFF7FB4F0, Wx.ink(0xFF7FB4F0, night, text), "decision e: the rain blue unchanged at night (text " + text + ")");
        }
    }

    public static void testWarmAndRainTextReadByDay() {
        UiPalette day = UiPalette.of(false);
        int card = cardGround(day);
        for (int fixed : new int[]{0xFFF2B66D, 0xFF7FB4F0}) {
            int ink = Wx.ink(fixed, day, true);
            org.ganimede.launcher.Expect.yes(Colors.contrast(ink, card) >= 4.5, String.format(
                    "decision e: #%06X as text reads 4.5:1 on the day card #%06X, got #%06X at %.2f:1", fixed & 0xFFFFFF, card & 0xFFFFFF, ink & 0xFFFFFF, Colors.contrast(ink, card)));
            org.ganimede.launcher.Expect.yes(Math.abs(hue(ink) - hue(fixed)) < 8, String.format(
                    "the same tint, darkened: hue %.0f° for #%06X, got %.0f°", hue(fixed), fixed & 0xFFFFFF, hue(ink)));
        }
    }

    public static void testWarmAndRainGraphicsReadByDayOnTheCardAndOnTheirTrack() {
        UiPalette day = UiPalette.of(false);
        int card = cardGround(day), track = Colors.over(day.line, card); // the min–max span and the rain fill lie on a track
        for (int fixed : new int[]{0xFFF2B66D, 0xFF7FB4F0}) {
            int ink = Wx.ink(fixed, day, false);
            org.ganimede.launcher.Expect.yes(Colors.contrast(ink, card) >= 3, String.format(
                    "decision e: #%06X as curve, dot or bar reads 3:1 on the day card, got #%06X at %.2f:1", fixed & 0xFFFFFF, ink & 0xFFFFFF, Colors.contrast(ink, card)));
            org.ganimede.launcher.Expect.yes(Colors.contrast(ink, track) >= 3, String.format(
                    "D3: #%06X as span or fill reads 3:1 on its track #%06X, got #%06X at %.2f:1", fixed & 0xFFFFFF, track & 0xFFFFFF, ink & 0xFFFFFF, Colors.contrast(ink, track)));
            org.ganimede.launcher.Expect.yes(Math.abs(hue(ink) - hue(fixed)) < 8, String.format(
                    "the same tint, darkened: hue %.0f° for #%06X, got %.0f°", hue(fixed), fixed & 0xFFFFFF, hue(ink)));
        }
    }

    // D13: which detail tiles the pop-up shows, from the stored values (hum and wind -1 when missing, uv NaN when absent,
    // rise and set 0 when absent: what the shell reads with optInt/optDouble/optLong).

    private static final long RISE = 1_796_455_800_000L, SET = 1_796_488_200_000L; // 2026-12-05 07:30Z and 16:30Z

    public static void testEveryTileWithItsData() {
        org.ganimede.launcher.Expect.eq(java.util.List.of(Wx.Tile.HUMIDITY, Wx.Tile.WIND, Wx.Tile.UV, Wx.Tile.SUN),
                Wx.tiles(72, 14.4, 2.6, RISE, SET), "humidity, wind, UV, sunrise · sunset, in this order");
    }

    public static void testATileWithoutDataIsNotThere() {
        org.ganimede.launcher.Expect.eq(java.util.List.of(Wx.Tile.WIND, Wx.Tile.SUN), Wx.tiles(-1, 14.4, Double.NaN, RISE, SET),
                "no humidity, no UV: the others close up, in order");
        org.ganimede.launcher.Expect.eq(java.util.List.of(Wx.Tile.HUMIDITY, Wx.Tile.UV), Wx.tiles(72, -1, 2.6, 0, 0),
                "no wind, no sun times");
        org.ganimede.launcher.Expect.eq(java.util.List.of(Wx.Tile.HUMIDITY), Wx.tiles(72, -1, Double.NaN, RISE, 0),
                "a sunrise without its sunset makes no sunrise · sunset tile");
        org.ganimede.launcher.Expect.eq(java.util.List.of(), Wx.tiles(-1, -1, Double.NaN, 0, 0), "no data at all: no tiles");
    }

    public static void testZeroIsATileValue() {
        org.ganimede.launcher.Expect.eq(java.util.List.of(Wx.Tile.HUMIDITY, Wx.Tile.WIND, Wx.Tile.UV), Wx.tiles(0, 0, 0, 0, 0),
                "0% humidity, calm wind and UV 0 at night are values: their tiles show");
    }
}
