package org.ganimede.launcher.core;

import java.util.Objects;

/** Which rows' badges and bubbles a notification change redraws (issue 220): only those whose count or newest message moved. */
public final class NotificationDiff {
    /** What a row's badge and bubble show: the unread count and the newest message (null: none). */
    public record Row(int count, String latest) {}

    /** Whether a row that drew {@code drawn} (null: nothing yet) is drawn again to show {@code now}. */
    public static boolean redraws(Row drawn, Row now) {
        return !Objects.equals(drawn, now);
    }

    private NotificationDiff() {}
}
