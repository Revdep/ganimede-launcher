package org.ganimede.launcher;

import org.ganimede.launcher.core.IconSet;
import org.ganimede.launcher.core.Pins;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.Suggestions;
import org.ganimede.launcher.core.WidgetPages;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.os.Process;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * What the home holds, as saved in settings: the favourites and the pop-up folders. Entries are apps ("component",
 * "component#user"), folders ("f:id") or pinned shortcuts ("s:pkg|id|name"). Saving here doesn't redraw anything.
 */
final class Layout {
    private final Context c;
    private final SharedPreferences prefs;

    Layout(Context c, SharedPreferences prefs) {
        this.c = c;
        this.prefs = prefs;
    }

    /** The general icon size in dp (Look's "Icon size"): favourites, list rows, search results, and folders that don't set theirs. */
    int iconSize() {
        return IconLook.size(prefs.getInt(IconLook.SIZE_KEY, IconLook.DEFAULT_SIZE));
    }

    /** How much of the screen the favourites column may take before it scrolls, in percent. */
    static int appsShare(SharedPreferences p) {
        return p.getInt("list_apps_h", 58);
    }

    static int appsHeight(SharedPreferences p, int screenHeight) {
        return screenHeight * appsShare(p) / 100;
    }

    List<String> favourites() {
        return lines("fav");
    }

    /** Whether a favourite entry still exists: a folder that is kept, a shortcut, or an app {@code app} knows. */
    boolean entryExists(String entry, java.util.function.Predicate<String> app) {
        if (entry.startsWith("f:")) return hasFolder(entry.substring(2));
        return entry.startsWith("s:") || app.test(entry);
    }

    void saveFavourites(List<String> f) {
        List<String> before = favourites(), pinnedBefore = pinnable();
        Set<String> unsuggested = Suggestions.unsuggested(
                prefs.getStringSet("unsuggested", Set.of()), before, f);
        prefs.edit().putString("fav", String.join("\n", f)).putStringSet("unsuggested", unsuggested).apply();
        pinShortcuts(pinnedBefore);
    }

    /** Every shortcut entry we keep: favourites, folders and the gesture/button actions. */
    private List<String> pinnable() {
        List<String> all = new ArrayList<>(favourites());
        for (String id : folderIds()) all.addAll(folderApps(id));
        List<String> actions = new ArrayList<>();
        for (Object v : prefs.getAll().values()) if (v instanceof String) actions.add((String) v);
        all.addAll(Pins.fromActions(actions));
        return all;
    }

    /** Tells Android which shortcuts we keep (pinned ones outlive the app retiring them), for the packages that changed. */
    private void pinShortcuts(List<String> before) {
        LauncherApps la = c.getSystemService(LauncherApps.class);
        if (!la.hasShortcutHostPermission()) return; // not the home app
        List<String> all = pinnable();
        for (String pkg : Pins.changed(before, all)) {
            if (pkg.equals(c.getPackageName())) continue;
            try {
                la.pinShortcuts(pkg, Pins.ids(all, pkg), Process.myUserHandle());
            } catch (IllegalStateException | SecurityException e) {
                // Lost the home role meanwhile: the entry still opens while the app offers the shortcut.
            }
        }
    }

    private List<String> lines(String key) {
        String s = prefs.getString(key, "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split("\n")));
    }

    List<String> widgetStack() {
        return WidgetPages.ids(widgetPages());
    }

    List<List<WidgetPages.Widget>> widgetPages() {
        return WidgetPages.parse(prefs.getString("stack", ""));
    }

    void addStackWidget(int page, String id, java.util.Map<String, Integer> naturalHeights, int capacity) {
        saveWidgetPages(WidgetPages.add(widgetPages(), page, id, naturalHeights, capacity));
    }

    void removeStackWidget(String id) {
        saveWidgetPages(WidgetPages.remove(widgetPages(), id));
    }

    void resizeStackWidget(String id, int heightDp) {
        saveWidgetPages(WidgetPages.resize(widgetPages(), id, heightDp));
    }

    void moveStackWidget(String id, int direction, java.util.Map<String, Integer> naturalHeights, int capacity) {
        saveWidgetPages(WidgetPages.moveToNeighbour(widgetPages(), id, direction, naturalHeights, capacity));
    }

    /** A displayed page can be part of a spilled saved page: replace only its own slots. */
    void reorderStackWidgets(List<WidgetPages.Widget> before, List<WidgetPages.Widget> after) {
        Set<String> visible = new HashSet<>(WidgetPages.ids(List.of(before)));
        List<List<WidgetPages.Widget>> saved = widgetPages();
        int next = 0;
        for (List<WidgetPages.Widget> page : saved) for (int i = 0; i < page.size(); i++)
            if (visible.contains(page.get(i).id)) page.set(i, after.get(next++));
        saveWidgetPages(saved);
    }

    void saveWidgetPages(List<List<WidgetPages.Widget>> pages) {
        prefs.edit().putString("stack", WidgetPages.serialize(pages)).apply();
    }

    // ---- pop-up folders: "folder:<id>" → {"name", "where", "apps": [...], "widgets": [...]}

    JSONObject folder(String id) {
        try {
            return new JSONObject(prefs.getString("folder:" + id, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    boolean hasFolder(String id) {
        return prefs.contains("folder:" + id);
    }

    void saveFolder(String id, JSONObject f) {
        prefs.edit().putString("folder:" + id, f.toString()).apply();
    }

    /** Forgets a folder and removes its favourite. */
    void deleteFolder(String id) {
        String entry = "f:" + id;
        List<String> fav = favourites();
        fav.remove(entry);
        prefs.edit().remove("folder:" + id).remove(IconSet.pickedKey(entry)).putString("fav", String.join("\n", fav)).apply();
    }

    List<String> folderIds() {
        List<String> ids = new ArrayList<>();
        for (String k : prefs.getAll().keySet()) if (k.startsWith("folder:")) ids.add(k.substring(7));
        return ids;
    }

    List<String> folderApps(String id) {
        return strings(folder(id).optJSONArray("apps"));
    }

    /** Changes a folder's entries and saves it; false (nothing saved) if it can't be written. */
    boolean editFolderApps(String id, Consumer<List<String>> change) {
        JSONObject f = folder(id);
        List<String> a = strings(f.optJSONArray("apps"));
        change.accept(a);
        try { f.put("apps", new JSONArray(a)); } catch (Exception e) { return false; }
        saveFolder(id, f);
        return true;
    }

    /** A new folder ("where": fav) holding these entries; returns its id, or null if it can't be written. */
    String newFolder(String name, List<String> apps) {
        String id = String.valueOf(System.currentTimeMillis());
        JSONObject f = new JSONObject();
        try {
            f.put("name", name).put("where", "fav").put("apps", new JSONArray(apps));
        } catch (Exception e) {
            return null;
        }
        saveFolder(id, f);
        return id;
    }

    static List<String> strings(JSONArray a) {
        List<String> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) out.add(a.optString(i));
        return out;
    }

    // ---- sets of entries chosen in menus (music apps, break reminder, summary)

    boolean inSet(String key, String v) {
        return prefs.getStringSet(key, Set.of()).contains(v);
    }

    void toggleSet(String key, String v) {
        Set<String> s = new HashSet<>(prefs.getStringSet(key, Set.of()));
        if (!s.remove(v)) s.add(v);
        prefs.edit().putStringSet(key, s).apply();
    }
}
