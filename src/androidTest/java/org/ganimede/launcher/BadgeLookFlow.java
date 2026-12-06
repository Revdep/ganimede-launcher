package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Issue 161, Specifica approvata (mock issues/img/161-mock.png, screens 03-05): Settings > Notifiche > "Aspetto del badge"
 * and "Modifica fascia". The rules (bands, colours, contrast, corners) are core's BadgeBandsTest and BadgeLookTest; here the
 * page's controls save them and the live preview follows. Prefs: BadgeLook's badge_shape, badge_bubble, badge_text,
 * badge_by_count (default off, issue 230: the tests of the bands turn it on, byCount()), badge_bands (BadgeBands.encode, default "3:ff8ad5a3;8:fff3d779;12:fff5ad70;+:fff28f98").
 * Ids (res/values/ids.xml, on the real views):
 * <pre>
 * settings_notifications       the "Notifiche" row on the settings home
 * settings_badge_look          the "Aspetto del badge" row on the Notifiche page
 * badge_preview                the live preview; in it four badge_preview_app (tag: the app's key), the four most used apps
 *                              (prefs "use:"+key), most used first, each with an entry_badge (Entries.addBadge) counting 2, 6, 11, 15
 * badge_shape                  a shape tile, tag: "round" / "square" / "teardrop" (BadgeLook.SHAPES)
 * badge_bubble, badge_text     a colour swatch, tag: its colour as an Integer, 0 for Automatico
 * settings_toggle "badge_by_count"  "Colore secondo il numero" (SettingsKit.toggle)
 * badge_band                   a band's row (shown only with the switch on), tag: its index as an Integer, in order; in it
 *                              badge_band_range ("1–3", en dash; the last "13+"), badge_band_delete (the bin), badge_band_edit (the pencil)
 * badge_band_add               "+ Aggiungi fascia"
 * Modifica fascia: badge_band_from (its "Da", a number, not enabled), badge_band_to (the "A" row, absent on the last band) with
 *   SettingsKit's settings_slider_less / settings_slider_value / settings_slider_more in it, badge_band_color (swatches, tag: the
 *   colour as an Integer), badge_band_remove ("Elimina fascia": the band goes, Settings back on "Aspetto del badge")
 * </pre>
 * The preview's badges are read from their state: the GradientDrawable's fill and corners, the text colour; never pixels.
 */
@RunWith(AndroidJUnit4.class)
public final class BadgeLookFlow {
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock",
            CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity",
            CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CHROME = "com.android.chrome/com.google.android.apps.chrome.Main";
    private static final String GREEN = "FF8AD5A3", YELLOW = "FFF3D779", ORANGE = "FFF5AD70", RED = "FFF28F98", BLACK = "FF000000";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private View page;

    @Test
    public void previewShowsTheFourMostUsedAppsMostUsedFirst() throws Exception {
        open(ganimede.seed().putInt("use:" + CHROME, 10).putInt("use:" + CONTACTS, 30).putInt("use:" + CLOCK, 40)
                .putInt("use:" + CALENDAR, 20));
        expect("the preview's apps, most used first", String.join(" ", CLOCK, CONTACTS, CALENDAR, CHROME), d -> {
            List<String> keys = new ArrayList<>();
            for (View app : WidgetPanelKit.descendantsWithId(d.findViewById(R.id.badge_preview), R.id.badge_preview_app))
                keys.add(String.valueOf(app.getTag()));
            return String.join(" ", keys);
        });
    }

