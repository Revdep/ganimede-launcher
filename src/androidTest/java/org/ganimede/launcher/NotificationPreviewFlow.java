package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Notification previews open their panel without opening or dismissing the app's notification. */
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
        awaitSnapshot("the preview post reached the app", all -> hasTag(all, "e2etag"));

        View popup = openFromHomeMenu();
        onView(withId(R.id.notification_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the pop-up does not show “Anteprima”",
                    views(panel, R.id.notification_card_body).stream()
                            .anyMatch(view -> "Anteprima".contentEquals(((TextView) view).getText())));
        });
        assertHomeResumed("the notification preview opened another activity");
        close(popup);
    }

    @Test
    public void favouriteSwipeOpensTheNotifications() {
        start(ganimede.seed().putString("fav",
                "com.google.android.deskclock/com.android.deskclock.DeskClock"));
        Notifications.timer();
        awaitSnapshot("the timer reached the app", all -> all.stream()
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
        View popup = awaitNotificationPanel();
        close(popup);
        assertTrue("the right swipe dismissed the timer", Notifications.timerUp());

        onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText("clo"), closeSoftKeyboard());
        awaitPreview("search notification preview");
        assertTwoClockLabels();
        onView(allOf(withId(R.id.home_notice_row), isDisplayed())).perform(click());
        popup = awaitNotificationPanel();
        close(popup);
        onView(withId(R.id.app_search)).check(matches(isDisplayed()));
        assertTrue("the preview dismissed the timer", Notifications.timerUp());
    }

    @Test
    public void previewOnOpensWithASwipeAndATap() {
        start(ganimede.seed().putBoolean("notif_preview", true));
        Notifications.timer();
        awaitSnapshot("the timer reached the preview", all -> all.stream()
                .anyMatch(notification -> notification.getPackageName().equals("com.google.android.deskclock")));
        awaitPreview("notification preview under the favourite");
        assertTwoClockLabels();

        onView(withId(R.id.home_notice_row)).perform(swipeRight());
        View popup = awaitNotificationPanel();
        close(popup);
        assertTrue("swipe right on the preview dismissed the timer", Notifications.timerUp());

        onView(withId(R.id.home_notice_row)).perform(click());
        popup = awaitNotificationPanel();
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
                view -> NotifService.connected);
    }

    private View openFromHomeMenu() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.ganimede_button)).perform(longClick());
        View menu = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
        View frame = (View) menu.getParent();
        ViewConditionIdlingResource.await("home menu open", frame,
                view -> view.hasWindowFocus() && view.getScaleX() == 1 && view.getTranslationY() == 0);
        onView(withId(R.id.menu_notifications)).perform(click());
        ViewConditionIdlingResource.await("home menu closed", menu, view -> !view.isAttachedToWindow());
        return awaitNotificationPanel();
    }

    private static View awaitNotificationPanel() {
        View panel = WidgetPanelKit.captureInDialog(R.id.notification_panel);
        View frame = (View) panel.getParent();
        ViewConditionIdlingResource.await("notifications opening", frame,
                view -> view.hasWindowFocus() && view.getScaleX() == 1 && view.getTranslationY() == 0);
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed()));
        return panel;
    }

    private static void close(View popup) {
        pressBack();
        ViewConditionIdlingResource.await("notifications closing", popup, view -> !view.isAttachedToWindow());
        onView(withId(R.id.notification_panel)).check(doesNotExist());
        WidgetPanelKit.awaitHomeFocus();
    }

    private void awaitPreview(String name) {
        ViewConditionIdlingResource.await(name, homeView.getRootView(), view -> {
            View preview = view.findViewById(R.id.home_notice_row);
            return preview != null && preview.isShown() && preview.isLaidOut();
        });
        onView(allOf(withId(R.id.home_notice_row), isDisplayed())).check(matches(isDisplayed()));
    }

    private void assertTwoClockLabels() {
        onView(withId(R.id.home_screen)).check((home, missing) -> {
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

    private void awaitSnapshot(String name, Predicate<List<StatusBarNotification>> ready) {
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource(name, homeView,
                view -> ready.test(NotifService.all()))) {
            Runnable[] previous = new Runnable[1];
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                previous[0] = NotifService.listener;
                NotifService.listener = () -> {
                    if (previous[0] != null) previous[0].run();
                    idle.isIdleNow();
                };
            });
            IdlingRegistry.getInstance().register(idle);
            try {
                onIdle();
            } finally {
                IdlingRegistry.getInstance().unregister(idle);
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> NotifService.listener = previous[0]);
            }
        }
    }

    private static boolean hasTag(List<StatusBarNotification> all, String tag) {
        return all.stream().anyMatch(notification -> tag.equals(notification.getTag()));
    }

    private static <T extends View> List<T> views(View root, int id) {
        List<T> found = new ArrayList<>();
        collect(root, id, found);
        return found;
    }

    @SuppressWarnings("unchecked")
    private static <T extends View> void collect(View view, int id, List<T> found) {
        if (view.getId() == id) found.add((T) view);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), id, found);
    }

    private static void collectText(View view, String text, List<TextView> found) {
        if (view instanceof TextView label && view.isShown() && text.contentEquals(label.getText())) found.add(label);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) collectText(group.getChildAt(i), text, found);
    }
}
