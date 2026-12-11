package org.ganimede.launcher;

import static org.junit.Assert.fail;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitor;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What a window shows at each frame it really draws, read on the main thread (the flickers, issues 257-265: a wrong state seen
 * for a frame or a few). An OnDrawListener, not a pre-draw one as AnimatorKit.Frames: it runs only once every pre-draw listener
 * let the frame through, so a frame the app cancels to lay out again is never counted. Made before the action; on a view not
 * attached yet (an activity just created) Android hands the listener to its window when it attaches.
 */
final class Drawn<T> implements AutoCloseable {
    private final View view;
    private final List<T> frames = new ArrayList<>();
    private final ViewTreeObserver.OnDrawListener drawn;

    Drawn(View view, Supplier<T> read) {
        this.view = view;
        drawn = () -> frames.add(read.get());
        onMain(() -> view.getViewTreeObserver().addOnDrawListener(drawn));
    }

    /** Something the test does while activities are made (it may wait, or fail). */
    interface Action { void run() throws Exception; }

    /**
     * Runs the action recording, from its creation on, what each activity of that class made meanwhile draws ({@code read}
     * built from the activity, its content set); the recorders, in the order the activities were made.
     */
    static <T> List<Drawn<T>> ofCreated(String className, Function<Activity, Supplier<T>> read, Action action) throws Exception {
        List<Drawn<T>> made = new ArrayList<>();
        ActivityLifecycleCallback created = (a, stage) -> {
            if (stage == Stage.CREATED && a.getComponentName().getClassName().equals(className))
                made.add(new Drawn<>(a.getWindow().getDecorView(), read.apply(a)));
        };
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        onMain(() -> monitor.addLifecycleCallback(created));
        try {
            action.run();
        } finally {
            onMain(() -> monitor.removeLifecycleCallback(created));
        }
        return made;
    }

    /** Every frame drawn so far, in order. */
    List<T> frames() {
        List<T> copy = new ArrayList<>();
        onMain(() -> copy.addAll(frames));
        return copy;
    }

    /** The first frame drawn where {@code shown} holds; fails naming {@code what} when none was. */
    T first(String what, Predicate<T> shown) {
        List<T> all = frames();
        for (T frame : all) if (shown.test(frame)) return frame;
        fail("no frame was drawn with " + what + "; frames drawn: " + all);
        return null;
    }

    /** How opaque the view is drawn: its alpha times its parents'. */
    static float alpha(View view) {
        float alpha = 1;
        for (View at = view; at != null; at = at.getParent() instanceof View parent ? parent : null) alpha *= at.getAlpha();
        return alpha;
    }

    @Override public void close() {
        onMain(() -> {
            ViewTreeObserver tree = view.getViewTreeObserver();
            if (tree.isAlive()) tree.removeOnDrawListener(drawn);
        });
    }

    private static void onMain(Runnable work) {
        if (Looper.myLooper() == Looper.getMainLooper()) work.run();
        else InstrumentationRegistry.getInstrumentation().runOnMainSync(work);
    }
}
