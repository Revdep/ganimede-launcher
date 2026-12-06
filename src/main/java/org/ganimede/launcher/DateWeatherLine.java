package org.ganimede.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.HomeRefresh;
import org.ganimede.launcher.core.Wx;
import org.json.JSONObject;

/** The same date, battery and weather views, spacing and text on the Home and its preview. */
final class DateWeatherLine extends LinearLayout {
    private static final Bricks.Spec SPEC = Bricks.find("line");
    final TextView date, weather;
    /** The size chosen in Customize: the most the text takes (it shrinks to fit its box). */
    private float sizeSp = SPEC.sdef();

    DateWeatherLine(Context c) {
        super(c);
        float dp = getResources().getDisplayMetrics().density;
        setGravity(Gravity.CENTER_VERTICAL);
        date = new TextView(c);
        weather = new TextView(c);
        weather.setPaddingRelative(Math.round(14 * dp), Math.round(Bricks.TEXT_PAD * dp), Math.round(8 * dp), Math.round(Bricks.TEXT_PAD * dp));
        for (TextView t : new TextView[]{date, weather}) {
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            Ui.fixedLine(t);
            addView(t);
        }
    }

    void look(SharedPreferences p, int fg, Typeface face, boolean light) {
        float dp = getResources().getDisplayMetrics().density;
        for (TextView t : new TextView[]{date, weather}) {
            t.setTextColor(fg);
            t.setTextSize(sizeSp = Bricks.clampSize(SPEC, p.getInt(SPEC.ksize(), SPEC.sdef())));
            t.setTypeface(Typeface.create(face, Typeface.BOLD));
            if (light) t.setShadowLayer(5 * dp, 0, dp, 0x66000000); else t.setShadowLayer(0, 0, 0, 0);
        }
    }

    /** In its fixed box the line shrinks, both texts alike, down to a readable size; past that the date ends in "…" (issue 184). */
    @Override
    protected void onMeasure(int w, int h) {
        if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY)
            Ui.fit(MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight(), sizeSp, EventSection.MIN_SP, date, weather);
        super.onMeasure(w, h);
    }

    void updateDate(SharedPreferences p, boolean clockDrawsDate, int battery) {
        String s = Outlook.dateLine(getContext(), p, clockDrawsDate, battery);
        if (HomeRefresh.changed(date.getText().toString(), s)) date.setText(s); // the same text: no new layout
        date.setVisibility(s.isEmpty() ? GONE : VISIBLE);
    }

    void updateWeather(SharedPreferences p) {
        Context c = getContext();
        JSONObject w = WeatherStore.current(c);
        weather.setVisibility(p.getBoolean("show_weather", true) ? VISIBLE : GONE);
        String t = Outlook.weatherText(c, w, p.getBoolean("fahrenheit", false));
        if (w != null && Wx.stale(w.optLong("time"), System.currentTimeMillis()))
            t += " · " + Prefs.time(c, w.optLong("time"));
        if (HomeRefresh.changed(weather.getText().toString(), t)) weather.setText(t);
        weather.setContentDescription(w == null ? null : T.t(c, Wx.txt(w.optInt("k", 3))) + ", " + t);
    }
}
