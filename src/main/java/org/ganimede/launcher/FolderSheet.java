package org.ganimede.launcher;

import org.ganimede.launcher.core.ClockFit;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.FolderLook.Knob;
import org.ganimede.launcher.core.MoreRow;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.function.Supplier;

/**
 * "Customize folder" in the Fader style of issue 194 (issue 201): a bottom sheet with the folder's live preview, the 194
 * column on the value the picked tile names, five tiles (opacity, columns, rows, labels, icons), the background colours
 * and two pills. The same sheet edits one folder (its JSON) or every folder (Settings › Customize › Folders, folder_*).
 */
final class FolderSheet {
    /** Where the sheet reads and writes, by a folder's JSON key ("alpha", "cols"…). */
    interface Level {
        /** The level's own value, null while it inherits. */
        Integer own(String key);

        /** {@code value} under every key, in one write; null takes them away. */
        void put(Integer value, String... keys);
    }

    /** Every folder's values: FolderLook's "folder_" + key settings. */
    private record Every(SharedPreferences prefs) implements Level {
        @Override public Integer own(String key) {
            return prefs.contains("folder_" + key) ? prefs.getInt("folder_" + key, 0) : null;
        }

        @Override public void put(Integer value, String... keys) {
            SharedPreferences.Editor e = prefs.edit();
            for (String key : keys) Prefs.put(e, "folder_" + key, value);
            e.apply();
        }
    }

    private static final String BACKGROUND = "bg";
    private static final String[] ALL = {BACKGROUND, Knob.OPACITY.key, Knob.COLUMNS.key, Knob.ROWS.key, Knob.LABEL.key, Knob.ICON.key};
    private static final int[] TILES = {R.id.folder_fader_opacity, R.id.folder_fader_columns, R.id.folder_fader_rows,
            R.id.folder_fader_label, R.id.folder_fader_icon};

    private final SettingsKit kit;
    private final Level folder; // one folder's own values; null on the folders' sheet
    private final Every every;
    private final Supplier<View> card;
    private final int general; // the general icon size, the icons' size when no folder sets it
    private final LinearLayout content;
    private final Motion sheet;
    private Knob knob = Knob.COLUMNS;
    private FrameLayout preview;
    private TextView figure;
    private View reset;
    private final TextView[] values = new TextView[TILES.length];
    private final View[] tiles = new View[TILES.length];

    /** One folder's sheet: {@code folder} is its JSON, {@code card} its pop-up's card as the Home draws it. */
    static void show(SettingsKit kit, String title, Level folder, Supplier<View> card) {
        new FolderSheet(kit, title, folder, new Layout(kit.activity(), kit.prefs()).iconSize(), card);
    }

    /** Settings › Customize › More › Folders: the sheet on every folder's values, a sample folder in the preview. */
    static void global(SettingsKit kit) {
        int general = new Layout(kit.activity(), kit.prefs()).iconSize();
        new FolderSheet(kit, kit.ui.tr("Folders"), null, general, () -> Folders.sample(kit.ui, general));
    }

    private FolderSheet(SettingsKit kit, String title, Level folder, int general, Supplier<View> card) {
        this.kit = kit;
        this.folder = folder;
        this.general = general;
        this.card = card;
        every = new Every(kit.prefs());
        LinearLayout box = Sheets.box(kit.ui, title);
        content = new LinearLayout(kit.activity());
        content.setId(R.id.folder_look_content);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(kit.ui.dp(4), 0, kit.ui.dp(4), 0); // 16 dp from the sheet's sides, as in the design
        box.addView(content);
        draw(View.NO_ID);
        sheet = Motion.sheet(kit.ui, box);
        if (kit.activity() instanceof Ui.Owner owner) owner.own(sheet); // it goes with the screen (rotation)
        sheet.show();
    }

    /** Where the sheet writes: the folder's JSON, or every folder's settings. */
    private Level level() { return folder != null ? folder : every; }

    /** The folder's own value under {@code key}; none on the folders' sheet, whose values are every folder's. */
    private Integer own(String key) { return folder == null ? null : folder.own(key); }

