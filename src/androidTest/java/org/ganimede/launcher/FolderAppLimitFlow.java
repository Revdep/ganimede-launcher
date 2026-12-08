package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.FolderWidgetKit.CONTACTS;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.ListView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 237, the apps under the same rule (Specifica 5, last case): in a folder with at least one widget, a new row of apps
 * that does not fit is not saved, from "Add to pop-up folder…" or "Choose apps"; a folder of apps only has no limit and
 * scrolls as today. Fixture: issue 198's folder with every app of the device but one, so that apps and widget pass its X
 * rows; the one left out is a favourite on the Home.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderAppLimitFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);
    /** The app left out of the folder, and the folder's apps. */
    private String spare;
    private List<String> inside;

    @After public void close() {
        kit.close();
    }

    @Test
    public void aFullFolderWithAWidgetTakesNoMoreApps() throws Exception {
        start(true);
        addTheSpareAppToTheFolder();
        assertEquals("the full folder took no app", inside, kit.savedApps("wid"));
    }

    @Test
    public void aFullFolderWithAWidgetSavesNoMoreChosenApps() throws Exception {
        start(true);
        FolderWidgetKit.openFolderMenu("wid");
        WidgetPanelKit.tapInSheet(R.id.menu_choose_apps);
        ListView list = (ListView) WidgetPanelKit.captureInDialog(R.id.ask_list);
        int unchecked = -1;
        for (int i = 0; i < list.getCount() && unchecked < 0; i++) if (!list.isItemChecked(i)) unchecked = i;
        assertTrue("fixture: the list offers an app the folder does not hold", unchecked >= 0);
        onData(anything()).inAdapterView(withId(R.id.ask_list)).inRoot(WidgetPanelKit.dialogWith(R.id.ask_list))
                .atPosition(unchecked).perform(click());
        onView(withId(R.id.ask_positive)).inRoot(WidgetPanelKit.dialogWith(R.id.ask_list)).perform(click()); // Salva
        ViewConditionIdlingResource.await("the dialog closed", list, v -> !v.isAttachedToWindow());
        assertEquals("one more row of apps does not fit: nothing saved", inside, kit.savedApps("wid"));
    }

    @Test
    public void aFolderOfAppsOnlyHasNoLimit() throws Exception {
        start(false);
        addTheSpareAppToTheFolder();
        List<String> more = new ArrayList<>(inside);
        more.add(spare);
        ganimede.awaitPref("folder:wid", "the app added to the folder of apps only", v -> {
            try { return kit.savedApps("wid").equals(more); } catch (Exception e) { return false; }
        });
    }

    /** ConWidget with every app but one (and, with {@code widget}, its Stopwatch widget), past its X rows; the one left out a favourite. */
    private void start(boolean widget) throws Exception {
        List<String> all = kit.launchable();
        spare = all.contains(CONTACTS) ? CONTACTS : all.get(all.size() - 1);
        inside = new ArrayList<>(all);
        inside.remove(spare);
        Notifications.noClock();
        List<String> widgets = widget ? FolderWidgetKit.entries(kit.widgets.stopwatches(1)) : List.of();
        assertTrue("fixture saved", ganimede.seed().putString("fav", "f:wid\n" + spare)
                .putString("folder:wid", FolderWidgetKit.folder("ConWidget", inside, widgets, FolderWidgetKit.ALL_ROWS)).commit());
        kit.launchHome();
        FolderWidgetKit.roomOfXRows("wid"); // precondition: the folder's apps (and widget) pass its X rows
    }

    /** The spare app's favourite: long press, "Add to pop-up folder…", ConWidget; the sheet closed, the Home focused again. */
    private void addTheSpareAppToTheFolder() {
        View homeView = WidgetPanelKit.awaitHomeFocus();
        onView(allOf(WidgetPanelKit.entry(R.id.favourite_row, spare), isDescendantOfA(withId(R.id.home_favourites_panel))))
                .inRoot(withDecorView(is(homeView.getRootView()))).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_add_to_folder);
        View sheet = FolderWidgetKit.sheetWith(R.id.menu_move_to_folder);
        assertEquals("one folder to add it to", 1, WidgetPanelKit.descendantsWithId(sheet, R.id.menu_move_to_folder).size());
        FolderWidgetKit.tapRow(R.id.menu_move_to_folder, 0);
        FolderWidgetKit.awaitClosed(sheet, homeView);
    }
}
