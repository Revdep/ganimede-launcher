package org.ganimede.launcher;

import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.EventList;
import org.ganimede.launcher.core.History;
import org.ganimede.launcher.core.Preferences;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.SystemClock;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Customize page: its pills select the whole screen, one home brick, the theme or the folders.
 */
final class SettingsBricks {
    private static final Set<String> KEYS = Preferences.UNDO_KEYS;

    private final SettingsKit kit;
    private final SettingsPages pages;
    private final SettingsLook look;
    private final SettingsSamples samples;
    private final SettingsPreview preview;
    private final TextView undo; // in the top bar, shown while there is something to undo
    /** Undo for this page, while it is open: its settings as they were before each gesture. */
    private History<Map<String, Object>> history;
    private final SharedPreferences.OnSharedPreferenceChangeListener watch = (sp, k) -> {
        if (history == null || !KEYS.contains(k)) return;
        history.changed(now(), SystemClock.uptimeMillis());
        showUndo();
    };
    /** The brick whose controls show (a Brick id), or Brick.SCREEN. */
    private String picked = Brick.SCREEN;

    SettingsBricks(SettingsKit kit, SettingsPages pages, SettingsLook look, SettingsSamples samples, SettingsPreview preview, TextView undo) {
        this.kit = kit;
        this.pages = pages;
        this.look = look;
        this.samples = samples;
        this.preview = preview;
        this.undo = undo;
        kit.prefs().registerOnSharedPreferenceChangeListener(watch);
    }

    void stop() {
        kit.prefs().unregisterOnSharedPreferenceChangeListener(watch);
    }

    /** The undo steps, for the screen Android builds in place of this one (rotation); null while the page is closed. */
    History<Map<String, Object>> history() { return history; }

    /** Takes over the undo steps of the screen this one replaces. */
    void adopt(History<Map<String, Object>> steps) { history = steps; }

    /** Undo covers what is done on this page, from the moment it opens. */
    void track(boolean open) {
        if (!open) history = null;
        else if (history == null) history = new History<>(now(), 30, 700);
        undo.setText(kit.ui.tr("Undo"));
        undo.setContentDescription(kit.ui.tr("Undo"));
        showUndo();
    }

