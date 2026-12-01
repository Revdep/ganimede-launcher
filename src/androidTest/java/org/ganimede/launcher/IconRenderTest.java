package org.ganimede.launcher;

import static org.ganimede.launcher.Pictures.RED;
import static org.ganimede.launcher.Pictures.WHITE;
import static org.ganimede.launcher.Pictures.alike;
import static org.ganimede.launcher.Pictures.box;
import static org.ganimede.launcher.Pictures.count;
import static org.ganimede.launcher.Pictures.crop;
import static org.ganimede.launcher.Pictures.diff;
import static org.ganimede.launcher.Pictures.gray;
import static org.ganimede.launcher.Pictures.hex;
import static org.ganimede.launcher.Pictures.icon;
import static org.ganimede.launcher.Pictures.offset;
import static org.ganimede.launcher.Pictures.pixels;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Rect;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * R1, the home's icons drawn by the icon model (issue 078: glyph treatment x plate, with fill and colour) and the built-in
 * Arcticons set (077), (was e2e/sections/18-icons-a.sh and the first three steps of 18-icons-b.sh). Each
 * icon is the home's own view drawn on a Bitmap over black, which stands for the dark wallpaper (Pictures). Each check of the
 * shell steps, and the assertion that replaced it:
 * <pre>
 * Line + Circle + Solid draws the accent plate:                                  lineCircleSolidDrawsTheAccentPlate
 *   Line changes the icon                                                    diff(original, line circle) > 0
 *   the plate uses the chosen red accent                                     count(RED) > 20
 * Text colour, no plate:                                                         textColourNoPlate
 *   Monochrome glyph at alpha D0, no plate                                   white 0, gray 0.72..0.88 > 20, red 0
 *   theme colour differs from text colour                                    diff(text, accent) > 0
 * No plate colours: the glyph in the accent, nothing behind it, the fill means nothing   noPlateColours
 *   accent glyph without a plate                                                    count(RED) > 20
 *   no plate: the crop's corners are the wallpaper                                  the 4 corners alike Original's
 *   no plate: Soft looks as Solid                                                   diff(solid, soft) == 0
 * Solid and soft plate                                                            solidAndSoftPlate
 *   solid: white glyph on the red plate                                             count(WHITE) > 20 in the red box
 *   soft: a red border at the plate's left edge                                     pixel (box.left + 1, middle) alike E01010
 *   soft: a faint plate                                                             a pixel inside neither red nor the plateless one
 *   soft: no white glyph                                                            count(WHITE) == 0 in the box
 * Text colour on a solid plate                                                    textColourOnASolidPlate
 *   white plate with a dark glyph, no red                                           white > 20, #1B1820 > 20, red 0
 * Default accent: the glyph stays readable on the plate                           defaultAccentGlyphStaysReadable
 *   default accent: lavender plate with dark glyph                                  #B9A8F5 > 20, #1B1820 > 20
 * Built-in Arcticons pack draws Calendar in the accent:                          builtinPackDrawsCalendarInTheAccent
 *   the built-in pack changes Calendar's icon                                diff(own, built-in) > 0
 *   the built-in icon is drawn in the red accent                             count(RED) > 20
 * Built-in treatments differ, the glyph centred on its plate:                    builtinTreatmentsDifferGlyphCentred
 *   Line, Bold, Sharp, Duotone and Hollow differ                             5 different pictures
 *   Original draws a built-in icon as Line                                   diff(original, line) == 0
 *   built-in glyph centred on its plate                                      doubled offset of the WHITE and RED boxes <= 4
 * (18-icons-b) Duotone fills the closed shapes at 32%; Hollow is centred on its plate   duotoneFillsHollowCentred
 *   Duotone: stroke pixels in the accent                                            count(RED) > 20 in Duotone and in Line
 *   Duotone: translucent fill pixels Line does not have                             differing from Line, not red, > 20
 *   Duotone + squircle + soft: a red border at the plate's left edge                pixel (box.left + 1, middle) alike E01010
 *   Duotone + squircle + soft: no white pixel                                       count(WHITE) == 0 in the box
 *   Hollow glyph centred on its plate                                               doubled offset <= 4
 * (18-icons-b) An old-style (not adaptive) icon stays as it is with Original and a shape   oldStyleIconStaysAsItIs
 *   a square icon is not cut to the circle                                          diff(none, circle) == 0
 * (18-icons-b) Built-in set with Original: covered apps get the accent glyph, the others keep their own colours   builtinSetWithOriginal
 *   Original + built-in set: Calendar is the red accent glyph                       count(RED) > 20
 *   Original + built-in set: the uncovered fixture keeps its own green              #2E7D32 > 20, red 0
 *   Original + built-in set + Text colour: Calendar's glyph is white                white > 20, red 0
 * </pre>
 * Over black instead of the wallpaper, "the corners are the wallpaper" is "the corners are as with Original" (both black),
 * and alpha D0 white is gray 0.82 as it was on the dark wallpaper. The fixture app (e2e/fixture) is installed by
 * tools/instrument.sh.
 */
