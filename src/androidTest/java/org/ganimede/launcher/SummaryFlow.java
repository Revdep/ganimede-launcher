package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.NotificationKit.awaitClosed;
import static org.ganimede.launcher.NotificationKit.awaitCopies;
import static org.ganimede.launcher.NotificationKit.awaitSnapshot;
import static org.ganimede.launcher.NotificationKit.close;
import static org.ganimede.launcher.NotificationKit.open;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

import java.io.File;
import java.util.Set;

/**
 * F25, the notification summary holding posts back (was e2e/sections/13-popup.sh, its two summary steps). Each check of the
 * shell steps, and the assertion that replaced it:
 * <pre>
 * Summary on: a non-urgent post of a chosen app is held back, other apps are not      holdsAChosenAppsPostNotOthers
 *   the post was snoozed for the summary (counter +1)                                awaitSnapshot(summary_count == c0 + 1)
 *   it left the active list                                                          until the system no longer lists it
 *   sees “CLOCK” (Clock is not in summary_apps: shown at once)                       an app-name label “CLOCK” in the pop-up
 *   the held post is absent from the pop-up                                          no TitoloRiep in that pop-up
 *   the held key is stored in the prefs                                              awaitSnapshot(summary_held holds "|tag|")
 * Summary holds a chat with voice notes: they are kept before it is snoozed           holdsAChatAfterKeepingItsNotes
 *   the chat was held for the summary                                                awaitSnapshot(summary_count == c0 + 1)
 *   both its notes were kept before it was snoozed                                   the keeper's completion callback, then 2 notes kept, no .part left
 * </pre>
 * Not here, as before: a re-post of a held key (Android keeps a snoozed key silent; `cmd notification unsnooze` is denied to
 * the shell: core's SummaryTest.testNotificationNotSnoozedTwice), an alarm-category post (the shell can't set a category), the
 * chat app cancelling a held chat (Android lists it as snoozed until the hold ends).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class SummaryFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;
    private View homeView;

    @After public void closeHome() {
        Notifications.noClock();
        if (home != null) home.close();
    }

    @Test
    public void holdsAChosenAppsPostNotOthers() {
        start(ganimede.seed().putBoolean("summary", true).putStringSet("summary_apps", Set.of("com.android.shell")));
        int c0 = ganimede.live().getInt("summary_count", 0);
        String tag = "sum" + System.currentTimeMillis(); // Android keeps an earlier snoozed key silent for hours.
        Shell.run("cmd notification post -t TitoloRiep " + tag + " uno");
        awaitSnapshot(homeView, "post counted for the summary", all -> ganimede.live().getInt("summary_count", 0) == c0 + 1);
        Notifications.awaitSystem(() -> "held post still in the active list", () -> !Notifications.listed(tag));
        Notifications.timer(); // Clock is not in summary_apps: shown at once.
        awaitSnapshot(homeView, "Clock reached the app's notification snapshot", all -> all.stream()
                .anyMatch(s -> s.getPackageName().equals("com.google.android.deskclock")));
        View popup = open();
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("Clock is missing from the pop-up", WidgetPanelKit.descendants(view, TextView.class).stream()
                    .anyMatch(text -> text.getId() == R.id.notification_app_name && text.getText().toString().startsWith("CLOCK")));
            assertFalse("the held post is shown", WidgetPanelKit.descendants(view, TextView.class).stream()
                    .anyMatch(text -> text.getText().toString().startsWith("TitoloRiep")));
        });
        close(popup);
        awaitSnapshot(homeView, "held key stored in preferences", all -> ganimede.live().getStringSet("summary_held", Set.of()).stream()
                .anyMatch(key -> key.contains("|" + tag + "|")));
    }

    @Test
    public void holdsAChatAfterKeepingItsNotes() {
        start(ganimede.seed().putBoolean("summary", true).putBoolean("summary_skip_chats", false)
                .putStringSet("summary_apps", Set.of(Notifications.FIXTURE)));
        int c0 = ganimede.live().getInt("summary_count", 0);
        // A fresh id: snoozing keeps the key silent and revokes the chat app's audio grants (issue 083).
        Notifications.fixture("--es shape s --ei id " + (System.currentTimeMillis() / 1000 % 1_000_000));
        awaitSnapshot(homeView, "chat counted for the summary", all -> ganimede.live().getInt("summary_count", 0) == c0 + 1);
        awaitCopies();
        assertEquals("both voice notes kept before snoozing", 2, NotificationKit.kept());
        File[] partial = NotificationKit.voiceDir().listFiles(f -> f.getName().endsWith(".part"));
        assertTrue("both copies completed", partial == null || partial.length == 0);
    }

    private void start(SharedPreferences.Editor prefs) {
        // Keep the summary off during cleanup, so the real setup post can reach the notification snapshot.
        assertTrue(prefs.putBoolean("summary", false).commit());
        home = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        Notifications.listenerOn();
        // A real post makes the initial, throttled read observable even if the system list started empty.
        Notifications.post("SummarySetup", "summary-setup", "setup");
        awaitSnapshot(homeView, "initial notification snapshot read", all -> all.stream()
                .anyMatch(s -> "summary-setup".equals(s.getTag())));
        View popup = open();
        onView(withId(R.id.notification_clear_all)).perform(click());
        awaitClosed(popup);
        Notifications.noClock();
        Notifications.awaitSystem(() -> "fixture notifications left after Clear all",
                () -> !Notifications.active(Notifications.FIXTURE, -1) && !Notifications.listed("summary-setup"));
        awaitCopies();
        if (NotificationKit.kept() > 0) {
            Notifications.listenerOff();
            awaitSnapshot(homeView, "listener disconnected", all -> !NotifService.link.connected());
            awaitCopies();
            assertEquals("kept notes removed after access off", 0, NotificationKit.kept());
            Notifications.listenerOn();
        }
        assertEquals("no kept notes before the test", 0, NotificationKit.kept());
        assertTrue(ganimede.prefs().edit().putBoolean("summary", true).commit());
    }
}
