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

    /** A copy of a folder's widgets without the widget `id` (absent: unchanged, a pop-up out of date), the others in order. */
    public static List<String> withoutWidget(List<String> widgets, String id) {
        return stored(WidgetPages.remove(page(widgets), id));
    }

    /** A folder's widget entries, stored as the panel's ("id" or "id:height", dp), read as one page of WidgetPages. */
    public static List<WidgetPages.Widget> widgets(List<String> stored) {
        List<List<WidgetPages.Widget>> pages = page(stored);
        return pages.isEmpty() ? new ArrayList<>() : pages.get(0);
    }

    private static List<List<WidgetPages.Widget>> page(List<String> stored) {
        return WidgetPages.parse(String.join(",", stored));
    }

    /** The folder's widget entries of that page. */
    private static List<String> stored(List<List<WidgetPages.Widget>> page) {
        String s = WidgetPages.serialize(page);
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(s.split(",")));
    }

    /**
     * What an open pop-up draws, order and widget heights aside (it draws them already): each widget id, and each stored
     * entry with its name and icon (icon: a stable key of the icon drawn, null for an entry not drawn). Equal looks: nothing
     * to rebuild; a reorder or a resize alone keeps the look.
     */
    public static Set<String> looks(List<String> stored, List<String> widgets, Function<String, String> name,
                                    Function<String, String> icon) {
        Set<String> out = new HashSet<>();
        for (String w : WidgetPages.ids(page(widgets))) out.add("widget " + w);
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

    /** The folder's widgets with {@code id} at {@code height} dp, 0 the natural one (WidgetPages.resize). */
    public static List<String> resizedWidget(List<String> widgets, String id, int height) {
        return stored(WidgetPages.resize(page(widgets), id, height));
    }

    /** The folder's widgets with {@code id} dropped at {@code dropY} dp (WidgetPages.reorderAt, the folder being one page). */
    public static List<String> droppedWidget(List<String> widgets, String id, int dropY, java.util.Map<String, Integer> naturalHeights) {
        return stored(WidgetPages.reorderAt(page(widgets), id, dropY, naturalHeights));
    }

    /**
     * Where "Move to..." sends a widget of folder {@code from} (null: of the widget panel), and where "Add to pop-up folder..."
     * puts an app: every folder but {@code from} and the Ganimede button (no folder for the user), by name as one reads them.
     */
    public static List<String> destinations(List<String> folderIds, String from, Function<String, String> name) {
        List<String> out = new ArrayList<>(folderIds);
        out.removeIf(id -> id.equals("button") || id.equals(from));
        out.sort(java.util.Comparator.comparing(name, java.text.Collator.getInstance()));
        return out;
    }

    /** How many of a folder's entries its pop-up draws, which take its rows: shortcuts, and apps still {@code installed}. */
    public static int drawn(List<String> entries, java.util.function.Predicate<String> installed) {
        return (int) entries.stream().filter(k -> k.startsWith("s:") || installed.test(k)).count();
    }

    private FolderOrder() { }

    /** The name saved for a folder; "" when the caller shows its default: none saved, or the button's old default name. */
    public static String title(String id, String stored) {
        boolean legacy = id.equals("button") && (stored.equals("Quick button") || stored.equals("Pulsante rapido"));
        return legacy ? "" : stored;
    }
}
