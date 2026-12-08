package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.FolderWidgetKit.APPS;
import static org.ganimede.launcher.FolderWidgetKit.CALENDAR;
import static org.ganimede.launcher.FolderWidgetKit.CONTACTS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Preferences;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 237, "Move to…": a widget in a folder's pop-up goes, the same widget with its id, configuration and height, first into
 * another folder or the widget panel; a folder without room keeps nothing new; the Ganimede button is no folder; with the
 * panel off a yes/no question, and "Yes" opens Settings, the widget following once the panel is on. The user's case (rule
 * 25): issue 198's folder "ConWidget" (Calendar, Clock and a real Stopwatch widget) and a second folder, "Destinazione".
 * Toasts are not read (rule 23): the decisions behind them are core tests (FolderLookTest, FolderOrderTest, WidgetPagesTest).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderWidgetMoveFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    /** The widget in ConWidget, and the one Destinazione already holds. */
    private String moved, there;

    @After public void close() {
        kit.close();
    }

    /** The first test of the lot (rule 25): the user's folder, its widget moved into the other folder. */
    @Test
    public void aWidgetMovesToAnotherFolderKeepingItsId() throws Exception {
        View popup = open(fixture());
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_move_widget);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0); // the one folder there is besides ConWidget
        FolderWidgetKit.awaitClosed(sheet, popup);

        kit.awaitWidgets("dst", List.of(moved, there));
        assertMovedToDestination();
        ViewConditionIdlingResource.await("the open pop-up rebuilt without the widget, its apps still there", popup, v ->
                v.hasWindowFocus() && FolderWidgetKit.shownWidgetIds(v).isEmpty()
                        && WidgetPanelKit.descendantsWithId(v.findViewById(R.id.folder_card), R.id.folder_entry).size() == APPS.size());

        FolderWidgetKit.closeFolder(popup);
        kit.launchHome();
        assertMovedToDestination();
        View destination = FolderWidgetKit.openFolder("dst");
        assertEquals("after a restart the moved widget is the first one Destinazione shows",
                List.of(Integer.parseInt(moved), Integer.parseInt(there)), FolderWidgetKit.shownWidgetIds(destination));
    }

    @Test
    public void aFullFolderKeepsTheWidgetWhereItWas() throws Exception {
        List<String> all = kit.launchable();
        View popup = open(fixture().putString("folder:dst", FolderWidgetKit.folder("Destinazione", all, List.of(), FolderWidgetKit.ALL_ROWS)),
                () -> FolderWidgetKit.roomOfXRows("dst")); // precondition: Destinazione's apps alone fill its X rows
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_move_widget);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, popup);

        assertEquals("the widget stays in ConWidget", List.of(moved), kit.savedWidgets("wid"));
        assertEquals("the full folder takes no widget", List.of(), kit.savedWidgets("dst"));
        assertEquals("the full folder's apps are as they were", all, kit.savedApps("dst"));
        assertEquals("the open pop-up still shows the widget", List.of(Integer.parseInt(moved)), FolderWidgetKit.shownWidgetIds(popup));
        assertTrue("the widget is still bound", kit.bound().contains(Integer.parseInt(moved)));
    }

    @Test
    public void aWidgetMovesToTheWidgetPanel() throws Exception {
        View popup = open(fixture().putString("stack", there).putString("folder:dst", FolderWidgetKit.folder("Destinazione", List.of(CONTACTS), List.of())));
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_move_widget);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_panel);
        FolderWidgetKit.tapRow(R.id.menu_move_to_panel, 0);
        FolderWidgetKit.awaitClosed(sheet, popup);

        ganimede.awaitPref("stack", moved + "," + there);
        assertEquals("the folder no longer holds it", List.of(), kit.savedWidgets("wid"));
        assertBound(moved);

        // the panel opens from an empty Home: without the folder favourite under the swipe
        assertTrue(ganimede.prefs().edit().putString("fav", "").commit());
        WidgetPanelKit.destroyForRelaunch(kit.home);
        kit.home = WidgetPanelKit.launchHome();
        View panel = WidgetPanelKit.openFromEmptyHome();
        assertEquals("the moved widget is the first of the panel's first page", Integer.parseInt(moved),
                WidgetPanelKit.widgetsByPage(panel).get(0).get(0).getAppWidgetId());
    }

    @Test
    public void aPanelSwitchedOffAsksFirst() throws Exception {
        View popup = open(fixture().putBoolean(Preferences.WIDGET_PANEL_KEY, false));
        askToMoveToThePanel();
        WidgetPanelKit.answerConfirmation(R.id.ask_negative, R.id.ask_positive, popup);
        assertEquals("No: the widget stays in the folder", List.of(moved), kit.savedWidgets("wid"));
        assertEquals("No: the panel takes nothing", "", ganimede.prefs().getString("stack", ""));
        assertFalse("No: no move waits", ganimede.prefs().contains(Preferences.PENDING_MOVE_KEY));

        askToMoveToThePanel();
        yesOpensSettings();
        assertFalse("the switch is the user's to turn on", ganimede.prefs().getBoolean(Preferences.WIDGET_PANEL_KEY, true));
        assertEquals("until then the widget stays in the folder", List.of(moved), kit.savedWidgets("wid"));
        assertTrue("Yes: the move waits for the panel", ganimede.prefs().contains(Preferences.PENDING_MOVE_KEY));
    }

    @Test
    public void theWidgetFollowsOnceThePanelIsTurnedOn() throws Exception {
        open(fixture().putBoolean(Preferences.WIDGET_PANEL_KEY, false));
        askToMoveToThePanel();
        yesOpensSettings();
        onView(withId(R.id.widget_panel_enabled)).perform(click());
        ganimede.awaitPref(Preferences.WIDGET_PANEL_KEY, true);
        pressBack(); // the Widget page was opened on its own: Back is the Home
        WidgetPanelKit.awaitHomeFocus();

        ganimede.awaitPref("stack", moved);
        kit.awaitWidgets("wid", List.of());
        ganimede.awaitPref(Preferences.PENDING_MOVE_KEY, null);
        assertBound(moved);
    }

    @Test
    public void theWidgetStaysWhenThePanelIsLeftOff() throws Exception {
        open(fixture().putBoolean(Preferences.WIDGET_PANEL_KEY, false));
        askToMoveToThePanel();
        yesOpensSettings();
        pressBack();
        WidgetPanelKit.awaitHomeFocus();

        ganimede.awaitPref(Preferences.PENDING_MOVE_KEY, null);
        assertEquals("the panel left off: the widget stays in the folder", List.of(moved), kit.savedWidgets("wid"));
        assertEquals("and the panel takes nothing", "", ganimede.prefs().getString("stack", ""));

        // once only: a panel turned on later does not take it
        assertTrue(ganimede.prefs().edit().putBoolean(Preferences.WIDGET_PANEL_KEY, true).commit());
        kit.launchHome();
        assertEquals("the move was asked once: the widget stays in the folder", List.of(moved), kit.savedWidgets("wid"));
        assertEquals("the panel still holds nothing", "", ganimede.prefs().getString("stack", ""));
    }

    @Test
    public void theGanimedeButtonIsNotADestination() throws Exception {
        open(fixture().putString("folder:button", FolderWidgetKit.folder("", List.of(CONTACTS), List.of())));
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_move_widget);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        assertEquals("one folder besides ConWidget: Destinazione, not the Ganimede button", 1,
                WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_folder).size());
        List<View> panel = WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_panel);
        assertEquals("the widget panel is offered once", 1, panel.size());
        ViewGroup rows = (ViewGroup) panel.get(0).getParent();
        assertTrue("the widget panel comes first", rows.indexOfChild(panel.get(0))
                < rows.indexOfChild(WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_folder).get(0)));
    }

    /** Step 5: "Add to pop-up folder…" takes its folders from the same list, so the button is not among them either. */
    @Test
    public void theGanimedeButtonIsNotAFolderToAddAnAppTo() throws Exception {
        open(fixture().putString("folder:button", FolderWidgetKit.folder("", List.of(CONTACTS), List.of())));
        onView(WidgetPanelKit.entry(R.id.folder_entry, CALENDAR)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_add_to_folder);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        assertEquals("the folders to add Calendar to: ConWidget and Destinazione, not the Ganimede button", 2,
                WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_folder).size());
    }

    @Test
    public void theOnlyWidgetMovedOutLeavesTheEmptyPopUp() throws Exception {
        SharedPreferences.Editor e = fixture();
        e.putString("folder:wid", FolderWidgetKit.folder("ConWidget", List.of(), List.of(moved)));
        assertTrue("fixture saved", e.commit());
        kit.launchHome(0); // a folder of no apps draws no miniature icons
        View popup = FolderWidgetKit.openFolder("wid");
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_move_widget);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, popup);

        kit.awaitWidgets("dst", List.of(moved, there));
        ViewConditionIdlingResource.await("the open pop-up rebuilt as an empty one", popup, v -> {
            View empty = v.findViewById(R.id.folder_empty);
            return v.hasWindowFocus() && FolderWidgetKit.shownWidgetIds(v).isEmpty() && empty != null && empty.isShown();
        });
        assertTrue("the folder stays", ganimede.prefs().contains("folder:wid"));
        assertTrue("and stays a favourite", ganimede.prefs().getString("fav", "").contains("f:wid"));
    }

    @Test
    public void theMenuOffersResizeMoveAndRemove() throws Exception {
        open(fixture());
        FolderWidgetKit.openWidgetMenu(0);
        View sheet = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        int[] order = {R.id.menu_resize_widget, R.id.menu_move_widget, R.id.menu_remove_widget};
        int last = -1;
        for (int id : order) {
            View row = sheet.findViewById(id);
            assertNotNull("the widget's menu lacks row " + app.getResources().getResourceEntryName(id), row);
            assertTrue(app.getResources().getResourceEntryName(id) + " is shown", row.isShown());
            int at = ((ViewGroup) row.getParent()).indexOfChild(row);
            assertTrue("Resize, Move to…, Remove widget, in this order", at > last);
            last = at;
        }
    }

    /**
     * Lot 237, issue 12 decision: folder_widget names the same thing everywhere. In the Ganimede button's pop-up it is the
     * widget's cell, as in a folder's, with the real widget inside; only the structure (Specifica 14: no new menu there).
     */
    @Test
    public void theGanimedeButtonsWidgetSitsInACellAsAFoldersDoes() throws Exception {
        Notifications.noClock();
        int id = kit.widgets.stopwatches(1).get(0);
        assertTrue("fixture saved", ganimede.seed().putString("fav", "")
                .putString("folder:button", FolderWidgetKit.folder("", List.of(CONTACTS), List.of(String.valueOf(id)))).commit());
        kit.home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openButtonPopUp(WidgetPanelKit.capture(R.id.ganimede_button));
        assertEquals("the button's pop-up shows its widget, in its cell", id,
                FolderWidgetKit.hostIn(WidgetPanelKit.captureInDialog(R.id.folder_widget)).getAppWidgetId());
    }

    /**
     * Specifica 13 with two widgets (lot 237 defect 4: "Move up" and "Move down" only where they move it): the first offers
     * every action but "Move up", the second "Move up".
     */
    @Test
    public void talkBackOffersEveryWidgetAction() throws Exception {
        Notifications.noClock();
        List<String> ids = FolderWidgetKit.entries(kit.widgets.stopwatches(2));
        assertTrue("fixture saved", ganimede.seed().putString("fav", "f:wid\nf:dst")
                .putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS, ids))
                .putString("folder:dst", FolderWidgetKit.folder("Destinazione", List.of(CONTACTS), List.of())).commit());
        kit.launchHome();
        View popup = FolderWidgetKit.openFolder("wid");
        assertEquals("fixture: both widgets in the pop-up", 2, WidgetPanelKit.descendantsWithId(popup, R.id.folder_widget).size());
        List<Integer> top = WidgetPanelKit.actions(FolderWidgetKit.folderWidget(0)), bottom = WidgetPanelKit.actions(FolderWidgetKit.folderWidget(1));
        for (int id : new int[]{R.id.action_remove_widget, R.id.action_grow, R.id.action_shrink, R.id.action_move_down, R.id.action_move_widget})
            assertTrue("the first widget offers TalkBack no " + app.getResources().getResourceEntryName(id), top.contains(id));
        assertTrue("the second widget offers TalkBack no action_move_up", bottom.contains(R.id.action_move_up));
    }

    @Test
    public void talkBackMovesItToAnotherFolder() throws Exception {
        View popup = open(fixture());
        onView(FolderWidgetKit.folderWidget(0)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.accessibility(R.id.action_move_widget));
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, popup);
        kit.awaitWidgets("dst", List.of(moved, there));
        assertEquals(List.of(), kit.savedWidgets("wid"));
        assertBound(moved);
    }

    // ---- the folders

    /** ConWidget (Calendar, Clock, widget `moved`) and Destinazione (Contacts, widget `there`), both favourites; not saved yet. */
    private SharedPreferences.Editor fixture() throws Exception {
        Notifications.noClock();
        List<String> ids = FolderWidgetKit.entries(kit.widgets.stopwatches(2));
        moved = ids.get(0);
        there = ids.get(1);
        return ganimede.seed().putString("fav", "f:wid\nf:dst")
                .putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS, List.of(moved)))
                .putString("folder:dst", FolderWidgetKit.folder("Destinazione", List.of(CONTACTS), List.of(there)));
    }

    private View open(SharedPreferences.Editor e) {
        return open(e, () -> { });
    }

    /** Saves the fixture, launches the Home, runs {@code before} there, then opens ConWidget. */
    private View open(SharedPreferences.Editor e, Runnable before) {
        assertTrue("fixture saved", e.commit());
        kit.launchHome();
        before.run();
        View popup = FolderWidgetKit.openFolder("wid");
        assertEquals("the widget is in the pop-up before the gesture", 1,
                WidgetPanelKit.descendantsWithId(popup, R.id.folder_widget).size());
        return popup;
    }

    /** The widget's menu, "Move to…", "Widget panel", and the panel's yes/no question open. */
    private static void askToMoveToThePanel() {
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_move_widget);
        FolderWidgetKit.sheetWith(R.id.menu_move_to_panel);
        FolderWidgetKit.tapRow(R.id.menu_move_to_panel, 0);
        WidgetPanelKit.inFocusedDialog(R.id.ask_positive).check(matches(isDisplayed()));
    }

    /** "Yes": Settings opens on its Widget page, the "Widget panel" switch in view. */
    private void yesOpensSettings() throws InterruptedException {
        ganimede.awaitResumed(ganimede.settingsClass(), () -> onView(withId(R.id.ask_positive))
                .inRoot(withDecorView(hasDescendant(withId(R.id.ask_positive)))).perform(click()));
        onView(withId(R.id.widget_panel_enabled)).check(matches(isDisplayed()));
    }

    private void assertMovedToDestination() throws Exception {
        assertEquals("ConWidget no longer holds the widget", List.of(), kit.savedWidgets("wid"));
        assertEquals("ConWidget keeps its apps", APPS, kit.savedApps("wid"));
        assertEquals("the widget is the first of Destinazione's, the one there before after it", List.of(moved, there), kit.savedWidgets("dst"));
        assertEquals("Destinazione keeps its apps", List.of(CONTACTS), kit.savedApps("dst"));
        assertBound(moved);
    }

    /** The same widget: its id still bound at the host, to its provider. */
    private void assertBound(String id) {
        assertTrue("the moved widget's id is still bound at the host", kit.bound().contains(Integer.parseInt(id)));
        assertNotNull("the moved widget still has its provider", AppWidgetManager.getInstance(app).getAppWidgetInfo(Integer.parseInt(id)));
    }
}
