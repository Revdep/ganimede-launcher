package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.List;

/**
 * F26, voice notes played in the notification pop-up and under a favourite (was e2e/sections/13-popup.sh, its playback
 * steps). The notes come from the fixture app (e2e/fixture Post: a MessagingStyle chat by “Anna” with silent WAVs of 30 s and
 * 40 s from its own provider); which note plays is read from its row, as TalkBack hears it: the button turns to “Pausa” and the
 * row shows “0:03 / 0:30”. The shell read the app's “voice plays” log and the audio service's list instead (the screen never
 * rested for UI Automator while a note played). The forms of a chat are core's VoiceTest.ListsEveryVoiceNoteInOrder.
 * Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * Two voice notes in one chat notification: a player each, one plays at a time; none when secret   twoNotesOnePlaysAtATimeNoneWhenSecret
 *   pop-up: two players                                                  players() is Messaggio vocale ×2
 *   the voice play button is a 48 dp target; the card's dismiss ✕ is too   both ≥ 48 dp - 1 each way
 *   the second note (40 s) plays, alone                                  playing() is 0:40
 *   the first (30 s) plays instead of the second                         playing() is 0:30
 *   paused: no row plays                                                 playing() is null
 *   long-press view: two players                                         the message on its own has two players
 *   secret: no player                                                    a secret post: no player in the pop-up
 * Voice notes after text and links: shape a…f, a player each, each plays   shapeA … shapeF
 *   (message k: kept notes n, before the next message arrives)           awaitKept(n) after each message
 *   shape, pop-up: n players; Open link (not b)                          players() count; “Apri link” shown
 *   shape, pop-up: note 1 plays, note 2 plays (each paused after)        playAndPause(0:30), playAndPause(0:40)
 *   shape, long-press: n players; Open link                              the message on its own: count, “Apri link”
 * A note playing while its copy is kept and the chat is re-posted: its row stays on Pause   aPlayingNoteSurvivesAQuietRePost
 *   (note A plays, copied from the chat app; the chat's notes are kept)  playing() 0:30; 2 kept (15 s)
 *   A is still playing after the re-post                                 after a quiet re-post, playing() is 0:30
 * A notification that sounds pauses the playing note: focus lost        aSoundingNotificationPausesTheNote
 *   a sounding notification paused the note                              the notification sound's focus (transient, duckable): until playing() is null; log
 *                                                                        “voice stops: focus lost -3”
 * Favourite bubble (List, preview on): a player per voice note under the fixture's name, each plays, no overlap   favouriteBubble
 *   bubble: two players                                                  until two players on the home
 *   the players sit inside the fixture's row, Calendar's row starts below it   fixture top < player 1 top, player 2 bottom ≤ fixture
 *                                                                        bottom ≤ Calendar top < Calendar bottom
 *   bubble: the second plays; the first plays instead; paused            playing() 0:40, 0:30, null
 *   the player's taps stay in the player                                 no pop-up over the home
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class VoicePlaybackFlow {
    private static final List<String> TWO = Arrays.asList("Messaggio vocale", "Messaggio vocale");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final NoticePopup popup = new NoticePopup(finger);

    @Test
    public void twoNotesOnePlaysAtATimeNoneWhenSecret() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("");
        popup.expect("FIXTURE");
        View w = popup.window();
        Windows.until(() -> "pop-up players: " + NoticePopup.players(w), () -> NoticePopup.players(w).equals(TWO));
        assertTrue("the voice play button is under 48 dp", Windows.onMain(() -> target48(NoticePopup.buttons(w).get(0))));
        assertTrue("the dismiss ✕ is under 48 dp", Windows.onMain(() -> target48(Windows.all(w,
                v -> "Ignora".contentEquals(String.valueOf(v.getContentDescription()))).get(0)))); // issue 064
        popup.tapPlayer(() -> w, 1);
        Windows.until(() -> "the second note does not play: " + NoticePopup.playing(w), () -> "0:40".equals(NoticePopup.playing(w)));
        popup.tapPlayer(() -> w, 0);
        Windows.until(() -> "the first does not play instead: " + NoticePopup.playing(w), () -> "0:30".equals(NoticePopup.playing(w)));
        popup.tapPlayer(() -> w, 0);
        Windows.until(() -> "a note still plays after the pause: " + NoticePopup.playing(w), () -> NoticePopup.playing(w) == null);
        View one = popup.longPress("Anna");
        Windows.until(() -> "long-press view players: " + NoticePopup.players(one), () -> NoticePopup.players(one).size() == 2);
        popup.closeBoth(one);

        popup.wipe();
        Notifications.voice("--ez secret true");
        popup.expect("FIXTURE");
        assertEquals("a secret notification shows players", List.of(), Windows.onMain(() -> NoticePopup.players(popup.window())));
        popup.close();
    }

    // Telegram re-posts one chat notification with a message more at each arrival: the fixture does the same, shape by shape
    // (Post.java: a text with a link before the notes, no link, a bare link right before note A, a link then one note, the
    // app revoking its earlier notes' grants before each re-post, a link carrying a preview image). Issue 083.
    @Test public void shapeA() throws Exception { shape("a", "ttnn"); }
    @Test public void shapeB() throws Exception { shape("b", "tnn"); }
    @Test public void shapeC() throws Exception { shape("c", "ttnn"); }
    @Test public void shapeD() throws Exception { shape("d", "tn"); }
    @Test public void shapeE() throws Exception { shape("e", "ttnn"); }
    @Test public void shapeF() throws Exception { shape("f", "ttnn"); }

    /** chat: the shape's messages, t a text, n a note; each note kept before the next message arrives, as on a phone. */
    private void shape(String shape, String chat) throws Exception {
        popup.start(ganimede, ganimede.seed());
        for (int k = 1; k <= chat.length(); k++) {
            int notes = chat.substring(0, k).replace("t", "").length();
            Notifications.voice("--es shape " + shape + " --ei upto " + k);
            NoticePopup.awaitKept(shape + ", message " + k, notes);
        }
        int want = chat.replace("t", "").length();
        boolean link = !shape.equals("b");
        popup.expect("FIXTURE");
        View w = popup.window();
        Windows.until(() -> shape + ", pop-up players: " + NoticePopup.players(w), () -> NoticePopup.players(w).size() == want);
        if (link) assertTrue(shape + ", pop-up: no Open link", Windows.onMain(() -> Windows.hasPrefix(w, "Apri link")));
        popup.playAndPause(shape + ", pop-up", () -> w, 0, "0:30");
        if (want == 2) popup.playAndPause(shape + ", pop-up", () -> w, 1, "0:40");
        View one = popup.longPress("Anna");
        Windows.until(() -> shape + ", long-press players: " + NoticePopup.players(one), () -> NoticePopup.players(one).size() == want);
        if (link) assertTrue(shape + ", long-press: no Open link", Windows.onMain(() -> Windows.hasPrefix(one, "Apri link")));
        popup.closeBoth(one);
    }

    @Test
    public void aPlayingNoteSurvivesAQuietRePost() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("--es shape s"); // the slow note takes 5 s to copy: note A is not kept yet
        popup.expect("FIXTURE");
        View w = popup.window();
        Windows.until(() -> "players before playing: " + NoticePopup.players(w), () -> NoticePopup.players(w).size() == 2);
        popup.tapPlayer(() -> w, 1);
        Windows.until(() -> "note A did not play (copied from the chat app): " + NoticePopup.playing(w), () -> "0:30".equals(NoticePopup.playing(w)));
        NoticePopup.awaitKept("the chat's notes while A plays", 2, 15_000);
        Notifications.voice("--es shape s --ez quiet true"); // silent, as a chat app updating a shown notification
        Windows.until(() -> "the note stopped with the re-post", () -> "0:30".equals(NoticePopup.playing(w)));
        popup.close();
    }

    @Test
    public void aSoundingNotificationPausesTheNote() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("--es shape s");
        popup.expect("FIXTURE");
        View w = popup.window();
        Windows.until(() -> "players before playing: " + NoticePopup.players(w), () -> NoticePopup.players(w).size() == 2);
        popup.tapPlayer(() -> w, 1);
        Windows.until(() -> "note A did not play: " + NoticePopup.playing(w), () -> "0:30".equals(NoticePopup.playing(w)));
        Shell.run("logcat -c");
        // What a sounding notification does to the audio: Android's notification sound asks a transient, duckable focus.
        // Asked here as the system asks it: whether an emulator plays the sound at all (CI: no audio, silent ringer,
        // Android 15's cooldown) is the platform's business, the note's reaction to the loss is the app's.
        android.media.AudioManager audio = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getSystemService(android.media.AudioManager.class);
        android.media.AudioFocusRequest sound = new android.media.AudioFocusRequest.Builder(
                android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        assertEquals("the notification sound's focus was not granted", android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
                audio.requestAudioFocus(sound));
        try {
            Windows.until(() -> "the note did not pause on the sound", () -> NoticePopup.playing(w) == null);
        } finally {
            audio.abandonAudioFocusRequest(sound);
        }
        String log = Shell.run("logcat -d -s Ganimede:I");
        assertTrue("the note stopped, not for the sound: " + log.substring(Math.max(0, log.length() - 600)), log.contains("voice stops: focus lost -3"));
        popup.close();
    }

    @Test
    public void favouriteBubble() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.voice("");
        String fixture = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
        ganimede.prefs().edit().putBoolean("notif_preview", true).putString("fav", fixture + "\n"
                + "com.google.android.calendar/com.android.calendar.AllInOneActivity\n"
                + "com.google.android.deskclock/com.android.deskclock.DeskClock\n"
                + "com.google.android.contacts/com.android.contacts.activities.PeopleActivity").commit();
        ganimede.launchHome();
        Windows.until(() -> "bubble players: " + NoticePopup.players(Windows.activityWindow()),
                () -> Windows.activityWindow() != null && NoticePopup.players(Windows.activityWindow()).equals(TWO));
        int[] edges = Windows.onMain(() -> {
            View home = Windows.activityWindow();
            List<View> b = NoticePopup.buttons(home);
            int[] f = rowEdges(home, "Fixture"), c = rowEdges(home, "Calendar"), p1 = edges(b.get(0)), p2 = edges(b.get(1));
            return new int[]{f[0], f[1], c[0], c[1], p1[0], p2[1]};
        });
        assertTrue("overlap: fixture row " + edges[0] + "-" + edges[1] + ", players " + edges[4] + "-" + edges[5]
                        + ", Calendar row " + edges[2] + "-" + edges[3],
                edges[0] < edges[4] && edges[5] <= edges[1] && edges[1] <= edges[2] && edges[2] < edges[3]);
        java.util.function.Supplier<View> home = Windows::activityWindow;
        popup.tapPlayer(home, 1);
        Windows.until(() -> "bubble: the second does not play", () -> "0:40".equals(NoticePopup.playing(home.get())));
        popup.tapPlayer(home, 0);
        Windows.until(() -> "bubble: the first does not play instead", () -> "0:30".equals(NoticePopup.playing(home.get())));
        popup.tapPlayer(home, 0);
        Windows.until(() -> "bubble: a note still plays after the pause", () -> NoticePopup.playing(home.get()) == null);
        assertNull("a tap on a player opened the pop-up", Windows.onMain(() -> Windows.popupStarting("Notifiche")));
    }

    /** Main thread: top and bottom on screen of the row described “name…” (notification counts follow the name). */
    private static int[] rowEdges(View home, String name) {
        for (View v : Windows.all(home, x -> String.valueOf(x.getContentDescription()).startsWith(name))) return edges(v);
        throw new AssertionError("no row described " + name);
    }

    private static int[] edges(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new int[]{at[1], at[1] + v.getHeight()};
    }

    private static boolean target48(View v) {
        float dp = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;
        return v.getWidth() >= 48 * dp - 1 && v.getHeight() >= 48 * dp - 1;
    }
}
