package org.ganimede.launcher;

import org.ganimede.launcher.core.Backup;
import org.ganimede.launcher.core.Preferences;
import org.ganimede.launcher.core.LimitedInputStream;
import org.ganimede.launcher.core.Safe;

import android.appwidget.AppWidgetHost;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Serializes settings and safely replaces them from a backup chosen by the user. */
final class SettingsBackup {
    private final Context context;
    private final SharedPreferences prefs;

    /** context: the application's, since the work outlives the screen that starts it. */
    SettingsBackup(Context context, SharedPreferences prefs) {
        this.context = context.getApplicationContext();
        this.prefs = prefs;
    }

    /** Writes the backup to a file chosen by the user; called on a background thread. */
    void save(Uri uri) throws Exception {
        try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
            out.write(create().toString(1).getBytes(StandardCharsets.UTF_8));
        }
    }

    private JSONObject create() throws Exception {
        JSONObject vals = new JSONObject();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            Object v = e.getValue();
            String k = e.getKey();
            if (!Backup.travels(k)) continue;
            if (k.startsWith("folder:") && (v = portableFolder(String.valueOf(v))) == null) continue;
            JSONObject t = new JSONObject();
            t.put("t", Backup.tag(v)).put("v", v instanceof Set ? new JSONArray((Set<?>) v)
                    : v instanceof Float ? (Object) ((Float) v).doubleValue() : v);
            vals.put(k, t);
        }
        return new JSONObject().put("app", "ganimede-launcher").put("version", 1).put("values", vals);
    }

    /** Replaces the settings with a backup file's; called on a background thread. */
    void restore(Uri uri) throws Exception {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            byte[] b = LimitedInputStream.readAll(in, 4 << 20); // a real backup is a few KB
            JSONObject o = new JSONObject(new String(b, java.nio.charset.StandardCharsets.UTF_8));
            if (!Backup.accepts(o.optString("app", null), o.optInt("version"))) throw new Exception("not ours");
            JSONObject vals = o.getJSONObject("values");
            Map<String, Object> restored = new HashMap<>();
            for (Iterator<String> it = vals.keys(); it.hasNext(); ) {
                String k = it.next();
                if (!Backup.restorable(k)) continue; // only Ganimede's own settings come back from a file
                JSONObject t = vals.getJSONObject(k);
                Object raw = t.get("v");
                if (raw instanceof JSONArray) {
                    List<Object> items = new ArrayList<>();
                    for (int i = 0; i < ((JSONArray) raw).length(); i++) items.add(((JSONArray) raw).getString(i));
                    raw = items;
                }
                Object v = Backup.untag(t.getString("t"), raw);
                if (v instanceof String) v = safeLinks(k, (String) v);
                if (v == null) continue; // a link that may not come back
                v = Backup.older(k, v);
                if (!Backup.fits(k, v)) continue; // a wrong type or size would crash the home screen: left out
                if (k.startsWith("rn:") && (v = Backup.name((String) v)) == null) continue; // nothing printable: the app keeps its own name
                if (k.startsWith("folder:") && (v = portableFolder((String) v)) == null) continue; // an old file may still hold the other phone's ids
                restored.put(k, v);
            }
            if (!Backup.withinLimits(restored)) throw new Exception("too big"); // refused whole, before anything here changes
            java.util.Set<String> inFile = new java.util.HashSet<>();
            for (Iterator<String> it = vals.keys(); it.hasNext(); ) inFile.add(it.next());
            for (Map.Entry<String, Object> d : Preferences.oldDefaults(inFile).entrySet()) restored.putIfAbsent(d.getKey(), d.getValue()); // an old file's icons stay as they were
            Map<String, ?> old = prefs.getAll();
            List<List<String>> folders = new ArrayList<>();
            for (Map.Entry<String, ?> f : old.entrySet()) {
                if (!f.getKey().startsWith("folder:") || !(f.getValue() instanceof String)) continue;
                try {
                    folders.add(Layout.strings(new JSONObject((String) f.getValue()).optJSONArray("widgets")));
                } catch (Exception broken) { folders.add(null); } // a broken folder has no widgets to free
            }
            List<Integer> widgetIds = Backup.folderWidgetIds(folders);
            Map<String, Object> values = Backup.kept(old); // this phone's own state, then the file's settings
            values.putAll(restored);
            SharedPreferences.Editor e = prefs.edit().clear();
            for (Map.Entry<String, Object> value : values.entrySet()) Prefs.put(e, value.getKey(), value.getValue());
            if (!e.putBoolean("onboarded", true).commit()) throw new Exception("could not save");
            Prefs.prepare(prefs);
            T.refresh(prefs); // Android 8–10 do not consistently report a cleared preference to the language listener
            // Only now can old widget ids be freed: until commit succeeded, the old preferences still referred to them.
            AppWidgetHost host = new AppWidgetHost(context, 1024);
            for (int wid : widgetIds) host.deleteAppWidgetId(wid);
        }
    }

    /**
     * A folder without its widget ids (they belong to one phone: elsewhere they point at nothing or the wrong widget) and with
     * its name as {@link Backup#name} keeps it, null if broken.
     */
    private static String portableFolder(String json) {
        try {
            JSONObject f = new JSONObject(json);
            f.remove("widgets");
            String name = Backup.name(f.optString("name"));
            if (name == null) f.remove("name"); else f.put("name", name);
            return f.toString();
        } catch (Exception broken) { return null; }
    }

    /** Returns restored text after rejecting links which must not travel between phones. */
    private static String safeLinks(String k, String v) {
        if (k.equals("custom_shortcuts")) {
            JSONArray in = Sunflower.links(v), out = new JSONArray();
            for (int i = 0; i < in.length(); i++) {
                JSONObject o = in.optJSONObject(i);
                if (o != null && Safe.restorableLink(o.optString("uri"))) out.put(o);
            }
            return out.toString();
        }
        return Backup.fabLinkTravels(k, v);
    }
}
