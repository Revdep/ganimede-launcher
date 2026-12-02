package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.*;

/** Issue 158: an opaque two-tone icon keeps its drawing in the light theme as in the dark one. */
public final class IconToneTest {
    private static final int PALE = 0xFFE0E0E0, DEEP = 0xFF202020; // the two tones of the icon: drawing on field, and the reverse

    private static void twoTonesStayApart(int tint, int ground, String theme) {
        double drawing = Colors.contrast(IconTone.map(PALE, tint, ground), IconTone.map(DEEP, tint, ground));
        yes(drawing >= 3, theme + ": a pale drawing on a deep field keeps 3:1 inside the icon, got " + drawing);
        double reverse = Colors.contrast(IconTone.map(DEEP, tint, ground), IconTone.map(PALE, tint, ground));
        yes(reverse >= 3, theme + ": a deep drawing on a pale field keeps 3:1 inside the icon, got " + reverse);
    }

    public static void testTwoTonesStayApartInTheLightTheme() {
        twoTonesStayApart(Colors.INK, Colors.WHITE, "light theme (ink glyph on white)");
    }

    /** Green today: the case that works must not break. */
    public static void testTwoTonesStayApartInTheDarkTheme() {
        twoTonesStayApart(Colors.WHITE, 0xFF000000, "dark theme (white glyph on black)");
    }

    /** Green today: a see-through pixel keeps its alpha, in both themes. */
    public static void testAlphaIsKept() {
        for (int tint : new int[]{Colors.INK, Colors.WHITE}) {
            eq(0, IconTone.map(0x00E0E0E0, tint, Colors.WHITE) >>> 24, "a see-through pixel stays see-through");
            eq(0x80, IconTone.map(0x80E0E0E0, tint, Colors.WHITE) >>> 24, "half alpha stays half");
            eq(0xFF, IconTone.map(DEEP, tint, Colors.WHITE) >>> 24, "an opaque pixel stays opaque");
        }
    }

    /** The icon's tones for a look: the glyph colour and the ground the look decides, as the app draws them. */
    private static int[] tones(IconLook look, int accent, int fg) {
        IconLook.Colours c = look.colours(accent, fg);
        return new int[]{IconTone.map(PALE, c.glyph(), c.ground()), IconTone.map(DEEP, c.glyph(), c.ground())};
    }

    /** Dark theme, Red accent, no plate: the icon stays between ink and red, never a pale square. */
    public static void testRedAccentOnDarkHomeStaysBetweenInkAndRed() {
        int red = 0xFFE01010;
        for (int t : tones(IconLook.of("original", "none", "solid", "accent"), red, Colors.WHITE)) {
            yes(Colors.luminance(t) <= Colors.luminance(red) + 0.01f, "tone " + Integer.toHexString(t) + " is no lighter than the red");
        }
    }

    /** A mid-grey accent (0x959595) on the dark home: the two tones keep 3:1. */
    public static void testMidGreyAccentKeepsTheTonesApart() {
        int[] t = tones(IconLook.of("original", "none", "solid", "accent"), 0xFF959595, Colors.WHITE);
        double c = Colors.contrast(t[0], t[1]);
        yes(c >= 3, "mid-grey accent on the dark home: tones keep 3:1, got " + c);
    }

    /** Green today: the dark theme with the app's real ground (ink, not black). */
    public static void testTwoTonesStayApartOnTheAppsInkGround() {
        twoTonesStayApart(Colors.WHITE, Colors.INK, "dark theme (white glyph on the app's ink)");
    }

    /** On a solid plate the icon is read on the plate itself. */
    public static void testSolidPlateIsTheGround() {
        int red = 0xFFE01010;
        eq(red, IconLook.of("original", "circle", "solid", "accent").colours(red, Colors.WHITE).ground(), "solid plate: the tones sit on the plate colour");
    }
}
