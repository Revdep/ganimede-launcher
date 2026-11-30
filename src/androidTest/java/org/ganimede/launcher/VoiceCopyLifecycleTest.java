package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;

/**
 * F27, the private copies of voice notes (no_backup/voice): kept on arrival, deleted with their notification, never left half,
 * never stalling the queue (was e2e/sections/13-popup.sh, its copy steps). The rules are core's VoiceTest and
 * LimitedInputStreamTest; here the real queue, watchdog and files. The copies are counted in the app's own storage, read in
 * its process (the shell read them with run-as). Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * (end of the shapes loop) the last chat's two notes are kept privately; notification cancelled: its kept notes are deleted;
 *   the chat turned secret: its kept notes are deleted                  keptNotesLeaveWithTheirNotificationOrWhenItTurnsSecret
 * Voice notes posted while the listener was off are kept when it reconnects   notesPostedWhileNotListeningAreKeptOnReconnect
 *   access off: the kept notes are deleted                              listener off: until 0 kept
 *   nothing kept while not listening                                    Android says unbound, and 0 kept
 *   reconnected: note A is kept                                         listener on: until 1 kept
 *   reconnected, pop-up: 2 players; Open link; note 1 plays; note 2 plays   as VoicePlaybackFlow's shapes
 * A voice note whose stream never ends stalls nothing and leaves nothing   anEndlessStreamStallsNothingAndLeavesNothing
 *   sees “TitoloDopo” (the notifications are still read while that copy hangs)   expect(TitoloDopo)
 *   the endless copy was cut off, no half left                          until 0 kept (20 s)
 *   after the cut-off, new notes are kept again                         until 2 kept
 * A note still being copied when its notification goes leaves no copy behind   aCopyEndingAfterItsNotificationIsDeleted
 *   (the slow note's copy started)                                      until 1 kept (its half)
 *   the copy that ended after its notification went is deleted         cancelled: until 0 kept (15 s)
 * A note whose app does not open it stalls nothing; that app's notes wait until the open returns   aHungOpenStallsNothing
 *   (the other chat's notes were kept; the hung note's notification was posted)   until 2 kept; until the system lists id 1
 *   the queue gave up the hung open at about 11 s, not 20: the sweep behind it ran   id 3 cancelled: until 0 kept (15 s)
 *   the app's next notes are not copied while its open hangs (the app logged the skip)   until the log says “voice copy
 *                                                                       skipped”, and 0 kept
 *   re-posted until its open returned: the app's notes are kept again   re-posted until 2 kept (20 s)
 * Notification access off: kept voice notes are wiped when the home starts   accessOffWipesKeptNotesWhenTheHomeStarts
 *   (the leftover copy planted while the home was not running)          a file in no_backup/voice: 1 kept
 *   access off: no kept note survives the home's start                  the home launched again: until 0 kept
 * </pre>
 * The skip has no state of its own to wait for: the app's log line, written for this check, is it (as in the shell step).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class VoiceCopyLifecycleTest {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final NoticePopup popup = new NoticePopup(new Finger());

    @Test
    public void keptNotesLeaveWithTheirNotificationOrWhenItTurnsSecret() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("");
        NoticePopup.awaitKept("the chat's two notes", 2);
        popup.wipe();
        NoticePopup.awaitKept("notification cancelled", 0);
        Notifications.voice("");
        NoticePopup.awaitKept("the chat again", 2);
        Notifications.voice("--ez secret true");
        NoticePopup.awaitKept("the chat turned secret", 0);
    }

    @Test
    public void notesPostedWhileNotListeningAreKeptOnReconnect() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("");
        NoticePopup.awaitKept("before the listener goes off", 2);
        Notifications.listenerOff();
        NoticePopup.awaitKept("access off", 0);
        Notifications.voice("--es shape e --ei upto 3"); // text, link, note A: nobody listening
        // the copy is the bound listener's work: with Android saying it is unbound, nothing can have been kept, whatever the wait
        assertFalse("the listener is bound after access went off", Notifications.bound());
        assertEquals("kept while not listening", 0, NoticePopup.kept());
        Notifications.listenerOn();
        NoticePopup.awaitKept("reconnected", 1);
        Notifications.voice("--es shape e --ei upto 4"); // B arrives, A's grant withdrawn
        NoticePopup.awaitKept("B arrived", 2);
        popup.expect("FIXTURE");
        View w = popup.window();
        Windows.until(() -> "reconnected, pop-up players: " + NoticePopup.players(w), () -> NoticePopup.players(w).size() == 2);
        assertTrue("reconnected, pop-up: no Open link", Windows.onMain(() -> Windows.hasPrefix(w, "Apri link")));
        popup.playAndPause("reconnected, pop-up", () -> w, 0, "0:30");
        popup.playAndPause("reconnected, pop-up", () -> w, 1, "0:40");
        popup.close();
    }

    @Test
    public void anEndlessStreamStallsNothingAndLeavesNothing() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("--es shape h");
        Notifications.post("TitoloDopo", "tagdopo", "parola");
        popup.expect("TitoloDopo"); // the notifications are still read while that copy hangs
        popup.close();
        NoticePopup.awaitKept("the endless copy", 0, 20_000);
        Notifications.voice(""); // the chat's notification again, now with two good notes: the copying thread is free
        NoticePopup.awaitKept("after the cut-off", 2);
    }

    @Test
    public void aCopyEndingAfterItsNotificationIsDeleted() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("--es shape s");
        NoticePopup.awaitKept("the slow note's copy did not start", 1, 5_000);
        Notifications.fixture("--ez cancel true"); // gone while the copy runs (about 5 s)
        NoticePopup.awaitKept("after the notification went", 0, 15_000);
    }

    @Test
    public void aHungOpenStallsNothing() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("--ei id 3");
        NoticePopup.awaitKept("the other chat's notes", 2);
        Notifications.fixture("--es shape x"); // its open fails only after 20 s
        // Android holds a post for the assistant and lets a later cancel overtake it: cancelled only once it is posted
        Shell.until(() -> "the hung note's notification was not posted", () -> Notifications.active(Notifications.FIXTURE, 1));
        Notifications.fixture("--ei id 3 --ez cancel true"); // its sweep is queued behind that open
        NoticePopup.awaitKept("the sweep waited for the hung open", 0, 15_000);
        Shell.run("logcat -c");
        Notifications.fixture(""); // the chat again, two good notes, queued after the open was given up
        Shell.until(() -> "no skip logged while the app's open hangs", () -> Shell.run("logcat -d -s Ganimede:I").contains("voice copy skipped"));
        assertEquals("copied while the app's open still hangs", 0, NoticePopup.kept());
        Shell.until(20_000, () -> "the app's notes are not kept after its open returned: " + NoticePopup.kept(), () -> {
            Notifications.fixture("");
            return NoticePopup.kept() == 2;
        });
    }

    @Test
    public void accessOffWipesKeptNotesWhenTheHomeStarts() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.listenerOff();
        NoticePopup.awaitKept("access off", 0); // that deletion done before the leftover is planted
        File dir = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getNoBackupFilesDir(), "voice");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        try (FileOutputStream left = new FileOutputStream(new File(dir, "left"))) { // left while the home was not running
            left.write('x');
        }
        assertEquals("the leftover copy was not planted", 1, NoticePopup.kept());
        ganimede.launchHome();
        NoticePopup.awaitKept("access off, the home started", 0);
        Notifications.listenerOn();
    }
}
