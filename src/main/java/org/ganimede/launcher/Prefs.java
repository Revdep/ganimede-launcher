package org.ganimede.launcher;

import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.LivePrefs;
import org.ganimede.launcher.core.Preferences;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Every setting of the app lives in one file; what the app itself writes often, in a small one beside it ({@link LivePrefs}). */
final class Prefs {
    /** Whether this process has brought the files up to date (prepare, the one-time move): once per process (issue 222). */
    private static final AtomicBoolean PREPARED = new AtomicBoolean();

    static SharedPreferences of(Context c) {
        SharedPreferences p = c.getSharedPreferences("ganimede", Context.MODE_PRIVATE);
        if (!PREPARED.get()) synchronized (PREPARED) { // a second thread waits: nothing reads the files before they are ready
            if (!PREPARED.get()) {
                prepare(p);
                moveLive(p, c.getSharedPreferences(LIVE, Context.MODE_PRIVATE));
                PREPARED.set(true);
            }
        }
        return p;
    }

    static final String LIVE = "ganimede_live";

    /** The small file: launch counts ("use:"), the weather, the summary's timing and held notifications. */
    static SharedPreferences live(Context c) {
        of(c); // moved out of the settings file first
        return c.getSharedPreferences(LIVE, Context.MODE_PRIVATE);
    }

    /**
     * Moves what an older version kept in the settings file into the small one, once: the small file is saved first
     * (commit), then the keys leave the settings file, so a process dying in between loses nothing; a value the small file
     * already has is newer and stays.
     */
    private static void moveLive(SharedPreferences p, SharedPreferences live) {
        Map<String, ?> all = p.getAll();
        Map<String, Object> moved = LivePrefs.split(all);
        if (moved.isEmpty()) return;
        SharedPreferences.Editor l = live.edit(), e = p.edit();
        for (Map.Entry<String, Object> m : LivePrefs.split(all, live.getAll().keySet()).entrySet()) put(l, m.getKey(), m.getValue());
        for (String k : moved.keySet()) e.remove(k);
        if (l.commit()) e.apply();
    }

    static boolean widgetPanelEnabled(SharedPreferences p) {
        return Preferences.widgetPanelEnabled(p.getBoolean(Preferences.WIDGET_PANEL_KEY, true));
    }

    /** The "24-hour clock" setting (the phone's own by default): the one rule every clock and time text follows. */
    static boolean clock24(Context c, SharedPreferences p) {
        return p.getBoolean("clock24", android.text.format.DateFormat.is24HourFormat(c));
    }

    /** A time of day in the chosen language and the 12/24-hour rule above. */
    static String time(Context c, long ms) {
        java.util.Locale l = T.locale(c);
        String pattern = android.text.format.DateFormat.getBestDateTimePattern(l, clock24(c, of(c)) ? "Hm" : "hm");
        return new java.text.SimpleDateFormat(pattern, l).format(new java.util.Date(ms));
    }

    /** Applies missing preference additions (the old icon shapes as the icon model, the removed Classic home's and the column Home's layout settings dropped) before either activity reads the layout. */
    static void prepare(SharedPreferences p) {
        boolean stale = false;
        for (String k : IconLook.LEGACY) stale |= p.contains(k);
        for (String k : Preferences.CLASSIC_KEYS) stale |= p.contains(k);
        stale |= Preferences.pendingForClassic(p.getString("pending_widget_for", null));
        for (String k : Preferences.OLD_LAYOUT_KEYS) stale |= p.contains(k);
        if (!stale) return; // the common case: no full copy of the settings
        Map<String, ?> all = p.getAll();
        Map<String, Object> additions = new HashMap<>(IconLook.migrate(all));
        additions.putAll(Preferences.oldDefaults(all.keySet())); // an old install keeps the icons it had
        additions.putAll(Preferences.layoutDiscard(all)); // issue 184: the column's layout is dropped, the parts start again
        additions.putAll(Preferences.classicDiscard(all)); // last: the removed Classic keys go whatever the icon migration added
        apply(p, additions);
    }

    /** Writes a patch in one step, each value under its own type; null removes the setting. */
    static void apply(SharedPreferences p, Map<String, ?> patch) {
        if (patch.isEmpty()) return;
        SharedPreferences.Editor e = p.edit();
        patch.forEach((k, v) -> put(e, k, v));
        e.apply();
    }

    /** Stores a value under its own type (as read from a backup or a theme); null removes the setting. */
    @SuppressWarnings("unchecked")
    static void put(SharedPreferences.Editor e, String k, Object v) {
        if (v == null) e.remove(k);
        else if (v instanceof Set) e.putStringSet(k, (Set<String>) v);
        else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Float) e.putFloat(k, (Float) v);
        else e.putString(k, (String) v);
    }

    private Prefs() {}
}
