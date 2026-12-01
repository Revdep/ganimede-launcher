package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** F24: the notification pop-up groups cards, dismisses one by swipe and clears them all. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class NotificationPopupFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;
    private View homeView;

    @After public void closeHome() {
        Notifications.noClock();
        if (home != null) home.close();
    }

    @Test
    public void twoPostsOfOneAppUnderOneHeader() {
        start(ganimede.seed());
        Notifications.post("TitoloUno", "g1", "uno");
        Notifications.post("TitoloDue", "g2", "due");
        awaitSnapshot("both shell posts reached the app", all -> hasTag(all, "g1") && hasTag(all, "g2"));

        View popup = open();
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed())).check((panel, missing) -> {
            if (missing != null) throw missing;
            List<TextView> titles = views(panel, R.id.notification_card_title);
            assertEquals("cards for the two posts", 2, titles.size());
            assertTrue("TitoloUno missing", titles.stream().anyMatch(v -> "TitoloUno".contentEquals(v.getText())));
            assertTrue("TitoloDue missing", titles.stream().anyMatch(v -> "TitoloDue".contentEquals(v.getText())));
            List<TextView> apps = views(panel, R.id.notification_app_name);
            assertEquals("SHELL headers for two posts", 1, apps.size());
            assertEquals("SHELL", apps.get(0).getText().toString());
        });
        close(popup);
    }

    @Test
    public void swipingACardAwayRemovesIt() {
        start(ganimede.seed());
        Notifications.post("TitoloSwipe", "sw1", "uno");
        awaitSnapshot("the swipe post reached the app", all -> hasTag(all, "sw1"));

        View popup = open();
        onView(withId(R.id.notification_card_title)).check(matches(isDisplayed())).check((title, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TitoloSwipe", ((TextView) title).getText().toString());
        });
        onView(withId(R.id.notification_card)).perform(swipeRight());
        ViewConditionIdlingResource.await("notification card dismissed", popup,
                panel -> views(panel, R.id.notification_card).isEmpty());
        onView(withId(R.id.notification_card_title)).check(doesNotExist());
        Notifications.awaitSystem(() -> "still in the system's list after the swipe", () -> !Notifications.listed("sw1"));
        close(popup);
    }

    @Test
    public void clearAllEmptiesThePopUpAndTheSystemList() {
        start(ganimede.seed());
        Notifications.post("TitoloX", "cl1", "uno");
        Notifications.post("TitoloY", "cl2", "due");
        awaitSnapshot("both clear-all posts reached the app", all -> hasTag(all, "cl1") && hasTag(all, "cl2"));

        View popup = open();
        onView(withId(R.id.notification_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            assertTrue("TitoloY missing", views(panel, R.id.notification_card_title).stream()
                    .anyMatch(v -> "TitoloY".contentEquals(((TextView) v).getText())));
        });
        onView(withId(R.id.notification_clear_all)).perform(click());
        awaitClosed(popup);
        Notifications.awaitSystem(() -> "notifications left after Clear all",
                () -> !Notifications.listed("cl1") && !Notifications.listed("cl2"));
        awaitSnapshot("the app's notification snapshot is empty", List::isEmpty);

        View empty = open();
        onView(withId(R.id.notification_title)).check(matches(isDisplayed())).check((title, missing) -> {
            if (missing != null) throw missing;
            assertEquals("Nessuna notifica", ((TextView) title).getText().toString());
        });
        close(empty);
    }

    private void start(SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        Notifications.noClock();
        home = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        Notifications.listenerOn();

        Notifications.post("PopupSetup", "popup-setup", "setup");
        awaitSnapshot("initial notification snapshot read", all -> hasTag(all, "popup-setup"));
        View popup = open();
        onView(withId(R.id.notification_clear_all)).perform(click());
        awaitClosed(popup);
        Notifications.awaitSystem(() -> "setup notification left after Clear all",
                () -> !Notifications.listed("popup-setup"));
        awaitSnapshot("clean notification snapshot", List::isEmpty);
    }

    private View open() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.ganimede_button)).perform(longClick());
        View popup = WidgetPanelKit.captureInDialog(R.id.notification_panel);
        View frame = (View) popup.getParent();
        ViewConditionIdlingResource.await("notification panel open", frame,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getTranslationY() == 0);
        return popup;
    }

    private void close(View popup) {
        pressBack();
        awaitClosed(popup);
    }

    private void awaitClosed(View popup) {
        ViewConditionIdlingResource.await("notification panel closed", popup, v -> !v.isAttachedToWindow());
        onView(withId(R.id.notification_panel)).check(doesNotExist());
        WidgetPanelKit.awaitHomeFocus();
    }

    private void awaitSnapshot(String name, Predicate<List<StatusBarNotification>> ready) {
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource(name, homeView,
                v -> ready.test(NotifService.all()))) {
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
}
