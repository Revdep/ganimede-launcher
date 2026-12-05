package org.ganimede.launcher;

import org.ganimede.launcher.core.AppList;
import org.ganimede.launcher.core.IconSet;
import org.ganimede.launcher.core.PackageDiff;
import org.ganimede.launcher.core.Search;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** The installed apps (every profile that isn't paused), with the names, icons and launch counts the home shows. */
final class Apps {
    static final class Item {
        final LauncherActivityInfo info;
        /** label: the app's own name, read once here (each read crosses into the system). */
        final String key, pkg, label, notifGroup;
        Drawable icon;
        boolean fromPack;
        /** The icon picked for it when this Item was made ("" for none): what its icon shows, as a stable key. */
        String picked = "";
        /** What {@link #resolveIcon} last resolved this icon for (picked icon, pack, category setting): the same again keeps the drawable, and its cached render. */
        private volatile String resolvedFor;
        /**
         * Its app's install as of this Item: the APK path, which changes with every update (an update may bring a new
         * icon of its own), in its own profile. Android 11+ installs each update under a new random /data/app/~~…/
         * directory; 8 to 10 alternate /data/app/<pkg>-1 and -2, which still differs from the install before.
         */
        final String installed;
        /** The glyph of the app's category when it has no icon in the built-in set (issue 087), else null. */
        BuiltinIcon category;

        Item(LauncherActivityInfo info, String key) {
            this.info = info;
            this.key = key;
            pkg = info.getComponentName().getPackageName();
            notifGroup = NotifService.group(pkg, info.getUser());
            label = info.getLabel().toString();
            installed = String.valueOf(info.getApplicationInfo().sourceDir);
        }
    }

    /** This profile's apps but Ganimede, A to Z by their own names: for the settings' lists and preview. */
    static List<Item> named(Context c) {
        List<Item> out = new ArrayList<>();
        for (LauncherActivityInfo info : c.getSystemService(LauncherApps.class).getActivityList(null, Process.myUserHandle())) {
            Item it = read(c, null, null, info, null);
            if (it != null) out.add(it);
        }
        out.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        return out;
    }

    /**
     * One app as an Item, or null (left out until the next load): an app being updated can't take the whole list down.
     * With prefs its icon is resolved too; with um the key names another profile's app.
     */
    private static Item read(Context c, SharedPreferences prefs, UserManager um, LauncherActivityInfo info, UserHandle user) {
        if (info.getComponentName().getPackageName().equals(c.getPackageName())) return null;
        try {
            boolean mine = user == null || user.equals(Process.myUserHandle());
            Item it = new Item(info, info.getComponentName().flattenToString() + (mine ? "" : "#" + um.getSerialNumberForUser(user)));
            if (prefs != null) resolveIcon(c, prefs, it);
            return it;
        } catch (RuntimeException e) {
            android.util.Log.w("Ganimede", "app left out: " + info.getComponentName(), e);
            return null;
        }
    }

    /**
     * The icon an item shows, for the home and the settings preview alike: the one picked for this app, else the pack's,
     * else its category's glyph, else its own (unbadged: Icons.apply badges what it draws).
     */
    static void resolveIcon(Context c, SharedPreferences prefs, Item it) {
        String picked = prefs.getString(IconSet.pickedKey(it.key), "");
        String stamp = picked + "|" + IconPacks.resolveStamp(prefs);
        if (stamp.equals(it.resolvedFor)) return;
        Drawable packed = IconPacks.picked(c, prefs, it.key);
        it.picked = picked;
        if (packed == null) packed = IconPacks.fromPack(it.info.getComponentName());
        it.fromPack = packed != null;
        it.category = packed == null ? IconPacks.category(prefs, it.info) : null;
        it.icon = packed != null ? packed : it.info.getIcon(0);
        it.resolvedFor = stamp; // last: the preview resolves on a thread, and a reader that sees the stamp must see the icon
    }

    /**
     * The same list read off the main thread (a label each, from the system), then handed over on it. Only the latest
     * ask is answered, to the activity that asked it if it is still there: a second tap while loading doesn't open a
     * second dialog, and the page a rotation rebuilt gets the list, not the one that is gone.
     */
    static void named(Activity a, Consumer<List<Item>> then) {
        waitingFor = a;
        waiting = then;
        if (!LOADING.compareAndSet(false, true)) return;
        Context app = a.getApplicationContext();
        new Thread(() -> {
            List<Item> l;
            try {
                l = named(app);
            } catch (RuntimeException e) { // a profile going away: nothing to show, not a crash of Settings
                android.util.Log.w("Ganimede", "apps not read", e);
                l = null;
            }
            List<Item> done = l;
            new Handler(android.os.Looper.getMainLooper()).post(() -> {
                LOADING.set(false);
                Activity w = waitingFor;
                Consumer<List<Item>> t = waiting;
                waitingFor = null;
                waiting = null;
                if (done != null && w != null && !w.isDestroyed()) t.accept(done);
            });
        }).start();
    }

    private static final java.util.concurrent.atomic.AtomicBoolean LOADING = new java.util.concurrent.atomic.AtomicBoolean();
    /** The latest named() ask and who made it: main thread only. */
    private static Activity waitingFor;
    private static Consumer<List<Item>> waiting;

    private final Context c;
    private final SharedPreferences prefs;
    private final LauncherApps launcherApps;
    private final Handler ui;
    private List<Item> all = List.of();
    /** What the home was last built from, as {@link AppList#row}s; null until the first load, which always reports done. */
    private List<String> rows;
    /** The {@link IconPacks#loadKey} of the latest load started: kept in memory, as every new process loads in onCreate anyway. */
    private String loadedFor;
    private Map<String, Item> byKey = Map.of(), byPkg = Map.of(), byGroup = Map.of();
    /** Counts loads: a slower, older load that finishes last must not replace a newer list; landed: the latest handed over. */
    private int loads, landed;
    /** Pinned shortcuts' icons by "pkg|id", read once per load (two calls into the system each). */
    private final Map<String, Drawable> shortcutIcons = new HashMap<>();

    Apps(Context c, SharedPreferences prefs, LauncherApps launcherApps, Handler ui) {
        this.c = c;
        this.prefs = prefs;
        this.launcherApps = launcherApps;
        this.ui = ui;
    }

    /** Reads every app on a background thread, then (on the main thread, if no newer load started) runs done. */
    void load(Runnable done) {
        String pack = prefs.getString("icon_pack", "");
        loadedFor = IconPacks.loadKey(prefs);
        int mine = ++loads;
        new Thread(() -> {
            long t0 = SystemClock.elapsedRealtime();
            UserManager um = c.getSystemService(UserManager.class);
            List<Item> out = new ArrayList<>();
            List<UserHandle> users;
            try { users = launcherApps.getProfiles(); } catch (RuntimeException e) { users = List.of(Process.myUserHandle()); }
            IconPacks.load(c, pack);
            long t1 = SystemClock.elapsedRealtime();
            IconPacks.preload(c, prefs); // a folder's or shortcut's picked built-in icon: drawn on the main thread at refreshAll
            for (UserHandle user : users) {
                    // Paused work profiles and a locked private space stay out of the list.
                    List<LauncherActivityInfo> list;
                    try {
                        if (!user.equals(Process.myUserHandle()) && um.isQuietModeEnabled(user)) continue;
                        list = launcherApps.getActivityList(null, user);
                    } catch (RuntimeException e) { // a profile going away right now
                        continue;
                    }
                    for (LauncherActivityInfo info : list) {
                        Item it = read(c, prefs, um, info, user);
                        if (it != null) out.add(it);
                    }
            }
            long t2 = SystemClock.elapsedRealtime();
            publish(mine, out, done, " in " + (t2 - t0) + " ms (pack " + (t1 - t0) + ", apps " + (t2 - t1) + ")");
            // Only search needs the shortcut index: the home's icons don't wait for it.
            try { Sunflower.reindex(c); } catch (RuntimeException e) { /* fewer results */ }
            Log.i("Ganimede", "shortcuts indexed in " + (SystemClock.elapsedRealtime() - t2) + " ms");
        }).start();
    }

    private static final Comparator<Item> BY_LABEL = Comparator.comparing((Item it) -> it.label, String.CASE_INSENSITIVE_ORDER);

    /**
     * A package event (issue 220): only these packages, each in its profile, are read again; every other app keeps its
     * Item and its icon. Before the first load lands, while another is on its way or for the icon pack in use (every
     * icon may change), all apps are read instead.
     */
    void reload(Map<UserHandle, Set<String>> changed, Runnable done) {
        String pack = prefs.getString("icon_pack", "");
        boolean packChanged = false;
        for (Set<String> pkgs : changed.values()) packChanged |= pkgs.contains(pack);
        if (rows == null || landed != loads || packChanged) { load(done); return; }
        int mine = ++loads;
        List<Item> before = all;
        new Thread(() -> {
            long t0 = SystemClock.elapsedRealtime();
            UserManager um = c.getSystemService(UserManager.class);
            List<Item> out = before;
            for (Map.Entry<UserHandle, Set<String>> e : changed.entrySet()) {
                UserHandle user = e.getKey();
                for (String pkg : e.getValue()) {
                    List<Item> fresh = new ArrayList<>();
                    try {
                        // a paused work profile or a locked private space stays out of the list, as in load
                        if (user.equals(Process.myUserHandle()) || !um.isQuietModeEnabled(user))
                            for (LauncherActivityInfo info : launcherApps.getActivityList(pkg, user)) {
                                Item it = read(c, prefs, um, info, user);
                                if (it != null) fresh.add(it);
                            }
                    } catch (RuntimeException goingAway) { // a profile going away right now: everything is read again
                        ui.post(() -> { if (mine == loads) load(done); });
                        return;
                    }
                    out = PackageDiff.apply(out, fresh, it -> it.pkg.equals(pkg) && it.info.getUser().equals(user), BY_LABEL);
                }
            }
            long t1 = SystemClock.elapsedRealtime();
            publish(mine, out, done, " in " + (t1 - t0) + " ms (packages " + changed.values() + ")");
            try {
                for (Map.Entry<UserHandle, Set<String>> e : changed.entrySet())
                    for (String pkg : e.getValue()) Sunflower.reindex(c, pkg, e.getKey());
            } catch (RuntimeException e) { /* fewer results */ }
            Log.i("Ganimede", "shortcuts indexed in " + (SystemClock.elapsedRealtime() - t1) + " ms");
        }).start();
    }

    /**
     * Hands a list read off the main thread over on it, if no newer load started; {@code done} runs only when what the
     * home draws from it changed.
     */
    private void publish(int mine, List<Item> out, Runnable done, String took) {
        Map<String, Item> keys = new HashMap<>(), pkgs = new HashMap<>(), groups = new HashMap<>();
        List<String> read = new ArrayList<>();
        for (Item it : out) {
            keys.putIfAbsent(it.key, it); pkgs.putIfAbsent(it.pkg, it); groups.putIfAbsent(it.notifGroup, it);
            read.add(AppList.row(it.key, it.label, it.installed, it.resolvedFor));
        }
        ui.post(() -> {
            if (mine != loads) return; // a newer load is on its way
            landed = mine;
            if (AppList.same(rows, read)) { // a package event that changed nothing drawn: the home, and a press on it, stay
                Log.i("Ganimede", "apps unchanged " + out.size());
                return;
            }
            rows = read;
            all = out;
            byKey = keys;
            byPkg = pkgs;
            byGroup = groups;
            shortcutIcons.clear();
            // the e2e suite waits on "apps loaded" (12-folders-b)
            Log.i("Ganimede", "apps loaded " + out.size() + took);
            done.run();
        });
    }

    /** The pack and "Category icons" settings differ from those the latest load was started for. */
    boolean staleFor(SharedPreferences p) {
        return !IconPacks.loadKey(p).equals(loadedFor);
    }

    List<Item> all() {
        return all;
    }

    boolean isEmpty() {
        return all.isEmpty();
    }

    Item find(String key) {
        return byKey.get(key);
    }

    /** The first app of a package (for notifications, which name only the package). */
    Item byPackage(String pkg) {
        return byPkg.get(pkg);
    }

    /** The first app of a notification group (package and profile, see NotifService.group). */
    Item byGroup(String group) {
        return byGroup.get(group);
    }

    String label(Item it) {
        return label(prefs, it);
    }

    /** The label of the app a "package/class#user" key names; null when it is no longer installed. */
    static String labelOf(Context c, String key) {
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            return pm.getActivityInfo(ComponentName.unflattenFromString(key.split("#")[0]), 0).loadLabel(pm).toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** An app's name: renamed by the person ("rn:<key>"), or its own. */
    static String label(SharedPreferences p, Item it) {
        return p.getString("rn:" + it.key, it.label);
    }

    int uses(Item it) {
        return prefs.getInt("use:" + it.key, 0);
    }

    Set<String> hidden() {
        return prefs.getStringSet("hidden", Set.of());
    }

    /** Apps not hidden, A to Z by section letter; with smart sorting the most used first within each letter. */
    List<Item> visible() {
        return visible(all, prefs);
    }

    /** The same for any list of apps (the Settings preview has its own). */
    static List<Item> visible(List<Item> all, SharedPreferences p) {
        Set<String> hidden = p.getStringSet("hidden", Set.of());
        List<Item> shown = new ArrayList<>();
        for (Item it : all) if (!hidden.contains(it.key)) shown.add(it);
        return Search.order(shown, it -> label(p, it), it -> p.getInt("use:" + it.key, 0), p.getBoolean("smart_sort", false));
    }

    /** An app's own shortcuts (dynamic and from its manifest); empty when this isn't the default home app. */
    List<ShortcutInfo> shortcuts(Item it) {
        try {
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery().setPackage(it.pkg)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
            List<ShortcutInfo> l = launcherApps.getShortcuts(q, it.info.getUser());
            return l == null ? List.of() : l;
        } catch (Exception e) {
            return List.of();
        }
    }

    /** One pinned shortcut's icon, or null (asked again next time: Ganimede may not be the home app yet). */
    Drawable shortcutIcon(String pkg, String id) {
        String k = pkg + "|" + id;
        Drawable d = shortcutIcons.get(k);
        if (d != null) return d;
        try {
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery().setPackage(pkg).setShortcutIds(List.of(id))
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                            | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
            List<ShortcutInfo> l = launcherApps.getShortcuts(q, Process.myUserHandle());
            if (l != null && !l.isEmpty()) d = launcherApps.getShortcutIconDrawable(l.get(0), c.getResources().getDisplayMetrics().densityDpi);
        } catch (Exception e) {
            // Only the default home app may read shortcuts: a plain tile instead.
        }
        if (d != null) shortcutIcons.put(k, d);
        return d;
    }
}
