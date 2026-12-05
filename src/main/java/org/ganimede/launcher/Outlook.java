package org.ganimede.launcher;

import org.ganimede.launcher.core.ClockText;
import org.ganimede.launcher.core.EventList;
import org.ganimede.launcher.core.HomeRefresh;
import org.ganimede.launcher.core.Wx;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Handler;
import android.provider.CalendarContract;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** What's ahead: the weather and next-event lines under the clock, the forecast and the agenda. */
final class Outlook {
    private static final int REQ_CAL = 13;

    private final Ui ui;
    private final Handler handler;
    private final EventSection event;
    /** The calendar is read on one background thread: refreshes queue up there instead of piling up threads. */
    static final ExecutorService CALENDAR = Executors.newSingleThreadExecutor();

    Outlook(Ui ui, Handler handler, EventSection event) {
        this.ui = ui;
        this.handler = handler;
        this.event = event;
    }

    private boolean fahrenheit() {
        return ui.prefs.getBoolean("fahrenheit", false);
    }

    /** The line under the clock (shared with the settings' preview): the date unless the clock draws it, the battery (percent, 0: unknown). */
    static String dateLine(Context c, SharedPreferences p, boolean clockDrawsDate, int battery) {
        StringBuilder s = new StringBuilder();
        if (p.getBoolean("show_date", true) && !clockDrawsDate)
            s.append(new SimpleDateFormat("EEE, d MMM", T.locale(c)).format(new Date()));
        int pct = p.getBoolean("show_battery", false) ? battery : 0;
        if (pct > 0) s.append(s.length() > 0 ? "  " : "").append(pct).append('%');
        return s.toString();
    }

    /** The battery charge in percent, from the sticky BATTERY_CHANGED (no receiver is registered); 0 when the phone doesn't say. */
    static int battery(Context c) {
        return battery(c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    /** The charge a BATTERY_CHANGED intent reports (null: none), as the Home and its preview show it. */
    static int battery(Intent i) {
        return i == null ? 0 : HomeRefresh.batteryPercent(i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                i.getIntExtra(BatteryManager.EXTRA_SCALE, -1));
    }

    /** The weather next to the date (shared with the settings' preview), or a hint to set it up. */
    static String weatherText(Context c, JSONObject w, boolean fahrenheit) {
        return w == null ? "☁ " + T.t(c, "set weather") : Wx.sym(w.optInt("k", 3)) + " " + Wx.temp(w.optDouble("t"), fahrenheit);
    }

    /** Index of today in the weather's "days" (it may have come days ago). */
    static int dayShift(JSONObject w) {
        long now = System.currentTimeMillis();
        return Wx.dayShift(w.optLong("time", now), now);
    }

    /** Tap: the forecast (or Breezy Weather, if chosen in settings). */
    void onWeatherTap() {
        Intent b = WeatherStore.breezy(ui.a);
        if (b != null && "breezy".equals(ui.prefs.getString("wx_tap", "forecast"))) ui.open(b);
        else showForecast();
    }

    void showForecast() {
        JSONObject w = WeatherStore.current(ui.prefs);
        if (w == null) {
            ui.settings();
            return;
        }
        ScrollView sv = new ScrollView(ui.a);
        sv.setId(R.id.forecast_scroll);
        sv.setVerticalScrollBarEnabled(false); // no flash on open, as AppList and the Home favourites (issue 216)
        sv.addView(new Forecast(ui, w, fahrenheit()).view());
        Ask d = ui.ask()
                .setTitle(w.optString("place", ui.tr("Weather")))
                .setView(sv)
                .setPositiveButton(ui.tr("Close"), null);
        Intent b = WeatherStore.breezy(ui.a);
        if (b != null) d.setNegativeButton(ui.tr("Breezy Weather"), (x, y) -> ui.open(b));
        d.show();
    }

    // ---- calendar

    /** The next events under the clock: the section reads the calendar itself, and a tap on it opens the agenda. */
    void updateEvent() {
        event.update(ui.prefs, this::showAgenda);
    }

    /** Whether a tap on the date shows Ganimede's agenda (else the calendar app). */
    boolean opensAgenda() { return ui.prefs.getBoolean("agenda", true); }

    void onDateTap() {
        if (ClockText.dateTarget(opensAgenda()) == ClockText.DateTarget.CALENDAR) {
            ui.open(calendarNow());
            return;
        }
        if (!Agenda.allowed(ui.a)) {
            ui.a.requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL);
            return;
        }
        showAgenda();
    }

    void onPermissionResult(int req) {
        if (req == REQ_CAL && Agenda.allowed(ui.a)) { updateEvent(); showAgenda(); }
    }

    private static Intent calendarNow() {
        return new Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                .appendPath(String.valueOf(System.currentTimeMillis())).build());
    }

