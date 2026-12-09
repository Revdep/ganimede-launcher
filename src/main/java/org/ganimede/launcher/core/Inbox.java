package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/** Which notifications the pop-up lists, and in what order. */
public final class Inbox {
    /** Only what the user can clear: not ongoing, not a group's summary. */
    public static boolean shown(boolean clearable, boolean ongoing, boolean groupSummary) {
        return clearable && !ongoing && !groupSummary;
    }

    /**
     * What the home is told about one shown notification: a download's progress re-posts it with the same texts and is
     * not worth telling, but a voice note whose file arrived re-posts the same texts with the note's address (issue 083).
     */
    public static String seen(String key, CharSequence title, CharSequence text, String[] notes) {
        return Voice.line(key + '|' + title + '|' + text, notes);
    }

    /** One run per group (app, or app + work profile): newest first inside it, groups by their newest. */
    public static <T> List<T> order(List<T> items, Function<T, String> group, ToLongFunction<T> time) {
        Comparator<T> newest = Comparator.comparingLong(time).reversed();
        Map<String, List<T>> runs = new LinkedHashMap<>();
        for (T t : items) runs.computeIfAbsent(group.apply(t), k -> new ArrayList<>()).add(t);
        List<List<T>> apps = new ArrayList<>(runs.values());
        apps.forEach(a -> a.sort(newest));
        apps.sort((a, b) -> newest.compare(a.get(0), b.get(0)));
        List<T> out = new ArrayList<>();
        apps.forEach(out::addAll);
        return out;
    }

    /** Only the items of the given groups (an app's, a folder's apps'); null groups = every item (the panel of all). */
    public static <T> List<T> within(List<T> items, Function<T, String> group, Collection<String> groups) {
        if (groups == null) return items;
        List<T> out = new ArrayList<>();
        for (T t : items) if (groups.contains(group.apply(t))) out.add(t);
        return out;
    }

    /** An active notification as the listener sees it; app = app, or app + work profile. */
    public record Active(String key, String app, String groupKey, boolean summary, boolean clearable) {}

    /**
     * What a panel's Clear all cancels: the shown keys, plus the clearable summary of each group they touched when none of
     * its messages is left (alone it stays in the shade as an empty notification). The system cancels a summary's children
     * with it, so a group with a message not shown keeps its summary.
     */
    public static List<String> toClear(List<Active> active, Collection<String> shown) {
        Set<List<String>> touched = new HashSet<>(), kept = new HashSet<>();
        for (Active a : active)
            if (!a.summary()) (shown.contains(a.key()) ? touched : kept).add(List.of(a.app(), a.groupKey()));
        List<String> out = new ArrayList<>(shown);
        for (Active a : active) {
            List<String> g = List.of(a.app(), a.groupKey());
            if (a.summary() && a.clearable() && touched.contains(g) && !kept.contains(g)) out.add(a.key());
        }
        return out;
    }

    /**
     * The pieces, in order, that make up all of a notification's words: a chat's messages (sender, ": ", text, one per line),
     * else an inbox's lines, else the expanded text. The caller joins them, so each piece keeps its own formatting. Empty: no words.
     */
    public static List<CharSequence> fullText(List<CharSequence[]> messages, CharSequence[] lines, CharSequence bigText, CharSequence text, CharSequence subText) {
        List<CharSequence> out = new ArrayList<>();
        if (messages != null) for (CharSequence[] m : messages) {
            if (m[1] == null) continue;
            if (!out.isEmpty()) out.add("\n");
            if (m[0] != null) { out.add(m[0]); out.add(": "); }
            out.add(m[1]);
        }
        if (!out.isEmpty()) return out;
        if (lines != null) for (CharSequence l : lines) {
            if (!out.isEmpty()) out.add("\n");
            out.add(l);
        }
        if (!out.isEmpty()) return out;
        CharSequence one = bigText != null ? bigText : text != null ? text : subText;
        return one == null ? out : List.of(one);
    }

    public enum Unit { NOW, MIN, HOUR, DATE }

    public record Ago(Unit unit, long n) {}

    /** How long ago, from whole minutes: now, minutes, hours, then a date. */
    public static Ago ago(long minutes) {
        if (minutes < 1) return new Ago(Unit.NOW, 0);
        if (minutes < 60) return new Ago(Unit.MIN, minutes);
        if (minutes < 24 * 60) return new Ago(Unit.HOUR, minutes / 60);
        return new Ago(Unit.DATE, 0);
    }
}
