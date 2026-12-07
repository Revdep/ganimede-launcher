package org.ganimede.launcher;

import org.ganimede.launcher.core.Blur;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.EventList;
import org.ganimede.launcher.core.History;
import org.ganimede.launcher.core.Magnets;
import org.ganimede.launcher.core.MoreRow;
import org.ganimede.launcher.core.Preferences;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Customize and button editors: the preview, the column of size and position on its right, the tabs (the whole screen, one home
 * part, the folders or the themes) and the options button under them, which opens the picked tab's other options.
 */
final class SettingsBricks {
    private static final Set<String> KEYS = Preferences.UNDO_KEYS;

    private final SettingsKit kit;
    private final SettingsPages pages;
    private final SettingsLook look;
    private final SettingsSamples samples;
    private final SettingsPreview preview;
    private final TextView undo, reset; // in the top bar: undo while there is something to undo, reset on this page
    /** Undo for this page, while it is open: its settings as they were before each gesture. */
    private History<Map<String, Object>> history;
    private final SharedPreferences.OnSharedPreferenceChangeListener watch = (sp, k) -> changed(k);

    private void changed(String k) {
        if (preview.home.starting) { // the start arrangement the preview's first layout saved: where Undo stops, not a step
            if (history != null) history.base(now());
            return;
        }
        if (Preferences.undoStep(k, preview.edit.busy() || kit.sliding())) step(); // a drag, a pull or a slide is one step, when it ends
    }

    /** The settings as they are now, one undo step (or part of the one just before). */
    private void step() {
        if (history == null) return;
        history.changed(now(), SystemClock.uptimeMillis());
        showUndo();
    }
    /** The brick whose controls show (a Brick id), or Brick.SCREEN. */
    private String picked = Brick.SCREEN;

    /** What the hint line says (null: how to start), kept while the page is built again after a gesture. */
    private String hint;
    private TextView hintView;

    SettingsBricks(SettingsKit kit, SettingsPages pages, SettingsLook look, SettingsSamples samples, SettingsPreview preview, TextView undo, TextView reset) {
        this.kit = kit;
        this.pages = pages;
        this.look = look;
        this.samples = samples;
        this.preview = preview;
        this.undo = undo;
        this.reset = reset;
        kit.prefs().registerOnSharedPreferenceChangeListener(watch);
        preview.edit.onHint = this::hint;
        preview.edit.onEnd = this::step;
        kit.onSlid(this::step);
    }

    void stop() {
        kit.prefs().unregisterOnSharedPreferenceChangeListener(watch);
    }

    /** The undo steps, for the screen Android builds in place of this one (rotation); null while the page is closed. */
    History<Map<String, Object>> history() { return history; }

    /** Takes over the undo steps of the screen this one replaces. */
    void adopt(History<Map<String, Object>> steps) { history = steps; }

    /** Undo covers what is done on this page, from the moment it opens (and on Themes and Folders, opened from it); Reset only on this page. */
    void track(boolean open, boolean home) {
        if (!open) history = null;
        if (!open && more != null) more.dismissNow(); // the sheet does not outlast the page (Home, then Settings again)
        else if (history == null) history = new History<>(now(), 30, 700);
        undo.setText(kit.ui.tr("Undo"));
        undo.setContentDescription(kit.ui.tr("Undo"));
        reset.setText(kit.ui.tr("Reset"));
        reset.setContentDescription(kit.ui.tr("Reset"));
        reset.setVisibility(home ? View.VISIBLE : View.GONE);
        if (!open) hint = null;
        showUndo();
    }

    void undo() {
        if (history == null || !history.canUndo()) return;
        Map<String, Object> was = history.undo(SystemClock.uptimeMillis());
        SharedPreferences.Editor e = kit.prefs().edit();
        for (String k : KEYS) if (was.containsKey(k)) Prefs.put(e, k, was.get(k)); else e.remove(k);
        e.apply();
        hint = kit.ui.tr("Undone.");
        kit.render();
        if (preview.edit.mode == BrickOverlay.BUTTON) history.cut(); // the next button action starts a new undo step
        if (hintView != null) hintView.post(() -> hintView.announceForAccessibility(hint)); // a new line: TalkBack says it once
    }

