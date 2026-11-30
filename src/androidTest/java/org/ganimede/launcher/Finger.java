package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.app.UiAutomation;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import androidx.test.platform.app.InstrumentationRegistry;

/**
 * One finger on the touch screen, through Android's input dispatcher as a real one (UiAutomation, what UI Automator uses
 * underneath), and the Back key. Each event is stamped with the gesture's own time (the down time plus its planned offset)
 * and sent when that time comes: a device that stalls mid-gesture delays the events but never changes what they say.
 * `input swipe` (the shell suite's) waits for the app to finish each event and stamps the next with the clock after it: a
 * DOWN that took longer than a 200 ms swipe left no MOVE at all, and a DOWN and an UP far apart are a tap (run 46270102899,
 * gestures: "swipe up: no drawer").
 */
final class Finger {
    private static final long STEP_MS = 10;
    private final UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
    private long downAt, at;
    private float x, y;

    void down(float x, float y) {
        downAt = at = SystemClock.uptimeMillis();
        this.x = x;
        this.y = y;
        assertTrue("DOWN at " + x + "," + y + " not delivered", send(MotionEvent.ACTION_DOWN, true));
    }

    /** The finger stayed where it is until now (held while the app answered, a long-press): the next move starts now. */
    void still() {
        at = Math.max(at, SystemClock.uptimeMillis());
    }

    /** Glides from where the finger is to (toX, toY) in ms, a step every 10 ms (one step when ms is 0). */
    void moveTo(float toX, float toY, long ms) {
        float fromX = x, fromY = y;
        long from = at;
        int n = (int) Math.max(1, ms / STEP_MS);
        for (int i = 1; i <= n; i++) {
            at = from + ms * i / n;
            x = fromX + (toX - fromX) * i / n;
            y = fromY + (toY - fromY) * i / n;
            assertTrue("MOVE to " + x + "," + y + " not queued", send(MotionEvent.ACTION_MOVE, false));
        }
    }

    /** Lifts the finger where it is; false when no window took it (the one it went down on is gone). */
    boolean up() {
        return send(MotionEvent.ACTION_UP, true);
    }

    void swipe(float x1, float y1, float x2, float y2, long ms) {
        down(x1, y1);
        moveTo(x2, y2, ms);
        assertTrue("UP at " + x2 + "," + y2 + " not delivered", up());
    }

    void tap(float x, float y) {
        down(x, y);
        at += 50;
        assertTrue("UP of the tap at " + x + "," + y + " not delivered", up());
    }

    /** The Back key, pressed and released, each delivered before this returns. */
    void back() {
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
            assertTrue("Back not delivered", automation.injectInputEvent(
                    new KeyEvent(now, now, action, KeyEvent.KEYCODE_BACK, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD), true));
    }

    /**
     * Waits for the event's own time (a finger's pace, not a wait for the app), then sends it; handled: returns once the app
     * has handled it (DOWN, UP). A MOVE doesn't wait: a finger goes on whether the app keeps up or not, and the app takes its
     * MOVEs once a frame (waiting for each made a 1.5 s glide last 7 s on CI's emulator).
     */
    private boolean send(int action, boolean handled) {
        long ahead = at - SystemClock.uptimeMillis();
        if (ahead > 0) SystemClock.sleep(ahead);
        MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
        p.id = 0;
        p.toolType = MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        c.x = x;
        c.y = y;
        c.pressure = action == MotionEvent.ACTION_UP ? 0 : 1;
        c.size = 1;
        MotionEvent e = MotionEvent.obtain(downAt, at, action, 1, new MotionEvent.PointerProperties[]{p},
                new MotionEvent.PointerCoords[]{c}, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            return automation.injectInputEvent(e, handled);
        } finally {
            e.recycle();
        }
    }
}
