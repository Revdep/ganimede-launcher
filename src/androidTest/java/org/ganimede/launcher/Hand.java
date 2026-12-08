package org.ganimede.launcher;

import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.test.espresso.InjectEventSecurityException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.platform.view.inspector.WindowInspectorCompat;

import org.hamcrest.Matcher;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * One finger held on one view (an entry of the Home or of a pop-up), with Espresso's touch injection. The whole touch is one
 * ViewAction ({@link #gesture}): the menu a long-press opens takes the window focus, and Espresso picks the root once, at the start.
 */
final class Hand {
    private final UiController ui;
    private final View view;
    private MotionEvent down;
    private float[] at;
    private View menu;

    private Hand(UiController ui, View view) {
        this.ui = ui;
        this.view = view;
    }

    /** The touch {@code script} plays on the view the ViewAction is performed on. */
    static ViewAction gesture(String description, Consumer<Hand> script) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return description; }
            @Override public void perform(UiController ui, View view) { script.accept(new Hand(ui, view)); }
        };
    }

    float[] at() { return at.clone(); }

    /** The menu the long-press opened (after {@link #awaitMenu}). */
    View menu() { return menu; }

    /** Down on the view's centre, held past the long-press timeout. */
    void press() {
        at = GeneralLocation.CENTER.calculateCoordinates(view);
        down = MotionEvents.sendDown(ui, at, Press.FINGER.describePrecision()).down;
        assertNotNull("Espresso injected DOWN", down);
        ui.loopMainThreadForAtLeast(ViewConfiguration.getLongPressTimeout() + 100);
    }

    /**
     * A tap on the view's centre, then the main thread run past the long-press timeout (as {@link #press} holds it): a long
     * press the tap wrongly left running has fired by now.
     */
    void tap() {
        float[] centre = GeneralLocation.CENTER.calculateCoordinates(view);
        downAt(centre[0], centre[1]);
        release();
        ui.loopMainThreadForAtLeast(ViewConfiguration.getLongPressTimeout() + 100);
    }

    /** Whether a menu sheet is open in any window of the app. */
    boolean menuOpen() {
        return menuSheet() != null;
    }

    /** Down at (x, y) on screen, not held: a drag starts there (a handle drawn smaller than its view, in the preview). */
    void downAt(float x, float y) {
        at = new float[]{x, y};
        down = MotionEvents.sendDown(ui, at, Press.FINGER.describePrecision()).down;
        assertNotNull("Espresso injected DOWN", down);
    }

    /** Waits for the long-press menu: its window added (seen from {@code anchor}'s window), then focused with the row {@code row} shown. */
    void awaitMenu(View anchor, int row) {
        await("the long-press opened a menu", anchor, v -> (menu = menuSheet()) != null);
        await("the long-press menu focused, with its row " + row + " shown", menu, v -> v.hasWindowFocus()
                && v.findViewById(row) != null && v.findViewById(row).isShown());
    }

    void await(String what, View anchor, Predicate<View> condition) {
        ViewConditionIdlingResource.await(ui, what, anchor, condition);
    }

    /** Moves the held finger to (x, y) in 12 steps over {@code duration} ms, or in one step at once (0). */
    void moveTo(float x, float y, long duration) {
        assertNotNull("there is a held DOWN", down);
        int steps = duration == 0 ? 1 : 12;
        float[] from = at.clone();
        for (int step = 1; step <= steps; step++) {
            at = new float[]{from[0] + (x - from[0]) * step / steps, from[1] + (y - from[1]) * step / steps};
            assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, down, at));
            if (duration > 0) ui.loopMainThreadForAtLeast(duration / steps);
            else ui.loopMainThreadUntilIdle();
        }
    }

    void backAndRelease() {
        long now = SystemClock.uptimeMillis();
        try {
            assertTrue("Espresso injected Back DOWN", ui.injectKeyEvent(
                    new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)));
            assertTrue("Espresso injected Back UP", ui.injectKeyEvent(
                    new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)));
        } catch (InjectEventSecurityException e) {
            throw new AssertionError("Espresso could not inject Back", e);
        }
        release();
    }

    void release() {
        assertNotNull("there is a held DOWN", down);
        assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, down, at));
        down.recycle();
        down = null;
    }

    /** The held finger taken away by the system (ACTION_CANCEL): the gesture is interrupted, it does not end. */
    void cancel() {
        assertNotNull("there is a held DOWN", down);
        MotionEvent cancel = MotionEvent.obtain(down.getDownTime(), SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, at[0], at[1], 0);
        try {
            assertTrue("Espresso injected CANCEL", ui.injectMotionEvent(cancel)); // MotionEvents.sendCancel only logs a failure
        } catch (InjectEventSecurityException e) {
            throw new AssertionError("Espresso could not inject CANCEL", e);
        } finally {
            cancel.recycle();
        }
        down.recycle();
        down = null;
    }

    /** Espresso's window lookup also supports API 26–28 while a ViewAction holds the touch stream. */
    private static View menuSheet() {
        try {
            for (View root : WindowInspectorCompat.getGlobalWindowViews()) {
                View sheet = root.findViewById(R.id.menu_sheet);
                if (sheet != null) return sheet;
            }
        } catch (WindowInspectorCompat.ViewRetrievalException e) {
            throw new AssertionError("could not find the entry menu's window", e);
        }
        return null;
    }
}
