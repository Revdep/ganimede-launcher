package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Issue 202: Breezy Weather's Gadgetbridge payload read into the stored weather without Android. The shell parses the JSON
 * text with the platform's org.json into plain maps and lists; WeatherRead.breezy decides what is kept, in °C and ms.
 */
public class WeatherReadTest {
    private static final long MIDNIGHT = 1796428800L; // 2026-12-05T00:00Z, in seconds as Breezy sends times
    private static final long NOW = (MIDNIGHT + 11 * 3600 + 40 * 60) * 1000L; // 11:40Z, when the reading arrives

    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> o = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]);
        return o;
    }

    /**
     * A payload as Breezy's GadgetbridgeService builds it (main 0d710eca2e, :82-189): Kelvin as whole numbers, wind in km/h,
     * UV as a decimal, times in Unix seconds; a field Breezy has no value for is absent (Json without encodeDefaults).
     * The place is invented.
     */
    private static Map<String, Object> payload() {
        int[][] f = {{801, 289, 279, 0}, {500, 286, 280, 20}, {501, 284, 278, 60}, {502, 283, 277, 80}, {800, 287, 276, 5}, {600, 278, 271, 100}};
        List<Object> forecasts = new ArrayList<>();
        for (int i = 0; i < f.length; i++) {
            long day = MIDNIGHT + (i + 1) * 86_400L;
            forecasts.add(m("conditionCode", f[i][0], "maxTemp", f[i][1], "minTemp", f[i][2], "precipProbability", f[i][3],
                    "uvIndex", 1.8, "sunRise", day + 27_060, "sunSet", day + 59_340));
        }
        int[] pp = {0, 0, 10, 20, 30, 40, 55, 70, 60, 30, 10, 0};
        List<Object> hourly = new ArrayList<>();
        for (int i = 0; i < pp.length; i++)
            hourly.add(m("timestamp", MIDNIGHT + (11 + i) * 3600L, "temp", 285 - i / 3, "conditionCode", 803, "precipProbability", pp[i]));
        return m("timestamp", NOW / 1000, "location", "Zz Prova", "currentTemp", 285, "currentConditionCode", 803,
                "currentHumidity", 72, "todayMaxTemp", 288, "todayMinTemp", 280, "windSpeed", 14.4, "uvIndex", 2.6,
                "precipProbability", 10, "sunRise", MIDNIGHT + 27_000, "sunSet", MIDNIGHT + 59_400, "feelsLikeTemp", 283,
                "forecasts", forecasts, "hourly", hourly);
    }

    private static Map<String, Object> read(Map<String, Object> in) {
        return read(in, NOW);
    }

    private static Map<String, Object> read(Map<String, Object> in, long now) {
        Optional<Map<String, Object>> w = WeatherRead.breezy(in, now);
        yes(w.isPresent(), "a payload with a plausible current temperature is weather");
        return w.get();
    }

    private static Number num(Map<?, ?> o, String key) {
        Object v = o.get(key);
        yes(v instanceof Number, key + " is stored as a number: " + v);
        return (Number) v;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> at(Map<String, Object> o, String list, int i) {
        return (Map<String, Object>) list(o, list).get(i);
    }

    private static int size(Map<String, Object> o, String list) { return list(o, list).size(); }

    private static List<?> list(Map<String, Object> o, String key) {
        yes(o.get(key) instanceof List, key + " is stored as a list: " + o.get(key));
        return (List<?>) o.get(key);
    }

    public static void testBreezyPayloadExtras() {
        Map<String, Object> w = read(payload());
        near(9.85f, num(w, "feels").floatValue(), "feels like: 283 K is 9.85 °C");
        near(2.6f, num(w, "uv").floatValue(), "UV index as Breezy sent it");
        eq((MIDNIGHT + 27_000) * 1000L, num(w, "rise").longValue(), "sunrise 07:30Z, seconds to ms");
        eq((MIDNIGHT + 59_400) * 1000L, num(w, "set").longValue(), "sunset 16:30Z, seconds to ms");
        int[] rain = {10, 0, 20, 60, 80, 5, 100}; // today from the top level, then each forecast day
        eq(rain.length, size(w, "days"), "today plus six forecast days");
        for (int i = 0; i < rain.length; i++) eq(rain[i], num(at(w, "days", i), "pp").intValue(), "rain chance of day " + i);
    }

    public static void testBreezyPayloadKeepsWhatWasAlreadyStored() {
        Map<String, Object> w = read(payload());
        eq("Zz Prova", w.get("place"), "place");
        eq("Breezy Weather", w.get("src"), "source");
        near(11.85f, num(w, "t").floatValue(), "285 K is 11.85 °C");
        eq(3, num(w, "k").intValue(), "803 (broken clouds) is cloudy");
        eq(72, num(w, "hum").intValue(), "humidity");
        near(14.4f, num(w, "wind").floatValue(), "wind already in km/h");
        near(14.85f, num(at(w, "days", 0), "max").floatValue(), "today's max 288 K");
        near(6.85f, num(at(w, "days", 0), "min").floatValue(), "today's min 280 K");
        near(10.85f, num(at(w, "days", 3), "max").floatValue(), "third forecast day's max 284 K");
        eq(NOW, num(w, "time").longValue(), "received now");
        eq(12, size(w, "hours"), "the 11:00Z hour, 40 minutes ago, is still kept");
        eq((MIDNIGHT + 17 * 3600) * 1000L, num(at(w, "hours", 6), "ts").longValue(), "hour time in ms");
        eq(55, num(at(w, "hours", 6), "pp").intValue(), "hour rain chance");
    }

    public static void testMissingOrOutOfRangeExtrasAreDropped() {
        Map<String, Object> in = payload();
        in.put("feelsLikeTemp", 900);
        in.put("uvIndex", -1.0);
        in.put("precipProbability", 140);
        in.put("sunRise", MIDNIGHT + 60_000); // after the sunset
        @SuppressWarnings("unchecked") List<Map<String, Object>> f = (List<Map<String, Object>>) in.get("forecasts");
        f.get(2).put("precipProbability", 140);
        f.get(4).put("maxTemp", 900); // a broken day, left out as today
        @SuppressWarnings("unchecked") List<Map<String, Object>> h = (List<Map<String, Object>>) in.get("hourly");
        h.get(1).put("precipProbability", 140);
        Map<String, Object> w = read(in); // broken extras never throw the reading away
        yes(!w.containsKey("feels"), "900 K is not a feels-like temperature: " + w.get("feels"));
        yes(!w.containsKey("uv"), "a negative UV index is dropped: " + w.get("uv"));
        yes(!w.containsKey("rise") && !w.containsKey("set"), "a sunrise after the sunset drops both: " + w.get("rise") + " " + w.get("set"));
        yes(!at(w, "days", 0).containsKey("pp"), "today's 140% is dropped");
        yes(!at(w, "days", 3).containsKey("pp"), "a forecast day's 140% is dropped");
        near(10.85f, num(at(w, "days", 3), "max").floatValue(), "that day keeps its max");
        eq(7, size(w, "days"), "still today plus six days");
        yes(at(w, "days", 5) == null, "the 900 K day stays a hole, as today");
        eq(80, num(at(w, "days", 4), "pp").intValue(), "the next day keeps its rain chance");
        eq(-1, num(at(w, "hours", 1), "pp").intValue(), "an hour's 140% reads as no rain chance, the hour stays");
        eq(12, size(w, "hours"), "every hour is kept");
        near(11.85f, num(w, "t").floatValue(), "the temperature is kept");
    }

    public static void testAbsentExtrasAreNotStored() {
        Map<String, Object> in = payload();
        in.remove("feelsLikeTemp");
        in.remove("uvIndex");
        in.remove("sunSet"); // a sunrise alone makes no sunrise-sunset tile
        in.remove("precipProbability");
        Map<String, Object> w = read(in);
        yes(!w.containsKey("feels") && !w.containsKey("uv"), "no feels-like, no UV: " + w.get("feels") + " " + w.get("uv"));
        yes(!w.containsKey("rise") && !w.containsKey("set"), "no sunset: neither time is stored");
        yes(!at(w, "days", 0).containsKey("pp"), "no rain chance for today, not a 0");
    }

    public static void testZeroIsAValueNotAMissingOne() {
        Map<String, Object> in = payload();
        in.put("uvIndex", 0.0); // night
        Map<String, Object> w = read(in);
        eq(0, num(w, "uv").intValue(), "UV 0 at night is stored");
        eq(0, num(at(w, "days", 1), "pp").intValue(), "a 0% day is stored");
    }

    public static void testImplausibleCurrentTemperatureIsNotWeather() {
        Map<String, Object> in = payload();
        in.put("currentTemp", 900);
        eq(Optional.empty(), WeatherRead.breezy(in, NOW), "900 K: the whole reading is refused, as today: empty, never null (D10)");
    }

    // ---- issue 202, second round

    /** Every number in the reading, however deep: org.json cannot write a non-finite one (toString gives null). */
    private static void allFinite(Object v, String where) {
        if (v instanceof Double d) yes(Double.isFinite(d), where + " is a finite number: " + d);
        if (v instanceof Float f) yes(Float.isFinite(f), where + " is a finite number: " + f);
        if (v instanceof Map<?, ?> o) for (Map.Entry<?, ?> e : o.entrySet()) allFinite(e.getValue(), where + "." + e.getKey());
        if (v instanceof List<?> l) for (int i = 0; i < l.size(); i++) allFinite(l.get(i), where + "[" + i + "]");
    }

    public static void testNonFiniteNumbersAreMissing() {
        // Android's org.json reads 1e999 as Infinity and NaN as NaN; stored, they made the saved JSON null and erased the weather (D1).
        Map<String, Object> in = payload();
        in.put("windSpeed", Double.POSITIVE_INFINITY);
        in.put("currentHumidity", Double.NaN);
        in.put("uvIndex", Double.POSITIVE_INFINITY);
        in.put("feelsLikeTemp", Double.NaN);
        in.put("sunSet", Double.POSITIVE_INFINITY);
        @SuppressWarnings("unchecked") List<Map<String, Object>> f = (List<Map<String, Object>>) in.get("forecasts");
        f.get(0).put("precipProbability", Double.NaN);
        @SuppressWarnings("unchecked") List<Map<String, Object>> h = (List<Map<String, Object>>) in.get("hourly");
        h.get(2).put("precipProbability", Double.NEGATIVE_INFINITY);
        Map<String, Object> w = read(in);
        allFinite(w, "the reading");
        eq(-1, num(w, "wind").intValue(), "an infinite wind is a missing one");
        eq(-1, num(w, "hum").intValue(), "a NaN humidity is a missing one, not 0%");
        yes(!w.containsKey("uv") && !w.containsKey("feels"), "no UV, no feels-like: " + w.get("uv") + " " + w.get("feels"));
        yes(!w.containsKey("rise") && !w.containsKey("set"), "an infinite sunset drops both times");
        near(11.85f, num(w, "t").floatValue(), "the rest of the reading is kept");
    }

    public static void testAbsurdUvAndWindAreDropped() {
        Map<String, Object> in = payload();
        in.put("uvIndex", 1000.0);
        in.put("windSpeed", 1000.0);
        Map<String, Object> w = read(in);
        yes(!w.containsKey("uv"), "UV 1000 is not a UV index: " + w.get("uv"));
        eq(-1, num(w, "wind").intValue(), "1000 km/h is not a wind: missing");
        in.put("uvIndex", 20.0); // above the WHO scale's top step (11+), yet measured on high mountains
        in.put("windSpeed", 300.0); // a strong hurricane's sustained wind
        w = read(in);
        near(20f, num(w, "uv").floatValue(), "UV 20 is real: kept");
        near(300f, num(w, "wind").floatValue(), "300 km/h is real: kept");
    }

    public static void testSunTimesFarFromNowAreDropped() {
        Map<String, Object> in = payload();
        in.put("sunRise", 0L);
        in.put("sunSet", 1L);
        yes(!read(in).containsKey("rise"), "a sunrise in 1970 is not today's");
        in.put("sunRise", MIDNIGHT + 27_000);
        in.put("sunSet", 9_000_000_000_000_000_000L); // seconds whose ms overflow a long
        Map<String, Object> w = read(in);
        yes(!w.containsKey("rise") && !w.containsKey("set"), "a sunset no ms can hold drops both: " + w.get("rise") + " " + w.get("set"));
        in.put("sunRise", MIDNIGHT + 3 * 86_400L + 27_000);
        in.put("sunSet", MIDNIGHT + 3 * 86_400L + 59_400);
        yes(!read(in).containsKey("rise"), "times three days away are not today's");
    }

    public static void testTodaysSunTimesAreKeptLateInTheEvening() {
        long late = (MIDNIGHT + 23 * 3600 + 50 * 60) * 1000L; // 23:50Z: the sunrise was 16 h 20 min ago
        Map<String, Object> w = read(payload(), late);
        eq((MIDNIGHT + 27_000) * 1000L, num(w, "rise").longValue(), "today's sunrise, seen late the same day");
        eq((MIDNIGHT + 59_400) * 1000L, num(w, "set").longValue(), "today's sunset, seen late the same day");
    }

    public static void testAnExplicitNullTodayFallsBackToTheCurrentTemperature() {
        Map<String, Object> in = payload();
        in.put("todayMaxTemp", null); // JSON null, as the shell hands it over (D11)
        in.put("todayMinTemp", null);
        Map<String, Object> w = read(in);
        near(11.85f, num(at(w, "days", 0), "max").floatValue(), "no max for today: the current 285 K");
        near(11.85f, num(at(w, "days", 0), "min").floatValue(), "no min for today: the current 285 K");
    }

    public static void testAnHourOverIsNotStored() {
        Map<String, Object> in = payload();
        long nowS = NOW / 1000;
        in.put("hourly", List.of(m("timestamp", nowS - 3600, "temp", 285, "conditionCode", 803, "precipProbability", 0),
                m("timestamp", nowS - 3599, "temp", 285, "conditionCode", 803, "precipProbability", 0)));
        Map<String, Object> w = read(in);
        eq(1, size(w, "hours"), "the hour that started exactly an hour ago is over (D9: the pop-up's rule); the one a second later is kept");
        eq((nowS - 3599) * 1000L, num(at(w, "hours", 0), "ts").longValue(), "the hour kept");
    }
}
