package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** A package event applied to the app list (issue 220): only that package's apps change, every other one is kept as it is. */
public final class PackageDiff {
    /**
     * A new list: the items {@code replaced} picks (one package in one profile) give way to {@code fresh}, where the first
     * of them was; an app new to the list goes before the first item {@code order} puts after it. {@code items} is not changed.
     */
    public static <T> List<T> apply(List<T> items, List<T> fresh, Predicate<? super T> replaced, Comparator<? super T> order) {
        List<T> out = new ArrayList<>(items.size() + fresh.size());
        int at = -1;
        for (T it : items) {
            if (!replaced.test(it)) out.add(it);
            else if (at < 0) at = out.size();
        }
        if (at >= 0) {
            out.addAll(at, fresh);
            return out;
        }
        for (T f : fresh) {
            int i = 0;
            while (i < out.size() && order.compare(out.get(i), f) <= 0) i++;
            out.add(i, f);
        }
        return out;
    }

    private PackageDiff() {}
}
