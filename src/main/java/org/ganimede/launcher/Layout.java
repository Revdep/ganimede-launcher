package org.ganimede.launcher;

import org.ganimede.launcher.core.IconSet;
import org.ganimede.launcher.core.Memo;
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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * What the home holds, as saved in settings: the favourites and the pop-up folders. Entries are apps ("component",
 * "component#user"), folders ("f:id") or pinned shortcuts ("s:pkg|id|name"). Saving here doesn't redraw anything.
 */
final class Layout {
    private final Context c;
    private final SharedPreferences prefs;
    /** Each folder's stored text parsed once while it stays the same (issue 222), for reading only: editors take a {@link #folder} copy. */
    private final Memo<String, JSONObject> folders = new Memo<>();

    Layout(Context c, SharedPreferences prefs) {
        this.c = c;
        this.prefs = prefs;
    }

    /** The general icon size in dp (Look's "Icon size"): favourites, list rows, search results, and folders that don't set theirs. */
    int iconSize() {
        return IconLook.size(prefs.getInt(IconLook.SIZE_KEY, IconLook.DEFAULT_SIZE));
    }

    List<String> favourites() {
        return lines("fav");
    }

    /** Whether a favourite entry still exists: a folder that is kept, a shortcut, or an app {@code app} knows. */
    boolean entryExists(String entry, java.util.function.Predicate<String> app) {
        if (entry.startsWith("f:")) return hasFolder(entry.substring(2));
        return entry.startsWith("s:") || app.test(entry);
    }

    /** Adds the entry to the favourites, or takes it away if it is there. */
    void toggleFavourite(String entry) {
        List<String> fav = favourites();
        if (!fav.remove(entry)) fav.add(entry);
        saveFavourites(fav);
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
        Map<String, ?> stored = prefs.getAll(); // once: the folders and the actions
        for (String id : folderIds(stored)) all.addAll(folderApps(id));
        List<String> actions = new ArrayList<>();
        for (Object v : stored.values()) if (v instanceof String) actions.add((String) v);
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
        saveWidgetPages(WidgetPages.reorderShownPage(widgetPages(), before, after));
    }

    void saveWidgetPages(List<List<WidgetPages.Widget>> pages) {
        prefs.edit().putString("stack", WidgetPages.serialize(pages)).apply();
    }

    // ---- pop-up folders: "folder:<id>" → {"name", "apps": [...], "widgets": [...]}

    /** The folder as stored, an object of the caller's own to change and {@link #saveFolder}. */
    JSONObject folder(String id) {
        return parse(prefs.getString("folder:" + id, "{}"));
    }

    private static JSONObject parse(String stored) {
        try {
            return new JSONObject(stored);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /** The shared parsed folder: read here only, never handed out (a change to it would outlive the stored text). */
    private JSONObject read(String id) {
        JSONObject f = folders.get(id, prefs.getString("folder:" + id, null), Layout::parse);
        return f != null ? f : new JSONObject();
    }

    /** The folder's stored name, or {@code fallback} when it has none. */
    String folderName(String id, String fallback) {
        return read(id).optString("name", fallback);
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
        return folderIds(prefs.getAll());
    }

    private static List<String> folderIds(Map<String, ?> stored) {
        List<String> ids = new ArrayList<>();
        for (String k : stored.keySet()) if (k.startsWith("folder:")) ids.add(k.substring(7));
        return ids;
    }

    List<String> folderApps(String id) {
        return Collections.unmodifiableList(strings(read(id).optJSONArray("apps")));
    }

    /** Replaces a folder's list ("apps" or "widgets") by `change` of it and saves; false (nothing saved) if it can't be written. */
    boolean editFolder(String id, String list, UnaryOperator<List<String>> change) {
        JSONObject f = folder(id);
        try { f.put(list, new JSONArray(change.apply(strings(f.optJSONArray(list))))); } catch (Exception e) { return false; }
        saveFolder(id, f);
        return true;
    }

    /** The widgets of a folder or of the panel ("stack"), as stored: pages, a folder being one. */
    List<List<WidgetPages.Widget>> widgetsIn(String target) {
        return WidgetPages.parse(storedWidgets(target));
    }

    private String storedWidgets(String target) {
        return WidgetPages.isStack(target) ? prefs.getString("stack", "") : String.join(",", strings(folder(target).optJSONArray("widgets")));
    }

    /**
     * Moves a widget, with its height, out of a folder or the panel ("stack") and first into another (WidgetPages.moved), in
     * one write: never in two places, nor in none. False, and nothing written, if it is no longer in {@code from} or can't be
     * written.
     */
    boolean moveWidget(String from, String to, String widget) {
        Optional<WidgetPages.Moved> moved = WidgetPages.moved(storedWidgets(from), storedWidgets(to), widget);
        if (moved.isEmpty()) return false;
        SharedPreferences.Editor e = prefs.edit();
        if (!putWidgets(e, from, moved.get().from()) || !putWidgets(e, to, moved.get().to())) return false;
        e.apply();
        return true;
    }

    private boolean putWidgets(SharedPreferences.Editor e, String target, String stored) {
        if (WidgetPages.isStack(target)) { e.putString("stack", stored); return true; }
        JSONObject f = folder(target);
        try { f.put("widgets", new JSONArray(stored.isEmpty() ? List.of() : List.of(stored.split(",")))); } catch (Exception broken) { return false; }
        e.putString("folder:" + target, f.toString());
        return true;
    }

    /** A new folder holding these entries; returns its id, or null if it can't be written. */
    String newFolder(String name, List<String> apps) {
        String id = String.valueOf(System.currentTimeMillis());
        JSONObject f = new JSONObject();
        try {
            f.put("name", name).put("apps", new JSONArray(apps));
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
