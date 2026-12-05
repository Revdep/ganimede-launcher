package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Morph;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Bottom sheet menus: a title, then rows of glyph, label and action; a row without an action is a small section
 * heading. Every menu in Ganimede uses them, and keeps its main rows in the same order every time.
 */
final class Sheets {
    static final class Row {
        final int id;
        final String glyph, label;
        final Runnable action;
        Row(int id, String glyph, String label, Runnable action) {
            this.id = id; this.glyph = glyph; this.label = label; this.action = action;
        }
    }

    static Row item(String glyph, String label, Runnable action) {
        return item(View.NO_ID, glyph, label, action);
    }

    static Row item(int id, String glyph, String label, Runnable action) {
        return new Row(id, glyph, label, action);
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
     * While a finger holds a control of {@code row} (its bar, its − or +), only the row shows on the menu sheet it sits on,
     * on a rounded card in the sheet's colour: the panel and every other view on the way up to it (rows, grip, title) fade
     * out, then go INVISIBLE (no touch, same layout); lifted, they come back as they were. One fade drives the sheet and
     * the veil and blur of the pop-ups under it (Motion.hold of the slider's pref), and turns back from where it is.
     */
    static final class OnlyRow {
        private final Ui ui;
        private final View row;
        private final String pref;
        /** What the sheet was before the hold, kept until the fade back ends (null: at rest). */
        private List<View> others;
        private float[] alpha;
        private int[] visibility;
        private Drawable panel, own;
        private int panelAlpha;
        private ValueAnimator run;
        private float fade; // 0 the sheet as it was, 1 only the row
        private boolean holding;

        OnlyRow(Ui ui, View row, String pref) {
            this.ui = ui;
            this.row = row;
            this.pref = pref;
        }

        void hold() {
            if (holding) return;
            holding = true;
            if (others == null) remember();
            go(1, () -> { for (View v : others) if (v.getVisibility() == View.VISIBLE) v.setVisibility(View.INVISIBLE); });
        }

        void lift() {
            if (!holding) return;
            holding = false;
            for (int i = 0; i < others.size(); i++) others.get(i).setVisibility(visibility[i]);
            go(0, () -> {
                row.setBackground(own);
                others = null;
                Motion.hold(null, 0);
            });
        }

        private void remember() {
            others = new ArrayList<>();
            View at = row;
            while (at.getId() != R.id.menu_sheet) {
                ViewGroup up = (ViewGroup) at.getParent();
                for (int i = 0; i < up.getChildCount(); i++) if (up.getChildAt(i) != at) others.add(up.getChildAt(i));
                at = up;
            }
            alpha = new float[others.size()];
            visibility = new int[others.size()];
            for (int i = 0; i < others.size(); i++) {
                alpha[i] = others.get(i).getAlpha();
                visibility[i] = others.get(i).getVisibility();
            }
            panel = at.getBackground();
            panelAlpha = panel.getAlpha();
            own = row.getBackground();
            GradientDrawable card = new GradientDrawable(); // no padding: the row keeps its place
            card.setColor(ui.pal().sheet);
            card.setCornerRadius(ui.dp(16));
            row.setBackground(card);
        }

        private void go(float to, Runnable end) {
            if (run != null) run.cancel();
            run = Anim.run(fade, to, Morph.ms(Morph.FADE_MS, fade, to), Anim.EASE, this::at, () -> {
                run = null;
                at(to);
                end.run();
            });
            run.start();
        }

        private void at(float f) {
            fade = f;
            for (int i = 0; i < others.size(); i++) others.get(i).setAlpha(alpha[i] * (1 - f));
            panel.setAlpha(Math.round(panelAlpha * (1 - f)));
            Motion.hold(pref, f);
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
            l.setPaddingRelative(ui.dp(16), 0, 0, 0);
            line.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
            line.setOnClickListener(v -> { dlg[0].dismiss(); row.action.run(); });
            box.addView(line, new LinearLayout.LayoutParams(-1, -2));
        }
        dlg[0] = last = Motion.sheet(ui, box); // every bottom sheet can be pulled down to close
        dlg[0].setOnDismissListener(d -> { if (last == d) { shownTitle = null; shownRows = null; } });
        dlg[0].show();
    }
}
