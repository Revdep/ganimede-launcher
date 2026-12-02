package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/** Customize's Undo. */
public class BricksTest {
    public static void testCancelRestoresEveryThemeKey() {
        for (String k : Preferences.THEME_KEYS) yes(Preferences.UNDO_KEYS.contains(k), "undo covers theme key " + k);
    }

    private static Bricks.Spec spec(String id) {
        for (Bricks.Spec s : Bricks.of()) if (s.id().equals(id)) return s;
        throw new AssertionError("no brick " + id);
    }

    public static void testTable() {
        eq("clock", Bricks.of()[0].id(), "the home starts with the clock");
        eq(6, Bricks.of().length, "clock, date and weather, media player, next events, apps, alphabet");
    }

    /** Issue 111: the calendar section moves and sizes like the other bricks, its text in sp from the 15 sp it had. */
    public static void testEventSpec() {
        Bricks.Spec e = spec("event");
        eq("event_offset", e.kx(), "own x key");
        eq("list_event_y", e.ky(), "own y key");
        eq("event_size", e.ksize(), "own size key");
        eq(Bricks.START, e.edge(), "counts from the start edge");
        eq(1, e.sstep(), "font in whole sp");
        eq(12, e.smin(), "font lowest");
        eq(24, e.smax(), "font highest");
        eq(15, e.sdef(), "font default is the 15 sp of today");
        eq(" sp", e.unit(), "font unit");
        eq(600, e.ymax(), "y limit as the line's");
    }

    public static void testEventArrowsMoveFourDpAndClamp() {
        Bricks.Spec e = spec("event");
        int[] p = Bricks.arrow(e, 40, 0, 1, 0, false);
        eq(44, p[0], "right: 4 dp");
        p = Bricks.arrow(e, p[0], p[1], 0, -1, false);
        p = Bricks.arrow(e, p[0], p[1], 0, -1, false);
        eq(-8, p[1], "two arrows up");
        eq(44, p[0], "y arrows leave x alone");
        eq(600, Bricks.clampY(e, 9999), "y limit");
        eq(-600, Bricks.clampY(e, -9999), "y limit");
        eq(240, Bricks.clampX(e, 9999), "x limit at the edge");
        eq(4, Bricks.clampX(e, -9999), "x never closer than 4 dp to the edge");
        eq(24, Bricks.clampSize(e, 99), "font limit");
        eq(12, Bricks.clampSize(e, 1), "font limit");
        int[] reset = Bricks.arrow(e, 100, 50, 0, 0, false);
        eq(40, reset[0], "reset x");
        eq(0, reset[1], "reset y");
    }

    public static void testAppsOffsetStartsFromTheEffectiveValue() {
        Bricks.Spec apps = spec("apps");
        eq(58, Bricks.effective(apps, 4), "an old apps_offset 4 counts as 58");
        eq(62, Bricks.arrow(apps, 58, 0, 1, 0, false)[0], "one arrow to the right from the effective offset saves 62");
        eq(58, Bricks.clampX(apps, 0), "apps never sit inside the 58 dp zone");
        eq(58, Bricks.effective(apps, 40), "a stored 40 is inside the zone too");
        eq(60, Bricks.effective(apps, 60), "a stored 60 is kept");
    }

    public static void testArrowsMoveFourDpAndClamp() {
        Bricks.Spec line = spec("line");
        int[] p = Bricks.arrow(line, 40, 0, 0, -1, false);
        p = Bricks.arrow(line, p[0], p[1], 0, -1, false);
        eq(-8, p[1], "two arrows up");
        eq(40, p[0], "y arrows leave x alone");
        eq(600, Bricks.clampY(line, 9999), "y limit");
        eq(-600, Bricks.clampY(line, -9999), "y limit");
        eq(160, Bricks.clampY(spec("alpha"), 999), "alphabet y limit");
        eq(-160, Bricks.clampY(spec("alpha"), -999), "alphabet y limit");
        eq(160, Bricks.clampSize(spec("clock"), 999), "clock size limit");
        eq(40, Bricks.clampSize(spec("clock"), 1), "clock size limit");
        eq(20, Bricks.clampSize(spec("apps"), 1), "icon size lowest value");
        eq(80, Bricks.clampSize(spec("apps"), 999), "icon size highest value");
    }

