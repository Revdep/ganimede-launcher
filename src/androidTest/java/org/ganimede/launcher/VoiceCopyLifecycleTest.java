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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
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
import androidx.test.uiautomator.Condition;
import androidx.test.uiautomator.UiDevice;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.concurrent.TimeUnit;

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

        View panel = openExpected("FIXTURE");
        awaitPlayers(panel, 2);
        assertTrue("reconnected, pop-up: no Open link",
                !views(panel, R.id.notification_open_link).isEmpty());
        playAndPause("reconnected, pop-up", panel, 0, "0:30");
        playAndPause("reconnected, pop-up", panel, 1, "0:40");
        close(panel);
    }

    @Test
    public void anEndlessStreamStallsNothingAndLeavesNothing() {
        start(ganimede.seed());
        Notifications.voice("--es shape h");
        Notifications.post("TitoloDopo", "tagdopo", "parola");
        View panel = openExpected("TitoloDopo");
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
        Condition<UiDevice, Boolean> copied = device -> {
            Notifications.fixture("");
            return kept() == 2;
        };
        assertTrue("the app's notes are not kept after its open returned: " + kept(),
                UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).wait(copied, 20_000));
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

    private static void playAndPause(String where, View root, int index, String length) {
        clickPlayer(root, index);
        awaitPlaying(root, length, where + ": note " + (index + 1) + " does not play");
        clickPlayer(root, index);
        awaitPlaying(root, null, where + ": note " + (index + 1) + " did not pause");
    }

    private static void clickPlayer(View root, int index) {
        onView(withId(root.getId())).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "tap voice player " + (index + 1); }
            @Override public void perform(UiController ui, View view) {
                List<View> buttons = views(view, R.id.voice_player_button);
                assertTrue("no voice player " + (index + 1), buttons.size() > index);
                View target = buttons.get(index);
                int[] at = new int[2];
                target.getLocationOnScreen(at);
                float[] point = {at[0] + target.getWidth() / 2f, at[1] + target.getHeight() / 2f};
                MotionEvent down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
                assertTrue("Espresso injected the player tap", MotionEvents.sendUp(ui, down, point));
                down.recycle();
            }
        });
    }

    private static void awaitPlaying(View root, String length, String failure) {
        ViewConditionIdlingResource.await(failure, root,
                view -> length == null ? playing(view) == null : length.equals(playing(view)));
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

    private static String notificationText(StatusBarNotification notification) {
        android.os.Bundle extras = notification.getNotification().extras;
        return String.valueOf(extras.getCharSequence("android.title")) + "\n"
                + String.valueOf(extras.getCharSequence("android.text"));
    }

    private static List<String> notificationTexts(View root) {
        List<String> out = new ArrayList<>();
        for (int id : new int[]{R.id.notification_card_title, R.id.notification_card_body})
            for (View view : views(root, id)) out.add(((TextView) view).getText().toString());
        return out;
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
        awaitKept(name, count, 10_000);
    }

    private static void awaitKept(String name, int count, long timeoutMs) {
        IdlingPolicy old = IdlingPolicies.getDynamicIdlingResourceErrorPolicy();
        IdlingPolicies.setIdlingResourceTimeout(timeoutMs, TimeUnit.MILLISECONDS);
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
