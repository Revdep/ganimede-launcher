package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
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

    /**
     * The apps the first draw needs, read before all the others (issue 219): the favourite apps and the apps of the
     * favourite folders ({@code folderApps} by folder id), in the favourites' order, each once; no folder or shortcut key.
     */
    public static List<String> phaseOneKeys(List<String> favs, Map<String, List<String>> folderApps) {
        Set<String> out = new LinkedHashSet<>();
        for (String k : favs) {
            if (Entry.kind(k) == Entry.Kind.APP) out.add(k);
            else if (Entry.kind(k) == Entry.Kind.FOLDER) for (String in : folderApps.getOrDefault(Entry.folderId(k), List.of())) if (Entry.kind(in) == Entry.Kind.APP) out.add(in);
        }
        return new ArrayList<>(out);
    }

    /** Up to two visible apps used at least 3 times, most used first, not favourites and not refused. */
    /** At most this many suggestions show under the favourites. */
    public static final int MOST_SUGGESTED = 2;

    public static List<String> suggested(List<String> visible, List<String> favs, Set<String> unsuggested, ToIntFunction<String> uses) {
        List<String> often = new ArrayList<>(visible);
        often.removeIf(k -> favs.contains(k) || unsuggested.contains(k) || uses.applyAsInt(k) < 3);
        return mostUsed(often, uses, MOST_SUGGESTED);
    }

    /** The n most used of keys, most used first; equal ones keep their order in keys. */
    public static List<String> mostUsed(List<String> keys, ToIntFunction<String> uses, int n) {
        List<String> out = new ArrayList<>(keys);
        out.sort((a, b) -> Integer.compare(uses.applyAsInt(b), uses.applyAsInt(a)));
        return out.subList(0, Math.min(n, out.size()));
    }

    /** Whether to say how to fill the column: nothing drawn, and the whole app list loaded (the first read holds only the favourites' apps). */
    public static boolean showHint(int drawn, boolean appsLoaded) { return drawn == 0 && appsLoaded; }

    /** The Ganimede button's pop-up lives on the button only: no "Add to favourites" for it. */
    public static boolean canToggle(String entry) { return !entry.equals("f:button"); }

    /** A folder made from anything on the Home is a favourite; one made from the A-Z list never is. */
    public static boolean newFolderIsFavourite(boolean fromList) { return !fromList; }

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
