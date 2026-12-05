package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.util.TypedValue;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 197, Specifica approvata 1-6: "Dimensione etichette" (first step nessuno = no names, the message bubble stays) and
 * "Righe" (apps' rows before the scroll, Specifica 8: up to the rows that fit the screen) for every folder and for one folder;
 * every folder's bottom edge on one line; every card as wide as today (Specifica 4, no narrowing). Rule 25's configuration, no personal data: "Due", 4 columns and 2 apps;
 * "Nove", 2 columns and 9 apps of the emulator; layout values untouched. Stored values: "folder_label" (Specifica 7: a percent
 * of today's name size as "App name size (%)", 60-150 by 5, 100 untouched, 0 = nessuno) and
 * "folder_rows" (0 = today's 50 % cap) in the prefs, "label" and "rows" in a folder's JSON, as "folder_cols"/"cols".
 * New ids for the dev: folder_label_control, folder_rows_control (the two sliders, as folder_icon_control), ask_neutral
 * (Ask's neutral button, "Use the defaults").
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderLabelRowsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final float dp = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;
    private ActivityScenario<Activity> home, settings;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        Notifications.noClock();
    }

    /** Rule 25: the user's kind of Home, two folders on the favourites; index 0 is "Due", 1 is "Nove". */
    private SharedPreferences.Editor realConfig() {
        return ganimede.seed().putString("fav", "f:due\nf:nove")
                .putString("folder:due", withColumns(FolderLookFlow.folder("Due", FolderPopupSizeFlow.list(FolderPopupSizeFlow.others(0, 2))), 4))
                .putString("folder:nove", withColumns(FolderLookFlow.folder("Nove", FolderPopupSizeFlow.list(FolderPopupSizeFlow.others(2, 9))), 2));
    }

    private static String withColumns(String folder, int columns) { return folder.replace("\"apps\"", "\"cols\":" + columns + ",\"apps\""); }

    private void launch() {
        if (home != null) WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        FolderLookFlow.awaitCatalogue();
    }

    private static void open(int index, int entries) {
        WidgetPanelKit.awaitHomeFocus();
        onView(FolderLookFlow.at(R.id.folder_row, R.id.home_screen, index)).perform(click());
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened with its " + entries + " entries laid out", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1 && FolderLookFlow.entriesLaidOut(v, entries));
    }

    private static void closePopup() {
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        pressBack();
        ViewConditionIdlingResource.await("folder closed", popup, v -> !v.isAttachedToWindow());
    }

    private static Rect card() { return WidgetPanelKit.bounds(WidgetPanelKit.capture(R.id.folder_card)); }

    private static List<View> entries() { return WidgetPanelKit.descendantsWithId(WidgetPanelKit.capture(R.id.folder_card), R.id.folder_entry); }

    private static void assertNoNames(String folder) {
        List<View> entries = entries();
        assertFalse("fixture: " + folder + " has entries", entries.isEmpty());
        for (View entry : entries) {
            View label = entry.findViewById(R.id.entry_label);
            assertTrue(folder + ": with nessuno an app has no name", label == null || !label.isShown());
        }
    }

    /** The grid's rows of apps, in order: the parents of the entries. */
    private static List<View> appRows() {
        List<View> rows = new ArrayList<>();
        for (View entry : entries()) if (!rows.contains((View) entry.getParent())) rows.add((View) entry.getParent());
        return rows;
    }

    private static int firstRows(int n) {
        int sum = 0;
        for (View row : appRows().subList(0, n)) sum += row.getHeight();
        return sum;
    }

    private JSONObject look(String key) throws Exception { return new JSONObject(ganimede.prefs().getString(key, "{}")); }

    /**
     * Specifica 4 (rule 25's first check): no narrowing. 2 apps at 4 columns keep today's 80 % card, centred, each app in one
     * of 4 cells (not stretched over half the card); 5 apps at 4 columns: the same 80 %.
     */
    @Test public void everyFolderKeepsTodaysWidth() {
        realConfig().putString("fav", "f:due\nf:nove\nf:cinque")
                .putString("folder:cinque", withColumns(FolderLookFlow.folder("Cinque", FolderPopupSizeFlow.list(FolderPopupSizeFlow.others(2, 5))), 4)).commit();
        launch();
        int[] bars = FolderLookFlow.bars();
        int wide = Math.round(0.8f * bars[2]), pad = Math.round(14 * dp);
        open(0, 2);
        Rect two = card();
        assertEquals("2 apps at 4 columns: 80 % of the screen as today, never narrowed (px)", wide, two.width(), 1f);
        assertEquals("the card is centred (px)", bars[2] / 2f, two.exactCenterX(), 1f);
        for (View entry : entries())
            assertEquals("each of the 2 apps takes one of the 4 cells inside the 14 dp paddings (px)", (wide - 2 * pad) / 4f, entry.getWidth(), 2f);
        closePopup();
        open(2, 5);
        assertEquals("5 apps at 4 columns, two rows: 80 % of the screen as today (px)", wide, card().width(), 1f);
        closePopup();
    }

    /** Platform P0 (Bricks.TARGET): a grid cell without its name, 20 dp icon, is still a 48 dp touch target in height. */
    @Test public void aCellWithoutANameIsStillATouchTarget() {
        realConfig().putInt("folder_label", 0).putInt("folder_icon", 20).commit();
        launch();
        open(0, 2);
        for (View entry : entries())
            assertTrue("Due, 4 columns, no names, 20 dp icons: a cell is at least 48 dp tall, got " + entry.getHeight() + " px",
                    entry.getHeight() >= 48 * dp - 1);
        closePopup();
        open(1, 9);
        for (View entry : entries())
            assertTrue("Nove, 2 columns, no names, 20 dp icons: a cell is at least 48 dp tall, got " + entry.getHeight() + " px",
                    entry.getHeight() >= 48 * dp - 1);
        closePopup();
    }

    /**
     * Specifica 8: the "Righe" slider's last step is the rows that fit between the folders' bottom line and the 24 dp margin
     * under the status bar. Measured on a real one-column folder of 9 apps at the same defaults (20 dp icons, no names) shown at
     * 1 row: fixed = card - list; room = card's bottom - (status bar + 24 dp) - fixed; rows = room / row. +-1 row: Settings has
     * no card to measure its fixed part on.
     */
    @Test public void rowsSliderGoesUpToTheScreen() {
        ganimede.seed().putInt("folder_label", 0).putInt("folder_icon", 20).putInt("folder_rows", 1).putString("fav", "f:una")
                .putString("folder:una", FolderLookFlow.folder("Una", FolderPopupSizeFlow.list(FolderPopupSizeFlow.others(0, 9)))).commit();
        launch();
        int[] bars = FolderLookFlow.bars();
        open(0, 9);
        Rect card = card();
        int fixed = card.height() - WidgetPanelKit.capture(R.id.folder_scroll).getHeight(), row = entries().get(0).getHeight();
        int fit = (card.bottom - (bars[0] + Math.round(24 * dp)) - fixed) / row;
        closePopup();
        assertTrue("fixture: more than one row fits, got " + fit, fit > 1);
        settings = FolderLookFlow.openFolderSettings();
        onView(FolderLookFlow.control(R.id.folder_rows_control, R.id.settings_slider)).perform(scrollTo());
        SeekBar rows = (SeekBar) WidgetPanelKit.capture(FolderLookFlow.control(R.id.folder_rows_control, R.id.settings_slider));
        // the steps: Automatico, then 1..max rows, so the last step's index is the max
        assertEquals("the last step is the " + fit + " rows that fit this screen, not a fixed 10", fit, rows.getMax(), 1f);
    }

    /**
     * Platform P1: TalkBack says what the slider shows, a named step too ("Nessuno", "Automatico"): the bar's state description
     * is its value text, on the plain opacity slider and on the two stepped ones, before and after a step.
     */
    @Test public void slidersTellTalkBackTheValueTheyShow() {
        realConfig().commit();
        launch();
        settings = FolderLookFlow.openFolderSettings();
        assertSays(R.id.folder_alpha_control, "opacity");
        assertSays(R.id.folder_rows_control, "rows at Automatico");
        assertSays(R.id.folder_label_control, "label size at 100");
        SeekBar label = (SeekBar) WidgetPanelKit.capture(FolderLookFlow.control(R.id.folder_label_control, R.id.settings_slider));
        FolderLookFlow.step(R.id.folder_label_control, false, label.getProgress());
        assertSays(R.id.folder_label_control, "label size at nessuno");
        FolderLookFlow.step(R.id.folder_rows_control, true, 2);
        assertSays(R.id.folder_rows_control, "rows at 2");
    }

    private static void assertSays(int control, String what) {
        onView(FolderLookFlow.control(control, R.id.settings_slider)).perform(scrollTo());
        SeekBar bar = (SeekBar) WidgetPanelKit.capture(FolderLookFlow.control(control, R.id.settings_slider));
        TextView value = (TextView) WidgetPanelKit.capture(FolderLookFlow.control(control, R.id.settings_slider_value));
        assertEquals(what + ": TalkBack reads the value shown", value.getText().toString(), String.valueOf(bar.getStateDescription()));
    }

    /** Specifica 3: a short folder is not centred any more; every folder ends on the line of today's full-height card. */
    @Test public void everyFolderEndsOnTheSameLine() {
        realConfig().commit();
        launch();
        int[] bars = FolderLookFlow.bars();
        int window = WidgetPanelKit.capture(R.id.home_screen).getRootView().getHeight(), usable = bars[1] - bars[0];
        open(0, 2);
        int due = card().bottom;
        closePopup();
        open(1, 9);
        int nove = card().bottom;
        closePopup();
        assertEquals("Due and Nove, different heights, share the bottom edge (px)", due, nove, 1f);
        assertEquals("the line is 0.75 x usable + 0.1 x window below the status bar (px)", bars[0] + 0.75f * usable + 0.1f * window, due, 2f);
    }

    /** Specifica 1: "Dimensione etichette" at nessuno for all folders: no app name in a grid of 2 or of 4 columns. */
    @Test public void hiddenNamesInThePopup() {
        realConfig().putInt("folder_label", 0).commit();
        launch();
        open(1, 9);
        assertNoNames("Nove, 2 columns");
        closePopup();
        open(0, 2);
        assertNoNames("Due, 4 columns");
        closePopup();
    }

    /**
     * Specifica 7: the percent multiplies today's size, which already follows "App name size (%)": with label_scale 120 an
     * untouched folder keeps 19 sp x 1.2 = 22.8 sp, a folder at 80 % gets 22.8 x 0.8 = 18.24 sp.
     */
    @Test public void labelPercentScalesTodaysSize() {
        realConfig().putInt("label_scale", 120)
                .putString("folder:due", withColumns(FolderLookFlow.folder("Due", FolderPopupSizeFlow.list(FolderPopupSizeFlow.others(0, 2))), 4)
                        .replace("\"apps\"", "\"label\":80,\"apps\"")).commit();
        launch();
        android.util.DisplayMetrics metrics = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics();
        open(1, 9);
        assertEquals("untouched Nove: today's size, 19 sp x 120 % (px)", TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 22.8f, metrics),
                firstLabelSize(), 0.5f);
        closePopup();
        open(0, 2);
        assertEquals("Due at 80 %: 22.8 sp x 80 % (px)", TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18.24f, metrics),
                firstLabelSize(), 0.5f);
        closePopup();
    }

    private static float firstLabelSize() { return ((TextView) entries().get(0).findViewById(R.id.entry_label)).getTextSize(); }

    /** Specifica 2 and 3: 2 rows show 2 rows of apps and scroll; 4 rows grow the card upward, its bottom edge where it was. */
    @Test public void maxRowsScrollAndKeepTheBottomEdge() {
        realConfig().putInt("folder_rows", 2).commit();
        launch();
        open(1, 9);
        View scroll = WidgetPanelKit.capture(R.id.folder_scroll);
        assertTrue("2 rows of Nove's 5: the apps scroll", scroll.canScrollVertically(1));
        assertEquals("the list is as tall as 2 rows of apps (px)", firstRows(2), scroll.getHeight(), 2f);
        Rect two = card();
        closePopup();
        ganimede.prefs().edit().putInt("folder_rows", 4).commit();
        launch();
        open(1, 9);
        scroll = WidgetPanelKit.capture(R.id.folder_scroll);
        assertEquals("the list is as tall as 4 rows of apps (px)", firstRows(4), scroll.getHeight(), 2f);
        Rect four = card();
        assertEquals("4 rows: the bottom edge did not move (px)", two.bottom, four.bottom, 1f);
        assertTrue("4 rows: the card grew upward", four.top < two.top);
        closePopup();
    }

    /** Specifica 6: with nessuno only the names go; the message bubble stays under the icon. */
    @Test public void bubbleStaysWithoutNames() {
        List<String> apps = new ArrayList<>(FolderPopupSizeFlow.others(0, 2));
        apps.add(FolderPopupSizeFlow.CLOCK_APP);
        ganimede.seed().putBoolean("notif_preview", true).putInt("folder_label", 0).putString("fav", "f:una")
                .putString("folder:una", FolderLookFlow.folder("Una", FolderPopupSizeFlow.list(apps))).commit();
        launch();
        FolderPopupSizeFlow.withTimer(WidgetPanelKit.capture(R.id.home_screen));
        open(0, 3);
        FolderPopupSizeFlow.awaitNotice();
        assertNoNames("Una, 1 column");
        closePopup();
    }

    /** Specifica 1 and 2: both controls in Personalizza > Cartelle and in "Customize folder"; one folder's values stay its own. */
    @Test public void controlsInSettingsAndPerFolder() throws Exception {
        realConfig().commit();
        launch();
        settings = FolderLookFlow.openFolderSettings();
        onView(FolderLookFlow.control(R.id.folder_label_control, R.id.settings_slider)).perform(scrollTo());
        SeekBar label = (SeekBar) WidgetPanelKit.capture(FolderLookFlow.control(R.id.folder_label_control, R.id.settings_slider));
        assertTrue("fixture: untouched, the label size is above nessuno", label.getProgress() > 0);
        FolderLookFlow.step(R.id.folder_label_control, false, label.getProgress());
        assertEquals("the first step, nessuno, is saved as 0", 0, ganimede.prefs().getInt("folder_label", -1));
        FolderLookFlow.step(R.id.folder_rows_control, true, 2);
        assertEquals("2 rows for every folder", 2, ganimede.prefs().getInt("folder_rows", -1));
        FolderLookFlow.leaveSettings(settings);
        settings = null;

        FolderLookFlow.customize(0);
        FolderLookFlow.step(R.id.folder_label_control, true, 1);
        FolderLookFlow.step(R.id.folder_rows_control, true, 1);
        assertEquals("Due's own label size: the step after nessuno, 60 %", 60, look("folder:due").getInt("label"));
        assertEquals("Due's own rows: one more than the folders' 2", 3, look("folder:due").getInt("rows"));
        FolderLookFlow.closeCustomization();
        assertFalse("Nove keeps the folders' label size", look("folder:nove").has("label"));
        assertFalse("Nove keeps the folders' rows", look("folder:nove").has("rows"));
        open(0, 2);
        for (View entry : entries())
            assertTrue("Due's own size shows its names over the folders' nessuno", entry.findViewById(R.id.entry_label).isShown());
        closePopup();
        open(1, 9);
        assertNoNames("Nove, under the folders' nessuno");
        closePopup();

        FolderLookFlow.customize(0);
        View content = WidgetPanelKit.capture(R.id.folder_look_content);
        onView(withId(R.id.ask_neutral)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_look_content)).perform(click());
        ViewConditionIdlingResource.await("Customize folder closed by Use the defaults", content, v -> !v.isAttachedToWindow());
        assertFalse("Use the defaults takes Due's label size away", look("folder:due").has("label"));
        assertFalse("Use the defaults takes Due's rows away", look("folder:due").has("rows"));
    }
}
