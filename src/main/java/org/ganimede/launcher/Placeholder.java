package org.ganimede.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

import org.ganimede.launcher.core.Colors;

/** A selectable part with no content: a faded label in a dashed outline, as tall as the real part, whose room the preview makes for it. */
final class Placeholder extends TextView {
    Placeholder(Context c) {
        super(c);
        float dp = getResources().getDisplayMetrics().density;
        setPadding(Math.round(12 * dp), 0, Math.round(12 * dp), 0);
        setGravity(Gravity.CENTER_VERTICAL);
        setAlpha(0.5f);
    }

    /** {@code minHeightDp}: the height of the real part it stands for; the text is the user's size. */
    void look(String name, float sp, int fg, Typeface face, boolean light, int minHeightDp) {
        float dp = getResources().getDisplayMetrics().density;
        setMinHeight(Math.round(minHeightDp * dp));
        setText(name);
        setTextSize(sp);
        setTextColor(fg);
        setTypeface(Typeface.create(face, Typeface.NORMAL));
        if (light) setShadowLayer(5 * dp, 0, dp, 0x66000000); else setShadowLayer(0, 0, 0, 0);
        GradientDrawable outline = new GradientDrawable();
        outline.setCornerRadius(8 * dp);
        outline.setStroke(Math.round(1.5f * dp), Colors.alpha(fg, 0x66), Math.round(6 * dp), Math.round(4 * dp));
        setBackground(outline);
    }
}
