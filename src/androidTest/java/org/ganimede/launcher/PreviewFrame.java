package org.ganimede.launcher;

import android.view.View;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * Where the Settings preview's favourites sit, as thousandths of their own frame, so the home and the miniature compare
 * (what e2e/sections/22-preview-parity.sh did): the home's frame is the whole screen, the miniature's is its phone, inside the
 * box named by its description (4 dp above, 8 dp under, centred). All on the main thread.
 */
final class PreviewFrame {
    private PreviewFrame() {}

    /** {left, top, right, bottom} in thousandths of the home screen, for the rows described so (top of the first, bottom of the last). */
    static int[] home(String first, String last) {
        View w = Windows.activityWindow();
        int[] a = bounds(describedOne(w, first)), z = bounds(describedOne(w, last));
        int[] at = new int[2];
        w.getLocationOnScreen(at);
        return thousandths(new float[]{at[0], at[1], w.getWidth(), w.getHeight()}, a[0], a[1], z[2], z[3]);
    }

    /** The same for the miniature's favourites (the mark named “Anteprima: preferiti”), in Settings, the resumed activity. */
    static int[] preview() {
        View w = Windows.activityWindow();
        // While the apps load, the miniature shows the no-favourites hint instead of the rows: not a reading yet.
        if (!Windows.all(w, v -> v instanceof android.widget.TextView && v.isShown()
                && String.valueOf(((android.widget.TextView) v).getText()).startsWith("Tieni premuta un'app nell'elenco")).isEmpty()) return null;
        int[] box = bounds(describedOne(w, "Anteprima della tua schermata Home")), m = bounds(describedOne(w, "Anteprima: preferiti"));
        float dp = w.getResources().getDisplayMetrics().density, top = box[1] + 4 * dp, h = box[3] - 8 * dp - top;
        float width = h * w.getWidth() / w.getHeight();
        return thousandths(new float[]{(box[0] + box[2] - width) / 2, top, width, h}, m[0], m[1], m[2], m[3]);
    }

    /** Main thread: the one shown view with this description, or null while it is not there. */
    static View describedOne(View root, String description) {
        List<View> hits = Windows.all(root, v -> description.contentEquals(String.valueOf(v.getContentDescription())));
        return hits.isEmpty() ? null : hits.get(0);
    }

    static int[] bounds(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new int[]{at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight()};
    }

    private static int[] thousandths(float[] frame, float l, float t, float r, float b) {
        return new int[]{Math.round((l - frame[0]) * 1000 / frame[2]), Math.round((t - frame[1]) * 1000 / frame[3]),
                Math.round((r - frame[0]) * 1000 / frame[2]), Math.round((b - frame[1]) * 1000 / frame[3])};
    }

    /** The reading once it is the same two frames in a row (a home or a preview still laying itself out moves its rows); main thread reads. */
    static int[] settled(Supplier<int[]> read) throws InterruptedException {
        int[][] last = {null}, now = {null};
        Windows.until(() -> "the favourites never came to rest (last reading " + Arrays.toString(now[0]) + ")", () -> {
            try { now[0] = read.get(); } catch (NullPointerException notThereYet) { now[0] = null; }
            if (now[0] == null) { last[0] = null; return false; } // not there yet
            boolean rest = Arrays.equals(last[0], now[0]);
            last[0] = now[0];
            return rest;
        });
        return now[0];
    }
}
