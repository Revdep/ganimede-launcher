package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.ganimede.launcher.NotificationKit.awaitPanel;
import static org.ganimede.launcher.NotificationKit.awaitSnapshot;
import static org.ganimede.launcher.NotificationKit.close;
import static org.ganimede.launcher.NotificationKit.hasTag;
import static org.ganimede.launcher.NotificationKit.open;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * F11, the notification previews of List (was e2e/sections/09-notices.sh, its first three steps; the badges are BadgeFlow).
 * Posts come from the shell and the Clock app's timer, whose notification has no title: a preview shows the app's name again,
 * so a row with a preview shows “Clock” twice. Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * Notifications pop-up shows a preview, doesn't open anything                 popUpShowsAPreviewAndOpensNothing
 *   sees “Anteprima”                                                           a card body “Anteprima” in the pop-up
 *   still on the home screen (preview, not opened)                             MainActivity still resumed, its window attached
 * List: a favourite's notifications open with a swipe; no preview under its name by default   favouriteSwipeOpensTheNotifications
 *   the badge counts the notification                                          until a badge on the home
 *   no preview under the name                                                  the row's name is the only Clock label; no preview row on the home
 *   swipe right on the favourite: the pop-up opened                            swipeRight on the row: the notifications pop-up at rest
 *   ...: the notification is still there                                       the timer still listed after Back
 *   left swipes in either handedness now open widgets (covered by WidgetPanelFlow, D27)
 *   search: the Clock row keeps its preview                                    “clo” typed: the results hold two Clock labels, one the preview's title
 *   search: a tap on the preview opens the pop-up                              click on the preview row: the notifications pop-up at rest
 * List: with the preview switched on it is under the name; a swipe on it opens the pop-up, a tap too   previewOnOpensWithASwipeAndATap
 *   the preview is under the name                                              the home holds two Clock labels, one the preview's title
 *   swipe right on the preview: the pop-up opened / the notification is still there   swipeRight on the preview row; the timer still listed
 *   a tap on the preview opens the pop-up                                      click on the preview row: the pop-up at rest
 *   the Clock app did not open                                                 MainActivity still resumed under it; the timer still listed
 * </pre>
 * The search's “search did not settle” guard is gone: views are read where they are, once Espresso reports the app idle.
 */
@RunWith(AndroidJUnit4.class)
public final class NotificationPreviewFlow {
    private static final String CLOCK = "Clock";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View homeView;

    @After public void closeHome() {
        Notifications.noClock();
        if (scenario != null) scenario.close();
    }

    @Test
    public void popUpShowsAPreviewAndOpensNothing() {
        start(ganimede.seed());
        Notifications.post("Prova", "e2etag", "Anteprima");
        awaitSnapshot(homeView, "the preview post reached the app", all -> hasTag(all, "e2etag"));

        View popup = open();
        onView(withId(R.id.notification_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the pop-up does not show “Anteprima”",
                    WidgetPanelKit.<TextView>descendantsWithId(panel, R.id.notification_card_body).stream()
                            .anyMatch(view -> "Anteprima".contentEquals(view.getText())));
        });
        assertHomeResumed("the notification preview opened another activity");
        close(popup);
    }

    @Test
    public void favouriteSwipeOpensTheNotifications() {
        start(ganimede.seed().putString("fav",
                "com.google.android.deskclock/com.android.deskclock.DeskClock"));
        Notifications.timer();
        awaitSnapshot(homeView, "the timer reached the app", all -> all.stream()
                .anyMatch(notification -> notification.getPackageName().equals("com.google.android.deskclock")));
        ViewConditionIdlingResource.await("the real timer badge", homeView,
                view -> view.findViewById(R.id.entry_badge) != null);
        onView(allOf(withId(R.id.entry_badge), isDisplayed())).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.entry_label), isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals(CLOCK, ((TextView) view).getText().toString());
        });
        onView(allOf(withId(R.id.home_notice_row), isDescendantOfA(withId(R.id.home_screen))))
                .check(doesNotExist());

        onView(withId(R.id.favourite_row)).perform(swipeRight());
        View popup = awaitPanel();
        close(popup);
        assertTrue("the right swipe dismissed the timer", Notifications.timerUp());

        onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText("clo"), closeSoftKeyboard());
        awaitPreview("search notification preview");
        assertTwoClockLabels(R.id.app_list);
        onView(allOf(withId(R.id.home_notice_row), isDisplayed())).perform(click());
        popup = awaitPanel();
        close(popup);
        onView(withId(R.id.app_search)).check(matches(isDisplayed()));
        assertTrue("the preview dismissed the timer", Notifications.timerUp());
    }

    @Test
    public void previewOnOpensWithASwipeAndATap() {
        start(ganimede.seed().putBoolean("notif_preview", true));
        Notifications.timer();
        awaitSnapshot(homeView, "the timer reached the preview", all -> all.stream()
                .anyMatch(notification -> notification.getPackageName().equals("com.google.android.deskclock")));
        awaitPreview("notification preview under the favourite");
        assertTwoClockLabels(R.id.home_screen);

        onView(withId(R.id.home_notice_row)).perform(swipeRight());
        View popup = awaitPanel();
        close(popup);
        assertTrue("swipe right on the preview dismissed the timer", Notifications.timerUp());

        onView(withId(R.id.home_notice_row)).perform(click());
        popup = awaitPanel();
        assertHomeResumed("a tap on the preview opened Clock directly");
        close(popup);
        assertTrue("a tap on the preview dismissed the timer", Notifications.timerUp());
    }

    private void start(SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        Notifications.noClock();
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        Notifications.listenerOn();
        ViewConditionIdlingResource.await("notification listener binding", homeView,
                view -> NotifService.link.connected());
    }

    private void awaitPreview(String name) {
        ViewConditionIdlingResource.await(name, homeView.getRootView(), view -> {
            View preview = view.findViewById(R.id.home_notice_row);
            return preview != null && preview.isShown() && preview.isLaidOut();
        });
        onView(allOf(withId(R.id.home_notice_row), isDisplayed())).check(matches(isDisplayed()));
    }

    /** Under the view with this id (the Home, or the search results that replace it), the row's name and its preview's title both read Clock. */
    private void assertTwoClockLabels(int where) {
        onView(withId(where)).check((home, missing) -> {
            if (missing != null) throw missing;
            List<TextView> clocks = new ArrayList<>();
            collectText(home, CLOCK, clocks);
            assertEquals("the row's name and its notification preview both show Clock", 2, clocks.size());
            assertTrue("the preview title is not Clock", clocks.stream()
                    .anyMatch(view -> view.getId() == R.id.home_notice_title));
        });
    }

    private void assertHomeResumed(String failure) {
        assertEquals(failure, Lifecycle.State.RESUMED, scenario.getState());
        scenario.onActivity(activity -> {
            assertEquals(failure, GanimedeRule.PKG + ".MainActivity",
                    activity.getComponentName().getClassName());
            assertTrue(failure, !activity.isFinishing() && !activity.isDestroyed());
        });
        assertTrue(failure, homeView.isAttachedToWindow());
    }

    private static void collectText(View view, String text, List<TextView> found) {
        if (view instanceof TextView label && view.isShown() && text.contentEquals(label.getText())) found.add(label);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) collectText(group.getChildAt(i), text, found);
    }
}
