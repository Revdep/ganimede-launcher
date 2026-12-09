package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Issue 245, Specifica approvata: the icons the app ships paint the identity's colours, as its tables give them ("Variante":
 * the app icon, the themed icon, the notification, the four drawn button choices; "Icona a tema": the opacities). Read from
 * the resource files (the tests run from the module's directory); each drawn button choice is the vector ganimede_<value>,
 * the notification's is ic_stat_ganimede (Android's name for a status-bar icon). The themed icon and the notification are also
 * drawn (render, without antialiasing) and read zone by zone against the Disegno, and the adaptive layers against point c.
 */
public class IdentityIconsTest {
    private static final Path RES = Path.of("src/main/res");
    /** Jupiter in its colours (Disegno): the disc, the eight bands of J_BANDS, the halo, the Great Red Spot, the shadow at 0x30. */
    private static final int[] JUPITER = {0xFFD49A5B, 0xFFDFB075, 0xFFEAC694, 0xFFDDAF72, 0xFFE9C493, 0xFFDDB075, 0xFFE9C593,
            0xFFDEB075, 0xFFC47F4C, 0xFFE2B27A, 0xFFC7834E, 0x306D3C26};
    /** "In grigio": each of them as its luminance, round(0.299 R + 0.587 G + 0.114 B), worked out by hand; alpha kept. */
    private static final int[] JUPITER_GRAY = {0xFFA4A4A4, 0xFFB7B7B7, 0xFFCBCBCB, 0xFFB6B6B6, 0xFFC9C9C9, 0xFFB7B7B7, 0xFFCACACA,
            0xFFB7B7B7, 0xFF8E8E8E, 0xFFBABABA, 0xFF919191, 0x30484848};
    /** "Icona a tema": the ink's alpha for the disc, the eight bands, the halo, the spot, the shadow, then the ring and the moon. */
    private static final int[] TONES = {0x91, 0x73, 0x53, 0x75, 0x56, 0x74, 0x55, 0x73, 0xB5, 0x6E, 0xB0, 0x30, 0xFF};
    private static final int EDGE = 0x14000000; // the light discs' thin edge: black at 8%
    /** J_BANDS' y (Disegno: given for a disc of radius 26), in the order of TONES[1..8]. */
    private static final double[][] BAND_Y = {{30.7, 34.4}, {34.4, 37.2}, {37.2, 38.4}, {38.4, 40.6}, {53.9, 57.0}, {60.5, 63.7},
            {67.4, 70.7}, {70.7, 76.5}};
    /** Point c: the drawing's 100 box is 0.82 × 72 = 59.04 dp wide, centred on the 108 dp canvas, (108 - 59.04) / 2 = 24.48 dp in. */
    private static final double ICON_K = 0.5904, ICON_OFF = 24.48;
    /** Point a: the box takes 92 of 100 of the 24 dp notification icon, 22 dp, centred: 1 dp in. */
    private static final double STAT_K = 0.22, STAT_OFF = 1;
    /** Renders are SCALE pixels per dp; a zone is read EDGE_DP away from its edges (the paths' curves and the pixel grid). */
    private static final int SCALE = 10;
    private static final double EDGE_DP = 0.2;
    /** The ring's two ends (radius 42 at -66° and +9°) and the moon's centre (44 away at -40°), in the box. */
    private static final double END1_X = 50 + 42 * Math.cos(Math.toRadians(-66)), END1_Y = 50 + 42 * Math.sin(Math.toRadians(-66)),
            END2_X = 50 + 42 * Math.cos(Math.toRadians(9)), END2_Y = 50 + 42 * Math.sin(Math.toRadians(9)),
            MOON_X = 50 + 44 * Math.cos(Math.toRadians(-40)), MOON_Y = 50 + 44 * Math.sin(Math.toRadians(-40));

    /** Decision 1: the dark version, a full #2A1A14 ground under the cream ring, the amber moon and Jupiter in its colours. */
    public static void testTheAppIconIsTheDarkVersion() throws IOException {
        Map<String, String> layers = adaptiveIcon();
        eq(hex(0xFF2A1A14), hex(ground(layers.get("background"))), "the app icon's ground");
        ink(with(JUPITER, 0xFFF6EEE3, 0xFFE9B04A), paints(file(layers.get("foreground"))),
                "the app icon's mark: cream ring, amber moon, Jupiter in its colours");
    }