    /**
     * Issue 230, Specifica approvata: at a clean state "Colore secondo il numero" is off, the page lists no band and no
     * "+ Aggiungi fascia", and every preview badge is the Automatico bubble red. Turning it on saves it and lists the default
     * bands and "+ Aggiungi fascia".
     */
    @Test
    public void cleanStateHasColourByCountOffAndNoBands() throws Exception {
        open(ganimede.seed());
        onView(allOf(withId(R.id.settings_toggle_switch), isDescendantOfA(SettingsPress.toggle("badge_by_count"))))
                .check(matches(isNotChecked()));
        onView(withId(R.id.badge_band)).check(doesNotExist());
        onView(withId(R.id.badge_band_add)).check(doesNotExist());
        expect("nothing saved: every badge the Automatico bubble red", String.join(" ", RED, RED, RED, RED), d -> shown(d, b -> Pictures.argb(fill(b))));
        ganimede.changes("badge_by_count", true, () -> tap(SettingsPress.toggle("badge_by_count")));
        expect("the switch on: the default bands' rows", "1–3 4–8 9–12 13+", BadgeLookFlow::ranges);
        onView(withId(R.id.badge_band_add)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))); // may sit below the fold
    }

    @Test
    public void previewWithColourByCountShowsOneBadgePerDefaultBand() throws Exception {
        open(byCount());
        expect("the preview's counts, one per default band", "2 6 11 15", d -> shown(d, b -> b.getText().toString()));
        expect("their fills: the bands' green, yellow, orange, red", String.join(" ", GREEN, YELLOW, ORANGE, RED), d -> shown(d, b -> Pictures.argb(fill(b))));
        expect("Automatic text on each: black", String.join(" ", BLACK, BLACK, BLACK, BLACK), d -> shown(d, b -> Pictures.argb(b.getCurrentTextColor())));
        expect("Tonda: every corner half the height", "round round round round", d -> shown(d, BadgeLookFlow::shape));
    }

    @Test
    public void aShapeTileSavesTheShapeAndThePreviewFollows() throws Exception {
        open(ganimede.seed());
        ganimede.changes("badge_shape", "teardrop", () -> tap(allOf(withId(R.id.badge_shape), withTagValue(is((Object) "teardrop")))));
        expect("Goccia in the preview at once: the top-right corner sharp", "teardrop teardrop teardrop teardrop", d -> shown(d, BadgeLookFlow::shape));
    }

    @Test
    public void switchOffHidesTheBandsAndPaintsEveryBadgeTheAutomaticRed() throws Exception {
        open(byCount());
        ganimede.changes("badge_by_count", false, () -> tap(SettingsPress.toggle("badge_by_count")));
        expect("the switch off, Automatico: every badge the bands' fixed red", String.join(" ", RED, RED, RED, RED), d -> shown(d, b -> Pictures.argb(fill(b))));
        onView(withId(R.id.badge_band)).check(doesNotExist());
        onView(withId(R.id.badge_band_add)).check(doesNotExist());
    }

    @Test
    public void aBubbleColourSavesAndPaintsEveryBadgeWithTheSwitchOff() throws Exception {
        open(ganimede.seed());
        int color = firstChosenColour(R.id.badge_bubble);
        ganimede.changes("badge_bubble", color, () -> tap(allOf(withId(R.id.badge_bubble), withTagValue(is((Object) color)))));
        String c = Pictures.argb(color);
        expect("every badge takes the chosen bubble colour", String.join(" ", c, c, c, c), d -> shown(d, b -> Pictures.argb(fill(b))));
    }

    @Test
    public void aTextColourSavesAndThePreviewTakesIt() throws Exception {
        open(ganimede.seed());
        int color = firstChosenColour(R.id.badge_text);
        ganimede.changes("badge_text", color, () -> tap(allOf(withId(R.id.badge_text), withTagValue(is((Object) color)))));
        String c = Pictures.argb(color);
        expect("every count drawn in the chosen colour", String.join(" ", c, c, c, c), d -> shown(d, b -> Pictures.argb(b.getCurrentTextColor())));
    }

    @Test
    public void theDefaultBandsAreListedWithTheirRanges() throws Exception {
        open(byCount());
        expect("the bands' rows", "1–3 4–8 9–12 13+", BadgeLookFlow::ranges);
    }

    @Test
    public void addBandClosesTheLastAtFourNumbersAndAddsAnOpenOneInItsColour() throws Exception {
        open(byCount());
        ganimede.changes("badge_bands", "3:ff8ad5a3;8:fff3d779;12:fff5ad70;16:fff28f98;+:fff28f98", () -> tap(withId(R.id.badge_band_add)));
        expect("13+ became 13–16, a red 17+ after it", "1–3 4–8 9–12 13–16 17+", BadgeLookFlow::ranges);
    }

    @Test
    public void theBinRemovesABandAndTheOneBeforeTakesItsNumbers() throws Exception {
        open(byCount());
        ganimede.changes("badge_bands", "8:ff8ad5a3;12:fff5ad70;+:fff28f98", () -> tap(inBand(1, R.id.badge_band_delete)));
        expect("4–8 gone, the green band runs to 8", "1–8 9–12 13+", BadgeLookFlow::ranges);
    }

    @Test
    public void theOnlyBandsBinIsOff() throws Exception {
        open(byCount().putString("badge_bands", "+:fff28f98"));
        expect("one band, from 1 on", "1+", BadgeLookFlow::ranges);
        onView(inBand(0, R.id.badge_band_delete)).check((bin, missing) -> {
            if (missing != null) throw missing;
            assertFalse("the bin of the only band is off", bin.isEnabled());
        });
    }

    @Test
    public void editBandShowsItsFromFixedAndItsTo() throws Exception {
        open(byCount());
        edit(1);
        onView(withId(R.id.badge_band_from)).check((from, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the 4–8 band's “Da”", "4", ((TextView) from).getText().toString());
            assertFalse("“Da” follows the band before: it cannot be changed", from.isEnabled());
        });
        onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_value)).check(text("the 4–8 band's “A”", "8"));
    }

    @Test
    public void plusOnToMovesTheNextBandsFrom() throws Exception {
        open(byCount());
        edit(1);
        ganimede.changes("badge_bands", "3:ff8ad5a3;9:fff3d779;12:fff5ad70;+:fff28f98",
                () -> onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_more)).perform(SettingsPress.tap()));
        onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_value)).check(text("“A” after one +", "9"));
        pressBack();
        expect("back on the bands: the next one starts after it, no gap", "1–3 4–9 10–12 13+", BadgeLookFlow::ranges);
    }

    @Test
    public void theLastBandHasNoTo() throws Exception {
        open(byCount());
        edit(3);
        onView(withId(R.id.badge_band_from)).check(text("the 13+ band's “Da”", "13"));
        onView(withId(R.id.badge_band_to)).check(doesNotExist());
    }

    @Test
    public void aBandColourSaves() throws Exception {
        open(byCount());
        edit(1);
        int[] other = new int[1];
        onView(withId(R.id.badge_band_from)).check((from, missing) -> {
            if (missing != null) throw missing;
            for (View swatch : WidgetPanelKit.descendantsWithId(from.getRootView(), R.id.badge_band_color))
                if (swatch.getTag() instanceof Integer c && c != 0xFFF3D779 && other[0] == 0) other[0] = c;
            assertNotEquals("a swatch other than the band's yellow", 0, other[0]);
        });
        int color = other[0];
        ganimede.changes("badge_bands", "3:ff8ad5a3;8:" + Integer.toHexString(color) + ";12:fff5ad70;+:fff28f98",
                () -> tap(allOf(withId(R.id.badge_band_color), withTagValue(is((Object) color)))));
    }

    @Test
    public void deleteBandOnItsPageLengthensTheOneBefore() throws Exception {
        open(byCount());
        edit(1);
        ganimede.changes("badge_bands", "8:ff8ad5a3;12:fff5ad70;+:fff28f98", () -> tap(withId(R.id.badge_band_remove)));
        expect("back on “Aspetto del badge”, the green band runs to 8", "1–8 9–12 13+", BadgeLookFlow::ranges);
    }

    // Lot 161, one red pass for CI and the reviews (rule 22): the parts of mocks 03-05 still missing, and the names.

    /** Mock 04: with "Colore secondo il numero" off, a note under it says the colour goes to every badge (badge_single_note); on, none. */
    @Test
    public void switchOffSaysTheColourGoesToEveryBadge() throws Exception {
        open(byCount());
        onView(withId(R.id.badge_single_note)).check(doesNotExist());
        ganimede.changes("badge_by_count", false, () -> tap(SettingsPress.toggle("badge_by_count")));
        SettingsPress.awaitReady(withId(R.id.badge_single_note));
        onView(withId(R.id.badge_single_note)).check(text("the switch-off note", "Il colore scelto si applica a tutti i badge."));
    }

    /**
     * Mock 03 (platform review, P2): each shape tile's picture (badge_shape_sample, a GradientDrawable) is grey, the chosen
     * one in the accent; not the badge's own colour.
     */
    @Test
    public void shapeSamplesAreGreyAndTheChosenOneInTheAccent() throws Exception {
        int accent = 0xFF8AB4F8;
        open(ganimede.seed().putInt("accent", accent).putString("badge_shape", "teardrop"));
        int[] fills = new int[3];
        for (int i = 0; i < 3; i++) {
            int k = i;
            onView(allOf(withId(R.id.badge_shape_sample), isDescendantOfA(allOf(withId(R.id.badge_shape),
                    withTagValue(is((Object) org.ganimede.launcher.core.BadgeLook.SHAPES[i])))))).check((sample, missing) -> {
                if (missing != null) throw missing;
                assertTrue("the shape's picture is a GradientDrawable", sample.getBackground() instanceof GradientDrawable);
                fills[k] = ((GradientDrawable) sample.getBackground()).getColor().getDefaultColor();
            });
        }
        assertEquals("Goccia, the chosen shape, in the accent", Pictures.argb(accent), Pictures.argb(fills[2]));
        assertEquals("Tonda and Quadrata, not chosen, in the same grey", Pictures.argb(fills[0]), Pictures.argb(fills[1]));
        assertNotEquals("the shapes not chosen are not in the accent", Pictures.argb(accent), Pictures.argb(fills[0]));
    }

    /**
     * Mock 05: "Modifica fascia" opens on a header (badge_band_header): "Fascia 4–8" (its TalkBack description starts with
     * it) and a sample badge (entry_badge) counting a number of that band, in its colour. No line under the title (user, 6/12).
     */
    @Test
    public void bandHeaderNamesTheBandAndShowsASample() throws Exception {
        open(byCount());
        edit(1);
        onView(withId(R.id.badge_band_header)).check((header, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the header names the band: " + header.getContentDescription(),
                    String.valueOf(header.getContentDescription()).startsWith("Fascia 4–8"));
            TextView sample = header.findViewById(R.id.entry_badge);
            assertTrue("the header has a sample badge", sample != null);
            int n = Integer.parseInt(sample.getText().toString());
            assertTrue("the sample counts a number of 4–8: " + n, n >= 4 && n <= 8);
            assertEquals("the sample in the band's yellow", YELLOW, Pictures.argb(fill(sample)));
        });
    }

    /** Mock 05: the "A" row's line (settings_summary in badge_band_to) says where the next band starts, and follows a +. */
    @Test
    public void toSaysWhereTheNextBandStarts() throws Exception {
        open(byCount());
        edit(1);
        Matcher<View> line = SettingsPress.control(R.id.badge_band_to, R.id.settings_summary);
        onView(line).check(text("under “A” 8", "La fascia dopo parte da 9"));
        ganimede.changes("badge_bands", "3:ff8ad5a3;9:fff3d779;12:fff5ad70;+:fff28f98",
                () -> onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_more)).perform(SettingsPress.tap()));
        View summary = WidgetPanelKit.capture(line);
        ViewConditionIdlingResource.await("the line follows the +", summary,
                v -> !v.isAttachedToWindow() || "La fascia dopo parte da 10".contentEquals(((TextView) v).getText()));
        onView(line).check(text("under “A” 9", "La fascia dopo parte da 10"));
    }

    /**
     * Mock 05: "Tutte le fasce", a strip (badge_band_strip) of every band's range (badge_band_chip, in order),
     * only the one being edited selected.
     */
    @Test
    public void stripShowsEveryBandWithTheEditedOneMarked() throws Exception {
        open(byCount());
        edit(1);
        onView(withId(R.id.badge_band_strip)).check((strip, missing) -> {
            if (missing != null) throw missing;
            List<String> ranges = new ArrayList<>(), selected = new ArrayList<>();
            for (View chip : WidgetPanelKit.descendantsWithId(strip, R.id.badge_band_chip)) {
                String r = chip instanceof TextView t ? t.getText().toString() : String.valueOf(chip.getContentDescription());
                ranges.add(r);
                if (chip.isSelected()) selected.add(r);
            }
            assertEquals("every band, in order", "1–3 4–8 9–12 13+", String.join(" ", ranges));
            assertEquals("only the band being edited is marked", "4–8", String.join(" ", selected));
        });
    }

    /** Mock 05: "Elimina fascia" says how far the band before grows (its settings_summary). */
    @Test
    public void deleteSaysHowFarTheBandBeforeGrows() throws Exception {
        open(byCount());
        edit(1);
        onView(SettingsPress.control(R.id.badge_band_remove, R.id.settings_summary)).check(text("Elimina fascia's line", "La fascia prima si allunga fino a 8"));
    }

    /** Platform review, P1: "Elimina fascia" is drawn in the app's warning red (SettingsKit.BAD), as in mock 05. */
    @Test
    public void deleteIsInTheWarningRed() throws Exception {
        open(byCount());
        edit(1);
        onView(withId(R.id.badge_band_remove)).check((row, missing) -> {
            if (missing != null) throw missing;
            TextView title = null;
            for (TextView t : WidgetPanelKit.descendants(row, TextView.class))
                if (title == null && t.getId() != R.id.settings_summary && t.length() > 0) title = t;
            assertTrue("the row has a title", title != null);
            assertEquals("“Elimina fascia” in the warning red", Pictures.argb(SettingsKit.BAD), Pictures.argb(title.getCurrentTextColor()));
        });
    }

    /** Platform review, P2: TalkBack says what − and + of "A" change: "Fine della fascia: Diminuisci / Aumenta". */
    @Test
    public void toSteppersAreDescribedAsTheBandsEnd() throws Exception {
        open(byCount());
        edit(1);
        onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_less)).check(described("Fine della fascia: Diminuisci"));
        onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_more)).check(described("Fine della fascia: Aumenta"));
    }

    /**
     * Platform review, P1, the user's decision (6/12): the bands' red is "Rosso chiaro", apart from the accents' "Rosso":
     * on the 13+ row of the list (settings_summary) and on its swatch in "Modifica fascia"; no two swatches share a name.
     */
    @Test
    public void theBandsRedIsRossoChiaroApartFromTheAccentsRed() throws Exception {
        open(byCount());
        onView(inBand(3, R.id.settings_summary)).check(text("the 13+ row's colour", "Rosso chiaro"));
        edit(1);
        onView(allOf(withId(R.id.badge_band_color), withTagValue(is((Object) 0xFFF28F98)))).check(described("Rosso chiaro"));
        onView(withId(R.id.badge_band_from)).check((from, missing) -> {
            if (missing != null) throw missing;
            List<String> names = new ArrayList<>();
            for (View swatch : WidgetPanelKit.descendantsWithId(from.getRootView(), R.id.badge_band_color))
                names.add(String.valueOf(swatch.getContentDescription()));
            assertEquals("every band colour has a name of its own: " + names, names.size(), new java.util.HashSet<>(names).size());
        });
    }

    /** Review: "Modifica fascia" is built again by Android (a font size change, as a rotation) on the same band. */
    @Test
    public void bandPageOutlivesARebuild() throws Exception {
        open(byCount());
        edit(1);
        ganimede.awaitResumed(ganimede.settingsClass(), () -> ganimede.fontScale(1.15f)); // the rule puts the font size back
        SettingsPress.awaitReady(withId(R.id.badge_band_from));
        onView(withId(R.id.badge_band_from)).check(text("the same band's “Da” after the rebuild", "4"));
        onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_value)).check(text("its “A”", "8"));
    }

    private static androidx.test.espresso.ViewAssertion described(String want) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TalkBack's description", want, String.valueOf(view.getContentDescription()));
        };
    }

    /** The clean seed with "Colore secondo il numero" turned on (off by default since issue 230): the bands' tests. */
    private SharedPreferences.Editor byCount() {
        return ganimede.seed().putBoolean("badge_by_count", true);
    }

    /** Settings > Notifiche > Aspetto del badge, once these prefs are written; the page's window kept to wait on. */
    private void open(SharedPreferences.Editor prefs) throws InterruptedException {
        assertTrue(prefs.commit());
        Activity settings = ganimede.openSettings();
        page = settings.getWindow().getDecorView();
        tap(withId(R.id.settings_notifications));
        tap(withId(R.id.settings_badge_look));
        SettingsPress.awaitReady(withId(R.id.badge_preview));
    }

    /** The pencil of band i: "Modifica fascia". */
    private void edit(int i) {
        tap(inBand(i, R.id.badge_band_edit));
        SettingsPress.awaitReady(withId(R.id.badge_band_from));
    }

    private static Matcher<View> inBand(int i, int id) {
        return allOf(withId(id), isDescendantOfA(allOf(withId(R.id.badge_band), withTagValue(is((Object) i)))));
    }

    /** The first swatch of that row that is a colour, not Automatico. */
    private static int firstChosenColour(int id) {
        int[] found = new int[1];
        onView(withId(R.id.badge_preview)).check((preview, missing) -> {
            if (missing != null) throw missing;
            for (View swatch : WidgetPanelKit.descendantsWithId(preview.getRootView(), id))
                if (swatch.getTag() instanceof Integer c && c != 0 && found[0] == 0) found[0] = c;
            assertNotEquals("the row offers a colour besides Automatico", 0, found[0]);
        });
        return found[0];
    }

    /** Waits until the page shows {@code want} as {@code read} sees it (main thread), then checks it, so a miss names both. */
    private void expect(String what, String want, Function<View, String> read) {
        ViewConditionIdlingResource.await(what + ": " + want, page, d -> want.equals(read.apply(d)));
        String[] got = new String[1];
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> got[0] = read.apply(page));
        assertEquals(what, want, got[0]);
    }

    /** Main thread: what each preview badge shows, in order, by {@code read}. */
    private static String shown(View page, Function<TextView, String> read) {
        View preview = page.findViewById(R.id.badge_preview);
        if (preview == null) return "no preview";
        List<String> out = new ArrayList<>();
        for (TextView badge : WidgetPanelKit.<TextView>descendantsWithId(preview, R.id.entry_badge)) out.add(read.apply(badge));
        return String.join(" ", out);
    }

    /** Main thread: the bands' ranges, in the order of their rows. */
    private static String ranges(View page) {
        List<String> out = new ArrayList<>();
        for (View band : WidgetPanelKit.descendantsWithId(page, R.id.badge_band)) {
            TextView range = band.findViewById(R.id.badge_band_range);
            out.add(range == null ? "?" : range.getText().toString());
        }
        return String.join(" ", out);
    }

    private static int fill(TextView badge) {
        return badge.getBackground() instanceof GradientDrawable g && g.getColor() != null ? g.getColor().getDefaultColor() : 0;
    }

    /** The badge's shape from its corners (left to right): round, square, teardrop, or the corners themselves. */
    private static String shape(TextView badge) {
        if (!(badge.getBackground() instanceof GradientDrawable g)) return "no GradientDrawable";
        float[] r = g.getCornerRadii();
        if (r == null) { // setCornerRadius: one radius for all
            r = new float[8];
            java.util.Arrays.fill(r, g.getCornerRadius());
        }
        float h = badge.getHeight(), half = h / 2;
        if (same(r, new float[]{half, half, half, half, half, half, half, half})) return "round";
        if (same(r, new float[]{h / 6, h / 6, h / 6, h / 6, h / 6, h / 6, h / 6, h / 6})) return "square";
        if (same(r, new float[]{half, half, 0, 0, half, half, half, half})) return "teardrop";
        return java.util.Arrays.toString(r);
    }

    private static boolean same(float[] a, float[] b) {
        for (int i = 0; i < b.length; i++) if (Math.abs(a[i] - b[i]) > 0.01f) return false;
        return true;
    }

    private static androidx.test.espresso.ViewAssertion text(String what, String want) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals(what, want, ((TextView) view).getText().toString());
        };
    }

    private static void tap(Matcher<View> view) {
        IconsCardFlow.tap(view);
    }
}
