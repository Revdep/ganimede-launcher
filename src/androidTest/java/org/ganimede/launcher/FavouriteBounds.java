package org.ganimede.launcher;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

/** Where the favourites sit, in thousandths of their frame: on the Home, and in the Settings preview that must match it. */
final class FavouriteBounds {
    private FavouriteBounds() {}

    /** The rows (this many) drawn at rest in the Home's favourites column, laid out and with no layout pass pending: left, top, right, bottom of the column. */
    static int[] home(View favourites, int rows) {
        ViewConditionIdlingResource.await("the favourites laid out and at rest", favourites, view -> rowsAtRest(view, rows)
                && !view.getRootView().isLayoutRequested());
        Rect first = WidgetPanelKit.bounds(((ViewGroup) favourites).getChildAt(0));
        Rect last = WidgetPanelKit.bounds(((ViewGroup) favourites).getChildAt(rows - 1));
        Rect frame = WidgetPanelKit.bounds(favourites.getRootView());
        return thousandths(frame.left, frame.top, frame.width(), frame.height(), first.left, first.top, last.right, last.bottom);
    }

    /** The same in the Settings preview: its phone frame is as tall as the box minus 4 dp above and below, as wide as the screen's ratio makes it. */
    static int[] preview(View preview, View mark, View rows, int count) {
        ViewConditionIdlingResource.await("the preview's favourites laid out", preview, view -> mark.isShown()
                && mark.getWidth() > 0 && mark.getHeight() > 0 && ((ViewGroup) rows).getChildCount() == count
                && !view.getRootView().isLayoutRequested());
        Rect box = WidgetPanelKit.bounds(preview), favs = WidgetPanelKit.bounds(mark);
        float dp = density(preview), top = box.top + 4 * dp, height = box.bottom - 8 * dp - top;
        float width = height * preview.getResources().getDisplayMetrics().widthPixels
                / preview.getResources().getDisplayMetrics().heightPixels;
        return thousandths((box.left + box.right - width) / 2, top, width, height,
                favs.left, favs.top, favs.right, favs.bottom);
    }

    static boolean rowsAtRest(View favourites, int count) {
        if (!(favourites instanceof ViewGroup group) || group.getChildCount() != count) return false;
        for (int i = 0; i < count; i++) {
            View row = group.getChildAt(i);
            if (!row.isLaidOut() || row.getAlpha() != 1 || row.getTranslationX() != 0 || row.getTranslationY() != 0) return false;
        }
        return true;
    }

    static float density(View view) {
        return view.getResources().getDisplayMetrics().density;
    }

    private static int[] thousandths(float frameLeft, float frameTop, float frameWidth, float frameHeight,
            float left, float top, float right, float bottom) {
        return new int[]{Math.round((left - frameLeft) * 1000 / frameWidth),
                Math.round((top - frameTop) * 1000 / frameHeight),
                Math.round((right - frameLeft) * 1000 / frameWidth),
                Math.round((bottom - frameTop) * 1000 / frameHeight)};
    }
}
