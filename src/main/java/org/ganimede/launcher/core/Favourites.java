package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** What the List home column lists: the chosen entries still there, then the often-used suggestions. */
public final class Favourites {
    /** Where, in the saved list, the favourites to draw sit: hidden entries and entries that no longer exist drop out. */
    public static List<Integer> positions(List<String> favs, Set<String> hidden, Predicate<String> exists) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < favs.size(); i++) if (exists.test(favs.get(i)) && !hidden.contains(favs.get(i))) out.add(i);
        return out;
    }

    /** The favourites to draw, in order. */
    public static List<String> shown(List<String> favs, Set<String> hidden, Predicate<String> exists) {
        List<String> out = new ArrayList<>();
        for (int i : positions(favs, hidden, exists)) out.add(favs.get(i));
        return out;
    }

    /** Up to two visible apps used at least 3 times, most used first, not favourites and not refused. */
    public static List<String> suggested(List<String> visible, List<String> favs, Set<String> unsuggested, ToIntFunction<String> uses) {
        List<String> often = new ArrayList<>(visible);
        often.removeIf(k -> favs.contains(k) || unsuggested.contains(k) || uses.applyAsInt(k) < 3);
        often.sort((a, b) -> Integer.compare(uses.applyAsInt(b), uses.applyAsInt(a)));
        return often.subList(0, Math.min(2, often.size()));
    }

    /** Whether to say how to fill the column: nothing drawn, and the app list loaded (before that every favourite is dropped). */
    public static boolean showHint(int drawn, boolean appsLoaded) { return drawn == 0 && appsLoaded; }

    /** What the classic favourites migration reads; the same key means the same (already saved) result. */
    public static String migrationKey(Map<String, ?> prefs) {
        Map<String, Object> read = new java.util.TreeMap<>();
        for (Map.Entry<String, ?> e : prefs.entrySet()) {
            String k = e.getKey();
            if (k.startsWith("folder:") || k.startsWith("grid") || k.equals("fav") || k.equals("dock") || k.equals("blocks")) read.put(k, e.getValue());
        }
        return read.toString();
    }

    /** "Move up" in an app's long-press menu: only for a favourite (at: its place in the saved list, -1 if none) pressed on the favourites list, where the order is the user's. */
    public static boolean canMoveUp(boolean onFavourites, int at) {
        return onFavourites && at > 0;
    }

    /** "Move down", as {@link #canMoveUp}; size: how many favourites are saved. */
    public static boolean canMoveDown(boolean onFavourites, int at, int size) {
        return onFavourites && at >= 0 && at < size - 1;
    }

    private Favourites() {}
}
