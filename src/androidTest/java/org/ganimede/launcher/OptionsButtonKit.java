package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.widget.TextView;

/**
 * The options button as issue 238 made it for Customize (personalize_more) and issue 248 for the button's page (button_more),
 * read the same way on both: its place across the page, its fill from the drawable, its title and what TalkBack reads.
 */
final class OptionsButtonKit {
    /** Two accents of the palette the user picks from (SettingsLook.accents), far apart in hue: amber ~36°, blue ~217°. */
    static final int AMBER = 0xFFF6C177, BLUE = 0xFF8AB4F8;

    /** The user's configuration (SEED194 and the button with their own image, ButtonEditorKit) with {@code accent}. */
    static void seed(GanimedeRule app, int accent) {
        ButtonEditorKit.seed(app);
        assertTrue(app.prefs().edit().putInt("accent", accent).commit());
    }

    /** The page's width less 16 dp a side (the screen's content: the settings page fills it). */
    static void pageWideLess16dpEachSide(View button) {
        float dp = button.getResources().getDisplayMetrics().density;
        Rect b = WidgetPanelKit.bounds(button), page = WidgetPanelKit.bounds(button.getRootView().findViewById(android.R.id.content));
        assertEquals("it starts 16 dp in from the page's start " + page + ": " + b, page.left + 16 * dp, b.left, 1);
        assertEquals("it ends 16 dp in from the page's end " + page + ": " + b, page.right - 16 * dp, b.right, 1);
    }

    /** The colour {@code button} is filled with, read from its drawable: a fill under its ripple, and seen. */
    static int fill(View button) {
        Integer fill = fillOf(button.getBackground(), button.getDrawableState());
        assertNotNull("the options button has a filled ground (a shape or colour under its ripple): " + button.getBackground(), fill);
        assertTrue("its fill is seen, not transparent: " + hex(fill), Color.alpha(fill) > 0);
        return fill;
    }

    /** The first fill under a ripple or layers (the ripple's mask is not drawn), or null: no fill. */
    static Integer fillOf(Drawable d, int[] state) {
        if (d instanceof GradientDrawable g) return g.getColor() == null ? null : g.getColor().getColorForState(state, g.getColor().getDefaultColor());
        if (d instanceof ColorDrawable c) return c.getColor();
        if (d instanceof LayerDrawable l)
            for (int i = 0; i < l.getNumberOfLayers(); i++) {
                if (l.getId(i) == android.R.id.mask) continue;
                Integer c = fillOf(l.getDrawable(i), state);
                if (c != null) return c;
            }
        return null;
    }

    /** The fill's hue is the chosen accent's, nearer to it than to the other one (a soft accent keeps its hue). */
    static void nearer(String what, int fill, int chosen, int other) {
        float[] f = hsv(fill);
        assertTrue(what + ": the fill " + hex(fill) + " has a colour, not a grey", f[1] > 0.05f);
        assertTrue(what + ": the fill " + hex(fill) + " is in the hue of " + hex(chosen) + ", not of " + hex(other),
                hueGap(f[0], hsv(chosen)[0]) < hueGap(f[0], hsv(other)[0]));
    }

    /** {@code button} shows {@code title} as a line of its own and TalkBack starts with it. */
    static void named(View button, String title) {
        boolean shown = false;
        for (TextView t : WidgetPanelKit.descendants(button, TextView.class)) shown |= title.contentEquals(t.getText());
        assertTrue("the button's title line reads “" + title + "”", shown);
        assertTrue("TalkBack starts with “" + title + "”: " + button.getContentDescription(),
                String.valueOf(button.getContentDescription()).startsWith(title + ". "));
    }

    static String hex(int c) { return String.format("#%08X", c); }

    private static float[] hsv(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        return hsv;
    }

    private static float hueGap(float a, float b) {
        float d = Math.abs(a - b) % 360;
        return Math.min(d, 360 - d);
    }

    private OptionsButtonKit() {}
}
