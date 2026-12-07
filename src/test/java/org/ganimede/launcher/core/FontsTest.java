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
        eq(java.util.Optional.of(new Fonts.Face("fonts/Electroharmonix.otf", "sans-serif", 400, 100)), Fonts.clock("electroharmonix"), "Electroharmonix");
        eq(java.util.Optional.of(new Fonts.Face("fonts/BebasNeue-Regular.ttf", "sans-serif", 400, 100)), Fonts.clock("bebas-neue"), "Bebas Neue");
        eq(java.util.Optional.of(new Fonts.Face("fonts/BlackoutMidnight.ttf", "sans-serif", 400, 100)), Fonts.clock("blackout"), "Blackout (Midnight, the solid one)");
        for (String style : new String[]{"overlap", "basic", "dayofweek", "none", "sans-serif-light"})
            eq(java.util.Optional.empty(), Fonts.clock(style), style + " draws in the Home's font");
        for (String f : new String[]{"electroharmonix", "bebas-neue", "blackout"})
            eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face(f), f + " is no Home font: the Default");
    }

    public static void testTheDefaultAndAnUnknownChoiceStayTheSystemFont() {
        eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face("sans-serif"), "Default is the phone's own font");
        eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face("Comic Sans"), "an unknown value is the Default");
        eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face(null), "nothing saved is the Default");
    }

    /** Rule 27 (CI 47637633057): the Settings row «Predefinito» saves the family that draws like a fresh start. */
    public static void testPredefinitoIsTheFreshDefault() {
        int row = java.util.Arrays.asList(Fonts.NAMES).indexOf("Default");
        eq(Fonts.face(null), Fonts.face(Fonts.FAMILIES[row]), "the Default row draws the face of nothing saved");
    }

    /**
     * Rule 27, issue 238 (e2e 07-list's font step, old style, rule 23): Sottile, Maiuscoletto and Monospaziato draw the Home
     * apart from Predefinito. The clock of a fresh Home ("overlap", the style nothing saved draws) is drawn in the Home's
     * font, so it changes with the choice like the date, the labels and the alphabet; and each of the three draws with a
     * font Ganimede carries, while Predefinito is the phone's own family (issue 092: a maker's font replacing every alias
     * would otherwise draw the three alike).
     */
    public static void testSottileMaiuscolettoAndMonospaziatoDrawTheHomeApartFromPredefinito() {
        eq(java.util.Optional.empty(), Fonts.clock("overlap"), "a fresh Home's clock style draws the time in the Home's font");
        Fonts.Face predefinito = Fonts.face("sans-serif");
        eq(null, predefinito.asset(), "Predefinito is the phone's own family, no file of Ganimede's");
        for (String[] choice : new String[][]{{"Sottile", "sans-serif-thin", "fonts/Roboto.ttf"},
                {"Maiuscoletto", "sans-serif-smallcaps", "fonts/CarroisGothicSC-Regular.ttf"}, {"Monospaziato", "monospace", "fonts/RobotoMono.ttf"}}) {
            Fonts.Face face = Fonts.face(choice[1]);
            eq(choice[2], face.asset(), choice[0] + " (" + choice[1] + ") draws with the font Ganimede carries, not the phone's alias");
            yes(!face.equals(predefinito), choice[0] + " draws apart from Predefinito: " + face + " / " + predefinito);
        }
    }

    /** Spec 218: four clock tiles after 187, three files, no extra Home font choices. */
    public static void testTheFourApprovedClockStylesUseTheSuppliedFreeFonts() {
        for (String style : new String[]{"big3", "ios5"})
            eq(java.util.Optional.of(new Fonts.Face("fonts/outward-block.ttf", "sans-serif", 400, 100)), Fonts.clock(style), style);
        eq(java.util.Optional.of(new Fonts.Face("fonts/TulpenOne-Regular.ttf", "sans-serif", 400, 100)), Fonts.clock("ios4"), "iOS 4");
        eq(java.util.Optional.of(new Fonts.Face("fonts/SairaExtraCondensed-ExtraBold.ttf", "sans-serif", 800, 100)), Fonts.clock("ios6"), "iOS 6 uses ExtraBold");
        for (String style : new String[]{"big3", "ios4", "ios5", "ios6"})
            eq(new Fonts.Face(null, "sans-serif", 400, 100), Fonts.face(style), style + " is no Home font");
    }

    public static void testTheApprovedFontFilesAreShipped() {
        for (String file : new String[]{"outward-block.ttf", "TulpenOne-Regular.ttf", "SairaExtraCondensed-ExtraBold.ttf"})
            yes(Files.isRegularFile(Path.of("src/main/assets/fonts", file)), file + " ships unchanged in assets");
    }

    /**
     * lot-1205c points 7 and 8: LICENSE-FONTS gives every font in the APK with the URL it comes from; Blackout also with
     * the note its file carries and the licence file of its repository (theleagueof/blackout, "Open Font License.markdown").
     */
    public static void testLicenseFontsGivesEveryFontItsSource() throws java.io.IOException {
        String text = new String(Files.readAllBytes(Path.of("LICENSE-FONTS")), java.nio.charset.StandardCharsets.UTF_8);
        String[] entries = text.substring(0, text.indexOf("SIL OPEN FONT LICENSE")).split("\n(?=- |\n)");
        try (java.util.stream.Stream<Path> fonts = Files.list(Path.of("src/main/assets/fonts"))) {
            for (Path f : (Iterable<Path>) fonts::iterator) {
                String name = f.getFileName().toString(), entry = java.util.Arrays.stream(entries).filter(e -> e.contains(name)).findFirst().orElse("");
                yes(java.util.regex.Pattern.compile("https://(?!creativecommons\\.org|openfontlicense\\.org)").matcher(entry).find(),
                        name + ": LICENSE-FONTS names it with the URL it comes from, not only its licence's: «" + entry + "»");
            }
        }
        String blackout = java.util.Arrays.stream(entries).filter(e -> e.contains("BlackoutMidnight.ttf")).findFirst().orElse("");
        for (String part : new String[]{"Copyright (c) 2014 by Tyler Finck", "Open Font License.markdown"})
            yes(blackout.contains(part), "Blackout's entry has «" + part + "»: «" + blackout + "»");
    }

    public static void testEveryCarriedFontShipsInTheApk() {
        for (String f : Fonts.FAMILIES) {
            String asset = Fonts.face(f).asset();
            yes(asset == null || Files.isRegularFile(Path.of("src/main/assets", asset)), f + ": " + asset + " is in src/main/assets");
        }
        for (String style : new String[]{"electroharmonix", "bebas-neue", "blackout"})
            yes(Files.isRegularFile(Path.of("src/main/assets", Fonts.clock(style).orElseThrow().asset())), style + " is in src/main/assets");
    }
}
