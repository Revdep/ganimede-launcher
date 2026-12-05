package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * What the app itself writes often (launch counts, the weather, the summary's timing and held notifications) lives in a
 * small file of its own (issue 222): a launch or a weather update no longer rewrites the settings file. None of it ever
 * travels in a backup ({@link Backup#travels}), and a restore leaves the small file alone.
 */
public final class LivePrefs {
    private static final Set<String> KEYS = Set.of(Backup.WEATHER, "summary_last", "summary_count", "summary_held");

    private LivePrefs() {}

    public static boolean isLive(String key) {
        return key != null && (key.startsWith("use:") || KEYS.contains(key));
    }

    /** The entries of the settings file that belong in the small file, with their types: what a one-time move takes. */
    public static Map<String, Object> split(Map<String, ?> all) {
        Map<String, Object> live = new HashMap<>();
        for (Map.Entry<String, ?> e : all.entrySet()) if (isLive(e.getKey())) live.put(e.getKey(), e.getValue());
        return live;
    }

    /** What the move writes into the small file: the live entries of {@code all} but those it already holds, which are newer. */
    public static Map<String, Object> split(Map<String, ?> all, Set<String> alreadyLive) {
        Map<String, Object> write = split(all);
        write.keySet().removeAll(alreadyLive);
        return write;
    }
}
