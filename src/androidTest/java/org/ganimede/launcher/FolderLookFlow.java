package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ListView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Morph;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** Rule 23 migration of all six folder-look flows: same state, geometry, icon inheritance and reset checks. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderLookFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    static final String APPS = "\"" + CALENDAR + "\","
            + "\"com.google.android.deskclock/com.android.deskclock.DeskClock\","
            + "\"com.google.android.contacts/com.android.contacts.activities.PeopleActivity\"";
    private static final int LAVENDER = 0xFFB9A8F5, SKY = 0xFF8AB4F8;
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final float dp = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;
    private ActivityScenario<Activity> home, settings;

    @After public void closeWindowsAndRestoreTheme() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        Shell.run("cmd uimode night auto");
    }

    @Test public void defaultsThenOneFolderLookThenChangedDefaults() throws Exception {
        Shell.run("cmd uimode night yes");
        ganimede.seed().putString("fav", "f:look\nf:other")
                .putString("folder:look", folder("Tre", APPS)).putString("folder:other", folder("Altra", APPS)).commit();
        launchHome();
        ViewConditionIdlingResource.await("Home received the pinned dark theme", WidgetPanelKit.awaitHomeFocus(),
                v -> (v.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        == android.content.res.Configuration.UI_MODE_NIGHT_YES);
        folderSettings();
        onView(FolderFaderKit.rail(R.id.magnet_size_minus)).check(target48());
        onView(FolderFaderKit.rail(R.id.magnet_size_plus)).check(target48());
        FolderFaderKit.colour(R.id.folder_background_lavender);
        FolderFaderKit.step(R.id.folder_fader_opacity, false, 1);
        FolderFaderKit.step(R.id.folder_fader_columns, true, 2);
        assertEquals(LAVENDER, ganimede.prefs().getInt("folder_bg", 0));
        assertEquals(93, ganimede.prefs().getInt("folder_alpha", -1));
        assertEquals(3, ganimede.prefs().getInt("folder_cols", -1));
        leaveSettings();
        open(0); columns(3); closePopup();

        FolderFaderKit.customize(0);
        checked(R.id.folder_background_lavender);
        FolderFaderKit.colour(R.id.folder_background_sky);
        FolderFaderKit.step(R.id.folder_fader_opacity, false, 1);
        FolderFaderKit.step(R.id.folder_fader_columns, false, 2);
        assertLook("folder:look", "bg", SKY);
        assertLook("folder:look", "alpha", 92);
        assertLook("folder:look", "cols", 1);
        FolderFaderKit.close();
        open(0); columns(1); background(0xEB8AB4F8); closePopup();

        folderSettings();
        FolderFaderKit.colour(R.id.folder_background_automatic);
        FolderFaderKit.step(R.id.folder_fader_opacity, true, 7);
        FolderFaderKit.step(R.id.folder_fader_columns, false, 1);
        assertEquals(0, ganimede.prefs().getInt("folder_bg", -1));
        assertEquals(100, ganimede.prefs().getInt("folder_alpha", -1));
        assertEquals(2, ganimede.prefs().getInt("folder_cols", -1));
        leaveSettings();
        open(1); columns(2); background(0xFF000000); closePopup();
        launchHome();
        open(1); columns(2); background(0xFF000000); closePopup();
    }

    @Test public void blackFolderBackground() {
        ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100)
                .putString("folder:look", folder("Tre", APPS)).commit();
        launchHome(); folderSettings();
        onView(withId(R.id.folder_background_amoled)).check((tile, missing) -> {
            if (missing != null) throw missing;
            assertEquals("one explicit AMOLED choice", 1,
                    WidgetPanelKit.descendantsWithId((View) tile.getParent(), R.id.folder_background_amoled).size());
        });
        FolderFaderKit.colour(R.id.folder_background_amoled);
        assertEquals(0xFF000000, ganimede.prefs().getInt("folder_bg", 0));
        leaveSettings(); open(0); background(0xFF000000); closePopup();
    }

    @Test public void labelSizeSameAtOneAndTwoColumns() {
        String longName = "Un nome di applicazione davvero molto molto lungo";
        ganimede.seed().putString("fav", "f:uno\nf:due")
                .putString("folder:uno", folder("Una", APPS).replace("\"apps\"", "\"cols\":1,\"apps\""))
                .putString("folder:due", folder("Due", APPS).replace("\"apps\"", "\"cols\":2,\"apps\""))
                .putString("rn:com.google.android.contacts/com.android.contacts.activities.PeopleActivity", longName).commit();
        launchHome(); open(0);
        float[] one = new float[1];
        onView(label(0)).check((v, e) -> { if (e != null) throw e; one[0] = ((TextView) v).getTextSize(); });
        closePopup(); open(1);
        onView(label(0)).check((v, e) -> { if (e != null) throw e; assertEquals("label size at two columns", one[0], ((TextView) v).getTextSize(), 0.5f); });
        Rect bounds = card();
        onView(label(2)).check((v, e) -> {
            if (e != null) throw e;
            TextView text = (TextView) v;
            assertEquals("the renamed label is drawn", longName, text.getText().toString());
            assertEquals(TextUtils.TruncateAt.END, text.getEllipsize());
            assertEquals("long labels wrap to at most two lines", 2, text.getMaxLines());
            Rect b = WidgetPanelKit.bounds(text);
            assertTrue("label fits card horizontally", b.left >= bounds.left && b.right <= bounds.right);
        });
        closePopup();
    }

    /** The window: {status bar's bottom, navigation bar's top, width} in px, as the pop-up has to fit them. */
    static int[] bars() {
        int[] bars = new int[3];
        onView(withId(R.id.home_screen)).check((v, e) -> {
            if (e != null) throw e;
            View root = v.getRootView();
            WindowInsets in = root.getRootWindowInsets();
            bars[0] = in.getInsets(WindowInsets.Type.statusBars()).top;
            bars[1] = root.getHeight() - in.getInsets(WindowInsets.Type.navigationBars()).bottom;
            bars[2] = root.getWidth();
        });
        return bars;
    }

    /**
     * Issue 173 (was untouchedFolderKeeps24dpMarginsAndWraps): an untouched folder is 80 % of the screen wide in one column
     * and in two, tall or short, and at most 50 % of the usable height tall; a short one is still as tall as its content;
     * the 24 dp clear of the bars of a tall one still holds.
     */
    @Test public void untouchedFolderIsEightyPercentWideAndAtMostFiftyPercentTall() {
        List<String> apps = launcherApps(40);
        assertTrue("enough installed activities for a tall folder", apps.size() >= 15);
        String many = new org.json.JSONArray(apps).toString();
        many = many.substring(1, many.length() - 1);
        ganimede.seed().putString("fav", "f:big\nf:few\nf:two")
                .putString("folder:big", folder("Grande", many)).putString("folder:few", folder("Pochi", APPS))
                .putString("folder:two", folder("Doppia", many).replace("\"apps\"", "\"cols\":2,\"apps\"")).commit();
        launchHome();
        int[] bars = bars();
        int wide = Math.round(0.8f * bars[2]), cap = Math.round(0.5f * (bars[1] - bars[0])) + 1;
        int gap = Math.round(24 * dp) - 2;
        open(0); Rect tall = card();
        assertEquals("a tall folder is 80 % of the screen wide (px)", wide, tall.width(), 1f);
        assertTrue("a tall folder is at most 50 % of the usable height: " + tall.height() + " > " + cap, tall.height() <= cap);
        assertTrue("top margin of a tall folder", tall.top - bars[0] >= gap);
        assertTrue("bottom margin of a tall folder", bars[1] - tall.bottom >= gap);
        closePopup();
        assertTrue("enough activities for a tall two-column folder", apps.size() >= 20);
        open(2); Rect two = card();
        assertEquals("a two-column folder is as wide (px)", wide, two.width(), 1f);
        assertTrue("a tall two-column folder is at most 50 % of the usable height: " + two.height() + " > " + cap, two.height() <= cap);
        assertTrue("top margin of a tall two-column folder", two.top - bars[0] >= gap);
        assertTrue("bottom margin of a tall two-column folder", bars[1] - two.bottom >= gap);
        closePopup(); open(1);
        Rect few = card();
        assertEquals("a short folder is as wide too (px)", wide, few.width(), 1f);
        assertEquals("and as tall as its content: its card (px)", WidgetPanelKit.bounds(WidgetPanelKit.capture(R.id.folder_card)).height(), few.height(), 1f);
        closePopup();
    }

    /**
     * Issue 199, rule 25: on the user's Home (List mode, names hidden, icons 32) a favourite folder's pop-up grows out of the
     * folder's icon, as the Ganimede button's grows out of the button. With names hidden the row is little more than its icon,
     * so this guards the user's own Home; the wide row of the bug is the next test's.
     */
    @Test public void favouriteFolderPopUpGrowsOutOfItsIcon() {
        EmptySearchFoldersFlow.userHome(ganimede);
        favouriteGrowsOutOfItsIcon();
    }

    /** Issue 199: the user's Home with names shown, the favourite folder's row as wide as the panel: still out of its icon, not the row. */
    @Test public void namedFavouriteFolderPopUpGrowsOutOfItsIcon() {
        EmptySearchFoldersFlow.userHome(ganimede);
        ganimede.prefs().edit().putBoolean("hide_labels", false).commit();
        favouriteGrowsOutOfItsIcon();
    }

    /** The Home's first favourite folder opened grew out of its icon, whose bounds are read before the pop-up takes the focus. */
    private void favouriteGrowsOutOfItsIcon() {
        launchHome();
        Rect icon = WidgetPanelKit.bounds(WidgetPanelKit.capture(iconOf(at(R.id.folder_row, R.id.home_screen, 0))));
        open(0);
        assertGrowsOutOf(icon, "the folder's icon");
        closePopup();
    }

    /** Issue 199 with 191: a folder listed by the empty search, a row as wide as the list, grows out of its icon too. */
    @Test public void emptySearchFolderPopUpGrowsOutOfItsIcon() {
        View search = emptySearch();
        onView(withId(R.id.app_search)).perform(closeSoftKeyboard()); // nothing moves under the pop-up while it measures its origin
        SearchDefectFlow.ime(search, false);
        Matcher<View> row = alfaLaidOut();
        Rect icon = WidgetPanelKit.bounds(WidgetPanelKit.capture(iconOf(row)));
        onView(row).perform(click());
        awaitOpen();
        assertGrowsOutOf(icon, "the folder's icon");
        closePopup();
    }

    /**
     * Issue 199: tapped with the keyboard up, the pop-up hides it (Motion.show) and, its window resizing, the card moves down
     * once the keyboard is gone: its opening grew out of the icon only if the pivot it left, before any close, is Morph's for
     * the icon and the card where it came to rest, not where it was laid out with the keyboard still up.
     */
    @Test public void emptySearchFolderTappedWithTheKeyboardUpGrowsOutOfItsIcon() {
        Rect[] rest = alfaTappedWithTheKeyboardUp();
        View card = WidgetPanelKit.capture(R.id.folder_popup);
        assertPivotLeft(card, rest, "the folder's icon, the card at rest once the keyboard is gone,");
        closePopup();
    }

    /**
     * Issue 199: tapped with the keyboard up, the pop-up hides it (Motion.show); once it is gone, the pop-up shrinks back into
     * the icon where it is now: the pivot its close leaves on the card is Morph's for the icon's bounds read then.
     */
    @Test public void emptySearchFolderTappedWithTheKeyboardUpShrinksBackIntoItsIcon() {
        Rect[] rest = alfaTappedWithTheKeyboardUp();
        View card = WidgetPanelKit.capture(R.id.folder_popup);
        pressBack();
        ViewConditionIdlingResource.await("folder closed", card, v -> !v.isAttachedToWindow());
        assertPivotLeft(card, rest, "the folder's icon, once the keyboard is gone,");
    }

    /**
     * Alfa of the empty search tapped with the keyboard up, its pop-up open and the keyboard gone, the card laid out again
     * without it: {the card's bounds, the folder icon's bounds} then, both on the screen.
     */
    private Rect[] alfaTappedWithTheKeyboardUp() {
        View search = emptySearch();
        Matcher<View> row = alfaLaidOut();
        View icon = WidgetPanelKit.capture(iconOf(row)); // read off the Home's views: the pop-up holds the focus from now on
        onView(row).perform(click());
        awaitOpen();
        SearchDefectFlow.ime(search, false);
        View card = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("the pop-up laid out again without the keyboard", card, v -> {
            WindowInsets insets = v.getRootWindowInsets();
            return insets != null && !insets.isVisible(WindowInsets.Type.ime()) && !v.isLayoutRequested();
        });
        Rect open = new Rect(), now = new Rect();
        boolean[] there = new boolean[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            open.set(WidgetPanelKit.bounds(card));
            there[0] = icon.isAttachedToWindow() && icon.isShown();
            now.set(WidgetPanelKit.bounds(icon));
        });
        assertTrue("the folder's icon is still on the list once the keyboard is gone", there[0]);
        return new Rect[]{open, now};
    }

    /** The pivot card holds now is Morph's for a card at rest at rest[0] folding onto rest[1] (assertPivot). */
    private static void assertPivotLeft(View card, Rect[] rest, String what) {
        float[] pivot = new float[2];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> { pivot[0] = card.getPivotX(); pivot[1] = card.getPivotY(); });
        assertPivot(pivot[0], pivot[1], rest[0], rest[1], what);
    }

    /** The user's Home, then the search opened by a swipe up, its field empty and the keyboard up: the search field. */
    private View emptySearch() {
        EmptySearchFoldersFlow.userHome(ganimede);
        launchHome();
        onView(withId(R.id.home_screen)).perform(swipeUp());
        View search = WidgetPanelKit.capture(R.id.app_search);
        SearchDefectFlow.ime(search, true);
        return search;
    }

    /** The empty search's row of the folder Alfa, once listed and laid out. */
    private static Matcher<View> alfaLaidOut() {
        ViewConditionIdlingResource.await("the empty search lists Alfa, laid out", WidgetPanelKit.capture(R.id.app_list), v -> {
            View r = WidgetPanelKit.entryIn(v, R.id.folder_row, "f:alfa");
            return r != null && r.isShown() && r.getHeight() > 0 && !v.isLayoutRequested();
        });
        return WidgetPanelKit.entry(R.id.folder_row, "f:alfa");
    }

    /** The folder's icon inside its row: what its pop-up grows out of, not the whole row a touch lands on. */
    private static Matcher<View> iconOf(Matcher<View> row) {
        return allOf(withId(R.id.entry_icon), isDescendantOfA(row));
    }

    /**
     * The open pop-up (R.id.folder_popup) grew out of origin, given by its bounds on the screen: Motion left on the card the
     * pivot of Morph's start scale and pivot for that origin; the pivot fixes the start scale too, the origin's middle being known.
     */
    static void assertGrowsOutOf(Rect origin, String what) {
        onView(withId(R.id.folder_popup)).check((card, missing) -> {
            if (missing != null) throw missing;
            assertPivot(card.getPivotX(), card.getPivotY(), WidgetPanelKit.bounds(card), origin, what);
        });
    }

    /** The pivot (pivotX, pivotY) of a card at rest at cardBounds is Morph's for a card folding onto origin (2 dp off at most). */
    private static void assertPivot(float pivotX, float pivotY, Rect cardBounds, Rect origin, String what) {
        float[] expected = pivotFrom(origin, cardBounds);
        float tolerance = 2 * InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;
        String folded = "folds the pop-up onto " + what + " " + origin.toShortString() + " from start scale " + expected[2];
        assertEquals("its pivot X " + folded, expected[0], pivotX, tolerance);
        assertEquals("its pivot Y " + folded, expected[1], pivotY, tolerance);
    }

    /** {pivot X, pivot Y, start scale} of a card growing out of origin, both as bounds on the screen (Motion.measure). */
    private static float[] pivotFrom(Rect origin, Rect card) {
        float s = Morph.startScale(origin.width(), origin.height(), card.width(), card.height());
        return new float[]{Morph.pivot(card.left, card.width(), origin.exactCenterX(), s),
                Morph.pivot(card.top, card.height(), origin.exactCenterY(), s), s};
    }

    @Test public void generalSizeMovesDrawerSearchAndFolders() {
        ganimede.seed().putString("fav", "f:one").putInt("icon_size", 52)
                .putString("folder:one", folder("Uno", APPS)).commit();
        launchHome(); int f1 = folderRow(0), d1 = drawerRow(""), s1 = drawerRow("Calen");
        ganimede.prefs().edit().putInt("icon_size", 72).commit();
        launchHome(); int f2 = folderRow(0), d2 = drawerRow(""), s2 = drawerRow("Calen");
        grew("folder", f1, f2, 20); grew("drawer", d1, d2, 20); grew("search", s1, s2, 20);
    }

    @Test public void foldersDefaultAndOneFolderSizeAndReset() throws Exception {
        ganimede.seed().putString("fav", "f:one\nf:two").putInt("icon_size", 72)
                .putString("folder:one", folder("Uno", APPS)).putString("folder:two", folder("Due", APPS)).commit();
        launchHome(); int u0 = folderRow(0), d0 = drawerRow("");
        folderSettings();
        FolderFaderKit.pick(R.id.folder_fader_icon);
        assertFalse("folders follow the general size: ↻ off", FolderFaderKit.resetOn(FolderFaderKit.root()));
        FolderFaderKit.step(R.id.folder_fader_icon, false, 4);
        assertEquals(56, ganimede.prefs().getInt("folder_icon", -1));
        assertTrue("a folders' size of their own: ↻ on", FolderFaderKit.resetOn(FolderFaderKit.root()));
        onView(FolderFaderKit.rail(R.id.settings_position_reset)).check(target48());
        leaveSettings();
        int u1 = folderRow(0), t1 = folderRow(1), d1 = drawerRow("");
        grew("Uno inherits default", u1, u0, 16); grew("Due inherits default", t1, u0, 16);
        assertEquals("folder default leaves drawer alone", d0, d1);
        FolderFaderKit.customize(0);
        FolderFaderKit.pick(R.id.folder_fader_icon);
        assertFalse("Uno inherits: ↻ off", FolderFaderKit.resetOn(FolderFaderKit.root()));
        FolderFaderKit.step(R.id.folder_fader_icon, true, 2); assertLook("folder:one", "icon", 64);
        FolderFaderKit.close();
        int u2 = folderRow(0), t2 = folderRow(1);
        grew("Uno overrides default", u1, u2, 8); assertEquals("Due unchanged", t1, t2);
        FolderFaderKit.customize(0); FolderFaderKit.pick(R.id.folder_fader_icon); FolderFaderKit.reset(false);
        assertEquals("No keeps own size", 64, look("folder:one").getInt("icon"));
        FolderFaderKit.reset(true);
        assertFalse("Yes removes own size", look("folder:one").has("icon"));
        FolderFaderKit.awaitSheet("↻ off once Uno inherits", r -> !FolderFaderKit.resetOn(r));
        FolderFaderKit.close(); assertEquals("Uno inherits again", u1, folderRow(0));
        folderSettings(); FolderFaderKit.pick(R.id.folder_fader_icon); FolderFaderKit.reset(true);
        assertFalse("global reset removes folder default", ganimede.prefs().contains("folder_icon"));
        leaveSettings(); assertEquals("Uno inherits general size", u0, folderRow(0));
    }

    /** Issue 201: the sheet's controls stay clear of the system bars and gesture area; two quick taps on − save both 4 dp steps. */
    @Test public void folderSheetAvoidsSystemGesturesAndConsecutiveTapsSaveBothSteps() {
        ganimede.seed().putInt("icon_size", 72).commit();
        folderSettings();
        FolderFaderKit.pick(R.id.folder_fader_icon);
        View window = FolderFaderKit.root();
        Insets safe = Insets.max(window.getRootWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()),
                window.getRootWindowInsets().getInsets(WindowInsets.Type.mandatorySystemGestures()));
        Rect frame = WidgetPanelKit.bounds(window);
        for (int id : new int[]{R.id.folder_rail, R.id.folder_fader_icon}) {
            Rect bounds = WidgetPanelKit.bounds(window.findViewById(id));
            assertTrue("above the navigation and mandatory gesture area", bounds.bottom <= frame.bottom - safe.bottom);
            assertTrue("below the status bar and cutout", bounds.top >= frame.top + safe.top);
        }
        onView(FolderFaderKit.rail(R.id.magnet_size_minus)).perform(SettingsPress.tap(), SettingsPress.tap());
        FolderFaderKit.awaitShown(R.id.folder_fader_icon, "64");
        assertEquals("two consecutive taps save both four-dp steps", 64, ganimede.prefs().getInt("folder_icon", -1));
    }

    static String folder(String name, String apps) { return "{\"name\":\"" + name + "\",\"where\":\"fav\",\"apps\":[" + apps + "]}"; }
    private void launchHome() {
        if (home != null) WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        awaitCatalogue();
    }
    /** The Home loaded the app catalogue, which builds its rows again, and laid them out: a tap now reaches a row that stays. */
    static void awaitCatalogue() {
        ListView list = (ListView) WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("Home loaded the app catalogue and laid out its rows", WidgetPanelKit.awaitHomeFocus(), v -> {
            for (int i = 0; i < list.getAdapter().getCount(); i++)
                if (list.getAdapter().getItem(i) instanceof Apps.Item item && CALENDAR.equals(item.key))
                    return !v.isLayoutRequested();
            return false;
        });
    }
    /** Settings › Personalizza › Altro › Cartelle: the folders' global sheet (issue 201). */
    private void folderSettings() { settings = FolderFaderKit.openGlobal(); }
    /** Back out of the sheet and of Settings to the live Home (not a new launch): it shows the saved values by itself. */
    private void leaveSettings() { FolderFaderKit.leaveGlobal(settings); settings = null; }
    private void open(int index) {
        WidgetPanelKit.awaitHomeFocus();
        onView(at(R.id.folder_row, R.id.home_screen, index)).perform(click());
        awaitOpen();
    }
    private static void awaitOpen() {
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened with its current entries laid out", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1 && entriesLaidOut(v));
    }
    private void closePopup() { View popup = WidgetPanelKit.capture(R.id.folder_popup); pressBack(); ViewConditionIdlingResource.await("folder closed", popup, v -> !v.isAttachedToWindow()); }
    private static void checked(int id) { onView(withId(id)).check((v, e) -> { if (e != null) throw e; assertTrue("selected colour", v.createAccessibilityNodeInfo().isChecked()); }); }
    private static Matcher<View> entry(int index) { return at(R.id.folder_entry, R.id.folder_card, index); }
    private static Matcher<View> label(int index) { return allOf(withId(R.id.entry_label), isDescendantOfA(entry(index))); }

    /** Logical occurrence among views with the same id; independent of labels and grid parent structure. */
    static Matcher<View> at(int id, int ancestor, int index) {
        return allOf(withId(id), new TypeSafeMatcher<View>() {
            @Override protected boolean matchesSafely(View view) {
                View root = view;
                while (root.getId() != ancestor && root.getParent() instanceof View) root = (View) root.getParent();
                if (root.getId() != ancestor) return false;
                List<View> peers = WidgetPanelKit.descendantsWithId(root, id);
                return peers.size() > index && peers.get(index) == view;
            }
            @Override public void describeTo(Description d) { d.appendText("id " + id + " occurrence " + index + " within id " + ancestor); }
        });
    }
    static boolean entriesLaidOut(View popup) { return entriesLaidOut(popup, 3); }
    /** The card and at least {@code atLeast} of its entries are attached and laid out. */
    static boolean entriesLaidOut(View popup, int atLeast) {
        View card = popup.findViewById(R.id.folder_card);
        if (card == null || !card.isAttachedToWindow() || card.isLayoutRequested()
                || card.getWidth() == 0 || card.getHeight() == 0) return false;
        List<View> entries = WidgetPanelKit.descendantsWithId(card, R.id.folder_entry);
        if (entries.size() < atLeast) return false;
        for (View entry : entries)
            if (entry.isLayoutRequested() || entry.getWidth() == 0 || entry.getHeight() == 0) return false;
        return true;
    }
    private void columns(int count) {
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder column geometry", popup, v -> {
            if (!entriesLaidOut(v)) return false;
            List<View> entries = WidgetPanelKit.descendantsWithId(v, R.id.folder_entry);
            if (entries.size() != 3) return false;
            Rect a = WidgetPanelKit.bounds(entries.get(0)), b = WidgetPanelKit.bounds(entries.get(1)), c = WidgetPanelKit.bounds(entries.get(2));
            if (count == 1) return Math.abs(a.centerX() - b.centerX()) <= 4 * dp && Math.abs(b.centerX() - c.centerX()) <= 4 * dp && a.top < b.top && b.top < c.top;
            return count == 2 ? a.left < b.left && a.top == b.top && b.top < c.top
                    : a.left < b.left && b.left < c.left && a.top == b.top && b.top == c.top;
        });
    }
    private static void background(int expected) {
        onView(withId(R.id.folder_card)).check((v, e) -> { if (e != null) throw e; assertEquals("folder drawable colour", expected, ((GradientDrawable) v.getBackground()).getColor().getDefaultColor()); });
    }
    private static Rect card() { return WidgetPanelKit.bounds(WidgetPanelKit.capture(R.id.folder_popup)); }
    private int folderRow(int index) { open(index); int h = WidgetPanelKit.capture(entry(0)).getHeight(); closePopup(); return h; }
    private int drawerRow(String typed) {
        WidgetPanelKit.awaitHomeFocus(); onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText(typed.isEmpty() ? "Calendar" : typed), closeSoftKeyboard());
        int[] height = new int[1];
        View list = WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("Calendar result laid out", list, v -> {
            View row = WidgetPanelKit.entryIn(v, R.id.app_entry, CALENDAR);
            return row != null && row.isShown() && row.getHeight() > 0;
        });
        onView(WidgetPanelKit.entry(R.id.app_entry, CALENDAR)).check((row, missing) -> {
            if (missing != null) throw missing;
            height[0] = row.getHeight();
        });
        pressBack();
        ViewConditionIdlingResource.await("Home after search", WidgetPanelKit.capture(R.id.home_screen), v -> v.isShown() && v.hasWindowFocus());
        return height[0];
    }
    private void grew(String what, int before, int after, int dps) { assertTrue(what, Math.abs(after - before - dps * dp) <= 2); }
    private JSONObject look(String key) throws Exception { return new JSONObject(ganimede.prefs().getString(key, "{}")); }
    private void assertLook(String key, String field, int value) throws Exception { assertEquals(field, value, look(key).getInt(field)); }
    private static ViewAssertion target48() { return (v, e) -> { if (e != null) throw e; float d = v.getResources().getDisplayMetrics().density; assertTrue("48 dp touch target", v.getWidth() >= 48 * d - 1 && v.getHeight() >= 48 * d - 1); }; }

    static List<String> launcherApps(int n) {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        List<String> all = new ArrayList<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            all.add(r.activityInfo.packageName + "/" + r.activityInfo.name);
        java.util.Collections.sort(all);
        return all.subList(0, Math.min(n, all.size()));
    }
}
