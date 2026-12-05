package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Values worked out once per key and kept until {@link #clear} (issue 220: the stored weather, the clock's box). */
public final class Memo<K, V> {
    private final Map<K, V> values = new HashMap<>();

    /** The value for a key, computed the first time; a null result is not kept. */
    public synchronized V get(K key, Function<? super K, ? extends V> compute) {
        return values.computeIfAbsent(key, compute);
    }

    public synchronized void clear() {
        values.clear();
    }
}
