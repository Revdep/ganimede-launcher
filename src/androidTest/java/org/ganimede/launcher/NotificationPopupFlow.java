package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.NotificationKit.awaitClosed;
import static org.ganimede.launcher.NotificationKit.awaitSnapshot;
import static org.ganimede.launcher.NotificationKit.close;
import static org.ganimede.launcher.NotificationKit.hasTag;
import static org.ganimede.launcher.NotificationKit.open;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * F24, the notification pop-up's cards (was e2e/sections/13-popup.sh, its first three steps). The order and the groups are
 * core's InboxTest; here the drawing and the touches. Posts come from the shell (package com.android.shell, label "Shell").
 * Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * Two posts from one app are grouped under one header                    twoPostsOfOneAppUnderOneHeader
 *   sees “TitoloDue”; both messages listed                               two card titles, TitoloUno and TitoloDue
 *   one SHELL header for two posts                                       one app-name label, “SHELL”
 * Swiping a card away removes the notification                           swipingACardAwayRemovesIt
 *   sees “TitoloSwipe”                                                   the card's title
 *   gone from dumpsys notification                                       until the system no longer lists sw1
 *   card gone from the pop-up                                            until no card in the pop-up
 * Clear all empties the pop-up and the system list                       clearAllEmptiesThePopUpAndTheSystemList
 *   sees “TitoloY”; both gone from dumpsys notification                  TitoloY among the cards; Clear all; until cl1 and cl2 unlisted
 *   the pop-up closed                                                    until the pop-up is gone
 *   sees “Nessuna notifica”                                              the pop-up's title says it
 * </pre>
 * A secret notification can't be posted by the shell (no visibility flag): core's Safe.notice tests cover it, as before.
 */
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
        awaitSnapshot(homeView, "both shell posts reached the app", all -> hasTag(all, "g1") && hasTag(all, "g2"));

        View popup = open();
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed())).check((panel, missing) -> {
            if (missing != null) throw missing;
            List<TextView> titles = WidgetPanelKit.<TextView>descendantsWithId(panel, R.id.notification_card_title);
            assertEquals("cards for the two posts", 2, titles.size());
            assertTrue("TitoloUno missing", titles.stream().anyMatch(v -> "TitoloUno".contentEquals(v.getText())));
            assertTrue("TitoloDue missing", titles.stream().anyMatch(v -> "TitoloDue".contentEquals(v.getText())));
            List<TextView> apps = WidgetPanelKit.<TextView>descendantsWithId(panel, R.id.notification_app_name);
            assertEquals("SHELL headers for two posts", 1, apps.size());
            assertEquals("SHELL", apps.get(0).getText().toString());
        });
        close(popup);
    }

    @Test
    public void swipingACardAwayRemovesIt() {
        start(ganimede.seed());
        Notifications.post("TitoloSwipe", "sw1", "uno");
        awaitSnapshot(homeView, "the swipe post reached the app", all -> hasTag(all, "sw1"));

        View popup = open();
        onView(withId(R.id.notification_card_title)).check(matches(isDisplayed())).check((title, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TitoloSwipe", ((TextView) title).getText().toString());
        });
        onView(withId(R.id.notification_card)).perform(swipeRight());
        ViewConditionIdlingResource.await("notification card dismissed", popup,
                panel -> WidgetPanelKit.descendantsWithId(panel, R.id.notification_card).isEmpty());
        onView(withId(R.id.notification_card_title)).check(doesNotExist());
        Notifications.awaitSystem(() -> "still in the system's list after the swipe", () -> !Notifications.listed("sw1"));
        close(popup);
    }

    @Test
    public void clearAllEmptiesThePopUpAndTheSystemList() {
        start(ganimede.seed());
        Notifications.post("TitoloX", "cl1", "uno");
        Notifications.post("TitoloY", "cl2", "due");
        awaitSnapshot(homeView, "both clear-all posts reached the app", all -> hasTag(all, "cl1") && hasTag(all, "cl2"));

        View popup = open();
        onView(withId(R.id.notification_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            assertTrue("TitoloY missing", WidgetPanelKit.<TextView>descendantsWithId(panel, R.id.notification_card_title).stream()
                    .anyMatch(v -> "TitoloY".contentEquals(v.getText())));
        });
        onView(withId(R.id.notification_clear_all)).perform(click());
        awaitClosed(popup);
        Notifications.awaitSystem(() -> "notifications left after Clear all",
                () -> !Notifications.listed("cl1") && !Notifications.listed("cl2"));
        awaitSnapshot(homeView, "the app's notification snapshot is empty", List::isEmpty);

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
        awaitSnapshot(homeView, "initial notification snapshot read", all -> hasTag(all, "popup-setup"));
        View popup = open();
        onView(withId(R.id.notification_clear_all)).perform(click());
        awaitClosed(popup);
        Notifications.awaitSystem(() -> "setup notification left after Clear all",
                () -> !Notifications.listed("popup-setup"));
        awaitSnapshot(homeView, "clean notification snapshot", List::isEmpty);
    }
}
