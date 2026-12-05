package org.ganimede.launcher;

import org.ganimede.launcher.core.Blur;
import org.ganimede.launcher.core.ClockText;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.HomeRefresh;
import org.ganimede.launcher.core.Bricks;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Typeface;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

import java.util.function.BooleanSupplier;

/** Applies home-screen appearance and keeps independently positioned parts in bounds. */
final class HomeLook {
    private final Activity activity;
    private final SharedPreferences prefs;
    private final Ui ui;
    private final AppList list;
    private final QuickButton fab;
    private final HomeScreen screen;
    private final BooleanSupplier listMode;

    HomeLook(Activity activity, SharedPreferences prefs, Ui ui,
             AppList list, QuickButton fab, HomeScreen screen, BooleanSupplier listMode) {
        this.activity = activity;
        this.prefs = prefs;
        this.ui = ui;
        this.list = list;
        this.fab = fab;
        this.screen = screen;
        this.listMode = listMode;
    }

    void apply() {
        ui.read();
        int fg = ui.fg;
        screen.clock.look(prefs.getString("clock_style", "overlap"), Prefs.clock24(activity, prefs), fg, ui.accent, ui.face);
        screen.clock.locale = T.locale(activity);
        android.util.Log.i("Ganimede", "clock built 24h=" + screen.clock.h24); // the e2e suite waits on it (19-clock-b)
        screen.clock.scale = ClockText.scale(screen.home.size(Bricks.find("clock")));
        screen.clock.setContentDescription(ui.tr("Clock, tap for alarms"));
        screen.clock.requestLayout();
        screen.clock.invalidate();
        screen.line.look(prefs, fg, ui.face, ui.light());
        screen.events.look(prefs, fg, Typeface.create(ui.face, Typeface.NORMAL), ui.light(), ui.systemDark());
        list.search.setTextColor(fg);
        list.search.setTypeface(ui.face);
        list.search.setHint(ui.tr("Search apps, contacts, shortcuts…")); // follows a language change at once
        list.search.setHintTextColor(Colors.alpha(fg, 0xAA));
        screen.alpha.accent = ui.accent;
        screen.alpha.haptics = ui.haptics();
        int tint = prefs.getInt("alpha_tint", 0);
        screen.alpha.setFace(Typeface.create(ui.face, Typeface.BOLD));
        screen.alpha.color = tint == 0 ? fg : tint;
        screen.alpha.sizeSp = screen.home.size(Bricks.find("alpha"));
        screen.alpha.requestLayout();
        screen.alpha.invalidate();
        // Left-hand use: the whole screen mirrored (alphabet on the left, everything aligned right).
        screen.root.setLayoutDirection(Ui.handDirection(prefs, screen.root.getContext()));
        screen.line.setVisibility(View.VISIBLE);
        screen.clock.setVisibility(View.VISIBLE);
        screen.favScroll.setVisibility(View.VISIBLE);
        screen.home.requestLayout(); // every part to its box (MagnetFrame)
        list.pane.setPaddingRelative(ui.dp(Gestures.ALPHABET_ZONE_DP), ui.dp(16),
                ui.dp(Gestures.ALPHABET_ZONE_DP + 6), 0);
        fab.style(!listMode.getAsBoolean());
        mode();
        int orientation = prefs.getBoolean("rotate", false)
                ? ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        if (HomeRefresh.changed(orientationSet, orientation)) activity.setRequestedOrientation(orientationSet = orientation);
    }

    /** The orientation requested in this activity; null until requested once. */
    private Integer orientationSet;

    /** What differs between the Home and the app list: the alphabet's letters, the Ganimede button, the veil, the blur; and the status bar. */
    void mode() {
        boolean inList = listMode.getAsBoolean();
        // Outside search it also catches touches when the Home letters are hidden.
        screen.alpha.setVisibility(inList && list.searching ? View.GONE : View.VISIBLE);
        screen.alpha.showLetters = inList || prefs.getBoolean("alpha_home", true);
        screen.alpha.invalidate();
        fab.show(!inList);
        veil();
        blur();
        statusBar();
    }

    /** The status bar as "hide_status_bar" says, asked for only when it shows otherwise (a swipe from the top reveals it). */
    private void statusBar() {
        if (Build.VERSION.SDK_INT < 30 || activity.getWindow().getInsetsController() == null) return;
        boolean hide = prefs.getBoolean("hide_status_bar", false);
        WindowInsets now = activity.getWindow().getDecorView().getRootWindowInsets();
        if (!HomeRefresh.changed(now == null ? null : !now.isVisible(WindowInsets.Type.statusBars()), hide)) return;
        if (hide) activity.getWindow().getInsetsController().hide(WindowInsets.Type.statusBars());
        else activity.getWindow().getInsetsController().show(WindowInsets.Type.statusBars());
    }

    /** The veil over the wallpaper: the Home's ("dim_home") or the A-Z list's ("dim"), a cold start's too. */
    private void veil() {
        screen.root.setBackgroundColor(Colors.homeVeil(listMode.getAsBoolean(), prefs.getInt("dim", 60), prefs.getInt("dim_home", 0), !ui.light()));
    }

    /** The wallpaper's blur behind this window: the Home's, or in the app list the blur strength when the blur is on. */
    private void blur() {
        int sdk = Build.VERSION.SDK_INT, wallpaper = prefs.getInt("blur_home", 0);
        WindowBlur.behind(activity.getWindow(), listMode.getAsBoolean()
                ? Blur.list(sdk, wallpaper, prefs.getBoolean("blur_on", false), prefs.getInt("blur", 50)) : Blur.home(sdk, wallpaper));
    }

}
