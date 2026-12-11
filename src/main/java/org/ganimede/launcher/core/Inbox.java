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

    /** The notification panel's look, in Settings › Notifiche: background colour and opacity as the widget panel's, text size in %. */
    public static final String BACKGROUND_KEY = "notif_bg", ALPHA_KEY = "notif_alpha", TEXT_KEY = "notif_text";

    /** The user in a chat (android.messagingUser): the name, and the Person key when the app gives one. */
    public record User(CharSequence name, String key) {}

    /** A chat shows at most its newest this many of android.messages. */
    private static final int MAX_MESSAGES = 50;

    /**
     * The pieces, in order, that make up all of a notification's words: a chat's messages one per line, else an inbox's lines,
     * else the expanded text. A message is {sender, text} or {sender, text, sender's Person key}. In a chat of two the card's
     * title already names the other person, so only a group's lines and the user's own (see {@link #own}) start with who wrote
     * them, {@code you} for the user, as a piece of its own and a space. The caller joins the pieces, so each keeps its own
     * formatting. Empty: no words.
     */
    public static List<CharSequence> fullText(List<CharSequence[]> messages, User me, boolean group, CharSequence you,
            CharSequence[] lines, CharSequence bigText, CharSequence text, CharSequence subText) {
        List<CharSequence> out = new ArrayList<>();
        if (messages != null) {
            messages = newest(messages);
            group = group(messages, me, group);
            for (CharSequence[] m : messages) {
                if (m[1] == null) continue;
                if (!out.isEmpty()) out.add("\n");
                CharSequence who = own(m, me) ? you : group ? m[0] : null;
                if (who != null) { out.add(who); out.add(" "); }
                out.add(m[1]);
            }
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

    /**
     * One bubble of the opened message: its text, the name over it (only a group's, over the first of each sender's run, never
     * the user's), whether the user wrote it (drawn on the right) and whether it starts a run of one sender's messages.
     */
    public record Line(CharSequence label, CharSequence text, boolean own, boolean first) {}

    /** A chat's messages as bubbles, those with no text left out; the newest, own and group as in {@link #fullText}. */
    public static List<Line> chat(List<CharSequence[]> messages, User me, boolean group, CharSequence you) {
        messages = newest(messages);
        group = group(messages, me, group);
        List<Line> out = new ArrayList<>();
        String last = null;
        for (CharSequence[] m : messages) {
            if (m[1] == null) continue;
            boolean own = own(m, me);
            String who = own ? "" : String.valueOf(m[0]); // the user's lines are one sender, whatever name they carry
            boolean first = !who.equals(last);
            out.add(new Line(group && first && !own ? m[0] : null, m[1], own, first));
            last = who;
        }
        return out;
    }

    /** The opened message draws bubbles only when a message has words; else its plain text, as the panel. */
    public static boolean bubbles(List<CharSequence[]> messages) {
        for (CharSequence[] m : newest(messages)) if (m[1] != null) return true;
        return false;
    }

    private static List<CharSequence[]> newest(List<CharSequence[]> messages) {
        return messages.subList(Math.max(0, messages.size() - MAX_MESSAGES), messages.size());
    }

    /** A group: the app says so (android.isGroupConversation), or two other people write in it. */
    private static boolean group(List<CharSequence[]> messages, User me, boolean flag) {
        Set<String> others = new HashSet<>();
        for (CharSequence[] m : messages) if (!own(m, me)) others.add(m[0].toString());
        return flag || others.size() > 1;
    }

    /**
     * The user wrote it: no sender; else by the user's Person key when the message and the user both carry one (a contact
     * with the user's name is not the user); else by the user's name.
     */
    private static boolean own(CharSequence[] m, User me) {
        if (m[0] == null) return true;
        if (me == null) return false;
        CharSequence id = m.length > 2 ? m[2] : null;
        if (id != null && me.key() != null) return me.key().contentEquals(id);
        return me.name() != null && me.name().toString().contentEquals(m[0]);
    }

    /** A label's size in sp: {@code sp} at Settings › Notifiche's text size in %, never under 10 sp. */
    public static float textSp(float sp, int percent) {
        return Math.max(10f, sp * percent / 100f);
    }

    /**
     * The panel's ground: Settings › Notifiche's colour (Automatic: black on a dark system, white on a light one) at its
     * opacity; the opened message ({@code popup}) takes that colour always opaque (the user, 11/12).
     */
    public static int ground(int background, int alpha, boolean popup, boolean systemDark) {
        return FolderLook.resolve(background, popup ? 100 : alpha, null, FolderLook.DEFAULT_BACKGROUND, alpha,
                FolderLook.DEFAULT_COLUMNS, systemDark).color();
    }

    /** The interface colours on {@code ground} as it is seen, drawn over the black dim behind it. */
    public static UiPalette palette(int ground) {
        return UiPalette.of(Colors.on(Colors.over(ground, 0xFF000000)) == Colors.WHITE);
    }

    /**
     * The height the opened message's list keeps: the whole pop-up ({@code total}, the list at its {@code list} height
     * included) stays within 70 % of the screen, only the list giving way (it scrolls). Screen 0, not measured yet: as is.
     */
    public static int popupList(int total, int list, int screen) {
        if (screen <= 0) return list;
        return Math.max(0, list - Math.max(0, total - screen * 70 / 100));
    }

    public enum Unit { NOW, MIN, HOUR, DATE }

    public record Ago(Unit unit, long n) {
        /** The English text for minutes and hours, the bare amount as «12 min» (issue 268); now and a date have none. */
        public String format() {
            if (unit == Unit.MIN) return "%d min";
            if (unit == Unit.HOUR) return "%d h";
            throw new IllegalStateException("no amount to format for " + unit);
        }
    }

    /** How long ago, from whole minutes: now, minutes, hours, then a date. */
    public static Ago ago(long minutes) {
        if (minutes < 1) return new Ago(Unit.NOW, 0);
        if (minutes < 60) return new Ago(Unit.MIN, minutes);
        if (minutes < 24 * 60) return new Ago(Unit.HOUR, minutes / 60);
        return new Ago(Unit.DATE, 0);
    }
}
