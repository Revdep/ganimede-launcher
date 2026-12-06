package org.ganimede.launcher.core;

import java.util.HashSet;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The unread counter on an entry's icon (what counts is what the pop-up lists, Inbox.shown): a folder's sum, the text
 * the badge shows, and its size, proportional to the icon. Counts are per
 * notification group (an app in one profile, NotifService.group): the same app in the work profile is another app.
 */
public final class Badge {
    /** The highest count shown as it is; above it the badge says "99+". */
    public static final int CAP = 99;
    /** How far, in dp, the badge extends above the icon and past its end edge, at every size. */
    public static final int OVERHANG_DP = 4;

    /** Half the icon, rounded to the nearest 4 dp (ties down), within 12..24 dp. */
    public static int heightDp(int iconDp) {
        return Math.max(12, Math.min(24, ((iconDp + 3) / 8) * 4));
    }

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

    private Badge() {}
}
