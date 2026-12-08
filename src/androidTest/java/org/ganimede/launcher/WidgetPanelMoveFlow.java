package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.FolderWidgetKit.CONTACTS;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.graphics.Rect;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 237, Specifica 16: from the widget panel to a folder. Held, a panel widget shows "Move to…" beside "x" and the page
 * arrows; it lists the folders only (no panel, no Ganimede button). The widget arrives first in the folder, the same widget
 * with its height; the panel stays open without it, and a page left empty goes. A folder without room keeps nothing new;
 * with no folder at all there is no such command. TalkBack: "Move to…".
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetPanelMoveFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    /** The widget moved (160 dp, alone on the first page) and the one kept (second page). */
    private int moved, kept;

    @After public void close() {
        kit.close();
    }

    @Test
    public void aPanelWidgetMovesToAFolderKeepingItsId() throws Exception {
        View panel = openPanel(FolderWidgetKit.folder("Destinazione", List.of(CONTACTS), List.of()));
        View sheet = moveOut();
        assertEquals("the folders only: Destinazione, not the Ganimede button", 1,
                WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_folder).size());
        assertEquals("the panel is not offered as a destination of its own widget", 0,
                WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_panel).size());
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, panel);

        ganimede.awaitPref("stack", String.valueOf(kept));
        kit.awaitWidgets("dst", List.of(moved + ":160"));
        assertBound();
        ViewConditionIdlingResource.await("the panel still open, without the widget and its emptied page", panel, v -> {
            List<Integer> shown = new ArrayList<>();
            for (AppWidgetHostView host : WidgetPanelKit.descendants(v, AppWidgetHostView.class)) shown.add(host.getAppWidgetId());
            return v.isAttachedToWindow() && shown.equals(List.of(kept)) && WidgetPanelKit.pages(v).size() == 1;
        });

        assertTrue(ganimede.prefs().edit().putString("fav", "f:dst").commit());
        kit.launchHome(1);
        View popup = FolderWidgetKit.openFolder("dst");
        assertEquals("after a restart the widget is in the folder", List.of(moved), FolderWidgetKit.shownWidgetIds(popup));
        assertEquals("with the height it had in the panel (dp)", 160, kit.heightDp(popup, moved));
    }

    @Test
    public void aFullFolderKeepsTheWidgetInThePanel() throws Exception {
        List<String> all = kit.launchable();
        String full = FolderWidgetKit.folder("Destinazione", all, List.of(), FolderWidgetKit.ALL_ROWS);
        bindAndSave(full, "f:dst");
        kit.launchHome();
        FolderWidgetKit.roomOfXRows("dst"); // precondition: its apps alone fill its X rows
        assertTrue(ganimede.prefs().edit().putString("fav", "").commit());
        View panel = relaunchAndOpenPanel();
        String stack = ganimede.prefs().getString("stack", null);

        View sheet = moveOut();
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, panel);
        assertEquals("the widget stays in the panel", stack, ganimede.prefs().getString("stack", null));
        assertEquals("the full folder takes no widget", List.of(), kit.savedWidgets("dst"));
        assertEquals("its apps are as they were", all, kit.savedApps("dst"));
        onView(WidgetPanelKit.widget(moved)).check(matches(isDisplayed()));
    }

    @Test
    public void talkBackMovesItOut() throws Exception {
        View panel = openPanel(FolderWidgetKit.folder("Destinazione", List.of(CONTACTS), List.of()));
        onView(WidgetPanelKit.cell(moved)).perform(WidgetPanelKit.accessibility(R.id.action_move_widget));
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, panel);
        ganimede.awaitPref("stack", String.valueOf(kept));
        kit.awaitWidgets("dst", List.of(moved + ":160"));
        assertBound();
    }

    @Test
    public void withNoFolderThereIsNoMoveOut() throws Exception {
        bindAndSave(null, "");
        relaunchAndOpenPanel();
        onView(WidgetPanelKit.widget(moved)).perform(longClick());
        onView(allOf(withId(R.id.widget_panel_remove), isDescendantOfA(WidgetPanelKit.cell(moved)))).check(matches(isDisplayed()));
        onView(withId(R.id.widget_panel_move_out)).check(doesNotExist());
        assertFalse("no folder: TalkBack offers no Move to…", WidgetPanelKit.actions(WidgetPanelKit.cell(moved)).contains(R.id.action_move_widget));
    }

    /**
     * Lot 237 defect 2: a widget made 48 dp tall with "Shorter" keeps "Move to…" clear of its height handle (both 48 dp
     * touch targets, at the top and at the bottom of the cell), and a tap on it opens the destinations.
     */
    @Test
    public void aShortWidgetsMoveToStaysClearOfItsHandle() throws Exception {
        bindAndSave(FolderWidgetKit.folder("Destinazione", List.of(CONTACTS), List.of()), "", 52);
        relaunchAndOpenPanel();
        onView(WidgetPanelKit.cell(moved)).perform(WidgetPanelKit.accessibility(R.id.action_shrink));
        ganimede.awaitPref("stack", moved + ":48|" + kept);
        onView(WidgetPanelKit.widget(moved)).perform(longClick());
        Rect out = WidgetPanelKit.bounds(WidgetPanelKit.capture(allOf(withId(R.id.widget_panel_move_out), isDescendantOfA(WidgetPanelKit.cell(moved))))),
                handle = WidgetPanelKit.bounds(WidgetPanelKit.capture(allOf(withId(R.id.widget_panel_handle), isDescendantOfA(WidgetPanelKit.cell(moved)))));
        assertFalse("Move to… " + out + " lies under the height handle " + handle, Rect.intersects(out, handle));
        onView(allOf(withId(R.id.widget_panel_move_out), isDescendantOfA(WidgetPanelKit.cell(moved)))).perform(click());
        assertEquals("the tap opened the destinations: Destinazione", 1,
                WidgetPanelKit.descendantsWithId(FolderWidgetKit.sheetWith(R.id.menu_move_to_folder), R.id.menu_move_to_folder).size());
    }

    // ---- the panel: the moved widget at 160 dp alone on the first page, the kept one on the second

    /** Binds the two widgets and saves the panel, the folder {@code dst} (null: none) and the Ganimede button's pop-up. */
    private void bindAndSave(String dst, String fav) throws Exception {
        bindAndSave(dst, fav, 160);
    }

    /** The same with the moved widget {@code movedDp} tall. */
    private void bindAndSave(String dst, String fav, int movedDp) throws Exception {
        Notifications.noClock();
        List<Integer> ids = kit.widgets.stopwatches(2);
        moved = ids.get(0);
        kept = ids.get(1);
        android.content.SharedPreferences.Editor e = ganimede.seed().putString("fav", fav).putString("stack", moved + ":" + movedDp + "|" + kept);
        if (dst != null) e.putString("folder:dst", dst).putString("folder:button", FolderWidgetKit.folder("", List.of(CONTACTS), List.of()));
        assertTrue("fixture saved", e.commit());
    }

    private View openPanel(String dst) throws Exception {
        bindAndSave(dst, "");
        return relaunchAndOpenPanel();
    }

    private View relaunchAndOpenPanel() {
        if (kit.home != null) WidgetPanelKit.destroyForRelaunch(kit.home);
        kit.home = WidgetPanelKit.launchHome();
        return WidgetPanelKit.openFromEmptyHome();
    }

    /** Holds the moved widget, then its "Move to…": the destination sheet, focused. */
    private View moveOut() {
        onView(WidgetPanelKit.widget(moved)).perform(longClick());
        onView(allOf(withId(R.id.widget_panel_move_out), isDescendantOfA(WidgetPanelKit.cell(moved)))).perform(click());
        return FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
    }

    private void assertBound() {
        assertTrue("the moved widget's id is still bound at the host", kit.bound().contains(moved));
        assertNotNull("the moved widget still has its provider", AppWidgetManager.getInstance(app).getAppWidgetInfo(moved));
    }
}
