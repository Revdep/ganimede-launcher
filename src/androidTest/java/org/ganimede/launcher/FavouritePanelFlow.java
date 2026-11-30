package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Review of b15: the favourites panel keeps its chosen height and scrolls (HomeScreen: favScroll). Rows past it are not drawn
 * outside it, and a touch outside it opens nothing, even on a row scrolled half or almost entirely out of it.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class FavouritePanelFlow {
    private static final String FAV = String.join("\n",
            "com.google.android.calendar/com.android.calendar.AllInOneActivity", "com.google.android.deskclock/com.android.deskclock.DeskClock",
            "com.google.android.contacts/com.android.contacts.activities.PeopleActivity", "com.android.camera2/com.android.camera.CameraLauncher",
            "com.android.chrome/com.google.android.apps.chrome.Main", "com.android.vending/.AssetBrowserActivity",
            "com.google.android.apps.docs/.app.NewMainProxyActivity", "com.google.android.apps.maps/com.google.android.maps.MapsActivity",
            "com.google.android.apps.messaging/.ui.ConversationListActivity", "com.google.android.apps.photos/.home.HomeActivity",
            "com.google.android.apps.youtube.music/.activities.MusicActivity", "com.google.android.dialer/.extensions.GoogleDialtactsActivity");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();

    /** The favourites in a panel of `share` % of the screen, too small for them: it scrolls. */
    private void home(int icon, int share) throws InterruptedException {
        ganimede.seed().putString("fav", FAV).putInt("icon_size", icon).putInt("fav_gap", 0).putBoolean("hide_labels", true).putInt("list_apps_h", share).commit();
        ganimede.launchHome();
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        PreviewFrame.settled(() -> PreviewFrame.bounds(PreviewFrame.describedOne(Windows.activityWindow(), "Calendar")));
    }

    /** Main thread: the scrolling panel, two levels above a row (row, column, panel). */
    private static ViewGroup panel() {
        return (ViewGroup) PreviewFrame.describedOne(Windows.activityWindow(), "Calendar").getParent().getParent();
    }

    private static ViewGroup column() {
        return (ViewGroup) panel().getChildAt(0);
    }

    @Test
    public void noFavouriteIsDrawnOutsideThePanel() throws Exception {
        home(56, 20);
        for (int scroll : new int[]{0, 1, 2}) { // top, a row and a half down, the end
            String where = scroll == 0 ? "at the top" : scroll == 1 ? "scrolled a row and a half" : "scrolled to the end";
            int changed = Windows.onMain(() -> {
                ViewGroup p = panel();
                p.scrollTo(0, scroll == 0 ? 0 : scroll == 1 ? column().getChildAt(1).getTop() + column().getChildAt(1).getHeight() / 2 : column().getHeight() - p.getHeight());
                return drawnOutside(p);
            });
            assertEquals("pixels drawn outside the panel by the favourites, " + where, 0, changed);
        }
    }

    @Test
    public void aTapJustOutsideThePanelOpensNothingOnARowHalfOutOfIt() throws Exception {
        home(56, 20);
        float[] at = Windows.onMain(() -> { // row 3 straddles the panel's top edge, its upper half outside
            ViewGroup p = panel();
            View row = column().getChildAt(3);
            p.scrollTo(0, row.getTop() + row.getHeight() / 2);
            int[] pa = new int[2], ra = new int[2];
            p.getLocationOnScreen(pa);
            row.getLocationOnScreen(ra);
            return new float[]{ra[0] + row.getWidth() / 2f, pa[1] - 6 * p.getResources().getDisplayMetrics().density};
        });
        opensNothing(at[0], at[1], "6 dp above the panel, over a row half scrolled out of it");
    }

    @Test
    public void aRowScrolledAlmostOutHasNoTouchTargetOutsideThePanel() throws Exception {
        home(20, 10); // rows of 22 dp: the 48 dp target of a row reaches 13 dp past it
        float[] at = Windows.onMain(() -> { // the last row has one pixel left inside the panel's bottom edge
            ViewGroup p = panel();
            View row = column().getChildAt(column().getChildCount() - 1);
            p.scrollTo(0, row.getTop() - p.getHeight() + 1);
            int[] pa = new int[2], ra = new int[2];
            p.getLocationOnScreen(pa);
            row.getLocationOnScreen(ra);
            return new float[]{ra[0] + row.getWidth() / 2f, pa[1] + p.getHeight() + 20 * p.getResources().getDisplayMetrics().density};
        });
        opensNothing(at[0], at[1], "20 dp under the panel, next to a row with one pixel in it");
    }

    private void opensNothing(float x, float y, String where) {
        Shell.run("logcat -c");
        finger.tap(x, y);
        Shell.run("log -t TapBarrier done"); // the log is in arrival order: once this line is read, a START the tap caused is before it
        Shell.until(() -> "the log never showed the barrier", () -> Shell.run("logcat -d -s TapBarrier:I").contains("done"));
        String started = Shell.run("logcat -d -s ActivityTaskManager:I");
        assertTrue("a tap " + where + " started an app: " + started, !started.contains("START u0"));
    }

    /** Main thread: how many pixels outside the panel's bounds differ between the window drawn as it is and drawn without the panel. */
    private static int drawnOutside(View panel) {
        View root = panel.getRootView();
        Bitmap with = draw(root);
        panel.setVisibility(View.INVISIBLE);
        Bitmap without = draw(root);
        panel.setVisibility(View.VISIBLE);
        int[] at = new int[2];
        panel.getLocationInWindow(at);
        int changed = 0;
        for (int y = 0; y < with.getHeight(); y++)
            for (int x = 0; x < with.getWidth(); x++) {
                boolean inside = x >= at[0] && x < at[0] + panel.getWidth() && y >= at[1] && y < at[1] + panel.getHeight();
                if (!inside && with.getPixel(x, y) != without.getPixel(x, y)) changed++;
            }
        return changed;
    }

    private static Bitmap draw(View root) {
        Bitmap b = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        return b;
    }
}
