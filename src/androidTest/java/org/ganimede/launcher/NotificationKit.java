package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.FileObserver;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.TextView;

import androidx.test.espresso.IdlingPolicies;
import androidx.test.espresso.IdlingPolicy;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.platform.app.InstrumentationRegistry;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

/** What the notification flows share: the pop-up from the Home's menu, the app's snapshot of the system's list, the kept voice notes, the players. */
final class NotificationKit {
    private NotificationKit() {}

    /** The notifications pop-up opened from the Home's menu, at rest. */
    static View open() {
        View menu = WidgetPanelKit.openHomeMenu();
        onView(withId(R.id.menu_notifications)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(click());
        ViewConditionIdlingResource.await("home menu closed", menu, view -> !view.isAttachedToWindow());
        return awaitPanel();
    }

    static View awaitPanel() {
        View panel = WidgetPanelKit.awaitSheet(R.id.notification_panel);
        onView(withId(R.id.notification_panel)).check(matches(isDisplayed()));
        return panel;
    }

    /** Back closes the pop-up and the Home has the focus again. */
    static void close(View panel) {
        pressBack();
        awaitClosed(panel);
    }

    static void awaitClosed(View panel) {
        ViewConditionIdlingResource.await("notification panel closed", panel, view -> !view.isAttachedToWindow());
        onView(withId(R.id.notification_panel)).check(doesNotExist());
        WidgetPanelKit.awaitHomeFocus();
    }

    /** The pop-up opened and cleared. */
    static void wipe() {
        wipe(open());
    }

    /** Clear all in the open pop-up when it has notifications, else Back; then the system lists none of the fixture's. */
    private static void wipe(View panel) {
        View clear = panel.findViewById(R.id.notification_clear_all);
        if (clear != null && clear.isShown()) {
            onView(withId(R.id.notification_clear_all)).perform(click());
            awaitClosed(panel);
        } else close(panel);
        Notifications.awaitSystem(() -> "the fixture's notifications are still listed after Clear all",
                () -> !Notifications.active(Notifications.FIXTURE, -1));
    }

    /** The listener bound, the pop-up cleared, no kept note left: the state a voice-note test starts from. */
    static void cleanStart(View homeView) {
        Notifications.listenerOn();
        ViewConditionIdlingResource.await("notification listener binding", homeView, view -> NotifService.connected);
        wipe();
        if (kept() > 0) {
            Notifications.listenerOff();
            awaitKept("access off", 0);
            Notifications.listenerOn();
        }
        awaitKept("before the test", 0);
    }

    /** Idle once the app's snapshot of the system's list satisfies {@code ready}, woken by the listener's own callback. */
    static void awaitSnapshot(View homeView, String name, Predicate<List<StatusBarNotification>> ready) {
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

    static boolean hasTag(List<StatusBarNotification> all, String tag) {
        return all.stream().anyMatch(notification -> tag.equals(notification.getTag()));
    }

    static String text(StatusBarNotification notification) {
        android.os.Bundle extras = notification.getNotification().extras;
        return String.valueOf(extras.getCharSequence("android.title")) + "\n"
                + String.valueOf(extras.getCharSequence("android.text"));
    }

    /** The titles and bodies of the cards in the pop-up. */
    static List<String> cardTexts(View root) {
        List<String> out = new ArrayList<>();
        for (int id : new int[]{R.id.notification_card_title, R.id.notification_card_body})
            for (TextView view : WidgetPanelKit.<TextView>descendantsWithId(root, id)) out.add(view.getText().toString());
        return out;
    }

    /** The pop-up once the system's notification (of the fixture when {@code expected} is "FIXTURE", else with that text) reached the app, and shows it. */
    static View openExpected(View homeView, String expected) {
        awaitSnapshot(homeView, "notification “" + expected + "” reached the app", all -> all.stream().anyMatch(notification ->
                expected.equals("FIXTURE") ? notification.getPackageName().equals(Notifications.FIXTURE)
                        : text(notification).contains(expected)));
        View panel = open();
        onView(withId(R.id.notification_panel)).check((view, missing) -> {
            if (missing != null) throw missing;
            boolean shown = expected.equals("FIXTURE")
                    ? WidgetPanelKit.<TextView>descendantsWithId(view, R.id.notification_app_name).stream()
                            .anyMatch(label -> "FIXTURE".contentEquals(label.getText()))
                    : cardTexts(view).stream().anyMatch(text -> text.startsWith(expected));
            assertTrue("the pop-up doesn't show “" + expected + "”", shown);
        });
        return panel;
    }

    /** The voice players under {@code root}: Espresso waits for {@code count} of them. */
    static void awaitPlayers(View root, int count) {
        ViewConditionIdlingResource.await(count + " voice players", root,
                view -> WidgetPanelKit.descendantsWithId(view, R.id.voice_player).size() == count);
        assertEquals("voice player count", count, WidgetPanelKit.descendantsWithId(root, R.id.voice_player).size());
    }

    /** A click on the play button of the {@code index}-th voice player under {@code root}. */
    static void clickPlayer(View root, int index) {
        onView(WidgetPanelKit.nth(R.id.voice_player_button, root.getId(), index)).perform(click());
    }

    static void playAndPause(String where, View root, int index, String length) {
        clickPlayer(root, index);
        awaitPlaying(root, length, where + ": note " + (index + 1) + " does not play");
        clickPlayer(root, index);
        awaitPlaying(root, null, where + ": note " + (index + 1) + " did not pause");
    }

    /** The length of the note playing under {@code root} ("0:30"), null when none does. */
    static void awaitPlaying(View root, String length, String failure) {
        ViewConditionIdlingResource.await(failure, root,
                view -> length == null ? playing(view) == null : length.equals(playing(view)));
        assertEquals(failure, length, playing(root));
    }

    private static String playing(View root) {
        for (View row : WidgetPanelKit.descendantsWithId(root, R.id.voice_player)) {
            View button = row.findViewById(R.id.voice_player_button);
            if (!"Pausa".contentEquals(button.getContentDescription())) continue;
            String text = ((TextView) row.findViewById(R.id.voice_player_time)).getText().toString();
            if (text.contains(" / ")) return text.substring(text.indexOf(" / ") + 3);
        }
        return null;
    }

    static int kept() {
        File[] files = voiceDir().listFiles();
        return files == null ? 0 : files.length;
    }

    static File voiceDir() {
        File dir = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getNoBackupFilesDir(), "voice");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        return dir;
    }

    static void awaitKept(String name, int count) {
        awaitKept(name, count, 10_000);
    }

    /** Espresso waits, up to {@code timeoutMs}, for the number of kept voice notes: the folder's own file events wake it. */
    static void awaitKept(String name, int count, long timeoutMs) {
        awaitFiles(name, voiceDir(), files -> files.length == count, timeoutMs);
    }

    /** File events, including MODIFY: source-death tests must kill only after bytes actually reached the destination. */
    static void awaitFiles(String name, File dir, Predicate<File[]> ready, long timeoutMs) {
        assertTrue(dir.isDirectory() || dir.mkdirs());
        IdlingPolicy old = IdlingPolicies.getDynamicIdlingResourceErrorPolicy();
        IdlingPolicies.setIdlingResourceTimeout(timeoutMs, TimeUnit.MILLISECONDS);
        try (FileConditionIdle idle = new FileConditionIdle(name, dir, ready)) {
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

    /** A barrier on the real copy/sweep queue, so an empty directory cannot pass before a queued copy starts. */
    static void awaitCopies() {
        AtomicBoolean done = new AtomicBoolean();
        IdlingResource.ResourceCallback[] callback = new IdlingResource.ResourceCallback[1];
        IdlingResource idle = new IdlingResource() {
            @Override public String getName() { return "voice copy and sweep queue drained"; }
            @Override public boolean isIdleNow() { return done.get(); }
            @Override public void registerIdleTransitionCallback(ResourceCallback value) {
                callback[0] = value;
                if (done.get()) value.onTransitionToIdle();
            }
        };
        IdlingRegistry.getInstance().register(idle);
        VoicePlayer.afterKept(() -> InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            done.set(true);
            if (callback[0] != null) callback[0].onTransitionToIdle();
        }));
        try { onIdle(); } finally { IdlingRegistry.getInstance().unregister(idle); }
    }

    private static final class FileConditionIdle implements IdlingResource, AutoCloseable {
        private final String name;
        private final File dir;
        private final Predicate<File[]> ready;
        private final FileObserver observer;
        private ResourceCallback callback;
        private boolean transitioned;

        FileConditionIdle(String name, File dir, Predicate<File[]> ready) {
            this.name = name;
            this.dir = dir;
            this.ready = ready;
            observer = new FileObserver(dir, FileObserver.ALL_EVENTS) {
                @Override public void onEvent(int event, String path) { transitionIfReady(); }
            };
            observer.startWatching();
        }

        @Override public String getName() { return name; }
        @Override public boolean isIdleNow() {
            File[] files = dir.listFiles();
            return ready.test(files == null ? new File[0] : files);
        }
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
}
