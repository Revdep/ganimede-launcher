package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.ganimede.launcher.Pictures.centred;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;

/** Espresso taps on a page that scrolls (Settings, its pill strips and tile rows), the target first in the middle (Pictures.centred). */
final class Tap {
    private Tap() {}

    /** The view with exactly this text, brought to the middle of its scrolling parents, then tapped. */
    static void text(String text) {
        onView(withText(text)).perform(centred(), click());
    }

    /** The same, for a view known by its description. */
    static void described(String description) {
        onView(withContentDescription(description)).perform(centred(), click());
    }

    /** Main thread: the scrolling of Pictures.centred(), also for a window Espresso can't pick (a pop-up of the home, not a dialog). */
    static void toMiddle(View view) {
        for (View p = view; p.getParent() instanceof View; p = (View) p.getParent()) {
            ViewGroup parent = (ViewGroup) p.getParent();
            if (!(parent instanceof ScrollView || parent instanceof HorizontalScrollView)) continue;
            Rect r = new Rect();
            view.getDrawingRect(r);
            parent.offsetDescendantRectToMyCoords(view, r);
            if (parent instanceof ScrollView) parent.scrollTo(0, r.centerY() - parent.getHeight() / 2); // scrollTo clamps to the content
            else parent.scrollTo(r.centerX() - parent.getWidth() / 2, 0);
        }
    }
}
