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

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void clean() {
        Notifications.fixture("--ei id 1 --ez cancel true");
        if (home != null) home.close();
    }

    @Test public void smallestHomeBadgesAreWholeWithNames() { homeBadges(Bricks.ICON_MIN, false); }
    @Test public void largestHomeBadgesAreWholeWithNames() { homeBadges(Bricks.ICON_MAX, false); }
    @Test public void smallestHomeBadgesAreWholeWithoutNames() { homeBadges(Bricks.ICON_MIN, true); }
    @Test public void largestHomeBadgesAreWholeWithoutNames() { homeBadges(Bricks.ICON_MAX, true); }
    @Test public void smallestFolderListBadgesAreWhole() { folderBadges(Bricks.ICON_MIN, 1); }
    @Test public void largestFolderListBadgesAreWhole() { folderBadges(Bricks.ICON_MAX, 1); }
    @Test public void smallestFolderGridBadgesAreWhole() { folderBadges(Bricks.ICON_MIN, 2); }
    @Test public void largestFolderGridBadgesAreWhole() { folderBadges(Bricks.ICON_MAX, 2); }
    @Test public void smallestAppListBadgesAreWhole() { appListBadges(Bricks.ICON_MIN); }
    @Test public void largestAppListBadgesAreWhole() { appListBadges(Bricks.ICON_MAX); }

    private void start(int size, boolean hideNames, int columns) {
        assertTrue(ganimede.seed().putInt("icon_size", size).putInt("fav_gap", hideNames ? 0 : 8)
                .putBoolean("hide_labels", hideNames).putInt("folder_cols", columns)
                .putString("rn:" + FIRST, "Badge fixture one").putString("rn:" + SECOND, "Badge fixture two")
                .putString("fav", FIRST + "\n" + SECOND + "\nf:bounds")
                .putString("folder:bounds", "{\"name\":\"Bounds\",\"where\":\"fav\",\"apps\":[\""
                        + FIRST + "\",\"" + SECOND + "\"]}").commit());
        home = WidgetPanelKit.launchHome();
        NotificationKit.cleanStart(WidgetPanelKit.capture(R.id.home_screen));
    }

    private void homeBadges(int size, boolean hideNames) {
        start(size, hideNames, 1);
        // Two adjacent app icons and the folder's aggregate badge, including the first row at the panel's edge.
        postAndCheck(R.id.home_favourites, 3);
    }

    private void folderBadges(int size, int columns) {
        start(size, false, columns);
        onView(withId(R.id.folder_row)).perform(click());
        WidgetPanelKit.awaitSheet(R.id.folder_popup);
        postAndCheck(R.id.folder_popup, 2);
    }

    private void appListBadges(int size) {
        start(size, false, 1);
        onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText("Badge fixture"), closeSoftKeyboard());
        View list = WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("two fixture app rows laid out", list, view ->
                WidgetPanelKit.descendantsWithId(view, R.id.app_entry).size() == 2
                        && !view.getRootView().isLayoutRequested());
        postAndCheck(R.id.app_list, 2);
    }

    private void postAndCheck(int scopeId, int count) {
        View scope = WidgetPanelKit.capture(scopeId);
        // Post after the target views exist: exercise refreshNotifications as well as their layout.
        Notifications.fixture("--ei id 1");
        NotificationKit.awaitSnapshot(scope, "fixture notification delivered", all -> all.stream()
                .anyMatch(notification -> Notifications.FIXTURE.equals(notification.getPackageName())));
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
