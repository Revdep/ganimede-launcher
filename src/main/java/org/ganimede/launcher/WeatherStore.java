package org.ganimede.launcher;

import org.ganimede.launcher.core.Backup;
import org.ganimede.launcher.core.Memo;
import org.ganimede.launcher.core.WeatherRead;
import org.ganimede.launcher.core.Wx;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.JsonReader;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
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

    /** The stored reading, parsed once per stored text (read only: callers share it); forgotten when a new one is saved. */
    private static final Memo<String, JSONObject> PARSED = new Memo<>();

    static JSONObject current(SharedPreferences p) {
        return PARSED.get(p.getString(KEY, ""), WeatherStore::parse);
    }

    private static JSONObject parse(String raw) {
        try {
            return raw.isEmpty() ? null : new JSONObject(raw);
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

    /**
     * Gadgetbridge WeatherSpec JSON, read as plain maps and lists for core to make the stored reading. Numbers are read as
     * written: one too big for a double (1e999) becomes Infinity, which core drops as missing, where org.json would refuse
     * the whole payload.
     */
    static void saveBreezy(Context c, String json) throws IOException {
        Object in;
        try (JsonReader r = new JsonReader(new StringReader(json))) {
            in = plain(r);
        }
        if (!(in instanceof Map<?, ?> m)) throw new IOException("not an object");
        @SuppressWarnings("unchecked") Map<String, ?> fields = (Map<String, ?>) m; // JSON names are strings
        Map<String, Object> w = WeatherRead.breezy(fields, System.currentTimeMillis())
                .orElseThrow(() -> new IOException("not weather: no plausible temperature"));
        String out = new JSONObject(w).toString(); // null when it holds what JSON can't write: never stored, it would erase the weather
        if (out == null) throw new IOException("not writable as JSON");
        PARSED.clear(); // the reading before is not kept
        Prefs.of(c).edit().putString(KEY, out).apply();
    }

    /** The next JSON value as core reads it: objects as maps, arrays as lists, numbers as doubles, null as null. */
    private static Object plain(JsonReader r) throws IOException {
        switch (r.peek()) {
            case BEGIN_OBJECT -> {
                Map<String, Object> m = new LinkedHashMap<>();
                r.beginObject();
                while (r.hasNext()) m.put(r.nextName(), plain(r));
                r.endObject();
                return m;
            }
            case BEGIN_ARRAY -> {
                List<Object> l = new ArrayList<>();
                r.beginArray();
                while (r.hasNext()) l.add(plain(r));
                r.endArray();
                return l;
            }
            case NUMBER -> {
                return Double.parseDouble(r.nextString());
            }
            case STRING -> {
                return r.nextString();
            }
            case BOOLEAN -> {
                return r.nextBoolean();
            }
            case NULL -> {
                r.nextNull();
                return null;
            }
            default -> throw new IOException("unexpected " + r.peek());
        }
    }

    private WeatherStore() {}
}
