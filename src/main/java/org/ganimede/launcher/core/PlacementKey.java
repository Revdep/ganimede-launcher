package org.ganimede.launcher.core;

/**
 * What MagnetFrame's placing depends on beyond the saved settings (issue 220): the area, and how many times the Home was
 * built (refreshAll runs for every drawn setting, the dark mode, the 12/24-hour format and a new app list).
 */
public record PlacementKey(Magnets.Area area, int built) {
    public static PlacementKey of(Magnets.Area area, int built) {
        return new PlacementKey(area, built);
    }
}