    /**
     * Reset (spec 11): only the places and sizes go back to the start arrangement, nothing else; Undo takes it back.
     * The parts switched off now get no place and take theirs when they are switched on.
     */
    void reset() {
        MagnetFrame home = preview.home;
        if (home.area.w() == 0) return;
        Magnets.Start start = home.start(home.area, true);
        if (history != null) history.cut(); // Reset is one step of its own: Undo takes back just it
        SharedPreferences.Editor e = kit.prefs().edit().putBoolean(MagnetFrame.PLACED, true).remove(Bricks.CLOCK_CHOSEN);
        for (Bricks.Spec s : Bricks.of()) e.remove(s.kx()).remove(s.ky()).putInt(s.ksize(), s.sdef());
        for (Magnets.Box b : start.boxes()) {
            Bricks.Spec s = Bricks.find(b.id());
            e.putInt(s.kx(), b.x()).putInt(s.ky(), b.y());
        }
        for (int i = 0; i < start.sizes().length; i++) e.putInt(Bricks.of()[i].ksize(), start.sizes()[i]);
        e.apply();
        if (history != null) history.cut();
        picked = Brick.SCREEN;
        hint = null;
        kit.render();
    }

    /** The hint line under the preview: what the last gesture did, or how to start (null). */
    private void hint(String s) {
        hint = s;
        if (hintView != null) hintView.setText(s == null ? kit.ui.tr(IDLE) : s);
    }

    private static final String IDLE = "Try it: drag a part next to another (it snaps), then onto another; touch the clock and pull the green dot.";

    private void showUndo() {
        undo.setVisibility(history != null && history.canUndo() ? View.VISIBLE : View.GONE);
    }

    private Map<String, Object> now() {
        Map<String, Object> m = new HashMap<>(kit.prefs().getAll());
        m.keySet().retainAll(KEYS);
        return m;
    }

    /** Shows this brick's controls from the next time the page is built. */
    void pick(String brick) { picked = brick; }

    String picked() { return picked; }

    void page() {
        Brick[] all = Brick.of();
        List<String[]> pills = Bricks.pills(kit.ui::tr, T.locale(kit.activity()));
        if (pills.stream().noneMatch(p -> p[0].equals(picked))) picked = Brick.SCREEN; // a pill that is gone
        Brick b = Brick.find(all, picked);
        preview.edit.mode = BrickOverlay.EDIT;
        preview.edit.selected = picked;
        hintLine();
        chips(pills);
        moreRow(b);
        rail(b);
        if (more != null && more.isShowing()) options(c -> brickOptions(b, c)); // built again after a choice in the sheet: its rows show it
    }

