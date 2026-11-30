package org.ganimede.launcher;

import static org.junit.Assert.fail;

import android.app.Activity;
import android.app.Instrumentation;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The app's windows (the home, a pop-up, a menu sheet) as its own views see them, black box: views by text. Read on the main
 * thread; a wait checks the app's state once a frame until it holds, never for a time. Espresso can't be used under a held
 * finger: a carried pop-up icon redraws every frame, so the main thread is never idle.
 */
final class Windows {
    private static final long WAIT_S = 10;
    private static final Instrumentation INSTRUMENTATION = InstrumentationRegistry.getInstrumentation();

    private Windows() {}

    /** Reads on the main thread; a failure there is thrown here, on the test's thread (thrown there it would kill the app). */
    @SuppressWarnings("unchecked")
    static <T> T onMain(Supplier<T> read) {
        Object[] out = new Object[1];
        Throwable[] error = new Throwable[1];
        INSTRUMENTATION.runOnMainSync(() -> {
            try {
                out[0] = read.get();
            } catch (RuntimeException | Error e) {
                error[0] = e;
            }
        });
        rethrow(error[0]);
        return (T) out[0];
    }

    private static void rethrow(Throwable e) {
        if (e instanceof RuntimeException) throw (RuntimeException) e;
        if (e instanceof Error) throw (Error) e;
    }

    /**
     * Main thread: the app's windows on screen, bottom to top. A stopped activity's window stays attached, hidden: its views
     * still say they are shown (CI: the Settings preview's “Uno” was tapped on the home under it).
     */
    static List<View> roots() {
        List<View> out = new ArrayList<>();
        for (View r : WindowInspector.getGlobalWindowViews()) if (r.getWindowVisibility() == View.VISIBLE) out.add(r);
        return out;
    }

    /** Main thread: the shown view with exactly this text, in the topmost window that has one, or null. */
    static TextView text(String text) {
        List<View> roots = roots();
        for (int i = roots.size() - 1; i >= 0; i--) {
            List<View> hits = all(roots.get(i), v -> v instanceof TextView && text.contentEquals(((TextView) v).getText()));
            if (!hits.isEmpty()) return (TextView) hits.get(0);
        }
        return null;
    }

    /** Main thread: the shown views under root that match, in view-tree order (TalkBack's reading order). */
    static List<View> all(View root, Predicate<View> match) {
        List<View> out = new ArrayList<>();
        collect(root, match, out);
        return out;
    }

