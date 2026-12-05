package org.ganimede.launcher;

import org.ganimede.launcher.core.UiPalette;
import org.ganimede.launcher.core.Wx;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * The forecast pop-up's content «a schede» (issue 202): the header under the title, the main block, the «Next hours» and
 * «Days» cards and the detail tiles, from the stored weather (WeatherStore). A tile or a line without its data is left out.
 */
final class Forecast {
    /** Fixed, not the accent (issue 202, decision c): warm for the temperatures, blue for the rain. */
    private static final int WARM = 0xFFF2B66D, RAIN = 0xFF7FB4F0;
    /** A day's bar is never narrower (dp): half the mock's 90. */
    private static final int MIN_BAR = 48;

    private final Ui ui;
    private final UiPalette pal;
    /** The fixed colours as they read on this theme's card (decision e): curves, bars and fills; the rain chance as text. */
    private final int warm, rain, rainText;
    private final JSONObject w;
    private final boolean fahrenheit;
    private final SimpleDateFormat hourName;
    private final LinearLayout box;
    private final JSONArray hours;
    private final long[] stamps;
    private final long now = System.currentTimeMillis();

    Forecast(Ui ui, JSONObject w, boolean fahrenheit) {
        this.ui = ui;
        this.w = w;
        this.fahrenheit = fahrenheit;
        pal = ui.pal();
        warm = Wx.ink(WARM, pal, false);
        rain = Wx.ink(RAIN, pal, false);
        rainText = Wx.ink(RAIN, pal, true);
        hourName = new SimpleDateFormat(Prefs.clock24(ui.a, ui.prefs) ? "HH" : "ha", T.locale(ui.a));
        hours = w.optJSONArray("hours") != null ? w.optJSONArray("hours") : new JSONArray();
        stamps = new long[hours.length()];
        int[] rain = new int[stamps.length];
        for (int i = 0; i < stamps.length; i++) {
            stamps[i] = hours.optJSONObject(i).optLong("ts");
            rain[i] = hours.optJSONObject(i).optInt("pp", -1);
        }
        box = new LinearLayout(ui.a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPaddingRelative(0, 0, 0, ui.dp(8)); // the dialog gives the sides
        JSONArray days = w.optJSONArray("days");
        int today = Outlook.dayShift(w); // days[0] is the day the weather came: days before today are skipped
        header();
        main(days == null ? null : days.optJSONObject(today), Wx.rainHour(stamps, rain, now));
        nextHours();
        if (days != null) days(days, today);
        tiles();
    }

    View view() {
        return box;
    }

    private String temp(double c) {
        return Wx.temp(c, fahrenheit);
    }

    /** «updated HH:MM · source», small, under the dialog's title (the place). */
    private void header() {
        TextView t = line(12, pal.subText);
        t.setId(R.id.forecast_updated);
        t.setText(ui.f("updated %s · %s", Prefs.time(ui.a, w.optLong("time")), w.optString("src")));
        box.addView(t);
    }

    /** The big symbol and temperature, the condition and feels-like beside, today's max and min and the rain hour under. */
    private void main(JSONObject today, int rainAt) {
        int k = w.optInt("k", 3);
        LinearLayout big = new LinearLayout(ui.a);
        big.setGravity(Gravity.CENTER_VERTICAL);
        // dp, not sp: these two are pictures of the reading, and at 200% text they would leave no room for the words
        TextView sym = ui.plain(0, false, pal.text);
        sym.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 46);
        sym.setText(Wx.sym(k));
        big.addView(sym);
        TextView t = ui.plain(0, false, pal.text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 60);
        if (Build.VERSION.SDK_INT >= 28) t.setTypeface(Typeface.create(ui.face, 300, false));
        t.setText(temp(w.optDouble("t")));
        t.setPaddingRelative(ui.dp(8), 0, 0, 0);
        big.addView(t);
        LinearLayout side = new LinearLayout(ui.a);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPaddingRelative(ui.dp(12), 0, 0, 0);
        TextView cond = ui.plain(14, false, pal.text);
        cond.setId(R.id.forecast_condition);
        cond.setText(ui.tr(Wx.txt(k)));
        side.addView(cond);
        int word = widestWord(cond);
        if (w.has("feels")) {
            TextView feels = ui.plain(13, false, pal.subText);
            feels.setId(R.id.forecast_feels);
            feels.setText(ui.f("Feels like %s", temp(w.optDouble("feels"))));
            feels.setPaddingRelative(0, ui.dp(4), 0, 0);
            side.addView(feels);
            word = Math.max(word, widestWord(feels));
        }
        // beside the temperature while its longest word fits there, else under it: a word is never broken in two (D5)
        Stack row = new Stack(ui.a, side, word + side.getPaddingStart());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(ui.dp(4), ui.dp(8), 0, 0);
        row.addView(big);
        row.addView(side, new LinearLayout.LayoutParams(-1, -2)); // the room the big reading leaves
        box.addView(row);

        String rain = rainAt < 0 ? "" : ui.f("rain at %s", hourName.format(new Date(stamps[rainAt])));
        if (today == null && rain.isEmpty()) return;
        String max = today == null ? "" : temp(today.optDouble("max")), min = today == null ? "" : temp(today.optDouble("min"));
        boolean both = today != null && !rain.isEmpty();
        TextView r = line(13, pal.subText);
        r.setId(R.id.forecast_range);
        r.setText((today == null ? "" : "↑ " + max + "   ↓ " + min) + (both ? "   ·   " : "") + rain);
        r.setContentDescription((today == null ? "" : ui.f("from %s to %s", min, max)) + (both ? ", " : "") + rain);
        r.setPaddingRelative(ui.dp(4), ui.dp(4), 0, ui.dp(12));
        box.addView(r);
    }

