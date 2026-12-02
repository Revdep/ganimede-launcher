package org.ganimede.launcher.core;

import java.util.HashSet;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The unread counter on an entry's icon (what counts is what the pop-up lists, Inbox.shown): a folder's sum, the text
 * the badge shows, and its size, always readable: it sticks out of a small icon instead of shrinking. Counts are per
 * notification group (an app in one profile, NotifService.group): the same app in the work profile is another app.
 */
public final class Badge {
    /** The highest count shown as it is; above it the badge says "99+". */
    public static final int CAP = 99;
    public static final int HEIGHT_DP = 20, TEXT_SP = 11;
    /** The badge is centred on the icon's top-end corner: this far, in dp, above the icon and past its end edge. */
    public static final int OVERHANG_DP = HEIGHT_DP / 2;

    /** A folder's count: its apps' groups summed, each once (two icons of one app share its notifications); null = no app. */
    public static int sum(Iterable<String> groups, ToIntFunction<String> count) {
        Set<String> seen = new HashSet<>();
        int total = 0;
        for (String g : groups) if (g != null && seen.add(g)) total += count.applyAsInt(g);
        return total;
    }

    /** What the badge shows, or null when there is no badge (nothing unread). */
    public static String text(int count) {
        return count <= 0 ? null : count > CAP ? CAP + "+" : String.valueOf(count);
    }

    /** How far, in dp, the counter moves out past the icon's top-right corner: it covers at most 5/8 of the icon. */
    public static int overhangDp(int iconDp) {
        return Math.max(0, HEIGHT_DP - iconDp * 5 / 8);
    }

    private Badge() {}
}
