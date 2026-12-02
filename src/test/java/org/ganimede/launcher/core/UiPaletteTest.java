package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.*;

/** Issue 107: one palette (sheet, card, text, subtext, ripple, scrim, handle) for the light and the dark system theme. */
public final class UiPaletteTest {
    /** SettingsLook.ACCENTS, copied: it lives outside core. */
    private static final int[] ACCENTS = {Colors.ACCENT, 0xFF8AB4F8, 0xFF9FD3C7, 0xFFA8D672, 0xFFF6C177, 0xFFF28B82, 0xFFE01010, 0xFFF0F0F0};

    public static void testLightAndDarkPaletteFromOneSource() {
        UiPalette night = UiPalette.of(true), day = UiPalette.of(false);
        eq(0xF5161322, night.sheet, "dark sheet is today's 0xF5161322");
        eq(0xCC1E1A2E, night.card, "dark card is today's 0xCC1E1A2E");
        eq(Colors.WHITE, night.text, "dark theme text is white");
        yes(Colors.luminance(day.sheet) > 0.85f, "light sheet is a light colour");
        yes(Colors.luminance(day.card) > 0.85f, "light card is a light colour");
        eq(Colors.INK, day.text, "light theme text is ink");
        yes(Colors.luminance(day.scrim) > 0.85f, "light scrim over the wallpaper is white-ish, not black");
        yes(Colors.luminance(night.scrim) < 0.1f, "dark scrim over the wallpaper is black-ish");
        yes((day.ripple >>> 24) > 0 && (night.ripple >>> 24) > 0, "ripples are visible in both themes");
        yes((day.handle >>> 24) > 0 && (night.handle >>> 24) > 0, "sheet handles are visible in both themes");
    }

    public static void testTextContrastAtLeast4_5() {
        for (boolean n : new boolean[]{true, false}) {
            UiPalette p = UiPalette.of(n);
            int base = n ? 0xFF000000 : 0xFFFFFFFF, sheet = Colors.over(p.sheet, base), card = Colors.over(p.card, sheet);
            for (int bg : new int[]{sheet, card}) {
                String t = (n ? "night" : "day") + (bg == sheet ? " sheet" : " card");
                yes(Colors.contrast(Colors.over(p.text, bg), bg) >= 4.5, t + ": text contrast " + Colors.contrast(Colors.over(p.text, bg), bg));
                yes(Colors.contrast(Colors.over(p.subText, bg), bg) >= 4.5, t + ": subtext contrast " + Colors.contrast(Colors.over(p.subText, bg), bg));
            }
        }
    }

    public static void testAccentAsTextReadsOnBothSheets() {
        int night = Colors.over(UiPalette.of(true).sheet, 0xFF000000), day = Colors.over(UiPalette.of(false).sheet, 0xFFFFFFFF);
        for (int a : ACCENTS) {
            yes(Colors.contrast(Colors.onDark(a), night) >= 4.5, "accent " + Integer.toHexString(a) + " on the dark sheet: " + Colors.contrast(Colors.onDark(a), night));
            yes(Colors.contrast(Colors.onLight(a), day) >= 4.5, "accent " + Integer.toHexString(a) + " on the light sheet");
        }
    }

    /** Settings' section labels stand on the veil over the real wallpaper: the accent reads at 4.5:1 whatever the wallpaper. */
    public static void testAccentLabelReadsOnTheVeilOverAnyWallpaper() {
        for (boolean n : new boolean[]{true, false}) {
            UiPalette p = UiPalette.of(n);
            for (int a : ACCENTS) {
                int label = Colors.readableOn(a, p.scrimWorst);
                for (int wall : new int[]{0xFF000000, 0xFF808080, 0xFFFFFFFF}) {
                    double c = Colors.contrast(label, Colors.over(p.scrim, wall));
                    yes(c >= 4.5, (n ? "night" : "day") + ": accent " + Integer.toHexString(a) + " on the veil over " + Integer.toHexString(wall) + ": " + c);
                }
            }
        }
    }

    /** Issue 109: secondary text lying straight on the veil (the Settings hint) reads 4.5:1 on the worst wallpaper, as the labels. */
    public static void testVeilTextReadsOnTheWorstVeil() {
        for (boolean n : new boolean[]{true, false}) {
            UiPalette p = UiPalette.of(n);
            double c = Colors.contrast(Colors.over(p.veilText, p.scrimWorst), p.scrimWorst);
            yes(c >= 4.5, (n ? "night" : "day") + ": veil text on the worst veil: " + c);
        }
    }

    /** The veil fix must not flatten the hierarchy on sheets: subText stays as before the lot (e763fe0). */
    public static void testSubTextKeepsItsHierarchy() {
        eq(0xB3FFFFFF, UiPalette.of(true).subText, "night subtext is 70% white, as before the lot");
        eq(0xCC1B1820, UiPalette.of(false).subText, "day subtext is 80% ink, as before the lot");
    }
}