    /** Decision 2: one ink, each of Jupiter's colours at the opacity its luminance gives (the table), the ring and the moon full. */
    public static void testTheThemedIconIsJupiterInTones() throws IOException {
        Map<String, String> layers = adaptiveIcon();
        yes(layers.containsKey("monochrome"), "the app icon has a themed layer");
        List<Integer> mono = paints(file(layers.get("monochrome")));
        Set<String> inks = new TreeSet<>();
        for (int c : mono) inks.add(hex(c | 0xFF000000));
        eq(1, inks.size(), "inks of the themed icon (Android keeps its alpha only) " + inks);
        int[] want = new int[TONES.length];
        for (int i = 0; i < TONES.length; i++) want[i] = TONES[i] << 24 | mono.get(0) & 0xFFFFFF;
        ink(want, mono, "the themed icon's tones");
    }

    /** Point a: the status bar keeps the alpha alone, so the reminder's icon is a 24 dp silhouette, white at full alpha. */
    public static void testTheNotificationIconIsAFlatSilhouette() throws IOException {
        Path icon = file("@drawable/ic_stat_ganimede");
        String vector = tag(read(icon), "vector");
        eq("24dp × 24dp", attrs(vector).get("width") + " × " + attrs(vector).get("height"), "the notification icon's size");
        Set<String> inks = new TreeSet<>();
        for (int c : paints(icon)) inks.add(hex(c));
        eq(Set.of(hex(0xFFFFFFFF)), inks, "the notification icon's colours");
    }

    /** Decision 4: Predefinita is the logo on a cream disc with its edge: dark ring, amber moon, Jupiter in its colours. */
    public static void testPredefinitaIsTheLogoOnCream() throws IOException {
        ink(with(JUPITER, 0xFFF6EEE3, EDGE, 0xFF2A1A14, 0xFFC97A12), paints(file("@drawable/ganimede_default")), "Predefinita");
    }

    /** Grigia: the logo in gray on a light gray disc with its edge. */
    public static void testGrigiaIsTheLogoInGray() throws IOException {
        ink(with(JUPITER_GRAY, 0xFFEFEFEF, EDGE, 0xFF1E1E1E, 0xFF868686), paints(file("@drawable/ganimede_gray")), "Grigia");
    }

    /** Decision 3: Grigia su nero, the logo in gray on a black disc. */
    public static void testGrigiaSuNeroIsTheGrayLogoOnBlack() throws IOException {
        ink(with(JUPITER_GRAY, 0xFF000000, 0xFFEFEFEF, 0xFFB5B5B5), paints(file("@drawable/ganimede_gray_black")), "Grigia su nero");
    }

    /** Decision 3: Colori su nero, the logo in its colours on a black disc. */
    public static void testColoriSuNeroIsTheLogoOnBlack() throws IOException {
        ink(with(JUPITER, 0xFF000000, 0xFFF6EEE3, 0xFFE9B04A), paints(file("@drawable/ganimede_colour_black")), "Colori su nero");
    }

    /**
     * Decision 2, first round's defect 2: each zone of the themed layer composes to the table's alpha. The halo and the spot are
     * their own tone, not stacked on the bands (0x6E over 0x91 would show 0xC0); the shadow lies over the disc at 19% as in the
     * colour icon, so what it covers composes with it, 1 - (1 - a)(1 - 0x30/255).
     */
    public static void testTheThemedIconHasEachZoneAtItsTablesAlpha() throws IOException {
        zones(file(adaptiveIcon().get("monochrome")), ICON_OFF, ICON_K, IdentityIconsTest::themed, "the themed icon");
    }

    /** Defect 3: Android does not antialias a clip-path, so the themed icon and the notification draw the disc as closed paths. */
    public static void testTheThemedAndTheNotificationIconsDrawWithoutClipPath() throws IOException {
        for (Path f : List.of(file(adaptiveIcon().get("monochrome")), file("@drawable/ic_stat_ganimede")))
            yes(!read(f).replaceAll("(?s)<!--.*?-->", "").contains("<clip-path"), f + " draws its shapes without a <clip-path>, whose edge is not antialiased");
    }

