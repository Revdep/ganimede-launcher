package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** The favourites panel clips drawing and touch targets at each of its scroll positions. */
@RunWith(AndroidJUnit4.class)
public final class FavouritePanelFlow {
    private static final String FAV = String.join("\n",
            "com.google.android.calendar/com.android.calendar.AllInOneActivity", "com.google.android.deskclock/com.android.deskclock.DeskClock",
            "com.google.android.contacts/com.android.contacts.activities.PeopleActivity", "com.android.camera2/com.android.camera.CameraLauncher",
            "com.android.chrome/com.google.android.apps.chrome.Main", "com.android.vending/.AssetBrowserActivity",
            "com.google.android.apps.docs/.app.NewMainProxyActivity", "com.google.android.apps.maps/com.google.android.maps.MapsActivity",
            "com.google.android.apps.messaging/.ui.ConversationListActivity", "com.google.android.apps.photos/.home.HomeActivity",
            "com.google.android.apps.youtube.music/.activities.MusicActivity", "com.google.android.dialer/.extensions.GoogleDialtactsActivity");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View panel;

    @After public void closeHome() {
        if (scenario != null) scenario.close();
    }

    /** The favourites in a panel of {@code share}% of the screen, too small for them: it scrolls. */
    private void home(int icon, int share) {
        assertTrue(ganimede.seed().putString("fav", FAV).putInt("icon_size", icon).putInt("fav_gap", 0)
                .putBoolean("hide_labels", true).putInt("list_apps_h", share).commit());
        scenario = WidgetPanelKit.launchHome();
        panel = WidgetPanelKit.capture(R.id.home_favourites_panel);
        ViewConditionIdlingResource.await("favourites panel laid out", panel, view -> {
            View favourites = view.findViewById(R.id.home_favourites);
            return view.hasWindowFocus() && view.isLaidOut() && view.getWidth() > 0 && view.getHeight() > 0
                    && favourites instanceof ViewGroup && ((ViewGroup) favourites).getChildCount() == 12;
        });
    }

    @Test
    public void noFavouriteIsDrawnOutsideThePanel() {
        home(56, 20);
        for (int scroll : new int[]{0, 1, 2}) {
            String where = scroll == 0 ? "at the top" : scroll == 1 ? "scrolled a row and a half" : "scrolled to the end";
            int[] changed = new int[1];
            onView(withId(R.id.home_favourites_panel)).perform(inspectOutside(scroll, changed));
            assertEquals("pixels drawn outside the panel by the favourites, " + where, 0, changed[0]);
        }
    }

    @Test
    public void aTapJustOutsideThePanelOpensNothingOnARowHalfOutOfIt() {
        home(56, 20);
        float[] at = new float[2];
        onView(withId(R.id.home_favourites_panel)).perform(placeRowOutside(false, at));
        opensNothing(at, "6 dp above the panel, over a row half scrolled out of it");
    }

    @Test
    public void aRowScrolledAlmostOutHasNoTouchTargetOutsideThePanel() {
        home(20, 10);
        float[] at = new float[2];
        onView(withId(R.id.home_favourites_panel)).perform(placeRowOutside(true, at));
        opensNothing(at, "20 dp under the panel, next to a row with one pixel in it");
    }

    private void opensNothing(float[] at, String where) {
        onView(withId(R.id.home_screen)).perform(clickAt(at[0], at[1]));
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        device.waitForIdle(1_000);
        assertEquals("a tap " + where + " opened another app", GanimedeRule.PKG, device.getCurrentPackageName());
        ViewConditionIdlingResource.await("Home stayed focused after a clipped-row tap", panel,
                view -> view.isAttachedToWindow() && view.hasWindowFocus());
        onView(withId(R.id.home_screen)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("a tap " + where + " left the Home", view.isShown() && view.hasWindowFocus());
        });
    }

    private static ViewAction inspectOutside(int scroll, int[] changed) {
        return action("inspect favourites clipping", (ui, view) -> {
            ViewGroup column = view.findViewById(R.id.home_favourites);
            int y = scroll == 0 ? 0 : scroll == 1
                    ? column.getChildAt(1).getTop() + column.getChildAt(1).getHeight() / 2
                    : column.getHeight() - view.getHeight();
            view.scrollTo(0, y);
            ui.loopMainThreadUntilIdle();
            changed[0] = drawnOutside(view);
        });
    }

    private static ViewAction placeRowOutside(boolean last, float[] at) {
        return action("scroll a favourite row across the panel edge", (ui, view) -> {
            ViewGroup column = view.findViewById(R.id.home_favourites);
            View row = column.getChildAt(last ? column.getChildCount() - 1 : 3);
            view.scrollTo(0, last ? row.getTop() - view.getHeight() + 1 : row.getTop() + row.getHeight() / 2);
            ui.loopMainThreadUntilIdle();
            int[] pa = new int[2], ra = new int[2];
            view.getLocationOnScreen(pa);
            row.getLocationOnScreen(ra);
            float dp = view.getResources().getDisplayMetrics().density;
            at[0] = ra[0] + row.getWidth() / 2f;
            at[1] = last ? pa[1] + view.getHeight() + 20 * dp : pa[1] - 6 * dp;
        });
    }

    private static ViewAction clickAt(float x, float y) {
        return action("tap the requested point on Home", (ui, view) -> {
            float[] point = {x, y};
            MotionEvent down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
            assertTrue("Espresso injected the tap", MotionEvents.sendUp(ui, down, point));
            down.recycle();
        });
    }

    private interface Action { void perform(UiController ui, View view); }

    private static ViewAction action(String description, Action action) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return description; }
            @Override public void perform(UiController ui, View view) { action.perform(ui, view); }
        };
    }

    /** Colours are read from view rendering, never from a screenshot of the display. */
    private static int drawnOutside(View panel) {
        View root = panel.getRootView();
        Bitmap with = draw(root);
        panel.setVisibility(View.INVISIBLE);
        Bitmap without;
        try {
            without = draw(root);
        } finally {
            panel.setVisibility(View.VISIBLE);
        }
        int[] at = new int[2];
        panel.getLocationInWindow(at);
        int changed = 0;
        for (int y = 0; y < with.getHeight(); y++)
            for (int x = 0; x < with.getWidth(); x++) {
                boolean inside = x >= at[0] && x < at[0] + panel.getWidth()
                        && y >= at[1] && y < at[1] + panel.getHeight();
                if (!inside && with.getPixel(x, y) != without.getPixel(x, y)) changed++;
            }
        return changed;
    }

    private static Bitmap draw(View root) {
        Bitmap bitmap = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        return bitmap;
    }
}
