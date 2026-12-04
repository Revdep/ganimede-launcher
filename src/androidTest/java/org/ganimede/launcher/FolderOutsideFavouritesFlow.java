package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.DataInteraction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 185, the checks that need Android (the rest is in core: SearchTest, FavouritesTest, ColorsTest). They start from the
 * user's own configuration (rule 25), as MagnetStartFlow has it: icons 32, no gap, names hidden, the condensed font, the Weekday
 * clock, letters at 12; the favourites are the fixture's apps and one fixture folder saved as an older build did ("where":
 * "fav", "f:fix" in "fav"), holding one fixture app.
 * The A-Z list is opened as SearchDefectFlow.accessibleActionOpensFullListAndLaunchesANonFavourite does (the Home's
 * action_all_apps accessibility action, then the IME gone: a swipe up opens the empty search, not the list) and its rows are
 * reached with onData(...).inAdapterView(app_list). Views by id (rule 23); the only text read is the favourite row of the menu,
 * which the criteria name.
 */
@RunWith(AndroidJUnit4.class)
public final class FolderOutsideFavouritesFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String FOLDER = "f:fix";
    private static final String FOLDER_JSON = "{\"name\":\"Fixture\",\"where\":\"fav\",\"apps\":[\"" + CLOCK + "\"]}";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /** The user's non-layout settings, the fixture apps as favourites and the fixture folder (null: none). */
    private void userHome(String fav, String folderJson) {
        SharedPreferences.Editor seed = ganimede.seed();
        if (folderJson != null) seed.putString("folder:fix", folderJson);
        assertTrue(seed.putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putString("fav", fav).commit());
    }

    /** Spec 1, 4, 5, 2, 11: the folder's menu toggles it in "fav" and never deletes it; outside, it ends the list after the line. */
    @Test
    public void aFolderLeavesAndJoinsTheFavouritesAndStaysAtTheBottomAfterTheLine() throws Exception {
        userHome(CALENDAR + "\n" + FOLDER, FOLDER_JSON);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(inFavourites(R.id.folder_row, FOLDER)).perform(longClick());
            View menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            assertTextWithin(inMenu(R.id.menu_favourite), "Rimuovi dai preferiti");
            inMenu(R.id.menu_favourite).perform(click());
            awaitMenuClosed(menu);
            ganimede.awaitPref("fav", "no folder among the favourites", v -> v != null && !v.toString().contains(FOLDER));
            assertTrue("spec 5: removing it from the favourites does not delete it", ganimede.prefs().contains("folder:fix"));

            openFullList();
            folderRow(FOLDER).check(matches(isDisplayed()));
            assertFolderEndsTheListAfterTheLine(FOLDER);

            folderRow(FOLDER).perform(longClick());
            View listMenu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            assertTextWithin(inMenu(R.id.menu_favourite), "Aggiungi ai preferiti");
            inMenu(R.id.menu_favourite).perform(click());
            awaitMenuClosed(listMenu);
            ganimede.awaitPref("fav", "the folder among the favourites", v -> v != null && v.toString().contains(FOLDER));
            assertTrue("spec 5: nor does adding it", ganimede.prefs().contains("folder:fix"));
        }
    }

    /** Spec 6: a folder made from the A-Z list is not a favourite, even for an app that is. */
    @Test
    public void aFolderMadeFromTheListIsNotAFavourite() throws Exception {
        userHome(CALENDAR + "\n" + CLOCK, null);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openFullList();
            app(CALENDAR).perform(longClick());
            createFolderFromTheOpenMenu("Newone");

            String id = onlyFolderId();
            for (String entry : ganimede.prefs().getString("fav", "").split("\n"))
                assertFalse("a folder made from the list is not in the favourites: " + entry, entry.equals("f:" + id));
            folderRow("f:" + id).check(matches(isDisplayed())); // it is in the list, though
        }
    }

    /** Spec 6, 6b: the same menu on a favourites' row makes a favourite. */
    @Test
    public void aFolderMadeFromAFavouriteRowIsAFavourite() throws Exception {
        userHome(CALENDAR + "\n" + CLOCK, null);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(inFavourites(R.id.favourite_row, CALENDAR)).perform(longClick());
            createFolderFromTheOpenMenu("Newone");

            String id = onlyFolderId();
            ganimede.awaitPref("fav", "the new folder among the favourites", v -> v != null && v.toString().contains("f:" + id));
        }
    }

    /** Spec 3: the app inside the folder has its own row in the list. */
    @Test
    public void anAppInAFolderStaysInTheList() throws Exception {
        userHome(CALENDAR + "\n" + FOLDER, FOLDER_JSON);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openFullList();
            app(CLOCK).check(matches(isDisplayed()));
        }
    }

    /** The line before the folders is no row to tap and no node for TalkBack, read from the list and the line's view. */
    @Test
    public void theLineBeforeTheFoldersIsNeitherEnabledNorImportantForAccessibility() throws Exception {
        userHome(CALENDAR, "{\"name\":\"Fixture\",\"apps\":[\"" + CLOCK + "\"]}");
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openFullList();
            folderRow(FOLDER).check(matches(isDisplayed()));
            onView(withId(R.id.app_list)).check((view, missing) -> {
                if (missing != null) throw missing;
                ListView list = (ListView) view;
                View line = line(list);
                assertFalse("the line is not important for accessibility", line.isImportantForAccessibility());
                assertFalse("the line is not an enabled row", list.getAdapter().isEnabled(list.getPositionForView(line)));
                assertFalse("not all rows are enabled", list.getAdapter().areAllItemsEnabled());
            });
        }
    }

    /**
     * Spec 11 (changed 4 Dec): a short dash, no wider than a section letter and starting where the letters' text starts, in a row
     * as tall as a letter's. The letter rows carry the id section_letter (asked of the dev: AppList sets it on its TextViews).
     */
    @Test
    public void theDashIsAsWideAsALetterAndStartsWhereTheLettersDo() throws Exception {
        userHome(CALENDAR, "{\"name\":\"Fixture\",\"apps\":[\"" + CLOCK + "\"]}");
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openFullList();
            folderRow(FOLDER).check(matches(isDisplayed()));
            int letterId = WidgetPanelKit.idNamed("section_letter");
            assertTrue("declare section_letter in main res/values/ids.xml and set it on the letter rows", letterId != 0);
            onView(withId(R.id.app_list)).check((view, missing) -> {
                if (missing != null) throw missing;
                ListView list = (ListView) view;
                View dash = line(list);
                List<TextView> letters = WidgetPanelKit.descendantsWithId(list, letterId);
                assertFalse("a section letter is on screen above the folders", letters.isEmpty());
                TextView letter = letters.get(letters.size() - 1);
                float textWidth = letter.getPaint().measureText(letter.getText().toString());
                int textLeft = WidgetPanelKit.bounds(letter).left + letter.getPaddingStart();
                String what = "dash " + WidgetPanelKit.bounds(dash) + ", letter " + WidgetPanelKit.bounds(letter) + " text from " + textLeft + " width " + textWidth;
                assertTrue("the dash has a width: " + what, dash.getWidth() > 0);
                assertTrue("the dash is no wider than a letter (1 px for rounding): " + what, dash.getWidth() <= Math.ceil(textWidth) + 1);
                assertEquals("the dash starts where the letters' text starts: " + what, textLeft, WidgetPanelKit.bounds(dash).left, 1);
                assertEquals("the dash's row is as tall as a letter's", rowOf(list, letter).getHeight(), rowOf(list, dash).getHeight(), 1);
            });
        }
    }

    private static View rowOf(ListView list, View inside) {
        View row = inside;
        while (row.getParent() != list) row = (View) row.getParent();
        return row;
    }

    // ---- the A-Z list

    /** As SearchDefectFlow opens the full list: the Home's accessibility action, then no keyboard, then the list laid out. */
    private static void openFullList() {
        WidgetPanelKit.awaitHomeFocus();
        int action = WidgetPanelKit.idNamed("action_all_apps");
        assertTrue("declare action_all_apps in main res/values/ids.xml", action != 0);
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(action));
        SearchDefectFlow.ime(WidgetPanelKit.capture(R.id.app_list_screen), false);
        ViewConditionIdlingResource.await("the full list laid out", WidgetPanelKit.capture(R.id.app_list), v ->
                v.isShown() && v.getHeight() > 0 && !v.isLayoutRequested() && ((ListView) v).getChildCount() > 0);
    }

    private static DataInteraction inList(Matcher<Object> row) {
        return onData(row).inAdapterView(withId(R.id.app_list));
    }

    private static DataInteraction app(String key) {
        return inList(new TypeSafeMatcher<Object>() {
            @Override protected boolean matchesSafely(Object item) { return item instanceof Apps.Item && ((Apps.Item) item).key.equals(key); }
            @Override public void describeTo(Description d) { d.appendText("the app row " + key); }
        });
    }

    /** The row of the folder with this entry key ("f:<id>"). */
    private static DataInteraction folderRow(String key) {
        return inList(new TypeSafeMatcher<Object>() {
            @Override protected boolean matchesSafely(Object item) { return item instanceof AppList.FolderRow && ("f:" + ((AppList.FolderRow) item).id).equals(key); }
            @Override public void describeTo(Description d) { d.appendText("the folder row " + key); }
        });
    }

    private static View line(ListView list) {
        List<View> lines = WidgetPanelKit.descendantsWithId(list, R.id.folder_divider);
        assertEquals("one line before the folders", 1, lines.size());
        return lines.get(0);
    }

    /** The folder is the list's last row, and the line is the row just above it (bounds read from the views). */
    private static void assertFolderEndsTheListAfterTheLine(String key) {
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            ListView list = (ListView) view;
            View folder = WidgetPanelKit.entryIn(list, R.id.folder_row, key), line = line(list);
            assertNotNull("the folder row is shown", folder);
            assertEquals("spec 2: the folder is the last row", list.getAdapter().getCount() - 1, list.getPositionForView(folder));
            assertEquals("spec 11: the line is the row before it", list.getPositionForView(folder) - 1, list.getPositionForView(line));
            assertTrue("the line is above the folder row: " + WidgetPanelKit.bounds(line) + " / " + WidgetPanelKit.bounds(folder),
                    WidgetPanelKit.bounds(line).bottom <= WidgetPanelKit.bounds(folder).top);
        });
    }

    // ---- the flow of "Add to pop-up folder…" → "New folder" → a name → "Later"

    private void createFolderFromTheOpenMenu(String name) {
        tapSheetRow(R.id.menu_add_to_folder);
        tapSheetRow(R.id.menu_new_folder);
        WidgetPanelKit.inFocusedDialog(R.id.ask_positive);
        onView(withId(R.id.ask_input)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(replaceText(name), closeSoftKeyboard());
        View create = WidgetPanelKit.captureInDialog(R.id.ask_positive);
        WidgetPanelKit.inFocusedDialog(R.id.ask_positive).perform(click());
        ViewConditionIdlingResource.await("the name dialog closed", create, v -> !v.isAttachedToWindow());
        View later = WidgetPanelKit.captureInDialog(R.id.ask_negative); // "Add apps to this folder now?"
        WidgetPanelKit.inFocusedDialog(R.id.ask_negative).perform(click());
        ViewConditionIdlingResource.await("the question closed", later, v -> !v.isAttachedToWindow());
        WidgetPanelKit.awaitSheet(R.id.folder_popup); // "Later" opens the folder
        WidgetPanelKit.backFromDialog(R.id.folder_popup, WidgetPanelKit.capture(R.id.home_screen));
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

    // ---- menus

    private static Matcher<View> inFavourites(int id, String key) {
        return allOf(WidgetPanelKit.entry(id, key), isDescendantOfA(withId(R.id.home_favourites_panel)));
    }

    private static void tapSheetRow(int id) {
        View sheet = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        inMenu(id).perform(click());
        ViewConditionIdlingResource.await("the sheet closed", sheet, v -> !v.isAttachedToWindow());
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