    /**
     * Point c: both drawn layers are the 108 dp adaptive canvas in units of 1 dp, and the mark keeps inside the 66 dp safe circle:
     * its farthest point, the moon's outer edge, is (44 + 11.5) × 0.5904 = 32.77 dp from the centre, the limit 33.
     */
    public static void testTheAdaptiveLayersKeepTheMarkInsideTheSafeCircle() throws IOException {
        Map<String, String> layers = adaptiveIcon();
        for (String layer : List.of("foreground", "monochrome")) {
            Path f = file(layers.get(layer));
            Map<String, String> v = attrs(tag(read(f), "vector"));
            eq(List.of(108f, 108f, 108f, 108f), List.of(number(v.get("width"), 0), number(v.get("height"), 0), number(v.get("viewportWidth"), 0),
                    number(v.get("viewportHeight"), 0)), layer + ": width, height (dp), viewport width and height");
            double far = farthest(render(f));
            yes(far > 32.6 && far <= 33, layer + ": the moon's outer edge 32.77 dp from the centre, inside the 33 dp safe circle; got " + far);
        }
    }

    /** Point a: the silhouette is full alpha everywhere but its two light bands, empty at y 31.0–37.7 and 61.7–65.6 of the box. */
    public static void testTheNotificationSilhouetteHasItsTwoBandsEmpty() throws IOException {
        zones(file("@drawable/ic_stat_ganimede"), STAT_OFF, STAT_K, IdentityIconsTest::silhouette, "the notification icon");
    }

    private record Zone(String name, int alpha) {}

    private interface Drawing { Zone at(double x, double y); }

    /** The themed layer's ink at a point of the box: the Disegno with the alphas of the table "Icona a tema". */
    private static Zone themed(double x, double y) {
        if (ringOrMoon(x, y)) return new Zone("the ring and the moon", TONES[12]);
        if (far(x, y, 50, 50, 29)) return new Zone("outside the mark", 0);
        double band = 50 + (y - 50) * 26 / 29;
        Zone z = new Zone("Jupiter's ground", TONES[0]);
        for (int i = 0; i < BAND_Y.length; i++)
            if (band >= BAND_Y[i][0] && band < BAND_Y[i][1]) z = new Zone("the band " + BAND_Y[i][0] + "–" + BAND_Y[i][1], TONES[1 + i]);
        if (spot(x, y, 7.25, 3.35)) z = new Zone("the halo", TONES[9]);
        if (spot(x, y, 4.9, 2.3)) z = new Zone("the Great Red Spot", TONES[10]);
        if (far(x, y, 36.39, 50, 34.8))
            z = new Zone(z.name() + " in the shadow", Math.round(z.alpha() + TONES[11] - z.alpha() * TONES[11] / 255f));
        return z;
    }

    /** Point a's silhouette at a point of the box: one ink at full alpha, the two light bands of the simple drawing empty. */
    private static Zone silhouette(double x, double y) {
        if (ringOrMoon(x, y)) return new Zone("the ring and the moon", 0xFF);
        if (far(x, y, 50, 50, 29)) return new Zone("outside the mark", 0);
        if (y >= 31.0 && y < 37.7) return new Zone("the band 31.0–37.7, empty", 0);
        if (y >= 61.7 && y < 65.6) return new Zone("the band 61.7–65.6, empty", 0);
        return new Zone("Jupiter's disc", 0xFF);
    }

    /** The ring (centre 50,50, radius 42, stroke 8, round caps, from -66° to +9° through the left) or the moon (radius 11.5). */
    private static boolean ringOrMoon(double x, double y) {
        double d = Math.sqrt((x - 50) * (x - 50) + (y - 50) * (y - 50));
        if (Math.abs(d - 42) <= 4) {
            double a = Math.toDegrees(Math.atan2(y - 50, x - 50));
            if (a <= -66 || a >= 9) return true;
        }
        return !far(x, y, END1_X, END1_Y, 4) || !far(x, y, END2_X, END2_Y, 4) || !far(x, y, MOON_X, MOON_Y, 11.5);
    }

    private static boolean far(double x, double y, double cx, double cy, double r) { return (x - cx) * (x - cx) + (y - cy) * (y - cy) > r * r; }

