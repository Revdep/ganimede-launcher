package org.ganimede.launcher;

import org.ganimede.launcher.core.AppList;
import org.ganimede.launcher.core.IconSet;
import org.ganimede.launcher.core.PackageDiff;
import org.ganimede.launcher.core.Search;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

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
        volatile String resolvedFor;
        /**
         * Its app's install as of this Item: the APK path, which changes with every update (an update may bring a new
         * icon of its own), and its first install time. Android 11+ installs each update under a new
         * random /data/app/~~…/ directory; 8 to 10 alternate /data/app/<pkg>-1 and -2, which still differs from the
         * install before, unless it was removed and installed again in between: the time tells that apart (issue 236).
         */
        final String installed;
        /**
         * When the app was first installed (a reinstall starts again, an update does not; issue 236), as the personal user's
         * PackageManager reports it (LauncherActivityInfo.getFirstInstallTime): so only the personal profile's times count.
         */
        final long firstInstall;
        /** A preinstalled app (FLAG_SYSTEM, updated or not): never "recently installed". */
        final boolean system;
        /** The glyph of the app's category when it has no icon in the built-in set (issue 087), else null. */
        BuiltinIcon category;

        Item(LauncherActivityInfo info, String key) {
            this.info = info;
            this.key = key;
            pkg = info.getComponentName().getPackageName();
            notifGroup = NotifService.group(pkg, info.getUser());
            label = info.getLabel().toString();
            firstInstall = info.getFirstInstallTime();
            system = (info.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            installed = info.getApplicationInfo().sourceDir + "@" + firstInstall;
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
            Item it = new Item(info, keyOf(info, user, um));
            if (prefs != null) resolveIcon(c, prefs, it);
            return it;
        } catch (RuntimeException e) {
            android.util.Log.w("Ganimede", "app left out: " + info.getComponentName(), e);
            return null;
        }
    }

    /** The key an app is saved under: "package/class", with "#serial" for another profile's (um names it). */
    private static String keyOf(LauncherActivityInfo info, UserHandle user, UserManager um) {
        boolean mine = user == null || user.equals(Process.myUserHandle());
        return info.getComponentName().flattenToString() + (mine ? "" : "#" + um.getSerialNumberForUser(user));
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
    private final SharedPreferences prefs, live;
    private final LauncherApps launcherApps;
    private final Handler ui;
    // The latest list read, kept for the process as IconPacks keeps its pack and Icons its pictures: a recreated Home draws
    // it at once, and its own load confirms it (AppList.same). Main thread only.
    private static List<Item> all = List.of();
    /** What the home was last built from, as {@link AppList#row}s; null until the first whole read, which always reports done. */
    private static List<String> rows;
    /** The {@link #listFor} the list above was read for. */
    private static String rowsFor;
    /** Apps.load's first read (the favourites' apps, see {@link #load}) has landed: the column can be drawn before the whole list. */
    private static boolean firstRead;
    private static Map<String, Item> byKey = Map.of(), byPkg = Map.of(), byGroup = Map.of();
    /** Counts loads: a slower, older load that finishes last must not replace a newer list; landed: the latest handed over. */
    private static int loads, landed;
    /** The {@link #listFor} of the latest load started by this Home (each new one loads in onCreate). */
    private String loadedFor;
    /** Pinned shortcuts' icons by "pkg|id", read once per load (two calls into the system each). */
    private final Map<String, Drawable> shortcutIcons = new HashMap<>();

    Apps(Context c, SharedPreferences prefs, Handler ui) {
        this.c = c.getApplicationContext(); // the Items outlive this Home (the list above): none of them may hold the activity
        this.prefs = prefs;
        live = Prefs.live(this.c);
        this.launcherApps = this.c.getSystemService(LauncherApps.class);
        this.ui = ui;
        if (!listFor(prefs).equals(rowsFor)) { // read for another pack, "Category icons", language or density, or never: read anew
            all = List.of();
            rows = null;
            firstRead = false;
            index(List.of());
        } else if (rows != null) {
            keepOpenProfiles();
        }
    }

    /** What a list read now is read for: the icon settings, the languages (labels) and the density (icons). */
    private String listFor(SharedPreferences p) {
        Configuration cf = c.getResources().getConfiguration();
        return AppList.listFor(IconPacks.loadKey(p), cf.getLocales().toLanguageTags(), cf.densityDpi);
    }

    /** The kept list without the apps of a profile closed since (the private space locked, the work profile paused or removed). */
    private void keepOpenProfiles() {
        UserManager um = c.getSystemService(UserManager.class);
        Set<Long> open = new HashSet<>();
        try {
            for (UserHandle u : launcherApps.getProfiles()) if (!um.isQuietModeEnabled(u)) open.add(um.getSerialNumberForUser(u));
        } catch (RuntimeException e) { // a profile going away right now: only the owner's apps until the load
            Log.w("Ganimede", "profiles not read", e);
        }
        List<Item> kept = new ArrayList<>();
        List<String> keptRows = new ArrayList<>();
        for (int i = 0; i < all.size(); i++)
            if (AppList.inOpenProfile(all.get(i).key, open)) { kept.add(all.get(i)); keptRows.add(rows.get(i)); }
        if (kept.size() == all.size()) return;
        all = kept;
        rows = keptRows;
        index(kept);
    }

    /** The first of each key, package and notification group (main thread). */
    private static void index(List<Item> items) {
        Map<String, Item> keys = new HashMap<>(), pkgs = new HashMap<>(), groups = new HashMap<>();
        for (Item it : items) { keys.putIfAbsent(it.key, it); pkgs.putIfAbsent(it.pkg, it); groups.putIfAbsent(it.notifGroup, it); }
        byKey = keys;
        byPkg = pkgs;
        byGroup = groups;
    }

    private static String row(Item it) {
        return AppList.row(it.key, it.label, it.installed, it.resolvedFor);
    }

    /**
     * Reads the apps on a background thread. While nothing is read yet (a new process) the apps {@code first} names
     * (Favourites.phaseOneKeys) come first: {@code warm} draws their icons there, then {@code drawn} runs on the main
     * thread with only them known, so the column comes in whole. Then every app; on the main thread, if no newer load
     * started and the apps changed, {@code drawn} runs, or only {@code listed} when the first read's rows are the same
     * (the column stays as it came in; the list, letters and suggestions take the whole list).
     */
    void load(List<String> first, Consumer<Function<String, Item>> warm, Runnable drawn, Runnable listed) {
        String pack = prefs.getString("icon_pack", "");
        String readFor = loadedFor = listFor(prefs);
        List<String> firstKeys = ready() ? null : first;
        int mine = ++loads;
        new Thread(() -> {
            long t0 = SystemClock.elapsedRealtime();
            UserManager um = c.getSystemService(UserManager.class);
            List<UserHandle> users;
            try { users = launcherApps.getProfiles(); } catch (RuntimeException e) { users = List.of(Process.myUserHandle()); }
            IconPacks.load(c, pack);
            long t1 = SystemClock.elapsedRealtime();
            IconPacks.preload(c, prefs); // a folder's or shortcut's picked built-in icon: drawn on the main thread at refreshAll
            List<LauncherActivityInfo> infos = new ArrayList<>(); // one list for both reads: the same apps, in the same order
            for (UserHandle user : users) {
                // Paused work profiles and a locked private space stay out of the list.
                try {
                    if (!user.equals(Process.myUserHandle()) && um.isQuietModeEnabled(user)) continue;
                    infos.addAll(launcherApps.getActivityList(null, user));
                } catch (RuntimeException e) { // a profile going away right now
                }
            }
            Item[] items = new Item[infos.size()]; // the first read's, kept for the whole read
            List<String> firstRows = firstKeys == null ? null : new ArrayList<>();
            if (firstKeys != null) {
                List<Item> early = new ArrayList<>();
                for (int i = 0; i < infos.size(); i++) {
                    LauncherActivityInfo info = infos.get(i);
                    try {
                        if (!firstKeys.contains(keyOf(info, info.getUser(), um))) continue;
                    } catch (RuntimeException e) { // its profile going away: left to the whole read
                        continue;
                    }
                    items[i] = read(c, prefs, um, info, info.getUser());
                    if (items[i] != null) { early.add(items[i]); firstRows.add(row(items[i])); }
                }
                Map<String, Item> found = new HashMap<>();
                for (Item it : early) found.putIfAbsent(it.key, it);
                try {
                    warm.accept(found::get);
                } catch (RuntimeException e) { // the first draw goes on: the icons are made when the rows are bound
                    Log.w("Ganimede", "favourites not warmed", e);
                }
                ui.post(() -> {
                    if (mine != loads) return; // a newer load is on its way
                    index(early); // only find() knows them: the list, letters and suggestions wait for the whole read
                    firstRead = true;
                    drawn.run();
                    // what the person waits for from the tap that started the process; the time is the phone's to measure
                    Log.i("Ganimede", "favourites drawn in " + (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()) + " ms (" + early.size() + " apps)");
                });
            }
            List<Item> out = new ArrayList<>();
            List<String> read = new ArrayList<>();
            for (int i = 0; i < infos.size(); i++) {
                Item it = items[i] != null ? items[i] : read(c, prefs, um, infos.get(i), infos.get(i).getUser());
                if (it != null) { out.add(it); read.add(row(it)); }
            }
            long t2 = SystemClock.elapsedRealtime();
            Runnable done = firstRows != null && AppList.sameFor(firstRows, read, firstKeys) ? listed : drawn;
            publish(mine, readFor, out, read, done, " in " + (t2 - t0) + " ms (pack " + (t1 - t0) + ", apps " + (t2 - t1) + ")");
            // Only search needs the shortcut index: the home's icons don't wait for it.
            try { Sunflower.reindex(c); } catch (RuntimeException e) { /* fewer results */ }
            Log.i("Ganimede", "shortcuts indexed in " + (SystemClock.elapsedRealtime() - t2) + " ms");
        }).start();
    }

    /** Something to draw the column from: the first read (the favourites' apps) or the whole list. */
    boolean ready() {
        return firstRead || rows != null;
    }

    /**
     * A package event (issue 220): only these packages, each in its profile, are read again; every other app keeps its
     * Item and its icon. Before the first load lands, while another is on its way or for an icon pack drawn from (the
     * one in use or one an icon was picked from: every icon may change), all apps are read instead ({@code loadAll}).
     */
    void reload(Map<UserHandle, Set<String>> changed, Runnable loadAll, Runnable done) {
        Map<String, ?> settings = prefs.getAll();
        boolean packChanged = false;
        for (Set<String> pkgs : changed.values()) for (String pkg : pkgs) packChanged |= IconSet.packInUse(settings, pkg);
        if (rows == null || landed != loads || packChanged) { loadAll.run(); return; }
        int mine = ++loads;
        List<Item> before = all;
        String readFor = rowsFor;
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
                        ui.post(() -> { if (mine == loads) loadAll.run(); });
                        return;
                    }
                    out = PackageDiff.apply(out, fresh, it -> it.pkg.equals(pkg) && it.info.getUser().equals(user));
                }
            }
            List<String> read = new ArrayList<>();
            for (Item it : out) read.add(row(it));
            long t1 = SystemClock.elapsedRealtime();
            int packages = changed.values().stream().mapToInt(Set::size).sum(); // the count only: package names stay out of the log
            publish(mine, readFor, out, read, done, " in " + (t1 - t0) + " ms (packages " + packages + ")");
            try {
                for (Map.Entry<UserHandle, Set<String>> e : changed.entrySet())
                    for (String pkg : e.getValue()) Sunflower.reindex(c, pkg, e.getKey());
            } catch (RuntimeException e) { /* fewer results */ }
            Log.i("Ganimede", "shortcuts indexed in " + (SystemClock.elapsedRealtime() - t1) + " ms");
        }).start();
    }

    /**
     * Hands a list read off the main thread ({@code read}: its {@link #row}s, for {@code readFor}) over on it, if no newer
     * load started; {@code done} runs only when what the home draws from it changed.
     */
    private void publish(int mine, String readFor, List<Item> out, List<String> read, Runnable done, String took) {
        ui.post(() -> {
            if (mine != loads) return; // a newer load is on its way
            landed = mine;
            if (AppList.same(rows, read)) { // a package event that changed nothing drawn: the home, and a press on it, stay
                Log.i("Ganimede", "apps unchanged " + out.size());
                return;
            }
            rows = read;
            rowsFor = readFor;
            all = out;
            index(out);
            shortcutIcons.clear();
            // the e2e suite waits on "apps loaded" (12-folders-b)
            Log.i("Ganimede", "apps loaded " + out.size() + took);
            done.run();
        });
    }

    /** The pack, "Category icons", language or density differ from those the latest load was started for. */
    boolean staleFor(SharedPreferences p) {
        return !listFor(p).equals(loadedFor);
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

    /** An installed package's own name (a system notification's app, the player's: issue 252 D9); not installed: the package. */
    static String appName(Context c, String pkg) {
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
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
        return live.getInt("use:" + it.key, 0);
    }

    Set<String> hidden() {
        return prefs.getStringSet("hidden", Set.of());
    }

    /** Apps not hidden, A to Z by section letter; with smart sorting the most used first within each letter. */
    List<Item> visible() {
        return visible(all, prefs, live);
    }

    /** The same for any list of apps (the Settings preview has its own); the launch counts are in {@code live}. */
    static List<Item> visible(List<Item> all, SharedPreferences p, SharedPreferences live) {
        Set<String> hidden = p.getStringSet("hidden", Set.of());
        List<Item> shown = new ArrayList<>();
        for (Item it : all) if (!hidden.contains(it.key)) shown.add(it);
        return Search.order(shown, it -> label(p, it), it -> live.getInt("use:" + it.key, 0), p.getBoolean("smart_sort", false));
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
