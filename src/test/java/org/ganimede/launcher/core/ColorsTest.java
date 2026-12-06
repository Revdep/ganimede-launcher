package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

public class ColorsTest {
    /** Issue 176: 11 sp badge text needs 4.5:1 on the badge itself, including accents lifted on AMOLED. */
    public static void testFolderBadgeTextReadsOnEveryThemeAccent() {
        StringBuilder failures = new StringBuilder();
        for (int card : FolderLook.palette(Colors.accents()))
            for (int accent : Colors.accents()) {
                int badge = Colors.cardAccent(accent, card);
                double contrast = Colors.contrast(Colors.on(badge), badge);
                if (contrast < 4.5) failures.append("\ncard #").append(Integer.toHexString(card))
                        .append(", accent #").append(Integer.toHexString(accent))
                        .append(", badge #").append(Integer.toHexString(badge)).append(": ").append(contrast);
            }
        yes(failures.length() == 0, "folder badge text must reach 4.5:1:" + failures);
    }

    public static void testInkOnLightWhiteOnDark() {
        eq(Colors.INK, Colors.on(0xFFB9A8F5), "lavender takes dark text");
        eq(Colors.INK, Colors.on(0xFFF0F0F0), "white takes dark text");
        eq(Colors.WHITE, Colors.on(0xFFE01010), "red takes white text");
        eq(Colors.WHITE, Colors.on(0xFF000000), "black takes white text");
    }

    public static void testVeilDarkensUpTo95Percent() {
        eq(0x00060418, Colors.veil(0, false), "none");
        eq(0x99060418, Colors.veil(60, false), "night blue under light text");
        eq(0x99FFF8F0, Colors.veil(60, true), "warm white under dark text");
        eq(Colors.veil(95, false), Colors.veil(200, false), "never fully opaque");
        eq(Colors.veil(0, false), Colors.veil(-5, false), "never negative");
    }

    // Issue 219, spec 5. API asked of the dev: Colors.homeVeil(listMode, dim, dimHome, darkText), the root's veil wherever
    // the Home is drawn (HomeLook.apply too, so a cold start has it), not only in showHome/showList.
    public static void testHomeVeilFollowsDimHomeAtColdStart() {
        eq(0x66060418, Colors.homeVeil(false, 60, 40, false), "the Home with \"Scurisci lo sfondo della Home\" at 40: 40 % of 255 = 102 = 0x66, night blue");
        eq(0x66FFF8F0, Colors.homeVeil(false, 60, 40, true), "the same under dark text: warm white");
    }

    public static void testListVeilFollowsDim() {
        eq(0x99060418, Colors.homeVeil(true, 60, 40, false), "the A-Z list darkens by \"dim\" (60 % = 153 = 0x99), not by dim_home");
    }

    public static void testHomeVeilAtZeroIsTransparent() {
        eq(0, Colors.homeVeil(false, 60, 0, false) >>> 24, "dim_home 0: no veil on the Home");
    }

    public static void testAlphaKeepsTheColourAndReplacesTheOpacity() {
        eq(0xAAB9A8F5, Colors.alpha(0xFFB9A8F5, 0xAA), "opaque to 2/3");
        eq(0x33B9A8F5, Colors.alpha(0x11B9A8F5, 0x33), "any old opacity is replaced");
        eq(0xFFFFFFFF, Colors.alpha(0x00FFFFFF, 0xFF), "fully opaque");
        eq(0x00B9A8F5, Colors.alpha(Colors.ACCENT, 0), "invisible");
    }

    public static void testLuminanceSplitsLightFromDark() {
        eq(0f, Colors.luminance(0xFF000000), "black");
        eq(1f, Colors.luminance(0xFFFFFFFF), "white");
        yes(Colors.luminance(0xFFB9A8F5) > 0.5f, "lavender is light");
        yes(Colors.luminance(0xFF1B1820) < 0.5f, "ink is dark");
        yes(Colors.luminance(0xFF00FF00) > Colors.luminance(0xFF0000FF), "green looks brighter than blue");
    }