    /** The tabs by name, always in view under the preview: another way to pick a part. */
    private void chips(List<String[]> pills) {
        HorizontalScrollView hs = new HorizontalScrollView(kit.activity());
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(kit.activity());
        strip.setPadding(kit.ui.dp(12), 0, kit.ui.dp(12), 0);
        hs.addView(strip);
        for (String[] pill : pills) {
            String id = pill[0];
            boolean on = id.equals(picked);
            TextView chip = kit.text(kit.ui.tr(Bricks.tabTitle(pill[1])), 16, on ? kit.ui.pal().text : kit.ui.pal().veilText);
            switch (id) {
                case "screen" -> chip.setId(R.id.settings_brick_screen);
                case "clock" -> chip.setId(R.id.settings_brick_clock);
                case "line" -> chip.setId(R.id.settings_brick_line);
                case "media" -> chip.setId(R.id.settings_brick_media);
                case "event" -> chip.setId(R.id.settings_brick_event);
                case "apps" -> chip.setId(R.id.settings_brick_apps);
                case "alpha" -> chip.setId(R.id.settings_brick_alpha);
                case "folders" -> chip.setId(R.id.settings_brick_folders);
                case "look" -> chip.setId(R.id.settings_brick_look);
            }
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(kit.ui.dp(48));
            chip.setPadding(kit.ui.dp(16), 0, kit.ui.dp(16), 0);
            chip.setSelected(on); // the one state of a tab: picked or not
            chip.setBackground(new RippleDrawable(ColorStateList.valueOf(kit.ui.pal().ripple), on ? underline() : null, null));
            chip.setOnClickListener(v -> { picked = id; kit.render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(kit.ui.dp(4), 0, kit.ui.dp(4), 0);
            strip.addView(chip, lp);
            if (on) hs.post(() -> hs.scrollTo(Math.max(0, chip.getLeft() - kit.ui.dp(40)), 0)); // the picked one in view
        }
        kit.pinned.addView(hs, new LinearLayout.LayoutParams(-1, -2));
    }

    /** The picked tab's line: 2 dp at its foot, in the accent as text (readable on the page's ground in either theme). */
    private Drawable underline() {
        LayerDrawable line = new LayerDrawable(new Drawable[]{new ColorDrawable(kit.ui.accentText())});
        line.setLayerGravity(0, Gravity.BOTTOM);
        line.setLayerHeight(0, kit.ui.dp(2));
        return line;
    }

    // ---- one brick each: the options of the picked tab's sheet

    /**
     * The button under the tabs (issue 238, mock A1): a soft fill in the accent, the "tune" icon in its circle, "Options" for
     * the picked tab over what it holds, and ›. It opens the part's options in a sheet from the bottom; for the folders their
     * sheet over Customize (Back returns to it, issue 201), for the themes the Themes page (Back returns to Customize).
     */
    private void moreRow(Brick b) {
        Options o = OPTIONS.get(picked);
        String title = kit.ui.tr(o.title()), summary = kit.ui.tr(o.summary());
        int accent = kit.ui.accentText(); // the accent as read on the page, so even the White accent's fill stands out by day
        LinearLayout button = new LinearLayout(kit.activity());
        button.setId(R.id.personalize_more);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setMinimumHeight(kit.ui.dp(80)); // the mock's 80 dp, taller only when its words need it (the largest font)
        button.setPadding(kit.ui.dp(16), kit.ui.dp(12), kit.ui.dp(16), kit.ui.dp(12));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(Colors.alpha(accent, 0x44)), kit.ui.round(Ui.soft(accent), 24), null));
        button.setContentDescription(title + ". " + summary);
        button.setOnClickListener(v -> {
            switch (picked) {
                case "folders" -> FolderSheet.global(kit);
                case "look" -> kit.open(Page.THEMES);
                default -> more(kit.ui.tr(b == null ? "Whole screen" : b.title), c -> brickOptions(b, c));
            }
        });
        View icon = new View(kit.activity());
        icon.setBackground(new LayerDrawable(new Drawable[]{SettingsKit.oval(Ui.soft(accent)),
                new InsetDrawable(new Glyph("tune", accent), kit.ui.dp(10))}));
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(kit.ui.dp(40), kit.ui.dp(40));
        at.setMarginEnd(kit.ui.dp(16));
        button.addView(icon, at);
        LinearLayout words = new LinearLayout(kit.activity());
        words.setOrientation(LinearLayout.VERTICAL);
        TextView heading = kit.text(title, 16, kit.ui.pal().text);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.addView(heading);
        words.addView(kit.text(summary, 13, kit.ui.pal().veilText));
        button.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        button.addView(kit.text("›", 20, accent));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(kit.ui.dp(16), 0, kit.ui.dp(16), 0);
        kit.pinned.addView(button, lp);
    }

    /** Each tab's button: "Options" for the part over what its sheet holds. */
    private record Options(String title, String summary) {}
    private static final Map<String, Options> OPTIONS = Map.of(
            Brick.SCREEN, new Options("Screen options", "Hand · Status bar · Wallpaper"),
            "clock", new Options("Clock options", "Style · Align · 24-hour clock"),
            "line", new Options("Date and weather options", "Date · Weather · Battery"),
            "media", new Options("Media player options", "Player · Music apps"),
            "event", new Options("Next events options", "Calendar · Background"),
            "apps", new Options("Apps options", "Space · Names · Column"),
            "alpha", new Options("Alphabet options", "Show · Letter colour"),
            "folders", new Options("Folder options", "Background · Columns · Rows"),
            "look", new Options("Theme options", "Font · Colours · Icons"));

