package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.Bricks;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** Issue 176: real notification badges fit every clipping ancestor and leave neighbouring icons clear. */
@RunWith(AndroidJUnit4.class)
public final class BadgeClippingFlow {
    private static final String FIRST = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
    private static final String SECOND = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Mono";

    private static final String QUOTA_LISTENER = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Post\\$BadgeListener";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;
    private boolean rtl;
    private int iconDp;

    @After public void clean() {
        Notifications.fixture("--ez cancelAll true");
        Shell.run("cmd notification disallow_listener " + QUOTA_LISTENER);
        if (home != null) home.close();
    }

    // Home favourites: every slider size we care about (min, 32 where the user saw the clip, a middle one, max), with names and the default
    // spacing, with names and no spacing, and with the names hidden.
    @Test public void homeAt20() { homeBadges(Bricks.ICON_MIN, false, 8); }
    @Test public void homeAt32() { homeBadges(32, false, 8); }
    @Test public void homeAt44() { homeBadges(44, false, 8); }
    @Test public void homeAt80() { homeBadges(Bricks.ICON_MAX, false, 8); }
    @Test public void homeAt20NoSpacing() { homeBadges(Bricks.ICON_MIN, false, 0); }
    @Test public void homeAt32NoSpacing() { homeBadges(32, false, 0); }
    @Test public void homeAt44NoSpacing() { homeBadges(44, false, 0); }
    @Test public void homeAt80NoSpacing() { homeBadges(Bricks.ICON_MAX, false, 0); }
    @Test public void homeAt20NoNames() { homeBadges(Bricks.ICON_MIN, true, 0); }
    @Test public void homeAt32NoNames() { homeBadges(32, true, 0); }
    @Test public void homeAt44NoNames() { homeBadges(44, true, 0); }
    @Test public void homeAt80NoNames() { homeBadges(Bricks.ICON_MAX, true, 0); }
    @Test public void folderListAt20() { folderBadges(Bricks.ICON_MIN, 1); }
    @Test public void folderListAt32() { folderBadges(32, 1); }
    @Test public void folderListAt44() { folderBadges(44, 1); }
    @Test public void folderListAt80() { folderBadges(Bricks.ICON_MAX, 1); }
    @Test public void folderGridAt20() { folderBadges(Bricks.ICON_MIN, 2); }
    @Test public void folderGridAt32() { folderBadges(32, 2); }
    @Test public void folderGridAt44() { folderBadges(44, 2); }
    @Test public void folderGridAt80() { folderBadges(Bricks.ICON_MAX, 2); }
    @Test public void appListAt20() { appListBadges(Bricks.ICON_MIN); }
    @Test public void appListAt32() { appListBadges(32); }
    @Test public void appListAt44() { appListBadges(44); }
    @Test public void appListAt80() { appListBadges(Bricks.ICON_MAX); }
    @Test public void previewAt20() { previewBadges(Bricks.ICON_MIN); }
    @Test public void previewAt32() { previewBadges(32); }
    @Test public void previewAt44() { previewBadges(44); }
    @Test public void previewAt80() { previewBadges(Bricks.ICON_MAX); }
    // Right-to-left: the badge sits on the top-start corner (mirrored) and is whole.
    @Test public void rtlHomeAt20() { rtl = true; homeBadges(Bricks.ICON_MIN, false, 8); }
    @Test public void rtlHomeAt20NoSpacing() { rtl = true; homeBadges(Bricks.ICON_MIN, false, 0); }
    @Test public void rtlHomeAt32() { rtl = true; homeBadges(32, false, 8); }
    @Test public void rtlHomeAt44() { rtl = true; homeBadges(44, false, 8); }
    @Test public void rtlHomeAt80() { rtl = true; homeBadges(Bricks.ICON_MAX, false, 8); }
    @Test public void rtlFolderListAt20() { rtl = true; folderBadges(Bricks.ICON_MIN, 1); }
    @Test public void rtlFolderGridAt20() { rtl = true; folderBadges(Bricks.ICON_MIN, 2); }
    @Test public void rtlAppListAt20() { rtl = true; appListBadges(Bricks.ICON_MIN); }
    @Test public void rtlPreviewAt20() { rtl = true; previewBadges(Bricks.ICON_MIN); }

    /** 100 real notifications (the fixture is a listener, so Android's 50-notification quota does not apply): "99+" on one line, inside its pill. */
    @Test public void ninetyNinePlusAt20WithLargeFontIsOneLineInsideTheBadge() { ninetyNinePlusAt20(1.3f); }

    /** Text follows the badge in dp: the largest system font scale still leaves "99+" inside the pill. */
    @Test public void ninetyNinePlusAt20WithTheLargestFontIsOneLineInsideTheBadge() { ninetyNinePlusAt20(2f); }

    private void ninetyNinePlusAt20(float scale) {
        ganimede.fontScale(scale);
        Shell.run("cmd notification allow_listener " + QUOTA_LISTENER);
        start(Bricks.ICON_MIN, false, 8, 1);
        postAndCheck(R.id.home_favourites, 3, 100);
    }

