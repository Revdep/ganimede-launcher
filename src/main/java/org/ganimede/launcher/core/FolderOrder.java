package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** The order of a folder's entries: which slot a finger is over, moving one icon, and the list after choosing apps. */
public final class FolderOrder {
    /**
     * The slot whose top-left corner (xs[i], ys[i]) is nearest (x, y), the dragged icon's own top-left corner; an icon
     * dragged outside the folder lands on an edge slot.
     */
    public static int nearest(float x, float y, float[] xs, float[] ys) {
        int best = 0;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < xs.length; i++) {
            double d = Math.hypot(xs[i] - x, ys[i] - y);
            if (d < bestDistance) { best = i; bestDistance = d; }
        }
        return best;
    }

    /**
     * How far (px, negative: up) the folder scrolls for a finger at `y` while an icon is carried: nothing in the middle
     * of the view [top, bottom], faster the deeper into the `zone` at either edge, at most `max` (also beyond the edge).
     */
    public static int autoscroll(float y, float top, float bottom, float zone, int max) {
        float into = y < top + zone ? y - (top + zone) : y > bottom - zone ? y - (bottom - zone) : 0;
        return Math.round(Math.max(-1f, Math.min(1f, into / zone)) * max);
    }

    /** A copy of the list with the entry at `from` moved to place `to` (clamped into the list), the others shifting over. */
    public static <T> List<T> move(List<T> list, int from, int to) {
        List<T> out = new ArrayList<>(list);
        out.add(Math.max(0, Math.min(out.size() - 1, to)), out.remove(from));
        return out;
    }

    /**
     * The stored entries with the shown ones rearranged as `reordered`; entries that are not shown keep their place.
     * If `reordered` names an entry that is no longer stored (the folder changed meanwhile) nothing changes.
     */
    public static List<String> reorderShown(List<String> stored, List<String> reordered) {
        List<String> out = new ArrayList<>(stored);
        if (stored.stream().filter(reordered::contains).count() != reordered.size()) return out;
        int next = 0;
        for (int i = 0; i < out.size(); i++) if (reordered.contains(out.get(i))) out.set(i, reordered.get(next++));
        return out;
    }

    /**
     * The entries after "Choose apps": the stored ones the dialog listed and the user unchecked leave; the others (also
     * those it did not list, such as hidden apps) keep their order; newly checked ones go last.
     */
    public static List<String> chosen(List<String> stored, List<String> listed, List<String> checked) {
        List<String> out = new ArrayList<>(stored);
        out.removeIf(k -> listed.contains(k) && !checked.contains(k));
        for (String k : checked) if (!out.contains(k)) out.add(k);
        return out;
    }

    /** A copy of a folder's widget ids without `id` (absent: unchanged, a pop-up out of date), the others in order. */
    public static List<String> withoutWidget(List<String> widgets, String id) {
        List<String> out = new ArrayList<>(widgets);
        out.remove(id);
        return out;
    }

    /** The look of a pop-up without widgets. */
    public static Set<String> looks(List<String> stored, Function<String, String> name, Function<String, String> icon) {
        return looks(stored, List.of(), name, icon);
    }

    /**
     * What an open pop-up draws, order aside: each widget id, and each stored entry with its name and icon (icon: a
     * stable key of the icon drawn, null for an entry not drawn). Equal looks: nothing to rebuild; a reorder alone keeps
     * the look.
     */
    public static Set<String> looks(List<String> stored, List<String> widgets, Function<String, String> name,
                                    Function<String, String> icon) {
        Set<String> out = new HashSet<>();
        for (String w : widgets) out.add("widget " + w);
        for (String k : stored) {
            String drawn = icon.apply(k);
            if (drawn != null) out.add(k + "\n" + name.apply(k) + "\n" + drawn);
        }
        return out;
    }

    /**
     * The stable key of the icon an app entry draws: the icon picked for it, and which install of the app it comes from
     * (updated: a key that changes with every update, whose own icon may have changed), both as they were when the
     * drawn Item was made.
     */
    public static String drawnIcon(String picked, String updated) {
        return picked + "@" + updated;
    }

    private FolderOrder() { }

    /** The name saved for a folder; "" when the caller shows its default: none saved, or the button's old default name. */
    public static String title(String id, String stored) {
        boolean legacy = id.equals("button") && (stored.equals("Quick button") || stored.equals("Pulsante rapido"));
        return legacy ? "" : stored;
    }
}
