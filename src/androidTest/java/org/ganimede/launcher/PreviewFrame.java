package org.ganimede.launcher;

import android.graphics.Rect;
import android.view.View;

/**
 * Where a view sits in a screen, in fractions of its height (and width): on the Home (the window) and in the Settings
 * preview (its phone frame: the box less 4 dp above and below, as wide as the screen's ratio makes it, as FavouriteBounds).
 */
final class PreviewFrame {
    private PreviewFrame() {}

    /** The preview's phone frame on screen: left, top, width, height. */
    static float[] frame(View preview) {
        Rect box = WidgetPanelKit.bounds(preview);
        float dp = FavouriteBounds.density(preview), top = box.top + 4 * dp, height = box.bottom - 8 * dp - top;
        float width = height * preview.getResources().getDisplayMetrics().widthPixels / preview.getResources().getDisplayMetrics().heightPixels;
        return new float[]{(box.left + box.right - width) / 2, top, width, height};
    }

    /** {left, top, centre x, centre y} of the view in the preview's frame, each a fraction. */
    static float[] inPreview(View preview, View part) {
        return fractions(WidgetPanelKit.bounds(part), frame(preview));
    }

    /** The same on the Home: the window is the frame. */
    static float[] onHome(View part) {
        Rect w = WidgetPanelKit.bounds(part.getRootView());
        return fractions(WidgetPanelKit.bounds(part), new float[]{w.left, w.top, w.width(), w.height()});
    }

    /** How much the miniature shrinks a view: the product of its parents' scales. */
    static float scaleOnScreen(View v) {
        float s = 1;
        for (android.view.ViewParent p = v.getParent(); p instanceof View parent; p = parent.getParent()) s *= parent.getScaleX();
        return s;
    }

    private static float[] fractions(Rect r, float[] f) {
        return new float[]{(r.left - f[0]) / f[2], (r.top - f[1]) / f[3], (r.exactCenterX() - f[0]) / f[2], (r.exactCenterY() - f[1]) / f[3]};
    }
}
