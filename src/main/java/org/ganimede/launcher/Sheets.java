package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Morph;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.transition.ChangeBounds;
import android.transition.ChangeScroll;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bottom sheet menus: a title, then rows of glyph, label and action; a row without an action is a small section
 * heading. Every menu in Ganimede uses them, and keeps its main rows in the same order every time.
 */
final class Sheets {
    static final class Row {
        final int id;
        final String glyph, label, sub;
        final Runnable action;
        Row(int id, String glyph, String label, String sub, Runnable action) {
            this.id = id; this.glyph = glyph; this.label = label; this.sub = sub; this.action = action;
        }
    }

    static Row item(String glyph, String label, Runnable action) {
        return item(View.NO_ID, glyph, label, action);
    }

    static Row item(int id, String glyph, String label, Runnable action) {
        return item(id, glyph, label, null, action);
    }

    /** A row with a line under its label ({@code sub}, null: none). */
    static Row item(int id, String glyph, String label, String sub, Runnable action) {
        return new Row(id, glyph, label, sub, action);
    }

    private final Ui ui;
    /** The last menu sheet opened: a long-press menu goes away when the finger starts dragging the icon instead. */
    private Motion last;
    private String shownTitle;
    private List<Row> shownRows;

    Sheets(Ui ui) {
        this.ui = ui;
    }

    void dismissLast() {
        if (last != null && last.isShowing()) last.dismiss();
    }

    /** The system theme changed: an open menu is made again in the new one. */
    void reshow() {
        if (last != null && last.isShowing() && !last.closing()) {
            String title = shownTitle;
            List<Row> rows = shownRows;
            last.dismiss();
            show(title, rows);
        }
    }

