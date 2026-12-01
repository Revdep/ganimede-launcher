package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static org.hamcrest.Matchers.is;

import android.view.View;
import android.view.ViewTreeObserver;

import androidx.test.espresso.IdlingResource;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.function.Predicate;

/** An event-driven Espresso wait for a state reached while a view lays out, animates, or detaches. */
final class ViewConditionIdlingResource implements IdlingResource, View.OnAttachStateChangeListener,
        ViewTreeObserver.OnPreDrawListener, ViewTreeObserver.OnGlobalLayoutListener,
        ViewTreeObserver.OnWindowFocusChangeListener, AutoCloseable {
    private final String name;
    private final View view;
    private final Predicate<View> condition;
    private ResourceCallback callback;
    private boolean transitioned;

    ViewConditionIdlingResource(String name, View view, Predicate<View> condition) {
        this.name = name;
        this.view = view;
        this.condition = condition;
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            view.addOnAttachStateChangeListener(this);
            listen();
        });
    }

    static void await(String name, View view, Predicate<View> condition) {
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource(name, view, condition)) {
            IdlingRegistry.getInstance().register(idle);
            try {
                if (!idle.isIdleNow()) onView(isRoot()).inRoot(withDecorView(is(view.getRootView())))
                        .check((root, missing) -> { if (missing != null) throw missing; });
            } finally {
                IdlingRegistry.getInstance().unregister(idle);
            }
        }
    }

    @Override public String getName() { return name; }

    @Override public boolean isIdleNow() {
        boolean idle = condition.test(view);
        if (idle) transition();
        return idle;
    }

    @Override public void registerIdleTransitionCallback(ResourceCallback callback) {
        this.callback = callback;
        if (condition.test(view)) transition();
    }

    @Override public boolean onPreDraw() { transitionIfReady(); return true; }

    @Override public void onGlobalLayout() { transitionIfReady(); }

    @Override public void onWindowFocusChanged(boolean hasFocus) { transitionIfReady(); }

    @Override public void onViewAttachedToWindow(View v) { listen(); transitionIfReady(); }

    @Override public void onViewDetachedFromWindow(View v) { transitionIfReady(); }

    @Override public void close() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            view.removeOnAttachStateChangeListener(this);
            ViewTreeObserver observer = view.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(this);
                observer.removeOnGlobalLayoutListener(this);
                observer.removeOnWindowFocusChangeListener(this);
            }
        });
    }

    private void listen() {
        ViewTreeObserver observer = view.getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnPreDrawListener(this);
            observer.removeOnGlobalLayoutListener(this);
            observer.addOnPreDrawListener(this);
            observer.addOnGlobalLayoutListener(this);
            observer.removeOnWindowFocusChangeListener(this);
            observer.addOnWindowFocusChangeListener(this);
        }
    }

    private void transitionIfReady() {
        if (condition.test(view)) transition();
    }

    private void transition() {
        if (transitioned) return;
        transitioned = true;
        if (callback != null) callback.onTransitionToIdle();
    }
}
