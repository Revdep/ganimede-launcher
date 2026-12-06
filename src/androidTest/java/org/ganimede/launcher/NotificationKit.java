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
import static org.junit.Assert.assertFalse;

import android.content.SharedPreferences;
import android.os.FileObserver;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.SeekBar;

import androidx.test.espresso.IdlingPolicies;
import androidx.test.espresso.IdlingPolicy;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.platform.app.InstrumentationRegistry;

import java.io.File;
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
        awaitSnapshot(WidgetPanelKit.capture(R.id.home_screen), "fixture notifications cleared", all -> all.stream()
                .noneMatch(note -> note.getPackageName().equals(Notifications.FIXTURE)));
        assertFalse("system still lists fixture notifications after Clear all", Notifications.active(Notifications.FIXTURE, -1));
    }

    /** The listener bound, the pop-up cleared, no kept note left: the state a voice-note test starts from. */
    static void cleanStart(View homeView) {
        listener(homeView, true);
        wipe();
        if (kept() > 0) {
            listener(homeView, false);
            awaitKept("access off", 0);
            listener(homeView, true);
        }
        awaitKept("before the test", 0);
    }

    static void listener(View homeView, boolean enabled) {
        Shell.run("cmd notification " + (enabled ? "allow_listener " : "disallow_listener ") + Notifications.LISTENER);
        ViewConditionIdlingResource.await("notification listener connected=" + enabled, homeView,
                view -> NotifService.link.connected() == enabled);
    }

    /** Any notification/summary condition, woken by snapshot and preference changes as well as view events. */
    static void awaitSnapshot(View homeView, String name, Predicate<List<StatusBarNotification>> ready) {
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource(name, homeView,
                view -> ready.test(NotifService.all()))) {
            android.content.Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
            SharedPreferences prefs = Prefs.of(app), live = Prefs.live(app); // the summary's count and held keys are in the small file
            SharedPreferences.OnSharedPreferenceChangeListener changed = (p, key) -> idle.isIdleNow();
            Runnable[] previous = new Runnable[1];
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                previous[0] = NotifService.listener;
                NotifService.listener = () -> {
                    if (previous[0] != null) previous[0].run();
                    idle.isIdleNow();
                };
                prefs.registerOnSharedPreferenceChangeListener(changed);
                live.registerOnSharedPreferenceChangeListener(changed);
            });
            IdlingRegistry.getInstance().register(idle);
            try {
                onIdle();
            } finally {
                IdlingRegistry.getInstance().unregister(idle);
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                    NotifService.listener = previous[0];
                    prefs.unregisterOnSharedPreferenceChangeListener(changed);
                    live.unregisterOnSharedPreferenceChangeListener(changed);
                });
            }
        }
    }

    static boolean hasTag(List<StatusBarNotification> all, String tag) {
        return all.stream().anyMatch(notification -> tag.equals(notification.getTag()));
    }

    /** Notification identity comes from package/tag, never from localized card text. */
    static View openExpected(View homeView, String identity) {
        awaitSnapshot(homeView, "notification reached the app: " + identity, all -> all.stream().anyMatch(note ->
                identity.equals("FIXTURE") ? note.getPackageName().equals(Notifications.FIXTURE)
                        : "com.android.shell".equals(note.getPackageName()) && identity.equals(note.getTag())));
        View panel = open();
        onView(withId(R.id.notification_panel)).check((view, missing) -> {
            if (missing != null) throw missing;
            List<StatusBarNotification> snapshot = NotifService.all();
            assertEquals("one real card per active notification", snapshot.size(),
                    WidgetPanelKit.descendantsWithId(view, R.id.notification_card).size());
            assertEquals("one header per app/profile", snapshot.stream()
                            .map(note -> NotifService.group(note.getPackageName(), note.getUser())).distinct().count(),
                    (long) WidgetPanelKit.descendantsWithId(view, R.id.notification_app_name).size());
            assertEquals("cards preserve notification identity and order", snapshot.stream()
                            .map(StatusBarNotification::getKey).collect(java.util.stream.Collectors.toList()),
                    WidgetPanelKit.<View>descendantsWithId(view, R.id.notification_card).stream()
                            .map(card -> card.getTag(R.id.entry_key)).collect(java.util.stream.Collectors.toList()));
            assertTrue("notification cards must be attached", WidgetPanelKit.<View>descendantsWithId(view,
                    R.id.notification_card).stream().allMatch(View::isAttachedToWindow));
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

    /** The id-selected player's seek state proves duration and playback, without reading labels or descriptions. */
    static void awaitPlaying(View root, String length, String failure) {
        int duration = length == null ? 0 : durationMs(length);
        int seekId = WidgetPanelKit.idNamed("voice_player_seek");
        assertTrue("declare voice_player_seek in main res/values/ids.xml and set it on the real seek bar", seekId != 0);
        ViewConditionIdlingResource.await(failure, root, view -> playing(view, duration, seekId));
        onView(withId(root.getId())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue(failure, playing(view, duration, seekId));
        });
    }

    private static int durationMs(String length) {
        String[] parts = length.split(":"); // expected fixture duration, never UI text
        return (Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1])) * 1000;
    }

    private static boolean playing(View root, int duration, int seekId) {
        int active = 0;
        for (View row : WidgetPanelKit.descendantsWithId(root, R.id.voice_player)) {
            View seek = row.findViewById(seekId);
            assertTrue("each real player must expose its seek state by id", seek instanceof SeekBar);
            SeekBar bar = (SeekBar) seek;
            if (bar.isEnabled()) {
                active++;
                if (duration == 0 || Math.abs(bar.getMax() - duration) > 100 || bar.getProgress() <= 0) return false;
            }
        }
        return active == (duration == 0 ? 0 : 1);
    }

    /** Join the actual copy threads: afterKept alone can precede a stranded open's finally/BUSY.remove. */
    static void awaitCopyWorkers() {
        Thread[] workers = Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().equals("voice-keep") || thread.getName().equals("voice"))
                .toArray(Thread[]::new);
        AtomicBoolean done = new AtomicBoolean();
        Thread[] waiter = new Thread[1];
        IdlingResource idle = new IdlingResource() {
            @Override public String getName() { return "actual voice copy threads terminated"; }
            @Override public boolean isIdleNow() { return done.get(); }
            @Override public void registerIdleTransitionCallback(ResourceCallback value) {
                waiter[0] = new Thread(() -> {
                    try {
                        for (Thread worker : workers) worker.join();
                        done.set(true);
                        value.onTransitionToIdle();
                    } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                }, "test-copy-completion");
                waiter[0].start();
            }
        };
        IdlingPolicy old = IdlingPolicies.getDynamicIdlingResourceErrorPolicy();
        IdlingPolicies.setIdlingResourceTimeout(30, TimeUnit.SECONDS);
        IdlingRegistry.getInstance().register(idle);
        try { onIdle(); } finally {
            IdlingRegistry.getInstance().unregister(idle);
            if (waiter[0] != null) waiter[0].interrupt();
            IdlingPolicies.setIdlingResourceTimeout(old.getIdleTimeout(), old.getIdleTimeoutUnit());
        }
        awaitCopies();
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
