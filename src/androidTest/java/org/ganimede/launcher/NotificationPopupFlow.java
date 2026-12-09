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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.CoordinatesProvider;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
 * Issue 254, a slide on a folder of the favourites opens the same pop-up with only its apps' notifications (which, and in what
 * order: core's InboxTest), and Clear all dismisses only what the pop-up shows, a folder's or one app's:
 * swipingAFolderShowsOnlyItsAppsNotifications, swipingAFolderWithoutNotificationsSaysNone,
 * clearAllInAFolderPanelLeavesTheNotificationsOutsideIt, clearAllInAnAppPanelLeavesTheOtherApps; the accessibility action
 * Notifiche on the folder: folderOffersTheNotificationsActionOnlyWithNotifications, theFolderNotificationsActionOpensOnlyItsApps.
 * A secret notification can't be posted by the shell (no visibility flag): core's Safe.notice tests cover it, as before.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class NotificationPopupFlow {
    private static final Set<String> FOLDER_APPS = Set.of(Notifications.FIXTURE, Notifications.CLOCK);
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

    /** Issue 254: the folder's apps' notifications only (the fixture's and Clock's, not the shell's), as many as its badge says. */
    @Test
    public void swipingAFolderShowsOnlyItsAppsNotifications() {
        start(folder());
        Notifications.fixture("--ei id 1");
        Notifications.timer();
        Notifications.post("Fuori", "out1", "fuori");
        awaitSnapshot(homeView, "the fixture's, the timer's and the shell's notifications reached the app", all -> hasTag(all, "out1")
                && all.stream().anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE))
                && all.stream().anyMatch(note -> note.getPackageName().equals(Notifications.CLOCK)));
        Set<String> inFolder = NotifService.all().stream().filter(note -> FOLDER_APPS.contains(note.getPackageName()))
                .map(StatusBarNotification::getKey).collect(Collectors.toSet());
        String count = String.valueOf(inFolder.size());
        ViewConditionIdlingResource.await("the folder's badge says " + count, homeView, view -> {
            View folder = view.findViewById(R.id.folder_row);
            TextView badge = folder == null ? null : folder.findViewById(R.id.entry_badge);
            return badge != null && badge.isShown() && count.contentEquals(badge.getText());
        });

        onView(withId(R.id.folder_row)).perform(swipeFromTheFolderIcon());
        View popup = NotificationKit.awaitPanel();
        onView(withId(R.id.notification_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the folder's notifications only, none of the shell's", inFolder, WidgetPanelKit.<View>descendantsWithId(panel,
                    R.id.notification_card).stream().map(card -> (String) card.getTag(R.id.entry_key)).collect(Collectors.toSet()));
            assertEquals("as many cards as the folder's badge says", inFolder.size(),
                    WidgetPanelKit.descendantsWithId(panel, R.id.notification_card).size());
            assertEquals("one header per app of the folder: the fixture and Clock", 2,
                    WidgetPanelKit.descendantsWithId(panel, R.id.notification_app_name).size());
            assertEquals("the title as in an app's pop-up, with the folder's count", "Notifiche  ·  " + count,
                    ((TextView) panel.findViewById(R.id.notification_title)).getText().toString());
        });
        close(popup);
    }

    /** Issue 254: a folder whose apps have nothing says so, though another app has a notification. */
    @Test
    public void swipingAFolderWithoutNotificationsSaysNone() {
        start(folder());
        Notifications.post("Fuori", "out2", "fuori");
        awaitSnapshot(homeView, "the shell's notification reached the app", all -> hasTag(all, "out2"));

        onView(withId(R.id.folder_row)).perform(swipeFromTheFolderIcon());
        View popup = NotificationKit.awaitPanel();
        onView(withId(R.id.notification_title)).check(matches(isDisplayed())).check((title, missing) -> {
            if (missing != null) throw missing;
            assertEquals("Nessuna notifica", ((TextView) title).getText().toString());
        });
        onView(withId(R.id.notification_card)).check(doesNotExist());
        close(popup);
    }

    /** Issue 254, decision B: Clear all in a folder's pop-up dismisses the fixture's notification, never the shell's it did not show. */
    @Test
    public void clearAllInAFolderPanelLeavesTheNotificationsOutsideIt() {
        start(folder());
        Notifications.fixture("--ei id 1");
        Notifications.post("Fuori", "out3", "fuori");
        awaitSnapshot(homeView, "the fixture's and the shell's notifications reached the app", all -> hasTag(all, "out3")
                && all.stream().anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));

        onView(withId(R.id.folder_row)).perform(swipeFromTheFolderIcon());
        clearAllAndAwaitTheFixtureGone(NotificationKit.awaitPanel());
        assertTrue("Clear all in the folder's pop-up dismissed the shell's notification, which it did not show", Notifications.listed("out3"));
    }

    /** Issue 254, decision B: the same in one app's pop-up, which today dismisses every app's. */
    @Test
    public void clearAllInAnAppPanelLeavesTheOtherApps() {
        start(ganimede.seed().putString("fav", FolderPopupFlow.FIXTURE));
        Notifications.fixture("--ei id 1");
        Notifications.post("Fuori", "out4", "fuori");
        awaitSnapshot(homeView, "the fixture's and the shell's notifications reached the app", all -> hasTag(all, "out4")
                && all.stream().anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));

        onView(withId(R.id.favourite_row)).perform(swipeRight());
        clearAllAndAwaitTheFixtureGone(NotificationKit.awaitPanel());
        assertTrue("Clear all in the fixture's pop-up dismissed the shell's notification, which it did not show", Notifications.listed("out4"));
    }

    /** Issue 254, point 5: TalkBack's «Notifiche» action is on the folder's row only while its apps have notifications. */
    @Test
    public void folderOffersTheNotificationsActionOnlyWithNotifications() {
        start(folder());
        Notifications.post("Fuori", "out5", "fuori");
        awaitSnapshot(homeView, "the shell's notification reached the app", all -> hasTag(all, "out5"));
        onView(withId(R.id.folder_row)).check((row, missing) -> {
            if (missing != null) throw missing;
            assertFalse("the folder offers «Notifiche» though its apps have none", offersNotifications(row));
        });

        Notifications.fixture("--ei id 1");
        awaitSnapshot(homeView, "the fixture's notification reached the app",
                all -> all.stream().anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
        ViewConditionIdlingResource.await("the folder's row offers «Notifiche» once the fixture has one", homeView, view -> {
            View row = view.findViewById(R.id.folder_row);
            return row != null && row.isShown() && offersNotifications(row);
        });
    }

    /** Issue 254, point 5: the action opens the folder's pop-up, the fixture's notification only, not the shell's. */
    @Test
    public void theFolderNotificationsActionOpensOnlyItsApps() {
        start(folder());
        Notifications.fixture("--ei id 1");
        Notifications.post("Fuori", "out6", "fuori");
        awaitSnapshot(homeView, "the fixture's and the shell's notifications reached the app", all -> hasTag(all, "out6")
                && all.stream().anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
        Set<String> fixture = NotifService.all().stream().filter(note -> note.getPackageName().equals(Notifications.FIXTURE))
                .map(StatusBarNotification::getKey).collect(Collectors.toSet());
        ViewConditionIdlingResource.await("the folder's row offers «Notifiche»", homeView, view -> {
            View row = view.findViewById(R.id.folder_row);
            return row != null && row.isShown() && offersNotifications(row);
        });

        onView(withId(R.id.folder_row)).perform(WidgetPanelKit.accessibility(R.id.action_notifications));
        View popup = NotificationKit.awaitPanel();
        onView(withId(R.id.notification_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the fixture's notification only, none of the shell's", fixture, WidgetPanelKit.<View>descendantsWithId(panel,
                    R.id.notification_card).stream().map(card -> (String) card.getTag(R.id.entry_key)).collect(Collectors.toSet()));
        });
        close(popup);
    }

    private static boolean offersNotifications(View row) {
        return row.createAccessibilityNodeInfo().getActionList().stream().anyMatch(action -> action.getId() == R.id.action_notifications);
    }

    /**
     * A right swipe on the folder's row that starts on its icon (bounds read from the views); 80 dp, past the 56 dp that
     * opens it. A folder has no message preview under its name: only apps preview their newest (Entries).
     */
    private static ViewAction swipeFromTheFolderIcon() {
        CoordinatesProvider from = row -> {
            Rect icon = WidgetPanelKit.bounds(row.findViewById(R.id.entry_icon));
            return new float[]{icon.exactCenterX(), icon.exactCenterY()};
        };
        CoordinatesProvider to = row -> {
            float[] start = from.calculateCoordinates(row);
            float right = WidgetPanelKit.bounds(row.getRootView()).right - 1;
            return new float[]{Math.min(start[0] + 80 * row.getResources().getDisplayMetrics().density, right), start[1]};
        };
        return new GeneralSwipeAction(Swipe.FAST, from, to, Press.FINGER);
    }

    private void clearAllAndAwaitTheFixtureGone(View popup) {
        onView(withId(R.id.notification_clear_all)).perform(click());
        awaitClosed(popup);
        Notifications.awaitSystem(() -> "the fixture's notification left after Clear all", () -> !Notifications.active(Notifications.FIXTURE, -1));
    }

    /** The favourites: one folder holding the fixture app and Clock. */
    private SharedPreferences.Editor folder() {
        return ganimede.seed().putString("fav", "f:avv").putString("folder:avv", "{\"name\":\"Avvisi\",\"where\":\"fav\",\"apps\":[\""
                + FolderPopupFlow.FIXTURE + "\",\"" + FolderPopupSizeFlow.CLOCK_APP + "\"]}");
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
