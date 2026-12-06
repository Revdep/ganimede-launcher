package org.ganimede.launcher;

import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.TouchDelegate;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Gives every row of a column a touch target of at least {@code targetPx} each way without making the row bigger: a touch
 * that lands on no row, near one, goes to the nearest row (by its centre), clamped inside it. Set on the column's parent.
 * A target never reaches outside its panel: the column's parent, or the one given with {@link #and}.
 */
final class RowTargets extends TouchDelegate {
    private final List<ViewGroup> columns = new ArrayList<>();
    private final List<View> panels = new ArrayList<>();
    private final int targetPx;
    private View grabbed;

    RowTargets(ViewGroup column, int targetPx) {
        super(new Rect(), column); // the bounds are unused: the rows' own, widened, are looked up on every touch
        this.targetPx = targetPx;
        and(column, null); // its parent, read on touch: the column may not be attached yet (crash of 8d654e0)
    }

    /** One more column (or row) of targets, each kept inside {@code panel} (null: the column's parent). */
    RowTargets and(ViewGroup column, View panel) {
        columns.add(column);
        panels.add(panel);
        return this;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) grabbed = nearest(e.getRawX(), e.getRawY());
        View row = grabbed;
        if (row == null) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) grabbed = null;
        int[] at = new int[2];
        row.getLocationOnScreen(at);
        MotionEvent local = MotionEvent.obtain(e);
        local.setLocation(Math.max(0, Math.min(row.getWidth() - 1, e.getRawX() - at[0])),
                Math.max(0, Math.min(row.getHeight() - 1, e.getRawY() - at[1])));
        boolean handled = row.dispatchTouchEvent(local);
        local.recycle();
        return handled;
    }

    /** The visible, clickable row whose target (its own rect, widened to targetPx if fully visible, within the panel) holds the point and whose centre is nearest. */
    private View nearest(float x, float y) {
        View best = null;
        float bestDistance = Float.MAX_VALUE;
        Rect r = new Rect(), panel = new Rect();
        for (int c = 0; c < columns.size(); c++) {
            ViewGroup column = columns.get(c);
            View within = panels.get(c) != null ? panels.get(c) : (View) column.getParent();
            if (within == null || !within.getGlobalVisibleRect(panel)) continue;
            for (int i = 0; i < column.getChildCount(); i++) {
                View row = column.getChildAt(i);
                if (!row.isClickable() || !row.getGlobalVisibleRect(r)) continue;
                if (r.width() == row.getWidth() && r.height() == row.getHeight()) // a row scrolled partly out keeps what shows of it
                    r.inset(-Math.max(0, (targetPx - r.width()) / 2), -Math.max(0, (targetPx - r.height()) / 2));
                if (!r.intersect(panel)) continue; // the target never reaches outside the panel
                float distance = Math.abs(y - r.centerY());
                if (r.contains((int) x, (int) y) && distance < bestDistance) { best = row; bestDistance = distance; }
            }
        }
        return best;
    }
}
