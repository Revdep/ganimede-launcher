package org.ganimede.launcher;

import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.ClockText;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.UiPalette;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.FavouriteRow;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.Fit;
import org.ganimede.launcher.core.HomeColumn;
import org.ganimede.launcher.core.Search;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.session.MediaController;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A miniature of the real home screen: laid out at the phone's own size with the same pieces, paddings, positions and
 * limits as MainActivity (same prefs, same Positions), then drawn shrunk over the real wallpaper. refresh() re-reads
 * the settings at once, so every change shows here as it will on the home screen.
 */
final class SettingsPreview extends FrameLayout {
    private static final Bricks.Spec EVENT = Bricks.find("event");
    private final SharedPreferences p;
    private final float dp;
    private final int screenW, screenH;
    private final ClockView clock;
    private final TextView status, fab;
    private final DateWeatherLine line;
    /** Real media content participates in the same layout as on the Home; empty parts have overlay labels. */
    private final MediaRow mediaRow;
    private final LinearLayout musicRow;
    /** The calendar section, the home's own class: the same rows from the same events and settings. */
    private final EventSection event;
    /** A selected part with nothing to show: a dashed overlay outside the Home's column. */
    private final Placeholder eventHolder, mediaHolder, musicHolder;
    /** See-through views over the miniature that name its parts: it is hidden from accessibility, they are not (the e2e reads their bounds). */
    private final Map<View, View> marks = new LinkedHashMap<>();
    private final LinearLayout home, favs;
    private final FrameLayout stage;
    private final SettingsZoom zoom;
    private final AlphabetView alpha;
    private final Layout layout;
    private final Map<String, Apps.Item> all = new HashMap<>();
    private final List<Apps.Item> items = new ArrayList<>();
    private List<Apps.Item> visible = new ArrayList<>();
    private String pack;
    /** Called after each layout, once positions are fitted (Settings shows the values that really apply). */
    private Runnable afterFit;
    /** A tap on the button drawn in the preview: its page. */
    Runnable onButton;

    /** The layer on top that picks, moves and sizes the bricks of the home screen (off unless Settings turns it on). */
    final BrickOverlay edit;
    private final GradientDrawable frame = new GradientDrawable();
    /** After every layout, the parts are fitted exactly as on the home screen; only while shown, or it outlives the view. */
    private final ViewTreeObserver.OnGlobalLayoutListener fitter = this::fit;

