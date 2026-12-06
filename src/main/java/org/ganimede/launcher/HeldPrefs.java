package org.ganimede.launcher;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The settings as Customize's preview draws them: while a finger pulls a size, its value is held here and read in place of
 * the saved one, so the preview follows the finger and the size is written once, when the finger lifts (issue 062).
 * Everything else reads and writes the settings underneath.
 */
final class HeldPrefs implements SharedPreferences {
    private final SharedPreferences p;
    private String key; // null: nothing held
    private int value;

    HeldPrefs(SharedPreferences p) { this.p = p; }

    /** Draws {@code key} at {@code value} until drop, nothing written. */
    void hold(String key, int value) {
        this.key = key;
        this.value = value;
    }

    /** Lets go of the value held; true when there was one. */
    boolean drop() {
        boolean held = key != null;
        key = null;
        return held;
    }

    @Override public int getInt(String k, int def) { return k.equals(key) ? value : p.getInt(k, def); }
    @Override public boolean contains(String k) { return k.equals(key) || p.contains(k); }

    @Override public Map<String, ?> getAll() {
        if (key == null) return p.getAll();
        Map<String, Object> all = new HashMap<>(p.getAll());
        all.put(key, value);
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