    /** The sheet's body: the rounded panel with its grip and title (null: none), for rows to be added; every menu sheet starts here. */
    static LinearLayout box(Ui ui, String title) {
        LinearLayout box = new LinearLayout(ui.a);
        box.setId(R.id.menu_sheet);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPaddingRelative(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.pal().sheet);
        float r = ui.dp(28);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(bg);
        View grip = new View(ui.a);
        grip.setId(R.id.menu_sheet_grip);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ui.pal().handle);
        g.setCornerRadius(ui.dp(3));
        grip.setBackground(g);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(5));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        gl.bottomMargin = ui.dp(10);
        box.addView(grip, gl);
        if (title != null) {
            TextView t = ui.plain(20, true, ui.pal().text);
            t.setId(R.id.menu_sheet_title);
            t.setText(title);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPaddingRelative(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(10));
            box.addView(t);
        }
        return box;
    }

    /**
     * A slider row of a menu sheet whose bar, − and + each hold it: while a finger holds one of them the sheet keeps
     * only the held rows and its grip, anchored at the bottom, and gets shorter (Held). Each finger holds once and lifts once.
     */
    static final class OnlyRow {
        private final View row;
        private final String pref;

        OnlyRow(View row, String pref) {
            this.row = row;
            this.pref = pref;
        }

        void hold() {
            Held h = Held.of(row);
            if (h != null) h.add(this);
        }

        void lift() {
            Held h = Held.of(row);
            if (h != null) h.remove(this);
        }
    }

    /**
     * The one hold of a menu sheet, kept in its tag: the fingers down on its rows (a row once per finger, the latest
     * last). While any is down, the title and every other view on the way up from the held rows are GONE, the panel is
     * opaque (nothing under it reads through) and the sheet shrinks to them with a short transition of its bounds and scroll,
     * so a held row stays by the finger; the veil and blur of the pop-ups under it fade with the latest finger's pref
     * (Motion.hold). The last finger up brings back every view, the panel's colour and the scroll as they were.
     */
    private static final class Held {
        private final View box;
        private final GradientDrawable panel;
        private final int rest;
        private final List<OnlyRow> fingers = new ArrayList<>();
        /** The views made GONE, with their visibility before. */
        private final Map<View, Integer> hidden = new HashMap<>();
        private int scroll;
        /** The latest finger's pref, kept through the fade back. */
        private String pref;
        private ValueAnimator run;
        private float fade; // 0 none, 1 the pop-ups' veil as the held pref wants it (Blur.veil)

        private Held(View box) {
            this.box = box;
            panel = (GradientDrawable) box.getBackground(); // Sheets.box's
            rest = panel.getColor().getDefaultColor();
        }

        /** The hold of the menu sheet {@code row} sits on, or null when it sits on none. */
        static Held of(View row) {
            View at = row;
            while (at.getId() != R.id.menu_sheet) {
                if (!(at.getParent() instanceof View up)) return null;
                at = up;
            }
            Held h = (Held) at.getTag(R.id.menu_sheet);
            if (h == null) at.setTag(R.id.menu_sheet, h = new Held(at));
            return h;
        }

        void add(OnlyRow finger) {
            if (fingers.isEmpty()) scroll = ((View) box.getParent()).getScrollY();
            fingers.add(finger);
            pref = finger.pref;
            show();
            fade(1);
        }

        void remove(OnlyRow finger) {
            if (!fingers.remove(finger)) return;
            show();
            if (!fingers.isEmpty()) {
                pref = fingers.get(fingers.size() - 1).pref;
                at(fade);
            } else {
                View pull = (View) box.getParent(); // shrunk, the scroll box lost its place: back on layout, before the transition reads its end
                SettingsKit.afterLayout(pull, () -> pull.scrollTo(0, scroll));
                fade(0);
            }
        }

        /** Every view back as it was, then GONE again what no finger holds. */
        private void show() {
            // bounds before scroll: each frame the scroll box clamps its scroll to the sizes already moved
            TransitionManager.beginDelayedTransition((ViewGroup) box.getRootView(), new TransitionSet().addTransition(new ChangeBounds())
                    .addTransition(new ChangeScroll()).setDuration(Morph.FADE_MS).setInterpolator(Anim.EASE));
            panel.setColor(fingers.isEmpty() ? rest : Colors.alpha(rest, 0xFF));
            for (Map.Entry<View, Integer> v : hidden.entrySet()) v.getKey().setVisibility(v.getValue());
            hidden.clear();
            for (OnlyRow f : fingers)
                for (View at = f.row; at != box; at = (View) at.getParent()) {
                    ViewGroup up = (ViewGroup) at.getParent();
                    for (int i = 0; i < up.getChildCount(); i++) {
                        View v = up.getChildAt(i);
                        if (v.getId() == R.id.menu_sheet_grip || held(v) || hidden.containsKey(v)) continue;
                        hidden.put(v, v.getVisibility());
                        v.setVisibility(View.GONE);
                    }
                }
        }

        /** {@code v} is a held row or holds one. */
        private boolean held(View v) {
            for (OnlyRow f : fingers) for (View at = f.row; at != box; at = (View) at.getParent()) if (at == v) return true;
            return false;
        }

        private void fade(float to) {
            if (run != null) run.cancel();
            run = Anim.run(fade, to, Morph.ms(Morph.FADE_MS, fade, to), Anim.EASE, this::at, () -> {
                run = null;
                at(to);
            });
            run.start();
        }

        private void at(float f) {
            fade = f;
            Motion.hold(f == 0 ? null : pref, f);
        }
    }

    void show(String title, List<Row> rows) {
        shownTitle = title;
        shownRows = rows;
        Dialog[] dlg = new Dialog[1];
        LinearLayout box = box(ui, title);
        for (Row row : rows) {
            if (row.action == null) { // section heading
                TextView h = ui.plain(12, true, ui.accentText());
                h.setText(row.label.toUpperCase(T.locale(ui.a)));
                h.setLetterSpacing(0.1f);
                h.setPaddingRelative(ui.dp(12), ui.dp(14), ui.dp(12), ui.dp(4));
                box.addView(h);
                continue;
            }
            LinearLayout line = new LinearLayout(ui.a);
            line.setId(row.id);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setMinimumHeight(ui.dp(52));
            line.setPaddingRelative(ui.dp(8), ui.dp(4), ui.dp(12), ui.dp(4));
            GradientDrawable press = new GradientDrawable();
            press.setColor(Colors.WHITE);
            press.setCornerRadius(ui.dp(16));
            line.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pal().ripple), null, press));
            TextView glyph = ui.plain(18, false, ui.accentText());
            glyph.setGravity(Gravity.CENTER);
            if (Glyph.has(row.glyph)) { // line icons stand on their own, no circle behind them
                glyph.setBackground(new InsetDrawable(new Glyph(row.glyph, ui.accentText()), ui.dp(7)));
            } else {
                GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(Colors.alpha(ui.accent, 0x2E));
                glyph.setText(row.glyph);
                glyph.setBackground(dot);
            }
            line.addView(glyph, new LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)));
            TextView l = ui.plain(16, false, ui.pal().text);
            l.setText(row.label);
            View words = l;
            if (row.sub != null) { // the label with its line under it
                LinearLayout col = new LinearLayout(ui.a);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(l);
                TextView s = ui.plain(14, false, ui.pal().subText);
                s.setText(row.sub);
                col.addView(s);
                words = col;
            }
            words.setPaddingRelative(ui.dp(16), 0, 0, 0);
            line.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            line.setOnClickListener(v -> { dlg[0].dismiss(); row.action.run(); });
            box.addView(line, new LinearLayout.LayoutParams(-1, -2));
        }
        dlg[0] = last = Motion.sheet(ui, box); // every bottom sheet can be pulled down to close
        dlg[0].setOnDismissListener(d -> { if (last == d) { shownTitle = null; shownRows = null; } });
        dlg[0].show();
    }
}