    /** Inside the ellipse of these half-axes centred where the halo and the Great Red Spot are, (65.95, 57.25). */
    private static boolean spot(double x, double y, double rx, double ry) {
        return (x - 65.95) * (x - 65.95) / (rx * rx) + (y - 57.25) * (y - 57.25) / (ry * ry) <= 1;
    }

    /** Every zone of the box, drawn at off + k × box dp, has its alpha in the render (within 2), read EDGE_DP away from its edges. */
    private static void zones(Path vector, double off, double k, Drawing want, String what) throws IOException {
        BufferedImage img = render(vector);
        double m = EDGE_DP / k;
        Map<String, Set<String>> wrong = new TreeMap<>();
        for (int j = 0; j < img.getHeight(); j++)
            for (int i = 0; i < img.getWidth(); i++) {
                double x = ((i + .5) / SCALE - off) / k, y = ((j + .5) / SCALE - off) / k;
                Zone z = want.at(x, y);
                boolean edge = false;
                for (int d = 0; d < 8 && !edge; d++) edge = !z.equals(want.at(x + m * Math.cos(d * Math.PI / 4), y + m * Math.sin(d * Math.PI / 4)));
                int got = img.getRGB(i, j) >>> 24;
                if (!edge && Math.abs(got - z.alpha()) > 2) wrong.computeIfAbsent(z.name() + " " + alpha(z.alpha()), n -> new TreeSet<>()).add(alpha(got));
            }
        eq(Map.of(), wrong, what + ": zones (the spec's alpha) drawn at other alphas");
    }

    private static String alpha(int a) { return String.format("#%02X", a); }

    /** The distance in dp from the canvas's centre to the farthest painted pixel. */
    private static double farthest(BufferedImage img) {
        double far = 0, c = img.getWidth() / 2.0;
        for (int j = 0; j < img.getHeight(); j++)
            for (int i = 0; i < img.getWidth(); i++)
                if (img.getRGB(i, j) >>> 24 > 0) far = Math.max(far, Math.sqrt((i + .5 - c) * (i + .5 - c) + (j + .5 - c) * (j + .5 - c)));
        return far / SCALE;
    }

