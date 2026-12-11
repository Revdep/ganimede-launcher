package org.ganimede.launcher;

import org.ganimede.launcher.core.AppPrefs;
import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Entry;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.HomeRefresh;
import org.ganimede.launcher.core.IconSet;
import org.ganimede.launcher.core.Morph;
import org.ganimede.launcher.core.Preferences;
import org.ganimede.launcher.core.Search;
import org.ganimede.launcher.core.SettingsOpen;
import org.ganimede.launcher.core.Wave;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.view.AttachedSurfaceControl;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.animation.AnimationUtils;
import android.window.OnBackInvokedDispatcher;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The home screen: clock, date, weather, next event, media player, favourites with pop-up folders, the quick button,
 * the widget panel, and the A–Z list with smart search. It builds the
 * screen and wires the parts together; each part lives in its own class.
 */
public class MainActivity extends Activity implements Actions.Home {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private IconPicker icons;
    private LauncherApps launcherApps;
    private Ui ui;
    private Layout layout;
    private Apps apps;
    private Launcher launcher;
    private Notices notices;
    private Landing landing;
    private Entries entries;
    private Widgets widgets;
    private WidgetPanel widgetPanel;
    private DragDrop drag;
    private Folders folders;
    private Menus menus;
    private MediaRows media;
    private AppList list;
    private QuickButton fab;
    private HomeScreen screen;
    private HomeLook look;

