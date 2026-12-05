package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

public class FontsTest {
    public static void testEveryOfferedChoiceDrawsWithItsOwnFamily() {
        eq(Fonts.FAMILIES.length, Fonts.NAMES.length, "a name for each choice");
        eq(Fonts.FAMILIES.length, Set.of(Fonts.FAMILIES).size(), "no two choices save the same value");
        eq("sans-serif", Fonts.FAMILIES[0], "the first choice is the Default");
        for (String f : Fonts.FAMILIES) eq(f, Fonts.family(f), f + " keeps its family");
        // Settings pairs each saved value with its label by position: swapping two names would show one and save the other.
        eq(List.of("sans-serif=Default", "sans-serif-light=Light", "sans-serif-thin=Thin", "sans-serif-medium=Medium",
                "sans-serif-condensed=Condensed", "serif=Serif", "monospace=Monospace", "casual=Casual", "cursive=Handwriting",
                "sans-serif-smallcaps=Small caps"), pairs(Fonts.FAMILIES, Fonts.NAMES),
                "each family with its label; the clock fonts are clock styles, not Home fonts (spec 187 point 8)");
    }

    static List<String> pairs(String[] values, String[] names) {
        List<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < values.length; i++) out.add(values[i] + "=" + names[i]);
        return out;
    }

    public static void testNoTwoChoicesDrawWithTheSameFace() {
        eq(Fonts.FAMILIES.length, (int) java.util.Arrays.stream(Fonts.FAMILIES).map(Fonts::face).distinct().count(), "every choice has its own face");
    }

    public static void testAnUnknownOrMissingChoiceIsTheDefault() {
        eq("sans-serif", Fonts.family(null), "nothing saved");
        eq("sans-serif", Fonts.family("Comic Sans"), "a value from an old backup or another app");
        yes(!Fonts.family("").isEmpty(), "never an empty family");
    }

    public static void testWeightWidthAndSmallCapsDrawWithTheFontsGanimedeCarries() {
        // issue 092: a phone whose maker or theme replaces the system font maps every sans-serif alias to that one font
        eq(new Fonts.Face("fonts/Roboto.ttf", "sans-serif-light", 300, 100), Fonts.face("sans-serif-light"), "Light");
        eq(new Fonts.Face("fonts/Roboto.ttf", "sans-serif-thin", 100, 100), Fonts.face("sans-serif-thin"), "Thin");
        eq(new Fonts.Face("fonts/Roboto.ttf", "sans-serif-medium", 500, 100), Fonts.face("sans-serif-medium"), "Medium");
        eq(new Fonts.Face("fonts/Roboto.ttf", "sans-serif-condensed", 400, 75), Fonts.face("sans-serif-condensed"), "Condensed");
        eq(new Fonts.Face("fonts/RobotoMono.ttf", "monospace", 400, 100), Fonts.face("monospace"), "Monospace");
        eq(new Fonts.Face("fonts/CarroisGothicSC-Regular.ttf", "sans-serif-smallcaps", 400, 100), Fonts.face("sans-serif-smallcaps"),
                "Small caps: a true small-caps font, as AOSP's own sans-serif-smallcaps");
        eq("'wght' 400, 'wdth' 75", Fonts.face("sans-serif-condensed").axes(), "the variable font's axes");
    }

    /**
     * Issue 187 points 5 and 8: the free clock fonts (CC0, OFL; LICENSE-FONTS) are clock styles, each drawing the time in
     * its font whatever the Home's font, the phone's Default should one fail to load; a Home font saved as one of them is
     * the Default.
     */
    public static void testTheClockFontsAreClockStylesNotHomeFonts() {
        eq(new Fonts.Face("fonts/Electroharmonix.otf", "sans-serif", 400, 100), Fonts.clock("electroharmonix"), "Electroharmonix");
        eq(new Fonts.Face("fonts/BebasNeue-Regular.ttf", "sans-serif", 400, 100), Fonts.clock("bebas-neue"), "Bebas Neue");
        eq(new Fonts.Face("fonts/BlackoutMidnight.ttf", "sans-serif", 400, 100), Fonts.clock("blackout"), "Blackout (Midnight, the solid one)");
        for (String style : new String[]{"overlap", "basic", "dayofweek", "none", "sans-serif-light"})
            eq(null, Fonts.clock(style), style + " draws in the Home's font");
        for (String f : new String[]{"electroharmonix", "bebas-neue", "blackout"})
            eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face(f), f + " is no Home font: the Default");
    }

    public static void testTheDefaultAndAnUnknownChoiceStayTheSystemFont() {
        eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face("sans-serif"), "Default is the phone's own font");
        eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face("Comic Sans"), "an unknown value is the Default");
        eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face(null), "nothing saved is the Default");
    }

    public static void testEveryCarriedFontShipsInTheApk() {
        for (String f : Fonts.FAMILIES) {
            String asset = Fonts.face(f).asset();
            yes(asset == null || Files.isRegularFile(Path.of("src/main/assets", asset)), f + ": " + asset + " is in src/main/assets");
        }
        for (String style : new String[]{"electroharmonix", "bebas-neue", "blackout"})
            yes(Files.isRegularFile(Path.of("src/main/assets", Fonts.clock(style).asset())), style + " is in src/main/assets");
    }
}
