package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** A package event applied to the app list (issue 220): only that package's apps change, every other one is kept as it is. */
public final class PackageDiff {
    /**
     * A new list: the items {@code replaced} picks (one package in one profile) give way to {@code fresh}, where the first
     * of them was; an app new to the list goes at the end (the list is in LauncherApps' order, never sorted by name: the
     * Home sorts where it shows). {@code items} is not changed.
     */
    public static <T> List<T> apply(List<T> items, List<T> fresh, Predicate<? super T> replaced) {
        List<T> out = new ArrayList<>(items.size() + fresh.size());
        int at = -1;
        for (T it : items) {
            if (!replaced.test(it)) out.add(it);
            else if (at < 0) at = out.size();
        }
        out.addAll(at >= 0 ? at : out.size(), fresh);
        return out;
    }

    private PackageDiff() {}
}
