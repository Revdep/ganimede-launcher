package org.ganimede.launcher;

import android.view.View;

import androidx.test.platform.app.InstrumentationRegistry;

/** What a finger does on the home: its menu from a long-press on an empty spot, the search from a swipe up. */
final class Home {
    private final Finger finger;

    Home(Finger finger) { this.finger = finger; }

    /** The point the shell suite pressed for an empty spot (540, 1900 of a 1080 x 2424 screen), on this screen. */
    float[] emptySpot() {
        return Windows.onMain(() -> {
            View w = Windows.activityWindow();
            return new float[]{w.getWidth() / 2f, w.getHeight() * 1900f / 2424f};
        });
    }

    /** Long-presses an empty spot until the home menu shows, lifts, then taps the row once its menu has the focus. */
    void menu(String row) throws InterruptedException {
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        hold(emptySpot(), row);
    }

    /** Long-presses there, in place, until a menu with the row shows; lifts, then taps the row once its menu has the focus. */
    void hold(float[] at, String row) throws InterruptedException {
        press(at, row);
        tapInPopup(row);
    }

    /** Long-presses there, in place, until a menu with the row shows, and lifts. */
    void press(float[] at, String row) throws InterruptedException {
        finger.down(at[0], at[1]);
        Windows.until(() -> "the long-press at " + at[0] + "," + at[1] + " opened no menu with “" + row + "”", () -> Windows.popupWith(row) != null);
        finger.still();
        finger.up();
    }

    /** Long-press on one point until the item's menu shows (row), then carried to the other in ms and lifted there. */
    void drag(float[] from, float[] to, String row, long ms) throws InterruptedException {
        finger.down(from[0], from[1]);
        Windows.until(() -> "the long-press at " + from[0] + "," + from[1] + " opened no menu with “" + row + "”", () -> Windows.popupWith(row) != null);
        finger.still();
        finger.moveTo(to[0], to[1], ms);
        finger.up();
    }

    /** Taps the text in the window over the home that shows it, once that window has the focus. */
    void tapInPopup(String text) throws InterruptedException {
        Windows.until(() -> "no window with “" + text + "” got the focus", () -> {
            View p = Windows.popupWith(text);
            return p != null && p.hasWindowFocus();
        });
        float[] c = Windows.centreAtRest(() -> {
            View p = Windows.popupWith(text);
            return p == null ? null : Windows.texts(p, text).get(0);
        });
        finger.tap(c[0], c[1]);
    }

    /** Swipes up from the empty spot until the search shows, then types into it (key events to the focused field). */
    void search(String typed) throws InterruptedException {
        // the home laid out and focused: a swipe on a home still building itself after a launch opened nothing (CI, 1 in 4)
        Windows.until(() -> "the home never got the window focus", () -> Windows.activityFocused() && !Windows.activityWindow().isLayoutRequested());
        float[] at = emptySpot();
        finger.swipe(at[0], at[1], at[0], at[1] - (at[1] * 1300f / 1900f), 150);
        Windows.until(() -> "the swipe up opened no search field with the focus (focus on " + Windows.activityWindow().findFocus()
                + ", window focus " + Windows.activityFocused() + ")", () -> {
            View f = Windows.activityWindow() == null ? null : Windows.activityWindow().findFocus();
            return f instanceof android.widget.EditText && f.isShown() && Windows.activityFocused();
        });
        InstrumentationRegistry.getInstrumentation().sendStringSync(typed);
    }

    /** Taps the view described so in the focused window over the home, scrolled to the middle of its scrolling parents first. */
    void tapDescribed(String description) throws InterruptedException {
        tapOver("“" + description + "”", v -> description.contentEquals(String.valueOf(v.getContentDescription())));
    }

    /** The same, for a text. */
    void tapText(String text) throws InterruptedException {
        tapOver("“" + text + "”", v -> v instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView) v).getText()));
    }

    private void tapOver(String what, java.util.function.Predicate<View> match) throws InterruptedException {
        View[] hit = {null};
        Windows.until(() -> "no " + what + " in a focused window over the home", () -> {
            View root = Windows.popupWhere(match);
            if (root == null || !root.hasWindowFocus()) return false;
            hit[0] = Windows.all(root, match).get(0);
            return true;
        });
        Windows.onMain(() -> {
            Tap.toMiddle(hit[0]);
            return null;
        });
        float[] c = Windows.centreAtRest(() -> hit[0]);
        finger.tap(c[0], c[1]);
    }
}
