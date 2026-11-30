package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.EditText;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 102: the alphabet's gesture zone is 58 dp from the physical edge on both sides, in both hands, and the favourites never
 * enter either zone (the rule itself, with its boundaries (a drag from 70 dp is not the alphabet's), is core's GesturesTest; here the real touches and the real rows).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class AlphabetZonesFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);

    @Test
    public void oppositeEdgeScrollsFrom50Dp() throws Exception {
        for (boolean left : new boolean[]{false, true}) {
            ganimede.seed().putBoolean("left_handed", left).commit();
            ganimede.launchHome();
            Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
            float dp = Windows.onMain(() -> Windows.activityWindow().getResources().getDisplayMetrics().density);
            float w = Windows.onMain(() -> (float) Windows.activityWindow().getWidth()), h = Windows.onMain(() -> (float) Windows.activityWindow().getHeight());
            String side = left ? "right (left-handed)" : "left";
            finger.swipe(edge(50 * dp, w, left), h / 2, edge(50 * dp, w, left), h * 0.8f, 500);
            Windows.until(() -> "a drag down from 50 dp at the opposite " + side + " edge did not scroll the alphabet (no app list)", AlphabetZonesFlow::listOpen);
        }
    }

    @Test
    public void appBlockOutsideBothZones() throws Exception {
        for (boolean left : new boolean[]{false, true})
            for (int stored : new int[]{4, 40}) {
                ganimede.seed().putBoolean("left_handed", left).putInt("apps_offset", stored).putString("fav", CALENDAR).commit();
                ganimede.launchHome();
                int[] row = PreviewFrame.settled(() -> PreviewFrame.bounds(PreviewFrame.describedOne(Windows.activityWindow(), "Calendar")));
                float dp = Windows.onMain(() -> Windows.activityWindow().getResources().getDisplayMetrics().density);
                int w = Windows.onMain(() -> Windows.activityWindow().getWidth());
                String what = (left ? "left-handed" : "right-handed") + ", apps_offset " + stored + ": the favourites span " + row[0] / dp + ".." + row[2] / dp
                        + " dp of " + w / dp + ", the zones are 0..58 and " + (w / dp - 58) + "..";
                assertTrue(what, row[0] >= 58 * dp - 1 && row[2] <= w - 58 * dp + 1);
            }
    }

    @Test
    public void previewDrawsTheFavouritesWhereTheHomeDoes() throws Exception {
        ganimede.seed().putInt("apps_offset", 4).putString("fav", CALENDAR).commit(); // a legacy offset, inside the zone
        ganimede.launchHome();
        int[] home = PreviewFrame.settled(() -> PreviewFrame.home("Calendar", "Calendar"));
        ganimede.openSettings();
        int[] preview = PreviewFrame.settled(PreviewFrame::preview);
        float want = Windows.onMain(() -> 58 * Windows.activityWindow().getResources().getDisplayMetrics().density * 1000 / Windows.activityWindow().getWidth());
        assertTrue("favourites start in thousandths of their frame: home " + home[0] + ", preview " + preview[0] + ", expected 58 dp = " + want,
                Math.abs(home[0] - want) <= 8 && Math.abs(preview[0] - want) <= 8);
    }

    @Test
    public void backFromTheExtremeOppositeEdgeClosesTheMenu() throws Exception {
        for (boolean left : new boolean[]{false, true}) {
            ganimede.seed().putBoolean("left_handed", left).commit();
            ganimede.launchHome();
            Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
            float w = Windows.onMain(() -> (float) Windows.activityWindow().getWidth()), h = Windows.onMain(() -> (float) Windows.activityWindow().getHeight());
            home.press(home.emptySpot(), "Impostazioni Ganimede");
            float x = left ? w - 2 : 2, to = left ? w - 200 : 200; // the system Back swipe, from the edge opposite the letters
            finger.swipe(x, h / 2, to, h / 2, 250);
            Windows.until(() -> "Back from the extreme opposite edge (left-handed " + left + ") did not close the menu", () -> Windows.popupWith("Impostazioni Ganimede") == null);
        }
    }

    /** The x that is dp from the edge opposite the letters. */
    private static float edge(float fromEdge, float width, boolean leftHanded) {
        return leftHanded ? width - fromEdge : fromEdge;
    }

    /** Main thread: the app list's search field is shown. */
    private static boolean listOpen() {
        View w = Windows.activityWindow();
        return w != null && !Windows.all(w, v -> v instanceof EditText && ((EditText) v).getHint() != null
                && ((EditText) v).getHint().toString().startsWith("Cerca app")).isEmpty();
    }
}
