package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.app.UiModeManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.accessibility.AccessibilityManager;

import org.ganimede.launcher.core.LivePrefs;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.FailureHandler;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.espresso.base.DefaultFailureHandler;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitor;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import androidx.test.services.storage.TestStorage;

import org.junit.rules.ExternalResource;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The state every flow starts from, in the app's own process: no activity open, the private button image gone, the prefs
 * written whole with commit() before the home is launched. Ganimede is not the HOME app here, so Android never restarts it
 * behind the test's back; "Home" is the HOME intent delivered to MainActivity (its onNewIntent path).
 * Black box: activities by component name, views by their ids, prefs by file name (the debug APK is minified).
 */
public final class GanimedeRule extends ExternalResource {
    static final String PKG = "org.ganimede.launcher";
    private static final String MAIN = PKG + ".MainActivity", SETTINGS = PKG + ".SettingsActivity";
    // e2e/lib.sh seed's favourites: the Google apps of the CI image
    private static final String FAV = "com.google.android.calendar/com.android.calendar.AllInOneActivity\n"
            + "com.google.android.deskclock/com.android.deskclock.DeskClock\n"
            + "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";

    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final Context app = instrumentation.getTargetContext();
    private final List<Uri> downloads = new ArrayList<>();
    private final List<SharedPreferences.OnSharedPreferenceChangeListener> counting = new ArrayList<>(); // held: the prefs keep listeners weakly
    private ActivityScenario<Activity> home;
    private boolean nightChanged, densityChanged, touchExplored;
    private String fontScaleBefore; // the device's font_scale setting ("null": unset), put back after the test; null: untouched

    @Override public Statement apply(Statement base, Description description) {
        FailureHandler standard = new DefaultFailureHandler(app);
        TestWatcher evidence = new TestWatcher() {
            private boolean espressoCaptured;
            private long started;

            @Override protected void starting(Description test) {
                started = System.currentTimeMillis();
                Espresso.setFailureHandler((failure, matcher) -> {
                    // A test's @After may close Home before TestWatcher.failed gets the error.
                    if (!espressoCaptured && failure instanceof RuntimeException) {
                        captureFailure(failure, test, started);
                        espressoCaptured = true;
                    }
                    standard.handle(failure, matcher);
                });
            }

            @Override protected void failed(Throwable failure, Description test) {
                if (!espressoCaptured) captureFailure(failure, test, started);
            }

            @Override protected void finished(Description test) { Espresso.setFailureHandler(standard); }
        };
        // Capture before this rule's cleanup closes the remaining windows.
        return super.apply(evidence.apply(base, description), description);
    }

