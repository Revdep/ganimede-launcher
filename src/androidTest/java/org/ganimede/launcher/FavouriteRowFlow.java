package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 101: the favourites' row follows the icon on the home as in the Settings preview, and the touch target stays 48 dp.
 * Two favourites: the column's top and bottom on the home are those of the miniature, in thousandths of their own frames
 * (PreviewFrame), for each icon size, with the names hidden and shown.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class FavouriteRowFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final int TOLERANCE = 15; // thousandths of the frame: 1.5 %, as the shell's parity step

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();

    @After
    public void noClock() {
        Notifications.noClock();
    }

    @Test
    public void homeRowsFollowTheIconLikeThePreview() throws Exception {
        for (boolean hidden : new boolean[]{true, false})
            for (int size : hidden ? new int[]{20, 32, 56} : new int[]{20}) {
                ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", size).putInt("fav_gap", 0)
                        .putBoolean("hide_labels", hidden).commit();
                ganimede.launchHome();
                int[] home = PreviewFrame.settled(() -> PreviewFrame.home("Calendar", "Clock"));
                ganimede.openSettings();
                int[] preview = PreviewFrame.settled(PreviewFrame::preview);
                String what = "icon " + size + " dp, names " + (hidden ? "hidden" : "shown") + ": favourites top/bottom in thousandths of the frame, home "
                        + home[1] + "/" + home[3] + ", preview " + preview[1] + "/" + preview[3];
                assertTrue(what, Math.abs(home[3] - home[1] - (preview[3] - preview[1])) <= TOLERANCE);
            }
    }

    @Test
    public void aTapBetweenTwoSmallRowsOpensTheNearerOne() throws Exception {
        ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", 20).putInt("fav_gap", 0).putBoolean("hide_labels", true).commit();
        ganimede.launchHome();
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        int[] both = PreviewFrame.settled(() -> { // {Calendar's left, top, right, bottom, then Clock's}
            View w = Windows.activityWindow();
            int[] c = PreviewFrame.bounds(PreviewFrame.describedOne(w, "Calendar")), k = PreviewFrame.bounds(PreviewFrame.describedOne(w, "Clock"));
            return new int[]{c[0], c[1], c[2], c[3], k[0], k[1], k[2], k[3]};
        });
        int[][] rows = {java.util.Arrays.copyOfRange(both, 0, 4), java.util.Arrays.copyOfRange(both, 4, 8)};
        float dp = Windows.onMain(() -> Windows.activityWindow().getResources().getDisplayMetrics().density);
        float x = rows[1][0] + 12 * dp;
        finger.tap(x, (rows[0][3] + rows[1][1]) / 2f + 2); // just on the Clock side of the line between the rows
        opens("deskclock", "the line between the rows, nearer the Clock one");
        ganimede.launchHome();
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        finger.tap(x, (rows[1][1] + rows[1][3]) / 2f + 20 * dp); // 20 dp under the Clock row's centre: inside its 48 dp target, under a 22 dp row
        opens("deskclock", "20 dp under the centre of the Clock row");
    }

    /** Review of b15: the spacing adds room around the row's content always (FavouriteRow.rowHeightDp), names shown or not, on the home and in the preview. */
    @Test
    public void spacingGrowsTheRowsWithNamesShown() throws Exception {
        int[][] height = new int[2][2]; // [gap 0, gap 4][home, preview]: the two rows' height, in thousandths of the frame
        float[] screen = new float[2]; // the home's size in dp
        for (int g = 0; g < 2; g++) {
            ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", 20).putInt("fav_gap", 4 * g).putBoolean("hide_labels", false).commit();
            ganimede.launchHome();
            int[] home = PreviewFrame.settled(() -> PreviewFrame.home("Calendar", "Clock"));
            screen[1] = Windows.onMain(() -> Windows.activityWindow().getHeight() / Windows.activityWindow().getResources().getDisplayMetrics().density);
            ganimede.openSettings();
            int[] preview = PreviewFrame.settled(PreviewFrame::preview);
            height[g] = new int[]{home[3] - home[1], preview[3] - preview[1]};
        }
        float want = 2 * 2 * 4 * 1000 / screen[1]; // two rows, 4 dp more above and below each, in thousandths of the screen
        for (int w = 0; w < 2; w++)
            assertTrue((w == 0 ? "home" : "preview") + ": gap 0 -> 4 dp should add " + want + " thousandths to the two rows, they went from "
                    + height[0][w] + " to " + height[1][w], height[1][w] - height[0][w] >= want - 1.5f);
    }

    private static void opens(String app, String where) {
        Shell.until(() -> "a tap on " + where + " did not open " + app, () -> Shell.run("dumpsys activity activities").matches("(?s).*topResumedActivity=[^\n]*" + app + ".*"));
    }
}
