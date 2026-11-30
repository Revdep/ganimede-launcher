package org.ganimede.launcher;

import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static org.hamcrest.Matchers.anyOf;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.inspector.WindowInspector;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.ScrollView;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;

import org.hamcrest.Matcher;

import java.util.List;

/**
 * Icons as the app draws them, read in its own process (was e2e/lib.sh capture, colour_pixels, box, pixel, alike, same): a
 * view drawn on an opaque black Bitmap stands for its crop of the screen over the dark wallpaper. Same colours and the same
 * tolerances as the shell's ImageMagick checks (-fuzz 4%, alike within 10 a channel), without a screenshot or the wallpaper.
 */
final class Pictures {
    static final int RED = 0xFFE01010, WHITE = 0xFFFFFFFF;
    private static final double FUZZ = 0.04 * 255 * Math.sqrt(3); // ImageMagick's -fuzz 4%: a distance in RGB

    private Pictures() {}

    /** Main thread: the shown view with this accessible name, in the topmost window that has one, or null. */
    static View described(String desc) {
        List<View> roots = WindowInspector.getGlobalWindowViews();
        for (int i = roots.size() - 1; i >= 0; i--) {
            List<View> hits = Windows.all(roots.get(i), v -> v.getContentDescription() != null && desc.contentEquals(v.getContentDescription()));
            if (!hits.isEmpty()) return hits.get(0);
        }
        return null;
    }

    /**
     * Waits for the view named desc to show its icons as they stay, then draws it. rendered: the look is drawn on the app's
     * icon thread (a plate, a glyph treatment, the built-in set), which first shows a placeholder and then a BitmapDrawable of
     * the drawn picture; otherwise (Original without a plate, an old-style icon) the app's own drawable is shown at once.
     */
    static Bitmap icon(String desc, boolean rendered) throws InterruptedException {
        Windows.until(() -> "“" + desc + "” is not shown with its final icon", () -> settled(described(desc), rendered));
        return Windows.onMain(() -> draw(described(desc)));
    }

    /** Main thread: every icon in v shows its final drawable, and there is at least one. */
    static boolean settled(View v, boolean rendered) {
        if (v == null) return false;
        List<View> icons = Windows.all(v, x -> x instanceof ImageView && ((ImageView) x).getDrawable() != null);
        if (icons.isEmpty()) return false;
        for (View i : icons) {
            Drawable d = ((ImageView) i).getDrawable();
            if (rendered && !(d instanceof BitmapDrawable)) return false;
        }
        return true;
    }

    /** Main thread: the view as it draws itself, over opaque black. */
    static Bitmap draw(View v) {
        assertTrue("nothing to draw: " + v, v != null && v.getWidth() > 0 && v.getHeight() > 0);
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        b.eraseColor(Color.BLACK);
        v.draw(new Canvas(b));
        return b;
    }

    /** colour_pixels: how many pixels have that colour (within -fuzz 4%). */
    static int count(Bitmap b, int colour) {
        int n = 0;
        for (int p : pixels(b)) if (near(p, colour)) n++;
        return n;
    }

    /** box: the rectangle around the pixels of that colour, or null when none. */
    static Rect box(Bitmap b, int colour) {
        Rect r = null;
        for (int y = 0; y < b.getHeight(); y++)
            for (int x = 0; x < b.getWidth(); x++)
                if (near(b.getPixel(x, y), colour)) {
                    if (r == null) r = new Rect(x, y, x + 1, y + 1);
                    else r.union(x, y, x + 1, y + 1);
                }
        return r;
    }

    /** The doubled offset between the centres of a and b ({dx, dy}): the shell's (2x + w) - (2qx + qw). */
    static int[] offset(Rect a, Rect b) {
        return new int[]{(a.left + a.right) - (b.left + b.right), (a.top + a.bottom) - (b.top + b.bottom)};
    }

    /** alike: every channel within 10. */
    static boolean alike(int a, int b) {
        return Math.abs(Color.red(a) - Color.red(b)) <= 10 && Math.abs(Color.green(a) - Color.green(b)) <= 10
                && Math.abs(Color.blue(a) - Color.blue(b)) <= 10;
    }

    static boolean near(int p, int colour) {
        int dr = Color.red(p) - Color.red(colour), dg = Color.green(p) - Color.green(colour), db = Color.blue(p) - Color.blue(colour);
        return Math.sqrt(dr * dr + dg * dg + db * db) <= FUZZ;
    }

    /** Rec. 709 luma, 0..1 (ImageMagick's -colorspace gray). */
    static double gray(int p) {
        return (0.2126 * Color.red(p) + 0.7152 * Color.green(p) + 0.0722 * Color.blue(p)) / 255;
    }

    static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    /** fdiff: how many pixels differ (no fuzz); -1 when the sizes differ. */
    static int diff(Bitmap a, Bitmap b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return -1;
        int[] pa = pixels(a), pb = pixels(b);
        int n = 0;
        for (int i = 0; i < pa.length; i++) if (pa[i] != pb[i]) n++;
        return n;
    }

    static Bitmap crop(Bitmap b, Rect r) {
        return Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height());
    }

    static String hex(int p) {
        return String.format("#%06X", p & 0xFFFFFF);
    }

    /**
     * Scrolls every ScrollView and HorizontalScrollView around the view so it sits in their middle, before a tap. Espresso's
     * scrollTo stops as soon as the view is on screen, which can be the bottom edge under the gesture bar (Settings draws
     * edge to edge): a tap there goes to the system, and the view never hears it (CI: the custom tile at y 2224-2380 of 2424,
     * the picker never opened); a tile half off a sideways row is the same.
     */
    static ViewAction centred() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() {
                return isDescendantOfA(anyOf(isAssignableFrom(ScrollView.class), isAssignableFrom(HorizontalScrollView.class)));
            }

            @Override public String getDescription() { return "scroll to the middle of its scrolling parents"; }

            @Override public void perform(UiController uiController, View view) {
                Tap.toMiddle(view);
                uiController.loopMainThreadUntilIdle();
            }
        };
    }
}