    public static void testRightIsMirroredForLeftHandedUse() {
        Bricks.Spec alpha = spec("alpha");
        eq(-1, Bricks.right(alpha, false), "alphabet counts from the end edge");
        eq(1, Bricks.right(alpha, true), "mirrored for left-handed use");
        eq(1, Bricks.right(spec("clock"), false), "start edge");
        eq(-1, Bricks.right(spec("clock"), true), "start edge mirrored");
        eq(10, Bricks.arrow(alpha, 14, 0, 1, 0, false)[0], "the alphabet moves the other way for the same arrow");
        eq(18, Bricks.arrow(alpha, 14, 0, 1, 0, true)[0], "...and back when mirrored");
    }

    public static void testResetGoesToTheDefaultPlace() {
        Bricks.Spec clock = spec("clock");
        int[] p = Bricks.arrow(clock, 100, 50, 0, 0, false);
        eq(40, p[0], "reset x: the clock's start offset");
        eq(0, p[1], "reset y");
    }

    public static void testAlignToColumnLimits() {
        Bricks.Spec clock = spec("clock");
        // brick 40 wide now at left 30 (x 50), the column allows left 10..70, the screen centre is at 60
        eq(30, Bricks.align(clock, 30, 40, 10, 70, 60, 0, 50, false), "left limit moves 20 dp left");
        eq(90, Bricks.align(clock, 30, 40, 10, 70, 60, 2, 50, false), "right limit moves 40 dp right");
        eq(60, Bricks.align(clock, 30, 40, 10, 70, 60, 1, 50, false), "middle: left 60 - 40/2 = 40, 10 dp right");
        eq(70, Bricks.align(clock, 30, 40, 10, 70, 60, 0, 50, true), "mirrored: the same move goes the other way");
    }

    private static final int[] NO_LINES = {};

    public static void testDragSnapsToFourDpAndFollowsTheFinger() {
        Bricks.Spec clock = spec("clock");
        // a 100 dp wide brick at left 40 (x 40, y 0), finger moved 9 dp right and 7 dp down: both snap to the 4 dp grid
        int[] d = Bricks.drag(clock, 40, 0, 1, 40, 100, 0, 50, 9, 7, NO_LINES, NO_LINES, false, 0, 0);
        eq(48, d[0], "x snaps to 4 dp");
        eq(8, d[1], "y snaps to 4 dp");
        eq(Snap.NONE, d[2], "no guide without a line");
        eq(Snap.NONE, d[3], "no guide without a line");
    }

    public static void testDragGuideShowsOnlyWhenTheBrickSitsOnIt() {
        Bricks.Spec clock = spec("clock");
        int[] on = Bricks.drag(clock, 40, 0, 1, 40, 100, 0, 50, 8, 0, new int[]{48}, NO_LINES, false, 0, 0);
        eq(48, on[0], "x moves 8 dp to the line");
        eq(48, on[2], "guide x shown");
        // the clamp moves y back from the wanted place: no guide there
        int[] off = Bricks.drag(clock, 40, 596, 1, 40, 100, 600, 50, 0, 40, NO_LINES, new int[]{640}, false, 0, 0);
        eq(600, off[1], "y clamped at 600");
        eq(Snap.NONE, off[3], "no guide when the clamp moved the brick");
    }

    public static void testDragAppsKeepsTheStripAndMovesTheLeadEdge() {
        Bricks.Spec apps = spec("apps");
        int[] d = Bricks.drag(apps, 40, 0, 1, 40, 300, 0, 50, -200, 0, NO_LINES, NO_LINES, false, 0, 0);
        eq(58, d[0], "apps stop at the 58 dp alphabet zone");
        // mirrored (right < 0): the lead is the right edge, moving it right lowers x
        int[] m = Bricks.drag(apps, 40, 0, -1, 340, 300, 0, 50, 8, 0, NO_LINES, NO_LINES, false, 0, 0);
        eq(58, m[0], "mirrored: 8 dp to the right takes 8 dp off x, held at the zone");
    }

