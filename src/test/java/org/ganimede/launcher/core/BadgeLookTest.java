package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.HashMap;
import java.util.Map;

/** "Aspetto del badge" (issue 161): shape, bubble and text colour, colour by count, and their trip through the backup. */
public class BadgeLookTest {
    private static final int GREEN = 0xFF8AD5A3, YELLOW = 0xFFF3D779, ORANGE = 0xFFF5AD70, RED = 0xFFF28F98;
    /** The mock's lavender and blue swatches, and Automatic (no alpha, as FolderLook.automatic). */
    private static final int LAVENDER = 0xFFB9A6F2, BLUE = 0xFF7FB3FF, AUTOMATIC = 0;

    public static void testTheShapesAreRoundSquareAndTeardrop() {
        eq(new String[]{"round", "square", "teardrop"}, BadgeLook.SHAPES, "Tonda, Quadrata, Goccia, in the order of the page");
    }

    public static void testNothingSavedIsARoundBadgeInTheBubbleColour() {
        BadgeLook d = BadgeLook.read(Map.of());
        eq("round", d.shape(), "today's round badge stays the default");
        eq(false, d.byCount(), "\"Colore per numero di notifiche\" is off by default (issue 230)");
        eq(BadgeBands.defaults().list(), d.bands().list(), "with the default bands, ready for when it is turned on");
        yes(FolderLook.automatic(d.bubble()), "the bubble colour is Automatic by default");
        yes(FolderLook.automatic(d.text()), "the text colour is Automatic by default");
    }

    /** Issue 230: whoever never touched the switch sees every bubble in the bubble colour, Automatico: the fixed red. */
    public static void testNothingSavedPaintsEveryCountTheAutomaticRed() {
        BadgeLook d = BadgeLook.read(Map.of());
        for (int n : new int[]{1, 2, 3, 4, 6, 8, 9, 11, 12, 13, 15, 99, 150})
            eq(RED, d.fill(n), "nothing saved, " + n + " notifications: the Automatico bubble red 0xFFF28F98, no band colour");
    }

    /** Issue 230: the new default does not override a choice; whoever turned the switch on finds it on. */
    public static void testASavedOnStaysOn() {
        BadgeLook on = BadgeLook.read(Map.of(BadgeLook.BY_COUNT_KEY, true));
        eq(true, on.byCount(), "badge_by_count saved true: still on");
        eq(GREEN, on.fill(2), "and 2 notifications still take the 1-3 band's green");
    }

    /**
     * Issue 230: a backup file without badge_by_count (one written before the switch was touched) comes back off, even on a
     * phone where it was on: the restore keeps only this phone's own state (Backup.kept), the file's settings and the old
     * file's defaults (Preferences.oldDefaults), as SettingsBackup.restore does.
     */
    public static void testABackupWithoutTheSwitchRestoresItOff() {
        Map<String, Object> phone = Map.of(BadgeLook.BY_COUNT_KEY, true, BadgeLook.SHAPE_KEY, "square");
        Map<String, Object> file = Map.of(BadgeLook.SHAPE_KEY, "teardrop", BadgeLook.BUBBLE_KEY, LAVENDER, "fav", "");
        Map<String, Object> restored = new HashMap<>(Backup.kept(phone));
        for (Map.Entry<String, Object> e : file.entrySet()) {
            Object v = Backup.untag(Backup.tag(e.getValue()), e.getValue());
            yes(Backup.fits(e.getKey(), v), e.getKey() + " = " + v + " comes back from the backup file");
            restored.put(e.getKey(), v);
        }
        Preferences.oldDefaults(file.keySet()).forEach(restored::putIfAbsent);
        BadgeLook back = BadgeLook.read(restored);
        eq("teardrop", back.shape(), "the file's shape replaces the phone's");
        eq(false, back.byCount(), "no badge_by_count in the file: \"Colore per numero di notifiche\" comes back off, not the phone's on");
        eq(LAVENDER, back.fill(2), "so 2 notifications take the file's lavender bubble, not the band's green");
    }

    public static void testAnUnknownShapeReadsAsRound() {
        eq("round", BadgeLook.read(Map.of(BadgeLook.SHAPE_KEY, "star")).shape(), "a shape that does not exist: the round badge");
    }

    public static void testOnTheBubbleTakesTheColourOfTheCountsBand() {
        BadgeLook on = new BadgeLook("round", LAVENDER, AUTOMATIC, true, BadgeBands.defaults());
        eq(GREEN, on.fill(2), "2 notifications: green");
        eq(YELLOW, on.fill(6), "6: yellow");
        eq(ORANGE, on.fill(11), "11: orange");
        eq(RED, on.fill(15), "15: red");
    }

    public static void testOffEveryBadgeTakesTheBubbleColour() {
        BadgeLook off = new BadgeLook("round", LAVENDER, AUTOMATIC, false, BadgeBands.defaults());
        for (int n : new int[]{1, 3, 4, 8, 9, 12, 13, 99, 150})
            eq(LAVENDER, off.fill(n), "switch off, " + n + " notifications: the bubble colour, bands ignored");
    }

    public static void testAnAutomaticBubbleIsTheBandsRed() {
        BadgeLook off = new BadgeLook("round", AUTOMATIC, AUTOMATIC, false, BadgeBands.defaults());
        for (int n : new int[]{1, 5, 13, 150})
            eq(RED, off.fill(n), "Automatico, switch off, " + n + " notifications: the fixed red of the bands, 0xFFF28F98, not the accent");
    }