    /** «Next hours»: per hour its name, its point on the temperature curve, its symbol and its rain chance; scrolls sideways. */
    private void nextHours() {
        List<Integer> next = Wx.nextHours(stamps, now);
        if (next.isEmpty()) return;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i : next) {
            lo = Math.min(lo, hours.optJSONObject(i).optDouble("t"));
            hi = Math.max(hi, hours.optJSONObject(i).optDouble("t"));
        }
        float[] level = new float[next.size()];
        for (int j = 0; j < level.length; j++) level[j] = Wx.barX(hours.optJSONObject(next.get(j)).optDouble("t"), lo, hi, 1);
        LinearLayout strip = new LinearLayout(ui.a);
        strip.setPaddingRelative(ui.dp(14), 0, ui.dp(14), 0); // as the Days rows
        List<View> cells = new ArrayList<>();
        for (int j = 0; j < level.length; j++) {
            View cell = hour(hours.optJSONObject(next.get(j)), j > 0 ? level[j - 1] : Float.NaN, level[j],
                    j + 1 < level.length ? level[j + 1] : Float.NaN);
            strip.addView(cell, new LinearLayout.LayoutParams(-2, -2, 1)); // weight: few hours widen to the card's edge
            cells.add(cell);
        }
        sameWidth(cells); // the curve's halves meet at the cells' shared edges
        HorizontalScrollView scroll = new HorizontalScrollView(ui.a);
        scroll.setId(R.id.forecast_hours_strip);
        scroll.setFillViewport(true); // fewer hours than the card holds still span it; more scroll
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setHorizontalFadingEdgeEnabled(true); // the standard hint that there is more sideways
        scroll.setFadingEdgeLength(ui.dp(24));
        scroll.addView(strip);
        card(R.id.forecast_hours, ui.tr("Next hours")).addView(scroll);
    }

    private View hour(JSONObject h, float before, float at, float after) {
        long ts = h.optLong("ts");
        boolean isNow = Wx.isNow(ts, now);
        int k = h.optInt("k", 3), pp = h.optInt("pp", -1);
        String name = isNow ? ui.tr("This hour") : hourName.format(new Date(ts)), t = temp(h.optDouble("t"));
        LinearLayout cell = new LinearLayout(ui.a);
        cell.setId(R.id.forecast_hour);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView label = ui.plain(12, false, isNow ? pal.text : pal.subText);
        label.setId(R.id.forecast_hour_name);
        cell(cell, label, name, 0);
        Curve curve = new Curve(ui.a, t, before, at, after, warm, pal.text, ui.face);
        cell.addView(curve, new LinearLayout.LayoutParams(-1, -2)); // the whole cell wide, so the halves meet...
        cell.setMinimumWidth(curve.getMinimumWidth()); // ...but a match-parent child does not widen its column: its value does here
        cell(cell, ui.plain(18, false, pal.text), Wx.sym(k), 0);
        ImageView gauge = new ImageView(ui.a); // the rain chance: a drop filled from the bottom, empty when missing (issue 206)
        gauge.setId(R.id.forecast_hour_rain);
        gauge.setImageDrawable(new LayerDrawable(new Drawable[] {tinted(pal.line), new ClipDrawable(tinted(rain), Gravity.BOTTOM, ClipDrawable.VERTICAL)}));
        gauge.setImageLevel(Math.max(pp, 0) * 100);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = ui.dp(6);
        lp.setMarginStart(ui.dp(8)); // room between the drops of two hours
        lp.setMarginEnd(ui.dp(8));
        cell.addView(gauge, lp);
        cell(cell, ui.plain(10, false, rainText), pp < 0 ? "" : pp + "%", 0).setId(R.id.forecast_hour_rain_pct);
        describe(cell, name + ", " + t + ", " + ui.tr(Wx.txt(k)) + (pp < 0 ? "" : ", " + ui.f("rain %d%%", pp)));
        return cell;
    }

    /** The rain drop in one colour: its own copy, so a tint does not reach the other drops. */
    private Drawable tinted(int colour) {
        Drawable d = ui.a.getDrawable(R.drawable.rain_drop).mutate();
        d.setTint(colour);
        return d;
    }

    /** «Days»: per day its name, symbol, rain chance, min, its min–max on the week's scale (and now on today's), max. */
    private void days(JSONArray days, int today) {
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = today; i < days.length(); i++) {
            JSONObject d = days.optJSONObject(i);
            if (d == null) continue;
            lo = Math.min(lo, d.optDouble("min"));
            hi = Math.max(hi, d.optDouble("max"));
        }
        if (lo > hi) return; // no day to show
        LinearLayout card = card(R.id.forecast_days, ui.tr("Days"));
        List<View> names = new ArrayList<>(), syms = new ArrayList<>(), rains = new ArrayList<>(), mins = new ArrayList<>(), maxs = new ArrayList<>();
        Calendar c = Calendar.getInstance();
        SimpleDateFormat dayName = new SimpleDateFormat("EEE d", T.locale(ui.a));
        for (int i = today; i < days.length(); i++, c.add(Calendar.DAY_OF_MONTH, 1)) {
            JSONObject d = days.optJSONObject(i);
            if (d == null) continue; // a day Breezy sent broken
            boolean first = i == today;
            int k = d.optInt("k", 3), pp = d.optInt("pp", -1);
            String name = first ? ui.tr("Today") : dayName.format(c.getTime()), min = temp(d.optDouble("min")), max = temp(d.optDouble("max"));
            LinearLayout head = new LinearLayout(ui.a), range = new LinearLayout(ui.a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            range.setGravity(Gravity.CENTER_VERTICAL);
            names.add(cell(head, ui.plain(14, first, pal.text), name, 0));
            syms.add(cell(head, ui.plain(18, false, pal.text), Wx.sym(k), 8));
            rains.add(cell(head, ui.plain(11, false, rainText), pp > 0 ? pp + "%" : "", 4));
            TextView low = ui.plain(14, false, pal.subText);
            low.setGravity(Gravity.END);
            mins.add(cell(range, low, min, 4));
            WeekBar bar = new WeekBar(ui.a, pal.line, warm, pal.text, Wx.barX(d.optDouble("min"), lo, hi, 1), Wx.barX(d.optDouble("max"), lo, hi, 1),
                    first ? Wx.barX(w.optDouble("t"), lo, hi, 1) : Float.NaN);
            bar.setId(R.id.forecast_day_bar);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(12), 1);
            lp.setMarginStart(ui.dp(8));
            lp.setMarginEnd(ui.dp(8));
            range.addView(bar, lp);
            TextView high = ui.plain(14, true, pal.text);
            high.setId(R.id.forecast_day_max);
            maxs.add(cell(range, high, max, 0));
            // one line while the bar keeps half the mock's 90 dp; else min, bar and max go on a line of their own (D4)
            Stack row = new Stack(ui.a, bar, ui.dp(MIN_BAR));
            row.setId(R.id.forecast_day);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8));
            row.addView(head);
            row.addView(range, new LinearLayout.LayoutParams(-1, -2)); // the room the head leaves
            describe(row, name + ", " + ui.tr(Wx.txt(k)) + (pp > 0 ? ", " + ui.f("rain %d%%", pp) : "") + ", " + ui.f("from %s to %s", min, max)
                    + (first ? ", " + ui.f("now %s", temp(w.optDouble("t"))) : ""));
            card.addView(row);
        }
        for (List<View> column : List.of(names, syms, rains, mins, maxs)) sameWidth(column); // the bars start and end together
    }

    /** A text as wide as it needs (a vertical row's default would be match-parent, which never widens the row). */
    private TextView cell(LinearLayout row, TextView t, String text, int startDp) {
        t.setText(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginStart(ui.dp(startDp));
        row.addView(t, lp);
        return t;
    }

    /** Humidity, wind, UV and sunrise · sunset, two to a row; one without its data is not there. */
    private void tiles() {
        List<View> tiles = new ArrayList<>();
        int hum = w.optInt("hum", -1);
        double wind = w.optDouble("wind", -1), uv = w.optDouble("uv");
        long rise = w.optLong("rise"), set = w.optLong("set");
        for (Wx.Tile tile : Wx.tiles(hum, wind, uv, rise, set))
            tiles.add(switch (tile) {
                case HUMIDITY -> tile(R.id.forecast_humidity, ui.tr("Humidity"), hum + "%");
                case WIND -> tile(R.id.forecast_wind, ui.tr("Wind"), Math.round(wind) + " km/h");
                case UV -> tile(R.id.forecast_uv, ui.tr("UV"), Math.round(uv) + " · " + ui.tr(Wx.uvTxt(uv)).toLowerCase(T.locale(ui.a)));
                case SUN -> tile(R.id.forecast_sun, ui.tr("Sunrise · Sunset"), Prefs.time(ui.a, rise) + " · " + Prefs.time(ui.a, set));
            });
        for (int i = 0; i < tiles.size(); i += 2) {
            LinearLayout row = new LinearLayout(ui.a);
            for (int j = i; j < i + 2; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1); // -1: both tiles as tall as the taller
                if (j > i) lp.setMarginStart(ui.dp(8));
                row.addView(j < tiles.size() ? tiles.get(j) : new Space(ui.a), lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = ui.dp(8);
            box.addView(row, lp);
        }
    }

    private View tile(int id, String label, String value) {
        LinearLayout t = new LinearLayout(ui.a);
        t.setId(id);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setBackground(ui.round(pal.faint, 14));
        t.setPaddingRelative(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        TextView l = ui.plain(11, false, pal.subText);
        l.setText(label);
        t.addView(l);
        TextView v = ui.plain(15, true, pal.text);
        v.setText(value);
        v.setPaddingRelative(0, ui.dp(2), 0, 0);
        t.addView(v);
        describe(t, label + ", " + value);
        return t;
    }

    /** A rounded card added to the pop-up; its title is not shown (decision f), only told to TalkBack. */
    private LinearLayout card(int id, String title) {
        LinearLayout c = new LinearLayout(ui.a);
        c.setId(id);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(ui.round(pal.faint, 18));
        c.setPaddingRelative(0, ui.dp(10), 0, ui.dp(6));
        c.setContentDescription(title);
        if (Build.VERSION.SDK_INT >= 28) c.setAccessibilityHeading(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ui.dp(12);
        box.addView(c, lp);
        return c;
    }

    /** A text line of the pop-up's own (not in a card), lined up with the dialog's title. */
    private TextView line(float sp, int color) {
        TextView t = ui.plain(sp, false, color);
        t.setPaddingRelative(ui.dp(4), 0, 0, 0);
        return t;
    }

    /** One thing for a screen reader: the group says it all, its pieces are not read one by one. */
    private static void describe(ViewGroup group, String what) {
        group.setContentDescription(what);
        for (int i = 0; i < group.getChildCount(); i++) group.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    /** The width of the text's longest word: the narrowest it can be without breaking one. */
    private static int widestWord(TextView t) {
        float widest = 0;
        for (String word : t.getText().toString().split("\\s+")) widest = Math.max(widest, t.getPaint().measureText(word));
        return (int) Math.ceil(widest);
    }

    /** The views, already in their parents, all as wide as the widest needs (whatever the text size). */
    private static void sameWidth(List<View> views) {
        int widest = 0;
        for (View v : views) {
            v.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            widest = Math.max(widest, v.getMeasuredWidth());
        }
        for (View v : views) v.getLayoutParams().width = widest;
    }

    /**
     * A row that turns into a column when its probe would get narrower than it needs, as the platform's ButtonBarLayout
     * stacks its buttons: large text never squeezes a bar to nothing or breaks a word.
     */
    private static final class Stack extends LinearLayout {
        private final View probe;
        private final int need;

        Stack(Context c, View probe, int need) {
            super(c);
            this.probe = probe;
            this.need = need;
        }

        @Override
        protected void onMeasure(int w, int h) {
            setOrientation(HORIZONTAL);
            super.onMeasure(w, h);
            if (probe.getMeasuredWidth() >= need) return;
            setOrientation(VERTICAL);
            super.onMeasure(w, h);
        }
    }

    /** One hour's piece of the temperature curve: its point with the value above it, and half the line to each neighbour. */
    private static final class Curve extends View {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String value;
        /** This hour's and its neighbours' places on the strip's scale, 0 (lowest) to 1; NaN where there is no neighbour. */
        private final float before, at, after;
        private final float dp, rise, dot;
        private float y, yLeft, yRight, baseline;

        Curve(Context c, String value, float before, float at, float after, int lineColor, int textColor, Typeface face) {
            super(c);
            this.value = value;
            this.before = before;
            this.at = at;
            this.after = after;
            dp = getResources().getDisplayMetrics().density;
            rise = 26 * dp;
            dot = 3.5f * dp;
            stroke.setColor(lineColor);
            stroke.setStrokeWidth(2 * dp);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            label.setColor(textColor);
            label.setTextAlign(Paint.Align.CENTER);
            label.setTypeface(Typeface.create(face, Typeface.BOLD));
            label.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13, getResources().getDisplayMetrics()));
            setMinimumWidth((int) Math.ceil(label.measureText(value) + 10 * dp));
        }

        /** The y of a place on the scale: the value's text fits above the highest point. */
        private float yOf(float level) {
            return label.getFontSpacing() + 4 * dp + dot + rise * (1 - level);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), w),
                    resolveSize((int) Math.ceil(yOf(0) + dot + 4 * dp), h));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL; // the strip runs right to left: the hour before is on the right
            y = yOf(at);
            yLeft = (y + yOf(rtl ? after : before)) / 2;
            yRight = (y + yOf(rtl ? before : after)) / 2;
            baseline = y - dot - 4 * dp - label.descent();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            if (!Float.isNaN(yLeft)) canvas.drawLine(0, yLeft, cx, y, stroke);
            if (!Float.isNaN(yRight)) canvas.drawLine(cx, y, getWidth(), yRight, stroke);
            canvas.drawCircle(cx, y, dot, stroke);
            canvas.drawText(value, cx, baseline, label);
        }
    }

    /** A day's min–max on the week's scale: a faint track, the warm span, and today's «now» point. */
    private static final class WeekBar extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), span = new Paint(Paint.ANTI_ALIAS_FLAG), dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** Min, max and now on the week's scale, 0 to 1; now is NaN on any day but today. */
        private final float from, to, at;
        private final float half, dot;
        private float x0, x1, xNow, cy;

        WeekBar(Context c, int trackColor, int spanColor, int nowColor, float from, float to, float at) {
            super(c);
            this.from = from;
            this.to = to;
            this.at = at;
            float dp = getResources().getDisplayMetrics().density;
            half = 2.5f * dp;
            dot = 4 * dp;
            track.setColor(trackColor);
            span.setColor(spanColor);
            dotPaint.setColor(nowColor);
        }

        /** The x of a place on the scale, inside the bar's ends (the «now» point is never cut) and mirrored right to left. */
        private float xOf(float level) {
            float f = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - level : level;
            return dot + f * (getWidth() - 2 * dot);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            x0 = Math.min(xOf(from), xOf(to));
            x1 = Math.max(xOf(from), xOf(to));
            xNow = xOf(at);
            cy = h / 2f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawRoundRect(dot, cy - half, getWidth() - dot, cy + half, half, half, track);
            canvas.drawRoundRect(x0, cy - half, x1, cy + half, half, half, span);
            if (!Float.isNaN(xNow)) canvas.drawCircle(xNow, cy, dot, dotPaint);
        }
    }
}