    private FrameLayout root;
    boolean listMode;
    private ViewTreeObserver.OnPreDrawListener jump; // the last letter's list jump, maybe still waiting for the list's layout
    private boolean started, notificationsStale, isResumed, focusLost;
    private long lastEnter;
    /** Why the Home shows, when known before onResume: a cold start, or a new intent between a pause and a resume. */
    private Morph.ReturnSource returning;
    /** How many of the column's rows are the favourites: the suggestions and the hint come after them (refreshList). */
    private int favRows;
    private MotionEvent alphabetEdgeDown;
    private boolean alphabetEdgeDragging;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (!Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) { updateClock(); return; }
            battery = Outlook.battery(i);
            updateDate(); // the time didn't move: only the line under the clock, set only if its text changed
        }
    };
    /** The battery charge shown, from BATTERY_CHANGED's extras (0: hidden or not reported). */
    private int battery;
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { resetHome(null); }
    };
    /** Settings written so far, and how many (and which dark/light mode and clock format) the screen was last built for: onResume rebuilds only if they differ. */
    private Sheets sheets;
    private int prefChanges, builtAtChanges = -1, builtAtUiMode = -1;
    private boolean builtAt24;
    /** An app was opened with smart sort or suggestions on: the list reorders itself when shown, the suggestions are checked at the next return. */
    private boolean usesMoved;
    /** Hears both files (Prefs.live: counts and weather); the switches are read from the settings file. */
    private final SharedPreferences.OnSharedPreferenceChangeListener prefWatch = (file, key) -> {
        boolean smartSort = prefs.getBoolean("smart_sort", false), suggest = prefs.getBoolean("suggest", false);
        if (Preferences.rebuildsHome(key, smartSort, suggest)) prefChanges++;
        else if (Preferences.reordersList(key, smartSort, suggest)) usesMoved = true;
        if (WeatherStore.KEY.equals(key)) handler.post(this::updateWeather);
        else if (key != null && (key.startsWith("fab") || key.startsWith("m_fab"))) handler.post(() -> fab.style(!listMode)); // live size, position, import or restore
    };
    private final LauncherApps.Callback appsChanged = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { IconPacks.forget(p); forgetApp(p, u); loadAppsSoon(p, u); }
        @Override public void onPackageAdded(String p, UserHandle u) { IconPacks.forget(p); loadAppsSoon(p, u); }
        @Override public void onPackageChanged(String p, UserHandle u) { IconPacks.forget(p); loadAppsSoon(p, u); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { for (String s : p) IconPacks.forget(s); loadAppsSoon(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { for (String s : p) IconPacks.forget(s); loadAppsSoon(); }
        @Override public void onPackagesSuspended(String[] p, UserHandle u) { loadAppsSoon(); }
        @Override public void onPackagesUnsuspended(String[] p, UserHandle u) { loadAppsSoon(); }
    };
    /** An app gone for good: its use count and name are not kept (an update, which also reports a removal, leaves the package installed). */
    private void forgetApp(String pkg, UserHandle u) {
        if (!u.equals(android.os.Process.myUserHandle())) return;
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return;
        } catch (android.content.pm.PackageManager.NameNotFoundException gone) {
            // uninstalled
        }
        for (SharedPreferences file : new SharedPreferences[]{ui.prefs, Prefs.live(this)}) { // names and icons; launch counts
            Map<String, ?> all = file.getAll();
            SharedPreferences.Editor e = file.edit();
            for (String k : AppPrefs.of(all.keySet(), pkg)) e.remove(k);
            for (String k : IconSet.pickedKeysOf(all, pkg)) e.remove(k); // else the 4 MB set stays needed, and in the backup
            e.apply();
        }
    }

    /** A work profile paused, resumed or unlocked: its apps leave or come back. */
    private final BroadcastReceiver profiles = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { loadAppsSoon(); }
    };
    /** The packages (by profile) events named since the last reload, or every app (several at once, a profile). */
    private final Map<UserHandle, Set<String>> changedSoon = new HashMap<>();
    private boolean loadAllSoon;
    private final Runnable loadSoon = () -> {
        if (loadAllSoon || changedSoon.isEmpty()) { loadApps(); return; }
        Map<UserHandle, Set<String>> changed = new HashMap<>(changedSoon);
        changedSoon.clear();
        apps.reload(changed, this::loadApps, this::refreshAll);
    };
    /** Notifications changed (NotifService already throttles): off screen the home only notes it must refresh. */
    private final Runnable notified = () -> {
        if (started) refreshNotifications(); else notificationsStale = true;
    };

    /** An update touches several packages at once: one reload after the last event, not a thread per event. */
    private void loadAppsSoon() {
        loadAllSoon = true;
        handler.removeCallbacks(loadSoon);
        handler.postDelayed(loadSoon, 250);
    }

    /** The same for one package in one profile: only its apps are read again (Apps.reload). */
    private void loadAppsSoon(String pkg, UserHandle user) {
        changedSoon.computeIfAbsent(user, u -> new HashSet<>()).add(pkg);
        handler.removeCallbacks(loadSoon);
        handler.postDelayed(loadSoon, 250);
    }

    private void loadApps() {
        handler.removeCallbacks(loadSoon); // every app is read: what was waiting is in it
        changedSoon.clear();
        loadAllSoon = false;
        List<String> favs = layout.favourites();
        Map<String, List<String>> inFolders = new HashMap<>();
        for (String k : favs) if (Entry.kind(k) == Entry.Kind.FOLDER) inFolders.put(Entry.folderId(k), layout.folderApps(Entry.folderId(k)));
        apps.load(Favourites.phaseOneKeys(favs, inFolders), entries::warm, this::refreshAll, this::refreshList);
    }

    // ---------------------------------------------------------------- Actions.Home

    @Override public void showFolder(String id) { folders.show(id, null); }
    @Override public void showNotifications() { notices.show(null); }
    @Override public void showAgenda() { screen.outlook.showAgenda(); }
    @Override public void showForecast() { screen.outlook.showForecast(); }
    @Override public void showWidgets() { widgetPanel.show(); }
    @Override public void restyle() { refreshAll(); }

    // ---------------------------------------------------------------- building the screen

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Prefs.of(this);
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        launcherApps = getSystemService(LauncherApps.class);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        // The parts, each given what it works with; the ones made later are reached through lambdas.
        ui = new Ui(this, prefs);
        ui.read();
        layout = new Layout(this, prefs);
        apps = new Apps(this, prefs, handler);
        returning = Morph.atCreate(apps.ready()); // recreated with the process's list ready: no rise, told at onResume
        sheets = new Sheets(ui);
        root = new FrameLayout(this) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                // The Home beneath consumes empty-space touches, so its sibling's target goes first.
                if (fab != null && fab.view.isShown() && getTouchDelegate() != null && getTouchDelegate().onTouchEvent(event)) return true;
                return super.dispatchTouchEvent(event);
            }
        };
        landing = new Landing(this, layout, handler);
        launcher = new Launcher(ui, apps, launcherApps, landing);
        notices = new Notices(ui, apps, root, launcher::launch);
        entries = new Entries(ui, apps, layout, launcher, notices, (id, from) -> folders.show(id, from), e -> menus.forEntry(e));
        widgets = new Widgets(this, ui, layout, handler, this::refreshAll);
        icons = new IconPicker(ui, sheets, handler, entries::name, this::refreshAll, this::loadApps);
        drag = new DragDrop(ui, sheets, layout, apps, launcher, notices, handler, e -> menus.forFavourite(e),
                this::refreshAll);
        folders = new Folders(ui, sheets, layout, apps, entries, widgets, icons, this::refreshAll,
                (entry, folder) -> menus.forEntry(entry, folder));
        widgets.room(folders::roomFor);
        menus = new Menus(ui, sheets, layout, apps, launcher, launcherApps, folders, icons, notices, this::refreshAll, () -> listMode);
        media = new MediaRows(ui, apps, launcher, handler);
        list = new AppList(ui, apps, layout, entries, launcher, handler, () -> listMode,
                () -> { clearAlphabetEdgeDrag(); screen.alpha.setVisibility(View.GONE); });
        fab = new QuickButton(ui, handler, this);
        widgetPanel = new WidgetPanel(ui, layout, widgets, fab, folders::moveOut);
        screen = new HomeScreen(this, prefs, handler, ui, menus, media, list, fab, drag, root);
        View content = screen.build();
        look = new HomeLook(this, prefs, ui, list, fab, screen, () -> listMode);
        setContentView(content);
        if (returning == Morph.ReturnSource.COLD_START) holdFirstFrame(content);
        veil(); // recreated while Settings are on screen ("Don't keep activities", a font or display size change)
        WindowBlur.follow(getWindow(), null); // the saved blur back on the Home when the system allows it again (issue 203)
        launcherApps.registerCallback(appsChanged, handler);
        IconPacks.forget(null); // apps came or went unheard while no Home listened: the icon packs are listed again
        IntentFilter pf = new IntentFilter(Intent.ACTION_MANAGED_PROFILE_AVAILABLE);
        pf.addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        pf.addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED);
        register(profiles, pf);
        // Keep listening while another app is in front: only this Home's state is reset.
        register(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        prefs.registerOnSharedPreferenceChangeListener(prefWatch);
        Prefs.live(this).registerOnSharedPreferenceChangeListener(prefWatch);
        media.register();
        NotifService.listener = notified;
        loadApps();
        // Only a configuration rebuild keeps transient UI, captured after any screen-off reset.
        Bundle kept = (Bundle) getLastNonConfigurationInstance();
        if (kept != null && kept.getBoolean("list")) {
            list.search.setText(kept.getString("query", ""));
            list.searching = kept.getBoolean("searching");
            showList(false);
        }
        widgetPanel.restoreState(kept);
        // First run: the setup wizard (it marks itself done at its end, or when the defaults are chosen).
        if (!prefs.getBoolean("onboarded", false))
            startActivity(new Intent(this, SettingsActivity.class).putExtra("wizard", true));
    }

    /**
     * A new process (issue 265): Android shows the old Home's snapshot until this window's first frame, then fades it into that
     * frame. The frame waits for what is read off the main thread (the favourites, the whole list for the letters, suggestions
     * and hint, the events), at most Morph.READ_HOLD_MS, as Launcher3 holds its drawing until its first bind: nothing the
     * snapshot showed vanishes and comes back.
     */
    private void holdFirstFrame(View content) {
        long since = SystemClock.uptimeMillis();
        content.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                boolean read = apps.listed() && screen.events.read();
                if (!Morph.firstFrame(read, SystemClock.uptimeMillis() - since)) return false;
                content.getViewTreeObserver().removeOnPreDrawListener(this);
                // what the person waits for from the tap that started the process; the time is the phone's to measure
                android.util.Log.i("Ganimede", "first frame drawn in " + (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())
                        + " ms" + (read ? "" : ", reads still out at the cap"));
                return true;
            }
        });
    }

    @Override
    public Object onRetainNonConfigurationInstance() {
        Bundle kept = new Bundle();
        kept.putBoolean("list", listMode);
        kept.putString("query", list.search.getText().toString());
        kept.putBoolean("searching", list.searching);
        widgetPanel.saveState(kept);
        return kept;
    }

    @Override
    protected void onDestroy() {
        clearAlphabetEdgeDrag();
        widgetPanel.destroy();
        icons.close();
        launcherApps.unregisterCallback(appsChanged);
        unregister(profiles);
        unregister(screenOff);
        prefs.unregisterOnSharedPreferenceChangeListener(prefWatch);
        Prefs.live(this).unregisterOnSharedPreferenceChangeListener(prefWatch);
        media.unregister();
        if (NotifService.listener == notified) NotifService.listener = null; // a newer home may have taken it already
        handler.removeCallbacksAndMessages(null); // queued refreshes, reloads and timeouts die with this screen
        super.onDestroy();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Icons.trim(level);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (!Ui.notifAllowed(this)) VoicePlayer.sweep(this, null, 0); // access was switched off while the home wasn't running
        if (notificationsStale) { notificationsStale = false; refreshNotifications(); }
        widgets.start();
    }

    /** Issue 256: the Home's content waits, invisible, for its window to be on screen (veil, reveal). */
    private boolean veiled;
    /** Veiled and brought back by the Home key or gesture (a HOME intent): Android's open crossfade, not Back's close one. */
    private boolean veiledByHome;
    private final Runnable reveal = this::reveal;

    @Override
    protected void onRestart() {
        super.onRestart();
        veil();
    }

    /**
     * Issue 256: back from Ganimede's Settings (a task of their own, see-through over the wallpaper) Android can show this
     * window whole under them before its crossfade starts. Coming back from them, the Home's content, veil included,
     * stays invisible until the window is on screen, then fades in with that crossfade; from any other app it is as before.
     */
    private void veil() {
        veiled = Morph.homeStartsHidden(SettingsActivity.onScreen, Anim.on());
        veiledByHome = false;
        root.animate().cancel();
        root.setAlpha(veiled ? 0 : 1);
        if (!veiled) return;
        handler.postDelayed(reveal, Morph.REVEAL_LATEST_MS); // never left hidden, whatever Android does
        if (Build.VERSION.SDK_INT >= 33) revealOnScreen(); // before: at onResume
    }

    /**
     * The next frame carries an empty transaction, which Android commits as it shows this window (API 36: within a frame or
     * two); then the content fades in. Put on in that frame's pre-draw: a stopped window has no renderer yet, and
     * applyTransactionOnDraw would apply it at once.
     */
    @TargetApi(33) @SuppressLint("UseRequiresApi") // AttachedSurfaceControl is Android 13; RequiresApi is AndroidX, kept out
    private void revealOnScreen() {
        View decor = getWindow().getDecorView();
        decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                decor.getViewTreeObserver().removeOnPreDrawListener(this);
                AttachedSurfaceControl surface = getWindow().getRootSurfaceControl();
                if (veiled && surface != null) {
                    SurfaceControl.Transaction shown = new SurfaceControl.Transaction();
                    shown.addTransactionCommittedListener(getMainExecutor(), MainActivity.this::reveal);
                    surface.applyTransactionOnDraw(shown);
                }
                return true;
            }
        });
    }

    @Override
    public void onEnterAnimationComplete() {
        super.onEnterAnimationComplete();
        reveal();
    }

    /**
     * The content fades in with the crossfade Android runs under it, its curve and length: Back closes Settings over the Home
     * (wallpaper_intra_close_enter, accelerate_cubic), the Home key and gesture open the Home over them
     * (wallpaper_intra_open_enter, decelerate_cubic); both 280 ms.
     */
    private void reveal() {
        if (!veiled) return;
        veiled = false;
        handler.removeCallbacks(reveal);
        int curve = veiledByHome ? android.R.interpolator.decelerate_cubic : android.R.interpolator.accelerate_cubic;
        root.animate().alpha(1).setDuration(Morph.SETTINGS_RETURN_MS)
                .setInterpolator(AnimationUtils.loadInterpolator(this, curve)).withLayer().start();
    }

    @Override
    protected void onStop() {
        started = false;
        // an app opened from the list covers the Home now: the Home again under it, never while it is still in sight (issue 261)
        if (listMode && launcher.launched()) showHome();
        root.setVisibility(View.VISIBLE); // hidden for Settings' return (onResume): whole again behind them
        widgets.stop();
        super.onStop();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Hidden for Settings' return (onResume) but never covered by them (free-form windows, split screen: no onStop): whole
        // again once the Home window is focused after Settings took the focus from it.
        if (hasFocus && focusLost) root.setVisibility(View.VISIBLE);
        focusLost = !hasFocus;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { ui.touchX = e.getRawX(); ui.touchY = e.getRawY(); ui.touchHasGesture = false; }
        if (dispatchOppositeAlphabetEdge(e)) return true;
        if (screen.gestures.onTouchEvent(e)) {
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    /** Lets the row under the new edge keep taps and sideways swipes, taking only a clearly vertical alphabet drag. */
    private boolean dispatchOppositeAlphabetEdge(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            clearAlphabetEdgeDrag();
            // a drag that starts on the button (a legal place in the band, issue 229) is the button's
            if (screen.alpha.isShown() && inOppositeAlphabetEdgeGap(e.getRawX()) && !fab.takes(e.getRawX(), e.getRawY()))
                alphabetEdgeDown = MotionEvent.obtain(e);
            return false;
        }
        if (alphabetEdgeDown == null) return false;
        if (!alphabetEdgeDragging && action == MotionEvent.ACTION_MOVE) {
            float dx = e.getRawX() - alphabetEdgeDown.getRawX();
            float dy = e.getRawY() - alphabetEdgeDown.getRawY();
            float slop = ui.slop();
            int drag = Gestures.edgeDrag(dx, dy, slop);
            if (drag == 1) { clearAlphabetEdgeDrag(); return false; }
            if (drag == 2) {
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                screen.alpha.oppositeEdgeDrag = true;
                super.dispatchTouchEvent(alphabetEdgeDown);
                alphabetEdgeDragging = true;
            }
        }
        if (alphabetEdgeDragging) {
            super.dispatchTouchEvent(e);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) clearAlphabetEdgeDrag();
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) clearAlphabetEdgeDrag();
        return false;
    }

    /** The opposite alphabet gesture owns a fixed strip at the window edge. */
    boolean inOppositeAlphabetEdgeGap(float rawX) {
        View window = getWindow().getDecorView();
        Rect bounds = new Rect();
        return window.getGlobalVisibleRect(bounds) && Gestures.inOppositeEdgeGap(rawX - bounds.left, bounds.width(),
                getResources().getDisplayMetrics().density,
                screen.alpha.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
    }

    private void clearAlphabetEdgeDrag() {
        if (alphabetEdgeDown != null) alphabetEdgeDown.recycle();
        alphabetEdgeDown = null;
        alphabetEdgeDragging = false;
        if (screen != null && screen.alpha != null) screen.alpha.oppositeEdgeDrag = false;
    }

    /** The system's day/night changed (the manifest handles uiMode): open menus and the folder pop-up follow at once, other pop-ups close. */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        if (builtAtUiMode != config.uiMode) { // the interface is drawn in the palette of the theme it was built for; a rotation keeps dialogs as they are
            Motion.dismissThemed();
            sheets.reshow();
            refreshAll();
        } else {
            folders.reshowIfChanged();
            widgetPanel.refreshIfOpen();
        }
    }

    private void applyLook() { look.apply(); }

    // ---------------------------------------------------------------- refreshing

    private void refreshAll() {
        if (isDestroyed()) return; // a background job finishing after the screen closed
        builtAtChanges = prefChanges;
        builtAtUiMode = getResources().getConfiguration().uiMode;
        builtAt24 = Prefs.clock24(this, prefs);
        applyLook();
        screen.home.rebuilt();
        folders.reshowIfChanged();
        landing.clear();
        screen.favBox.removeAllViews();
        List<String> favs = layout.favourites();
        Set<String> hidden = apps.hidden();
        // A new process draws no column before Apps.load's first read: without its apps it would come in by halves.
        if (apps.ready()) for (int i : Favourites.positions(favs, hidden, entries::exists)) { // i: the place in the saved list, which drops index
            String key = favs.get(i);
            View r;
            if (key.startsWith("f:")) r = entries.folderRow(key.substring(2), true);
            else if (key.startsWith("s:")) r = entries.shortcutRow(key);
            else r = entries.favouriteRow(apps.find(key));
            drag.favourite(r, key, i);
            landing.track(key, r);
            screen.favBox.addView(r);
        }
        favRows = screen.favBox.getChildCount();
        refreshList();
        widgetPanel.refreshIfOpen();
    }

    /**
     * What reads the whole app list, not the favourites' rows: the suggestions and the hint under them, the letters, the
     * player (its app may be any), the A-Z list. Alone when Apps.load's whole read changed none of the rows its first drew.
     */
    private void refreshList() {
        if (isDestroyed()) return;
        list.clearCache(); // labels, icons or notifications may have changed
        media.restyle(); // the player and music rows: their size, colours, font and apps are not in their signatures
        int tail = Math.min(favRows, screen.favBox.getChildCount()); // a drag may have taken a row out since
        screen.favBox.removeViews(tail, screen.favBox.getChildCount() - tail);
        List<String> favs = layout.favourites();
        List<Item> visible = apps.visible();
        suggested = suggestions(visible, favs);
        for (String key : suggested) {
            View r = entries.appRow(apps.find(key), true);
            r.setAlpha(0.6f);
            screen.favBox.addView(r);
        }
        if (Favourites.showHint(screen.favBox.getChildCount(), !apps.isEmpty())) {
            android.util.Log.i("Ganimede", "fav hint shown"); // the e2e checks it never comes before "apps loaded"
            TextView hint = ui.text(15, false);
            hint.setId(R.id.home_hint);
            hint.setText(ui.tr("Long-press an app in the list to add it here."));
            hint.setAlpha(0.8f);
            screen.favBox.addView(hint);
        }
        screen.home.letters(Search.sections(visible.stream().map(apps::label).collect(java.util.stream.Collectors.toList())), !apps.isEmpty());
        refreshLive();
        list.rebuild();
    }

    /** The suggestions shown under the favourites: none unless switched on. */
    private List<String> suggested = List.of();

    private List<String> suggestions(List<Item> visible, List<String> favs) {
        if (!prefs.getBoolean("suggest", false)) return List.of();
        List<String> visibleKeys = visible.stream().map(it -> it.key).collect(java.util.stream.Collectors.toList());
        return Favourites.suggested(visibleKeys, favs, prefs.getStringSet("unsuggested", Set.of()), k -> apps.uses(apps.find(k)));
    }

    /** What changes with time alone: the player, the next event, the clock and date. */
    private void refreshLive() {
        media.updateMedia();
        media.updateMusic();
        screen.outlook.updateEvent();
        updateClock();
    }

    private void refreshNotifications() {
        if (isDestroyed()) return;
        entries.refreshNotifications();
        notices.renew();
    }

    private void updateClock() {
        screen.clock.tick();
        updateDate();
    }

    private void updateDate() {
        screen.line.updateDate(prefs, screen.clock.drawsDate(), battery);
    }

    private void updateWeather() {
        screen.line.updateWeather(prefs);
        updateClock();
    }

    // ---------------------------------------------------------------- home vs list

    void onLetter(String l) {
        dropJump(); // a jump still waiting for the layout is an older letter: the newest letter wins
        if (listMode && list.searching) return;
        if (AlphabetView.STAR.equals(l)) {
            showHome();
            return;
        }
        if (!listMode) showList(false);
        int i = list.indexOf(l);
        if (i < 0) return;
        // i is the letter's header, an app row follows it: that row's top goes to 20% of the display, once the list is laid out.
        Runnable go = () -> {
            int[] at = new int[2];
            list.list.getLocationOnScreen(at);
            list.list.setSelectionFromTop(i + 1, Wave.listOffset(displayHeight(), at[1] + list.list.getPaddingTop()));
        };
        if (!list.list.isLayoutRequested()) { go.run(); return; }
        // Laid out, not drawn yet: that frame is dropped and laid out again at the letter, so the list's first frame is there (issue 259).
        jump = () -> {
            dropJump();
            go.run();
            return false;
        };
        list.list.getViewTreeObserver().addOnPreDrawListener(jump);
    }

    private void dropJump() {
        if (jump != null) list.list.getViewTreeObserver().removeOnPreDrawListener(jump);
        jump = null;
    }

    @SuppressWarnings("deprecation") // getRealSize is the API 26-29 way to the display size
    private int displayHeight() {
        if (Build.VERSION.SDK_INT >= 30) return getWindowManager().getMaximumWindowMetrics().getBounds().height();
        Point size = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(size);
        return size.y;
    }

    @Override
    public void showList(boolean typing) {
        listMode = true;
        screen.home.setVisibility(View.GONE);
        if (typing) list.startSearch(); else list.rebuild();
        look.mode();
        list.pane.setVisibility(View.VISIBLE);
        if (typing) {
            list.search.requestFocus();
            getSystemService(InputMethodManager.class).showSoftInput(list.search, InputMethodManager.SHOW_IMPLICIT);
        } else {
            list.pane.requestFocus(); // browsing: no keyboard until the search field is tapped
            list.list.setSelection(0);
        }
    }

    void showHome() {
        showHome(Morph.ReturnSource.LIST_TO_HOME);
    }

    /** The Home again; from: why (null: the screen went off, nothing moves). */
    private void showHome(Morph.ReturnSource from) {
        listMode = false;
        boolean searching = list.searching;
        if (HomeRefresh.changed(list.search.getText().toString(), "")) list.search.setText(""); // else no refilter of the list
        list.searching = false;
        if (HomeRefresh.hidesKeyboard(keyboardShown(), list.search.hasFocus(), searching))
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(list.search.getWindowToken(), 0);
        list.pane.setVisibility(View.GONE);
        screen.home.setVisibility(View.VISIBLE);
        // A setting, the theme or the clock format moved: the whole look; otherwise only what differs from the list.
        if (needsLook()) applyLook();
        else look.mode();
        if (isResumed && Morph.rowsEnter(from) && !launcher.takeLaunched()) enterAnim(); // not while an app just opened from here is still coming up
    }

    /** Whether the keyboard is up (before Android 11 it can't be told cheaply: assumed up). */
    private boolean keyboardShown() {
        if (Build.VERSION.SDK_INT < 30) return true;
        WindowInsets insets = root.getRootWindowInsets();
        return insets == null || insets.isVisible(WindowInsets.Type.ime());
    }

    /** Whether something the look is built from changed since the screen was last built. */
    private boolean needsLook() {
        return HomeRefresh.needsLook(builtAtChanges, prefChanges, builtAtUiMode, getResources().getConfiguration().uiMode,
                builtAt24, Prefs.clock24(this, prefs));
    }

    private void resetHome(Morph.ReturnSource from) {
        Motion.dismissAll(from, from == null ? this : null); // the screen off: only this Home's
        showHome(from);
    }

    /**
     * The favourites glide up quickly, on the GPU (Morph.rowsEnter says when). Never back from an app: Android's own
     * close animation is the only motion there (a second movement after it only stutters).
     */
    private void enterAnim() {
        long now = SystemClock.uptimeMillis();
        if (listMode || now - lastEnter < 500 || !Anim.on()) return;
        lastEnter = now;
        for (int i = 0; i < screen.favBox.getChildCount(); i++) {
            Anim.enter(screen.favBox.getChildAt(i), 0, ui.dp(16), Morph.stagger(i));
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Launcher3's test: this Home was showing, not brought to the front from behind an app.
        boolean inHome = (isResumed || hasWindowFocus()) && (i.getFlags() & Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0;
        Morph.ReturnSource from = inHome ? Morph.ReturnSource.HOME_IN_HOME : Morph.ReturnSource.HOME_KEY_FROM_APP;
        if (i.hasCategory(Intent.CATEGORY_HOME)) resetHome(from);
        else showHome(from);
        if (veiled && i.hasCategory(Intent.CATEGORY_HOME)) veiledByHome = true; // reveal: Android's open crossfade
        if (!isResumed) returning = from; // before Android 10 a resumed activity is paused for its new intent: onResume plays it
        landing.answer(i);
    }

    /** Back before Android 13 (from 13 the callback below gets it, with the system's predictive back). */
    @Override
    public void onBackPressed() {
        back();
    }

    private void back() {
        if (listMode) showHome();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        // A hardware keyboard: start typing anywhere to search.
        if (!listMode && e.isPrintingKey()) {
            showList(true);
            return list.search.dispatchKeyEvent(e);
        }
        return super.onKeyDown(code, e);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == Widgets.REQ_RECONFIGURE) widgetPanel.refreshIfOpen(); // OK and Cancel keep the same bound id.
        else widgets.onResult(req, res);
    }

    /** Request code of the notification permission asked for when a break reminder is switched on. */
    static final int BREAK_PERMISSION = 7;

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        if (req == BREAK_PERMISSION && res.length > 0 && res[0] != android.content.pm.PackageManager.PERMISSION_GRANTED)
            ui.toast(ui.tr("Break reminders need the notification permission"));
        else screen.outlook.onPermissionResult(req);
    }

    void quickLock() {
        if (!prefs.getBoolean("quick_lock", false)) return;
        if (ui.haptics()) root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (!LockService.lock()) Ui.explainLock(this, null);
    }

    void expandShade(Gestures.Shade shade) {
        // Quick settings as the "quick_settings" action, through the accessibility service first; notifications as today.
        if (shade != Gestures.Shade.QUICK_SETTINGS || !LockService.global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS))
            Actions.expandStatusBar(this, shade.panel);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT < 33) reveal(); // back from Settings before Android 13 (veil)
        // Becoming the home app makes the role window send Android "home" (issue 263): where SettingsOpen.afterRoleMs is 0,
        // Settings are started again before this Home's first frame (posted: once this resume is done, still ahead of the first
        // traversal), so Android shows the two starts as one change and never this Home; its content stays hidden until Settings
        // cover it (onStop), it gets the focus back after losing it (onWindowFocusChanged), or the next resume.
        boolean backToSettings = prefs.getBoolean("return_to_settings", false);
        root.setVisibility(SettingsOpen.hidesHome(backToSettings, Build.VERSION.SDK_INT) ? View.INVISIBLE : View.VISIBLE);
        if (backToSettings) {
            prefs.edit().remove("return_to_settings").apply();
            handler.postDelayed(ui::settings, SettingsOpen.afterRoleMs(Build.VERSION.SDK_INT));
        }
        folders.moveWaiting(); // a widget waiting for the panel to be turned on in Settings (issue 237)
        BreakReceiver.cancel(this); // back home: no break reminder needed
        IntentFilter f = new IntentFilter();
        for (String action : HomeRefresh.tickActions(prefs.getBoolean("show_battery", false))) f.addAction(action);
        battery = Outlook.battery(register(tick, f)); // the sticky BATTERY_CHANGED, when listened to: the charge without asking the system
        media.resume();
        // The pack or "Category icons" changed (in the settings) since the last load: either one changes what Apps.load makes.
        // A stored key missed a seeded or restored prefs file and loaded twice at every such start.
        if (apps.staleFor(prefs)) loadApps();
        screen.line.updateWeather(prefs); // the clock follows in refreshLive
        // Back from an app: rebuilding everything is for a setting, the system's dark mode or 12/24-hour format or the apps having changed
        // (Apps.load calls refreshAll itself); new open counts that change the suggestions redraw the list; otherwise only what moves with time.
        switch (HomeRefresh.resume(needsLook(), usesMoved, prefs.getBoolean("suggest", false),
                () -> !suggested.equals(suggestions(apps.visible(), layout.favourites())))) {
            case REBUILD -> refreshAll();
            case LIST -> refreshList();
            case LIVE -> refreshLive();
        }
        usesMoved = false;
        isResumed = true;
        boolean launched = launcher.takeLaunched();
        Morph.ReturnSource from = returning != null ? returning : launched ? Morph.ReturnSource.APP_FROM_GANIMEDE : Morph.ReturnSource.HOME_KEY_FROM_APP;
        returning = null;
        if (Morph.rowsEnter(from)) enterAnim();
    }

    /** Registers a receiver; returns the sticky intent its filter matches, if any. */
    private Intent register(BroadcastReceiver r, IntentFilter filter) {
        if (Build.VERSION.SDK_INT >= 33) return registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED);
        return registerReceiver(r, filter);
    }

    /** Unregisters a receiver whose registration may have failed (then there's nothing to undo). */
    private void unregister(BroadcastReceiver r) {
        try {
            unregisterReceiver(r);
        } catch (IllegalArgumentException notRegistered) {
            // nothing to undo
        }
    }

    @Override
    protected void onPause() {
        isResumed = false;
        unregister(tick);
        media.pause();
        notices.pause(); // also covers onDestroy, which always comes after it
        super.onPause();
    }
}
