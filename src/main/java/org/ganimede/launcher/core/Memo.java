package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Values worked out once per key and kept until {@link #clear} (issue 220: the clock's box), or while their stored text is the same (issue 222). */
public final class Memo<K, V> {
    private final Map<K, V> values = new HashMap<>();
    private final Map<K, String> texts = new HashMap<>();

    /** The value for a key, computed the first time; a null result is not kept. */
    public synchronized V get(K key, Function<? super K, ? extends V> compute) {
        return values.computeIfAbsent(key, compute);
    }

    /** The stored text parsed once and kept while the text is the same (a folder, the weather); no text: null, and the key is forgotten. */
    public synchronized V get(K key, String raw, Function<String, ? extends V> parse) {
        if (raw == null) {
            values.remove(key);
            texts.remove(key);
            return null;
        }
        if (raw.equals(texts.get(key))) return values.get(key);
        V v = parse.apply(raw);
        values.put(key, v);
        texts.put(key, raw);
        return v;
    }

    public synchronized void clear() {
        values.clear();
        texts.clear();
    }

    /** One value, worked out again only for another key (issue 252 D8: the player's cover read once per cover); the one before is not kept. */
    public static final class Last<K, V> {
        private boolean held;
        private K key;
        private V value;

        public synchronized V get(K k, Function<? super K, ? extends V> compute) {
            if (!held || !java.util.Objects.equals(k, key)) {
                value = compute.apply(k);
                key = k;
                held = true;
            }
            return value;
        }
    }
}
