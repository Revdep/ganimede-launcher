package org.ganimede.launcher;

import java.util.function.Predicate;

/** Only the active section of an unfiltered dumpsys notification, never archived or snoozed records. */
final class NotificationDump {
    private NotificationDump() {}

    static boolean active(String dump, Predicate<String> matches) {
        if (!dump.startsWith("Current Notification Manager state:"))
            throw new AssertionError("invalid notification dump: " + dump);
        boolean in = false;
        for (String line : dump.split("\n")) {
            if (line.startsWith("  Notification List:")) { in = true; continue; }
            if (in && line.matches("  \\S.*")) break; // the next section
            if (in && matches.test(line)) return true;
        }
        // Android omits this section altogether when no notification is active.
        return false;
    }
}
