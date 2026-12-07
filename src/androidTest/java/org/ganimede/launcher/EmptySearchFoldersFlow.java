package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.widget.ListView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 191: the search opened by a swipe up lists every folder, by name, while the field is empty; a typed query shows only
 * its results; the A-Z list still ends with them (185). The first test (rule 25) is the user's own configuration, as
 * MagnetStartFlow has it: icons 32, no gap, names hidden, the condensed font, the Weekday clock, letters at 12; with three
 * fixture folders: "Zeta" (a favourite), "Alfa" (not one) and the Ganimede button's own pop-up, which is never listed (spec 5).
 * The rows are read from the list's adapter (what the list holds), the views by id (rule 23).
 */
@RunWith(AndroidJUnit4.class)
public final class EmptySearchFoldersFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /** The user's Home (rule 25) with the three fixture folders; each folder holds FolderLookFlow.APPS, so its pop-up lays out three entries. */
    static void userHome(GanimedeRule ganimede) {
        assertTrue(ganimede.seed().putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putString("fav", CALENDAR + "\nf:zeta")
                .putString("folder:zeta", "{\"name\":\"Zeta\",\"where\":\"fav\",\"apps\":[" + FolderLookFlow.APPS + "]}")
                .putString("folder:alfa", "{\"name\":\"Alfa\",\"apps\":[" + FolderLookFlow.APPS + "]}")
                .putString("folder:button", "{\"name\":\"Ganimede\",\"apps\":[]}").commit());
    }

    /** The list's rows, as {@link #rows(ListView)} has them. */
    static List<String> rows() {
        List<String> rows = new ArrayList<>();
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            rows.addAll(rows((ListView) view));
        });
        return rows;
    }

    /** The adapter's rows (main thread): "folder:<id>" for a folder, "app:<key>" for an app, "title:<text>" for a letter or heading, the class name for any other. */
    static List<String> rows(ListView list) {
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < list.getAdapter().getCount(); i++) {
            Object row = list.getAdapter().getItem(i);
            rows.add(row instanceof AppList.FolderRow ? "folder:" + ((AppList.FolderRow) row).id
                    : row instanceof Apps.Item ? "app:" + ((Apps.Item) row).key
                    : row instanceof String ? "title:" + row : row.getClass().getSimpleName());
        }
        return rows;
    }

    @Test
    public void theFoldersStayAtTheBottomOfTheList() {
        userHome(ganimede);
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            FolderOutsideFavouritesFlow.openFullList();
            List<String> rows = rows();
            assertEquals("spec 2: the list ends with Alfa and Zeta", List.of("folder:alfa", "folder:zeta"), rows.subList(rows.size() - 2, rows.size()));
            FolderOutsideFavouritesFlow.folderRow("f:alfa").check(matches(isDisplayed()));
            assertEquals("and the line is above them", 1, WidgetPanelKit.descendantsWithId(WidgetPanelKit.capture(R.id.app_list), R.id.folder_divider).size());
        }
    }
}