    private static void collect(View v, Predicate<View> match, List<View> out) {
        if (!v.isShown()) return;
        if (match.test(v)) out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), match, out);
    }

    /** Main thread: the root of a window over the home (a pop-up, a menu) showing this text, or null. */
    static View popupWith(String text) {
        return popupWhere(v -> v instanceof TextView && text.contentEquals(((TextView) v).getText()));
    }

    /** Main thread: the same, for a text that starts so (a title with a count after it: "Notifiche  ·  2"). */
    static View popupStarting(String prefix) {
        return popupWhere(v -> v instanceof TextView && ((TextView) v).getText().toString().startsWith(prefix));
    }

    /** Main thread: the root of the topmost window over the home with a shown view that matches, or null. */
    static View popupWhere(Predicate<View> match) {
        List<View> roots = roots();
        View home = activityWindow();
        for (int i = roots.size() - 1; i >= 0; i--)
            if (roots.get(i) != home && !all(roots.get(i), match).isEmpty()) return roots.get(i);
        return null;
    }

    /** Main thread: the shown TextViews under root (null: none) with exactly this text. */
    static List<View> texts(View root, String text) {
        return root == null ? new ArrayList<>() : all(root, v -> v instanceof TextView && text.contentEquals(((TextView) v).getText()));
    }

    /** Main thread: a shown text under root (null: none) starts so (the shell suite's `has`). */
    static boolean hasPrefix(View root, String prefix) {
        return root != null && !all(root, v -> v instanceof TextView && ((TextView) v).getText().toString().startsWith(prefix)).isEmpty();
    }

    /** Main thread: the shown TextViews under root with exactly this text that a person can see (as UI Automator reads the screen). */
    static List<View> seen(View root, String text) {
        return all(root, v -> v instanceof TextView && text.contentEquals(((TextView) v).getText()) && visibleToUser(v));
    }

    /** Main thread: on screen, not covered by its parents' clipping, not transparent: what accessibility (TalkBack, UI Automator) reports. */
    static boolean visibleToUser(View v) {
        android.view.accessibility.AccessibilityNodeInfo info = v.createAccessibilityNodeInfo();
        return info.isVisibleToUser();
    }

    /** Main thread: the window of the resumed activity (the home), or null between activities. */
    static View activityWindow() {
        for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
            return a.getWindow().getDecorView();
        return null;
    }

    /** Main thread: the resumed activity's window has the input focus (Android routes input to it; it is drawn). */
    static boolean activityFocused() {
        View w = activityWindow();
        return w != null && w.hasWindowFocus();
    }

    /** Main thread: the view's centre on screen. */
    static float[] centre(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new float[]{at[0] + v.getWidth() / 2f, at[1] + v.getHeight() / 2f};
    }

    /**
     * Waits until the view's centre on screen is the same two frames in a row, then returns it: a sheet or pop-up that
     * slides in moves its rows under a tap (CI: “Nascondi” read mid-slide, the tap landed on the row above it).
     */
    static float[] centreAtRest(Supplier<View> view) throws InterruptedException {
        float[][] last = {null};
        until(() -> "the view never came to rest", () -> {
            View v = view.get();
            float[] c = v == null ? null : centre(v);
            boolean rest = c != null && last[0] != null && c[0] == last[0][0] && c[1] == last[0][1];
            last[0] = c;
            return rest;
        });
        return last[0];
    }

    /**
     * Waits until the text is shown in the resumed activity's window (the home) and at rest, then returns its centre on
     * screen. Not the topmost window's: Settings left by Home stays a root for some frames, and its preview draws the
     * home's names (CI: “Tre” read there, the tap landed on the home's weather line and opened Settings again).
     */
    static float[] centreOf(String text) throws InterruptedException {
        Supplier<View> inActivity = () -> {
            List<View> hits = texts(activityWindow(), text);
            return hits.isEmpty() ? null : hits.get(0);
        };
        until(() -> "“" + text + "” is not shown", () -> inActivity.get() != null);
        return centreAtRest(inActivity); // a home still laying itself out after a launch moves its rows under a tap
    }

    /** Checks the condition on the main thread once a frame until it holds; after 10 s fails with `failure`, read then. */
    static void until(Supplier<String> failure, BooleanSupplier holds) throws InterruptedException {
        until(WAIT_S, failure, holds);
    }

    /** The same, for a state the app reaches in a known longer time (an autoscroll through a long list). */
    static void until(long seconds, Supplier<String> failure, BooleanSupplier holds) throws InterruptedException {
        CountDownLatch met = new CountDownLatch(1);
        boolean[] stop = new boolean[1];
        Throwable[] error = new Throwable[1];
        Choreographer.FrameCallback check = new Choreographer.FrameCallback() {
            @Override public void doFrame(long frameTimeNanos) {
                if (stop[0]) return;
                try {
                    if (holds.getAsBoolean()) { met.countDown(); return; }
                } catch (RuntimeException | Error e) { // here it would kill the app: thrown on the test's thread below
                    error[0] = e;
                    met.countDown();
                    return;
                }
                Choreographer.getInstance().postFrameCallback(this);
            }
        };
        INSTRUMENTATION.runOnMainSync(() -> Choreographer.getInstance().postFrameCallback(check));
        boolean held = met.await(seconds, TimeUnit.SECONDS);
        INSTRUMENTATION.runOnMainSync(() -> stop[0] = true);
        rethrow(error[0]);
        if (!held) fail(onMain(failure) + " (waited " + seconds + " s)");
    }
}