    /** The open options sheet and its body: the body is filled again when the page is built again (a choice made in it). */
    private Motion more;
    private LinearLayout moreBody;

    private void more(String name, Consumer<LinearLayout> fill) {
        LinearLayout box = Sheets.box(kit.ui, name); // the part's name only, as in the design
        moreBody = new LinearLayout(kit.activity());
        moreBody.setOrientation(LinearLayout.VERTICAL);
        box.addView(moreBody);
        options(fill);
        more = Motion.sheet(kit.ui, box);
        more.setOnDismissListener(d -> more = null);
        ((Ui.Owner) kit.activity()).own(more); // it goes with the screen (rotation)
        more.show();
    }

    private void options(Consumer<LinearLayout> fill) {
        View held = moreBody.findFocus();
        int[] at = held == null ? null : childPath(moreBody, held);
        moreBody.removeAllViews();
        fill.accept(moreBody);
        View back = moreBody; // the rows are new: focus goes to the one that held it (the same place), not away
        for (int i = 0; at != null && back instanceof ViewGroup g && i < at.length; i++) back = g.getChildAt(Math.min(at[i], g.getChildCount() - 1));
        if (at != null) back.requestFocus();
    }

    private void brickOptions(Brick b, LinearLayout c) {
        if (b == null) screen(c);
        else switch (b.id) {
            case "clock": clock(c); break;
            case "line":
                kit.toggle(c, kit.ui.tr("Show date"), null, "show_date", true, kit::render);
                kit.toggle(c, kit.ui.tr("Show weather"), null, "show_weather", true, kit::render);
                kit.toggle(c, kit.ui.tr("Show battery percentage"), null, "show_battery", false, kit::render);
                break;
            case "media": pages.music(c, () -> { preview.home.keepMediaPlace(); kit.refresh(); }); break;
            case "event": event(c); break;
            case "apps": apps(c); break;
            default: alphabet(c);
        }
    }

    /** The child indexes from {@code root} down to {@code view}. */
    private static int[] childPath(ViewGroup root, View view) {
        List<Integer> path = new ArrayList<>();
        for (View v = view; v != root; v = (View) v.getParent()) path.add(0, ((ViewGroup) v.getParent()).indexOfChild(v));
        return path.stream().mapToInt(Integer::intValue).toArray();
    }

    private void clock(LinearLayout c) {
        kit.sub(c, kit.ui.tr("Line it up"));
        kit.tiles(c, 3, -1, kit.tr(new String[]{"Left", "Centre", "Right"}), null, preview.edit::align);
        look.clockChoices(c);
    }

    /** The calendar section: the switch and its background, on the shared controls. */
    private void event(LinearLayout c) {
        pages.eventSwitch(c, R.id.settings_event_enabled, null);
        kit.sub(c, kit.ui.tr("Background"));
        FolderControls.keyed(kit, c, EventList.BACKGROUND_KEY, EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA, kit::refresh);
        c.getChildAt(c.getChildCount() - 1).setId(R.id.settings_event_alpha); // the opacity row, last as no columns follow
    }

    private void apps(LinearLayout c) {
        kit.stepper(c, kit.ui.tr("Space between apps"), "fav_gap", 0, 32, 8, 1);
        kit.toggle(c, kit.ui.tr("Hide app names of favourites"), null, "hide_labels", false, kit::render);
        kit.stepper(c, kit.ui.tr("App name size (%)"), "label_scale", 60, 150, 100, 5);
        kit.stepper(c, kit.ui.tr("Height of the column (%)"), "list_apps_h", 20, 95, 58, 5);
    }