    /** Evidence of a failure in the test's outputs: the focus and the error, the device's log since {@code started} (ms), the screen. */
    private void captureFailure(Throwable failure, Description test, long started) {
        String name = (test.getClassName() + "." + test.getMethodName()).replaceAll("[^A-Za-z0-9._-]", "_")
                + "-" + System.currentTimeMillis();
        TestStorage storage = new TestStorage(app.getContentResolver());
        try (OutputStream out = storage.openOutputFile(name + "-focus.txt")) {
            String focus = "dumpsys window:\n" + focusLines("dumpsys window", "mCurrentFocus|mFocusedApp")
                    + "\ndumpsys activity activities:\n" + focusLines("dumpsys activity activities", "ResumedActivity|topResumed")
                    + "\n" + android.util.Log.getStackTraceString(failure);
            out.write(focus.getBytes(StandardCharsets.UTF_8));
        } catch (Exception problem) { failure.addSuppressed(problem); }
        try (OutputStream out = storage.openOutputFile(name + "-logcat.txt")) {
            out.write(Shell.run(String.format(Locale.ROOT, "logcat -d -T %d.%03d", started / 1000, started % 1000))
                    .getBytes(StandardCharsets.UTF_8));
        } catch (Exception problem) { failure.addSuppressed(problem); }
        try {
            Bitmap screen = instrumentation.getUiAutomation().takeScreenshot();
            if (screen == null) throw new IOException("UiAutomation returned no screenshot");
            try (OutputStream out = storage.openOutputFile(name + ".png")) {
                if (!screen.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Screenshot compression failed");
            } finally { screen.recycle(); }
        } catch (Exception problem) { failure.addSuppressed(problem); }
    }

    private static String focusLines(String command, String filter) {
        return Shell.run(command).lines().filter(Pattern.compile(filter).asPredicate()).collect(Collectors.joining("\n"));
    }

    @Override
    protected void before() throws InterruptedException {
        finishAll();
        clean();
    }

    @Override
    protected void after() {
        if (home != null) home.close();
        if (nightChanged) app.getSystemService(UiModeManager.class).setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO);
        if (densityChanged) Shell.run("wm density reset");
        if (fontScaleBefore != null) applyFontScale(fontScaleBefore);
        if (touchExplored) touchExploration(false);
        try {
            finishAll();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        clean();
        for (Uri u : downloads) app.getContentResolver().delete(u, null, null);
        for (SharedPreferences.OnSharedPreferenceChangeListener l : counting) {
            prefs().unregisterOnSharedPreferenceChangeListener(l);
            live().unregisterOnSharedPreferenceChangeListener(l);
        }
    }

    /** From now to the end of the test, how many times the app writes a new value under the key (one per apply or commit that changes it). */
    java.util.concurrent.atomic.AtomicInteger writesOf(String key) {
        java.util.concurrent.atomic.AtomicInteger n = new java.util.concurrent.atomic.AtomicInteger();
        SharedPreferences.OnSharedPreferenceChangeListener l = (sp, k) -> { if (key.equals(k)) n.incrementAndGet(); };
        counting.add(l);
        fileOf(key).registerOnSharedPreferenceChangeListener(l);
        return n;
    }

    /**
     * Sets Ganimede's own night mode (back to the system's after the test) and returns once the app's configuration says so,
     * before any activity launches. Never the system's (issue 225): that restarts the device's launcher under the tests.
     */
    void night(boolean night) {
        nightChanged = true;
        UiModeManager uiMode = app.getSystemService(UiModeManager.class);
        change("night mode " + night, () -> app.getResources().getConfiguration().isNightModeActive() == night, this::onConfiguration,
                () -> uiMode.setApplicationNightMode(night ? UiModeManager.MODE_NIGHT_YES : UiModeManager.MODE_NIGHT_NO));
    }

    /**
     * Sets the display's density (Settings › Display size; reset after the test) and returns once the app's configuration says
     * so, before any activity launches: {@code dpi} = 160 x the screen's pixels / the dp it should be wide.
     */
    void density(int dpi) {
        densityChanged = true;
        change("density " + dpi, () -> app.getResources().getConfiguration().densityDpi == dpi, this::onConfiguration,
                () -> Shell.run("wm density " + dpi));
    }

    /**
     * Sets Android's font size (Settings › Display › Font size; the device's put back after the test) and returns once the
     * app's configuration says so, before any activity launches.
     */
    void fontScale(float scale) {
        if (fontScaleBefore == null) fontScaleBefore = Shell.run("settings get system font_scale").trim();
        applyFontScale(Float.toString(scale));
    }

    /** Writes the font_scale setting ("null": deleted, Android's 1.0) and waits for the app's configuration to have it. */
    private void applyFontScale(String setting) {
        boolean unset = setting.equals("null");
        float scale = unset ? 1f : Float.parseFloat(setting);
        change("font scale " + setting, () -> Math.abs(app.getResources().getConfiguration().fontScale - scale) < 0.001f,
                this::onConfiguration,
                () -> Shell.run(unset ? "settings delete system font_scale" : "settings put system font_scale " + setting));
    }

    /**
     * Touch exploration on or off, as TalkBack turns it on (the test's own accessibility connection asks for it; off again
     * after the test): views can take TalkBack's focus. Touches injected meanwhile are explored, not tapped: act through
     * accessibility actions (WidgetPanelKit.accessibility) until it is off.
     */
    void touchExploration(boolean on) {
        touchExplored = on;
        UiAutomation automation = instrumentation.getUiAutomation();
        AccessibilityServiceInfo info = automation.getServiceInfo();
        if (on) info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
        else info.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
        AccessibilityManager manager = app.getSystemService(AccessibilityManager.class);
        change("touch exploration " + on, () -> manager.isTouchExplorationEnabled() == on, wake -> {
            AccessibilityManager.TouchExplorationStateChangeListener changed = enabled -> wake.run();
            manager.addTouchExplorationStateChangeListener(changed);
            return () -> manager.removeTouchExplorationStateChangeListener(changed);
        }, () -> automation.setServiceInfo(info));
    }

    /** Wakes {@code wake} at each configuration change of the app; returns what stops it. */
    private Runnable onConfiguration(Runnable wake) {
        ComponentCallbacks changed = new ComponentCallbacks() {
            @Override public void onConfigurationChanged(Configuration config) { wake.run(); }
            @Override public void onLowMemory() {}
        };
        app.registerComponentCallbacks(changed);
        return () -> app.unregisterComponentCallbacks(changed);
    }

    /** Makes {@code change}, then waits (an IdlingResource woken through {@code listen}, which returns its stop) until {@code done}. */
    static void change(String name, BooleanSupplier done, Function<Runnable, Runnable> listen, Runnable change) {
        IdlingResource.ResourceCallback[] waiting = new IdlingResource.ResourceCallback[1];
        IdlingResource applied = new IdlingResource() {
            @Override public String getName() { return name; }
            @Override public boolean isIdleNow() { return done.getAsBoolean(); }
            @Override public void registerIdleTransitionCallback(ResourceCallback c) { waiting[0] = c; }
        };
        Runnable stop = listen.apply(() -> {
            if (waiting[0] != null && done.getAsBoolean()) waiting[0].onTransitionToIdle();
        });
        try {
            change.run();
            IdlingRegistry.getInstance().register(applied);
            Espresso.onIdle();
        } finally {
            IdlingRegistry.getInstance().unregister(applied);
            stop.run();
        }
    }

    private void clean() {
        new File(app.getFilesDir(), "fab-icon.png").delete();
    }

    SharedPreferences prefs() { return app.getSharedPreferences("ganimede", Context.MODE_PRIVATE); }

    /** The small file of what the app writes often: launch counts, weather, summary state (issue 222, LivePrefs). */
    SharedPreferences live() { return app.getSharedPreferences(Prefs.LIVE, Context.MODE_PRIVATE); }

    /** The file the app keeps this key in. */
    SharedPreferences fileOf(String key) { return LivePrefs.isLive(key) ? live() : prefs(); }

    /** e2e/lib.sh seed: a configured app past the wizard (favourites, Italian), plus the step's own settings. */
    SharedPreferences.Editor seed() {
        return prefs().edit().clear()
                .putBoolean("onboarded", true).putBoolean("fab", true)
                .putString("fav", FAV).putString("lang", "it").putString("icon_container", "squircle");
    }

    /** The home, launched once the prefs are written (seed(...).commit()); a home this rule launched before is closed first. */
    void launchHome() throws InterruptedException {
        if (home != null) WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
    }

    /** Settings opened fresh on its first page (a Settings left on another page is closed first). */
    Activity openSettings() throws InterruptedException {
        return openSettings(a -> {});
    }

    /** The same; atResume sees the page as resumed, before anything posted in the meantime has run (main thread). */
    Activity openSettings(Consumer<Activity> atResume) throws InterruptedException {
        Intent intent = new Intent().setClassName(PKG, SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return awaitResumed(SETTINGS, () -> app.startActivity(intent), atResume);
    }

    /** The Home key as Android delivers it to the HOME app. */
    Activity pressHome() throws InterruptedException {
        return startAndAwait(homeIntent());
    }

    /** The same; atResume sees the Home as resumed, before anything posted in the meantime has run (main thread). */
    Activity pressHome(Consumer<Activity> atResume) throws InterruptedException {
        return awaitResumed(MAIN, () -> app.startActivity(homeIntent()), atResume);
    }

    private Intent homeIntent() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClassName(PKG, MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Starts the intent and returns its activity once resumed. */
    Activity startAndAwait(Intent intent) throws InterruptedException {
        return awaitResumed(intent.getComponent().getClassName(), () -> app.startActivity(intent));
    }

    /** Runs the action, then waits for an activity of that class to be resumed after it (the event, not a time). */
    Activity awaitResumed(String className, Runnable action) throws InterruptedException {
        return awaitResumed(className, action, a -> {});
    }

    /** The same; atResume runs in the resume itself, on the main thread. */
    Activity awaitResumed(String className, Runnable action, Consumer<Activity> atResume) throws InterruptedException {
        return awaitStage(className, Stage.RESUMED, action, atResume);
    }

    /** Runs the action, then waits for an activity of that class to reach the stage after it; at runs in that very lifecycle call, on the main thread. */
    Activity awaitStage(String className, Stage want, Runnable action, Consumer<Activity> at) throws InterruptedException {
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        CountDownLatch reached = new CountDownLatch(1);
        Activity[] hit = new Activity[1];
        ActivityLifecycleCallback callback = (a, stage) -> {
            if (stage == want && reached.getCount() > 0 && a.getComponentName().getClassName().equals(className)) {
                hit[0] = a;
                at.accept(a);
                reached.countDown();
            }
        };
        instrumentation.runOnMainSync(() -> monitor.addLifecycleCallback(callback));
        try {
            action.run();
            assertTrue(className + " was not " + want.name().toLowerCase(Locale.ROOT), reached.await(15, TimeUnit.SECONDS));
        } finally {
            instrumentation.runOnMainSync(() -> monitor.removeLifecycleCallback(callback));
        }
        return hit[0];
    }

    String settingsClass() { return SETTINGS; }

    String mainClass() { return MAIN; }

    /** The action stores want under key, which did not hold it before (a read that beat the write would pass on the old value). */
    void changes(String key, Object want, Runnable action) throws InterruptedException {
        org.junit.Assert.assertNotEquals(key + " is already " + want + " before the action", want, prefs().getAll().get(key));
        action.run();
        awaitPref(key, want);
        org.junit.Assert.assertEquals(want, prefs().getAll().get(key));
    }

    /** Waits for the app to store that value under the key (null: the key gone), heard by a prefs listener in its process. */
    void awaitPref(String key, Object want) throws InterruptedException {
        awaitPref(key, "" + want, v -> Objects.equals(v, want));
    }

    /** Waits for the value stored under the key (null when absent) to match, as above; `want` says what was expected. */
    void awaitPref(String key, String want, Predicate<Object> match) throws InterruptedException {
        SharedPreferences p = fileOf(key);
        CountDownLatch held = new CountDownLatch(1);
        SharedPreferences.OnSharedPreferenceChangeListener listener = (sp, k) -> {
            if (match.test(sp.getAll().get(key))) held.countDown();
        };
        p.registerOnSharedPreferenceChangeListener(listener);
        try {
            if (match.test(p.getAll().get(key))) return;
            assertTrue(key + " is " + p.getAll().get(key) + ", expected " + want, held.await(10, TimeUnit.SECONDS));
        } finally {
            p.unregisterOnSharedPreferenceChangeListener(listener);
        }
    }

    /** A picture in the shared Downloads, as a person's would be; deleted after the test. */
    void download(String name, Writer content) throws IOException {
        download(name, "image/png", content);
    }

    /** A file of that type in the shared Downloads; deleted after the test. */
    void download(String name, String type, Writer content) throws IOException {
        ContentResolver resolver = app.getContentResolver();
        resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, MediaStore.Downloads.DISPLAY_NAME + "=?", new String[]{name});
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, name);
        values.put(MediaStore.Downloads.MIME_TYPE, type);
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        assertTrue("Downloads refused " + name, uri != null);
        downloads.add(uri);
        try (OutputStream out = resolver.openOutputStream(uri)) {
            content.write(out);
        }
        values.clear();
        values.put(MediaStore.Downloads.IS_PENDING, 0);
        resolver.update(uri, values, null, null);
    }

    interface Writer { void write(OutputStream out) throws IOException; }

    /** Finishes every activity of the app still alive and waits until each is destroyed. */
    private void finishAll() throws InterruptedException {
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        Collection<Stage> alive = EnumSet.complementOf(EnumSet.of(Stage.DESTROYED));
        List<Activity> open = new ArrayList<>();
        instrumentation.runOnMainSync(() -> {
            for (Stage s : alive) open.addAll(monitor.getActivitiesInStage(s));
        });
        if (open.isEmpty()) return;
        CountDownLatch gone = new CountDownLatch(open.size());
        ActivityLifecycleCallback callback = (a, stage) -> {
            if (stage == Stage.DESTROYED && open.contains(a)) gone.countDown();
        };
        instrumentation.runOnMainSync(() -> {
            monitor.addLifecycleCallback(callback);
            for (Activity a : open) a.finish();
        });
        try {
            assertTrue("activities left open: " + open, gone.await(15, TimeUnit.SECONDS));
        } finally {
            instrumentation.runOnMainSync(() -> monitor.removeLifecycleCallback(callback));
        }
    }
}
