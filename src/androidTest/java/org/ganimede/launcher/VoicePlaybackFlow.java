package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.FileObserver;
import android.service.notification.StatusBarNotification;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.espresso.IdlingPolicies;
import androidx.test.espresso.IdlingPolicy;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.concurrent.TimeUnit;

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
        View panel = openExpected("FIXTURE");
        awaitPlayers(panel, 2);
        assertEquals(List.of("Messaggio vocale", "Messaggio vocale"), playerTexts(panel));
        assertTrue("the voice play button is under 48 dp", target48(views(panel, R.id.voice_player_button).get(0)));
        assertTrue("the dismiss ✕ is under 48 dp", target48(views(panel, R.id.notification_dismiss).get(0)));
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
        panel = openExpected("FIXTURE");
        assertEquals("a secret notification shows players", 0, views(panel, R.id.voice_player).size());
        close(panel);
    }

    @Test public void shapeA() { shape("a", "ttnn"); }
    @Test public void shapeB() { shape("b", "tnn"); }
    @Test public void shapeC() { shape("c", "ttnn"); }
    @Test public void shapeD() { shape("d", "tn"); }
    @Test public void shapeE() { shape("e", "ttnn"); }
    @Test public void shapeF() { shape("f", "ttnn"); }

    private void shape(String shape, String chat) {
        start(ganimede.seed());
        for (int k = 1; k <= chat.length(); k++) {
            int notes = chat.substring(0, k).replace("t", "").length();
            Notifications.voice("--es shape " + shape + " --ei upto " + k);
            awaitKept(shape + ", message " + k, notes);
        }
        int want = chat.replace("t", "").length();
        boolean link = !shape.equals("b");
        View panel = openExpected("FIXTURE");
        awaitPlayers(panel, want);
        if (link) assertTrue(shape + ", pop-up: no Open link",
                !views(panel, R.id.notification_open_link).isEmpty());
        playAndPause(shape + ", pop-up", panel, 0, "0:30");
        if (want == 2) playAndPause(shape + ", pop-up", panel, 1, "0:40");

        View detail = openDetail(panel);
        awaitPlayers(detail, want);
        if (link) assertTrue(shape + ", long-press: no Open link",
                !views(detail, R.id.notification_open_link).isEmpty());
        closeBoth(detail, panel);
    }

    @Test
    public void aPlayingNoteSurvivesAQuietRePost() {
        start(ganimede.seed());
        Notifications.voice("--es shape s");
        View panel = openExpected("FIXTURE");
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
        View panel = openExpected("FIXTURE");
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

        ViewGroup favourites = (ViewGroup) WidgetPanelKit.capture(R.id.home_favourites);
        View fixtureRow = rowStarting(favourites, "Fixture");
        View calendarRow = rowStarting(favourites, "Calendar");
        List<View> buttons = views(fixtureRow, R.id.voice_player_button);
        int[] fixtureEdges = edges(fixtureRow), calendarEdges = edges(calendarRow);
        int[] first = edges(buttons.get(0)), second = edges(buttons.get(1));
        assertTrue("overlap: fixture row " + fixtureEdges[0] + "-" + fixtureEdges[1]
                        + ", players " + first[0] + "-" + second[1] + ", Calendar row "
                        + calendarEdges[0] + "-" + calendarEdges[1],
                fixtureEdges[0] < first[0] && second[1] <= fixtureEdges[1]
                        && fixtureEdges[1] <= calendarEdges[0] && calendarEdges[0] < calendarEdges[1]);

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
        Notifications.listenerOn();
        ViewConditionIdlingResource.await("notification listener binding", homeView,
                view -> NotifService.connected);
        wipe();
        if (kept() > 0) {
            Notifications.listenerOff();
            awaitKept("access off", 0);
            Notifications.listenerOn();
        }
        awaitKept("before the test", 0);
    }

    private void wipe() {
        View panel = openPanel();
        View clear = panel.findViewById(R.id.notification_clear_all);
        if (clear != null && clear.isShown()) {
            onView(withId(R.id.notification_clear_all)).perform(click());
            awaitClosed(panel);
        } else close(panel);
        Notifications.noClock();
        Notifications.awaitSystem(() -> "the fixture's notifications are still listed after Clear all",
                () -> !Notifications.active(Notifications.FIXTURE, -1));
    }

    private View openExpected(String expected) {
        awaitSnapshot("notification “" + expected + "” reached the app", all -> all.stream().anyMatch(notification ->
                expected.equals("FIXTURE") ? notification.getPackageName().equals(Notifications.FIXTURE)
                        : notificationText(notification).contains(expected)));
        View panel = openPanel();
        onView(withId(R.id.notification_panel)).check((view, missing) -> {
            if (missing != null) throw missing;
            boolean shown = expected.equals("FIXTURE")
                    ? views(view, R.id.notification_app_name).stream()
                            .anyMatch(label -> "FIXTURE".contentEquals(((TextView) label).getText()))
                    : notificationTexts(view).stream().anyMatch(text -> text.startsWith(expected));
            assertTrue("the pop-up doesn't show “" + expected + "”", shown);
        });
        return panel;
    }

    private View openPanel() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.ganimede_button)).perform(longClick());
        View menu = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
        onView(withId(R.id.menu_notifications)).perform(click());
        ViewConditionIdlingResource.await("home menu closed", menu, view -> !view.isAttachedToWindow());
        View panel = WidgetPanelKit.captureInDialog(R.id.notification_panel);
        View frame = (View) panel.getParent();
        ViewConditionIdlingResource.await("notification panel open", frame,
                view -> view.hasWindowFocus() && view.getScaleX() == 1 && view.getTranslationY() == 0);
        return panel;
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

    private static void close(View panel) {
        pressBack();
        awaitClosed(panel);
        WidgetPanelKit.awaitHomeFocus();
    }

    private static void awaitClosed(View panel) {
        ViewConditionIdlingResource.await("notification panel closed", panel, view -> !view.isAttachedToWindow());
        onView(withId(R.id.notification_panel)).check(doesNotExist());
    }

    private static void awaitPlayers(View root, int count) {
        ViewConditionIdlingResource.await(count + " voice players", root,
                view -> views(view, R.id.voice_player).size() == count);
        assertEquals("voice player count", count, views(root, R.id.voice_player).size());
    }

    private static void clickPlayer(View root, int index) {
        onView(withId(root.getId())).perform(clickChild(R.id.voice_player_button, index));
    }

    private static ViewAction clickChild(int id, int index) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "tap voice player " + (index + 1); }
            @Override public void perform(UiController ui, View root) {
                List<View> buttons = views(root, id);
                assertTrue("no voice player " + (index + 1), buttons.size() > index);
                View target = buttons.get(index);
                int[] at = new int[2];
                target.getLocationOnScreen(at);
                float[] point = {at[0] + target.getWidth() / 2f, at[1] + target.getHeight() / 2f};
                MotionEvent down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
                assertTrue("Espresso injected the player tap", MotionEvents.sendUp(ui, down, point));
                down.recycle();
            }
        };
    }

    private static void playAndPause(String where, View root, int index, String length) {
        clickPlayer(root, index);
        awaitPlaying(root, length, where + ": note " + (index + 1) + " does not play");
        clickPlayer(root, index);
        awaitPlaying(root, null, where + ": note " + (index + 1) + " did not pause");
    }

    private static void awaitPlaying(View root, String length, String failure) {
        ViewConditionIdlingResource.await(failure, root, view ->
                length == null ? playing(view) == null : length.equals(playing(view)));
        assertEquals(failure, length, playing(root));
    }

    private static String playing(View root) {
        for (View row : views(root, R.id.voice_player)) {
            View button = row.findViewById(R.id.voice_player_button);
            if (!"Pausa".contentEquals(button.getContentDescription())) continue;
            String text = ((TextView) row.findViewById(R.id.voice_player_time)).getText().toString();
            if (text.contains(" / ")) return text.substring(text.indexOf(" / ") + 3);
        }
        return null;
    }

    private static List<String> playerTexts(View root) {
        List<String> out = new ArrayList<>();
        for (View view : views(root, R.id.voice_player_time)) out.add(((TextView) view).getText().toString());
        return out;
    }

    private static List<String> notificationTexts(View root) {
        List<String> out = new ArrayList<>();
        for (int id : new int[]{R.id.notification_card_title, R.id.notification_card_body})
            for (View view : views(root, id)) out.add(((TextView) view).getText().toString());
        return out;
    }

    private static String notificationText(StatusBarNotification notification) {
        android.os.Bundle extras = notification.getNotification().extras;
        return String.valueOf(extras.getCharSequence("android.title")) + "\n"
                + String.valueOf(extras.getCharSequence("android.text"));
    }

    private static View rowStarting(ViewGroup favourites, String name) {
        for (int i = 0; i < favourites.getChildCount(); i++) {
            View row = favourites.getChildAt(i);
            if (String.valueOf(row.getContentDescription()).startsWith(name)) return row;
        }
        throw new AssertionError("no favourite row for " + name);
    }

    private static int[] edges(View view) {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return new int[]{at[1], at[1] + view.getHeight()};
    }

    private static boolean target48(View view) {
        float dp = view.getResources().getDisplayMetrics().density;
        return view.getWidth() >= 48 * dp - 1 && view.getHeight() >= 48 * dp - 1;
    }

    private void awaitSnapshot(String name, Predicate<List<StatusBarNotification>> ready) {
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource(name, homeView,
                view -> ready.test(NotifService.all()))) {
            Runnable[] previous = new Runnable[1];
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                previous[0] = NotifService.listener;
                NotifService.listener = () -> {
                    if (previous[0] != null) previous[0].run();
                    idle.isIdleNow();
                };
            });
            IdlingRegistry.getInstance().register(idle);
            try {
                onIdle();
            } finally {
                IdlingRegistry.getInstance().unregister(idle);
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> NotifService.listener = previous[0]);
            }
        }
    }

    private static int kept() {
        File[] files = voiceDir().listFiles();
        return files == null ? 0 : files.length;
    }

    private static File voiceDir() {
        File dir = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getNoBackupFilesDir(), "voice");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        return dir;
    }

    private static void awaitKept(String name, int count) {
        IdlingPolicy old = IdlingPolicies.getDynamicIdlingResourceErrorPolicy();
        IdlingPolicies.setIdlingResourceTimeout(10_000, TimeUnit.MILLISECONDS);
        try (FileCountIdle idle = new FileCountIdle(name, count)) {
            IdlingRegistry.getInstance().register(idle);
            try {
                onIdle();
            } finally {
                IdlingRegistry.getInstance().unregister(idle);
            }
        } finally {
            IdlingPolicies.setIdlingResourceTimeout(old.getIdleTimeout(), old.getIdleTimeoutUnit());
        }
    }

    private static final class FileCountIdle implements IdlingResource, AutoCloseable {
        private final String name;
        private final int count;
        private final FileObserver observer;
        private ResourceCallback callback;
        private boolean transitioned;

        FileCountIdle(String name, int count) {
            this.name = name;
            this.count = count;
            observer = new FileObserver(voiceDir(), FileObserver.ALL_EVENTS) {
                @Override public void onEvent(int event, String path) { transitionIfReady(); }
            };
            observer.startWatching();
        }

        @Override public String getName() { return name + ": kept notes " + kept() + ", not " + count; }
        @Override public boolean isIdleNow() { return kept() == count; }
        @Override public void registerIdleTransitionCallback(ResourceCallback callback) {
            this.callback = callback;
            transitionIfReady();
        }
        private synchronized void transitionIfReady() {
            if (!transitioned && callback != null && isIdleNow()) {
                transitioned = true;
                callback.onTransitionToIdle();
            }
        }
        @Override public void close() { observer.stopWatching(); }
    }

    private static <T extends View> List<T> views(View root, int id) {
        List<T> found = new ArrayList<>();
        collect(root, id, found);
        return found;
    }

    @SuppressWarnings("unchecked")
    private static <T extends View> void collect(View view, int id, List<T> found) {
        if (view.getId() == id) found.add((T) view);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), id, found);
    }
}