    /** The vector as Android draws it, without antialiasing, at SCALE pixels per dp: groups, clip-paths, fills and strokes. */
    private static BufferedImage render(Path vector) throws IOException {
        String xml = read(vector).replaceAll("(?s)<!--.*?-->", "");
        Map<String, String> v = attrs(tag(xml, "vector"));
        float w = number(v.get("width"), 0), h = number(v.get("height"), 0), whole = number(v.get("alpha"), 1);
        BufferedImage img = new BufferedImage(Math.round(w * SCALE), Math.round(h * SCALE), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(w * SCALE / number(v.get("viewportWidth"), 0), h * SCALE / number(v.get("viewportHeight"), 0));
        Deque<Shape> clips = new LinkedList<>(); // the clip each open group restores at its end (null: none)
        Matcher t = Pattern.compile("<(/?)(group|clip-path|path)\\b[^>]*>").matcher(xml);
        while (t.find()) {
            Map<String, String> a = attrs(t.group());
            if (t.group(2).equals("group")) {
                yes(a.keySet().stream().noneMatch(n -> n.matches("rotation|pivot[XY]|scale[XY]|translate[XY]")), vector + ": groups without transforms, which this render does not apply");
                if (!t.group(1).isEmpty()) g.setClip(clips.pop());
                else if (!t.group().endsWith("/>")) clips.push(g.getClip());
                continue;
            }
            Path2D.Double shape = shape(a.get("pathData"));
            if (t.group(2).equals("clip-path")) {
                g.clip(shape);
                continue;
            }
            shape.setWindingRule("evenOdd".equals(a.get("fillType")) ? Path2D.WIND_EVEN_ODD : Path2D.WIND_NON_ZERO);
            if (a.get("fillColor") != null) {
                g.setColor(new Color(drawn(a.get("fillColor"), number(a.get("fillAlpha"), 1) * whole), true));
                g.fill(shape);
            }
            if (a.get("strokeColor") != null && number(a.get("strokeWidth"), 0) > 0) {
                g.setColor(new Color(drawn(a.get("strokeColor"), number(a.get("strokeAlpha"), 1) * whole), true));
                g.setStroke(new BasicStroke(number(a.get("strokeWidth"), 0), List.of("butt", "round", "square").indexOf(a.getOrDefault("strokeLineCap", "butt")),
                        List.of("miter", "round", "bevel").indexOf(a.getOrDefault("strokeLineJoin", "miter")), number(a.get("strokeMiterLimit"), 4)));
                g.draw(shape);
            }
        }
        g.dispose();
        return img;
    }

    /** pathData as a shape: SVG's path grammar, absolute and relative commands, implicit repeats; arcs as chords of 1° at most. */
    private static Path2D.Double shape(String d) {
        List<String> ts = new ArrayList<>();
        Matcher tok = Pattern.compile("[MmLlHhVvCcSsQqTtAaZz]|[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?").matcher(d);
        while (tok.find()) ts.add(tok.group());
        Path2D.Double p = new Path2D.Double();
        double x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0; // the pen, its subpath's start, the last control point
        char cmd = 'M', last = ' ';
        for (int[] i = {0}; i[0] < ts.size(); ) {
            if (ts.get(i[0]).matches("[A-Za-z]")) cmd = ts.get(i[0]++).charAt(0);
            java.util.function.DoubleSupplier n = () -> Double.parseDouble(ts.get(i[0]++));
            boolean rel = Character.isLowerCase(cmd);
            double ox = rel ? x : 0, oy = rel ? y : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'Z' -> { p.closePath(); x = sx; y = sy; }
                case 'M' -> { x = ox + n.getAsDouble(); y = oy + n.getAsDouble(); p.moveTo(x, y); sx = x; sy = y; cmd = rel ? 'l' : 'L'; }
                case 'L' -> { x = ox + n.getAsDouble(); y = oy + n.getAsDouble(); p.lineTo(x, y); }
                case 'H' -> { x = ox + n.getAsDouble(); p.lineTo(x, y); }
                case 'V' -> { y = oy + n.getAsDouble(); p.lineTo(x, y); }
                case 'C', 'S' -> {
                    boolean s = Character.toUpperCase(cmd) == 'S', after = "CcSs".indexOf(last) >= 0;
                    double x1 = s ? (after ? 2 * x - cx : x) : ox + n.getAsDouble(), y1 = s ? (after ? 2 * y - cy : y) : oy + n.getAsDouble();
                    cx = ox + n.getAsDouble(); cy = oy + n.getAsDouble(); x = ox + n.getAsDouble(); y = oy + n.getAsDouble();
                    p.curveTo(x1, y1, cx, cy, x, y);
                }
                case 'Q', 'T' -> {
                    boolean after = "QqTt".indexOf(last) >= 0;
                    if (Character.toUpperCase(cmd) == 'T') { cx = after ? 2 * x - cx : x; cy = after ? 2 * y - cy : y; }
                    else { cx = ox + n.getAsDouble(); cy = oy + n.getAsDouble(); }
                    x = ox + n.getAsDouble(); y = oy + n.getAsDouble();
                    p.quadTo(cx, cy, x, y);
                }
                case 'A' -> {
                    double rx = n.getAsDouble(), ry = n.getAsDouble(), phi = n.getAsDouble(), large = n.getAsDouble(), sweep = n.getAsDouble();
                    double x2 = ox + n.getAsDouble(), y2 = oy + n.getAsDouble();
                    arc(p, x, y, rx, ry, phi, large != 0, sweep != 0, x2, y2);
                    x = x2; y = y2;
                }
                default -> throw new AssertionError("pathData command " + cmd + " in " + d);
            }
            last = cmd;
            if (Character.toUpperCase(cmd) == 'Z') cmd = ' ';
        }
        return p;
    }

