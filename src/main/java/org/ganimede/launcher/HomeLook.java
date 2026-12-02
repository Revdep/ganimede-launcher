package org.ganimede.launcher;

import org.ganimede.launcher.core.ClockText;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.HomeColumn;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Applies home-screen appearance and keeps independently positioned parts in bounds. */
final class HomeLook {
    private final Activity activity;
    private final SharedPreferences prefs;
    private final Ui ui;
    private final MediaRows media;
    private final AppList list;
    private final QuickButton fab;
    private final HomeScreen screen;
    private final BooleanSupplier listMode;

    HomeLook(Activity activity, SharedPreferences prefs, Ui ui, MediaRows media,
             AppList list, QuickButton fab, HomeScreen screen, BooleanSupplier listMode) {
        this.activity = activity;
        this.prefs = prefs;
        this.ui = ui;
        this.media = media;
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
        screen.clock.scale = ClockText.scale(prefs.getInt("list_clock_size", 100));
        Prefs.placeClock(prefs, screen.clock, activity.getResources());
        screen.clock.setContentDescription(ui.tr("Clock, tap for alarms"));
        screen.clock.requestLayout();
        screen.clock.invalidate();
        for (TextView t : new TextView[]{screen.date, screen.weather}) {
            t.setTextColor(fg);
            t.setTextSize(prefs.getInt("line_size", 18));
            t.setTypeface(Typeface.create(ui.face, Typeface.BOLD));
            if (ui.light()) t.setShadowLayer(ui.dp(5), 0, ui.dp(1), 0x66000000); else t.setShadowLayer(0, 0, 0, 0);
        }
        screen.events.look(prefs, fg, Typeface.create(ui.face, Typeface.NORMAL), ui.light(), ui.systemDark());
        list.search.setTextColor(fg);
        list.search.setTypeface(ui.face);
        list.search.setHint(ui.tr("Search apps, contacts, shortcuts…")); // follows a language change at once
        list.search.setHintTextColor(Colors.alpha(fg, 0xAA));
        screen.alpha.accent = ui.accent;
        screen.alpha.haptics = ui.haptics();
        // Outside search it also catches touches when the Home letters are hidden.
        screen.alpha.setVisibility(listMode.getAsBoolean() && list.searching ? View.GONE : View.VISIBLE);
        screen.alpha.showLetters = listMode.getAsBoolean() || prefs.getBoolean("alpha_home", true);
        int tint = prefs.getInt("alpha_tint", 0);
        screen.alpha.setFace(Typeface.create(ui.face, Typeface.BOLD));
        screen.alpha.color = tint == 0 ? fg : tint;
        screen.alpha.sizeSp = prefs.getInt("alpha_size", 16);
        screen.alpha.offsetDp = Gestures.alphabetOffsetDp(prefs.getInt("alpha_offset", 0));
        screen.alpha.requestLayout();
        screen.alpha.invalidate();
        // Left-hand use: the whole screen mirrored (alphabet on the left, everything aligned right).
        screen.root.setLayoutDirection(Ui.handDirection(prefs, screen.root.getContext()));
        View[] clockViews = {screen.clock};
        View[] lineViews = {(View) screen.date.getParent()}, mediaViews = mediaViews();
        // Every part moves on its own, in steps set in Settings (Position): x/y in dp.
        for (View v : clockViews) move(v, 0, prefs.getInt("list_clock_y", 0));
        for (View v : lineViews) move(v, 0, prefs.getInt("list_line_y", 0));
        for (View v : mediaViews) move(v, 0, prefs.getInt("list_media_y", 0));
        move(screen.events, 0, prefs.getInt("list_event_y", 0));
        // The clock, text line and app column keep their own distance from the edge (never under the
        // alphabet: the column stops before it), and the whole home can be lifted from the bottom.
        screen.home.setGravity(Gravity.BOTTOM);
        int[] col = HomeColumn.list(prefs.getInt("home_bottom", 64),
                prefs.getInt("clock_offset", 40), prefs.getInt("line_offset", 40), prefs.getInt("apps_offset", 40));
        screen.home.setPaddingRelative(0, 0, ui.dp(col[0]), ui.dp(col[1]));
        int clockX = col[2], lineX = col[3], appsX = col[4];
        for (View v : clockViews) { setStartMargin(v, ui.dp(clockX)); v.setTranslationX(0); }
        for (View v : lineViews) { setStartMargin(v, ui.dp(lineX)); v.setTranslationX(0); }
        for (View v : mediaViews) { setStartMargin(v, ui.dp(prefs.getInt("media_offset", 40))); v.setTranslationX(0); }
        setStartMargin(screen.events, ui.dp(prefs.getInt("event_offset", 40)));
        screen.events.setTranslationX(0);
        ((View) screen.date.getParent()).setVisibility(View.VISIBLE);
        screen.clock.setVisibility(View.VISIBLE);
        setStartMargin(screen.favScroll, ui.dp(appsX));
        move(screen.favScroll, 0, prefs.getInt("list_apps_y", 0));
        screen.favScroll.setVisibility(View.VISIBLE);
        screen.alpha.setTranslationY(ui.dp(prefs.getInt("alpha_y", 0)));
        screen.home.post(this::fitMoves);
        list.pane.setPaddingRelative(ui.dp(Gestures.ALPHABET_ZONE_DP), ui.dp(16),
                ui.dp(Gestures.ALPHABET_ZONE_DP + 6), 0);
        fab.style(!listMode.getAsBoolean());
        activity.setRequestedOrientation(prefs.getBoolean("rotate", false)
                ? ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        boolean hideBar = prefs.getBoolean("hide_status_bar", false);
        if (Build.VERSION.SDK_INT >= 30 && activity.getWindow().getInsetsController() != null) {
            if (hideBar) activity.getWindow().getInsetsController().hide(WindowInsets.Type.statusBars());
            else activity.getWindow().getInsetsController().show(WindowInsets.Type.statusBars());
        }
    }

    private View[] mediaViews() {
        return new View[]{media.media, media.music};
    }

    /** Keeps every moved part on screen and off its neighbours, saving back what could really move. */
    void fitMoves() {
        if (screen.home.getHeight() == 0 || listMode.getAsBoolean()) return;
        View[] clockViews = {screen.clock};
        List<View[]> blocks = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        Positions.listBlocks(blocks, keys, clockViews, new View[]{(View) screen.date.getParent()}, mediaViews(), new View[]{screen.events}, new View[]{screen.favScroll});
        List<int[]> spans = new ArrayList<>();
        for (View[] b : blocks) spans.add(span(b));
        float density = activity.getResources().getDisplayMetrics().density;
        Positions.fitBlocks(prefs, blocks, keys, spans, ui.dp(4), screen.home.getHeight() - ui.dp(4), density); // same rules as the preview
    }

    /** Where a group sits in the home column: {top, bottom, left, right}; null if none of it shows. */
    private int[] span(View[] vs) {
        int a = Integer.MAX_VALUE, b = Integer.MIN_VALUE, l = Integer.MAX_VALUE, r = Integer.MIN_VALUE;
        for (View v : vs) {
            if (v.getVisibility() != View.VISIBLE || v.getHeight() == 0) continue;
            a = Math.min(a, v.getTop()); b = Math.max(b, v.getBottom());
            l = Math.min(l, v.getLeft()); r = Math.max(r, v.getRight());
        }
        return a == Integer.MAX_VALUE ? null : new int[]{a, b, l, r};
    }

    private void move(View v, int xDp, int yDp) {
        v.setTranslationX(ui.dp(xDp));
        v.setTranslationY(ui.dp(yDp));
    }

    private static void setStartMargin(View v, int px) {
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
        if (lp == null || lp.getMarginStart() == px) return;
        lp.setMarginStart(px);
        v.setLayoutParams(lp);
    }
}
