package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.NotificationKit.awaitCopies;
import static org.ganimede.launcher.NotificationKit.awaitFiles;
import static org.ganimede.launcher.NotificationKit.awaitKept;
import static org.ganimede.launcher.NotificationKit.awaitPlayers;
import static org.ganimede.launcher.NotificationKit.awaitPlaying;
import static org.ganimede.launcher.NotificationKit.awaitSnapshot;
import static org.ganimede.launcher.NotificationKit.close;
import static org.ganimede.launcher.NotificationKit.hasTag;
import static org.ganimede.launcher.NotificationKit.kept;
import static org.ganimede.launcher.NotificationKit.openExpected;
import static org.ganimede.launcher.NotificationKit.voiceDir;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Process;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;

/** Rule 23: real notifications and provider, Espresso ids/actions, notification and file event idlers. */
@RunWith(AndroidJUnit4.class)
public final class VoiceCopyLifecycleTest {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View homeView;

    @After public void clean() {
        if (scenario != null) scenario.close();
        Shell.run("am force-stop " + Notifications.FIXTURE);
        Shell.run("cmd notification disallow_listener " + Notifications.LISTENER);
        Shell.run("cmd notification cancel voice-survivor");
        Shell.run("cmd notification cancel voice-after");
    }

    @Test public void keptNotesLeaveWithTheirNotificationOrWhenItTurnsSecret() {
        start();
        fixture("");
        awaitKept("the chat's two notes", 2);
        View panel = openExpected(homeView, "FIXTURE");
        onView(withId(R.id.notification_clear_all)).perform(click());
        NotificationKit.awaitClosed(panel);
        awaitSnapshot(homeView, "fixture notification dismissed", all -> all.stream()
                .noneMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
        awaitCopies();
        awaitKept("notification cancelled", 0);
        fixture("");
        awaitKept("the chat again", 2);
        fixture("--ez secret true");
        awaitCopies();
        awaitKept("the chat turned secret", 0);
    }

    @Test public void notesPostedWhileNotListeningAreKeptOnReconnect() {
        start();
        fixture("");
        awaitKept("before the listener goes off", 2);
        listener(false);
        awaitCopies();
        awaitKept("access off", 0);
        fixture("--es shape e --ei upto 3");
        assertFalse("the listener is connected after access went off", NotifService.connected);
        assertEquals("kept while not listening", 0, kept());
        listener(true);
        awaitKept("reconnected", 1);
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 1);
        onView(withId(R.id.notification_open_link)).check(matches(isDisplayed()));
        playAndPause(panel, "0:30");
        close(panel);

        fixture("--es shape e --ei upto 4");
        awaitKept("B arrived", 2);
        panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 2);
        close(panel);
        // A chat dropping older messages leaves a single, unambiguous real Play button for note B.
        fixture("--es shape e --ei upto 4 --ei from 3");
        awaitCopies();
        awaitKept("only B retained", 1);
        panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 1);
        playAndPause(panel, "0:40");
        close(panel);
    }

    @Test public void anEndlessStreamStallsNothingAndLeavesNothing() {
        start();
        fixture("--es shape h");
        awaitKept("the endless copy started", 1);
        Shell.run("cmd notification post -t FixtureAfter voice-after fixture");
        awaitSnapshot(homeView, "notification delivered during endless copy", all -> hasTag(all, "voice-after"));
        View panel = openExpected(homeView, "FixtureAfter");
        close(panel);
        awaitKept("the endless copy cut off", 0, 20_000);
        fixture("");
        awaitKept("after the cut-off", 2);
    }

    @Test public void aCopyEndingAfterItsNotificationIsDeleted() {
        start();
        fixture("--es shape s --ei upto 1");
        awaitBytes(voiceDir());
        fixture("--ez cancel true");
        awaitSnapshot(homeView, "slow note notification removed", all -> all.stream()
                .noneMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
        awaitCopies();
        awaitKept("after the notification went", 0, 15_000);
    }

    @Test public void aHungOpenStallsNothing() {
        start();
        fixture("--ei id 3");
        awaitKept("the other chat's notes", 2);
        try (VoiceFixtureEvents events = new VoiceFixtureEvents()) {
            fixture("--es shape x");
            events.await("blocked");
            awaitSnapshot(homeView, "hung note notification delivered", all -> all.stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE) && note.getId() == 1));
            fixture("--ei id 3 --ez cancel true");
            awaitKept("the sweep did not wait for the hung open", 0, 15_000);
            fixture("");
            awaitSnapshot(homeView, "replacement notes processed while open is stranded", all -> all.stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)
                            && NotificationKit.text(note).contains("Nota 40")));
            awaitCopies();
            assertEquals("no second copy while the provider open is stranded", 0, kept());
            events.await("block returned");
            fixture("");
            awaitKept("the app's notes after its open returned", 2, 20_000);
        }
    }

    @Test public void accessOffWipesKeptNotesWhenTheHomeStarts() throws Exception {
        start();
        listener(false);
        awaitCopies();
        awaitKept("access off", 0);
        try (FileOutputStream left = new FileOutputStream(new File(voiceDir(), "left"))) {
            left.write('x');
        }
        assertEquals("the leftover copy was not planted", 1, kept());
        scenario.recreate();
        homeView = WidgetPanelKit.awaitHomeFocus();
        awaitCopies();
        awaitKept("access off, the home started", 0);
    }

    @Test public void killingTheSourceDuringACopyDoesNotKillTheHome() {
        sourceDeath(false);
    }

    @Test public void killingTheSourceDuringAPlayCopyDoesNotKillTheHome() {
        sourceDeath(true);
    }

    private void sourceDeath(boolean play) {
        long started = System.currentTimeMillis();
        start();
        int pid = Process.myPid();
        assertEquals("instrumentation and home share a process", String.valueOf(pid), homePid());
        Shell.run("cmd notification post -t FixtureSurvivor voice-survivor fixture");
        awaitSnapshot(homeView, "unrelated notification before source death", all -> hasTag(all, "voice-survivor"));
        File destination = play ? new File(app().getCacheDir(), "voice") : voiceDir();
        View panel = null;
        try (VoiceFixtureEvents events = new VoiceFixtureEvents()) {
            fixture("--es shape g" + (play ? " --ez refuseFirst true" : ""));
            if (play) {
                events.await("refused");
                awaitCopies();
                assertEquals("arrival must leave no playable kept note", 0, kept());
                panel = openExpected(homeView, "FIXTURE");
                awaitPlayers(panel, 1);
                SettingsPress.awaitReady(withId(R.id.voice_player_button));
                onView(withId(R.id.voice_player_button)).perform(click());
            }
            events.await("streaming");
            awaitBytes(destination);
            Shell.run("am force-stop " + Notifications.FIXTURE);
            assertTrue("source process must actually be gone", Shell.run("pidof " + Notifications.FIXTURE).trim().isEmpty());
            awaitCopies();
            awaitFiles("failed copy leaves no partial or playable note", destination, files -> files.length == 0, 15_000);
            awaitKept("source death leaves no kept note or .part", 0, 15_000);
        }
        if (panel != null) close(panel);
        onView(withId(R.id.home_favourites)).check(matches(isDisplayed()));
        awaitSnapshot(homeView, "unrelated notifications survive source death", all -> hasTag(all, "voice-survivor")
                && all.stream().noneMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
        assertEquals("source death must not restart Home", String.valueOf(pid), homePid());
        ActivityManager manager = app().getSystemService(ActivityManager.class);
        for (ApplicationExitInfo exit : manager.getHistoricalProcessExitReasons(GanimedeRule.PKG, 0, 0))
            assertFalse("Home was killed by its provider: " + exit,
                    exit.getTimestamp() >= started && exit.getReason() == ApplicationExitInfo.REASON_DEPENDENCY_DIED);
        // Releasing BUSY after source death must allow a new copy from a restarted source.
        fixture("");
        awaitKept("fresh notes after restarting the source", 2);
    }

    private void start() {
        assertTrue(ganimede.seed().commit());
        Shell.run("am force-stop " + Notifications.FIXTURE);
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        listener(true);
        awaitCopies();
        awaitKept("before the test", 0);
    }

    private void listener(boolean enabled) {
        Shell.run("cmd notification " + (enabled ? "allow_listener " : "disallow_listener ") + Notifications.LISTENER);
        ViewConditionIdlingResource.await("notification listener connected=" + enabled, homeView,
                view -> NotifService.connected == enabled);
    }

    private static void fixture(String extras) { Notifications.fixture(extras); }

    private static void awaitBytes(File dir) {
        awaitFiles("copy has received bytes before source is stopped", dir,
                files -> Arrays.stream(files).anyMatch(file -> file.length() > 0), 5_000);
    }

    private static void playAndPause(View panel, String duration) {
        SettingsPress.awaitReady(withId(R.id.voice_player_button));
        onView(withId(R.id.voice_player_button)).perform(click());
        awaitPlaying(panel, duration, "reconnected note plays " + duration);
        onView(withId(R.id.voice_player_button)).perform(click());
        awaitPlaying(panel, null, "reconnected note pauses");
    }

    private static Context app() { return InstrumentationRegistry.getInstrumentation().getTargetContext(); }
    private static String homePid() { return Shell.run("pidof " + GanimedeRule.PKG).trim(); }
}
