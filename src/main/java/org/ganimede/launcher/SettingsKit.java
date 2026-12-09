package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.KeyRepeat;
import org.ganimede.launcher.core.SettingsOpen;
import org.ganimede.launcher.core.SliderSteps;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

/** The widgets every settings page is built from, added to the page being built; the look comes from ui, read per page. */
final class SettingsKit {
    static final int GOOD = 0xFF9FD3C7, BAD = 0xFFF28B82;
    /** A fitted tile's side padding, dp (issue 245: two lines hold five names at 360 dp); FolderSheet measures its tiles with it. */
    static final int FITTED_SIDE = 2;

    private final Activity a;
    private final SharedPreferences p;
    final Ui ui;
    final LinearLayout box, pinned;
    private final Runnable render, refresh;
    private final Consumer<Page> open;
    /** A slider's bar held by a finger, and what its lift runs (issue 222: Customize's undo takes the slide as one step). */
    private boolean sliding;
    private Runnable slid = () -> {};
    /** While a radio's or a tile's pick runs: marks that choice in place once it saves (choose). */
    private Runnable choosing;

    SettingsKit(Activity a, SharedPreferences p, Runnable render, Consumer<Page> open, Runnable refresh) {
        this.a = a;
        this.p = p;
        this.render = render;
        this.open = open;
        this.refresh = refresh;
        ui = new Ui(a, p);
        ui.read();
        box = new LinearLayout(a);
        pinned = new LinearLayout(a);
        pinned.setOrientation(LinearLayout.VERTICAL); // the controls under the preview (184: horizontal, the sheet got 0 px and laid out forever)
    }

    /** The screen the pages are built in (views, system services, permissions, results): pages ask for it here, as a Fragment asks its host. */
    Activity activity() { return a; }

    /** The settings every page reads; single writes go through save or put. */
    SharedPreferences prefs() { return p; }

    void render() { render.run(); }

    /** Redraws the preview only, leaving the page (and its focus) as it is. */
    void refresh() { refresh.run(); }

    void open(Page page) { open.accept(page); }

    boolean sliding() { return sliding; }

    void onSlid(Runnable r) { slid = r; }

    /**
     * Makes a button act once on a tap and keep acting while held (arrows that move a brick, the − and + of a slider), one
     * step at a time at Android's key-repeat pace (KeyRepeat). Nothing happens at the first touch: a finger that lands on
     * it and moves on is scrolling the page.
     */
    void repeating(View button, Runnable step) {
        repeating(button, step, null);
    }

