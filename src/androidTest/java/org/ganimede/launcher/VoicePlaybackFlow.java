package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.ganimede.launcher.NotificationKit.awaitCopies;
import static org.ganimede.launcher.NotificationKit.awaitKept;
import static org.ganimede.launcher.NotificationKit.awaitPlayers;
import static org.ganimede.launcher.NotificationKit.awaitPlaying;
import static org.ganimede.launcher.NotificationKit.clickPlayer;
import static org.ganimede.launcher.NotificationKit.close;
import static org.ganimede.launcher.NotificationKit.kept;
import static org.ganimede.launcher.NotificationKit.openExpected;
import static org.ganimede.launcher.NotificationKit.playAndPause;
import static org.ganimede.launcher.NotificationKit.wipe;

import android.app.Activity;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.graphics.Rect;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** Voice-note players in notification views: layout, exclusivity, pause and retained copies. */
@RunWith(AndroidJUnit4.class)
public final class VoicePlaybackFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View homeView;

    @After public void clean() {
        if (scenario != null) scenario.close();
        Notifications.fixture("--ez cancel true");
        Notifications.noClock();
    }

    @Test
    public void twoNotesOnePlaysAtATimeNoneWhenSecret() {
        start(ganimede.seed());
        Notifications.voice("");
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 2);
        assertEquals(List.of("Messaggio vocale", "Messaggio vocale"), playerTexts(panel));
        assertTrue("the voice play button is under 48 dp", target48(WidgetPanelKit.<View>descendantsWithId(panel, R.id.voice_player_button).get(0)));
        assertTrue("the dismiss ✕ is under 48 dp", target48(WidgetPanelKit.<View>descendantsWithId(panel, R.id.notification_dismiss).get(0)));
        clickPlayer(panel, 1);
        awaitPlaying(panel, "0:40", "the second note does not play");
        clickPlayer(panel, 0);
        awaitPlaying(panel, "0:30", "the first does not play instead");
        clickPlayer(panel, 0);
        awaitPlaying(panel, null, "a note still plays after the pause");

        View detail = openDetail(panel);
        awaitPlayers(detail, 2);
        closeBoth(detail, panel);

        wipe();
        Notifications.voice("--ez secret true");
        panel = openExpected(homeView, "FIXTURE");
        assertEquals("a secret notification shows players", 0, WidgetPanelKit.descendantsWithId(panel, R.id.voice_player).size());
        close(panel);
    }

    @Test public void shapeA() { shape("a", "ttnn"); }
    @Test public void shapeB() { shape("b", "tnn"); }
    @Test public void shapeC() { shape("c", "ttnn"); }
    @Test public void shapeD() { shape("d", "tn"); }
    @Test public void shapeE() { shape("e", "ttnn"); }
    @Test public void shapeF() { shape("f", "ttnn"); }

    // Issue 083, reopened: a group chat (title, a sender per message), the note in the middle, a text after it.
    @Test public void groupNoteInTheMiddleHasItsPlayer() { group("m", ""); }
    @Test public void groupNoteWhoseGrantWasRevokedAtTheNextTextStillHasItsPlayer() { group("n", ""); }
    @Test public void groupNoteTypedAsTelegramDoesHasItsPlayer() { group("m", " --es mime audio/ogg"); }

    // Issue 083, the race: the copy queue is busy with another app's chat, so the note's post and the text re-post that follows
    // (the app revoked the note's grant meanwhile) are both waiting. The re-post replaces the note's post in the queue
    // (VoicePlayer.WAITING keeps one per key), and the copy then runs on a post whose grant is gone.
    @Test
    public void groupNoteReplacedInTheQueueByTheNextTextStillIsKept() {
        start(ganimede.seed());
        Notifications.voice("--es shape s --ei id 2"); // slow.wav: the copy thread is held for seconds
        Notifications.voice("--es shape n --ei upto 2");
        Notifications.voice("--es shape n --ei upto 3");
        awaitKept("the slow chat's two notes and the group's note, with no wait between the group's posts", 3, 40_000);
        Notifications.fixture("--ei id 2 --ez cancel true");
        awaitKept("the group's note alone", 1);
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 1);
        playAndPause("race, pop-up", panel, 0, "0:30");
        close(panel);
    }

    // Issue 083, Telegram open on another chat (NotificationsController): the chat comes on its low-importance "in app"
    // channel, the note first without its audio (not downloaded yet); when the download ends Telegram re-posts the same
    // notification (same id, so same key) with the note's audio/ogg uri.
    private static final String IN_APP = "--es shape b --ei upto 2 --ez inapp true --es mime audio/ogg";

    @Test
    public void lowImportanceNoteRePostedWithItsAudioGetsItsPlayer() {
        close(inAppNoteWithoutAudio());
        Notifications.voice(IN_APP);
        awaitKept("the note re-posted with its audio, pop-up closed", 1);
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 1);
        playAndPause("in app, pop-up", panel, 0, "0:30");
        View detail = openDetail(panel);
        awaitPlayers(detail, 1);
        playAndPause("in app, long-press", detail, 0, "0:30");
        closeBoth(detail, panel);
    }

    @Test
    public void rePostWithAudioWhileThePopUpIsOpenShowsThePlayer() {
        View panel = inAppNoteWithoutAudio();
        Notifications.voice(IN_APP);
        awaitKept("the note re-posted with its audio, pop-up open", 1);
        awaitPlayers(panel, 1);
        assertTrue("the pop-up closed at the re-post", panel.isAttachedToWindow());
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed()));
        assertEquals("the re-post is the same notification: one card", 1,
                WidgetPanelKit.descendantsWithId(panel, R.id.notification_card).size());
        playAndPause("in app, open pop-up", panel, 0, "0:30");
        close(panel);
    }

    /** "Ciao" and a note without its audio on the "in app" channel, the pop-up open on it: no player, no copy. */
    private View inAppNoteWithoutAudio() {
        start(ganimede.seed());
        Notifications.voice(IN_APP + " --ez nouri true");
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 0);
        awaitCopies();
        assertEquals("a note without its audio was kept", 0, kept());
        return panel;
    }

    private void group(String shape, String extras) {
        start(ganimede.seed());
        for (int k = 1; k <= 3; k++) {
            Notifications.voice("--es shape " + shape + " --ei upto " + k + extras);
            awaitKept(shape + ", group message " + k, k == 1 ? 0 : 1);
        }
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 1);
        playAndPause(shape + ", pop-up", panel, 0, "0:30");
        View detail = openDetail(panel);
        awaitPlayers(detail, 1);
        playAndPause(shape + ", long-press", detail, 0, "0:30");
        closeBoth(detail, panel);
    }

    private void shape(String shape, String chat) {
        start(ganimede.seed());
        for (int k = 1; k <= chat.length(); k++) {
            int notes = chat.substring(0, k).replace("t", "").length();
            Notifications.voice("--es shape " + shape + " --ei upto " + k);
            awaitKept(shape + ", message " + k, notes);
        }
        int want = chat.replace("t", "").length();
        boolean link = !shape.equals("b");
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, want);
        if (link) assertTrue(shape + ", pop-up: no Open link",
                !WidgetPanelKit.descendantsWithId(panel, R.id.notification_open_link).isEmpty());
        playAndPause(shape + ", pop-up", panel, 0, "0:30");
        if (want == 2) playAndPause(shape + ", pop-up", panel, 1, "0:40");

        View detail = openDetail(panel);
        awaitPlayers(detail, want);
        if (link) assertTrue(shape + ", long-press: no Open link",
                !WidgetPanelKit.descendantsWithId(detail, R.id.notification_open_link).isEmpty());
        closeBoth(detail, panel);
    }

    @Test
    public void aPlayingNoteSurvivesAQuietRePost() {
        start(ganimede.seed());
        Notifications.voice("--es shape s");
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 2);
        clickPlayer(panel, 1);
        awaitPlaying(panel, "0:30", "note A did not play (copied from the chat app)");
        awaitKept("the chat's notes while A plays", 2);
        Notifications.voice("--es shape s --ez quiet true");
        awaitPlaying(panel, "0:30", "the note stopped with the re-post");
        close(panel);
    }

    @Test
    public void aSoundingNotificationPausesTheNote() {
        start(ganimede.seed());
        Notifications.voice("--es shape s");
        View panel = openExpected(homeView, "FIXTURE");
        awaitPlayers(panel, 2);
        clickPlayer(panel, 1);
        awaitPlaying(panel, "0:30", "note A did not play");
        Shell.run("logcat -c");

        AudioManager audio = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getSystemService(AudioManager.class);
        AudioFocusRequest sound = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        assertEquals("the notification sound's focus was not granted", AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
                audio.requestAudioFocus(sound));
        try {
            awaitPlaying(panel, null, "the note did not pause on the sound");
        } finally {
            audio.abandonAudioFocusRequest(sound);
        }
        String log = Shell.run("logcat -d -s Ganimede:I");
        assertTrue("the note stopped, not for the sound: " + log.substring(Math.max(0, log.length() - 600)),
                log.contains("voice stops: focus lost -3"));
        close(panel);
    }

    @Test
    public void favouriteBubble() {
        start(ganimede.seed());
        Notifications.voice("");
        String fixture = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
        assertTrue(ganimede.prefs().edit().putBoolean("notif_preview", true).putString("fav", fixture + "\n"
                + "com.google.android.calendar/com.android.calendar.AllInOneActivity\n"
                + "com.google.android.deskclock/com.android.deskclock.DeskClock\n"
                + "com.google.android.contacts/com.android.contacts.activities.PeopleActivity").commit());
        scenario.recreate();
        homeView = WidgetPanelKit.awaitHomeFocus();
        awaitPlayers(homeView, 2);

        // the favourites in the order they were saved: the fixture app first, then Calendar
        View fixtureRow = WidgetPanelKit.capture(WidgetPanelKit.nth(R.id.favourite_row, R.id.home_screen, 0));
        View calendarRow = WidgetPanelKit.capture(WidgetPanelKit.nth(R.id.favourite_row, R.id.home_screen, 1));
        List<View> buttons = WidgetPanelKit.descendantsWithId(fixtureRow, R.id.voice_player_button);
        Rect fixtureEdges = WidgetPanelKit.bounds(fixtureRow), calendarEdges = WidgetPanelKit.bounds(calendarRow);
        Rect first = WidgetPanelKit.bounds(buttons.get(0)), second = WidgetPanelKit.bounds(buttons.get(1));
        assertTrue("overlap: fixture row " + fixtureEdges.top + "-" + fixtureEdges.bottom
                        + ", players " + first.top + "-" + second.bottom + ", Calendar row "
                        + calendarEdges.top + "-" + calendarEdges.bottom,
                fixtureEdges.top < first.top && second.bottom <= fixtureEdges.bottom
                        && fixtureEdges.bottom <= calendarEdges.top && calendarEdges.top < calendarEdges.bottom);

        clickPlayer(homeView, 1);
        awaitPlaying(homeView, "0:40", "bubble: the second does not play");
        clickPlayer(homeView, 0);
        awaitPlaying(homeView, "0:30", "bubble: the first does not play instead");
        clickPlayer(homeView, 0);
        awaitPlaying(homeView, null, "bubble: a note still plays after the pause");
        onView(withId(R.id.notification_panel)).check(doesNotExist());
    }

    private void start(SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        Notifications.noClock();
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        NotificationKit.cleanStart(homeView);
    }

    private static View openDetail(View panel) {
        onView(withId(R.id.notification_card)).perform(longClick());
        View detail = WidgetPanelKit.captureInDialog(R.id.notification_detail);
        ViewConditionIdlingResource.await("notification detail open", detail,
                view -> view.hasWindowFocus() && view.isShown());
        assertTrue("the notification list closed under its detail", panel.isAttachedToWindow());
        return detail;
    }

    private static void closeBoth(View detail, View panel) {
        pressBack();
        ViewConditionIdlingResource.await("notification detail closed", detail, view -> !view.isAttachedToWindow());
        ViewConditionIdlingResource.await("notification panel regained focus", panel, View::hasWindowFocus);
        close(panel);
    }

    private static List<String> playerTexts(View root) {
        List<String> out = new ArrayList<>();
        for (TextView view : WidgetPanelKit.<TextView>descendantsWithId(root, R.id.voice_player_time)) out.add(view.getText().toString());
        return out;
    }

    private static boolean target48(View view) {
        float dp = view.getResources().getDisplayMetrics().density;
        return view.getWidth() >= 48 * dp - 1 && view.getHeight() >= 48 * dp - 1;
    }
}