    public static void testAutomaticTextReadsAtFourAndAHalfToOneOnAnyBubble() {
        BadgeLook auto = new BadgeLook("round", LAVENDER, AUTOMATIC, true, BadgeBands.defaults());
        int[] fills = {GREEN, YELLOW, ORANGE, RED, LAVENDER, BLUE, 0xFF493961, 0xFF161322, Colors.WHITE, 0xFF000000, Colors.ACCENT};
        for (int f : fills) {
            double c = Colors.contrast(auto.textOn(f), f);
            yes(c >= 4.5, String.format("Automatic text on %08X reads at %.2f:1, at least 4.5:1", f, c));
        }
        for (int g = 0; g < 256; g++) { // the mid greys are where neither white nor a dark ink alone is enough
            int f = 0xFF000000 | g << 16 | g << 8 | g;
            double c = Colors.contrast(auto.textOn(f), f);
            yes(c >= 4.5, String.format("Automatic text on grey %08X reads at %.2f:1, at least 4.5:1", f, c));
        }
    }

    public static void testAChosenTextColourIsKept() {
        BadgeLook white = new BadgeLook("round", LAVENDER, Colors.WHITE, true, BadgeBands.defaults());
        eq(Colors.WHITE, white.textOn(YELLOW), "the user picked white: white even on yellow");
    }

    public static void testTheLookTravelsInTheBackupAndReadsBackTheSame() {
        BadgeBands bands = BadgeBands.defaults().setTo(1, 10).add().setColor(0, BLUE);
        BadgeLook look = new BadgeLook("teardrop", LAVENDER, 0xFF000000, false, bands);
        Map<String, Object> restored = new HashMap<>();
        for (Map.Entry<String, Object> e : look.prefs().entrySet()) {
            String k = e.getKey();
            Object v = Backup.untag(Backup.tag(e.getValue()), e.getValue());
            yes(Backup.travels(k), k + " is written to the backup file");
            yes(Backup.fits(k, v), k + " = " + v + " comes back from the backup file");
            restored.put(k, v);
        }
        BadgeLook back = BadgeLook.read(restored);
        eq("teardrop", back.shape(), "the shape comes back");
        eq(LAVENDER, back.bubble(), "the bubble colour comes back");
        eq(0xFF000000, back.text(), "the text colour comes back");
        eq(false, back.byCount(), "the switch comes back off");
        eq(bands.list(), back.bands().list(), "the bands come back with their ranges and colours");
    }

    public static void testABackupCannotBringBackAShapeOrBandsThatDoNotExist() {
        yes(Backup.fits(BadgeLook.SHAPE_KEY, "square"), "a known shape is restored");
        yes(!Backup.fits(BadgeLook.SHAPE_KEY, "star"), "an unknown shape is refused");
        yes(Backup.fits(BadgeLook.BANDS_KEY, BadgeBands.defaults().encode()), "saved bands are restored");
        yes(!Backup.fits(BadgeLook.BANDS_KEY, "rosso"), "text that is no bands is refused");
    }

    // The bubble's corners, in GradientDrawable.setCornerRadii's order: top-left, top-right, bottom-right, bottom-left, x and y each.
    // From the mock (design/ganimede-notifiche.figcraft, "Sagoma" 24 dp): Tonda 12 = half, Quadrata 4 = a sixth, Goccia 12/0/12/12.

    private static BadgeLook shaped(String shape) {
        return new BadgeLook(shape, AUTOMATIC, AUTOMATIC, true, BadgeBands.defaults());
    }

    public static void testARoundBubbleHasEveryCornerHalfItsHeight() {
        eq(new float[]{14, 14, 14, 14, 14, 14, 14, 14}, shaped("round").corners(28, false), "Tonda, 28 px tall: a pill, every corner 14");
    }

    public static void testASquareBubbleHasEveryCornerASixthOfItsHeight() {
        eq(new float[]{4, 4, 4, 4, 4, 4, 4, 4}, shaped("square").corners(24, false), "Quadrata, 24 px tall: corners of 4, as the mock's 4 on 24");
    }

    public static void testATeardropHasItsOuterTopCornerSharp() {
        eq(new float[]{14, 14, 0, 0, 14, 14, 14, 14}, shaped("teardrop").corners(28, false),
                "Goccia, 28 px tall, left to right: the badge sits at the icon's top right, that corner points out, the others 14");
    }

    public static void testATeardropPointsTheOtherWayRightToLeft() {
        eq(new float[]{0, 0, 14, 14, 14, 14, 14, 14}, shaped("teardrop").corners(28, true),
                "Goccia, right to left: the badge sits at the icon's top left, so that corner is the sharp one");
    }

    public static void testRightToLeftDoesNotChangeTheSymmetricShapes() {
        eq(shaped("round").corners(28, false), shaped("round").corners(28, true), "Tonda is the same both ways");
        eq(shaped("square").corners(24, false), shaped("square").corners(24, true), "Quadrata is the same both ways");
    }

    public static void testABubbleNotLaidOutHasNoCorners() {
        for (String shape : BadgeLook.SHAPES)
            eq(new float[8], shaped(shape).corners(0, false), shape + ", 0 px tall (not laid out yet): every corner 0, none negative");
    }
}
