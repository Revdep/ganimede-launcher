package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** What a return to Home redoes (issue 220): only what changed since the screen was built or last shown. */
public final class HomeRefresh {
    /**
     * Whether the Home's look is applied again: a drawn setting was written since the last build, the system's dark/light
     * mode or its 12/24-hour format changed. Never built yet ({@code builtAtChanges} -1): always.
     */
    public static boolean needsLook(int builtAtChanges, int prefChanges, int builtAtUiMode, int uiMode, boolean built24, boolean now24) {
        return builtAtChanges != prefChanges || builtAtUiMode != uiMode || built24 != now24;
    }

    /** Whether a value differs from the one applied ({@code was} null: not applied yet), so the call that applies it is needed. */
    public static boolean changed(Object was, Object now) {
        return !Objects.equals(was, now);
    }

    /** The charge in percent from BATTERY_CHANGED's EXTRA_LEVEL and EXTRA_SCALE, rounded down as the status bar shows it; 0 when not reported. */
    public static int batteryPercent(int level, int scale) {
        return level < 0 || scale <= 0 ? 0 : level * 100 / scale;
    }

    /** The broadcasts the Home's clock listens to; BATTERY_CHANGED (sticky: it fires at once) only while the battery is shown. */
    public static List<String> tickActions(boolean showBattery) {
        List<String> out = new ArrayList<>(List.of("android.intent.action.TIME_TICK", "android.intent.action.TIME_SET",
                "android.intent.action.TIMEZONE_CHANGED"));
        if (showBattery) out.add("android.intent.action.BATTERY_CHANGED");
        return out;
    }

    private HomeRefresh() {}
}