    /** What the tile of {@code k} shows: the folder's own value, else every folder's, else Ganimede's. */
    private int value(Knob k) {
        Integer own = own(k.key), all = every.own(k.key);
        int[] d = FolderControls.defaults(kit.prefs(), kit.ui.light());
        return switch (k) {
            case OPACITY -> own != null ? own : d[1];
            case COLUMNS -> own != null ? own : d[2];
            case ROWS -> FolderLook.rows(own, all);
            case LABEL -> FolderLook.labelScale(own, all);
            case ICON -> FolderLook.icon(own, all, general);
        };
    }

    /**
     * The whole sheet again: at the start and after a tap that changes what it shows (a tile, a colour, the defaults);
     * TalkBack's focus goes to the new view {@code focus} (an id; NO_ID: none).
     */
    private void draw(int focus) {
        content.removeAllViews();
        int width = kit.activity().getResources().getDisplayMetrics().widthPixels - kit.ui.dp(32); // inside the sheet's sides
        LinearLayout top = new LinearLayout(kit.activity());
        preview = new Preview(kit);
        top.addView(preview, new LinearLayout.LayoutParams(Math.min(kit.ui.dp(268), width - kit.ui.dp(112)), -1));
        rail(top);
        content.addView(top, new LinearLayout.LayoutParams(-1, -2));
        tiles(width);
        Integer bg = own(BACKGROUND);
        FolderControls.colours(kit, content, bg != null ? bg : FolderControls.defaults(kit.prefs(), kit.ui.light())[0], v -> {
            level().put(v, BACKGROUND);
            draw(View.NO_ID);
        });
        if (folder == null) kit.para(content, kit.ui.tr("Pop-up folders can hold apps and widgets; the Ganimede button has its own. Long-press an empty part of the home screen to make one."),
                14, kit.ui.pal().subText).setId(R.id.folder_hint);
        pills(width);
        show();
        View focused = content.findViewById(focus);
        if (focused != null) focused.post(() -> focused.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null));
    }

    /** The 194 column (SettingsBricks.head) on the picked value: its name, its figure, − and + (a hold repeats), ↻ under them. */
    private void rail(LinearLayout top) {
        LinearLayout col = new LinearLayout(kit.activity());
        col.setId(R.id.folder_rail);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        String name = kit.ui.tr(knob.title);
        ArrayList<View> keys = new ArrayList<>();
        View[] head = SettingsBricks.head(kit, col, keys, name + ": " + kit.ui.tr("Increase"), name + ": " + kit.ui.tr("Decrease"));
        TextView title = (TextView) head[0];
        title.setText(name);
        title.setGravity(Gravity.CENTER);
        figure = (TextView) head[1];
        title.setIncludeFontPadding(false); // name, figure, keys and ↻ within the preview's 248 dp, as designed
        figure.setIncludeFontPadding(false);
        figure.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); // TalkBack reads each step
        kit.repeating(head[2], () -> step(1));
        kit.repeating(head[3], () -> step(-1));
        reset = SettingsBricks.key(kit, col, keys, "reset", R.id.settings_position_reset, name + ": " + kit.ui.tr("Default size"),
                kit.ui.dp(48), kit.ui.dp(48));
        reset.setOnClickListener(v -> kit.askDefaultSize(() -> {
            level().put(null, Knob.ICON.key);
            show();
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(kit.ui.dp(96), -1);
        lp.setMarginStart(kit.ui.dp(16));
        top.addView(col, lp);
    }

    /** The five tiles, equal and 6 dp apart, in one row or, when their names do not fit (a large font), in more (tileRows). */
    private void tiles(int width) {
        Knob[] all = Knob.values();
        TextView probe = kit.text("", 12, 0); // the tiles' names, as SettingsKit.tile draws them fitted
        float need = 0;
        for (Knob k : all) need = Math.max(need, probe.getPaint().measureText(kit.ui.tr(k.title)));
        int gap = kit.ui.dp(6), at = 0;
        for (int n : FolderLook.tileRows(all.length, width, (int) Math.ceil(need) + kit.ui.dp(8), gap)) {
            LinearLayout row = new LinearLayout(kit.activity());
            for (int i = 0; i < n; i++, at++) {
                Knob k = all[at];
                values[at] = kit.text("", 17, kit.ui.accentText());
                values[at].setGravity(Gravity.CENTER);
                int id = TILES[at];
                View tile = tiles[at] = kit.tile(values[at], kit.ui.tr(k.title), null, k == knob, true, () -> {
                    knob = k;
                    draw(id);
                });
                tile.setId(id);
                tile.setMinimumHeight(kit.ui.dp(64));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
                if (i > 0) lp.setMarginStart(gap);
                row.addView(tile, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = at == n ? kit.ui.dp(12) : gap;
            content.addView(row, lp);
        }
    }

    /** "Use the defaults" and "Close" at the two ends of a row, or one above the other at the end when they do not fit. */
    private void pills(int width) {
        TextView defaults = kit.pill(kit.ui.tr("Use the defaults"), () -> {
            level().put(null, ALL);
            draw(R.id.folder_look_defaults);
        });
        defaults.setId(R.id.folder_look_defaults);
        TextView close = kit.pill(kit.ui.tr("Close"), () -> sheet.dismiss());
        close.setId(R.id.folder_look_close);
        defaults.measure(0, 0);
        close.measure(0, 0);
        boolean stacked = MoreRow.stacked(defaults.getMeasuredWidth(), close.getMeasuredWidth(), kit.ui.dp(8), width);
        LinearLayout row = new LinearLayout(kit.activity());
        row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.addView(defaults);
        if (!stacked) row.addView(new View(kit.activity()), new LinearLayout.LayoutParams(0, 0, 1));
        row.addView(close);
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** One step of the picked value: saved, then shown; at its end nothing changes and nothing is saved. */
    private void step(int dir) {
        int now = value(knob), maxRows = knob == Knob.ROWS ? Folders.maxRows(kit.ui, value(Knob.ICON), value(Knob.LABEL), value(Knob.COLUMNS)) : 0;
        int next = knob.step(now, dir, maxRows);
        if (next == now) return;
        level().put(next, knob.key);
        show();
    }

    /** The values as saved: the column's figure, each tile's value and what TalkBack says of it, ↻, the preview. */
    private void show() {
        for (Knob k : Knob.values()) {
            String shown = kit.ui.tr(k.shown(value(k)));
            values[k.ordinal()].setText(shown);
            tiles[k.ordinal()].setContentDescription(kit.ui.tr(k.title) + ", " + shown);
            if (k == knob) figure.setText(shown);
        }
        boolean on = knob.resettable(level().own(Knob.ICON.key));
        reset.setEnabled(on);
        reset.setAlpha(on ? 1 : .35f);
        preview.removeAllViews();
        preview.addView(card.get());
    }

    /** The live preview: the pop-up's card measured as the Home measures it (Folders.cardSpecs), scaled down into a rounded frame. */
    private static final class Preview extends FrameLayout {
        private final int[] specs;
        private final int inset;

        Preview(SettingsKit kit) {
            super(kit.activity());
            setId(R.id.folder_look_preview);
            specs = Folders.cardSpecs(kit.ui);
            inset = kit.ui.dp(16);
            GradientDrawable frame = kit.round(kit.ui.pal().faint, 28);
            frame.setStroke(Math.max(1, kit.ui.dp(1)), kit.ui.pal().line);
            setBackground(frame);
            setClipToOutline(true);
            setMinimumHeight(kit.ui.dp(248)); // or as tall as the column beside it, at a large font
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); // a picture: the tiles say the values
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : getMinimumHeight());
            if (getChildCount() > 0) getChildAt(0).measure(specs[0], specs[1]);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            if (getChildCount() == 0) return;
            View card = getChildAt(0);
            int w = card.getMeasuredWidth(), h = card.getMeasuredHeight(), left = (getWidth() - w) / 2, top = (getHeight() - h) / 2;
            card.layout(left, top, left + w, top + h);
            float scale = ClockFit.scale(w, getWidth() - 2f * inset, h, getHeight() - 2f * inset);
            card.setPivotX(w / 2f);
            card.setPivotY(h / 2f);
            card.setScaleX(scale);
            card.setScaleY(scale);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; } // its apps are a picture here, not to open
    }
}
