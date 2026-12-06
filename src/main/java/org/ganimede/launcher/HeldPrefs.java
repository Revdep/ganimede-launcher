package org.ganimede.launcher;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The settings as Customize's preview draws them: while a finger pulls a size, the size (and for the player the places of
 * the parts it moves) is held here and read in place of the saved values, so the preview follows the finger and they are
 * written once, when the finger lifts (issue 062).
 * Everything else reads and writes the settings underneath.
 */
final class HeldPrefs implements SharedPreferences {
    private final SharedPreferences p;
    /** The values held now, by key; empty: nothing held. */
    private final Map<String, Integer> held = new HashMap<>();

    HeldPrefs(SharedPreferences p) { this.p = p; }

    /** Draws {@code key} at {@code value} until drop, nothing written. */
    void hold(String key, int value) {
        held.put(key, value);
    }

    /** Whether a finger holds a value now. */
    boolean holds() { return !held.isEmpty(); }

    /** The values held, put in {@code e}: the lift writes them in one edit (one undo step). */
    Editor into(Editor e) {
        held.forEach(e::putInt);
        return e;
    }

    /** Lets go of the values held; true when there were any. */
    boolean drop() {
        boolean was = holds();
        held.clear();
        return was;
    }

    @Override public int getInt(String k, int def) { Integer v = held.get(k); return v != null ? v : p.getInt(k, def); }
    @Override public boolean contains(String k) { return held.containsKey(k) || p.contains(k); }

    @Override public Map<String, ?> getAll() {
        if (held.isEmpty()) return p.getAll();
        Map<String, Object> all = new HashMap<>(p.getAll());
        all.putAll(held);
        return all;
    }

    @Override public String getString(String k, String def) { return p.getString(k, def); }
    @Override public Set<String> getStringSet(String k, Set<String> def) { return p.getStringSet(k, def); }
    @Override public long getLong(String k, long def) { return p.getLong(k, def); }
    @Override public float getFloat(String k, float def) { return p.getFloat(k, def); }
    @Override public boolean getBoolean(String k, boolean def) { return p.getBoolean(k, def); }
    @Override public Editor edit() { return p.edit(); }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { p.registerOnSharedPreferenceChangeListener(l); }
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { p.unregisterOnSharedPreferenceChangeListener(l); }
}
