package org.ganimede.launcher;

import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.BadgeLook;
import org.ganimede.launcher.core.Blur;
import org.ganimede.launcher.core.ButtonPlace;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.ClockText;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.UiPalette;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.FavouriteRow;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.Search;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.session.MediaController;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TouchDelegate;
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
 * limits as MainActivity (same prefs, the same MagnetFrame), then drawn shrunk over the real wallpaper. refresh() re-reads
 * the settings at once, so every change shows here as it will on the home screen.
 */
final class SettingsPreview extends FrameLayout {
    private static final Bricks.Spec EVENT = Bricks.find("event");
    /** The settings, with a size held under a finger in Customize drawn in place of the saved one (BrickOverlay). */
    private final HeldPrefs p;
    private final float dp;
    private final int screenW, screenH;
    private final ClockView clock;
    private final TextView status;
    final TextView fab;
    private final DateWeatherLine line;
    /** Real media content participates in the same layout as on the Home; empty parts have overlay labels. */
    private final MediaRow mediaRow;
    private final LinearLayout musicRow;
    /** The calendar section, the home's own class: the same rows from the same events and settings. */
    private final EventSection event;
    /** A part switched on with nothing to show (no event, no music): a faint box at its place (issue 184, spec 8). */
    private final Placeholder eventHolder, mediaHolder;
    /** See-through views over the miniature that name its parts: it is hidden from accessibility, they are not (the e2e reads their bounds). */
    private final Map<View, View> marks = new LinkedHashMap<>();
    /** The miniature Home area: the same MagnetFrame as the Home, so every part is on the same box. */
    final MagnetFrame home;
    private final LinearLayout favs;
    private final FrameLayout stage;
    private final SettingsZoom zoom;
    /** The button's mark, and the delegate that gives its parent's touches on the part of its target outside the preview to it. */
    private final View fabMark;
    private TouchDelegate reach;
    private final AlphabetView alpha;
    private final Layout layout;
    private final Map<String, Apps.Item> all = new HashMap<>();
    private final List<Apps.Item> items = new ArrayList<>();
    private List<Apps.Item> visible = new ArrayList<>();
    private BadgeLook badge; // the favourites' badges, read once per refresh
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
        p = new HeldPrefs(Prefs.of(c));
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
        home = new MagnetFrame(c, p);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -1);
        hl.topMargin = in[0];
        hl.bottomMargin = in[1];
        stage.addView(home, hl);
        clock = new ClockView(c);
        home.clock = clock;
        home.part("clock", clock);
        line = new DateWeatherLine(c);
        line.setId(R.id.preview_line);
        home.line = line;
        home.part("line", line);
        event = new EventSection(c, R.id.preview_event);
        home.events = event;
        eventHolder = new Placeholder(c);
        home.part("event", withHolder(event, eventHolder));
        mediaRow = new MediaRow(c, R.id.preview_media);
        musicRow = MediaRows.musicRow(c, p);
        LinearLayout rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.addView(mediaRow, new LinearLayout.LayoutParams(-1, -2));
        rows.addView(musicRow, new LinearLayout.LayoutParams(-2, -2));
        mediaHolder = new Placeholder(c);
        home.part("media", withHolder(rows, mediaHolder));
        favs = new LinearLayout(c);
        favs.setId(R.id.settings_preview_favourite_rows);
        favs.setOrientation(LinearLayout.VERTICAL);
        home.part("apps", favs);
        alpha = new AlphabetView(c); // the home's own alphabet, drawn with the home's own geometry
        alpha.setEnabled(false);
        alpha.setContentDescription(null);
        FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(-1, -1);
        al.topMargin = in[0];
        al.bottomMargin = in[1];
        stage.addView(alpha, al);
        home.alpha = alpha;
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
        int buttonSize = px(QuickButton.sizeDp(p));
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP | Gravity.LEFT);
        stage.addView(fab, fp);
        fabMark = new View(c);
        fabMark.setId(R.id.preview_button_mark);
        fabMark.setOnClickListener(v -> { if (onButton != null) onButton.run(); });
        marks.put(fab, fabMark);
        edit = new BrickOverlay(c, p, home);
        edit.button = fab;
        fabMark.setOnTouchListener((v, e) -> {
            if (edit.mode != BrickOverlay.BUTTON) return false;
            if (e.getActionMasked() == MotionEvent.ACTION_UP && !edit.busy()) v.performClick();
            return edit.buttonTouch(e, edit.buttonGrip(e));
        });
        edit.onChange = this::refresh;
        FrameLayout.LayoutParams el = new FrameLayout.LayoutParams(-1, -1);
        el.topMargin = in[0];
        el.bottomMargin = in[1];
        stage.addView(edit, el); // over the Home area: its coordinates are the boxes'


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
        setPadding(0, px(Bricks.PREVIEW_PAD_TOP), 0, px(Bricks.PREVIEW_PAD_BOTTOM));
        // A mark's 48 dp target may poke out of a small miniature (the button's): drawn and seen whole, reached through reach()
        setClipChildren(false);
        setClipToPadding(false);
        refresh();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        applyInsets(); // the real bars before the first measure: the parts start on the Home's own area
        getViewTreeObserver().addOnGlobalLayoutListener(fitter);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalLayoutListener(fitter);
        if (reach != null && getParent() instanceof View parent && parent.getTouchDelegate() == reach) parent.setTouchDelegate(null); // still its parent here
        reach = null;
        afterFit = null; // a page built again (or left) has new position rows, or none
        super.onDetachedFromWindow();
    }

    void afterFit(Runnable r) { afterFit = r; }

    /**
     * As tall as the miniature and its padding: the marks are overlays, placed a layout late (fit), and letting one that
     * pokes out (the button's target on a small miniature) size the preview made the page under it move one layout after
     * each new scale: the wizard's favourites step resized the preview on every frame without end (CI 47551479081). That
     * part of the target is reached through the parent instead (reach).
     */
    @Override
    protected void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        setMeasuredDimension(getMeasuredWidth(), resolveSize(zoom.getMeasuredHeight() + getPaddingTop() + getPaddingBottom(), h));
    }

    /** How tall the miniature is on screen: it keeps the phone's shape. */
    void setHeight(int px) {
        want = px;
        scaleTo(px);
    }

    /** The height asked for and the one drawn (px): less while the controls pinned under the preview need the room. */
    private int want, now;

    /** Gives the controls pinned under the preview the room they lack, takes back what the page leaves free; true when it changed. */
    boolean makeRoom(int free, int lack) { return resize(Bricks.previewHeight(want, now, free, lack)); }

    /** The wizard's favourites step: gives the list, which has {@code room} px under it, what it lacks; true when it changed. */
    boolean makeRoomForList(int room) { return resize(Bricks.favouritesPreview(want, now, room, screenH)); }

    private boolean resize(int px) {
        if (px == now) return false;
        scaleTo(px);
        return true;
    }

    private void scaleTo(int px) {
        now = px;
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
        visible = Apps.visible(items, p, Prefs.live(c)); // once per refresh: the alphabet and the suggestions both use it
        String want = p.getString("icon_pack", "");
        if (!want.equals(pack)) loadPack(want);
        boolean dark = Ui.darkText(p);
        int fg = dark ? Colors.INK : Colors.WHITE, accent = Ui.accent(p);
        Typeface face = Ui.font(c, p.getString("font", "sans-serif"));
        IconLook look = Icons.look(p);

        clock.look(p.getString("clock_style", "overlap"), Prefs.clock24(c, p), fg, accent, face);
        clock.locale = T.locale(c);
        clock.scale = ClockText.scale(home.size(Bricks.find("clock")));
        clock.requestLayout();
        clock.invalidate();

        int battery = Outlook.battery(c);
        style(status, fg, face, false);
        status.setText(Prefs.time(c, System.currentTimeMillis()) + (battery > 0 ? "        " + battery + "%" : ""));
        status.setVisibility(p.getBoolean("hide_status_bar", false) ? INVISIBLE : VISIBLE);

        boolean light = fg == Colors.WHITE;
        line.look(p, fg, face, light);
        line.updateDate(p, clock.drawsDate(), battery);
        line.updateWeather(p);
        MediaController playing = MediaRow.session(c, p);
        mediaRow.setVisibility(playing != null ? VISIBLE : INVISIBLE);
        if (playing == null) mediaRow.look(p);
        else mediaRow.show(playing, p, fg, face, light, (pkg, size) -> {
            for (Apps.Item a : items) if (a.info.getComponentName().getPackageName().equals(pkg))
                return iconView(a, look, fg, accent, size);
            return null;
        }, null);
        mediaHolder.look("▶  " + T.t(c, "Media player"), home.size(MediaRow.SPEC), fg, face, light);
        MediaRows.showMusic(musicRow, p, MediaRows.headphones(c, p), (k, size) -> {
            Apps.Item a = resolved(k);
            return a == null ? null : iconView(a, look, fg, accent, size);
        });
        eventHolder.look("● " + T.t(c, "Next event"), home.size(EVENT), fg, face, light);
        marks.get(mediaRow).setContentDescription(T.t(c, playing != null ? "Preview: media player" : "Placeholder: Media player"));
        marks.get(musicRow).setContentDescription(T.t(c, musicRow.getVisibility() == VISIBLE ? "Music apps" : "Placeholder: Music apps"));
        event.look(p, fg, Typeface.create(face, Typeface.NORMAL), fg == Colors.WHITE, Ui.night(c));
        event.update(p, null);
        marks.get(favs).setContentDescription(T.t(c, "Preview: favourites"));
        marks.get(clock).setContentDescription(T.t(c, "Preview: clock"));

        boolean labels = !p.getBoolean("hide_labels", false);
        favs.removeAllViews();
        buildList(fg, accent, face, look, labels);

        int tint = p.getInt("alpha_tint", 0);
        alpha.color = tint == 0 ? fg : tint;
        alpha.accent = accent;
        alpha.sizeSp = home.size(Bricks.find("alpha"));
        home.letters(Search.sections(visible.stream().map(ap -> Apps.label(p, ap)).collect(java.util.stream.Collectors.toList())), !items.isEmpty());
        alpha.setVisibility(p.getBoolean("alpha_home", true) ? VISIBLE : GONE);
        // Left-hand use mirrors the whole preview, like the home screen.
        stage.setLayoutDirection(Ui.handDirection(p, getContext()));
        stage.setBackgroundColor(Colors.veil(p.getInt("dim_home", 0), dark)); // the home wallpaper darkened as on the phone
        WindowBlur.behind(((Activity) c).getWindow(), Blur.home(Build.VERSION.SDK_INT, p.getInt("blur_home", 0))); // and blurred
        Motion.refreshAll(); // the open "More for" sheet previews the pop-ups' blur
        QuickButton.size(fab, p);
        QuickButton.paint(fab, p, accent);
        fab.setVisibility(p.getBoolean("fab", false) ? VISIBLE : GONE);
        setContentDescription(T.t(c, "Preview of your home screen"));
        home.requestLayout();
        invalidate();
    }

    void buttonChange(Map<String, Object> patch) {
        SharedPreferences.Editor e = p.edit();
        patch.forEach((key, value) -> Prefs.put(e, key, value));
        e.apply();
        refresh();
    }

    /** The button's size in dp as drawn: while a finger pulls its dot, the size it holds. */
    int buttonSizeDp() { return QuickButton.sizeDp(p); }

    void buttonSize(int size) {
        if (QuickButton.sizeDp(p) != size) buttonChange(Map.of(ButtonSize.KEY, size));
    }

    void buttonNudge(int dx, int dy) {
        Map<String, ?> all = p.getAll(); // once: the size and the place
        int size = ButtonSize.read(all);
        buttonChange(ButtonPlace.nudge(all, dx, dy, QuickButton.room(fab, stage, size)[1], size));
    }

    /** A part's content with its faint box over it, shown while the content has nothing to show. */
    private static FrameLayout withHolder(View content, Placeholder holder) {
        FrameLayout box = new FrameLayout(content.getContext());
        box.addView(content, new FrameLayout.LayoutParams(-1, -1));
        box.addView(holder, new FrameLayout.LayoutParams(-1, -1));
        return box;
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
        for (View v : new View[]{home, alpha, edit}) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
            int top = v == edit && edit.mode == BrickOverlay.BUTTON ? 0 : in[0];
            int bottom = v == edit && edit.mode == BrickOverlay.BUTTON ? 0 : in[1];
            if (lp.topMargin == top && lp.bottomMargin == bottom) continue;
            lp.topMargin = top;
            lp.bottomMargin = bottom;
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
        Icons.apply(icon, a.icon, a.fromPack, a, look, fg, accent, size);
        return icon;
    }

    private void buildList(int fg, int accent, Typeface face, IconLook look, boolean labels) {
        Context c = getContext();
        int size = px(layout.iconSize()), gap = p.getInt("fav_gap", 8);
        List<String> favourites = layout.favourites();
        badge = BadgeLook.read(p.getAll());
        List<String> shown = Favourites.shown(favourites, p.getStringSet("hidden", java.util.Set.of()), k -> layout.entryExists(k, all::containsKey));
        List<String> faint = new ArrayList<>();
        if (p.getBoolean("suggest", false)) {
            SharedPreferences live = Prefs.live(c); // the launch counts
            faint = Favourites.suggested(visible.stream().map(ap -> ap.key).collect(java.util.stream.Collectors.toList()),
                    favourites, p.getStringSet("unsuggested", java.util.Set.of()), k -> live.getInt("use:" + k, 0));
        }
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
        FrameLayout box = Entries.iconBox(a != null ? iconView(a, look, fg, accent, size) : tile(entry, size, fg, accent, look), size, false);
        Entries.addBadge(box, Entries.count(entry, a, layout, all::get), layout.iconSize(), badge);
        row.addView(box);
        if (labels) {
            TextView name = new TextView(c);
            name.setTextSize(22 * p.getInt("label_scale", 100) / 100f);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            style(name, fg, face, true);
            name.setText(a != null ? Apps.label(p, a) : entryName(entry));
            name.setPaddingRelative(px(14), px(Badge.OVERHANG_DP), 0, 0); // as the home's label column
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return row;
    }

    private String entryName(String entry) {
        return entry.startsWith("s:") ? Entries.shortcutName(entry) : layout.folderName(entry.substring(2), T.t(getContext(), "Folder"));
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
            Icons.apply(iv, picked, true, null, look, fg, accent, icon);
            return iv;
        }
        if (entry.startsWith("f:")) return Entries.folderTile(getContext(), layout, this::resolved, entry.substring(2), icon, look, fg, accent); // as the home draws it
        View v = new View(getContext());
        v.setBackground(Icons.markedTile("link", icon, fg));
        return v;
    }

    /** After each layout: the faint boxes, the button, the marks and the editing layer follow the parts' boxes. */
    private void fit() {
        applyInsets();
        if (home.getHeight() == 0) return;
        if (holders()) { home.requestLayout(); return; } // a faint box that came or went is laid out first
        if (!edit.busy()) QuickButton.anchor(fab, p, stage, false); // where the home has it
        placeMarks();
        reach();
        edit.placed();
        if (afterFit != null) afterFit.run();
    }

    /** The part of the button's target outside the preview takes the touch through the preview's parent (CI 47558782031). */
    private void reach() {
        if (!(getParent() instanceof View parent)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabMark.getLayoutParams();
        int l = getPaddingLeft() + lp.leftMargin, t = getPaddingTop() + lp.topMargin, r = l + lp.width, b = t + lp.height;
        if (fabMark.getVisibility() == VISIBLE && Bricks.pokesOut(l, t, r, b, getWidth(), getHeight())) {
            reach = new TouchDelegate(new Rect(getLeft() + l, getTop() + t, getLeft() + r, getTop() + b), fabMark);
            parent.setTouchDelegate(reach);
        } else if (reach != null && parent.getTouchDelegate() == reach) {
            parent.setTouchDelegate(null);
            reach = null;
        }
    }

    /** The favourites keep their box whatever they hold; the rows end where the last one does. */
    private static int contentHeight(LinearLayout panel) {
        int n = panel.getChildCount();
        return n == 0 ? panel.getHeight() : Math.min(panel.getHeight(), panel.getChildAt(n - 1).getBottom());
    }

    /** An empty player or events, switched on, shows as a faint box at its place. */
    private boolean holders() {
        boolean changed = setShown(eventHolder, home.on("event") && event.getVisibility() != VISIBLE);
        changed |= setShown(mediaHolder, home.on("media") && mediaRow.getVisibility() != VISIBLE && musicRow.getVisibility() != VISIBLE);
        return changed;
    }

    private static boolean setShown(View v, boolean on) {
        int now = on ? VISIBLE : GONE;
        if (v.getVisibility() == now) return false;
        v.setVisibility(now);
        return true;
    }

    /** Whether a view shows: it and every parent up to the stage, with some height. */
    private boolean shown(View v) {
        for (View c = v; c != stage; c = (View) c.getParent()) if (c.getVisibility() != VISIBLE) return false;
        return v.getHeight() > 0;
    }

    /** A view's place in the stage, before the miniature's scale. */
    private android.graphics.RectF inStage(View v) {
        float x = 0, y = 0;
        for (View c = v; c != stage; c = (View) c.getParent()) { x += c.getLeft() + c.getTranslationX(); y += c.getTop() + c.getTranslationY(); }
        return new android.graphics.RectF(x, y, x + v.getWidth(), y + v.getHeight());
    }

    /** The marks over the miniature follow their part, or its faint box while it has nothing to show. */
    private void placeMarks() {
        float s = zoom.getScaleOf();
        for (Map.Entry<View, View> e : marks.entrySet()) {
            View t = e.getKey(), m = e.getValue();
            if (t == event && !shown(event)) t = eventHolder;
            if (t == mediaRow && !shown(mediaRow)) t = mediaHolder;
            if (e.getKey() == event) m.setContentDescription(T.t(getContext(), t == event ? "Preview: next events" : "Placeholder: Next event"));
            boolean on = shown(t);
            m.setVisibility(on ? VISIBLE : GONE);
            if (!on) continue;
            android.graphics.RectF r = inStage(t);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) m.getLayoutParams();
            int[] mark = Bricks.previewMark(r.left, r.top, r.width(), t == favs ? contentHeight(favs) : r.height(), s);
            int l = zoom.getLeft() - getPaddingLeft() + mark[0],
                    tp = zoom.getTop() - getPaddingTop() + mark[1], w = mark[2], h = mark[3];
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
}
