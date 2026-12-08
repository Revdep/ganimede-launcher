package org.ganimede.launcher.core;

import java.util.List;

/** The Privacy line on the settings home: the English phrase to translate (its %s is filled with the names, joined by commas). */
public final class PermissionSummary {
    private PermissionSummary() {}

    public static String text(List<String> missing) {
        return missing.isEmpty() ? "All allowed"
                : missing.size() == 1 ? "Missing permission: %s" : "Missing permissions: %s";
    }
}
