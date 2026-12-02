package org.ganimede.launcher;

import org.ganimede.launcher.core.HomeColumn;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.Preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.view.View;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Every setting of the app lives in this one file. */
final class Prefs {
    static SharedPreferences of(Context c) {
        SharedPreferences p = c.getSharedPreferences("ganimede", Context.MODE_PRIVATE);
        prepare(p);
        return p;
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

    /** Applies missing preference additions (the old icon shapes as the icon model, the removed Classic home's settings dropped) before either activity reads the layout. */
    static void prepare(SharedPreferences p) {
        boolean stale = false;
        for (String k : IconLook.LEGACY) stale |= p.contains(k);
        for (String k : Preferences.CLASSIC_KEYS) stale |= p.contains(k);
        stale |= Preferences.pendingForClassic(p.getString("pending_widget_for", null));
        if (p.getBoolean(Preferences.LINE_MIGRATED, false) && p.getBoolean(Preferences.EVENT_MIGRATED, false) && p.getBoolean(Preferences.MEDIA_MIGRATED, false) && !stale) return; // the common case: no full copy of the settings
        Map<String, ?> all = p.getAll();
        Map<String, Object> additions = new HashMap<>(Preferences.lineMigration(all));
        Map<String, Object> seen = new HashMap<>(all);
        seen.putAll(additions); // the event and the media player copy the line's position, including the one just migrated from the clock
        additions.putAll(Preferences.eventMigration(seen));
        additions.putAll(Preferences.mediaMigration(seen));
        additions.putAll(IconLook.migrate(all));
        additions.putAll(Preferences.classicDiscard(all)); // last: the removed Classic keys go whatever the icon migration added
        if (additions.isEmpty()) return;
        SharedPreferences.Editor e = p.edit();
        for (Map.Entry<String, Object> addition : additions.entrySet()) put(e, addition.getKey(), addition.getValue());
        e.apply();
    }

    /**
     * Once: the Weekday clock's offset becomes where its drawing was, now that the clock is as wide as its drawing
     * (Preferences.clockPlaceMigration). Called with the clock's look and size set, before its offset is read.
     */
    static void placeClock(SharedPreferences p, ClockView clock, Resources r) {
        if (p.getBoolean(Preferences.CLOCK_PLACED, false)) return;
        float density = r.getDisplayMetrics().density;
        int viewDp = Math.round(r.getDisplayMetrics().widthPixels / density) - HomeColumn.list(0, 0, 0, 0)[0] - p.getInt("clock_offset", 40);
        clock.measure(View.MeasureSpec.makeMeasureSpec(Math.round(viewDp * density), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED);
        SharedPreferences.Editor e = p.edit();
        for (Map.Entry<String, Object> a : Preferences.clockPlaceMigration(p.getAll(), viewDp, Math.round(clock.getMeasuredWidth() / density)).entrySet())
            put(e, a.getKey(), a.getValue());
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