    private void alphabet(LinearLayout c) {
        kit.toggle(c, kit.ui.tr("Show the alphabet"), kit.ui.tr("Touch the letters to jump through your apps"), "alpha_home", true, kit::render);
        kit.sub(c, kit.ui.tr("Letter colour"));
        int[] accents = SettingsLook.accents(), tints = new int[accents.length + 1];
        String[] accentNames = SettingsLook.accentNames(), names = new String[tints.length];
        names[0] = kit.ui.tr("Same as the text");
        for (int i = 1; i < tints.length; i++) { tints[i] = accents[i - 1]; names[i] = kit.ui.tr(accentNames[i - 1]); }
        kit.tiles(c, tints.length, Choices.index(tints, kit.prefs().getInt("alpha_tint", 0)), names,
                i -> i == 0 ? samples.aa(!kit.ui.light(), kit.ui.face) : samples.swatch(tints[i]), i -> kit.put("alpha_tint", tints[i]));
        kit.para(c, kit.ui.tr("The alphabet answers touches inside its column, even when hidden. The very edge stays free for Back."), 14, kit.ui.pal().subText);
    }

    /** No part picked: what belongs to the whole screen. */
    private void screen(LinearLayout c) {
        kit.toggle(c, kit.ui.tr("Left-hand use (mirrored)"), kit.ui.tr("Alphabet on the left, everything aligned to the right"), "left_handed", false, kit::render);
        kit.toggle(c, kit.ui.tr("Hide status bar"), null, "hide_status_bar", false, kit::render);
        kit.toggle(c, kit.ui.tr("Allow home screen rotation"), null, "rotate", false, null);
        int[] dims = {0, 35, 60, 85};
        String[] names = kit.tr(new String[]{"Off", "Light", "Medium", "Strong"});
        kit.sub(c, kit.ui.tr("Darken the wallpaper on the home screen"));
        kit.tiles(c, dims.length, Choices.index(dims, kit.prefs().getInt("dim_home", 0)), names,
                i -> samples.dimTile(dims[i]), i -> kit.put("dim_home", dims[i]));
        boolean blur = Build.VERSION.SDK_INT >= Blur.API; // window blurs are Android 12's
        boolean drawn = WindowBlur.enabled(kit.activity().getWindow()); // else greyed, and why (issue 203); the page is built again when it changes
        Consumer<View> grey = row -> SettingsKit.usable(row, drawn);
        if (blur) grey.accept(slider(c, R.id.blur_home_control, "Blur the wallpaper", "blur_home", 0));
        kit.sub(c, kit.ui.tr("Dim the wallpaper behind the app list"));
        kit.tiles(c, dims.length, Choices.index(dims, kit.prefs().getInt("dim", 60)), names,
                i -> samples.dimTile(dims[i]), i -> kit.put("dim", dims[i]));
        if (!blur) return;
        String why = drawn ? null : kit.ui.tr(WindowBlur.reason(kit.activity())); // the greyed switch's summary: TalkBack says it on the row
        grey.accept(kit.toggle(c, kit.ui.tr("Enable blur"), why, "blur_on", false, kit::render));
        if (kit.prefs().getBoolean("blur_on", false)) grey.accept(slider(c, R.id.blur_control, "Blur strength", "blur", 50));
    }

    /** A 0..100 % blur slider for {@code key}, its row found by {@code id}. */
    private View slider(LinearLayout c, int id, String title, String key, int def) {
        kit.heldSlider(c, kit.ui.tr(title), key, 0, 100, def);
        View row = c.getChildAt(c.getChildCount() - 1);
        row.setId(id);
        return row;
    }

    /** The hint line between the preview and the tabs: what the last gesture did (null: how to start), two lines, read out as it changes. */
    private void hintLine() {
        hintView = kit.text("", 13, kit.ui.pal().veilText);
        hintView.setId(R.id.magnet_hint);
        hintView.setPadding(kit.ui.dp(16), kit.ui.dp(2), kit.ui.dp(16), kit.ui.dp(2));
        hintView.setLines(2); // always two: a hint of one line would give the preview's height back and move it under a drag
        hintView.setEllipsize(TextUtils.TruncateAt.END);
        hintView.setGravity(Gravity.CENTER_VERTICAL);
        hintView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        hint(hint);
        kit.pinned.addView(hintView, new LinearLayout.LayoutParams(-1, -2));
    }