    /** The agenda: the next two weeks of events, each day with its forecast. */
    void showAgenda() {
        Set<String> hidden = ui.prefs.getStringSet("cal_hidden", Set.of());
        CALENDAR.execute(() -> { // the calendar provider can be slow: never on the main thread
            if (ui.a.isDestroyed()) return;
            List<Agenda.Event> events = Agenda.upcoming(ui.a, EventList.DAYS, hidden);
            handler.post(() -> { if (!ui.a.isDestroyed()) showAgenda(events); });
        });
    }

    private void showAgenda(List<Agenda.Event> events) {
        LinearLayout box = new LinearLayout(ui.a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPaddingRelative(0, ui.dp(10), 0, ui.dp(10));
        JSONObject w = WeatherStore.current(ui.prefs);
        JSONArray days = w == null ? null : w.optJSONArray("days");
        int shift = w == null ? 0 : dayShift(w); // days[0] is the day the weather came
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEEE d MMMM", T.locale(ui.a));
        String lastDay = null;
        long now = System.currentTimeMillis();
        for (Agenda.Event e : events) {
            long start = Math.max(e.begin, now);
            String day = dayFmt.format(new Date(start));
            if (!day.equals(lastDay)) {
                lastDay = day;
                int off = Wx.daysBetween(now, start);
                TextView h = popupText();
                h.setTextSize(16);
                h.setTypeface(Typeface.create(ui.face, Typeface.BOLD));
                h.setTextColor(ui.accentText());
                h.setPaddingRelative(0, ui.dp(16), 0, ui.dp(4));
                String wx = "";
                int at = days == null ? -1 : Wx.dayIndex(off, shift, days.length());
                if (at >= 0 && days.optJSONObject(at) != null) {
                    JSONObject d = days.optJSONObject(at);
                    wx = "    " + Wx.sym(d.optInt("k", 3)) + " " + Wx.temp(d.optDouble("max"), fahrenheit())
                            + " / " + Wx.temp(d.optDouble("min"), fahrenheit());
                }
                h.setText((off == 0 ? ui.tr("Today") : off == 1 ? ui.tr("Tomorrow") : day) + wx);
                box.addView(h);
            }
            TextView t = popupText();
            t.setId(R.id.agenda_event_row);
            t.setTextSize(16);
            String when = e.allDay ? ui.tr("All day") : Prefs.time(ui.a, e.begin)
                    + "–" + Prefs.time(ui.a, e.end);
            SpannableString s = new SpannableString("● " + when + "   " + e.title
                    + (e.where == null || e.where.isEmpty() ? "" : "\n    " + e.where));
            s.setSpan(new ForegroundColorSpan(e.color), 0, 1, 0);
            t.setText(s);
            t.setPaddingRelative(0, ui.dp(6), 0, ui.dp(6));
            t.setOnClickListener(v -> ui.open(new Intent(Intent.ACTION_VIEW,
                    ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))));
            box.addView(t);
        }
        if (events.isEmpty()) {
            TextView t = popupText();
            t.setText(ui.tr("No events in the next two weeks."));
            t.setPaddingRelative(0, ui.dp(12), 0, ui.dp(12));
            box.addView(t);
        }
        ScrollView sv = new ScrollView(ui.a);
        sv.addView(box);
        ui.ask()
                .setTitle(ui.tr("Your agenda"))
                .setView(sv)
                .setPositiveButton(ui.tr("New event"), (d, x) -> ui.open(new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)))
                .setNeutralButton(ui.tr("Calendar"), (d, x) -> ui.open(calendarNow()))
                .setNegativeButton(ui.tr("Close"), null)
                .show();
    }

    /** A text of the weather and agenda pop-ups, in the home's font and the dialog's text colour. */
    private TextView popupText() {
        return ui.plain(14, false, ui.pal().text);
    }
}
