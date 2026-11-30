package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * F18, how folders look (was e2e/sections/12-folders-a.sh, its look and icon-size steps). The resolution is core's
 * FolderLookTest (FolderValuesWinAndMissingValuesUseDefaults, IconSizeInheritsFolderThenFoldersDefaultThenGeneral); here the
 * controls, the real insets, and that the drawer, the search and the folders draw the size resolved. Each check of the shell
 * steps, and the assertion that replaced it:
 * <pre>
 * Folders: Settings defaults, one-folder look, then changed defaults            defaultsThenOneFolderLookThenChangedDefaults
 *   Personalizza's pills are 48 dp high                                         target48(Cartelle pill)
 *   − and + are 48 dp targets                                                   target48(Colonne: Diminuisci / Aumenta)
 *   the Colonne slider row is 48 dp high                                        the Colonne slider ≥ 48 dp - 1 high
 *   Settings controls saved Lavender, 93% and three folder columns               awaitPref folder_bg, folder_alpha, folder_cols
 *   first defaults render Tre in three columns                                  columns(3) in Tre's pop-up
 *   folder colour starts selected on inherited Lavender                         Lavanda checked (accessibility) in Personalizza cartella
 *   tapping Cielo moves the folder colour selection to Cielo                    until Cielo checked
 *   Tre stores Sky, 92% and one column as its own look                          awaitPref folder:look bg, alpha, cols
 *   Tre renders its one-column override before defaults change                  columns(1)
 *   Tre renders its Sky 92% background (pixel)                                  the screen's pixel 10 dp left of Tre's title: green above red, blue above green
 *   Settings controls changed the defaults to Automatic, 100% and two columns    awaitPref folder_bg 0, folder_alpha 100, folder_cols 2
 *   Altra follows the changed two-column default                                columns(2)
 *   Altra follows the changed automatic background at 100%                      pixel #201A33
 *   List renders Altra's two-column folder look / automatic background          mode list, home again: columns(2), pixel #201A33
 * Folders: an untouched one-column folder keeps its 24 dp margins and wraps its content   untouchedFolderKeeps24dpMarginsAndWraps
 *   n launcher activities to fill a tall folder (n ≥ 15)                        launcherApps() ≥ 15
 *   tall one-column folder: 24 dp below the status bar / above the navigation bar   card top - status bar ≥ 24 dp - 2; nav bar - bottom ≥ 24 dp - 2
 *   n launcher activities: a 2-column folder is still taller than the screen (n ≥ 20)   launcherApps() ≥ 20
 *   tall 2-column folder: 24 dp below the status bar / above the navigation bar     the same for Doppia
 *   short one-column folder wraps its content                                   Pochi's card narrower than W - 48 dp - 8 dp
 * Icon size (096): the general size moves the drawer, the search and the folders alike   generalSizeMovesDrawerSearchAndFolders
 *   a folder / the drawer / the search follows the general size                 rows 20 dp taller (±2 px) after icon_size 52 → 72
 * Icon size (096): the folders' default moves only folders, one folder only itself; the reset button asks and inherits again
 *                                                                                  foldersDefaultAndOneFolderSizeAndReset
 *   level 2 not set: no reset button                                            the reset button not displayed
 *   the Cartelle slider stores a folders' default of 56                         awaitPref folder_icon 56
 *   the folders' default set: the reset button shows; it is a 48 dp target      displayed; target48
 *   both folders follow the folders' default                                    Uno, Due rows 16 dp shorter (±2 px)
 *   the drawer keeps the general size                                           drawer row unchanged
 *   level 3 not set: no reset button                                            not displayed in Personalizza cartella
 *   Uno stores its own 64                                                       awaitPref folder:one icon 64
 *   Uno alone grows to its own size; Due keeps the folders' default             Uno 8 dp taller, Due unchanged
 *   the reset button asks first                                                 “Vuoi impostare la dimensione di default?” shown
 *   No keeps Uno's own size                                                     folder:one icon still 64
 *   Sì takes Uno's own size away; inheriting again: the reset button is gone    awaitPref folder:one without icon; not displayed
 *   Uno follows the folders' default again                                      Uno row = the folders' default row
 *   Sì takes the folders' default away                                          awaitPref folder_icon absent
 *   Uno follows the general size again                                          Uno row = the first one
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class FolderLookFlow {
    private static final String APPS = "\"com.google.android.calendar/com.android.calendar.AllInOneActivity\","
            + "\"com.google.android.deskclock/com.android.deskclock.DeskClock\","
            + "\"com.google.android.contacts/com.android.contacts.activities.PeopleActivity\"";
    private static final String RESET = "Dimensione icone: Dimensione di default", ASK = "Vuoi impostare la dimensione di default?";
    private static final int LAVENDER = 0xFFB9A8F5, SKY = 0xFF8AB4F8;
    private static final int SYSTEM = 1; // the sentinel proposed in issue 105 (FolderLook.SYSTEM); the fix may rename it, then this follows

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);
    private final float dp = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;

    @Test
    public void defaultsThenOneFolderLookThenChangedDefaults() throws Exception {
        ganimede.seed().putString("fav", "f:look\nf:other")
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}")
                .putString("folder:other", "{\"name\":\"Altra\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit();
        ganimede.launchHome();

        // first defaults: Lavender, 93% (one step below the 94% default with light text) and three columns
        folderSettings();
        onView(withText("Cartelle")).check(target48()); // issue 064: pills, − / + and slider rows are 48 dp touch targets
        onView(withContentDescription("Colonne: Diminuisci")).check(target48());
        onView(withContentDescription("Colonne: Aumenta")).check(target48());
        onView(withContentDescription("Colonne")).check((v, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the Colonne slider is " + v.getHeight() + " px high, under 48 dp", v.getHeight() >= 48 * dp - 1);
        });
        Tap.described("Lavanda");
        step("Opacità dello sfondo (%): Diminuisci");
        step("Colonne: Aumenta");
        step("Colonne: Aumenta");
        ganimede.awaitPref("folder_bg", LAVENDER);
        ganimede.awaitPref("folder_alpha", 93);
        ganimede.awaitPref("folder_cols", 3);
        ganimede.pressHome();
        open("Tre");
        columns(3);
        close();

        // Tre gets all three overrides, with Cielo (a tile on screen without scrolling the dialog's strip)
        focused();
        home.hold(Windows.centreOf("Tre"), "Personalizza cartella");
        Windows.until(() -> "inherited Lavender is not checked", () -> checked("Lavanda"));
        home.tapDescribed("Cielo");
        Windows.until(() -> "Cielo is not checked after tapping it", () -> checked("Cielo"));
        step("Opacità dello sfondo (%): Diminuisci");
        step("Colonne: Diminuisci");
        step("Colonne: Diminuisci");
        awaitLook("folder:look", "bg", SKY);
        awaitLook("folder:look", "alpha", 92);
        awaitLook("folder:look", "cols", 1);
        home.tapText("Chiudi");
        open("Tre");
        columns(1);
        int sky = titlePixel("Tre");
        assertTrue(String.format("Tre's background pixel is #%06X, expected a Sky blue (green above red, blue above green)", sky & 0xFFFFFF),
                Color.green(sky) - Color.red(sky) >= 16 && Color.blue(sky) > Color.green(sky)); // Lavender has red above green
        close();

        // every default changed again through Settings: Altra follows all three (Tre keeping its own is FolderLookTest's)
        folderSettings();
        Tap.described("Automatico");
        for (int i = 0; i < 7; i++) step("Opacità dello sfondo (%): Aumenta");
        step("Colonne: Diminuisci");
        ganimede.awaitPref("folder_bg", 0);
        ganimede.awaitPref("folder_alpha", 100);
        ganimede.awaitPref("folder_cols", 2);
        ganimede.pressHome();
        open("Altra");
        columns(2);
        assertEquals("Altra's background pixel, expected the automatic colour at 100%", "#201A33", hex(titlePixel("Altra")));
        close();

        ganimede.launchHome();
        open("Altra");
        columns(2);
        assertEquals("List: Altra's background pixel", "#201A33", hex(titlePixel("Altra")));
        close();
    }

    /** Issue 104: Cartelle offers a black background, once, and a folder shows it with light text. */
    @Test
    public void blackFolderBackground() throws Exception {
        ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100)
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit();
        ganimede.launchHome();
        folderSettings();
        Windows.until(() -> "the Nero tile is not shown exactly once in Cartelle, it is " + describedViews("Nero").size(),
                () -> describedViews("Nero").size() == 1);
        Tap.described("Nero");
        ganimede.awaitPref("folder_bg", 0xFF000000);
        ganimede.pressHome();
        open("Tre");
        assertEquals("Tre's background pixel, expected opaque black", "#000000", hex(titlePixel("Tre")));
        close();
    }

    /** Issue 105: "Segui il tema di sistema" follows the system's night mode, live. */
    @Test
    public void systemThemeBackground() throws Exception {
        ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100)
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit();
        ganimede.launchHome();
        try {
            Shell.run("cmd uimode night yes");
            folderSettings();
            Tap.described("Segui il tema di sistema");
            ganimede.awaitPref("folder_bg", SYSTEM);
            ganimede.pressHome();
            open("Tre");
            assertEquals("night: Tre's background pixel", "#201A33", hex(titlePixel("Tre")));
            Shell.run("cmd uimode night no"); // while the pop-up is open, without restarting Ganimede
            Shell.until(() -> "day: the open pop-up stayed dark", () -> hex(titlePixel("Tre")).equals("#FFF8F0")); // off the main thread: titlePixel reads it
            close();
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    /** Issue 106: a label is as big at two columns as at one, and a long one wraps to two lines then ends in an ellipsis. */
    @Test
    public void labelSizeSameAtOneAndTwoColumns() throws Exception {
        String long_ = "Un nome di applicazione davvero molto molto lungo";
        ganimede.seed().putString("fav", "f:uno\nf:due")
                .putString("folder:uno", "{\"name\":\"Una\",\"where\":\"fav\",\"cols\":1,\"apps\":[" + APPS + "]}")
                .putString("folder:due", "{\"name\":\"Due\",\"where\":\"fav\",\"cols\":2,\"apps\":[" + APPS + "]}")
                .putString("rn:com.google.android.contacts/com.android.contacts.activities.PeopleActivity", long_).commit();
        ganimede.launchHome();
        open("Una");
        float one = Windows.onMain(() -> label(popup(), "Calendar").getTextSize());
        close();
        open("Due"); // the renamed Contacts is no longer found by columns(), the sizes are what this checks
        float two = Windows.onMain(() -> label(popup(), "Calendar").getTextSize());
        assertEquals("a name is " + two + " px at two columns, " + one + " px at one", one, two, 0.5f);
        TextView longName = Windows.onMain(() -> label(popup(), long_));
        assertEquals("the long name ends in an ellipsis", android.text.TextUtils.TruncateAt.END, longName.getEllipsize());
        assertTrue("the long name wraps to at most two lines, maxLines is " + longName.getMaxLines(), longName.getMaxLines() == 2);
        Rect cardBox = card();
        int[] at = Windows.onMain(() -> {
            int[] xy = new int[2];
            longName.getLocationOnScreen(xy);
            return new int[]{xy[0], xy[0] + longName.getWidth()};
        });
        assertTrue("the long name's box " + at[0] + ".." + at[1] + " sticks out of the card " + cardBox, at[0] >= cardBox.left && at[1] <= cardBox.right);
        close();
    }

    @Test
    public void untouchedFolderKeeps24dpMarginsAndWraps() throws Exception {
        List<String> apps = launcherApps(40);
        assertTrue("only " + apps.size() + " launcher activities installed: not enough for a tall folder", apps.size() >= 15);
        StringBuilder many = new StringBuilder();
        for (String a : apps) many.append(many.length() == 0 ? "" : ",").append('"').append(a).append('"');
        ganimede.seed().putString("fav", "f:big\nf:few\nf:two")
                .putString("folder:big", "{\"name\":\"Grande\",\"where\":\"fav\",\"apps\":[" + many + "]}")
                .putString("folder:few", "{\"name\":\"Pochi\",\"where\":\"fav\",\"apps\":[" + APPS + "]}")
                .putString("folder:two", "{\"name\":\"Doppia\",\"where\":\"fav\",\"cols\":2,\"apps\":[" + many + "]}").commit();
        ganimede.launchHome();
        focused();
        int[] bars = Windows.onMain(() -> {
            WindowInsets in = Windows.activityWindow().getRootWindowInsets();
            return new int[]{in.getInsets(WindowInsets.Type.statusBars()).top,
                    Windows.activityWindow().getHeight() - in.getInsets(WindowInsets.Type.navigationBars()).bottom};
        });
        int gap = Math.round(24 * dp) - 2;

        open("Grande");
        Rect tall = card();
        assertTrue("tall folder card top " + tall.top + ", status bar ends at " + bars[0], tall.top - bars[0] >= gap);
        assertTrue("tall folder card bottom " + tall.bottom + ", navigation bar starts at " + bars[1], bars[1] - tall.bottom >= gap);
        close();

        assertTrue("only " + apps.size() + " launcher activities: a 2-column folder would fit the screen", apps.size() >= 20);
        open("Doppia");
        Rect two = card();
        assertTrue("tall 2-column folder card top " + two.top + ", status bar ends at " + bars[0], two.top - bars[0] >= gap);
        assertTrue("tall 2-column folder card bottom " + two.bottom + ", navigation bar starts at " + bars[1], bars[1] - two.bottom >= gap);
        close();

        open("Pochi");
        Rect few = card();
        int w = Windows.onMain(() -> Windows.activityWindow().getWidth());
        assertTrue("short folder card is " + few.width() + " px wide, not narrower than " + (w - 48 * dp),
                few.width() < w - 48 * dp - 8 * dp);
        close();
    }

    @Test
    public void generalSizeMovesDrawerSearchAndFolders() throws Exception {
        ganimede.seed().putString("fav", "f:one").putInt("icon_size", 52)
                .putString("folder:one", "{\"name\":\"Uno\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit();
        ganimede.launchHome();
        int f1 = folderRow("Uno"), d1 = drawerRow(""), s1 = drawerRow("Calen");
        ganimede.prefs().edit().putInt("icon_size", 72).commit(); // the general size, Look's own slider (SettingsFlow)
        ganimede.launchHome();
        int f2 = folderRow("Uno"), d2 = drawerRow(""), s2 = drawerRow("Calen");
        grew("a folder", f1, f2, 20);
        grew("the drawer", d1, d2, 20);
        grew("the search", s1, s2, 20);
    }

    @Test
    public void foldersDefaultAndOneFolderSizeAndReset() throws Exception {
        String folder = "\"where\":\"fav\",\"apps\":[" + APPS + "]}";
        ganimede.seed().putString("fav", "f:one\nf:two").putInt("icon_size", 72)
                .putString("folder:one", "{\"name\":\"Uno\"," + folder).putString("folder:two", "{\"name\":\"Due\"," + folder).commit();
        ganimede.launchHome();
        int u0 = folderRow("Uno"), d0 = drawerRow("");

        folderSettings();
        onView(withContentDescription("Dimensione icone: Diminuisci")).check(matches(withEffectiveVisibility(VISIBLE)));
        onView(withContentDescription(RESET)).check(matches(not(isDisplayed()))); // level 2 not set
        for (int i = 0; i < 4; i++) step("Dimensione icone: Diminuisci"); // 72 → 56
        ganimede.awaitPref("folder_icon", 56);
        onView(withContentDescription(RESET)).check(matches(isDisplayed())).check(target48());
        ganimede.pressHome();
        int u1 = folderRow("Uno"), t1 = folderRow("Due"), d1 = drawerRow("");
        grew("Uno, with the folders' default", u1, u0, 16);
        grew("Due, with the folders' default", t1, u0, 16);
        assertEquals("drawer rows: the folders' default moved them", d0, d1);

        customize("Uno");
        assertTrue("a reset button shows on a folder with no size of its own", Windows.onMain(() -> Windows.popupWhere(described(RESET)) == null)); // level 3 not set
        step("Dimensione icone: Aumenta");
        step("Dimensione icone: Aumenta"); // 56 → 64
        awaitLook("folder:one", "icon", 64);
        home.tapText("Chiudi");
        int u2 = folderRow("Uno"), t2 = folderRow("Due");
        grew("Uno, with its own size", u1, u2, 8);
        assertEquals("Due's rows: changing Uno moved them", t1, t2);

        customize("Uno");
        home.tapDescribed(RESET);
        Windows.until(() -> "the reset button did not ask", () -> Windows.popupWith(ASK) != null);
        home.tapText("No");
        assertEquals("No changed Uno's own size", 64, look("folder:one").optInt("icon"));
        home.tapDescribed(RESET);
        Windows.until(() -> "the reset button did not ask", () -> Windows.popupWith(ASK) != null);
        home.tapText("Sì");
        ganimede.awaitPref("folder:one", "folder:one without icon", v -> v != null && !v.toString().contains("\"icon\""));
        Windows.until(() -> "the reset button still shows after the reset", () -> Windows.popupWhere(described(RESET)) == null);
        home.tapText("Chiudi");
        assertEquals("Uno's rows, with the folders' default again", u1, folderRow("Uno"));

        folderSettings();
        Tap.described(RESET);
        onView(withText(ASK)).check(matches(isDisplayed()));
        onView(withText("Sì")).perform(click());
        ganimede.awaitPref("folder_icon", null);
        ganimede.pressHome();
        assertEquals("Uno's rows, with the general size again", u0, folderRow("Uno"));
    }

    /** Settings fresh, Personalizza, its Cartelle pill. */
    private void folderSettings() throws InterruptedException {
        ganimede.openSettings();
        Tap.text("Personalizza");
        Tap.text("Cartelle");
        onView(withText("Opacità dello sfondo (%)")).check(matches(withEffectiveVisibility(VISIBLE)));
    }

    /** The folder's long-press menu → Personalizza cartella. */
    private void customize(String name) throws InterruptedException {
        focused();
        home.hold(Windows.centreOf(name), "Personalizza cartella");
        Windows.until(() -> "Personalizza cartella did not open", () -> Windows.popupWith("Chiudi") != null);
    }

    /** Taps the folder on the home and waits for its pop-up with Calendar. */
    private void open(String name) throws InterruptedException {
        focused();
        float[] f = Windows.centreOf(name);
        finger.tap(f[0], f[1]);
        Windows.until(() -> "the pop-up of " + name + " did not open", () -> popup() != null && popup().hasWindowFocus());
    }

    /** Back on the open pop-up; waits until it is gone. */
    private void close() throws InterruptedException {
        View p = Windows.onMain(FolderLookFlow::popup);
        finger.back();
        Windows.until(() -> "Back did not close the pop-up", () -> !p.isAttachedToWindow());
    }

    /** Main thread: the open folder pop-up's window (a window over the home with Calendar's icon), or null. */
    private static View popup() {
        for (View root : Windows.roots())
            if (root != Windows.activityWindow() && !Windows.all(root, v -> "Calendar".contentEquals(String.valueOf(v.getContentDescription()))).isEmpty()) return root;
        return null;
    }

    /** The three apps of the open pop-up occupy that many columns. */
    private void columns(int want) throws InterruptedException {
        Windows.until(() -> "the pop-up's apps are not in " + want + " columns", () -> {
            View p = popup();
            if (p == null) return false;
            float[] a = icon(p, "Calendar"), b = icon(p, "Clock"), c = icon(p, "Contacts");
            if (a == null || b == null || c == null) return false;
            switch (want) {
                case 1: return Math.abs(a[0] - b[0]) <= 4 * dp && Math.abs(b[0] - c[0]) <= 4 * dp && a[1] < b[1] && b[1] < c[1];
                case 2: return a[1] == b[1] && b[1] < c[1];
                default: return a[1] == b[1] && b[1] == c[1];
            }
        });
    }

    private static float[] icon(View popup, String description) {
        for (View v : Windows.all(popup, x -> description.contentEquals(String.valueOf(x.getContentDescription())))) return Windows.centre(v);
        return null;
    }

    /** Main thread: the name TextView of the app whose text starts with `name`. */
    private static TextView label(View popup, String name) {
        for (View v : Windows.all(popup, x -> x instanceof TextView && ((TextView) x).getText().toString().startsWith(name))) return (TextView) v;
        throw new AssertionError("no label " + name + " in the pop-up");
    }

    /** The screen's pixel 10 dp left of the pop-up's title, at its middle: inside the card's left padding. */
    private int titlePixel(String title) {
        int[] at = Windows.onMain(() -> {
            for (View v : Windows.all(popup(), x -> x instanceof TextView && title.contentEquals(((TextView) x).getText()))) {
                int[] xy = new int[2];
                v.getLocationOnScreen(xy);
                return new int[]{xy[0] - Math.round(10 * dp), xy[1] + v.getHeight() / 2};
            }
            throw new AssertionError("no title " + title + " in the pop-up");
        });
        Bitmap screen = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try {
            return screen.getPixel(at[0], at[1]);
        } finally {
            screen.recycle();
        }
    }

    private static String hex(int pixel) {
        return String.format("#%06X", pixel & 0xFFFFFF);
    }

    /** The open pop-up's card: its ScrollView, as on screen. */
    private Rect card() {
        return Windows.onMain(() -> {
            List<View> scrolls = Windows.all(popup(), v -> v instanceof ScrollView);
            assertTrue("the pop-up has no ScrollView", !scrolls.isEmpty());
            Rect r = new Rect();
            scrolls.get(scrolls.size() - 1).getGlobalVisibleRect(r);
            return r;
        });
    }

    /** The height of Calendar's row in the folder's pop-up (a List row is its icon plus fixed paddings). */
    private int folderRow(String name) throws InterruptedException {
        open(name);
        int h = Windows.onMain(() -> rowHeight(popup()));
        close();
        return h;
    }

    /** The height of Calendar's row in the drawer, or in the search for `typed`; Home closes it. */
    private int drawerRow(String typed) throws InterruptedException {
        home.search(typed);
        Windows.until(() -> "the drawer does not list Calendar", () -> rowHeight(Windows.activityWindow()) > 0);
        int h = Windows.onMain(() -> rowHeight(Windows.activityWindow()));
        ganimede.pressHome();
        Windows.until(() -> "Home did not close the drawer", () -> rowHeight(Windows.activityWindow()) == 0);
        return h;
    }

    /** Main thread: the height of the row described Calendar that a person sees under root, 0 if none. */
    private static int rowHeight(View root) {
        if (root == null) return 0;
        for (View v : Windows.all(root, x -> "Calendar".contentEquals(String.valueOf(x.getContentDescription())) && Windows.visibleToUser(x))) return v.getHeight();
        return 0;
    }

    private void grew(String what, int before, int after, int dps) {
        assertTrue(what + ": rows " + before + " → " + after + " px, want " + dps + " dp (" + dps * dp + " px) taller",
                Math.abs(after - before - dps * dp) <= 2);
    }

    /** Main thread: the view's accessibility state says checked (the colour tick, as TalkBack reads it). */
    private static boolean checked(String description) {
        for (View root : Windows.roots())
            for (View v : Windows.all(root, x -> description.contentEquals(String.valueOf(x.getContentDescription()))))
                if (v.createAccessibilityNodeInfo().isChecked()) return true;
        return false;
    }

    private void awaitLook(String key, String field, int want) throws InterruptedException {
        try {
            ganimede.awaitPref(key, field + " " + want, v -> {
                try {
                    return v != null && new JSONObject(v.toString()).optInt(field, Integer.MIN_VALUE) == want;
                } catch (JSONException e) {
                    return false;
                }
            });
        } catch (AssertionError e) { // a hold on the wrong row customizes another folder
            throw new AssertionError(e.getMessage() + "; folders: " + folders(), e);
        }
    }

    /** Every folder as stored, for a failure that may have changed the wrong one. */
    private String folders() {
        StringBuilder out = new StringBuilder();
        for (java.util.Map.Entry<String, ?> e : ganimede.prefs().getAll().entrySet())
            if (e.getKey().startsWith("folder")) out.append(e.getKey()).append('=').append(e.getValue()).append("; ");
        return out.toString();
    }

    private JSONObject look(String key) throws JSONException {
        return new JSONObject(ganimede.prefs().getString(key, "{}"));
    }

    private static ViewAssertion target48() {
        return (v, missing) -> {
            if (missing != null) throw missing;
            float dp = v.getResources().getDisplayMetrics().density;
            assertTrue(v + " is " + v.getWidth() + "x" + v.getHeight() + " px, under 48 dp", v.getWidth() >= 48 * dp - 1 && v.getHeight() >= 48 * dp - 1);
        };
    }

    /**
     * One step of a slider's − or +, as TalkBack's double tap gives it (the button's click). A finger's tap on these
     * buttons starts the hold's repeat when its lift is handled after 380 ms: on CI's busy emulator four taps once moved
     * the folders' size eight steps (run 46290315649, folder_icon 40 for 56).
     */
    private static void step(String description) throws InterruptedException {
        Windows.until(() -> "no “" + description + "” on screen", () -> {
            for (View root : Windows.roots())
                for (View v : Windows.all(root, described(description))) {
                    if (!root.hasWindowFocus()) return false;
                    Tap.toMiddle(v);
                    return v.performClick();
                }
            return false;
        });
    }

    /** Main thread: every view described `d`, in all windows. */
    private static List<View> describedViews(String d) {
        List<View> out = new ArrayList<>();
        for (View root : Windows.roots()) out.addAll(Windows.all(root, described(d)));
        return out;
    }

    private static java.util.function.Predicate<View> described(String d) {
        return v -> d.contentEquals(String.valueOf(v.getContentDescription()));
    }

    private static void focused() throws InterruptedException {
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
    }

    /** Up to n launcher activities as package/class, sorted (e2e/lib.sh launcher_comps). */
    static List<String> launcherApps(int n) {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        List<String> all = new ArrayList<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            all.add(r.activityInfo.packageName + "/" + r.activityInfo.name);
        java.util.Collections.sort(all);
        return all.subList(0, Math.min(n, all.size()));
    }
}
