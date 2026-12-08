package org.ganimede.launcher.core;

import java.util.Map;

/**
 * What Settings opens on when asked from elsewhere (issue 237): the page an intent names, and the row that flashes there
 * (three beats of the accent, about 1.5 s; marked meanwhile).
 */
public final class SettingsOpen {
    /** How long a row flashes, and stays marked (ms). */
    public static final int FLASH_MS = 1500;

    /**
     * The page to open for the name {@code requested}: itself when it is a settings page of {@code steps} (page name → its
     * wizard step, below 0 for a settings page); a wizard step, an unknown name or none: {@code first}.
     */
    public static String page(String requested, Map<String, Integer> steps, String first) {
        Integer step = requested == null ? null : steps.get(requested);
        return step != null && step < 0 ? requested : first;
    }

    /** Whether the flashed row is still marked {@code elapsedMs} after its flash began. */
    public static boolean marked(long elapsedMs) {
        return elapsedMs >= 0 && elapsedMs < FLASH_MS;
    }

    /** How strong the flash is at {@code t} of its time (0 to 1, clamped): three beats from nothing to full and back. */
    public static float beat(float t) {
        return (float) Math.abs(Math.sin(3 * Math.PI * Math.max(0, Math.min(1, t))));
    }

    private SettingsOpen() { }
}
