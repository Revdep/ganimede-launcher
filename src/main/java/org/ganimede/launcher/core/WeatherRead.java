package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Breezy Weather's shared weather (the open Gadgetbridge WeatherSpec: Kelvin, OpenWeatherMap codes, Unix seconds), read by
 * the shell into plain maps and lists, turned into the stored reading: °C and ms. A field Breezy left out or sent out of
 * range is not stored, so what shows it does not appear; it never throws the rest of the reading away.
 */
public final class WeatherRead {
    public static final String BREEZY = "Breezy Weather";

    /** The reading to store; null when the current or today's temperatures are missing or not weather (150–350 K). */
    public static Map<String, Object> breezy(Map<String, ?> in, long now) {
        double t = celsius(in.get("currentTemp"));
        double max = in.containsKey("todayMaxTemp") ? celsius(in.get("todayMaxTemp")) : t;
        double min = in.containsKey("todayMinTemp") ? celsius(in.get("todayMinTemp")) : t;
        if (Double.isNaN(t) || Double.isNaN(max) || Double.isNaN(min)) return null;
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("src", BREEZY);
        // Shown on screen: short, printable text only.
        o.put("place", Safe.printable(in.get("location") instanceof String s ? s : "", 48));
        o.put("t", t);
        int k = kind(in.get("currentConditionCode"));
        o.put("k", k);
        o.put("hum", (int) num(in.get("currentHumidity"), -1));
        o.put("wind", num(in.get("windSpeed"), -1));
        double feels = celsius(in.get("feelsLikeTemp"));
        if (!Double.isNaN(feels)) o.put("feels", feels);
        double uv = num(in.get("uvIndex"), -1);
        if (uv >= 0) o.put("uv", uv);
        long rise = (long) num(in.get("sunRise"), -1), set = (long) num(in.get("sunSet"), -1);
        if (rise >= 0 && rise < set) { // both or neither: one alone makes no sunrise-sunset tile
            o.put("rise", rise * 1000L);
            o.put("set", set * 1000L);
        }
        List<Object> days = new ArrayList<>();
        days.add(day(max, min, k, in.get("precipProbability")));
        List<?> f = list(in.get("forecasts"));
        for (int i = 0; i < f.size() && i < 10; i++) days.add(f.get(i) instanceof Map<?, ?> d ? forecastDay(d) : null);
        o.put("days", days);
        // Newer Breezy/Gadgetbridge payloads also carry an hourly list.
        List<Object> hours = new ArrayList<>();
        List<?> h = list(in.get("hourly"));
        for (int i = 0; i < h.size() && hours.size() < 24; i++) {
            if (!(h.get(i) instanceof Map<?, ?> e)) continue;
            long ts = (long) num(e.get("timestamp"), 0) * 1000L;
            double ht = celsius(e.get("temp"));
            if (Double.isNaN(ht) || !Wx.hourStillAhead(ts, now)) continue; // one broken or past hour is left out
            Map<String, Object> hour = new LinkedHashMap<>();
            hour.put("ts", ts);
            hour.put("t", ht);
            hour.put("k", kind(e.get("conditionCode")));
            hour.put("pp", percent(e.get("precipProbability")));
            hours.add(hour);
        }
        o.put("hours", hours);
        o.put("time", now);
        return o;
    }

    /** A forecast day, or null (a hole, as the days keep their places) when its temperatures are not weather. */
    private static Map<String, Object> forecastDay(Map<?, ?> d) {
        double max = celsius(d.get("maxTemp")), min = celsius(d.get("minTemp"));
        return Double.isNaN(max) || Double.isNaN(min) ? null : day(max, min, kind(d.get("conditionCode")), d.get("precipProbability"));
    }

    private static Map<String, Object> day(double max, double min, int kind, Object rain) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("max", max);
        d.put("min", min);
        d.put("k", kind);
        int pp = percent(rain);
        if (pp >= 0) d.put("pp", pp);
        return d;
    }

    /** An OpenWeatherMap code to a kind; a missing one reads as 800, clear sky. */
    private static int kind(Object code) {
        return Wx.owmKind((int) num(code, 800));
    }

    /** Kelvin to °C, NaN for what can't be weather. */
    private static double celsius(Object kelvin) {
        double k = num(kelvin, Double.NaN);
        return Wx.plausibleKelvin(k) ? Wx.kelvinToC(k) : Double.NaN;
    }

    /** A chance in percent, -1 when missing or outside 0–100. */
    private static int percent(Object v) {
        double p = num(v, -1);
        return p >= 0 && p <= 100 ? (int) p : -1;
    }

    private static double num(Object v, double missing) {
        return v instanceof Number n ? n.doubleValue() : missing;
    }

    private static List<?> list(Object v) {
        return v instanceof List<?> l ? l : List.of();
    }

    private WeatherRead() {}
}
