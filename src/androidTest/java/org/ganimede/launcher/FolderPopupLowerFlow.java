package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 192: a folder's pop-up is what it was (80 % of the screen wide, centred sideways, at most 50 % tall, shorter with few
 * apps) but sits a tenth of the screen's height lower than centred between the bars, never closer than 24 dp to the navigation
 * bar. The first test (rule 25) is the user's own configuration, as MagnetStartFlow has it: icons 32, no gap, names hidden,
 * the condensed font, the Weekday clock, letters at 12; one fixture folder of nine installed apps in one column among the
 * favourites. The expected shift is worked out here, from the screen's height: H / 10, not asked of the code under test.
 * Views by id, the pop-up's bounds read from the view (rule 23).
 */
@RunWith(AndroidJUnit4.class)
public final class FolderPopupLowerFlow {
    private final float dp = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    private void userHome(String fav, String folderJson) {
        assertTrue(ganimede.seed().putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putString("fav", fav).putString("folder:nine", folderJson).commit());
    }

    private static String nineApps() {
        List<String> apps = FolderLookFlow.launcherApps(9);
        assertTrue("nine installed activities for the fixture folder", apps.size() == 9);
        String json = new org.json.JSONArray(apps).toString();
        return json.substring(1, json.length() - 1);
    }

    /** The pop-up open and at rest, as FolderLookFlow.open waits for it. */
    private static Rect openPopup() {
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened and at rest", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1 && v.getHeight() > 0);
        return WidgetPanelKit.bounds(WidgetPanelKit.capture(R.id.folder_popup));
    }

    private void assertLowerThanCentred(Rect card, String where) {
        int[] bars = FolderLookFlow.bars(); // status bar's bottom, navigation bar's top, width
        int screen = WidgetPanelKit.capture(R.id.home_screen).getRootView().getHeight();
        int usableCentre = (bars[0] + bars[1]) / 2, drop = Math.round(screen / 10f);
        assertEquals(where + ": the card's centre is a tenth of the screen (" + drop + " px) under the usable centre " + usableCentre,
                usableCentre + drop, card.centerY(), 1.5f);
        assertEquals(where + ": still 80 % of the screen wide", Math.round(0.8f * bars[2]), card.width(), 1f);
        assertEquals(where + ": still centred sideways", bars[2] / 2f, card.centerX(), 1.5f);
        assertTrue(where + ": at most 50 % of the usable height tall: " + card.height(), card.height() <= Math.round(0.5f * (bars[1] - bars[0])) + 1);
        assertTrue(where + ": the bottom is 24 dp above the navigation bar at the closest: " + card.bottom + " / " + bars[1],
                card.bottom <= bars[1] - Math.round(24 * dp) + 2);
    }

    @Test
    public void theUsersFolderOpensLower() {
        userHome("f:nine", "{\"name\":\"Nove\",\"where\":\"fav\",\"apps\":[" + nineApps() + "]}");
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            FolderLookFlow.awaitCatalogue();
            onView(withId(R.id.folder_row)).perform(click());
            assertLowerThanCentred(openPopup(), "from the Home");
        }
    }

    @Test
    public void aFolderOpenedFromTheListOpensLowerToo() {
        userHome("", "{\"name\":\"Nove\",\"apps\":[" + nineApps() + "]}"); // not a favourite: it is at the bottom of the A-Z list
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            FolderOutsideFavouritesFlow.openFullList();
            FolderOutsideFavouritesFlow.folderRow("f:nine").perform(click());
            assertLowerThanCentred(openPopup(), "from the A-Z list");
        }
    }
}