    /** The same; while it repeats, {@code only} (unless null) leaves only its row on the sheet, as dragging its bar does. */
    private void repeating(View button, Runnable step, Sheets.OnlyRow only) {
        Runnable[] repeat = new Runnable[1];
        int[] held = new int[1]; // the repeats so far
        long[] down = new long[1];
        Runnable next = () -> button.postDelayed(repeat[0], Math.max(0, down[0] - SystemClock.uptimeMillis()
                + KeyRepeat.at(held[0] + 1, ViewConfiguration.getKeyRepeatTimeout(), ViewConfiguration.getKeyRepeatDelay())));
        repeat[0] = () -> {
            if (held[0] == 0 && only != null) only.hold(); // the first repeat: this finger holds
            held[0]++;
            button.getParent().requestDisallowInterceptTouchEvent(true); // from here on it's a hold, not a scroll
            step.run();
            next.run();
        };
        button.setOnClickListener(v -> step.run()); // one tap, from the finger (below) or an accessibility service
        button.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    held[0] = 0;
                    down[0] = ev.getDownTime();
                    v.setPressed(true);
                    next.run();
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    if (held[0] == 0) v.performClick(); // the click listener steps once, as for accessibility services
                    // fall through
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    v.removeCallbacks(repeat[0]);
                    if (held[0] > 0 && only != null) only.lift();
                    held[0] = 0;
                    break;
            }
            return true;
        });
    }

    /** A round 48 dp button showing a line icon (e.g. an arrow), or the mark itself when there's no such icon. */
    FrameLayout glyphButton(String glyph, float rotation, String description) {
        TextView icon = text(Glyph.has(glyph) ? "" : glyph, 26, ui.accentText());
        icon.setGravity(Gravity.CENTER);
        if (Glyph.has(glyph)) icon.setBackground(new InsetDrawable(new Glyph(glyph, ui.accentText()), ui.dp(9)));
        icon.setRotation(rotation);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout touch = new FrameLayout(a); // the icon itself takes no touches, so a hold reaches the button around it
        touch.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pal().ripple), null, oval(Colors.WHITE)));
        touch.addView(icon, new FrameLayout.LayoutParams(ui.dp(40), ui.dp(40), Gravity.CENTER));
        touch.setContentDescription(description);
        touch.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        return touch;
    }

    /**
     * A labelled slider for a whole-number setting, with − and + beside it for exact values (they repeat while
     * held); the preview follows at once.
     */
    void slider(LinearLayout card, String title, String key, int min, int max, int def) {
        slider(card, title, key, min, max, def, 1);
    }

    /** The same, in steps of {@code step} (an icon size: Bricks.STEP). */
    void slider(LinearLayout card, String title, String key, int min, int max, int def, int step) {
        keyedSlider(card, title, key, min, max, def, step, null);
    }

    /** The same in steps of 1; while a finger holds it, its sheet shows only it over the preview (Sheets.OnlyRow). */
    void heldSlider(LinearLayout card, String title, String key, int min, int max, int def) {
        keyedSlider(card, title, key, min, max, def, 1, key);
    }

    private void keyedSlider(LinearLayout card, String title, String key, int min, int max, int def, int step, String held) {
        sliderLine(card, title, p.getInt(key, def), min, max, step, held, v -> {
            if (p.getInt(key, def) == v) return;
            p.edit().putInt(key, v).apply();
            refresh.run();
        });
    }

    /** The same control for a value stored somewhere other than SharedPreferences. */
    void slider(LinearLayout card, String title, int current, int min, int max, IntConsumer pick) {
        slider(card, title, current, min, max, 1, pick);
    }

    /** The same control in steps of {@code step} from {@code min} (− and + move one step), e.g. 4 dp for a size. */
    void slider(LinearLayout card, String title, int current, int min, int max, int step, IntConsumer pick) {
        sliderLine(card, title, current, min, max, step, null, pick);
    }

    /**
     * A labelled whole-number setting with − and + beside its value (a hold repeats), in steps of {@code step} within
     * [min, max] (Bricks.step); the preview follows at once.
     */
    void stepper(LinearLayout card, String title, String key, int min, int max, int def, int step) {
        stepper(card, title, title, null, p.getInt(key, def), d -> {
            int now = p.getInt(key, def), next = Bricks.step(now, d, step, min, max);
            if (next != now) {
                p.edit().putInt(key, next).apply();
                refresh.run();
            }
            return next;
        });
    }

    /**
     * The same row for a value kept elsewhere: {@code move} gets -1 or +1 and gives back the value to show. {@code spoken}
     * names − and + for TalkBack; {@code line} (or null) goes under the title. Returns the row.
     */
    LinearLayout stepper(LinearLayout card, String title, String spoken, TextView line, int current, IntUnaryOperator move) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(ui.dp(20), ui.dp(6), ui.dp(12), ui.dp(6));
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.VERTICAL);
        head.addView(heading(title));
        if (line != null) {
            line.setId(R.id.settings_summary);
            head.addView(line);
        }
        r.addView(head, new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = valueView(String.valueOf(current));
        value.setGravity(Gravity.CENTER);
        value.setMinWidth(ui.dp(48));
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); // TalkBack reads the new value; there is no bar to say it
        FrameLayout[] pair = minusPlus(spoken, d -> value.setText(String.valueOf(move.applyAsInt(d))), null);
        r.addView(pair[0]);
        r.addView(value);
        r.addView(pair[1]);
        card.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    /** The heading of a setting's row. */
    private TextView heading(String title) {
        TextView heading = text(title, 17, ui.pal().text);
        heading.setId(R.id.settings_slider_title);
        return heading;
    }

    /** The value shown on a setting's row, in the accent. */
    private TextView valueView(String shown) {
        TextView value = text(shown, 15, ui.accentText());
        value.setId(R.id.settings_slider_value);
        return value;
    }

    /** The − and + of a setting's row (a hold repeats, and holds {@code only} unless null): {@code step} gets -1 or +1. */
    private FrameLayout[] minusPlus(String title, IntConsumer step, Sheets.OnlyRow only) {
        FrameLayout less = glyphButton("−", 0, title + ": " + ui.tr("Decrease")), more = glyphButton("+", 0, title + ": " + ui.tr("Increase"));
        less.setId(R.id.settings_slider_less);
        more.setId(R.id.settings_slider_more);
        repeating(less, () -> step.accept(-1), only);
        repeating(more, () -> step.accept(1), only);
        return new FrameLayout[]{less, more};
    }

    /**
     * A stepped slider for a value that can inherit ({@code own} null: not set, the slider shows {@code inherited}): beside it
     * a reset button, there only while the value is its own, asks before {@code reset} takes it away.
     */
    void inheritingSlider(LinearLayout card, String title, Integer own, int inherited, int min, int max, int step,
            IntConsumer pick, Runnable reset) {
        FrameLayout[] button = new FrameLayout[1]; // made after the slider, shown by its first move
        LinearLayout line = sliderLine(card, title, own != null ? own : inherited, min, max, step, null, v -> {
            pick.accept(v);
            button[0].setVisibility(View.VISIBLE);
        });
        button[0] = glyphButton("reset", 0, title + ": " + ui.tr("Default size"));
        button[0].setId(R.id.settings_slider_reset);
        button[0].setVisibility(own != null ? View.VISIBLE : View.INVISIBLE); // invisible, not gone: the slider keeps its width
        button[0].setOnClickListener(v -> askDefaultSize(reset));
        line.addView(button[0]);
    }

    /** "Reset to default size?": {@code reset} on Yes. */
    void askDefaultSize(Runnable reset) {
        android.app.AlertDialog dialog = Ui.dialog(a).setMessage(ui.tr("Reset to default size?"))
                .setPositiveButton(ui.tr("Yes"), (d, w) -> reset.run()).setNegativeButton(ui.tr("No"), null).show();
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setId(R.id.ask_positive);
        dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).setId(R.id.ask_negative);
    }

    /**
     * The slider's row; while a finger holds the bar, − or + of a {@code held} key (null: none) only this row shows on its
     * sheet. Returns its line (−, bar, +) for a button beside it.
     */
    private LinearLayout sliderLine(LinearLayout card, String title, int current, int min, int max, int step, String held, IntConsumer pick) {
        int steps = SliderSteps.count(min, max, step), at = SliderSteps.index(current, min, max, step);
        IntFunction<String> shown = v -> String.valueOf(SliderSteps.value(min, step, v));
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(ui.dp(20), ui.dp(12), ui.dp(12), ui.dp(4));
        Sheets.OnlyRow only = held == null ? null : new Sheets.OnlyRow(r, held);
        LinearLayout head = new LinearLayout(a);
        head.setPadding(0, 0, ui.dp(8), 0);
        head.addView(heading(title), new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = valueView(shown.apply(at));
        head.addView(value);
        r.addView(head);
        SeekBar bar = new SeekBar(a);
        IntConsumer show = v -> { // TalkBack says what the row shows, a named step too, not the bar's percent
            value.setText(shown.apply(v));
            if (Build.VERSION.SDK_INT >= 30) bar.setStateDescription(value.getText());
        };
        show.accept(at);
        bar.setId(R.id.settings_slider);
        bar.setMax(steps);
        bar.setProgress(at);
        bar.setProgressTintList(ColorStateList.valueOf(ui.accent));
        bar.setThumbTintList(ColorStateList.valueOf(ui.accent));
        bar.setContentDescription(title);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                show.accept(v);
                pick.accept(SliderSteps.value(min, step, v));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {
                sliding = true;
                if (only != null) only.hold();
            }
            @Override public void onStopTrackingTouch(SeekBar s) { // the finger lifted, or the gesture was cancelled
                sliding = false;
                if (only != null) only.lift();
                slid.run();
            }
        });
        LinearLayout line = new LinearLayout(a);
        line.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout[] pair = minusPlus(title, d -> bar.setProgress(bar.getProgress() + d), only);
        line.addView(pair[0]);
        line.addView(bar, new LinearLayout.LayoutParams(0, ui.dp(48), 1));
        line.addView(pair[1]);
        r.addView(line);
        card.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return line;
    }

    String[] tr(String[] en) {
        String[] out = new String[en.length];
        for (int i = 0; i < en.length; i++) out[i] = ui.tr(en[i]);
        return out;
    }

    TextView text(CharSequence s, float sp, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    /** Small-caps section label in the accent colour, readable on the veil over any wallpaper. */
    TextView label(String en) {
        TextView t = text(ui.tr(en).toUpperCase(T.locale(a)), 13, Colors.readableOn(ui.accent, ui.pal().scrimWorst));
        t.setLetterSpacing(0.12f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(ui.dp(8), ui.dp(16), ui.dp(8), ui.dp(8));
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        box.addView(t);
        return t;
    }

    LinearLayout card(String label) {
        label(label);
        return card();
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(ui.round(ui.pal().card, 24));
        c.setClipToOutline(true);
        c.setPadding(0, ui.dp(6), 0, ui.dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ui.dp(12);
        box.addView(c, lp);
        return c;
    }

    TextView para(LinearLayout card, String s, float sp, int color) {
        TextView t = text(s, sp, color);
        t.setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10));
        t.setLineSpacing(0, 1.15f);
        card.addView(t);
        return t;
    }

    /** A heading inside a card. */
    TextView sub(LinearLayout card, String s) {
        TextView t = text(s, 15, ui.pal().text);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(ui.dp(20), ui.dp(14), ui.dp(20), ui.dp(6));
        card.addView(t);
        return t;
    }

    LinearLayout row(LinearLayout card, String glyph, String title, String summary, Runnable click) {
        return row(card, glyph, ui.accentText(), text(title, 17, ui.pal().text), summary(summary), click);
    }

    /** The line under a row's title, or null when there is nothing to say. */
    TextView summary(String s) {
        if (s == null || s.isEmpty()) return null;
        TextView t = text(s, 14, ui.pal().subText);
        t.setPadding(0, ui.dp(2), 0, 0);
        return t;
    }

    /** A row from its parts: a glyph in its colour (or none), the title and the summary (or null) under it. */
    LinearLayout row(LinearLayout card, String glyph, int color, TextView title, TextView summary, Runnable click) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(ui.dp(56));
        r.setPadding(ui.dp(20), ui.dp(12), ui.dp(16), ui.dp(12));
        if (glyph != null) {
            boolean icon = Glyph.has(glyph);
            TextView mark = text(icon ? "" : glyph, 18, color);
            mark.setGravity(Gravity.CENTER);
            // Line icons stand on their own (no circle behind them); text marks like ✓ keep their soft disc.
            mark.setBackground(icon ? new InsetDrawable(new Glyph(glyph, color), ui.dp(7))
                    : oval(Colors.alpha(color, 0x2E)));
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams g = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40));
            g.rightMargin = ui.dp(16);
            r.addView(mark, g);
        }
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(title);
        if (summary != null) {
            summary.setId(R.id.settings_summary);
            col.addView(summary);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        describe(r, title, summary);
        if (click != null) {
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pal().ripple), null, new ColorDrawable(Colors.WHITE)));
            r.setOnClickListener(v -> click.run());
        }
        card.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    /** What TalkBack reads for a row: its title, then its summary (or null); again after either changes. */
    static void describe(View row, TextView title, TextView summary) {
        row.setContentDescription(summary == null ? title.getText() : title.getText() + ". " + summary.getText());
    }

    /** A row that leads to another screen: the same, with a › at its end. */
    LinearLayout link(LinearLayout card, String glyph, String title, String summary, Runnable click) {
        LinearLayout row = row(card, glyph, title, summary, click);
        row.addView(text("›", 26, ui.pal().subText));
        return row;
    }

    /** A row with a switch on the right; the whole row toggles. */
    LinearLayout toggle(LinearLayout card, String title, String summary, String key, boolean def, Runnable after) {
        Switch sw = new Switch(a);
        sw.setId(R.id.settings_toggle_switch);
        sw.setChecked(p.getBoolean(key, def));
        sw.setClickable(false);
        sw.setFocusable(false);
        sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{ui.accent, ui.pal().thumb}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{Colors.alpha(ui.accent, 0x88), ui.pal().line}));
        LinearLayout r = row(card, null, title, summary, () -> {
            sw.setChecked(!sw.isChecked());
            p.edit().putBoolean(key, sw.isChecked()).apply();
            if (after != null) after.run();
        });
        r.setId(R.id.settings_toggle);
        r.setTag(key);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = ui.dp(12);
        r.addView(sw, lp);
        r.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(sw.isChecked());
            }
        });
        return r;
    }

    /** Single choice as rows with a check mark; faces/subs optional (each row drawn in its own typeface). */
    List<LinearLayout> radios(LinearLayout card, String[] names, String[] values, int sel, Typeface[] faces, String[] subs, IntConsumer pick) {
        List<LinearLayout> rows = new ArrayList<>();
        List<View> checks = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            int k = i;
            TextView name = text(names[i], 17, ui.pal().text), sub = summary(subs == null ? null : subs[i]);
            if (faces != null) {
                name.setTypeface(faces[i]);
                if (sub != null) sub.setTypeface(faces[i]);
            }
            LinearLayout r = row(card, null, 0, name, sub, () -> choose(() -> pick.accept(k), () -> {
                for (int j = 0; j < rows.size(); j++) radio(rows.get(j), checks.get(j), j == k);
            }));
            r.setId(R.id.settings_choice);
            r.setTag(values[i]);
            TextView check = text("✓", 20, ui.accentText());
            r.addView(check);
            radio(r, check, i == sel);
            rows.add(r);
            checks.add(check);
        }
        return rows;
    }

    /** A radio row as chosen or not: its check mark, and what TalkBack reads. */
    private static void radio(View row, View check, boolean on) {
        check.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        reselect(row, on);
    }

    /** A choice marked again in place: TalkBack reads the new state (the page is not built again). */
    private static void reselect(View v, boolean on) {
        selectable(v, on);
        v.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }

    /** Runs a radio's or a tile's pick; a setting it saves marks that choice in place (save), the page kept with its focus. */
    private void choose(Runnable pick, Runnable mark) {
        choosing = mark;
        try {
            pick.run();
        } finally {
            choosing = null;
        }
    }

    /** Single choice as a sideways strip of tiles, each with a small picture of the choice. */
    LinearLayout tiles(LinearLayout card, int n, int sel, String[] names, IntFunction<View> content, IntConsumer pick) {
        return tiles(card, n, sel, names, names, content, pick);
    }

    /** As above, with a fuller accessible name when adjacent groups reuse the same visible labels. */
    LinearLayout tiles(LinearLayout card, int n, int sel, String[] names, String[] descriptions,
               IntFunction<View> content, IntConsumer pick) {
        return tiles(card, n, sel, names, descriptions, content, pick, false);
    }

    /** A fitted row uses equal shares of the available width instead of scrolling. */
    LinearLayout tiles(LinearLayout card, int n, int sel, String[] names, String[] descriptions,
                       IntFunction<View> content, IntConsumer pick, boolean fitted) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(a);
        strip.setPadding(ui.dp(fitted ? 0 : 14), ui.dp(4), ui.dp(fitted ? 0 : 14), ui.dp(12));
        if (!fitted) hs.addView(strip);
        View chosen = null;
        for (int i = 0; i < n; i++) {
            int k = i;
            LinearLayout tile = tile(content == null ? null : content.apply(i), names[i], descriptions[i], i == sel, fitted, () -> choose(() -> pick.accept(k), () -> {
                for (int j = 0; j < n; j++) mark((LinearLayout) strip.getChildAt(j), names[j], j == k);
            }));
            // a fitted row's names take two lines each, so its tiles line up whichever name wraps
            if (fitted) ((TextView) tile.getChildAt(tile.getChildCount() - 1)).setMinLines(2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(fitted ? 0 : -2, fitted ? -1 : -2, fitted ? 1 : 0);
            lp.setMargins(ui.dp(fitted ? 1 : 4), 0, ui.dp(fitted ? 1 : 4), 0);
            strip.addView(tile, lp);
            if (i == sel) chosen = tile;
        }
        card.addView(fitted ? strip : hs, new LinearLayout.LayoutParams(-1, -2));
        View ch = chosen;
        if (!fitted && ch != null) afterLayout(hs, () -> hs.scrollTo(Math.max(0, ch.getLeft() - ui.dp(40)), 0));
        return strip;
    }

    /**
     * One choice tile: {@code content} (a small picture of the choice, or null) over its name, "✓ " in front and an accent
     * ground while {@code on}; a fitted tile is narrow and its name may wrap, a strip's caps its name at two lines.
     */
    LinearLayout tile(View content, String name, String description, boolean on, boolean fitted, Runnable pick) {
        LinearLayout tile = new LinearLayout(a);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(ui.dp(fitted ? FITTED_SIDE : 10), ui.dp(10), ui.dp(fitted ? FITTED_SIDE : 10), ui.dp(8));
        if (!fitted) tile.setMinimumWidth(ui.dp(84));
        tile.setMinimumHeight(ui.dp(48));
        tile.setId(R.id.settings_tile);
        if (content != null) tile.addView(content);
        TextView label = text("", fitted ? 12 : 13, 0);
        label.setGravity(Gravity.CENTER);
        // WRAP_CONTENT up to a cap, like any label: the tile grows to fit it, two rows at most (issue 088). addView(label) alone would
        // give a vertical LinearLayout's default MATCH_PARENT width, so the label was laid out at the tile's width, not its own.
        if (!fitted) {
            label.setMaxWidth(ui.dp(120));
            label.setMaxLines(2);
            label.setEllipsize(TextUtils.TruncateAt.END);
        }
        label.setPadding(0, content == null ? ui.dp(4) : ui.dp(6), 0, content == null ? ui.dp(4) : 0);
        tile.addView(label, new LinearLayout.LayoutParams(fitted ? -1 : -2, -2));
        tile.setContentDescription(description);
        mark(tile, name, on);
        tile.setOnClickListener(x -> pick.run());
        return tile;
    }

    /** A tile as chosen or not: an accent ground and "✓ " before its name (its last child), and what TalkBack reads. */
    private void mark(LinearLayout tile, String name, boolean on) {
        GradientDrawable g = ui.round(on ? Ui.soft(ui.accent) : ui.pal().faint, 18);
        if (on) g.setStroke(ui.dp(2), ui.accent);
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pal().ripple), g, null));
        TextView label = (TextView) tile.getChildAt(tile.getChildCount() - 1);
        label.setText((on ? "✓ " : "") + name);
        label.setTextColor(on ? ui.pal().text : ui.pal().subText);
        reselect(tile, on);
    }

    /** Greys {@code v} (faded, no touches, each view in it: setEnabled does not reach the children), or gives it back. */
    static void usable(View v, boolean on) {
        v.setAlpha(on ? 1 : .35f);
        enable(v, on);
    }

    private static void enable(View v, boolean on) {
        v.setEnabled(on);
        if (v instanceof ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) enable(g.getChildAt(i), on);
    }

    static void selectable(View v, boolean on) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setCheckable(true);
                info.setChecked(on);
            }
        });
    }

    /** The language, as rows (the settings and the wizard's first step). */
    void languages(LinearLayout card) {
        String[] names = new String[T.LANGS.length];
        for (int i = 0; i < names.length; i++) names[i] = T.langName(a, T.LANGS[i]);
        radios(card, names, T.LANGS, Choices.index(T.LANGS, p.getString("lang", "")), null, null, i -> redraw("lang", T.LANGS[i]));
    }

    /** A permission row: ✓ when allowed, otherwise a clear "Allow" button. */
    LinearLayout perm(LinearLayout card, boolean ok, String title, String why, Runnable fix) {
        return permSaying(card, ok, title, ok ? ui.tr("Allowed") : why, fix);
    }

    /** The same row, its {@code line} under the title in either state. */
    LinearLayout permSaying(LinearLayout card, boolean ok, String title, String line, Runnable fix) {
        LinearLayout r = row(card, ok ? "✓" : "!", tone(ok), text(title, 17, ui.pal().text), summary(line), ok ? null : fix);
        if (!ok) {
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
            pl.setMarginStart(ui.dp(12));
            r.addView(pill(ui.tr("Allow"), fix), pl);
        }
        return r;
    }

    /** A status dot in an allowed permission's green, no text: TalkBack reads description. */
    View dot(LinearLayout card, String description) {
        View d = new View(a);
        d.setBackground(oval(tone(true)));
        d.setContentDescription(description);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.dp(12), ui.dp(12));
        lp.setMargins(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12));
        card.addView(d, lp);
        return d;
    }

    /** The ✓ or ! colour of a permission, readable on the card in either theme. */
    private int tone(boolean ok) {
        int c = ok ? GOOD : BAD;
        return ui.systemDark() ? c : Colors.onLight(c);
    }

    TextView pill(String s, Runnable click) {
        // Tonal button, like the rest of the cards: tinted fill and accent text, no loud solid block.
        // A small capsule: compact medium text, soft fill, no outline; still a 48dp touch target around it.
        TextView b = text(s, 13, ui.accentText());
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setLetterSpacing(0.04f);
        b.setIncludeFontPadding(false);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(ui.dp(48));
        GradientDrawable tonal = ui.round(Ui.soft(ui.accent), 17);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Colors.alpha(ui.accent, 0x44)),
                new InsetDrawable(tonal, 0, ui.dp(7), 0, ui.dp(7)), null));
        b.setPadding(ui.dp(18), 0, ui.dp(18), 0); // after the background, which would reset it to the inset's padding
        b.setContentDescription(s);
        b.setOnClickListener(v -> click.run());
        return b;
    }

    /** A flashed row's strongest mark (issue 237). */
    private static final int FLASH_ALPHA = 0x66;

    /**
     * Brings {@code row} into view, with TalkBack's focus, and flashes it (issue 237, SettingsOpen): three beats of the accent,
     * marked (activated) meanwhile; with the system's animations off it stays marked as long, at its strongest.
     */
    void flash(View row) {
        row.requestRectangleOnScreen(new Rect(0, 0, row.getWidth(), row.getHeight()), true);
        row.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
        GradientDrawable mark = new GradientDrawable();
        mark.setColor(ui.accent);
        row.setForeground(mark);
        long start = SystemClock.uptimeMillis();
        boolean beats = Anim.on();
        new Runnable() {
            @Override public void run() {
                long ms = SystemClock.uptimeMillis() - start;
                boolean marked = SettingsOpen.marked(ms);
                row.setActivated(marked);
                mark.setAlpha(Math.round(FLASH_ALPHA * (beats ? SettingsOpen.beat(ms / (float) SettingsOpen.FLASH_MS) : 1)));
                if (marked) row.postOnAnimation(this);
                else row.setForeground(null);
            }
        }.run();
    }

    static void afterLayout(View v, Runnable r) {
        v.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                v.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                r.run();
            }
        });
    }

    /**
     * Saves a setting as its own type and redraws the preview; the page stays as it is, with its focus (issue 062), the
     * radio or tile that picked it marked in place.
     */
    void put(String key, Object value) {
        save(key, value);
        refresh.run();
    }

    /** Saves a setting the whole page is drawn from (language, colours, font, icon style, badge look) and builds the page again. */
    void redraw(String key, Object value) {
        save(key, value);
        render.run();
    }

    /** Saves a setting as its own type (null removes it), leaving the page as it is; a radio or tile picking it is marked. */
    void save(String key, Object value) {
        SharedPreferences.Editor e = p.edit();
        Prefs.put(e, key, value);
        e.apply();
        if (choosing != null) choosing.run();
    }

    String time(long ms) {
        return Prefs.time(a, ms);
    }

    /** Goes to the home screen and closes settings: at once, or after delay ms. */
    void home(int delay) {
        a.startActivity(new Intent(a, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        if (delay == 0) a.finish(); else box.postDelayed(a::finish, delay);
    }
}