    /** SVG's endpoint arc from (x1, y1) as chords of 1° at most, through its centre (SVG 1.1, appendix F.6.5). */
    private static void arc(Path2D p, double x1, double y1, double rx, double ry, double phi, boolean large, boolean sweep, double x2, double y2) {
        if (x1 == x2 && y1 == y2) return;
        if (rx == 0 || ry == 0) { p.lineTo(x2, y2); return; }
        rx = Math.abs(rx); ry = Math.abs(ry);
        double c = Math.cos(Math.toRadians(phi)), s = Math.sin(Math.toRadians(phi));
        double xp = c * (x1 - x2) / 2 + s * (y1 - y2) / 2, yp = -s * (x1 - x2) / 2 + c * (y1 - y2) / 2;
        double grow = xp * xp / (rx * rx) + yp * yp / (ry * ry);
        if (grow > 1) { rx *= Math.sqrt(grow); ry *= Math.sqrt(grow); }
        double num = rx * rx * ry * ry - rx * rx * yp * yp - ry * ry * xp * xp, den = rx * rx * yp * yp + ry * ry * xp * xp;
        double f = (large == sweep ? -1 : 1) * Math.sqrt(Math.max(0, num / den)), cxp = f * rx * yp / ry, cyp = -f * ry * xp / rx;
        double cx = c * cxp - s * cyp + (x1 + x2) / 2, cy = s * cxp + c * cyp + (y1 + y2) / 2;
        double t1 = Math.atan2((yp - cyp) / ry, (xp - cxp) / rx), dt = Math.atan2((-yp - cyp) / ry, (-xp - cxp) / rx) - t1;
        if (sweep && dt < 0) dt += 2 * Math.PI;
        if (!sweep && dt > 0) dt -= 2 * Math.PI;
        int steps = Math.max(1, (int) Math.ceil(Math.abs(Math.toDegrees(dt))));
        for (int i = 1; i <= steps; i++) {
            double t = t1 + dt * i / steps;
            p.lineTo(cx + rx * c * Math.cos(t) - ry * s * Math.sin(t), cy + rx * s * Math.cos(t) + ry * c * Math.sin(t));
        }
    }

    /** The vector paints exactly these colours: each one, nothing else (an alpha within 1 of the spec's: its rounding). */
    private static void ink(int[] want, List<Integer> got, String what) {
        List<Integer> spec = new ArrayList<>();
        for (int c : want) spec.add(c);
        eq(List.of(), unmatched(spec, got), what + ": colours of the spec it does not paint");
        eq(List.of(), unmatched(got, spec), what + ": colours it paints that the spec does not have");
    }

    private static List<String> unmatched(List<Integer> these, List<Integer> in) {
        Set<String> out = new TreeSet<>();
        for (int c : these)
            if (in.stream().noneMatch(d -> (c & 0xFFFFFF) == (d & 0xFFFFFF) && Math.abs((c >>> 24) - (d >>> 24)) <= 1)) out.add(hex(c));
        return new ArrayList<>(out);
    }

    private static int[] with(int[] base, int... more) {
        int[] all = java.util.Arrays.copyOf(base, base.length + more.length);
        System.arraycopy(more, 0, all, base.length, more.length);
        return all;
    }

    private static String hex(int argb) { return String.format("#%08X", argb); }

    /** The drawer's icon: the .IconDefault alias's android:icon, an adaptive icon, its layers' references by name. */
    private static Map<String, String> adaptiveIcon() throws IOException {
        Matcher alias = Pattern.compile("<activity-alias\\s[^>]*android:name=\"\\.IconDefault\"[^>]*>").matcher(read(Path.of("src/main/AndroidManifest.xml")));
        yes(alias.find(), "the .IconDefault alias is declared");
        String icon = attrs(alias.group()).get("icon"), xml = read(file(icon));
        yes(xml.contains("<adaptive-icon"), icon + " is an adaptive icon");
        Map<String, String> layers = new HashMap<>();
        Matcher l = Pattern.compile("<(background|foreground|monochrome)\\s[^>]*>").matcher(xml);
        while (l.find()) layers.put(l.group(1), attrs(l.group()).get("drawable"));
        return layers;
    }

    /** A ground of one colour: a colour itself, or a vector that paints only it. */
    private static int ground(String ref) throws IOException {
        if (ref.startsWith("@color/") || ref.startsWith("#")) return argb(ref);
        List<Integer> all = paints(file(ref));
        Set<String> colours = new TreeSet<>();
        for (int c : all) colours.add(hex(c));
        eq(1, colours.size(), "colours of the ground " + ref + " " + colours);
        return all.get(0);
    }

