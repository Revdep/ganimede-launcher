package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/** Customize's Undo. */
public class BricksTest {
    public static void testCancelRestoresEveryThemeKey() {
        for (String k : Preferences.THEME_KEYS) yes(Preferences.UNDO_KEYS.contains(k), "undo covers theme key " + k);
    }

    private static Bricks.Spec spec(String id) {
        for (Bricks.Spec s : Bricks.of(false)) if (s.id().equals(id)) return s;
        throw new AssertionError("no brick " + id);
    }

    public static void testTableByMode() {
        eq(2, Bricks.of(true).length, "classic bricks");
        eq("clock", Bricks.of(false)[0].id(), "list mode starts with the clock");
        eq(5, Bricks.of(false).length, "list bricks");
    }

    public static void testAppsOffsetStartsFromTheEffectiveValue() {
        Bricks.Spec apps = spec("apps");
        eq(32, Bricks.effective(apps, 4), "an old apps_offset 4 counts as 32");
        eq(36, Bricks.arrow(apps, 32, 0, 1, 0, false)[0], "one arrow to the right from the effective offset saves 36");
        eq(32, Bricks.clampX(apps, 0), "apps never sit inside the 32 dp strip");
        eq(40, Bricks.effective(apps, 40), "a stored 40 is kept");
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
        eq(1, Bricks.right(spec("widget"), true), "a free shift is never mirrored");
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
        Bricks.Spec widget = spec("widget"); // free x, y within +-600
        int[] on = Bricks.drag(widget, 0, 0, 1, 40, 100, 0, 50, 8, 0, new int[]{48}, NO_LINES, false, 0, 0);
        eq(8, on[0], "x moves 8 dp to the line");
        eq(48, on[2], "guide x shown");
        // the clamp moves y back from the wanted place: no guide there
        int[] off = Bricks.drag(widget, 0, 596, 1, 40, 100, 600, 50, 0, 40, NO_LINES, new int[]{640}, false, 0, 0);
        eq(600, off[1], "y clamped at 600");
        eq(Snap.NONE, off[3], "no guide when the clamp moved the brick");
    }

    public static void testDragAppsKeepsTheStripAndMovesTheLeadEdge() {
        Bricks.Spec apps = spec("apps");
        int[] d = Bricks.drag(apps, 40, 0, 1, 40, 300, 0, 50, -200, 0, NO_LINES, NO_LINES, false, 0, 0);
        eq(32, d[0], "apps stop at the 32 dp gesture strip");
        // mirrored (right < 0): the lead is the right edge, moving it right lowers x
        int[] m = Bricks.drag(apps, 40, 0, -1, 340, 300, 0, 50, 8, 0, NO_LINES, NO_LINES, false, 0, 0);
        eq(32, m[0], "mirrored: 8 dp to the right takes 8 dp off x, held at the strip");
    }

    public static void testDragWholeBrickStaysInsideItsColumn() {
        Bricks.Spec clock = spec("clock");
        // area left 0 right 300, brick 100 wide: left may not pass 200
        int[] d = Bricks.drag(clock, 40, 0, 1, 40, 100, 0, 50, 400, 0, NO_LINES, NO_LINES, true, 0, 200);
        eq(200, d[0], "x moves until the brick touches the column limit");
        Bricks.Spec widget = spec("widget");
        eq(-40, Bricks.drag(widget, 0, 0, 1, 100, 100, 0, 50, -400, 0, NO_LINES, NO_LINES, true, 60, 200)[0], "not before the column start");
    }

    public static void testSizePullsDoubleForTheCentredAlphabet() {
        Bricks.Spec alpha = spec("alpha"); // 16 sp, centred, step 1, 12..24
        eq(18, Bricks.size(alpha, 16, 200, 12.5f), "a 12.5 dp pull counts 25: 16 * 225/200 = 18");
        Bricks.Spec clock = spec("clock"); // 100 %, step 5, 40..160
        eq(110, Bricks.size(clock, 100, 100, 10), "a plain pull scales the size");
    }

    public static void testSizeWidgetsAreInDpWithAFloorOf60() {
        Bricks.Spec widget = spec("widget"); // step 4, max 480
        eq(60, Bricks.size(widget, 0, 100, -90), "never below 60 dp");
        eq(152, Bricks.size(widget, 0, 100, 50), "height plus the pull, on the 4 dp grid");
    }

    public static void testSizeAppsNeverBelowTheirMinimum() {
        eq(20, Bricks.size(spec("apps"), 54, 100, -90), "icon size stops at the shared minimum (20 dp)");
    }

    /** What a backup accepts is what Settings offers: a restored file cannot reach a value the sliders and arrows cannot. */
    public static void testBackupLimitsAreTheLimitsSettingsOffers() {
        for (boolean classic : new boolean[]{false, true}) {
            for (Bricks.Spec s : Bricks.of(classic)) {
                int xlo = Math.min(s.xmin(), 4); // an old apps_offset below the gesture strip is lifted by Bricks.effective
                limits(s.kx(), xlo, s.xmax());
                limits(s.ky(), -s.ymax(), s.ymax());
                if (s.ksize() != null) limits(s.ksize(), s.smin(), s.smax());
            }
            limits(IconLook.sizeKey(classic), Bricks.ICON_MIN, Bricks.ICON_MAX);
        }
    }

    private static void limits(String key, int lo, int hi) {
        yes(Backup.fits(key, lo) && Backup.fits(key, hi), key + " accepts both ends of what Settings offers");
        yes(!Backup.fits(key, lo - 1) && !Backup.fits(key, hi + 1), key + " refuses what Settings cannot reach");
    }

    private static java.util.List<String> pillIds(boolean classic, boolean drawerPage) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String[] p : Bricks.pills(classic, drawerPage)) ids.add(p[0]);
        return ids;
    }

    /** What Customize's strip offers: the screen, the mode's bricks, the themes and folders, then what only one mode has. */
    public static void testPillsOfEachMode() {
        eq(java.util.List.of("screen", "clock", "line", "widget", "apps", "alpha", "look", "folders"), pillIds(false, false), "List");
        eq(java.util.List.of("screen", "grid", "dock", "look", "folders", "clock"), pillIds(true, false), "Classic with the drawer on: no Drawer pill");
        eq(java.util.List.of("screen", "grid", "dock", "look", "folders", "clock", "drawer"), pillIds(true, true), "Classic with the drawer off: the app pages");
        eq(java.util.List.of("Whole screen", "App grid", "Dock"), Bricks.pills(true, false).subList(0, 3).stream().map(p -> p[1]).collect(java.util.stream.Collectors.toList()), "titles");
        yes(!pillIds(false, true).contains("drawer"), "List never has a Drawer pill, whatever the flag");
    }

    /** Fable c5 M1: a touch target is never under 48 dp, whatever its icon. */
    public static void testATargetIsAtLeast48Dp() {
        eq(48, Bricks.target(40), "a dock slot of a 20 dp icon (20 + 20)");
        eq(48, Bricks.target(44), "a list row of a 20 dp icon");
        eq(72, Bricks.target(72), "a taller content keeps its height");
    }
}