    private void start(int size, boolean hideNames, int gap, int columns) {
        assertTrue(ganimede.seed().putInt("icon_size", size).putInt("fav_gap", gap)
                .putBoolean("hide_labels", hideNames).putInt("folder_cols", columns)
                .putString("rn:" + FIRST, "Badge fixture one").putString("rn:" + SECOND, "Badge fixture two")
                .putString("fav", FIRST + "\n" + SECOND + "\nf:bounds")
                .putString("folder:bounds", "{\"name\":\"Bounds\",\"where\":\"fav\",\"apps\":[\""
                        + FIRST + "\",\"" + SECOND + "\"]}").commit());
        home = WidgetPanelKit.launchHome();
        if (rtl) home.onActivity(a -> a.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL));
        NotificationKit.cleanStart(WidgetPanelKit.capture(R.id.home_screen));
    }

    private void homeBadges(int size, boolean hideNames, int gap) {
        start(size, hideNames, gap, 1);
        // Two adjacent app icons and the folder's aggregate badge, including the first row at the panel's edge.
        postAndCheck(R.id.home_favourites, 3, 1);
    }

    private void folderBadges(int size, int columns) {
        start(size, false, 8, columns);
        onView(withId(R.id.folder_row)).perform(click());
        WidgetPanelKit.awaitSheet(R.id.folder_popup);
        postAndCheck(R.id.folder_popup, 2, 1);
    }

    private void appListBadges(int size) {
        start(size, false, 8, 1);
        onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText("Badge fixture"), closeSoftKeyboard());
        View list = WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("two fixture app rows laid out", list, view ->
                WidgetPanelKit.descendantsWithId(view, R.id.app_entry).size() == 2
                        && !view.getRootView().isLayoutRequested());
        postAndCheck(R.id.app_list, 2, 1);
    }

    private void postAndCheck(int scopeId, int count, int notifications) {
        View scope = WidgetPanelKit.capture(scopeId);
        // Post after the target views exist: exercise refreshNotifications as well as their layout.
        for (int id = 1; id <= notifications; id++) Notifications.fixture("--ei id " + id + " --ez quiet true");
        NotificationKit.awaitSnapshot(scope, "fixture notifications delivered", all -> all.stream()
                .filter(notification -> Notifications.FIXTURE.equals(notification.getPackageName())).count() >= notifications);
        ViewConditionIdlingResource.await("notification badges laid out", scope, view -> {
            List<View> badges = WidgetPanelKit.descendantsWithId(view, R.id.entry_badge);
            return view.hasWindowFocus() && view.getScaleX() == 1 && view.getScaleY() == 1
                    && !view.getRootView().isLayoutRequested() && badges.size() == count
                    && badges.stream().allMatch(badge -> badge.isLaidOut() && badge.getWidth() > 0 && badge.getHeight() > 0);
        });
        onView(withId(scopeId)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            List<View> badges = WidgetPanelKit.descendantsWithId(view, R.id.entry_badge);
            assertEquals("badges in the target container", count, badges.size());
            for (View badge : badges) {
                float density = badge.getResources().getDisplayMetrics().density;
                assertEquals("badge keeps its readable height", Math.round(Badge.HEIGHT_DP * density), badge.getHeight());
                assertTrue("badge keeps its readable width", badge.getWidth() >= Math.round(20 * density));
                Rect drawn = WidgetPanelKit.bounds(badge);
                assertUnclipped(badge, drawn);
                for (View other : badges) if (other != badge) {
                    // Entries puts the real launch icon first in the badge's FrameLayout.
                    View icon = ((ViewGroup) other.getParent()).getChildAt(0);
                    Rect neighbour = WidgetPanelKit.bounds(icon);
                    assertFalse("badge " + drawn + " overlaps a neighbouring icon " + neighbour,
                            Rect.intersects(drawn, neighbour));
                }
            }
        });
    }

    private static void assertUnclipped(View badge, Rect drawn) {
        for (android.view.ViewParent parent = badge.getParent(); parent instanceof ViewGroup; parent = parent.getParent()) {
            ViewGroup group = (ViewGroup) parent;
            Rect allowed = WidgetPanelKit.bounds(group);
            // Android clips this group's own bounds when its parent clips children.
            if (group.getParent() == null || (group.getParent() instanceof ViewGroup
                    && ((ViewGroup) group.getParent()).getClipChildren()))
                assertTrue("badge " + drawn + " clipped by " + group.getClass().getSimpleName() + " " + allowed,
                        allowed.contains(drawn));
            if (group.getClipToPadding() && (group.getPaddingLeft() != 0 || group.getPaddingTop() != 0
                    || group.getPaddingRight() != 0 || group.getPaddingBottom() != 0)) {
                allowed.left += group.getPaddingLeft();
                allowed.top += group.getPaddingTop();
                allowed.right -= group.getPaddingRight();
                allowed.bottom -= group.getPaddingBottom();
                assertTrue("badge " + drawn + " clipped by ancestor padding " + allowed, allowed.contains(drawn));
            }
        }
        Rect visible = new Rect();
        assertTrue("badge is invisible: " + drawn, badge.getGlobalVisibleRect(visible));
        assertEquals("the whole drawn badge must be visible", drawn, visible);
    }
}