    /** The one XML file of a reference such as @drawable/ic_launcher, whatever its folder's qualifiers. */
    private static Path file(String ref) throws IOException {
        Matcher m = Pattern.compile("@(drawable|mipmap)/(\\w+)").matcher(String.valueOf(ref));
        yes(m.matches(), ref + " is a drawable");
        List<Path> found = new ArrayList<>();
        try (Stream<Path> dirs = Files.list(RES)) {
            for (Path d : (Iterable<Path>) dirs::iterator)
                if (d.getFileName().toString().matches(m.group(1) + "(-.*)?") && Files.exists(d.resolve(m.group(2) + ".xml")))
                    found.add(d.resolve(m.group(2) + ".xml"));
        }
        eq(1, found.size(), "XML files of " + ref + " " + found);
        return found.get(0);
    }

    /** Every colour the vector paints with, its alpha as drawn (fillAlpha, strokeAlpha and the vector's alpha applied); none transparent. */
    private static List<Integer> paints(Path vector) throws IOException {
        String xml = read(vector).replaceAll("(?s)<!--.*?-->", "");
        yes(xml.contains("<vector"), vector + " is a vector");
        yes(!xml.contains("<gradient"), vector + " paints flat colours");
        float whole = number(attrs(tag(xml, "vector")).get("alpha"), 1);
        List<Integer> out = new ArrayList<>();
        Matcher p = Pattern.compile("<path\\b[^>]*>").matcher(xml);
        while (p.find()) {
            Map<String, String> a = attrs(p.group());
            add(out, a.get("fillColor"), number(a.get("fillAlpha"), 1) * whole);
            if (number(a.get("strokeWidth"), 0) > 0) add(out, a.get("strokeColor"), number(a.get("strokeAlpha"), 1) * whole);
        }
        return out;
    }

    private static void add(List<Integer> out, String colour, float alpha) throws IOException {
        if (colour == null) return;
        int c = drawn(colour, alpha);
        if (c >>> 24 > 0) out.add(c);
    }

    /** A colour attribute with its alpha attributes applied, as drawn. */
    private static int drawn(String colour, float alpha) throws IOException {
        int c = argb(colour);
        return Math.round((c >>> 24) * alpha) << 24 | c & 0xFFFFFF;
    }

    /** #RGB, #ARGB, #RRGGBB, #AARRGGBB, a colour of res/values or one of Android's plain ones. */
    private static int argb(String v) throws IOException {
        if (v.startsWith("@color/")) {
            String name = v.substring(7);
            String defined = null;
            try (Stream<Path> files = Files.list(RES.resolve("values"))) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    Matcher m = Pattern.compile("<color\\s+name=\"" + name + "\"\\s*>\\s*([^<\\s]+)\\s*</color>").matcher(read(f));
                    if (m.find()) defined = m.group(1);
                }
            }
            yes(defined != null, v + " is defined in res/values");
            return argb(defined);
        }
        switch (v) {
            case "@android:color/white": return 0xFFFFFFFF;
            case "@android:color/black": return 0xFF000000;
            case "@android:color/transparent": return 0;
            default: break;
        }
        yes(v.matches("#(\\p{XDigit}{3,4}|\\p{XDigit}{6}|\\p{XDigit}{8})"), v + " is a colour");
        String h = v.substring(1);
        if (h.length() <= 4) h = h.replaceAll("(.)", "$1$1");
        long n = Long.parseLong(h, 16);
        return (int) (h.length() == 6 ? 0xFF000000L | n : n);
    }

    private static float number(String v, float absent) { return v == null ? absent : Float.parseFloat(v.replace("dp", "")); }

    private static String tag(String xml, String name) {
        Matcher m = Pattern.compile("<" + name + "\\b[^>]*>").matcher(xml);
        yes(m.find(), "a <" + name + "> element");
        return m.group();
    }

    private static Map<String, String> attrs(String tag) {
        Map<String, String> out = new HashMap<>();
        Matcher m = Pattern.compile("android:(\\w+)=\"([^\"]*)\"").matcher(tag);
        while (m.find()) out.put(m.group(1), m.group(2));
        return out;
    }

    private static String read(Path p) throws IOException { return Files.readString(p, StandardCharsets.UTF_8); }
}