    public static void testDragWholeBrickStaysInsideItsColumn() {
        Bricks.Spec clock = spec("clock");
        // area left 0 right 300, brick 100 wide: left may not pass 200
        int[] d = Bricks.drag(clock, 40, 0, 1, 40, 100, 0, 50, 400, 0, NO_LINES, NO_LINES, true, 0, 200);
        eq(200, d[0], "x moves until the brick touches the column limit");
    }

    public static void testSizePullsDoubleForTheCentredAlphabet() {
        Bricks.Spec alpha = spec("alpha"); // 16 sp, centred, step 1, 12..24
        eq(18, Bricks.size(alpha, 16, 200, 12.5f), "a 12.5 dp pull counts 25: 16 * 225/200 = 18");
        Bricks.Spec clock = spec("clock"); // 100 %, step 5, 40..160
        eq(110, Bricks.size(clock, 100, 100, 10), "a plain pull scales the size");
    }

    public static void testSizeAppsNeverBelowTheirMinimum() {
        eq(20, Bricks.size(spec("apps"), 54, 100, -90), "icon size stops at the shared minimum (20 dp)");
    }

    /** What a backup accepts is what Settings offers: a restored file cannot reach a value the sliders and arrows cannot. */
    public static void testBackupLimitsAreTheLimitsSettingsOffers() {
        for (Bricks.Spec s : Bricks.of()) {
            int xlo = Math.min(s.xmin(), 4); // an old apps_offset below the gesture strip is lifted by Bricks.effective
            limits(s.kx(), xlo, s.xmax());
            limits(s.ky(), -s.ymax(), s.ymax());
            if (s.ksize() != null) limits(s.ksize(), s.smin(), s.smax());
        }
        limits("icon_size", Bricks.ICON_MIN, Bricks.ICON_MAX);
    }

    private static void limits(String key, int lo, int hi) {
        yes(Backup.fits(key, lo) && Backup.fits(key, hi), key + " accepts both ends of what Settings offers");
        yes(!Backup.fits(key, lo - 1) && !Backup.fits(key, hi + 1), key + " refuses what Settings cannot reach");
    }