@RunWith(AndroidJUnit4.class)
public final class IconRenderTest {
    static final int CALENDAR = 0; // the first favourite of the seed
    static final String BUILTIN = "builtin:arcticons";
    static final int ACCENT = 0xFFE01010, INK = 0xFF1B1820;
    private static final int FIXTURE_ROW = 1; // after Calendar, when both are favourites
    private static final String FIXTURE = "org.ganimede.fixture/org.ganimede.fixture.Open";
    private static final String CAL = "com.google.android.calendar/com.android.calendar.AllInOneActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test public void lineCircleSolidDrawsTheAccentPlate() throws Exception {
        home(model(seed(80).putBoolean("hide_labels", true), "original", "none", "solid", "accent"));
        Bitmap original = icon(CALENDAR, false);
        home(model(ganimede.prefs().edit(), "line", "circle", "solid", "accent"));
        Bitmap line = icon(CALENDAR, true);
        assertTrue("Line leaves the icon unchanged", diff(original, line) > 0);
        int red = count(line, RED);
        assertTrue("no chosen accent in the icon (" + red + " pixels)", red > 20);
    }

    /** The old Monochrome was a white glyph at alpha D0 with no plate: over the dark wallpaper (here black) a gray of 0.82. */
    @Test public void textColourNoPlate() throws Exception {
        home(model(seed(80).putBoolean("hide_labels", true), "line", "none", "solid", "text"));
        Bitmap text = icon(CALENDAR, true);
        int white = count(text, WHITE), red = count(text, RED), faded = 0;
        for (int p : pixels(text)) if (gray(p) > 0.72 && gray(p) < 0.88) faded++;
        assertTrue("Monochrome white " + white + ", D0-white " + faded + ", red " + red + " px", white == 0 && faded > 20 && red == 0);
        home(model(ganimede.prefs().edit(), "line", "none", "solid", "accent"));
        assertTrue("theme and text colour look the same", diff(text, icon(CALENDAR, true)) > 0);
    }

    @Test
    public void noPlateColours() throws Exception {
        home(model(seed(80).putBoolean("hide_labels", true), "original", "none", "solid", "accent"));
        Bitmap original = icon(CALENDAR, false);
        home(model(ganimede.prefs().edit(), "line", "none", "solid", "accent"));
        Bitmap accent = icon(CALENDAR, true);
        int red = count(accent, RED);
        assertTrue("no red glyph without a plate (" + red + ")", red > 20);
        int w = accent.getWidth(), h = accent.getHeight(), corners = 0;
        for (int[] xy : new int[][]{{1, 1}, {w - 2, 1}, {1, h - 2}, {w - 2, h - 2}})
            if (alike(accent.getPixel(xy[0], xy[1]), original.getPixel(xy[0], xy[1]))) corners++;
        assertEquals("no plate: corners as Original's (nothing behind the glyph)", 4, corners);
        home(model(ganimede.prefs().edit(), "line", "none", "soft", "accent"));
        assertEquals("no plate: the fill changed the icon", 0, diff(accent, icon(CALENDAR, true)));
    }

    @Test
    public void solidAndSoftPlate() throws Exception {
        // at 80 dp the icon is wider than its cell, which cuts the plate's sides
        home(model(seed(64).putBoolean("hide_labels", true), "line", "none", "solid", "accent"));
        Bitmap nop = icon(CALENDAR, true);
        home(model(ganimede.prefs().edit(), "line", "squircle", "solid", "accent"));
        Bitmap solid = icon(CALENDAR, true);
        home(model(ganimede.prefs().edit(), "line", "squircle", "soft", "accent"));
        Bitmap soft = icon(CALENDAR, true);
        Rect plate = box(solid, RED);
        assertNotNull("solid: no red plate found", plate);
        int white = count(crop(solid, plate), WHITE); // only the plate's square
        assertTrue("solid: glyph white pixels " + white, white > 20);
        int edge = soft.getPixel(plate.left + 1, plate.top + plate.height() / 2);
        assertTrue("soft: left edge is " + hex(edge), alike(edge, ACCENT));
        int ix = plate.left + plate.width() / 6, iy = plate.top + plate.height() / 2; // inside the plate, left of the glyph
        int inner = soft.getPixel(ix, iy);
        assertTrue("soft: inside the plate " + hex(inner), !alike(inner, ACCENT) && !alike(inner, nop.getPixel(ix, iy)));
        white = count(crop(soft, plate), WHITE);
        assertEquals("soft: white pixels on the plate", 0, white);
    }

    @Test
    public void textColourOnASolidPlate() throws Exception {
        home(model(seed(64).putBoolean("hide_labels", true), "line", "circle", "solid", "text"));
        Bitmap b = icon(CALENDAR, true);
        int plate = count(b, WHITE), glyph = count(b, INK), red = count(b, RED);
        assertTrue("text plate: white " + plate + ", dark " + glyph + ", red " + red, plate > 20 && glyph > 20 && red == 0);
    }

    @Test
    public void defaultAccentGlyphStaysReadable() throws Exception {
        home(model(seed(64).putBoolean("hide_labels", true).putInt("accent", -4609803), "line", "circle", "solid", "accent"));
        Bitmap b = icon(CALENDAR, true);
        int plate = count(b, 0xFFB9A8F5), glyph = count(b, INK);
        assertTrue("default accent: plate " + plate + ", glyph " + glyph + " pixels", plate > 20 && glyph > 20);
    }

    @Test public void builtinPackDrawsCalendarInTheAccent() throws Exception {
        home(seed(80)); // the seed's squircle: the own icon is drawn on the icon thread too
        Bitmap own = icon(CALENDAR, true);
        home(ganimede.prefs().edit().putString("icon_pack", BUILTIN));
        Bitmap builtin = icon(CALENDAR, true);
        int d = diff(own, builtin);
        assertTrue("the built-in pack leaves Calendar's icon unchanged", d > 0);
        int red = count(builtin, RED);
        assertTrue("no red accent in the built-in icon (" + red + " pixels)", red > 20);
    }

    @Test public void builtinTreatmentsDifferGlyphCentred() throws Exception {
        SharedPreferences.Editor e = seed(64).putString("icon_pack", BUILTIN).putBoolean("hide_labels", true);
        List<Bitmap> treatments = new ArrayList<>();
        Bitmap original = null, line = null;
        for (String g : new String[]{"original", "line", "bold", "sharp", "duotone", "hollow"}) {
            home(model(e, g, "circle", "solid", "accent"));
            e = ganimede.prefs().edit();
            Bitmap b = icon(CALENDAR, true);
            if (g.equals("original")) original = b; else treatments.add(b);
            if (g.equals("line")) line = b;
        }
        int different = 0;
        for (int i = 0; i < treatments.size(); i++) {
            boolean seen = false;
            for (int j = 0; j < i; j++) seen |= diff(treatments.get(i), treatments.get(j)) == 0;
            if (!seen) different++;
        }
        assertEquals("different of Line, Bold, Sharp, Duotone, Hollow", 5, different);
        assertEquals("built-in Original differs from Line (it has no colours of its own)", 0, diff(original, line));
        assertCentred("built-in glyph", line);
    }

    @Test
    public void duotoneFillsHollowCentred() throws Exception {
        home(model(seed(64).putString("icon_pack", BUILTIN).putBoolean("hide_labels", true), "line", "none", "solid", "accent"));
        Bitmap line = icon(CALENDAR, true);
        home(model(ganimede.prefs().edit(), "duotone", "none", "solid", "accent"));
        Bitmap duo = icon(CALENDAR, true);
        int strokeDuo = count(duo, RED), strokeLine = count(line, RED), fill = 0;
        assertTrue("Duotone: " + strokeDuo + " accent pixels (Line " + strokeLine + "), expected more than 20", strokeDuo > 20 && strokeLine > 20);
        // the fill: pixels that are neither the accent nor what Line shows at the same spot (the background beside the stroke)
        int[] d = pixels(duo), l = pixels(line);
        for (int i = 0; i < d.length; i++) if (!Pictures.near(d[i], RED) && differs3(d[i], l[i])) fill++;
        assertTrue("Duotone: " + fill + " fill pixels, expected more than 20", fill > 20);

        home(model(ganimede.prefs().edit(), "duotone", "squircle", "soft", "accent"));
        Bitmap soft = icon(CALENDAR, true);
        home(model(ganimede.prefs().edit(), "line", "squircle", "solid", "accent"));
        Rect plate = box(icon(CALENDAR, true), RED);
        assertNotNull("Duotone soft: no red plate found", plate);
        int edge = soft.getPixel(plate.left + 1, plate.top + plate.height() / 2);
        assertTrue("Duotone soft: left edge is " + hex(edge), alike(edge, ACCENT));
        assertEquals("Duotone soft: white pixels on the plate", 0, count(crop(soft, plate), WHITE));

        home(model(ganimede.prefs().edit(), "hollow", "circle", "solid", "accent"));
        assertCentred("Hollow glyph", icon(CALENDAR, true));
    }

    /** ImageMagick's difference composite, gray, -threshold 3%: the two pixels differ by more than 3% in luma. */
    private static boolean differs3(int a, int b) {
        int r = Math.abs(android.graphics.Color.red(a) - android.graphics.Color.red(b));
        int g = Math.abs(android.graphics.Color.green(a) - android.graphics.Color.green(b));
        int bl = Math.abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b));
        return gray(0xFF000000 | r << 16 | g << 8 | bl) > 0.03;
    }

    @Test
    public void oldStyleIconStaysAsItIs() throws Exception {
        home(model(seed(0).putString("fav", FIXTURE).putBoolean("hide_labels", true), "original", "none", "solid", "accent"));
        Bitmap none = icon(0, false);
        home(model(ganimede.prefs().edit(), "original", "circle", "solid", "accent"));
        assertEquals("a square icon changed with the circle shape", 0, diff(none, icon(0, false)));
    }

    @Test
    public void builtinSetWithOriginal() throws Exception {
        home(model(seed(0).putString("fav", CAL + "\n" + FIXTURE).putBoolean("hide_labels", true)
                .putString("icon_pack", BUILTIN), "original", "none", "solid", "accent"));
        int red = count(icon(CALENDAR, true), RED);
        assertTrue("Original + built-in set: Calendar has " + red + " red px", red > 20);
        Bitmap fixture = icon(FIXTURE_ROW, false);
        int green = count(fixture, 0xFF2E7D32);
        red = count(fixture, RED);
        assertTrue("Original + built-in set: fixture green " + green + ", red " + red + " px", green > 20 && red == 0);
        home(model(ganimede.prefs().edit(), "original", "none", "solid", "text"));
        Bitmap text = icon(CALENDAR, true);
        int white = count(text, WHITE);
        red = count(text, RED);
        assertTrue("Original + built-in set + Text colour: white " + white + ", red " + red + " px", white > 20 && red == 0);
    }

    /** The glyph (white) centred on its plate (red): the doubled offset of their boxes' centres within 4 px. */
    static void assertCentred(String what, Bitmap b) {
        Rect glyph = box(b, WHITE), plate = box(b, RED);
        assertTrue(what + ": no white glyph or red plate", glyph != null && plate != null);
        int[] o = offset(glyph, plate);
        assertTrue(what + " off centre by " + o[0] + "/2, " + o[1] + "/2 px (glyph " + glyph + ", plate " + plate + ")",
                Math.abs(o[0]) <= 4 && Math.abs(o[1]) <= 4);
    }

    /** e2e/lib.sh seed with the red accent and, when size > 0, the icon size. */
    private SharedPreferences.Editor seed(int size) {
        SharedPreferences.Editor e = ganimede.seed().putInt("accent", ACCENT);
        if (size > 0) e.putInt("icon_size", size);
        return e;
    }

    /** e2e/lib.sh model: the four icon settings. */
    static SharedPreferences.Editor model(SharedPreferences.Editor e, String glyph, String container, String fill, String colour) {
        return e.putString("icon_glyph", glyph).putString("icon_container", container).putString("icon_fill", fill).putString("icon_color", colour);
    }

    /** The settings written whole, then the home started again with them (lib.sh setp's restart). */
    private void home(SharedPreferences.Editor e) throws InterruptedException {
        assertTrue("prefs not written", e.commit());
        ganimede.launchHome();
    }
}
