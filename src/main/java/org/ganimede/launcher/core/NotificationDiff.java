package org.ganimede.launcher.core;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Which rows' badges and bubbles a notification change redraws (issue 220): only those whose count or newest message moved. */
public final class NotificationDiff {
    /** What a row's badge and bubble show: the unread count and the newest message (null: none). */
    public record Row(int count, String latest) {}

    /** The entries of {@code now} whose row differs from {@code prev}, entries not seen before included. */
    public static Set<String> changed(Map<String, Row> prev, Map<String, Row> now) {
        Set<String> out = new HashSet<>();
        for (Map.Entry<String, Row> e : now.entrySet()) if (!Objects.equals(prev.get(e.getKey()), e.getValue())) out.add(e.getKey());
        return out;
    }

    private NotificationDiff() {}
}
