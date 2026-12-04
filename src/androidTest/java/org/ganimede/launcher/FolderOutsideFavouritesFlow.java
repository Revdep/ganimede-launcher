package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.function.Predicate;

/**
 * Issue 185, folders as entries of their own, outside the favourites (spec 1-12). The first test (rule 25) is the user's own
 * configuration, as MagnetStartFlow has it: icons 32, no gap, names hidden, the condensed font, the Weekday clock, letters at
 * 12; the favourites are the fixture's apps and one fixture folder saved as today ("where": "fav", "f:fix" in "fav"), holding
 * one fixture app. Views by id, gestures with ViewActions, waits on the views' own state (rule 23).
 * Ids used: folder_row, favourite_row, app_entry (tag entry_key), app_list, home_favourites_panel, home_screen, menu_sheet,
 * menu_favourite, ask_positive, ask_negative, folder_popup. The two rows of the apps' menu and of the folder chooser have no
 * id yet: they are found by their place among the sheet's rows (the menu's "Always the same seven first" is the order in
 * Menus.app, the chooser opens with "New folder"), the name field by its type; ids would be better, the green step may add
 * them and replace sheetRow / the EditText match.
 */
@RunWith(AndroidJUnit4.class)
public final class FolderOutsideFavouritesFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String FOLDER = "f:fix";
    private static final String IN_FAVOURITES_JSON = "{\"name\":\"Fixture\",\"where\":\"fav\",\"apps\":[\"" + CLOCK + "\"]}";
    /** Menus.app: favourite, then "Add to pop-up folder…"; Folders.choose: "New folder" first. */
    private static final int APP_MENU_FOLDER_ROW = 1, CHOOSER_NEW_FOLDER_ROW = 0;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /** The user's non-layout settings, the fixture apps as favourites and the fixture folder with its apps. */
    private void userHome(String fav, String folderJson) {
        android.content.SharedPreferences.Editor seed = ganimede.seed();
        if (folderJson != null) seed.putString("folder:fix", folderJson);
        assertTrue(seed.putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putString("fav", fav).commit());
    }

    @Test
    public void removingAFolderFromFavouritesKeepsItAtTheBottomOfTheList() throws Exception {
        userHome(CALENDAR + "\n" + FOLDER, IN_FAVOURITES_JSON);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(inFavourites(R.id.folder_row, FOLDER)).perform(longClick());
            View menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            assertTextWithin(inMenu(R.id.menu_favourite), "Rimuovi dai preferiti"); // spec 4
            inMenu(R.id.menu_favourite).perform(click());
            awaitMenuClosed(menu);

            ganimede.awaitPref("fav", "no folder among the favourites", v -> v != null && !v.toString().contains(FOLDER));
            View panel = WidgetPanelKit.capture(R.id.home_favourites_panel);
            ViewConditionIdlingResource.await("the folder left the favourites' panel", panel,
                    v -> WidgetPanelKit.entryIn(v, R.id.folder_row, FOLDER) == null);
            assertTrue("spec 5: removing it from the favourites does not delete it", ganimede.prefs().contains("folder:fix"));

            openList();
            scrollList(last()); // spec 2: at the bottom
            assertLastRowIsFolder(FOLDER);
        }
    }

    @Test
    public void anAppInAFolderStaysInTheList() throws Exception {
        userHome(CALENDAR + "\n" + FOLDER, IN_FAVOURITES_JSON);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openList();
            scrollList(app(CLOCK));
            onView(WidgetPanelKit.entry(R.id.app_entry, CLOCK)).check(matches(isDisplayed())); // spec 3
        }
    }

    @Test
    public void addingAListFolderToFavourites() throws Exception {
        userHome(CALENDAR, "{\"name\":\"Fixture\",\"apps\":[\"" + CLOCK + "\"]}"); // not a favourite: no "f:fix" in fav
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openList();
            scrollList(last());
            assertLastRowIsFolder(FOLDER); // spec 1, 2: a folder outside the favourites is in the list
            onView(inList(R.id.folder_row, FOLDER)).perform(longClick());
            View menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            assertTextWithin(inMenu(R.id.menu_favourite), "Aggiungi ai preferiti"); // spec 4
            inMenu(R.id.menu_favourite).perform(click());
            awaitMenuClosed(menu);

            ganimede.awaitPref("fav", "the folder among the favourites", v -> v != null && v.toString().contains(FOLDER));
            View panel = WidgetPanelKit.capture(R.id.home_favourites_panel);
            ViewConditionIdlingResource.await("the folder joined the favourites' panel", panel,
                    v -> WidgetPanelKit.entryIn(v, R.id.folder_row, FOLDER) != null);
        }
    }

    @Test
    public void aFolderMadeFromTheListIsNotAFavourite() throws Exception {
        userHome(CALENDAR + "\n" + CLOCK, null); // the pressed app is a favourite, too; no other folder
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openList();
            scrollList(app(CALENDAR));
            onView(WidgetPanelKit.entry(R.id.app_entry, CALENDAR)).perform(longClick());
            createFolderFromTheOpenMenu("Newone");

            String id = onlyFolderId();
            for (String entry : ganimede.prefs().getString("fav", "").split("\n"))
                assertFalse("spec 6: a folder made from the list is not in the favourites: " + entry, entry.equals("f:" + id));
            scrollList(last());
            assertLastRowIsFolder("f:" + id);
        }
    }

    @Test
    public void aFolderMadeFromTheFavouritesIsAFavourite() throws Exception {
        userHome(CALENDAR + "\n" + CLOCK, null);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(inFavourites(R.id.favourite_row, CALENDAR)).perform(longClick());
            createFolderFromTheOpenMenu("Newone");

            String id = onlyFolderId();
            ganimede.awaitPref("fav", "the new folder among the favourites", v -> v != null && v.toString().contains("f:" + id));
        }
    }

    // ---- the flow of "Add to a pop-up folder…" → "New folder" → a name → "Later"

    private void createFolderFromTheOpenMenu(String name) {
        tapSheetRow(APP_MENU_FOLDER_ROW);
        tapSheetRow(CHOOSER_NEW_FOLDER_ROW);
        WidgetPanelKit.inFocusedDialog(R.id.ask_positive);
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(replaceText(name), closeSoftKeyboard());
        View create = WidgetPanelKit.captureInDialog(R.id.ask_positive);
        WidgetPanelKit.inFocusedDialog(R.id.ask_positive).perform(click());
        ViewConditionIdlingResource.await("the name dialog closed", create, v -> !v.isAttachedToWindow());
        View later = WidgetPanelKit.captureInDialog(R.id.ask_negative); // "Add apps to this folder now?"
        WidgetPanelKit.inFocusedDialog(R.id.ask_negative).perform(click());
        ViewConditionIdlingResource.await("the question closed", later, v -> !v.isAttachedToWindow());
        View popup = WidgetPanelKit.awaitSheet(R.id.folder_popup); // "Later" opens the folder
        WidgetPanelKit.backFromDialog(R.id.folder_popup, WidgetPanelKit.capture(R.id.home_screen));
        assertFalse(popup.isAttachedToWindow());
    }

    /** The one folder the fixture did not seed: a prefs key "folder:<id>". */
    private String onlyFolderId() {
        String id = null;
        for (String key : ganimede.prefs().getAll().keySet()) {
            if (!key.startsWith("folder:")) continue;
            assertEquals("one new folder only", null, id);
            id = key.substring(7);
        }
        assertNotNull("the folder was saved", id);
        return id;
    }

    // ---- views

    private static Matcher<View> inFavourites(int id, String key) {
        return allOf(WidgetPanelKit.entry(id, key), isDescendantOfA(withId(R.id.home_favourites_panel)));
    }

    private static Matcher<View> inList(int id, String key) {
        return allOf(WidgetPanelKit.entry(id, key), isDescendantOfA(withId(R.id.app_list)));
    }

    private static void openList() {
        View home = WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_screen)).perform(swipeUp());
        ViewConditionIdlingResource.await("the A-Z list shown", WidgetPanelKit.capture(R.id.app_list), v -> v.isShown() && ((ListView) v).getChildCount() > 0);
        assertTrue(home.isAttachedToWindow());
    }

    private static Predicate<Object> app(String key) {
        return row -> row instanceof Apps.Item && ((Apps.Item) row).key.equals(key);
    }

    /** The last row, whatever it is. */
    private static Predicate<Object> last() {
        return null;
    }

    /** Scrolls the A-Z list to the first row that matches (null: the last one), then waits for it to be on screen. */
    private static void scrollList(Predicate<Object> row) {
        onView(withId(R.id.app_list)).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isAssignableFrom(ListView.class); }
            @Override public String getDescription() { return "scroll the list to a row"; }
            @Override public void perform(UiController ui, View view) {
                ListView list = (ListView) view;
                ListAdapter adapter = list.getAdapter();
                int at = row == null ? adapter.getCount() - 1 : -1;
                for (int i = 0; row != null && at < 0 && i < adapter.getCount(); i++) if (row.test(adapter.getItem(i))) at = i;
                if (at < 0) throw new AssertionError("the row is not in the list");
                list.setSelection(at);
                ui.loopMainThreadUntilIdle();
            }
        });
        View list = WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("the list scrolled", list, v -> {
            ListView l = (ListView) v;
            return l.getChildCount() > 0 && !l.isLayoutRequested() && (row != null || l.getLastVisiblePosition() == l.getAdapter().getCount() - 1);
        });
    }

    /** The list's bottom row is this folder's row (the view's own tag), and it is on screen. */
    private static void assertLastRowIsFolder(String key) {
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            ListView list = (ListView) view;
            View bottom = list.getChildAt(list.getChildCount() - 1);
            assertEquals("spec 2: the list ends with the folder " + key, key, bottom.getTag(R.id.entry_key));
            assertEquals("the last row is a folder row", R.id.folder_row, bottom.getId());
        });
    }

    private static void tapSheetRow(int index) {
        View sheet = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        onView(sheetRow(index)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(click());
        ViewConditionIdlingResource.await("the sheet closed", sheet, v -> !v.isAttachedToWindow());
    }

    /** The index-th tappable row of the sheet; the grip and the title come before and are not tappable. */
    private static Matcher<View> sheetRow(int index) {
        return new TypeSafeMatcher<View>() {
            @Override protected boolean matchesSafely(View view) {
                if (!view.hasOnClickListeners() || !(view.getParent() instanceof ViewGroup) || ((View) view.getParent()).getId() != R.id.menu_sheet)
                    return false;
                ViewGroup sheet = (ViewGroup) view.getParent();
                int n = 0;
                for (int i = 0; i < sheet.getChildCount(); i++) {
                    View child = sheet.getChildAt(i);
                    if (child == view) return n == index;
                    if (child.hasOnClickListeners()) n++;
                }
                return false;
            }
            @Override public void describeTo(Description description) { description.appendText("tappable row " + index + " of the sheet"); }
        };
    }

    private static ViewInteraction inMenu(int id) {
        return onView(withId(id)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet));
    }

    private static void awaitMenuClosed(View menu) {
        ViewConditionIdlingResource.await("menu closed", menu, view -> !view.isAttachedToWindow());
        WidgetPanelKit.awaitHomeFocus();
    }

    private static void assertTextWithin(ViewInteraction target, String expected) {
        target.check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("“" + expected + "” missing from the view", WidgetPanelKit.descendants(view, TextView.class).stream()
                    .anyMatch(text -> expected.contentEquals(text.getText())));
        });
    }
}
