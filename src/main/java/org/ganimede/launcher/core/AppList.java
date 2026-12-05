package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Whether a fresh read of the apps changes what the home draws. Android reports package events that change nothing
 * the home shows (run of 28 Nov: onPackageChanged for Docs 1 s after a cold start); rebuilding the home then would
 * drop the views under a finger, and the press with them.
 */
public final class AppList {
    private AppList() {}

    /** One app as the home draws it: its key, its name, its install (an update may bring a new icon) and what its icon was resolved for. */
    public static String row(String key, String label, String installed, String icon) {
        return key + '\0' + label + '\0' + installed + '\0' + icon;
    }

    /** What an icon was resolved for: the settings, which pack was read (a new read of the same pack is a new revision), the built-in set. */
    public static String stamp(String loadKey, String pack, boolean builtinRead, int packRevision) {
        return loadKey + "|" + pack + "|" + builtinRead + "|" + packRevision;
    }

    /**
     * What the list kept for the process was read for: the icon settings ({@code IconPacks.loadKey}), the languages (labels)
     * and the density (icons). A Home recreated after any of them changed reads the apps again.
     */
    public static String listFor(String loadKey, String locales, int densityDpi) {
        return loadKey + "|" + locales + "|" + densityDpi;
    }

    /** Whether an app's key ("…#serial" for another profile) belongs to the owner or to a profile open now. */
    public static boolean inOpenProfile(String key, Set<Long> openSerials) {
        long serial = Target.serial(key);
        return serial < 0 || openSerials.contains(serial);
    }

    /** The same rows in the same order: nothing on the home would change. */
    public static boolean same(List<String> before, List<String> after) {
        return before != null && before.equals(after); // null: nothing read yet, never the same
    }

    /** The same rows for these keys in both reads: the column drawn from the first read (the favourites' apps) stays as it is. */
    public static boolean sameFor(List<String> before, List<String> after, Collection<String> keys) {
        return before != null && only(before, keys).equals(only(after, keys));
    }

    private static List<String> only(List<String> rows, Collection<String> keys) {
        List<String> out = new ArrayList<>();
        for (String r : rows) if (keys.contains(r.substring(0, r.indexOf('\0')))) out.add(r);
        return out;
    }
}