    private static java.util.List<String> pillIds(java.util.Map<String, String> names, java.util.Locale locale) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String[] p : Bricks.pills(t -> names.getOrDefault(t, t), locale)) ids.add(p[0]);
        return ids;
    }

    private static final java.util.Map<String, String> ITALIAN = java.util.Map.of("Whole screen", "Tutto lo schermo", "Clock", "Orologio",
            "Date and weather", "Data e meteo", "Media player", "Lettore musicale", "Next events", "Prossimi eventi", "Apps", "App",
            "Alphabet", "Alfabeto", "Themes", "Temi", "Folders", "Cartelle");

    /** Issue 171: the strip is sorted by the name shown, "Whole screen" (not a part, the screen itself) stays first. */
    public static void testPillsInAlphabeticalOrderItalian() {
        eq(java.util.List.of("screen", "alpha", "apps", "folders", "line", "media", "clock", "event", "look"), pillIds(ITALIAN, java.util.Locale.ITALIAN),
                "Alfabeto, App, Cartelle, Data e meteo, Lettore musicale, Orologio, Prossimi eventi, Temi after Tutto lo schermo");
    }

    public static void testPillsInAlphabeticalOrderEnglish() {
        eq(java.util.List.of("screen", "alpha", "apps", "clock", "line", "folders", "media", "event", "look"), pillIds(java.util.Map.of(), java.util.Locale.ENGLISH),
                "Alphabet, Apps, Clock, Date and weather, Folders, Media player, Next events, Themes after Whole screen");
    }

    /** The order is the locale's (case and accents folded), not the code points': "abc" < "Alphabet", "Écoute" between "Date" and "Fiche". */
    public static void testPillsSortByTheLocalesRulesNotByCodePoints() {
        eq(java.util.List.of("screen", "apps", "alpha", "line", "clock", "folders", "media", "event", "look"),
                pillIds(java.util.Map.of("Apps", "abc", "Clock", "Écoute", "Folders", "Fiche"), java.util.Locale.ENGLISH),
                "abc, Alphabet, Date and weather, Écoute, Fiche, Media player, Next events, Themes");
    }

    /** What the home stacks does not change: only the strip is sorted. */
    public static void testThePartsKeepTheHomesOrderWhileThePillsAreSorted() {
        pillIds(java.util.Map.of(), java.util.Locale.ENGLISH);
        eq("clock", Bricks.of()[0].id(), "of() stays top to bottom");
        eq("alpha", Bricks.of()[Bricks.of().length - 1].id(), "of() stays top to bottom");
    }

    /** Issue 168: the media player is a part of its own, moved and sized like the calendar section; the music apps are inside it. */
    public static void testMediaIsAPart() {
        Bricks.Spec m = spec("media");
        eq("Media player", m.title(), "the pill's name, translated as Lettore musicale");
        eq("media_offset", m.kx(), "own x key");
        eq("list_media_y", m.ky(), "own y key");
        eq("media_size", m.ksize(), "own text size key");
        eq(Bricks.START, m.edge(), "counts from the start edge");
        eq(600, m.ymax(), "y limit as the line's");
        eq(12, m.smin(), "text lowest");
        eq(24, m.smax(), "text highest");
        eq(15, m.sdef(), "text default is the 15 sp MediaRows draws today");
        eq(1, m.sstep(), "text in whole sp");
        eq(" sp", m.unit(), "text unit");
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (Bricks.Spec s : Bricks.of()) ids.add(s.id());
        eq(java.util.List.of("clock", "line", "media", "event", "apps", "alpha"), ids, "the parts, top to bottom as the home stacks them");
    }

    /** A part Customize moves must be taken back by its Undo: every key of every part is in UNDO_KEYS. */
    public static void testUndoCoversEveryKeyOfEveryPart() {
        for (Bricks.Spec s : Bricks.of()) {
            yes(Preferences.UNDO_KEYS.contains(s.kx()), "undo covers " + s.kx());
            yes(Preferences.UNDO_KEYS.contains(s.ky()), "undo covers " + s.ky());
            if (s.ksize() != null) yes(Preferences.UNDO_KEYS.contains(s.ksize()), "undo covers " + s.ksize());
        }
        yes(Preferences.UNDO_KEYS.contains("music_on_headset"), "the music apps switch moved into the media player's page: undo covers it");
    }

    /** Fable c5 M1: a touch target is never under 48 dp, whatever its icon. */
    public static void testATargetIsAtLeast48Dp() {
        eq(48, Bricks.target(40), "a dock slot of a 20 dp icon (20 + 20)");
        eq(48, Bricks.target(44), "a list row of a 20 dp icon");
        eq(72, Bricks.target(72), "a taller content keeps its height");
    }

    /** Issue 170: the date and weather line gets the shared size slider, in sp from the 18 sp it is drawn with. */
    public static void testLineHasASizeSlider() {
        Bricks.Spec l = spec("line");
        eq("line_size", l.ksize(), "own size key");
        eq(" sp", l.unit(), "text in sp");
        eq(18, l.sdef(), "the default is the 18 sp of today");
        eq(12, l.smin(), "text lowest");
        eq(30, l.smax(), "text highest");
        eq(1, l.sstep(), "whole sp");
        eq(30, Bricks.clampSize(l, 99), "size limit");
        eq(12, Bricks.clampSize(l, 1), "size limit");
    }
    public static void testUndoCoversHearingAidsChangedOnTheMediaPage() {
        yes(Preferences.UNDO_KEYS.contains("music_hearing_aids"), "Customize Undo must restore hearing aids too");
    }

    public static void testUndoCoversTheMusicAppsChosenOnTheMediaPage() {
        yes(Preferences.UNDO_KEYS.contains("music_apps"), "Customize Undo must restore the chosen music app set too");
    }

}
