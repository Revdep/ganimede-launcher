package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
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
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * F11, the notification previews of List (was e2e/sections/09-notices.sh, its first three steps; the badges are BadgeFlow).
 * Posts come from the shell and the Clock app's timer, whose notification has no title: a preview shows the app's name again,
 * so a row with a preview shows “Clock” twice. Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * Notifications pop-up shows a preview, doesn't open anything                 popUpShowsAPreviewAndOpensNothing
 *   sees “Anteprima”                                                           until “Anteprima” in a window over the home
 *   still on the home screen (preview, not opened)                             MainActivity still resumed with the window focus under it
 * List: a favourite's notifications open with a swipe; no preview under its name by default   favouriteSwipeOpensTheNotifications
 *   the badge counts the notification                                          until a badge (a number) on the home
 *   no preview under the name                                                  “Clock” seen once on the home
 *   swipe right from the overlapping left edge: the pop-up opened              swipeOpens(70 dp, +400): “Notifiche  ·  n” over the home
 *   ...: the notification is still there                                       the timer still listed after Back
 *   left swipes in either handedness now open widgets (covered by WidgetPanelFlow, D27)
 *   search: the Clock row keeps its preview                                    “clo” typed: “Clock” seen twice
 *   search: a tap on the preview opens the pop-up                              tap at the preview's left + 10 px: “Notifiche” over the home
 * List: with the preview switched on it is under the name; a swipe on it opens the pop-up, a tap too   previewOnOpensWithASwipeAndATap
 *   the preview is under the name                                              “Clock” seen twice on the home
 *   swipe right on the preview: the pop-up opened / the notification is still there   swipeOpens(preview's left + 10 px, +400)
 *   a tap on the preview opens the pop-up                                      tap: “Notifiche” over the home
 *   the Clock app did not open                                                 MainActivity still resumed under it
 * </pre>
 * The search's “search did not settle” guard is gone: coordinates are read from the views themselves, at the frame they are used.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class NotificationPreviewFlow {
    private static final String CLOCK = "Clock", POPUP = "Notifiche";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);

    @After
    public void noClock() {
        Notifications.noClock();
    }

    @Test
    public void popUpShowsAPreviewAndOpensNothing() throws Exception {
        ganimede.seed().commit();
        Notifications.listenerOn();
        Notifications.post("Prova", "e2etag", "Anteprima");
        ganimede.launchHome();
        home.menu(POPUP);
        Windows.until(() -> "the pop-up does not show “Anteprima”", () -> Windows.popupWith("Anteprima") != null);
        assertTrue("left the home screen", Windows.onMain(() -> Windows.activityWindow() != null)); // no app resumed over it
        close(() -> Windows.popupWith("Anteprima"));
    }

    @Test
    public void favouriteSwipeOpensTheNotifications() throws Exception {
        ganimede.seed().putString("fav", "com.google.android.deskclock/com.android.deskclock.DeskClock").commit();
        Shell.run("cmd notification disallow_listener " + Notifications.LISTENER);
        Shell.run("cmd notification allow_listener " + Notifications.LISTENER);
        try (ActivityScenario<Activity> scenario = WidgetPanelKit.launchHome()) {
            View homeView = WidgetPanelKit.capture(R.id.home_screen);
            ViewConditionIdlingResource.await("notification listener binding", homeView, v -> NotifService.connected);
            Shell.run("am start -a android.intent.action.SET_TIMER --ei android.intent.extra.alarm.LENGTH 900 --ez android.intent.extra.alarm.SKIP_UI true");
            ViewConditionIdlingResource.await("the real timer badge", homeView, v -> v.findViewById(R.id.entry_badge) != null);
            onView(allOf(withId(R.id.entry_badge), isDisplayed())).check(matches(isDisplayed()));
            onView(allOf(withId(R.id.entry_label), isDisplayed())).check(matches(isDisplayed()));
            onView(allOf(withId(R.id.home_notice_row), isDescendantOfA(withId(R.id.home_screen)))).check(doesNotExist());

            onView(withId(R.id.favourite_row)).perform(swipeRight());
            View popup = awaitNotificationPanel();
            pressBack();
            ViewConditionIdlingResource.await("notifications closing", popup, v -> !v.isAttachedToWindow());
            assertTrue("the right swipe dismissed the timer", Notifications.timerUp());

            // Search rows retain their preview even with previews off on favourites.
            onView(withId(R.id.home_screen)).perform(swipeUp());
            onView(withId(R.id.app_search)).perform(replaceText("clo"), closeSoftKeyboard());
            ViewConditionIdlingResource.await("search notification preview", homeView.getRootView(), v ->
                    WidgetPanelKit.descendantsWithId(v, R.id.home_notice_row).stream().anyMatch(View::isShown));
            onView(allOf(withId(R.id.home_notice_row), isDisplayed())).perform(click());
            popup = awaitNotificationPanel();
            pressBack();
            ViewConditionIdlingResource.await("search notifications closing", popup, v -> !v.isAttachedToWindow());
            onView(withId(R.id.app_search)).check(matches(isDisplayed()));
            assertTrue("the preview dismissed the timer", Notifications.timerUp());
        }
    }

    private static View awaitNotificationPanel() {
        View panel = WidgetPanelKit.capture(R.id.notification_panel);
        ViewConditionIdlingResource.await("notifications opening", panel, v -> {
            View card = (View) v.getParent();
            return card.getScaleX() == 1 && card.getTranslationY() == 0;
        });
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed()));
        return panel;
    }

    @Test
    public void previewOnOpensWithASwipeAndATap() throws Exception {
        ganimede.seed().putBoolean("notif_preview", true).commit();
        Notifications.listenerOn();
        Notifications.timer();
        ganimede.launchHome();
        Windows.until(() -> "no preview under the name (“Clock” seen " + clocks().size() + " times)", () -> clocks().size() == 2);
        float[] preview = previewStart();
        swipeOpens("swipe right on the preview", preview[0], preview[1], 400);
        tapPreviewOpens("preview on");
    }

    /** Main thread: the “Clock” labels a person sees on the home (a row's name, its preview). */
    private static List<View> clocks() {
        View w = Windows.activityWindow();
        return w == null ? List.of() : Windows.seen(w, CLOCK);
    }

    /** The second “Clock”, the preview: 10 px inside its left edge, at its middle. */
    private float[] previewStart() {
        return Windows.onMain(() -> {
            View p = clocks().get(1);
            int[] at = new int[2];
            p.getLocationOnScreen(at);
            return new float[]{at[0] + 10, at[1] + p.getHeight() / 2f};
        });
    }

    /** A sideways swipe from (x, y) opens the pop-up, Back closes it, the notification stays. */
    private void swipeOpens(String what, float x, float y, float dx) throws InterruptedException {
        Windows.until(() -> what + ": the home never got the window focus", Windows::activityFocused);
        finger.swipe(x, y, x + dx, y, 300);
        Windows.until(() -> what + ": no pop-up", () -> Windows.popupStarting(POPUP) != null);
        close(() -> Windows.popupStarting(POPUP));
        assertTrue(what + ": the notification was dismissed", Notifications.timerUp());
    }

    /** A tap on the preview opens the pop-up, not the app. */
    private void tapPreviewOpens(String what) throws InterruptedException {
        float[] preview = previewStart();
        Windows.until(() -> what + ": the home never got the window focus", Windows::activityFocused);
        finger.tap(preview[0], preview[1]);
        Windows.until(() -> what + ": no pop-up after a tap on the preview", () -> Windows.popupStarting(POPUP) != null);
        assertTrue(what + ": it opened the app directly", Windows.onMain(() -> Windows.activityWindow() != null));
        close(() -> Windows.popupStarting(POPUP));
    }

    /** Back to the pop-up, once it has the focus; waits until it is gone. */
    private void close(java.util.function.Supplier<View> which) throws InterruptedException {
        View[] popup = {null};
        Windows.until(() -> "the pop-up never got the focus", () -> {
            popup[0] = which.get();
            return popup[0] != null && popup[0].hasWindowFocus();
        });
        finger.back();
        Windows.until(() -> "Back did not close the pop-up", () -> !popup[0].isAttachedToWindow());
    }

}
