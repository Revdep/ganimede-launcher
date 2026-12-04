package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.Map;

/** One placement rule for the Home and its preview, in dp; saved y is a fraction of the free height. */
public final class ButtonPlace {
    private ButtonPlace() {}

    public static float[] anchor(Map<String, ?> prefs, float widthDp, float heightDp, int sizeDp) {
        float free = Math.max(0, heightDp - sizeDp);
        boolean placed = prefs.containsKey("fab_y");
        float x = placed && Boolean.TRUE.equals(prefs.get("fab_left")) ? 16 : widthDp - sizeDp - (placed ? 16 : 28);
        return new float[]{Math.max(0, Math.min(Math.max(0, widthDp - sizeDp), x)), top(prefs, free)};
    }

    private static float top(Map<String, ?> prefs, float free) {
        Object y = prefs.get("fab_y");
        return Math.max(0, Math.min(free, y instanceof Float ? (Float) y * free : free - 36));
    }

    public static Map<String, Object> nudge(Map<String, ?> prefs, int dx, int dy, float heightDp, int sizeDp) {
        float free = Math.max(0, heightDp - sizeDp);
        float y = Math.max(0, Math.min(free, top(prefs, free) + Integer.signum(dy) * 4));
        return Map.of("fab_left", dx == 0 ? Boolean.TRUE.equals(prefs.get("fab_left")) : dx < 0,
                "fab_y", free == 0 ? 0f : y / free);
    }

    public static Map<String, Object> drop(float x, float y, float widthDp, float heightDp, int sizeDp) {
        float free = Math.max(0, heightDp - sizeDp);
        return Map.of("fab_left", Gestures.leftEdge(x, sizeDp, widthDp),
                "fab_y", free == 0 ? 0f : Math.max(0, Math.min(1, y / free)));
    }

    public static Map<String, Object> reset() {
        Map<String, Object> patch = new HashMap<>();
        patch.put("fab_left", null);
        patch.put("fab_y", null);
        return patch;
    }
}