    SettingsPreview(Context c) {
        super(c);
        setId(R.id.settings_preview);
        p = Prefs.of(c);
        layout = new Layout(c, p);
        dp = getResources().getDisplayMetrics().density;
        screenW = getResources().getDisplayMetrics().widthPixels;
        screenH = getResources().getDisplayMetrics().heightPixels;

        stage = new FrameLayout(c);
        status = new TextView(c);
        status.setTextSize(13);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setPadding(px(40), 0, px(40), 0); // clear of the rounded corners, as a real status bar
        int[] in = insets();
        stage.addView(status, new FrameLayout.LayoutParams(-1, in[0]));
        home = new LinearLayout(c);
        home.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -1);
        hl.topMargin = in[0];
        hl.bottomMargin = in[1];
        stage.addView(home, hl);
        clock = new ClockView(c);
        home.addView(clock, new LinearLayout.LayoutParams(-2, -2));
        line = new DateWeatherLine(c);
        line.setId(R.id.preview_line);
        home.addView(line);
        mediaRow = new MediaRow(c, R.id.preview_media);
        home.addView(mediaRow, new LinearLayout.LayoutParams(-2, -2));
        musicRow = new LinearLayout(c);
        home.addView(musicRow, new LinearLayout.LayoutParams(-2, -2));
        event = new EventSection(c, R.id.preview_event);
        home.addView(event, new LinearLayout.LayoutParams(-2, -2));
        favs = new LinearLayout(c) { // as tall as its apps, up to the chosen share of the screen (then it scrolls)
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, Positions.fixedHeightSpec(h, Layout.appsHeight(p, screenH)));
            }
        };
        favs.setId(R.id.settings_preview_favourite_rows);
        favs.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.topMargin = px(12);
        home.addView(favs, flp);
        alpha = new AlphabetView(c); // the home's own alphabet, drawn with the home's own geometry
        alpha.setEnabled(false);
        alpha.setContentDescription(null);
        FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(-1, -1);
        al.topMargin = in[0];
        al.bottomMargin = in[1];
        stage.addView(alpha, al);
        // Out of the column: selecting an empty part must leave the Home's geometry alone.
        eventHolder = new Placeholder(c);
        mediaHolder = new Placeholder(c);
        musicHolder = new Placeholder(c);
        for (Placeholder h : new Placeholder[]{eventHolder, mediaHolder, musicHolder})
            stage.addView(h, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
        View eventMark = new View(c); // on the section, or on its outline while there is nothing to list
        eventMark.setId(R.id.preview_event_mark);
        marks.put(event, eventMark);
        marks.put(favs, new View(c));
        marks.get(favs).setId(R.id.settings_preview_favourites);
        marks.put(clock, new View(c));
        marks.get(clock).setId(R.id.preview_clock_mark);
        marks.put(mediaRow, new View(c));
        marks.get(mediaRow).setId(R.id.preview_media_mark);
        marks.put(musicRow, new View(c));
        marks.get(musicRow).setId(R.id.preview_music_mark);
        fab = new TextView(c);
        fab.setId(R.id.settings_preview_button);
        fab.setText("✳");
        fab.setTextSize(24);
        fab.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(px(60), px(60), Gravity.BOTTOM | Gravity.END);
        fp.setMargins(0, 0, px(28), px(36));
        stage.addView(fab, fp);
        View fabMark = new View(c);
        fabMark.setId(R.id.preview_button_mark);
        fabMark.setOnClickListener(v -> { if (onButton != null) onButton.run(); });
        marks.put(fab, fabMark);
        edit = new BrickOverlay(c, p);
        edit.onChange = this::refresh;
        stage.addView(edit, new FrameLayout.LayoutParams(-1, -1));

        zoom = new SettingsZoom(c, stage, 0.5f, screenW, screenH);
        zoom.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius());
            }
        });
        zoom.setClipToOutline(true);
        frame.setStroke(Math.max(1, px(1.5f)), UiPalette.of(Ui.night(getContext())).line);
        zoom.setForeground(frame);
        setHeight(screenH / 2);
        addView(zoom, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL));
        for (View m : marks.values()) {
            m.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // out of TalkBack's way; uiautomator still reads them
            addView(m, new FrameLayout.LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT));
        }
        setPadding(0, px(4), 0, px(8));
        refresh();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalLayoutListener(fitter);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalLayoutListener(fitter);
        afterFit = null; // a page built again (or left) has new position rows, or none
        super.onDetachedFromWindow();
    }

    void afterFit(Runnable r) { afterFit = r; }

    /** How tall the miniature is on screen: it keeps the phone's shape. */
    void setHeight(int px) {
        zoom.setScale(Math.max(0.02f, (float) px / screenH));
        edit.scale = zoom.getScaleOf();
        frame.setCornerRadius(radius());
        zoom.invalidateOutline();
    }

    /** A phone's own screen corners (about 48 dp) at the miniature's size, so the curves match what's inside. */
    private float radius() {
        return 48 * dp * zoom.getScaleOf();
    }

    private int px(float v) {
        return Math.round(v * dp);
    }

    private List<Apps.Item> named;

    private synchronized List<Apps.Item> named(Context c) {
        if (named == null) {
            try {
                named = Apps.named(c);
            } catch (Exception e) {
                named = new ArrayList<>(); // No launcher service: the miniature shows no icons.
            }
        }
        return named;
    }


    private void loadPack(String want) {
        pack = want;
        Context c = getContext();
        new Thread(() -> {
            IconPacks.load(c, want);
            IconPacks.preload(c, p); // a picked built-in icon needs the set read, or the preview shows the original
            List<Apps.Item> apps = named(c); // one system call per app: off the main thread, like the icons
            for (Apps.Item a : apps) Apps.resolveIcon(c, p, a); // the icons (a disk read each) too
            post(() -> {
                if (items.isEmpty()) for (Apps.Item a : apps) { all.put(a.key, a); items.add(a); }
                if (!want.equals(pack)) return;
                refresh(); // Keep controls attached while an icon load completes during a press.
            });
        }).start();
    }

    private void style(TextView t, int fg, Typeface face, boolean bold) {
        t.setTextColor(fg);
        t.setTypeface(Typeface.create(face, bold ? Typeface.BOLD : Typeface.NORMAL));
        if (fg == 0xFFFFFFFF) t.setShadowLayer(5 * dp, 0, dp, 0x66000000); else t.setShadowLayer(0, 0, 0, 0);
    }

    void refresh() {
        Context c = getContext();
        visible = Apps.visible(items, p); // once per refresh: the alphabet and the suggestions both use it
        String want = p.getString("icon_pack", "");
        if (!want.equals(pack)) loadPack(want);
        boolean dark = Ui.darkText(p);
        int fg = dark ? Colors.INK : Colors.WHITE, accent = Ui.accent(p);
        Typeface face = Ui.font(c, p.getString("font", "sans-serif"));
        IconLook look = Icons.look(p);
        if (edit.bricks.length == 0) edit.bricks = Brick.of();

        clock.look(p.getString("clock_style", "overlap"), Prefs.clock24(c, p), fg, accent, face);
        clock.locale = T.locale(c);
        clock.scale = ClockText.scale(p.getInt("list_clock_size", 100));
        Prefs.placeClock(p, clock, getResources());
        clock.requestLayout();
        clock.invalidate();

        int battery = Outlook.battery(c);
        style(status, fg, face, false);
        status.setText(Prefs.time(c, System.currentTimeMillis()) + (battery > 0 ? "        " + battery + "%" : ""));
        status.setVisibility(p.getBoolean("hide_status_bar", false) ? INVISIBLE : VISIBLE);

        boolean light = fg == Colors.WHITE;
        line.look(p, fg, face, light);
        line.updateDate(p, clock.drawsDate());
        line.updateWeather(p);
        MediaController playing = MediaRow.session(c, p);
        mediaRow.setVisibility(playing != null ? VISIBLE : GONE);
        if (playing != null) mediaRow.show(playing, p, fg, face, light, null);
        mediaHolder.look("▶  " + T.t(c, "Media player"), p.getInt(MediaRow.SPEC.ksize(), MediaRow.SPEC.sdef()), fg, face, light, MediaRow.MIN_HEIGHT_DP);
        MediaRows.showMusic(musicRow, p, MediaRows.headphones(c, p), k -> {
            Apps.Item a = resolved(k);
            return a == null ? null : iconView(a, look, fg, accent, px(MediaRows.MUSIC_ICON_DP));
        });
        musicHolder.look(T.t(c, "Music apps"), p.getInt(MediaRow.SPEC.ksize(), MediaRow.SPEC.sdef()), fg, face, light, MediaRows.MUSIC_ROW_DP);
        eventHolder.look("● " + T.t(c, "Next event"), p.getInt(EVENT.ksize(), EVENT.sdef()), fg, face, light, Bricks.TARGET); // an event section is at least a 48 dp target
        marks.get(mediaRow).setContentDescription(T.t(c, playing != null ? "Preview: media player" : "Placeholder: Media player"));
        marks.get(musicRow).setContentDescription(T.t(c, musicRow.getVisibility() == VISIBLE ? "Music apps" : "Placeholder: Music apps"));
        event.look(p, fg, Typeface.create(face, Typeface.NORMAL), fg == Colors.WHITE, Ui.night(c));
        event.update(p, null);
        marks.get(favs).setContentDescription(T.t(c, "Preview: favourites"));
        marks.get(clock).setContentDescription(T.t(c, "Preview: clock"));

        boolean labels = !p.getBoolean("hide_labels", false);
        favs.removeAllViews();
        buildList(fg, accent, face, look, labels);

        // Same paddings and edge distances as HomeLook.apply.
        int[] col = HomeColumn.list(p.getInt("home_bottom", 64),
                p.getInt("clock_offset", 40), p.getInt("line_offset", 40), p.getInt("apps_offset", 40));
        home.setGravity(Gravity.BOTTOM);
        home.setPaddingRelative(0, 0, px(col[0]), px(col[1]));
        int clockStart = col[2];
        startMargin(clock, px(clockStart));
        startMargin(line, px(col[3]));
        startMargin(event, px(p.getInt(EVENT.kx(), EVENT.xdef())));
        startMargin(mediaRow, px(p.getInt(MediaRow.SPEC.kx(), MediaRow.SPEC.xdef())));
        startMargin(musicRow, px(p.getInt(MediaRow.SPEC.kx(), MediaRow.SPEC.xdef())));
        for (View v : new View[]{clock, line, event, mediaRow, musicRow}) v.setTranslationX(0);
        startMargin(favs, px(col[4]));

        int tint = p.getInt("alpha_tint", 0);
        alpha.color = tint == 0 ? fg : tint;
        alpha.accent = accent;
        alpha.sizeSp = p.getInt("alpha_size", 16);
        alpha.offsetDp = Gestures.alphabetOffsetDp(p.getInt("alpha_offset", 0));
        alpha.setLetters(Search.sections(visible.stream().map(ap -> Apps.label(p, ap)).collect(java.util.stream.Collectors.toList())));
        alpha.setVisibility(p.getBoolean("alpha_home", true) ? VISIBLE : GONE);
        alpha.setTranslationY(px(p.getInt("alpha_y", 0)));
        // Left-hand use mirrors the whole preview, like the home screen.
        stage.setLayoutDirection(Ui.handDirection(p, getContext()));
        stage.setBackgroundColor(Colors.veil(p.getInt("dim_home", 0), dark)); // the home wallpaper darkened as on the phone
        QuickButton.paint(fab, p, accent);
        fab.setVisibility(p.getBoolean("fab", false) ? VISIBLE : GONE);
        setContentDescription(T.t(c, "Preview of your home screen"));
        home.requestLayout();
        invalidate();
    }

    /** The next event is switched on but has nothing to list (no event, or no Calendar access). */
    private boolean emptyEvent() {
        return p.getBoolean("event_preview", true) && event.getVisibility() != VISIBLE;
    }

    /** Set again on the view, or a changed start margin isn't taken up until the view is next attached. */
    private static void startMargin(View v, int px) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        lp.setMarginStart(px);
        v.setLayoutParams(lp);
    }

    /** The status bar's and navigation bar's room, as the home screen's own insets (the system's, or its dimensions before attach). */
    private int[] insets() {
        android.content.res.Resources r = getResources();
        int top = r.getDimensionPixelSize(r.getIdentifier("status_bar_height", "dimen", "android")),
                bottom = r.getDimensionPixelSize(r.getIdentifier("navigation_bar_height", "dimen", "android"));
        WindowInsets w = getRootWindowInsets();
        if (w != null && android.os.Build.VERSION.SDK_INT >= 30) {
            top = Math.max(w.getInsets(WindowInsets.Type.systemBars()).top,
                    w.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top);
            bottom = w.getInsets(WindowInsets.Type.systemBars()).bottom;
        }
        return new int[]{top, bottom};
    }

    private void applyInsets() {
        int[] in = insets();
        for (View v : new View[]{home, alpha}) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
            if (lp.topMargin == in[0] && lp.bottomMargin == in[1]) continue;
            lp.topMargin = in[0];
            lp.bottomMargin = in[1];
            v.setLayoutParams(lp);
        }
        if (status.getLayoutParams().height != in[0]) {
            status.getLayoutParams().height = in[0];
            status.requestLayout();
        }
    }


    private ImageView iconView(Apps.Item a, IconLook look, int fg, int accent, int size) {
        ImageView icon = new ImageView(getContext());
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Apps.resolveIcon(getContext(), p, a); // the pack, a picked icon or "Category icons" may have just changed
        Icons.apply(icon, a.icon, a.fromPack, a.category, a.info.getUser(), look, fg, accent, size);
        return icon;
    }

    private void buildList(int fg, int accent, Typeface face, IconLook look, boolean labels) {
        Context c = getContext();
        int size = px(layout.iconSize()), gap = p.getInt("fav_gap", 8);
        List<String> favourites = layout.favourites();
        List<String> shown = Favourites.shown(favourites, p.getStringSet("hidden", java.util.Set.of()), k -> layout.entryExists(k, all::containsKey));
        List<String> faint = new ArrayList<>();
        if (p.getBoolean("suggest", false))
            faint = Favourites.suggested(visible.stream().map(ap -> ap.key).collect(java.util.stream.Collectors.toList()),
                    favourites, p.getStringSet("unsuggested", java.util.Set.of()), k -> p.getInt("use:" + k, 0));
        if (Favourites.showHint(shown.size() + faint.size(), !items.isEmpty())) { // as the home: say how to fill the column
            TextView hint = new TextView(c);
            hint.setTextSize(15);
            style(hint, fg, face, false);
            hint.setAlpha(0.8f);
            hint.setText(T.t(c, "Long-press any app in the list to add it here.\nSwipe up to search or touch the letters to see all apps."));
            favs.addView(hint);
            return;
        }
        for (String k : shown) favs.addView(row(k, size, gap, fg, accent, face, look, labels));
        for (String k : faint) {
            View r = row(k, size, gap, fg, accent, face, look, labels);
            r.setAlpha(0.6f);
            favs.addView(r);
        }
    }

    private View row(String entry, int size, int gapDp, int fg, int accent, Typeface face, IconLook look, boolean labels) {
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(FavouriteRow.rowHeightDp(layout.iconSize(), gapDp))); // as the home's row (Entries.view)
        row.setPadding(0, px(FavouriteRow.topPaddingDp(gapDp)), 0, px(gapDp));
        Apps.Item a = all.get(entry);
        LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(size + px(4), size + px(FavouriteRow.CELL_EXTRA_DP));
        cell.topMargin = px(Badge.OVERHANG_DP); // the home's icon box holds the badge's room above the icon
        row.addView(a != null ? iconView(a, look, fg, accent, size) : tile(entry, size, fg, accent, look), cell);
        if (labels) {
            TextView name = new TextView(c);
            name.setTextSize(22 * p.getInt("label_scale", 100) / 100f);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            style(name, fg, face, true);
            name.setText(a != null ? Apps.label(p, a) : entryName(entry));
            name.setPaddingRelative(px(22), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return row;
    }

    private String entryName(String entry) {
        return entry.startsWith("s:") ? Entries.shortcutName(entry) : layout.folder(entry.substring(2)).optString("name", T.t(getContext(), "Folder"));
    }

    private Apps.Item resolved(String key) {
        Apps.Item a = all.get(key);
        if (a != null) Apps.resolveIcon(getContext(), p, a);
        return a;
    }

    /** A folder's or shortcut's icon: a soft tile with its mark. */
    private View tile(String entry, int icon, int fg, int accent, IconLook look) {
        Drawable picked = IconPacks.picked(getContext(), p, entry); // the icon chosen for it, as the home shows it
        if (picked != null) {
            ImageView iv = new ImageView(getContext());
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Icons.apply(iv, picked, true, null, null, look, fg, accent, icon);
            return iv;
        }
        if (entry.startsWith("f:")) return Entries.folderTile(getContext(), layout, this::resolved, entry.substring(2), icon, look, fg, accent); // as the home draws it
        View v = new View(getContext());
        v.setBackground(Icons.markedTile("link", icon, fg));
        return v;
    }

    /** Positions, exactly as MainActivity.fitMoves does them. */
    private void fit() {
        applyInsets();
        if (home.getHeight() == 0 || showHolders()) return; // a placeholder that came or went is measured first
        List<View[]> blocks = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        Positions.listBlocks(blocks, keys, new View[]{clock}, new View[]{line}, new View[]{mediaRow, musicRow}, new View[]{event}, new View[]{favs});
        List<int[]> spans = new ArrayList<>();
        for (View[] b : blocks) {
            int[] v = span(b, true), h = span(b, false);
            spans.add(v == null ? null : new int[]{v[0], v[1], h[0], h[1]});
        }
        // Only real content participates in fitting and saving, exactly as on the Home.
        Positions.fitBlocks(p, blocks, keys, spans, px(4), home.getHeight() - px(4), dp);
        placeHolders(keys, spans);
        QuickButton.anchor(fab, p, stage, px(16)); // where the home has it
        placeMarks();
        // Where each brick is now, for the editing layer.
        for (Brick b : edit.bricks) {
            switch (b.id) {
                case "clock": box(b, clock); break;
                case "line": box(b, line); break;
                case "media": box(b, mediaRow, musicRow, mediaHolder, musicHolder); break;
                case "event": box(b, event, eventHolder); break;
                case "apps": box(b, favs); break;
                default: { // the alphabet: only as tall as its letters, in its 58 dp column
                    b.shown = alpha.getVisibility() == VISIBLE;
                    float left = alpha.columnStart(), column = px(Gestures.ALPHABET_ZONE_DP);
                    float top = alpha.getTop() + alpha.top() + alpha.getTranslationY();
                    b.at.set(left, top, left + column, top + alpha.height());
                }
            }
        }
        // Sideways, the column ends before the alphabet.
        edit.area.set(Math.max(px(4), home.getPaddingLeft()), home.getTop() + px(4),
                screenW - Math.max(px(4), home.getPaddingRight()), home.getBottom() - px(4));
        edit.invalidate();
        if (afterFit != null) afterFit.run();
    }

    /** The favourites panel keeps its chosen height whatever it holds; the rows end where the last one does. */
    private static int contentHeight(LinearLayout panel) {
        int n = panel.getChildCount();
        return n == 0 ? panel.getHeight() : Math.min(panel.getHeight(), panel.getChildAt(n - 1).getBottom());
    }

    /** Only the selected pill shows its empty parts; measure again when an outline comes or goes. */
    private boolean showHolders() {
        boolean changed = false;
        boolean media = edit.mode == BrickOverlay.EDIT && edit.selected.equals("media");
        boolean events = edit.mode == BrickOverlay.EDIT && edit.selected.equals("event");
        changed |= setShown(mediaHolder, media && p.getBoolean("media_player", true) && mediaRow.getVisibility() != VISIBLE);
        changed |= setShown(musicHolder, media && p.getBoolean("music_on_headset", true) && musicRow.getVisibility() != VISIBLE
                && !p.getStringSet("music_apps", java.util.Set.of()).isEmpty());
        changed |= setShown(eventHolder, events && emptyEvent());
        return changed;
    }

    private static boolean setShown(View v, boolean on) {
        int now = on ? VISIBLE : GONE;
        if (v.getVisibility() == now) return false;
        v.setVisibility(now);
        return true;
    }

    /** Fit virtual content as the Home would, applying the result only to the overlays. */
    private void placeHolders(List<String> keys, List<int[]> spans) {
        placeHolderBlock(EVENT, new View[]{event}, new Placeholder[]{eventHolder}, new int[]{px(Bricks.TARGET)},
                before(favs), keys, spans);
        placeHolderBlock(MediaRow.SPEC, new View[]{mediaRow, musicRow}, new Placeholder[]{mediaHolder, musicHolder},
                new int[]{px(MediaRow.MIN_HEIGHT_DP), px(MediaRows.MUSIC_ROW_DP)},
                before(event.getVisibility() == VISIBLE ? event : favs), keys, spans);
    }

    private void placeHolderBlock(Bricks.Spec spec, View[] rows, Placeholder[] holders, int[] heights,
                                  int end, List<String> keys, List<int[]> spans) {
        boolean shown = false;
        int height = 0, left = Integer.MAX_VALUE, right = Integer.MIN_VALUE;
        int offset = px(p.getInt(spec.kx(), spec.xdef()));
        for (int i = 0; i < rows.length; i++) {
            View row = rows[i];
            Placeholder holder = holders[i];
            if (row.getVisibility() == VISIBLE) {
                heights[i] = row.getHeight();
                left = Math.min(left, home.getLeft() + row.getLeft());
                right = Math.max(right, home.getLeft() + row.getRight());
            } else if (holder.getVisibility() == VISIBLE) {
                shown = true;
                int x = home.getLeft() + (stage.getLayoutDirection() == LAYOUT_DIRECTION_RTL
                        ? home.getWidth() - home.getPaddingRight() - offset - holder.getWidth() : home.getPaddingLeft() + offset);
                holder.setTranslationX(x);
                left = Math.min(left, x);
                right = Math.max(right, x + holder.getWidth());
            } else heights[i] = 0;
            height += heights[i];
        }
        if (!shown) return;
        int roomAbove = 0;
        for (int i = 0; i < home.getChildCount(); i++) if (home.getChildAt(i).getVisibility() == VISIBLE) {
            roomAbove = Math.max(0, before(home.getChildAt(i)) - home.getPaddingTop());
            break;
        }
        int[] shift = new int[keys.size()];
        for (int i = 0; i < keys.size(); i++) shift[i] = px(p.getInt(keys.get(i), 0));
        int top = Fit.insertionTop(spans.toArray(new int[0][]), shift, px(4), home.getHeight() - px(4),
                keys.indexOf(p.getString("last_moved", "")), keys.indexOf(spec.ky()),
                roomAbove, new int[]{end - height, end, left, right});
        for (int i = 0; i < holders.length; i++) {
            if (holders[i].getVisibility() == VISIBLE) holders[i].setTranslationY(home.getTop() + top);
            top += heights[i];
        }
    }

    /** Natural insertion point in the home column, before this row's margin and its fitted translation. */
    private int before(View v) {
        return v.getTop() - ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin;
    }

    /** The marks over the miniature follow their part, or its placeholder while it has nothing to show. */
    private void placeMarks() {
        float s = zoom.getScaleOf();
        for (Map.Entry<View, View> e : marks.entrySet()) {
            View t = e.getKey(), m = e.getValue();
            if (t == event && t.getVisibility() != VISIBLE) t = eventHolder;
            if (t == mediaRow && t.getVisibility() != VISIBLE) t = mediaHolder;
            if (t == musicRow && t.getVisibility() != VISIBLE) t = musicHolder;
            if (e.getKey() == event) m.setContentDescription(T.t(getContext(), t == event ? "Preview: next events" : "Placeholder: Next event"));
            boolean on = t.getVisibility() == VISIBLE && t.getHeight() > 0;
            m.setVisibility(on ? VISIBLE : GONE);
            if (!on) continue;
            boolean inHome = t.getParent() == home;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) m.getLayoutParams();
            int l = zoom.getLeft() - getPaddingLeft() + Math.round(((inHome ? home.getLeft() : 0) + t.getLeft() + t.getTranslationX()) * s),
                    tp = zoom.getTop() - getPaddingTop() + Math.round(((inHome ? home.getTop() : 0) + t.getTop() + t.getTranslationY()) * s),
                    w = Math.round(t.getWidth() * s), h = Math.round((t == favs ? contentHeight(favs) : t.getHeight()) * s);
            if (t == fab) {
                int target = px(Bricks.TARGET);
                l -= (Math.max(target, w) - w) / 2;
                tp -= (Math.max(target, h) - h) / 2;
                w = Math.max(target, w);
                h = Math.max(target, h);
            }
            if (lp.leftMargin == l && lp.topMargin == tp && lp.width == w && lp.height == h) continue;
            lp.leftMargin = l; lp.topMargin = tp; lp.width = w; lp.height = h;
            m.setLayoutParams(lp);
        }
    }

    private void box(Brick b, View... vs) {
        b.shown = false;
        for (View v : vs) {
            if (v.getVisibility() != VISIBLE || v.getHeight() == 0) continue;
            boolean inHome = v.getParent() == home;
            float l = (inHome ? home.getLeft() : 0) + v.getLeft() + v.getTranslationX(),
                    t = (inHome ? home.getTop() : 0) + v.getTop() + v.getTranslationY();
            if (b.shown) b.at.union(l, t, l + v.getWidth(), t + v.getHeight());
            else b.at.set(l, t, l + v.getWidth(), t + v.getHeight());
            b.shown = true;
        }
    }

    private int[] span(View[] vs, boolean vertical) {
        int a = Integer.MAX_VALUE, b = Integer.MIN_VALUE;
        for (View v : vs) {
            if (v.getVisibility() != VISIBLE || v.getHeight() == 0) continue;
            if (vertical) { a = Math.min(a, v.getTop()); b = Math.max(b, v.getBottom()); continue; }
            int l = v.getLeft(), r = v.getRight();
            a = Math.min(a, l + home.getLeft()); b = Math.max(b, r + home.getLeft());
        }
        return a == Integer.MAX_VALUE ? null : new int[]{a, b};
    }
}
