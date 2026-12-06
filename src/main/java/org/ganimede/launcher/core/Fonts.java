package org.ganimede.launcher.core;

import java.util.Arrays;
import java.util.Optional;

/**
 * The font choices the settings offer. The saved value is a system font family name (kept for old prefs and backups);
 * the weights, the width, small caps and monospace draw with fonts Ganimede carries in assets/fonts (OFL, see
 * LICENSE-FONTS), because a phone whose maker or theme replaces the system font maps all those aliases to that one font
 * (issue 092). Default, Serif, Casual and Handwriting stay the phone's own families.
 */
public final class Fonts {
    public static final String DEFAULT = "sans-serif";
    public static final String[] FAMILIES = {DEFAULT, "sans-serif-light", "sans-serif-thin", "sans-serif-medium",
            "sans-serif-condensed", "serif", "monospace", "casual", "cursive", "sans-serif-smallcaps"};
    /** What the settings call each choice, in the same order. */
    public static final String[] NAMES = {"Default", "Light", "Thin", "Medium", "Condensed", "Serif", "Monospace",
            "Casual", "Handwriting", "Small caps"};
    private static final String ROBOTO = "fonts/Roboto.ttf", MONO = "fonts/RobotoMono.ttf", SMALL_CAPS = "fonts/CarroisGothicSC-Regular.ttf";
    /** The clock styles' fonts of issues 187 and 218: free ones only (CC0, OFL). */
    private static final String ELECTRO = "fonts/Electroharmonix.otf", BEBAS = "fonts/BebasNeue-Regular.ttf", BLACKOUT = "fonts/BlackoutMidnight.ttf";
    private static final String OUTWARD = "fonts/outward-block.ttf", TULPEN = "fonts/TulpenOne-Regular.ttf",
            SAIRA = "fonts/SairaExtraCondensed-ExtraBold.ttf";

    /**
     * How a choice draws: the asset font at its weight and width (wght and wdth axes), or, when asset is null, the system
     * family. The family is also the fallback should the asset fail to load.
     */
    public record Face(String asset, String family, int weight, int width) {
        /** The variation settings of the axes (a font without them ignores them). */
        public String axes() { return "'wght' " + weight + ", 'wdth' " + width; }
    }

    private Fonts() {}

    /** The family a saved choice draws with: an unknown or missing value (an old backup, another app's) is the Default. */
    public static String family(String choice) {
        return Arrays.asList(FAMILIES).contains(choice) ? choice : DEFAULT; // asList: contains(null) is false, not a throw
    }

    /**
     * The face of a clock style that draws the time alone in a font Ganimede carries (spec 187 point 8), whatever the
     * Home's font; empty for the styles drawn in the Home's font.
     */
    public static Optional<Face> clock(String style) {
        return Optional.ofNullable(switch (style) {
            case "electroharmonix" -> ELECTRO;
            case "bebas-neue" -> BEBAS;
            case "blackout" -> BLACKOUT;
            case "big3", "ios5" -> OUTWARD;
            case "ios4" -> TULPEN;
            case "ios6" -> SAIRA;
            default -> null;
        }).map(asset -> new Face(asset, DEFAULT, asset.equals(SAIRA) ? 800 : 400, 100));
    }

    /** The face a saved choice draws with. */
    public static Face face(String choice) {
        String f = family(choice);
        return switch (f) {
            case "sans-serif-light" -> new Face(ROBOTO, f, 300, 100);
            case "sans-serif-thin" -> new Face(ROBOTO, f, 100, 100);
            case "sans-serif-medium" -> new Face(ROBOTO, f, 500, 100);
            case "sans-serif-condensed" -> new Face(ROBOTO, f, 400, 75);
            case "monospace" -> new Face(MONO, f, 400, 100);
            case "sans-serif-smallcaps" -> new Face(SMALL_CAPS, f, 400, 100);
            default -> new Face(null, f, 400, 100);
        };
    }
}