    public static void testReadableOnMovesAwayFromTheGround() {
        eq(0xFFB9A8F5, Colors.readableOn(0xFFB9A8F5, 0xFF161322), "already readable: stays");
        yes(Colors.contrast(Colors.readableOn(0xFFB9A8F5, 0xFF999999), 0xFF999999) >= 4.5, "darkened on a mid-light ground");
        yes(Colors.contrast(Colors.readableOn(0xFF3A2E6B, 0xFF666666), 0xFF666666) >= 4.5, "lightened on a mid-dark ground");
        eq(0xFF808080, Colors.over(0x80FFFFFF, 0xFF000000), "half white over black");
    }

    public static void testAccentOnDarkIsLiftedUntilReadable() {
        eq(0xFFB9A8F5, Colors.onDark(0xFFB9A8F5), "a light accent stays");
        yes(Colors.luminance(Colors.onDark(0xFF000000)) >= 0.4f, "black becomes readable on dark");
        yes(Colors.luminance(Colors.onDark(0xFF1B1820)) >= 0.4f, "dark ink too");
    }

    public static void testContrastIsTheWcagRatio() {
        near(21f, (float) Colors.contrast(0xFF000000, 0xFFFFFFFF), "black on white");
        near(1f, (float) Colors.contrast(0xFFE01010, 0xFFE01010), "a colour on itself");
        near((float) Colors.contrast(0xFF000000, 0xFFFFFFFF), (float) Colors.contrast(0xFFFFFFFF, 0xFF000000), "order does not matter");
    }

    /**
     * A line icon on the home is drawn in the accent only when it reaches 3:1 (WCAG non-text contrast) on the backdrop
     * the text colour was chosen for: white text means a dark backdrop (ink), ink text a light one (white).
     */
    public static void testLineIconColourKeepsThreeToOne() {
        int indigo = 0xFF3F2B96, red = 0xFFE01010;
        yes(Colors.contrast(red, Colors.INK) >= 3, "red reaches 3:1 on ink");
        yes(Colors.contrast(indigo, Colors.INK) < 3, "indigo does not reach 3:1 on ink");
        yes(Colors.contrast(Colors.ACCENT, Colors.WHITE) < 3, "lavender does not reach 3:1 on white");
        eq(red, Colors.lineIcon(red, Colors.WHITE), "red on a dark wallpaper stays red");
        eq(Colors.ACCENT, Colors.lineIcon(Colors.ACCENT, Colors.WHITE), "lavender on a dark wallpaper stays lavender");
        eq(Colors.WHITE, Colors.lineIcon(indigo, Colors.WHITE), "indigo on a dark wallpaper falls back to the white text colour");
        eq(Colors.INK, Colors.lineIcon(Colors.ACCENT, Colors.INK), "lavender on a light wallpaper falls back to the ink text colour");
    }

    /** Issue 162: on every card a user can pick (white, AMOLED, dark blue, the theme colours; Automatic is white or black) every accent reads at 4.5:1. */
    public static void testCardAccentReadsOnEveryCardColour() {
        for (int card : FolderLook.palette(Colors.accents()))
            for (int accent : Colors.accents())
                yes(Colors.contrast(Colors.cardAccent(accent, card), card) >= 4.5,
                        "accent " + Integer.toHexString(accent) + " on card " + Integer.toHexString(card) + " reaches 4.5:1");
    }

    /** Issue 162: the line icon of the card's accent is that accent, not the card's text colour. */
    public static void testLineIconOfCardAccentIsTheAccentNotTheText() {
        for (int card : FolderLook.palette(Colors.accents()))
            for (int accent : Colors.accents()) {
                int a = Colors.cardAccent(accent, card);
                eq(a, Colors.lineIcon(a, Colors.on(card)),
                        "accent " + Integer.toHexString(accent) + " on card " + Integer.toHexString(card) + " keeps its line icon");
            }
    }

    /**
     * Issue 185 spec 11 (changed 4 Dec after the photos): the dash before the folders has the colour of the section letters,
     * which is the accent as chosen, not a colour made from the list's text colour. API asked of the dev:
     * Colors.sectionColour(accent), used for the letters and for the dash alike; Colors.listLine goes. (The 3:1 on the veil
     * of the old grey line has no meaning for the accent: the letters read on the veil as they always did.)
     */
    public static void testTheDashAndTheSectionLettersShareTheAccent() {
        for (int accent : Colors.accents())
            eq(accent, Colors.sectionColour(accent), "accent " + Integer.toHexString(accent) + ": letters and dash are drawn in it, unchanged");
    }
}