    /**
     * The column right of the preview (spec 194, Fader A): what is sized and its value in big figures, − and + (a hold
     * repeats), the picked part's x and y with the key that puts it back, and the 4 dp cross that fills the column to its
     * foot. With no part picked it is dimmed and off. It sits in the preview's own row, as tall as the preview and no taller:
     * both are measured in the same pass.
     */
    private void rail(Brick b) {
        rail(R.id.personalize_rail, b == null ? "" : kit.ui.tr(b.title) + ": ", kit.prefs().getBoolean("left_handed", false),
                () -> preview.edit.resize(b.spec, preview.home.size(b.spec) + b.sstep),
                () -> preview.edit.resize(b.spec, preview.home.size(b.spec) - b.sstep), preview.edit::restore, preview.edit::nudge, () -> {
                    Magnets.Box box = b == null ? null : preview.home.find(b.id);
                    return box == null ? null : new RailValue(b.id.equals("apps") ? "Icons" : "Size", preview.home.size(b.spec), b.unit, box.x(), box.y());
                }, "");
    }

    private record RailValue(String label, int size, String unit, int x, int y) {}

    /** The 194 column, shared by both editors: callers supply values and actions, keeping the same controls and colours. */
    private void rail(int id, String name, boolean mirrored, Runnable bigger, Runnable smaller, Runnable reset,
                      BiConsumer<Integer, Integer> nudge, Supplier<RailValue> read, String unavailable) {
        ScrollView rail = new ScrollView(kit.activity()) {
            @Override
            protected void onMeasure(int w, int h) {
                // Asked how tall it wants to be, it wants none: the row takes the preview's height and then makes it its own.
                if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) super.onMeasure(w, h);
                else setMeasuredDimension(MeasureSpec.getSize(w), 0);
            }
        };
        rail.setId(id);
        rail.setFillViewport(true);
        rail.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(kit.activity());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.addView(col);
        View[] head = head(kit, col, name + kit.ui.tr("Bigger"), name + kit.ui.tr("Smaller"));
        TextView label = (TextView) head[0], value = (TextView) head[1];
        View plus = head[2], minus = head[3];
        SpannableString pull = new SpannableString(kit.ui.tr("or pull the dot") + " ●"); // the dot is the one on the part
        pull.setSpan(new ForegroundColorSpan(kit.ui.accent), pull.length() - 1, pull.length(), 0);
        TextView note = kit.text(pull, 13, kit.ui.pal().veilText);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, kit.ui.dp(8), 0, kit.ui.dp(8));
        col.addView(note, new LinearLayout.LayoutParams(-1, -2));
        // x and y on two lines, the key beside them; at a large font there is no room for both side by side: the key goes under
        boolean crowded = kit.activity().getResources().getConfiguration().fontScale > 1.3f;
        TextView xy = kit.text("", 13, kit.ui.accentText());
        xy.setId(R.id.settings_position_value);
        LinearLayout where = new LinearLayout(kit.activity());
        where.setOrientation(crowded ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        where.setGravity(crowded ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        where.addView(xy, crowded ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, 1));
        View restore = key(kit, where, "reset", R.id.settings_position_reset, name + kit.ui.tr("Restore position"), kit.ui.dp(48), kit.ui.dp(48));
        col.addView(where, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout cross = capsule(kit, col, 0, 1);
        cross.setMinimumHeight(kit.ui.dp(144));
        LinearLayout[] rows = new LinearLayout[3]; // up; left and right; down
        for (int i = 0; i < 3; i++) {
            rows[i] = new LinearLayout(kit.activity());
            rows[i].setGravity(Gravity.CENTER);
            cross.addView(rows[i], new LinearLayout.LayoutParams(-1, 0, 1));
        }
        rows[1].setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // left is on the left in every language (mirrored for left-hand use below)
        // {glyph, dx, dy, description, id, row}; left and right are the screen's, mirrored with the preview in left-hand use
        Object[][] arrows = {{"←", mirrored ? 1 : -1, 0, "Move left", R.id.settings_position_left, 1}, {"→", mirrored ? -1 : 1, 0, "Move right", R.id.settings_position_right, 1},
                {"↑", 0, -1, "Move up", R.id.settings_position_up, 0}, {"↓", 0, 1, "Move down", R.id.settings_position_down, 2}};
        for (Object[] k : arrows) {
            int dx = (int) k[1], dy = (int) k[2], row = (int) k[5];
            // each key fills its share of the capsule, so the cross ends at the column's foot (centred 48 dp keys left a third's margin under ↓)
            View arrow = key(kit, rows[row], (String) k[0], (int) k[4], name + kit.ui.tr((String) k[3]), row == 1 ? 0 : -1, -1);
            kit.repeating(arrow, () -> nudge.accept(dx, dy));
        }
        restore.setOnClickListener(v -> reset.run());
        kit.repeating(plus, bigger);
        kit.repeating(minus, smaller);
        // The part's box comes with the preview's layout: a page built before it (Settings recreated) starts off and
        // turns on here. This runs after every layout, so only a change is set (diag 47210425472: a setText each time
        // laid the page out forever).
        Runnable show = () -> {
            RailValue at = read.get();
            boolean on = at != null;
            set(label, kit.ui.tr(on ? at.label : "Size"));
            set(value, on ? figure(at.size, at.unit) : "–");
            set(xy, on ? "x " + at.x + "\ny " + at.y : unavailable);
            SettingsKit.usable(col, on); // the same values each time: no change, no new layout
        };
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(kit.ui.dp(96), -1);
        if (id == R.id.personalize_rail) lp.setMargins(0, preview.getPaddingTop(), 0, preview.getPaddingBottom()); // level with the phone's frame
        lp.setMarginStart(kit.ui.dp(16));
        lp.setMarginEnd(kit.ui.dp(16));
        ((LinearLayout) preview.getParent()).addView(rail, lp);
        show.run();
        preview.afterFit(show);
    }

    /** The button keeps its own page, with the same column and More sheet as Customize. */
    void button() {
        TextView hint = kit.text(kit.ui.tr("Drag the button or use the arrows."), 13, kit.ui.pal().veilText);
        hint.setId(R.id.button_hint);
        hint.setPadding(kit.ui.dp(16), kit.ui.dp(4), kit.ui.dp(16), kit.ui.dp(8));
        // the button's steps and drags say what they did here, as the parts' (a refused one: who stopped it)
        hint.setLines(2); // always two: a second line coming would move the preview under a drag
        hint.setEllipsize(TextUtils.TruncateAt.END);
        hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        hintView = hint;
        kit.pinned.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        kit.toggle(kit.box, kit.ui.tr("Show the Ganimede button"), null, "fab", false, kit::render).setId(R.id.settings_button_toggle);
        // the button page's row: "More for" it and, at its end, what it holds; it opens the button's options in a sheet from the bottom
        String name = kit.ui.tr("Ganimede button"), title = kit.ui.f("More for %s", name), summary = kit.ui.tr("Icon · Gestures");
        LinearLayout row = new LinearLayout(kit.activity());
        row.setId(R.id.button_more);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(kit.ui.dp(48));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(kit.ui.pal().ripple), null, new ColorDrawable(Colors.WHITE)));
        row.setContentDescription(title + ". " + summary);
        row.setOnClickListener(v -> more(name, look::button));
        TextView heading = kit.text(title, 16, kit.ui.pal().text);
        TextView what = kit.text(summary, 13, kit.ui.pal().veilText);
        LinearLayout words = new LinearLayout(kit.activity()) {
            @Override protected void onMeasure(int w, int h) {
                boolean stacked = MoreRow.stacked(heading.getPaint().measureText(title), what.getPaint().measureText(summary),
                        kit.ui.dp(12), MeasureSpec.getSize(w));
                int orientation = stacked ? VERTICAL : HORIZONTAL;
                if (getOrientation() != orientation) {
                    setOrientation(orientation);
                    heading.setLayoutParams(new LinearLayout.LayoutParams(stacked ? -1 : -2, -2));
                    what.setLayoutParams(new LinearLayout.LayoutParams(stacked ? -1 : 0, -2, stacked ? 0 : 1));
                    what.setPaddingRelative(stacked ? 0 : kit.ui.dp(8), 0, kit.ui.dp(4), 0);
                    what.setGravity(stacked ? Gravity.START : Gravity.END);
                }
                super.onMeasure(w, h);
            }
        };
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        words.addView(what, new LinearLayout.LayoutParams(-1, -2));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(kit.text("›", 16, kit.ui.pal().veilText));
        kit.box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        rail(R.id.button_rail, name + ": ", kit.prefs().getBoolean("left_handed", false),
                () -> preview.buttonSize(ButtonSize.step(preview.buttonSizeDp(), 1)),
                () -> preview.buttonSize(ButtonSize.step(preview.buttonSizeDp(), -1)),
                preview::buttonReset, preview::buttonNudge, () -> {
                    Magnets.Box b = preview.home.buttonBox();
                    return preview.fab.getVisibility() != View.VISIBLE || b == null ? null : new RailValue("Size", b.w(), " dp", b.x(), b.y());
                }, "x –\ny –");
        if (more != null && more.isShowing()) options(look::button);
    }

    /** A number in big figures with its unit small after it. */
    private static CharSequence figure(int v, String unit) {
        SpannableString s = new SpannableString(v + unit);
        s.setSpan(new RelativeSizeSpan(.4f), String.valueOf(v).length(), s.length(), 0);
        return s;
    }

    /**
     * The head of the 194 column, the folder sheet's too (issue 201): what is sized, its value in big figures and the capsule
     * of + over − (64 dp keys); returns {name, value, +, −}.
     */
    static View[] head(SettingsKit kit, LinearLayout col, String bigger, String smaller) {
        TextView label = kit.text("", 13, kit.ui.pal().veilText);
        label.setId(R.id.magnet_title);
        col.addView(label);
        TextView value = kit.text("", 40, kit.ui.pal().text);
        value.setId(R.id.magnet_size_value);
        value.setTypeface(Ui.font(kit.activity(), "monospace"));
        value.setGravity(Gravity.CENTER);
        value.setMaxLines(1);
        value.setAutoSizeTextTypeUniformWithConfiguration(13, 40, 1, TypedValue.COMPLEX_UNIT_SP);
        col.addView(value, new LinearLayout.LayoutParams(-1, -2));
        int step = kit.ui.dp(64);
        LinearLayout pill = capsule(kit, col, -2, 0);
        View plus = key(kit, pill, "+", R.id.magnet_size_plus, bigger, -1, step);
        View divider = new View(kit.activity());
        divider.setBackgroundColor(kit.ui.pal().line);
        pill.addView(divider, new LinearLayout.LayoutParams(-1, Math.max(1, kit.ui.dp(1))));
        View minus = key(kit, pill, "−", R.id.magnet_size_minus, smaller, -1, step);
        return new View[]{label, value, plus, minus};
    }

    /** A rounded faint capsule in the column, {@code h} px high (-2: as its keys) or, when 0, taking the room that is left (its weight). */
    private static LinearLayout capsule(SettingsKit kit, LinearLayout col, int h, float weight) {
        LinearLayout c = new LinearLayout(kit.activity());
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(kit.ui.round(kit.ui.pal().faint, 28));
        col.addView(c, new LinearLayout.LayoutParams(-1, h, weight));
        return c;
    }

    /** A key of the column, {@code w} × {@code h} px (w 0: a share of the row; -1: all of it): the column turns it off while no part is picked. */
    static View key(SettingsKit kit, LinearLayout row, String glyph, int id, String description, int w, int h) {
        FrameLayout k = kit.glyphButton(glyph, 0, description);
        k.setId(id);
        row.addView(k, new LinearLayout.LayoutParams(w, h, w == 0 ? 1 : 0));
        return k;
    }

    private static void set(TextView t, CharSequence text) {
        if (!text.toString().contentEquals(t.getText())) t.setText(text);
    }
}
