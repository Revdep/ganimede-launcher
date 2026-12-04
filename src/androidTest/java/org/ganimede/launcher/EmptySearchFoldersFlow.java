package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.ListView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Issue 191: the search opened by a swipe up lists every folder, by name, while the field is empty; a typed query shows only
 * its results; the A-Z list still ends with them (185). The first test (rule 25) is the user's own configuration, as
 * MagnetStartFlow has it: icons 32, no gap, names hidden, the condensed font, the Weekday clock, letters at 12; with three
 * fixture folders: "Zeta" (a favourite), "Alfa" (not one) and the Ganimede button's own pop-up, which is never listed (spec 5).
 * The rows are read from the list's adapter (what the list holds), the views by id (rule 23).
 */
@RunWith(AndroidJUnit4.class)
public final class EmptySearchFoldersFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock",
            CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    private void userHome() {
        assertTrue(ganimede.seed().putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putString("fav", CALENDAR + "\nf:zeta")
                .putString("folder:zeta", "{\"name\":\"Zeta\",\"where\":\"fav\",\"apps\":[\"" + CLOCK + "\"]}")
                .putString("folder:alfa", "{\"name\":\"Alfa\",\"apps\":[\"" + CONTACTS + "\"]}")
                .putString("folder:button", "{\"name\":\"Ganimede\",\"apps\":[]}").commit());
    }

    /** The swipe up on the Home: the search opens with its keyboard, as AlphabetSearchFlow waits for it. */
    private static void openSearch() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_screen)).perform(swipeUp());
        SearchDefectFlow.ime(WidgetPanelKit.capture(R.id.app_search), true);
    }

    /** The list's rows, as "folder:<id>" for a folder and the row's class name for any other. */
    private static List<String> rows() {
        List<String> rows = new ArrayList<>();
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            ListView list = (ListView) view;
            for (int i = 0; i < list.getAdapter().getCount(); i++) {
                Object row = list.getAdapter().getItem(i);
                rows.add(row instanceof AppList.FolderRow ? "folder:" + ((AppList.FolderRow) row).id : row.getClass().getSimpleName());
            }
        });
        return rows;
    }

    private static void awaitRows(String what, Predicate<List<String>> wanted) {
        View list = WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await(what, list, v -> wanted.test(rows()));
    }

    @Test
    public void swipeUpShowsEveryFolderByName() {
        userHome();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openSearch();
            awaitRows("the folders listed", r -> !r.isEmpty());
            assertEquals("spec 1, 3, 5, 6: Alfa then Zeta and nothing else (no app, no letter, no line, not the button's)",
                    List.of("folder:alfa", "folder:zeta"), rows());
            onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
            assertTrue("the rows are the folders' views", WidgetPanelKit.descendantsWithId(WidgetPanelKit.capture(R.id.app_list), R.id.folder_row).size() == 2);
            assertTrue("no line", WidgetPanelKit.descendantsWithId(WidgetPanelKit.capture(R.id.app_list), R.id.folder_divider).isEmpty());
        }
    }

    @Test
    public void typingHidesTheFolders() {
        userHome();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openSearch();
            awaitRows("the folders listed", r -> r.contains("folder:alfa"));
            onView(withId(R.id.app_search)).perform(replaceText("a"), closeSoftKeyboard());
            awaitRows("the results of the query", r -> !r.isEmpty() && !r.contains("folder:alfa"));
            assertFalse("spec 4: no folder among the results", rows().contains("folder:zeta"));
        }
    }

    @Test
    public void clearingTheTextBringsTheFoldersBack() {
        userHome();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openSearch();
            onView(withId(R.id.app_search)).perform(replaceText("a"));
            awaitRows("the results of the query", r -> !r.isEmpty() && !r.contains("folder:alfa"));
            onView(withId(R.id.app_search)).perform(replaceText(""));
            awaitRows("the folders back", r -> r.equals(List.of("folder:alfa", "folder:zeta")));
        }
    }

    @Test
    public void theFoldersStayAtTheBottomOfTheList() {
        userHome();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            FolderOutsideFavouritesFlow.openFullList();
            List<String> rows = rows();
            assertEquals("spec 2: the list ends with Alfa and Zeta", List.of("folder:alfa", "folder:zeta"), rows.subList(rows.size() - 2, rows.size()));
            FolderOutsideFavouritesFlow.folderRow("f:alfa").check(matches(isDisplayed()));
            assertEquals("and the line is above them", 1, WidgetPanelKit.descendantsWithId(WidgetPanelKit.capture(R.id.app_list), R.id.folder_divider).size());
        }
    }
}
