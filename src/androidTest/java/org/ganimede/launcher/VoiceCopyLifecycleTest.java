package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.NotificationKit.awaitCopies;
import static org.ganimede.launcher.NotificationKit.awaitFiles;
import static org.ganimede.launcher.NotificationKit.awaitKept;
import static org.ganimede.launcher.NotificationKit.awaitPlayers;
import static org.ganimede.launcher.NotificationKit.awaitCopyWorkers;
import static org.ganimede.launcher.NotificationKit.playAndPause;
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
import androidx.test.espresso.IdlingRegistry;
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
        try {
            if (homeView != null) {
                listener(true);
                cancelShellNotes();
                Shell.run("am force-stop " + Notifications.FIXTURE);
                awaitSnapshot(homeView, "fixture notifications removed at teardown", all -> all.stream()
                        .noneMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
                awaitCopies();
                awaitCopyWorkers();
            }
        } finally {
            Shell.run("cmd notification disallow_listener " + Notifications.LISTENER);
            if (scenario != null) scenario.close();
        }
    }

    private void cancelShellNotes() {
        long posted = System.currentTimeMillis();
        Shell.run("cmd notification post -t FixtureCleanup voice-after fixture");
        awaitSnapshot(homeView, "fresh system snapshot before cleanup", all -> all.stream()
                .anyMatch(note -> shellNote(note) && "voice-after".equals(note.getTag()) && note.getPostTime() >= posted));
        for (android.service.notification.StatusBarNotification note : NotifService.all())
            if (shellNote(note)) NotifService.dismiss(note.getKey());
        awaitSnapshot(homeView, "test shell notifications really cancelled", all -> all.stream().noneMatch(VoiceCopyLifecycleTest::shellNote));
        // Read the system's active section once, after its removal callback, rather than a shell command that does not exist.
        String dump = Shell.run("dumpsys notification");
        assertFalse("test shell notification survived cancellation: " + dump,
                NotificationDump.active(dump, line -> line.contains("pkg=com.android.shell")
                        && (line.contains("tag=voice-survivor ") || line.contains("tag=voice-after "))));
    }

    private static boolean shellNote(android.service.notification.StatusBarNotification note) {
        return "com.android.shell".equals(note.getPackageName())
                && ("voice-survivor".equals(note.getTag()) || "voice-after".equals(note.getTag()));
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
        assertFalse("the listener is connected after access went off", NotifService.link.connected());
        assertEquals("kept while not listening", 0, kept());
        listener(true);
        awaitKept("reconnected", 1);
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 1);
        onView(withId(R.id.notification_open_link)).check(matches(isDisplayed()));
        playAndPause("reconnected", panel, 0, "0:30");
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
        playAndPause("reconnected", panel, 0, "0:40");
        close(panel);
    }

    @Test public void anEndlessStreamStallsNothingAndLeavesNothing() {
        start();
        fixture("--es shape h");
        awaitKept("the endless copy started", 1);
        Shell.run("cmd notification post -t FixtureAfter voice-after fixture");
        awaitSnapshot(homeView, "notification delivered during endless copy", all -> hasTag(all, "voice-after"));
        View panel = openExpected(homeView, "voice-after");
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
            int skipped = VoicePlayer.skippedCopies;
            fixture("");
            awaitSnapshot(homeView, "replacement notes processed while open is stranded", all -> all.stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)
                            && VoicePlayer.notes(note).size() == 2));
            awaitCopySkipped(skipped);
            awaitCopies();
            assertEquals("no second copy while the provider open is stranded", 0, kept());
            events.await("block returned");
            awaitCopyWorkers();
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

    @Test public void typedProviderIsCopiedOnArrival() { typedProvider(false); }

    @Test public void typedProviderIsCopiedAtPlay() { typedProvider(true); }

    private void typedProvider(boolean play) {
        start();
        try (VoiceFixtureEvents events = new VoiceFixtureEvents()) {
            fixture("--es shape t" + (play ? " --ez refuseFirst true" : ""));
            awaitSnapshot(homeView, "typed notification delivered", all -> all.stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
            if (play) {
                events.await("refused");
                awaitCopies();
                awaitCopyWorkers();
                assertEquals("arrival refused", 0, kept());
                View panel = openExpected(homeView, "FIXTURE");
                awaitPlayers(panel, 1);
                SettingsPress.awaitReady(withId(R.id.voice_player_button));
                onView(withId(R.id.voice_player_button)).perform(click());
                awaitCopyWorkers();
                assertTrue("Play must use typed */* with cancellation", events.received("typed"));
                NotificationKit.awaitPlaying(panel, "0:30", "typed-only note plays");
                close(panel);
            } else {
                awaitCopies();
                awaitCopyWorkers();
                assertTrue("openTypedAssetFile must receive */* and a CancellationSignal", events.received("typed"));
                assertEquals("typed-only note retained whole", 1, kept());
                assertEquals("30 second WAV bytes", 480044, voiceDir().listFiles()[0].length());
            }
        }
    }

    @Test public void ordinaryPipeSourceDeathLeavesNoKeptTruncation() { ordinaryPipeDeath(false); }

    @Test public void ordinaryPipeSourceDeathAtPlayLeavesNoCacheTruncation() { ordinaryPipeDeath(true); }

    private void ordinaryPipeDeath(boolean play) {
        start();
        int pid = Process.myPid();
        View panel = null;
        try (VoiceFixtureEvents events = new VoiceFixtureEvents()) {
            long copyingAt = android.os.SystemClock.uptimeMillis();
            fixture("--es shape p" + (play ? " --ez refuseFirst true" : ""));
            awaitSnapshot(homeView, "ordinary pipe notification delivered", all -> all.stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
            if (play) {
                events.await("refused");
                awaitCopies();
                awaitCopyWorkers();
                panel = openExpected(homeView, "FIXTURE");
                awaitPlayers(panel, 1);
                SettingsPress.awaitReady(withId(R.id.voice_player_button));
                copyingAt = android.os.SystemClock.uptimeMillis();
                onView(withId(R.id.voice_player_button)).perform(click());
            }
            events.await("streaming");
            File destination = play ? new File(app().getCacheDir(), "voice") : voiceDir();
            awaitBytes(destination);
            fixture("--ez die true");
            assertTrue("source death must precede the watchdog, otherwise cancellation masks ordinary EOF",
                    android.os.SystemClock.uptimeMillis() - copyingAt < org.ganimede.launcher.core.Voice.COPY_MS);
            assertTrue("provider process was killed", Shell.run("pidof " + Notifications.FIXTURE).trim().isEmpty());
            awaitCopyWorkers();
            assertEquals("Home survives ordinary-pipe source death", String.valueOf(pid), homePid());
            assertTrue("notification must remain: cancellation would sweep away the evidence", NotifService.all().stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
            File[] files = destination.listFiles();
            assertEquals("ordinary EOF after source death must not publish a truncated note", 0, files == null ? 0 : files.length);
            if (play) NotificationKit.awaitPlaying(panel, null, "truncated audio must not play");
        } finally {
            if (panel != null) close(panel);
        }
        fixture("");
        awaitKept("BUSY released after ordinary source death", 2);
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
            awaitSnapshot(homeView, "source-death notification delivered", all -> all.stream()
                    .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
            if (play) {
                events.await("refused");
                awaitCopies();
                awaitCopyWorkers();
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
            awaitCopyWorkers();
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
        cancelShellNotes();
        awaitCopies();
        awaitKept("before the test", 0);
    }

    private void listener(boolean enabled) { NotificationKit.listener(homeView, enabled); }

    private static void fixture(String extras) { Notifications.fixture(extras); }

    /** The copy queue's completion event wakes the wait on its skip counter, including a skip already delivered. */
    private void awaitCopySkipped(int before) {
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource("copy skipped while open is stranded",
                homeView, view -> VoicePlayer.skippedCopies > before)) {
            IdlingRegistry.getInstance().register(idle);
            try {
                VoicePlayer.afterKept(() -> homeView.post(idle::isIdleNow));
                onIdle();
            } finally {
                IdlingRegistry.getInstance().unregister(idle);
            }
        }
    }

    private static void awaitBytes(File dir) {
        awaitFiles("copy has received bytes before source is stopped", dir,
                files -> Arrays.stream(files).anyMatch(file -> file.length() > 0), 5_000);
    }

    private static Context app() { return InstrumentationRegistry.getInstrumentation().getTargetContext(); }
    private static String homePid() { return Shell.run("pidof " + GanimedeRule.PKG).trim(); }
}
