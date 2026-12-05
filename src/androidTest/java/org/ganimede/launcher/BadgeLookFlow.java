package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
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
 * badge_by_count (default on), badge_bands (BadgeBands.encode, default "3:ff8ad5a3;8:fff3d779;12:fff5ad70;+:fff28f98").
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

    @Test
    public void previewOnTheUsersSetupShowsOneBadgePerDefaultBand() throws Exception {
        open(ganimede.seed());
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
        open(ganimede.seed());
        ganimede.changes("badge_by_count", false, () -> tap(SettingsPress.toggle("badge_by_count")));
        expect("the switch off, Automatico: every badge the bands' fixed red", String.join(" ", RED, RED, RED, RED), d -> shown(d, b -> Pictures.argb(fill(b))));
        onView(withId(R.id.badge_band)).check(doesNotExist());
        onView(withId(R.id.badge_band_add)).check(doesNotExist());
    }

    @Test
    public void aBubbleColourSavesAndPaintsEveryBadgeWithTheSwitchOff() throws Exception {
        open(ganimede.seed().putBoolean("badge_by_count", false));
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
        open(ganimede.seed());
        expect("the bands' rows", "1–3 4–8 9–12 13+", BadgeLookFlow::ranges);
    }

    @Test
    public void addBandClosesTheLastAtFourNumbersAndAddsAnOpenOneInItsColour() throws Exception {
        open(ganimede.seed());
        ganimede.changes("badge_bands", "3:ff8ad5a3;8:fff3d779;12:fff5ad70;16:fff28f98;+:fff28f98", () -> tap(withId(R.id.badge_band_add)));
        expect("13+ became 13–16, a red 17+ after it", "1–3 4–8 9–12 13–16 17+", BadgeLookFlow::ranges);
    }

    @Test
    public void theBinRemovesABandAndTheOneBeforeTakesItsNumbers() throws Exception {
        open(ganimede.seed());
        ganimede.changes("badge_bands", "8:ff8ad5a3;12:fff5ad70;+:fff28f98", () -> tap(inBand(1, R.id.badge_band_delete)));
        expect("4–8 gone, the green band runs to 8", "1–8 9–12 13+", BadgeLookFlow::ranges);
    }

    @Test
    public void theOnlyBandsBinIsOff() throws Exception {
        open(ganimede.seed().putString("badge_bands", "+:fff28f98"));
        expect("one band, from 1 on", "1+", BadgeLookFlow::ranges);
        onView(inBand(0, R.id.badge_band_delete)).check((bin, missing) -> {
            if (missing != null) throw missing;
            assertFalse("the bin of the only band is off", bin.isEnabled());
        });
    }

    @Test
    public void editBandShowsItsFromFixedAndItsTo() throws Exception {
        open(ganimede.seed());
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
        open(ganimede.seed());
        edit(1);
        ganimede.changes("badge_bands", "3:ff8ad5a3;9:fff3d779;12:fff5ad70;+:fff28f98",
                () -> onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_more)).perform(SettingsPress.tap()));
        onView(SettingsPress.control(R.id.badge_band_to, R.id.settings_slider_value)).check(text("“A” after one +", "9"));
        pressBack();
        expect("back on the bands: the next one starts after it, no gap", "1–3 4–9 10–12 13+", BadgeLookFlow::ranges);
    }

    @Test
    public void theLastBandHasNoTo() throws Exception {
        open(ganimede.seed());
        edit(3);
        onView(withId(R.id.badge_band_from)).check(text("the 13+ band's “Da”", "13"));
        onView(withId(R.id.badge_band_to)).check(doesNotExist());
    }

    @Test
    public void aBandColourSaves() throws Exception {
        open(ganimede.seed());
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
        open(ganimede.seed());
        edit(1);
        ganimede.changes("badge_bands", "8:ff8ad5a3;12:fff5ad70;+:fff28f98", () -> tap(withId(R.id.badge_band_remove)));
        expect("back on “Aspetto del badge”, the green band runs to 8", "1–8 9–12 13+", BadgeLookFlow::ranges);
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
