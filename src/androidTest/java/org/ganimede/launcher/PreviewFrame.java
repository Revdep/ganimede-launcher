package org.ganimede.launcher;

import android.graphics.Rect;
import android.view.View;

/**
 * Where a view sits in a screen, in fractions of its height (and width): on the Home (the window) and in the Settings
 * preview (the measured phone frame, with its real scale).
 */
final class PreviewFrame {
    private PreviewFrame() {}

    /** The preview's phone frame on screen: left, top, width, height. */
    static float[] frame(View preview) {
        // SettingsPreview's first child is the real SettingsZoom: its measured bounds are the phone frame.
        Rect box = bounds(((android.view.ViewGroup) preview).getChildAt(0));
        return new float[]{box.left, box.top, box.width(), box.height()};
    }

    /** {left, top, centre x, centre y} of the view in the preview's frame, each a fraction. */
    static float[] inPreview(View preview, View part) {
        return fractions(bounds(part), frame(preview));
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

    /** getLocationOnScreen already includes scaling; the dimensions must include it too. */
    static Rect bounds(View view) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        float scale = view.getScaleX() * scaleOnScreen(view);
        return new Rect(xy[0], xy[1], xy[0] + Math.round(view.getWidth() * scale),
                xy[1] + Math.round(view.getHeight() * scale));
    }

    /** The marks are outside SettingsZoom, so their ancestor scale is 1. */
    static float miniatureScale(View preview) {
        return frame(preview)[2] / preview.getResources().getDisplayMetrics().widthPixels;
    }

    private static float[] fractions(Rect r, float[] f) {
        return new float[]{(r.left - f[0]) / f[2], (r.top - f[1]) / f[3], (r.exactCenterX() - f[0]) / f[2], (r.exactCenterY() - f[1]) / f[3]};
    }
}