    void undo() {
        if (history == null || !history.canUndo()) return;
        Map<String, Object> was = history.undo(SystemClock.uptimeMillis());
        SharedPreferences.Editor e = kit.prefs().edit();
        for (String k : KEYS) if (was.containsKey(k)) Prefs.put(e, k, was.get(k)); else e.remove(k);
        e.apply();
        kit.render();
    }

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
        Brick[] all = preview.edit.bricks; // the preview's own, so each knows where it is drawn
        List<String[]> pills = Bricks.pills(kit.ui::tr, T.locale(kit.activity()));
        if (pills.stream().noneMatch(p -> p[0].equals(picked))) picked = Brick.SCREEN; // a pill that is gone
        Brick b = Brick.find(all, picked);
        boolean themes = picked.equals("look"), folders = picked.equals("folders");
        boolean special = themes || folders;
        preview.edit.mode = special ? BrickOverlay.OFF : BrickOverlay.EDIT;
        preview.edit.selected = special ? Brick.SCREEN : picked;
        chips(pills);
        if (themes) { look.themes(); return; }
        if (folders) { look.folders(); return; }
        if (b == null) { screen(); return; }
        switch (b.id) {
            case "clock": clock(b); break;
            case "line": line(b); break;
            case "media": media(b); break;
            case "event": event(b); break;
            case "apps": apps(b); break;
            default: alphabet(b);
        }
    }

    /** The pills by name, always in view under the preview: another way to pick one. */
    private void chips(List<String[]> pills) {
        HorizontalScrollView hs = new HorizontalScrollView(kit.activity());
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(kit.activity());
        strip.setPadding(kit.ui.dp(12), kit.ui.dp(8), kit.ui.dp(12), kit.ui.dp(8));
        hs.addView(strip);
        for (String[] pill : pills) {
            String id = pill[0], title = pill[1];
            String name = kit.ui.tr(title);
            boolean on = id.equals(picked);
            TextView chip = kit.text(name, 15, on ? kit.ui.pal().text : kit.ui.pal().subText);
            switch (id) {
                case "folders" -> chip.setId(R.id.settings_folders);
                case "look" -> chip.setId(R.id.settings_themes);
                case "screen" -> chip.setId(R.id.settings_brick_screen);
                case "clock" -> chip.setId(R.id.settings_brick_clock);
                case "line" -> chip.setId(R.id.settings_brick_line);
                case "media" -> chip.setId(R.id.settings_brick_media);
                case "event" -> chip.setId(R.id.settings_brick_event);
                case "apps" -> chip.setId(R.id.settings_brick_apps);
                case "alpha" -> chip.setId(R.id.settings_brick_alpha);
            }
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(kit.ui.dp(48));
            chip.setPadding(kit.ui.dp(16), 0, kit.ui.dp(16), 0);
            GradientDrawable g = kit.round(on ? Colors.alpha(kit.ui.accent, 0x44) : kit.ui.pal().faint, 24);
            if (on) g.setStroke(kit.ui.dp(2), kit.ui.accent);
            chip.setBackground(new RippleDrawable(ColorStateList.valueOf(kit.ui.pal().ripple), g, null));
            SettingsKit.selectable(chip, on);
            chip.setOnClickListener(v -> { picked = id; kit.render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(kit.ui.dp(4), 0, kit.ui.dp(4), 0);
            strip.addView(chip, lp);
            if (on) hs.post(() -> hs.scrollTo(Math.max(0, chip.getLeft() - kit.ui.dp(40)), 0)); // the picked one in view
        }
        kit.pinned.addView(hs, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---- one brick each

    private void clock(Brick b) {
        LinearLayout c = kit.card("Position and size");
        position(c, b);
        kit.sub(c, kit.ui.tr("Line it up"));
        kit.tiles(c, 3, -1, kit.tr(new String[]{"Left", "Centre", "Right"}), null, i -> align(b, i));
        kit.slider(c, kit.ui.tr("Clock size (%)"), b.ksize, b.smin, b.smax, b.sdef, b.sstep);
        c.getChildAt(c.getChildCount() - 1).setId(R.id.settings_clock_size);
        c = kit.card("Inside this brick");
        look.clockChoices(c);
    }

    private void line(Brick b) {
        LinearLayout c = kit.card("Position and size");
        position(c, b);
        textSize(c, b, R.id.settings_line_size);
        outlook(kit.card("Inside this brick"));
    }

    /** The media player: where it sits, its text size, and its switches (the player, the music apps). */
    private void media(Brick b) {
        LinearLayout c = kit.card("Position and size");
        position(c, b);
        textSize(c, b, R.id.settings_media_size);
        pages.music(kit.card("Music"));
    }

    /** The text size of a brick on the shared slider; its row is {@code id}. */
    private void textSize(LinearLayout c, Brick b, int id) {
        kit.slider(c, kit.ui.tr("Text size (sp)"), b.ksize, b.smin, b.smax, b.sdef);
        c.getChildAt(c.getChildCount() - 1).setId(id);
    }

    /** The calendar section: the switch, where it sits, its text size and its background, all on the shared controls. */
    private void event(Brick b) {
        pages.eventSwitch(kit.card(), R.id.settings_event_enabled, null);
        LinearLayout c = kit.card("Position and size");
        position(c, b);
        textSize(c, b, R.id.settings_event_size);
        c = kit.card("Background");
        FolderControls.keyed(kit, c, EventList.BACKGROUND_KEY, EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA, kit::refresh);
        c.getChildAt(c.getChildCount() - 1).setId(R.id.settings_event_alpha); // the opacity row, last as no columns follow
    }

    private void apps(Brick b) {
        LinearLayout c = kit.card("Position and size");
        position(c, b);
        kit.slider(c, kit.ui.tr("Icon size"), b.ksize, b.smin, b.smax, b.sdef, b.sstep);
        kit.para(c, kit.ui.tr("Apps move sideways up to the alphabet, never under it."), 14, kit.ui.pal().subText);
        c = kit.card("Inside this brick");
        kit.slider(c, kit.ui.tr("Space between apps"), "fav_gap", 0, 32, 8);
        labels(c);
        kit.slider(c, kit.ui.tr("Apps column: most of the screen it takes (%)"), "list_apps_h", 20, 95, 58);
    }

    private void alphabet(Brick b) {
        LinearLayout c = kit.card();
        kit.toggle(c, kit.ui.tr("Show the alphabet"), kit.ui.tr("Touch the letters to jump through your apps"), "alpha_home", true, kit::render);
        c = kit.card("Position and size");
        position(c, b);
        kit.slider(c, kit.ui.tr("Letter size"), b.ksize, b.smin, b.smax, b.sdef);
        c = kit.card("Inside this brick");
        kit.sub(c, kit.ui.tr("Letter colour"));
        int[] accents = SettingsLook.accents(), tints = new int[accents.length + 1];
        String[] accentNames = SettingsLook.accentNames(), names = new String[tints.length];
        names[0] = kit.ui.tr("Same as the text");
        for (int i = 1; i < tints.length; i++) { tints[i] = accents[i - 1]; names[i] = kit.ui.tr(accentNames[i - 1]); }
        kit.tiles(c, tints.length, Choices.index(tints, kit.prefs().getInt("alpha_tint", 0)), names,
                i -> i == 0 ? samples.aa(!kit.ui.light(), kit.ui.face) : samples.swatch(tints[i]), i -> kit.put("alpha_tint", tints[i]));
        kit.para(c, kit.ui.tr("The alphabet answers touches inside its column, even when hidden. The very edge stays free for Back."), 14, kit.ui.pal().subText);
    }

    /** No brick picked: what belongs to the whole screen. */
    private void screen() {
        LinearLayout c = kit.card();
        kit.para(c, kit.ui.tr("Your home screen is made of bricks. Touch one in the preview to pick it, drag it to move it, pull its round knob to size it."), 14, kit.ui.pal().subText);
        c = kit.card("Whole screen");
        kit.slider(c, kit.ui.tr("Bottom edge: lift everything"), "home_bottom", 4, 420, 64);
        kit.toggle(c, kit.ui.tr("Left-hand use (mirrored)"), kit.ui.tr("Alphabet on the left, everything aligned to the right"), "left_handed", false, kit::render);
        kit.toggle(c, kit.ui.tr("Hide status bar"), null, "hide_status_bar", false, kit::render);
        kit.toggle(c, kit.ui.tr("Allow home screen rotation"), null, "rotate", false, null);
        c = kit.card("Wallpaper");
        int[] dims = {0, 35, 60, 85};
        String[] names = kit.tr(new String[]{"Off", "Light", "Medium", "Strong"});
        kit.sub(c, kit.ui.tr("Darken the wallpaper on the home screen"));
        kit.tiles(c, dims.length, Choices.index(dims, kit.prefs().getInt("dim_home", 0)), names,
                i -> samples.dimTile(dims[i]), i -> kit.put("dim_home", dims[i]));
        kit.sub(c, kit.ui.tr("Dim the wallpaper behind the app list"));
        kit.tiles(c, dims.length, Choices.index(dims, kit.prefs().getInt("dim", 60)), names,
                i -> samples.dimTile(dims[i]), i -> kit.put("dim", dims[i]));
    }

    // ---- shared controls

    private void outlook(LinearLayout c) {
        kit.toggle(c, kit.ui.tr("Show date"), null, "show_date", true, kit::render);
        kit.toggle(c, kit.ui.tr("Show weather"), null, "show_weather", true, kit::render);
        kit.toggle(c, kit.ui.tr("Show battery percentage"), null, "show_battery", false, kit::render);
    }

    private void labels(LinearLayout c) {
        kit.toggle(c, kit.ui.tr("Hide app names of favourites"), null, "hide_labels", false, kit::render);
        kit.slider(c, kit.ui.tr("App name size (%)"), "label_scale", 60, 150, 100);
    }

    /**
     * Where a brick sits, to the dp: four arrows that move it 4 dp a press (and keep going while held), where it is
     * now, and a reset. The preview's drag does the same thing faster; the arrows finish the job exactly.
     */
    private void position(LinearLayout card, Brick b) {
        String name = kit.ui.tr(b.title);
        int right = b.right(kit.prefs());
        LinearLayout col = new LinearLayout(kit.activity());
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = kit.text(kit.ui.tr("Position"), 17, kit.ui.pal().text);
        title.setId(R.id.settings_position_title);
        col.addView(title);
        TextView value = kit.text("", 14, kit.ui.pal().subText);
        value.setId(R.id.settings_position_value);
        col.addView(value);
        GridLayout controls = new GridLayout(kit.activity());
        LinearLayout r = new LinearLayout(kit.activity()) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                col.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int room = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE
                        : Math.max(0, MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight());
                int target = kit.ui.dp(48), count = controls.getChildCount();
                // Like the kit's sliders, put controls below the heading when they would squeeze its text.
                boolean beside = col.getMeasuredWidth() + count * target <= room;
                setOrientation(beside ? HORIZONTAL : VERTICAL);
                LinearLayout.LayoutParams textParams = (LinearLayout.LayoutParams) col.getLayoutParams();
                textParams.width = beside ? 0 : LayoutParams.MATCH_PARENT;
                textParams.weight = beside ? 1 : 0;
                int columns = Math.max(1, Math.min(count, room / target));
                if (controls.getColumnCount() != columns) controls.setColumnCount(columns);
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        r.setId(R.id.settings_position_row);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(kit.ui.dp(20), kit.ui.dp(10), kit.ui.dp(12), kit.ui.dp(10));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(controls, new LinearLayout.LayoutParams(-2, -2));
        Runnable show = () -> value.setText(String.format(java.util.Locale.ROOT, "x %+d · y %+d dp", (b.x(kit.prefs()) - b.xdef) * right, b.y(kit.prefs())));
        show.run();
        // {glyph, rotation, dx, dy, description}
        Object[][] keys = {{"up", -90f, -1, 0, "Move left"}, {"up", 0f, 0, -1, "Move up"}, {"down", 0f, 0, 1, "Move down"},
                {"up", 90f, 1, 0, "Move right"}, {"reset", 0f, 0, 0, "Reset position"}};
        for (Object[] k : keys) {
            int dx = (int) k[2], dy = (int) k[3];
            Runnable step = () -> {
                SharedPreferences.Editor e = kit.prefs().edit();
                int[] to = Bricks.arrow(b.spec, b.x(kit.prefs()), b.y(kit.prefs()), dx, dy, kit.prefs().getBoolean("left_handed", false));
                if (dx == 0 && dy == 0) e.remove(b.kx).remove(b.ky);
                else { if (dx != 0) e.putInt(b.kx, to[0]); if (dy != 0) e.putInt(b.ky, to[1]); }
                e.putString("last_moved", b.ky); // this brick goes where asked and pushes its neighbours
                e.apply();
                show.run();
                preview.afterFit(show); // after the preview fits it, show where it really is
                preview.refresh();
            };
            View button = kit.glyphButton((String) k[0], (float) k[1], name + ": " + kit.ui.tr((String) k[4]));
            if (dx < 0) button.setId(R.id.settings_position_left);
            if (dx > 0) button.setId(R.id.settings_position_right);
            if (dy < 0) button.setId(R.id.settings_position_up);
            if (dy > 0) button.setId(R.id.settings_position_down);
            if (dx == 0 && dy == 0) button.setId(R.id.settings_position_reset);
            if (dx == 0 && dy == 0) button.setOnClickListener(v -> step.run()); else kit.repeating(button, step);
            controls.addView(button);
        }
        card.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Lines a brick up with the left limit of its column, the middle of the screen or the right limit. */
    private void align(Brick b, int where) {
        BrickOverlay edit = preview.edit;
        if (!b.shown) return;
        float dp = kit.activity().getResources().getDisplayMetrics().density;
        // Whole dp, rounded inward: a brick pushed a hair past its limit would wrap its text.
        int width = (int) Math.ceil(b.at.width() / dp), lo = (int) Math.ceil(edit.area.left / dp), hi = (int) Math.floor(edit.area.right / dp) - width;
        kit.put(b.kx, Bricks.align(b.spec, Math.round(b.at.left / dp), width, lo, hi, edit.getWidth() / dp / 2,
                where, b.x(kit.prefs()), kit.prefs().getBoolean("left_handed", false)));
    }
}
