package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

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

    /** Whether showHome hides the keyboard: the insets show it, or the search has the focus or is on (insets not updated yet). */
    public static boolean hidesKeyboard(boolean imeShown, boolean searchFocused, boolean searching) {
        return imeShown || searchFocused || searching;
    }

    /** What a return to Home redraws: the whole Home (refreshAll), the list part of the column (refreshList) or only what lives (refreshLive). */
    public enum Resume { REBUILD, LIST, LIVE }

    /**
     * {@link Resume} for a return: a drawn setting or the look changed ({@code needsLook}) rebuilds; else, with an app opened
     * since ({@code usesMoved}) and suggestions on, new suggestions redraw the list. {@code suggestionsMoved} is asked only then.
     */
    public static Resume resume(boolean needsLook, boolean usesMoved, boolean suggest, BooleanSupplier suggestionsMoved) {
        if (needsLook) return Resume.REBUILD;
        return usesMoved && suggest && suggestionsMoved.getAsBoolean() ? Resume.LIST : Resume.LIVE;
    }

    private HomeRefresh() {}
}
