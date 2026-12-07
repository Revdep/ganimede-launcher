package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/** The animators running in a test (instrumentation turns them off), and what a view shows on each frame meanwhile. */
final class AnimatorKit {
    /**
     * Runs {@code check} with the animators ten times slower, then puts animator_duration_scale back.
     * The process reads the scale once, when it first reaches the window manager; later changes reach it only through
     * onAnimatorScaleChanged, which the window manager sends to the sessions that have a window. So a window of the app
     * must be open first, with the scale the process already agrees on, and the scale changes after, awaited on
     * ValueAnimator's own event.
     */
    static void slow(Runnable check) {
        assumeTrue("waiting for the animator scale needs ValueAnimator's listener, Android 13 (API 33)", Build.VERSION.SDK_INT >= 33);
        String scale = Shell.putSetting("global", "animator_duration_scale", "10");
        AnimatorsOn running = new AnimatorsOn();
        try {
            ValueAnimator.registerDurationScaleChangeListener(running);
            IdlingRegistry.getInstance().register(running); // a change already applied: isIdleNow sees it
            onIdle();
            boolean[] on = new boolean[1];
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> on[0] = ValueAnimator.areAnimatorsEnabled());
            assertTrue("this check needs the animators running", on[0]);
            check.run();
        } finally {
            IdlingRegistry.getInstance().unregister(running);
            ValueAnimator.unregisterDurationScaleChangeListener(running);
            Shell.restoreSetting("global", "animator_duration_scale", scale);
        }
    }

    /** Idle once the process's animators run; woken by the scale's change event, which comes on a binder thread. */
    private static final class AnimatorsOn implements IdlingResource, ValueAnimator.DurationScaleChangeListener {
        private volatile ResourceCallback callback;

        @Override public String getName() { return "the process's animators running (animator_duration_scale applied)"; }

        @Override public boolean isIdleNow() { return ValueAnimator.areAnimatorsEnabled(); }

        @Override public void registerIdleTransitionCallback(ResourceCallback callback) { this.callback = callback; }

        @Override public void onChanged(float scale) {
            ResourceCallback c = callback;
            if (scale != 0 && c != null) c.onTransitionToIdle();
        }
    }

    /** What {@code read} gives now and at every frame of {@code v}'s window until stop(), read on the main thread. */
    static final class Frames {
        final List<Integer> values = new ArrayList<>();
        private final View v;
        private final ViewTreeObserver.OnPreDrawListener frame;

        Frames(View v, IntSupplier read) {
            this.v = v;
            frame = () -> {
                values.add(read.getAsInt());
                return true;
            };
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                values.add(read.getAsInt());
                v.getViewTreeObserver().addOnPreDrawListener(frame);
            });
        }

        void stop() {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> v.getViewTreeObserver().removeOnPreDrawListener(frame));
        }
    }

    private AnimatorKit() {}
}
