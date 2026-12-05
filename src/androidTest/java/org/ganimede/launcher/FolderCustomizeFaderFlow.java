package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Issue 201, Specifica approvata 1-12: "Personalizza cartella" as the Fader bottom sheet (variant C). Orchestrator with
 * clearPackageData gives each test a clean app; GanimedeRule seeds the prefs whole. Views by id, gestures by Espresso, waits by
 * ViewConditionIdlingResource; values read from the views and from the saved prefs (folder JSON "folder:sette": bg, alpha,
 * cols, icon, label, rows; global: folder_bg, folder_alpha, folder_cols, folder_icon, folder_label, folder_rows).
 * Rule 25's configuration, no personal data: one folder "Sette" with 7 apps of the emulator, 3 columns, background
 * Automatico, opacity 79, its own icons of 44 dp.
 * Ids the dev adds (res/values/ids.xml, setId on the real views): folder_look_preview (the live preview of the folder's
 * pop-up), folder_rail (the 96 dp column; inside it the 194 column's own ids magnet_title, magnet_size_value,
 * magnet_size_plus, magnet_size_minus and settings_position_reset for ↻), folder_fader_opacity, folder_fader_columns,
 * folder_fader_rows, folder_fader_label, folder_fader_icon (the five tiles, each: value text first, short name last),
 * folder_look_defaults and folder_look_close (the two pills). Kept: menu_sheet, menu_sheet_title, menu_sheet_scrim
 * (Sheets.box), folder_look_content (the sheet's content), folder_background_* (colour tiles); inside the preview the real
 * pop-up's folder_card, folder_entry and entry_label.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public final class FolderCustomizeFaderFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private static final String KEY = "folder:sette";
    private static final int SKY = 0xFF8AB4F8;
    private static final int[] TILES = {R.id.folder_fader_opacity, R.id.folder_fader_columns, R.id.folder_fader_rows,
            R.id.folder_fader_label, R.id.folder_fader_icon};
    private static final String[] NAMES = {"Opacità", "Colonne", "Righe", "Etichette", "Icone"};
    private ActivityScenario<Activity> home, settings;
    private String fontScale;

    @Before public void saveFontScale() {
        fontScale = Shell.run("settings get system font_scale").trim();
    }

    @After public void close() {
        try {
            if (settings != null) settings.close();
            if (home != null) home.close();
        } finally {
            Shell.run(fontScale == null || fontScale.equals("null") ? "settings delete system font_scale" : "settings put system font_scale " + fontScale);
        }
    }

    /** Rule 25: the folder "Sette", its own values put before "apps" ({@code own} as JSON members, e.g. "\"cols\":3,"). */
    private static String sette(String own) {
        return FolderLookFlow.folder("Sette", FolderPopupSizeFlow.list(FolderPopupSizeFlow.others(0, 7))).replace("\"apps\"", own + "\"apps\"");
    }

    private static final String USER = "\"cols\":3,\"alpha\":79,\"icon\":44,";

    private void openSheet(String folder, SharedPreferences.Editor extra) {
        assertTrue((extra != null ? extra : ganimede.seed()).putString("fav", "f:sette").putString(KEY, folder).commit());
        home = WidgetPanelKit.launchHome();
        FolderLookFlow.awaitCatalogue();
        FolderLookFlow.customize(0);
        ready();
    }

    private void openSheet(String folder) { openSheet(folder, null); }

    /** The sheet open, at rest and laid out: its column has the focus of its window and nothing moves. */
    private static void ready() { SettingsPress.awaitReady(withId(R.id.folder_rail)); }

    /** The sheet's window: views are looked up by id from it, so a rebuilt sheet content is read afresh. */
    private static View root() { return WidgetPanelKit.capture(R.id.folder_look_content).getRootView(); }

    private static void awaitSheet(String what, Predicate<View> onRoot) { ViewConditionIdlingResource.await(what, root(), onRoot); }

    private static View in(View root, int scope, int id) {
        View s = root.findViewById(scope);
        return s == null ? null : s.findViewById(id);
    }

    private static String text(View v) { return v instanceof TextView t ? t.getText().toString() : null; }

    private static String figure(View root) { return text(in(root, R.id.folder_rail, R.id.magnet_size_value)); }

    private static String railTitle(View root) { return text(in(root, R.id.folder_rail, R.id.magnet_title)); }

    /** A tile's value (first text) or short name (last text, "✓ " in front when picked). */
    private static String tile(View root, int id, boolean value) {
        View t = root.findViewById(id);
        if (t == null) return null;
        List<TextView> texts = WidgetPanelKit.descendants(t, TextView.class);
        return texts.isEmpty() ? null : texts.get(value ? 0 : texts.size() - 1).getText().toString();
    }

    /** The column's ↻ key is there and on. */
    private static boolean resetOn(View root) {
        View reset = in(root, R.id.folder_rail, R.id.settings_position_reset);
        return reset != null && reset.isEnabled();
    }

    private static boolean checked(View v) { return v != null && v.createAccessibilityNodeInfo().isChecked(); }

    private static void pick(int tile, String name) {
        onView(withId(tile)).perform(click());
        awaitSheet("the column edits " + name, r -> name.equals(railTitle(r)) && checked(r.findViewById(tile)));
    }

    private static void plus() { onView(FolderLookFlow.control(R.id.folder_rail, R.id.magnet_size_plus)).perform(SettingsPress.tap()); }

    private static void minus() { onView(FolderLookFlow.control(R.id.folder_rail, R.id.magnet_size_minus)).perform(SettingsPress.tap()); }

    /** After a step: the column's figure and the picked tile's value both show {@code shown}. */
    private static void awaitShown(int tile, String shown) {
        awaitSheet("column and tile show " + shown, r -> shown.equals(figure(r)) && shown.equals(tile(r, tile, true)));
    }

    private JSONObject folder() throws Exception { return new JSONObject(ganimede.prefs().getString(KEY, "{}")); }

    private static View preview(View root) { return root.findViewById(R.id.folder_look_preview); }

    private static List<View> previewEntries(View root) {
        View p = preview(root);
        return p == null ? new ArrayList<>() : WidgetPanelKit.descendantsWithId(p, R.id.folder_entry);
    }

    /** Apps in the preview's first row of the grid: the entries sharing the first entry's row. */
    private static int previewFirstRow(View root) {
        List<View> entries = previewEntries(root);
        if (entries.isEmpty()) return 0;
        int n = 0;
        for (View e : entries) if (e.getParent() == entries.get(0).getParent()) n++;
        return n;
    }

    private static int previewCardColour(View root) {
        View p = preview(root), card = p == null ? null : p.findViewById(R.id.folder_card);
        return card != null && card.getBackground() instanceof GradientDrawable g && g.getColor() != null ? g.getColor().getDefaultColor() : 0;
    }

    private static float density(View v) { return v.getResources().getDisplayMetrics().density; }

    private static float sp(TextView t) { return t.getTextSize() / t.getResources().getDisplayMetrics().scaledDensity; }

    /**
     * Rule 25's first check: the user's folder opens a bottom sheet titled "Personalizza cartella": the live preview on the
     * left (268 x 248 dp, as much as the window leaves), the 96 dp column on the right (Colonne, 3, a 96 x 128 dp capsule of
     * two 64 dp keys, ↻ off), the five tiles under them with their values, Colonne picked; the colour tiles with Automatico
     * picked; the two pills. Opening it changes nothing.
     */
    @Test public void a00_theUsersFolderOpensAsTheFaderSheet() throws Exception {
        String seeded = sette(USER);
        openSheet(seeded);
        View root = root(), content = root.findViewById(R.id.folder_look_content), sheet = root.findViewById(R.id.menu_sheet);
        assertNotNull("the customize content sits in a bottom sheet (Sheets.box), not an AlertDialog", sheet);
        assertTrue("the content is inside the sheet", isInside(content, sheet));
        assertEquals("the sheet's title", "Personalizza cartella", text(root.findViewById(R.id.menu_sheet_title)));

        View preview = preview(root), rail = root.findViewById(R.id.folder_rail);
        assertNotNull("a live preview of the folder", preview);
        float dp = density(preview);
        Rect p = WidgetPanelKit.bounds(preview), r = WidgetPanelKit.bounds(rail), window = WidgetPanelKit.bounds(root);
        assertEquals("preview width = min(268, window - 144) dp", Math.min(268 * dp, window.width() - 144 * dp), p.width(), dp);
        assertEquals("preview height 248 dp", 248 * dp, p.height(), dp);
        assertEquals("the column is 96 dp wide", 96 * dp, r.width(), dp);
        assertTrue("the column is right of the preview", r.left >= p.right);
        assertEquals("preview and column share their top", p.top, r.top, dp);
        assertEquals("the column names what it edits", "Colonne", railTitle(root));
        assertEquals("and shows its value", "3", figure(root));
        View plus = in(root, R.id.folder_rail, R.id.magnet_size_plus), minus = in(root, R.id.folder_rail, R.id.magnet_size_minus);
        assertEquals("+ is a 64 dp key", 64 * dp, plus.getHeight(), dp);
        assertEquals("− is a 64 dp key", 64 * dp, minus.getHeight(), dp);
        assertEquals("the capsule is 96 dp wide", 96 * dp, plus.getWidth(), dp);
        assertTrue("+ above −", WidgetPanelKit.bounds(plus).bottom <= WidgetPanelKit.bounds(minus).top);
        assertFalse("↻ is off while Colonne is edited", resetOn(root));
        assertEquals("the column's name is 13 sp", 13, sp((TextView) in(root, R.id.folder_rail, R.id.magnet_title)), .1f);

        String[] values = {"79", "3", "Auto", "100", "44"};
        Rect first = WidgetPanelKit.bounds(root.findViewById(TILES[0]));
        assertTrue("the tiles are under the preview", first.top >= p.bottom);
        for (int i = 0; i < TILES.length; i++) {
            View t = root.findViewById(TILES[i]);
            Rect b = WidgetPanelKit.bounds(t);
            boolean on = i == 1;
            assertEquals(NAMES[i] + ": its value", values[i], tile(root, TILES[i], true));
            assertEquals(NAMES[i] + ": its short name, ✓ only on the picked one", (on ? "✓ " : "") + NAMES[i], tile(root, TILES[i], false));
            assertEquals(NAMES[i] + (on ? " is picked at the start" : " is not picked"), on, checked(t));
            assertEquals(NAMES[i] + ": all five tiles in one row", first.top, b.top);
            assertEquals(NAMES[i] + ": tiles of equal width", first.width(), b.width(), 1);
            assertEquals(NAMES[i] + ": 64 dp tall", 64 * dp, b.height(), dp);
            if (i > 0) assertEquals(NAMES[i] + ": 6 dp after the tile before", 6 * dp,
                    b.left - WidgetPanelKit.bounds(root.findViewById(TILES[i - 1])).right, dp);
            List<TextView> texts = WidgetPanelKit.descendants(t, TextView.class);
            assertEquals(NAMES[i] + ": value at 17 sp", 17, sp(texts.get(0)), .1f);
            assertEquals(NAMES[i] + ": name at 12 sp", 12, sp(texts.get(texts.size() - 1)), .1f);
        }
        assertTrue("the colour tiles follow, Automatico picked", checked(root.findViewById(R.id.folder_background_automatic)));
        assertTrue("Automatico comes after the five tiles", WidgetPanelKit.bounds(root.findViewById(R.id.folder_background_automatic)).top
                >= WidgetPanelKit.bounds(root.findViewById(TILES[0])).bottom);
        for (int id : new int[]{R.id.folder_look_defaults, R.id.folder_look_close})
            assertTrue("a pill is a 48 dp touch target", root.findViewById(id).getHeight() >= 48 * dp - 1);
        assertTrue("the first pill says Usa i valori predefiniti", WidgetPanelKit.descendants(root.findViewById(R.id.folder_look_defaults), TextView.class)
                .stream().anyMatch(t -> t.getText().toString().equals("Usa i valori predefiniti")));
        assertTrue("the second pill says Chiudi", WidgetPanelKit.descendants(root.findViewById(R.id.folder_look_close), TextView.class)
                .stream().anyMatch(t -> t.getText().toString().equals("Chiudi")));
        assertEquals("the preview shows the folder's 7 apps", 7, previewEntries(root).size());
        assertEquals("the preview's grid has the folder's 3 columns", 3, previewFirstRow(root));
        assertEquals("opening the sheet saves nothing", seeded, ganimede.prefs().getString(KEY, null));
    }

    private static boolean isInside(View v, View ancestor) {
        for (View at = v; at != null; at = at.getParent() instanceof View parent ? parent : null) if (at == ancestor) return true;
        return false;
    }

    /** Specifica 3 and 4: a tap on a tile makes it the picked one and gives the column its name and value; ↻ only on Icone. */
    @Test public void everyTileChoosesWhatTheColumnEdits() {
        openSheet(sette(USER));
        String[] values = {"79", "3", "Auto", "100", "44"};
        for (int i : new int[]{0, 2, 3, 4, 1}) {
            pick(TILES[i], NAMES[i]);
            View root = root();
            assertEquals(NAMES[i] + ": the column shows its value", values[i], figure(root));
            for (int j = 0; j < TILES.length; j++)
                assertEquals(NAMES[j] + (i == j ? " is the picked tile" : " is not picked"), i == j, checked(root.findViewById(TILES[j])));
            assertEquals("↻ is on only for Icone, the folder having its own 44 dp", i == 4,
                    resetOn(root));
        }
    }

    /** Specifica 3: with no size of its own the folder's Icone has nothing to reset: ↻ stays off. */
    @Test public void resetIsOffWhileIconsAreInherited() {
        openSheet(sette("\"cols\":3,"), ganimede.seed().putInt("folder_icon", 40));
        pick(R.id.folder_fader_icon, "Icone");
        assertEquals("the inherited folders' size", "40", figure(root()));
        assertFalse("↻ off: Icone is inherited", resetOn(root()));
    }

    /** Specifica 3 and 7: ↻ on Icone takes the folder's own size away (today's question first), back to the folders' 40. */
    @Test public void resetGivesTheFolderTheFoldersIconSize() throws Exception {
        openSheet(sette(USER), ganimede.seed().putInt("folder_icon", 40));
        pick(R.id.folder_fader_icon, "Icone");
        View content = WidgetPanelKit.capture(R.id.folder_look_content);
        onView(FolderLookFlow.control(R.id.folder_rail, R.id.settings_position_reset)).perform(click());
        WidgetPanelKit.answerConfirmation(R.id.ask_positive, android.R.id.message, content);
        awaitShown(R.id.folder_fader_icon, "40");
        assertFalse("the folder's own icon size is gone", folder().has("icon"));
        assertFalse("↻ off again", resetOn(root()));
    }

    /** Specifica 8: a tap is exactly one step: Colonne 3 to 4, saved as "cols", and the preview's grid follows. */
    @Test public void aTapStepsColumnsByExactlyOne() throws Exception {
        openSheet(sette(USER));
        plus();
        awaitShown(R.id.folder_fader_columns, "4");
        assertEquals("one tap, one step", 4, folder().getInt("cols"));
        awaitSheet("the preview's grid has 4 columns", r -> previewFirstRow(r) == 4);
    }

    /** Specifica 8 and the issue's criterion: holding + on Colonne rises by 1 each step up to 5 and stops there. */
    @Test public void holdingPlusRaisesColumnsOneByOneToFiveAndStops() throws Exception {
        openSheet(sette(USER));
        List<Integer> saved = new CopyOnWriteArrayList<>();
        SharedPreferences.OnSharedPreferenceChangeListener seen = (prefs, key) -> {
            if (!KEY.equals(key)) return;
            try {
                saved.add(new JSONObject(prefs.getString(key, "{}")).optInt("cols"));
            } catch (org.json.JSONException broken) {
                saved.add(-1); // a folder that no longer parses fails the comparison below
            }
        };
        ganimede.prefs().registerOnSharedPreferenceChangeListener(seen);
        try {
            onView(FolderLookFlow.control(R.id.folder_rail, R.id.magnet_size_plus)).perform(SettingsPress.repeat());
            awaitShown(R.id.folder_fader_columns, "5");
        } finally {
            ganimede.prefs().unregisterOnSharedPreferenceChangeListener(seen);
        }
        assertEquals("every saved value, in order: one column at a time, then it stops at 5", List.of(4, 5), saved);
        assertEquals(5, folder().getInt("cols"));
        awaitSheet("the preview's grid has 5 columns", r -> previewFirstRow(r) == 5);
    }

    /** Specifica 2 and 7: Opacità steps by 1 (79 to 80, "alpha"); the preview's card is sky at 80 % (0xCC = 204 = 80 x 2.55). */
    @Test public void opacityStepsByOneAndRepaintsThePreview() throws Exception {
        openSheet(sette("\"bg\":" + SKY + "," + USER));
        assertEquals("the preview's card: sky at 79 % (round(79 x 2.55) = 201 = 0xC9)", 0xC98AB4F8, previewCardColour(root()));
        pick(R.id.folder_fader_opacity, "Opacità");
        plus();
        awaitShown(R.id.folder_fader_opacity, "80");
        assertEquals(80, folder().getInt("alpha"));
        awaitSheet("the preview's card at 80 %", r -> previewCardColour(r) == 0xCC8AB4F8);
    }

    /** Specifica 4 and 7: Righe goes from Auto to 1 row ("rows" 1) and back to Auto, saved as 0. */
    @Test public void rowsGoFromAutoToOneAndBack() throws Exception {
        openSheet(sette(USER));
        pick(R.id.folder_fader_rows, "Righe");
        plus();
        awaitShown(R.id.folder_fader_rows, "1");
        assertEquals("1 row", 1, folder().getInt("rows"));
        minus();
        awaitShown(R.id.folder_fader_rows, "Auto");
        assertEquals("Automatico is saved as 0, as today", 0, folder().getInt("rows"));
    }

    /** Specifica 4 and 7: Etichette below 60 is the step Nessuno ("label" 0): the preview's apps lose their names. */
    @Test public void labelsStepDownToNessunoAndThePreviewHidesTheNames() throws Exception {
        openSheet(sette("\"label\":60," + USER));
        pick(R.id.folder_fader_label, "Etichette");
        assertEquals("60 %", "60", figure(root()));
        minus();
        awaitShown(R.id.folder_fader_label, "Nessuno");
        assertEquals("Nessuno is saved as 0, as today", 0, folder().getInt("label"));
        awaitSheet("no app of the preview shows its name", r -> {
            List<View> entries = previewEntries(r);
            if (entries.isEmpty()) return false;
            for (View e : entries) {
                View label = e.findViewById(R.id.entry_label);
                if (label != null && label.isShown()) return false;
            }
            return true;
        });
    }

    /** Specifica 2 and 7: Icone steps by 4 dp (44 to 48, "icon"); the preview's icons grow. */
    @Test public void iconsStepByFourAndThePreviewIconsGrow() throws Exception {
        openSheet(sette(USER));
        pick(R.id.folder_fader_icon, "Icone");
        int before = ((ViewGroup) previewEntries(root()).get(0)).getChildAt(0).getWidth();
        plus();
        awaitShown(R.id.folder_fader_icon, "48");
        assertEquals("44 + 4 dp", 48, folder().getInt("icon"));
        awaitSheet("the preview's icons are bigger than at 44 dp", r -> {
            List<View> entries = previewEntries(r);
            return !entries.isEmpty() && ((ViewGroup) entries.get(0)).getChildAt(0).getWidth() > before;
        });
    }

    /** Specifica 5: the colour tiles of today: sky is saved as "bg", picked, and the preview's card turns sky at 79 %. */
    @Test public void colourTilesPickTheFolderBackground() throws Exception {
        openSheet(sette(USER));
        onView(withId(R.id.folder_background_sky)).perform(click());
        awaitSheet("sky picked and drawn in the preview", r -> checked(r.findViewById(R.id.folder_background_sky))
                && !checked(r.findViewById(R.id.folder_background_automatic)) && previewCardColour(r) == 0xC98AB4F8);
        assertEquals(SKY, folder().getInt("bg"));
    }

    /** Specifica 6: "Usa i valori predefiniti" takes bg, alpha, cols, icon, label and rows away from the folder, as today. */
    @Test public void useTheDefaultsTakesTheSixFolderKeysAway() throws Exception {
        openSheet(sette("\"bg\":" + SKY + ",\"label\":80,\"rows\":2," + USER));
        onView(withId(R.id.folder_look_defaults)).perform(click());
        JSONObject f = folder();
        for (String key : new String[]{"bg", "alpha", "cols", "icon", "label", "rows"}) assertFalse(key + " is taken away", f.has(key));
        assertEquals("the folder keeps its name", "Sette", f.getString("name"));
        assertEquals("and its 7 apps", 7, f.getJSONArray("apps").length());
    }

    /** Specifica 6: "Chiudi" closes the sheet and leaves the folder as it was. */
    @Test public void closeLeavesTheFolderAsItWas() {
        String seeded = sette(USER);
        openSheet(seeded);
        View content = WidgetPanelKit.capture(R.id.folder_look_content);
        onView(withId(R.id.folder_look_close)).perform(click());
        ViewConditionIdlingResource.await("Chiudi closed the sheet", content, v -> !v.isAttachedToWindow());
        assertEquals("nothing saved", seeded, ganimede.prefs().getString(KEY, null));
    }

    /** Specifica 1: like every sheet it closes with Back, a drag down and a tap outside. */
    @Test public void sheetClosesWithBackDragAndOutsideTap() {
        openSheet(sette(USER));
        View content = WidgetPanelKit.capture(R.id.folder_look_content);
        pressBack();
        ViewConditionIdlingResource.await("Back closed the sheet", content, v -> !v.isAttachedToWindow());
        FolderLookFlow.customize(0);
        ready();
        content = WidgetPanelKit.capture(R.id.folder_look_content);
        onView(withId(R.id.menu_sheet)).perform(swipeDown());
        ViewConditionIdlingResource.await("a drag down closed the sheet", content, v -> !v.isAttachedToWindow());
        FolderLookFlow.customize(0);
        ready();
        content = WidgetPanelKit.capture(R.id.folder_look_content);
        onView(withId(R.id.menu_sheet_scrim)).perform(WidgetPanelKit.tapAboveSheet(WidgetPanelKit.capture(R.id.menu_sheet)));
        ViewConditionIdlingResource.await("a tap outside closed the sheet", content, v -> !v.isAttachedToWindow());
    }

    /**
     * Specifica 12: at Android's 200 % font the five tiles wrap 3 + 2, whole and apart; the preview is as tall as the column;
     * the two pills, one above the other, are reached by scrolling the sheet.
     */
    @Test public void atTheLargestFontTheTilesWrapThreeAndTwo() {
        Shell.run("settings put system font_scale 2.0");
        openSheet(sette(USER));
        View root = root();
        Rect p = WidgetPanelKit.bounds(preview(root)), r = WidgetPanelKit.bounds(root.findViewById(R.id.folder_rail));
        assertEquals("preview and column share their top", p.top, r.top, 1);
        assertEquals("the preview is as tall as the column", r.height(), p.height(), 1);
        Rect sheet = WidgetPanelKit.bounds(root.findViewById(R.id.menu_sheet));
        Rect[] b = new Rect[TILES.length];
        for (int i = 0; i < TILES.length; i++) {
            onView(withId(TILES[i])).perform(scrollTo()).check(matches(isDisplayed()));
            b[i] = WidgetPanelKit.bounds(root().findViewById(TILES[i]));
            assertTrue(NAMES[i] + " is inside the sheet's width", b[i].left >= sheet.left && b[i].right <= sheet.right);
            TextView name = WidgetPanelKit.descendants(root().findViewById(TILES[i]), TextView.class).stream().reduce((a, c) -> c).orElseThrow();
            for (int line = 0; line < name.getLineCount(); line++) assertEquals(NAMES[i] + "'s name is whole", 0, name.getLayout().getEllipsisCount(line));
        }
        assertEquals("Opacità and Colonne on the first row", b[0].top, b[1].top);
        assertEquals("Righe on the first row", b[0].top, b[2].top);
        assertEquals("Etichette and Icone on the second row", b[3].top, b[4].top);
        assertTrue("the second row is under the first", b[3].top >= b[0].bottom);
        assertTrue("no overlap on the first row", b[0].right <= b[1].left && b[1].right <= b[2].left);
        assertTrue("no overlap on the second row", b[3].right <= b[4].left);
        onView(withId(R.id.folder_look_defaults)).perform(scrollTo()).check(matches(isDisplayed()));
        Rect defaults = WidgetPanelKit.bounds(root().findViewById(R.id.folder_look_defaults));
        onView(withId(R.id.folder_look_close)).perform(scrollTo()).check(matches(isDisplayed()));
        Rect close = WidgetPanelKit.bounds(root().findViewById(R.id.folder_look_close));
        assertTrue("the pills are one above the other", close.top - defaults.top >= defaults.height());
    }

    /** Specifica 10: Settings › Personalizza › Cartelle opens the same sheet, which edits the folders' global keys. */
    @Test public void foldersRowOpensTheSameSheetOnTheGlobalKeys() {
        assertTrue(ganimede.seed().putInt("folder_cols", 2).putInt("folder_alpha", 90).putInt("folder_icon", 40).commit());
        openGlobalSheet();
        View root = root();
        assertNotNull("the same live preview, of a sample folder", preview(root));
        assertFalse("the sample folder shows apps", previewEntries(root).isEmpty());
        String[] values = {"90", "2", "Auto", "100", "40"};
        for (int i = 0; i < TILES.length; i++) assertEquals(NAMES[i] + ": the folders' value", values[i], tile(root, TILES[i], true));
        assertEquals("the column starts on Colonne", "Colonne", railTitle(root));
        plus();
        awaitShown(R.id.folder_fader_columns, "3");
        assertEquals("Colonne for every folder", 3, ganimede.prefs().getInt("folder_cols", -1));
        awaitSheet("the sample's grid has 3 columns", r -> previewFirstRow(r) == 3);
        pick(R.id.folder_fader_opacity, "Opacità");
        plus();
        awaitShown(R.id.folder_fader_opacity, "91");
        assertEquals(91, ganimede.prefs().getInt("folder_alpha", -1));
        pick(R.id.folder_fader_rows, "Righe");
        plus();
        awaitShown(R.id.folder_fader_rows, "1");
        assertEquals(1, ganimede.prefs().getInt("folder_rows", -1));
        pick(R.id.folder_fader_label, "Etichette");
        minus();
        awaitShown(R.id.folder_fader_label, "95");
        assertEquals(95, ganimede.prefs().getInt("folder_label", -1));
        pick(R.id.folder_fader_icon, "Icone");
        plus();
        awaitShown(R.id.folder_fader_icon, "44");
        assertEquals(44, ganimede.prefs().getInt("folder_icon", -1));
        onView(withId(R.id.folder_background_sky)).perform(click());
        awaitSheet("sky picked", r -> checked(r.findViewById(R.id.folder_background_sky)));
        assertEquals(SKY, ganimede.prefs().getInt("folder_bg", 0));
    }

    /** Specifica 10: ↻ on the global sheet's Icone is for the folders' own size: off while folders follow the general size. */
    @Test public void globalResetIsOnOnlyWhileFoldersHaveTheirOwnIconSize() {
        assertTrue(ganimede.seed().commit());
        openGlobalSheet();
        pick(R.id.folder_fader_icon, "Icone");
        assertFalse("folders follow the general icon size: ↻ off", resetOn(root()));
        plus();
        awaitSheet("a size of the folders' own turns ↻ on", r -> resetOn(r));
        assertTrue("the folders' own size is saved", ganimede.prefs().contains("folder_icon"));
    }

    private void openGlobalSheet() {
        settings = SettingsPress.openCustomize();
        SettingsPress.openMore();
        onView(withId(R.id.settings_folders)).perform(scrollTo(), click());
        ready();
    }
}
