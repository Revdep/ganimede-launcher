package org.ganimede.launcher.core;

import java.util.Collection;
import java.util.List;

/**
 * What MagnetFrame's placing depends on beyond the saved settings (issue 220): the area, how many times the Home was
 * built (refreshAll runs for every drawn setting, the dark mode, the 12/24-hour format and a new app list) and the
 * alphabet's letters, which issue 219's second read hands over without a rebuild (read: the whole app list is known).
 */
public record PlacementKey(Magnets.Area area, int built, List<String> letters, boolean read) {
    public static PlacementKey of(Magnets.Area area, int built, Collection<String> letters, boolean read) {
        return new PlacementKey(area, built, List.copyOf(letters), read);
    }
}
