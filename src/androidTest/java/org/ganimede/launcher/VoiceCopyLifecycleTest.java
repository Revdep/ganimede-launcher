package org.ganimede.launcher;

import static org.ganimede.launcher.NotificationKit.awaitKept;
import static org.ganimede.launcher.NotificationKit.awaitPlayers;
import static org.ganimede.launcher.NotificationKit.close;
import static org.ganimede.launcher.NotificationKit.kept;
import static org.ganimede.launcher.NotificationKit.openExpected;
import static org.ganimede.launcher.NotificationKit.playAndPause;
import static org.ganimede.launcher.NotificationKit.voiceDir;
import static org.ganimede.launcher.NotificationKit.wipe;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;

/** Lifecycle of private voice-note copies, synchronized by notification events and filesystem events. */
@RunWith(AndroidJUnit4.class)
public final class VoiceCopyLifecycleTest {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View homeView;

    @After public void clean() {
        if (scenario != null) scenario.close();
        Notifications.fixture("--ez cancel true");
        Notifications.listenerOn();
    }

    @Test
    public void keptNotesLeaveWithTheirNotificationOrWhenItTurnsSecret() {
        start(ganimede.seed());
        Notifications.voice("");
        awaitKept("the chat's two notes", 2);
        wipe();
        awaitKept("notification cancelled", 0);
        Notifications.voice("");
        awaitKept("the chat again", 2);
        Notifications.voice("--ez secret true");
        awaitKept("the chat turned secret", 0);
    }

    @Test
    public void notesPostedWhileNotListeningAreKeptOnReconnect() {
        start(ganimede.seed());
        Notifications.voice("");
        awaitKept("before the listener goes off", 2);
        Notifications.listenerOff();
        awaitKept("access off", 0);
        Notifications.voice("--es shape e --ei upto 3");
        assertFalse("the listener is bound after access went off", Notifications.bound());
        assertEquals("kept while not listening", 0, kept());
        Notifications.listenerOn();
        awaitKept("reconnected", 1);
        Notifications.voice("--es shape e --ei upto 4");
        awaitKept("B arrived", 2);

        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 2);
        assertTrue("reconnected, pop-up: no Open link",
                !WidgetPanelKit.descendantsWithId(panel, R.id.notification_open_link).isEmpty());
        playAndPause("reconnected, pop-up", panel, 0, "0:30");
        playAndPause("reconnected, pop-up", panel, 1, "0:40");
        close(panel);
    }

    @Test
    public void anEndlessStreamStallsNothingAndLeavesNothing() {
        start(ganimede.seed());
        Notifications.voice("--es shape h");
        Notifications.post("TitoloDopo", "tagdopo", "parola");
        View panel = openExpected(homeView, "TitoloDopo");
        close(panel);
        awaitKept("the endless copy", 0, 20_000);
        Notifications.voice("");
        awaitKept("after the cut-off", 2);
    }

    @Test
    public void aCopyEndingAfterItsNotificationIsDeleted() {
        start(ganimede.seed());
        Notifications.voice("--es shape s");
        awaitKept("the slow note's copy did not start", 1, 5_000);
        Notifications.fixture("--ez cancel true");
        awaitKept("after the notification went", 0, 15_000);
    }

    @Test
    public void aHungOpenStallsNothing() {
        start(ganimede.seed());
        Notifications.voice("--ei id 3");
        awaitKept("the other chat's notes", 2);
        Notifications.fixture("--es shape x");
        Notifications.awaitSystem(() -> "the hung note's notification was not posted",
                () -> Notifications.active(Notifications.FIXTURE, 1));
        Notifications.fixture("--ei id 3 --ez cancel true");
        awaitKept("the sweep waited for the hung open", 0, 15_000);
        Shell.run("logcat -c");
        Notifications.fixture("");
        Notifications.awaitSystem(() -> "no skip logged while the app's open hangs",
                () -> Shell.run("logcat -d -s Ganimede:I").contains("voice copy skipped"));
        assertEquals("copied while the app's open still hangs", 0, kept());
        Notifications.awaitSystem(() -> "the hung open did not return", () -> Shell.run("logcat -d -s GanimedeFixture:I").contains("block returned"));
        Notifications.fixture("");
        awaitKept("the app's notes after its open returned", 2, 20_000);
    }

    @Test
    public void accessOffWipesKeptNotesWhenTheHomeStarts() throws Exception {
        start(ganimede.seed());
        Notifications.listenerOff();
        awaitKept("access off", 0);
        File dir = voiceDir();
        try (FileOutputStream left = new FileOutputStream(new File(dir, "left"))) {
            left.write('x');
        }
        assertEquals("the leftover copy was not planted", 1, kept());
        scenario.recreate();
        homeView = WidgetPanelKit.awaitHomeFocus();
        awaitKept("access off, the home started", 0);
        Notifications.listenerOn();
    }

    private void start(SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        NotificationKit.cleanStart(homeView);
    }
}
