package org.ganimede.launcher;

import org.ganimede.launcher.core.Backup;
import org.ganimede.launcher.core.WeatherRead;
import org.ganimede.launcher.core.Wx;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * Keeps the latest weather as one small JSON (temperatures in °C).
 * Ganimede never goes online: the weather arrives from Breezy Weather through Android's internal broadcast
 * (the open Gadgetbridge weather format), each time Breezy refreshes.
 */
final class WeatherStore {
    static final String KEY = Backup.WEATHER;

    static JSONObject current(SharedPreferences p) {
        try {
            return new JSONObject(p.getString(KEY, ""));
        } catch (JSONException e) {
            return null;
        }
    }

    /** Breezy Weather's own screen, or null when it isn't installed. */
    static Intent breezy(Context c) {
        for (String p : Wx.BREEZY_PACKAGES) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        return null;
    }

    /** Gadgetbridge WeatherSpec JSON: core reads it (as plain maps and lists) into the stored reading. */
    static void saveBreezy(Context c, String json) throws JSONException {
        Map<String, Object> w = WeatherRead.breezy(map(new JSONObject(json)), System.currentTimeMillis());
        if (w == null) throw new JSONException("not weather: no plausible temperature");
        Prefs.of(c).edit().putString(KEY, new JSONObject(w).toString()).apply();
    }

    private static Map<String, Object> map(JSONObject o) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Iterator<String> k = o.keys(); k.hasNext(); ) {
            String key = k.next();
            m.put(key, plain(o.opt(key)));
        }
        return m;
    }

    /** org.json's values as core reads them: objects as maps, arrays as lists, JSON null as null. */
    private static Object plain(Object v) {
        if (v instanceof JSONObject o) return map(o);
        if (v instanceof JSONArray a) {
            List<Object> l = new ArrayList<>(a.length());
            for (int i = 0; i < a.length(); i++) l.add(plain(a.opt(i)));
            return l;
        }
        return v == JSONObject.NULL ? null : v;
    }

    private WeatherStore() {}
}
