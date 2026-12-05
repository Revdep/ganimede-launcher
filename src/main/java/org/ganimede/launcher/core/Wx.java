package org.ganimede.launcher.core;

/** Weather codes and units, shared by both weather sources. Plain Java so it can be checked off-device. */
public final class Wx {
    public static final String[] SYM = {"☀", "🌤", "⛅", "☁", "🌫", "🌦", "🌧", "❄", "⛈"};
    public static final String[] TXT = {"Clear", "Mostly clear", "Partly cloudy", "Cloudy", "Fog", "Drizzle", "Rain", "Snow", "Thunderstorm"};
    /** Breezy Weather's two builds, the only apps whose weather is taken. */
    public static final java.util.List<String> BREEZY_PACKAGES = java.util.List.of("org.breezyweather", "org.breezyweather.fdroid");
    private static final long HOUR = 3_600_000L;
    /** The rain chance (%) from which an hour is "rain at …" in the forecast (issue 202, decision a). */
    private static final int RAIN_PCT = 50;

    public static boolean isBreezy(String pkg) {
        return pkg != null && BREEZY_PACKAGES.contains(pkg);
    }

    /** The symbol and the words for a weather kind; an unknown kind (bad stored data) shows the nearest one. */
    public static String sym(int kind) {
        return SYM[Math.max(0, Math.min(SYM.length - 1, kind))];
    }

    public static String txt(int kind) {
        return TXT[Math.max(0, Math.min(TXT.length - 1, kind))];
    }

    /** OpenWeatherMap-style code (what Breezy Weather sends through Gadgetbridge) to a kind. */
    public static int owmKind(int c) {
        if (c >= 200 && c < 300) return 8;
        if (c >= 300 && c < 400) return 5;
        if (c == 511) return 7;
        if (c >= 500 && c < 600) return 6;
        if (c >= 600 && c < 700) return 7;
        if (c >= 700 && c < 800) return 4;
        if (c == 800) return 0;
        if (c == 801) return 1;
        if (c == 802) return 2;
        return 3;
    }

    public static double kelvinToC(double k) {
        return k - 273.15;
    }

    /** Anything outside 150-350 K is not weather. */
    public static boolean plausibleKelvin(double k) {
        return k >= 150 && k <= 350;
    }

    /** An hourly entry (ms) is kept unless it is more than an hour old. */
    public static boolean hourStillAhead(long ts, long now) {
        return ts >= now - HOUR;
    }

    /** The positions of the hourly entries (ms) worth showing now. */
    public static java.util.List<Integer> hoursAhead(long[] ts, long now) {
        java.util.List<Integer> ahead = new java.util.ArrayList<>();
        for (int i = 0; i < ts.length; i++) if (hourStillAhead(ts[i], now)) ahead.add(i);
        return ahead;
    }

    /** Whether the hourly entry starting at ts (ms) is not over yet. */
    private static boolean notOver(long ts, long now) {
        return now < ts + HOUR;
    }

    /** Whether the hourly entry starting at ts (ms) is the hour we are in: the strip's «Now». */
    public static boolean isNow(long ts, long now) {
        return ts <= now && notOver(ts, now);
    }

    /** The positions of the hourly entries (ms) for the forecast's strip: the hour we are in and the next, twelve at most. */
    public static java.util.List<Integer> nextHours(long[] ts, long now) {
        java.util.List<Integer> next = new java.util.ArrayList<>();
        for (int i = 0; i < ts.length && next.size() < 12; i++) if (notOver(ts[i], now)) next.add(i);
        return next;
    }

    /** The position of the first hour not over whose rain chance (%) is 50 or more, or -1 when there is none. */
    public static int rainHour(long[] ts, int[] pp, long now) {
        for (int i = 0; i < ts.length; i++) if (notOver(ts[i], now) && pp[i] >= RAIN_PCT) return i;
        return -1;
    }

    /** The UV index's level on the WHO scale, for the value as shown (rounded). */
    public static String uvTxt(double uv) {
        long r = Math.round(uv);
        return r <= 2 ? "Low" : r <= 5 ? "Moderate" : r <= 7 ? "High" : r <= 10 ? "Very high" : "Extreme";
    }

    /** Where v sits on a bar from lo to hi that is `width` long, kept on the bar; a bar with no span puts it in the middle. */
    public static float barX(double v, double lo, double hi, float width) {
        return hi > lo ? (float) (Math.max(0, Math.min(1, (v - lo) / (hi - lo))) * width) : width / 2;
    }

    /** A reading received (ms) more than three hours ago is old. */
    public static boolean stale(long received, long now) {
        return now - received > 3 * HOUR;
    }

    /** Celsius in, rounded display text out. */
    public static String temp(double c, boolean fahrenheit) {
        return Math.round(fahrenheit ? c * 9 / 5 + 32 : c) + "°";
    }

    /**
     * Calendars store all-day events at midnight UTC of their date: the same date's midnight here, so "today" and
     * "tomorrow" follow the phone's own days whatever its time zone.
     */
    public static long allDayToLocal(long utcMidnight) {
        java.util.Calendar u = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        u.setTimeInMillis(utcMidnight);
        java.util.Calendar l = java.util.Calendar.getInstance();
        l.clear();
        l.set(u.get(java.util.Calendar.YEAR), u.get(java.util.Calendar.MONTH), u.get(java.util.Calendar.DAY_OF_MONTH));
        return l.getTimeInMillis();
    }

    /** Calendar days from one moment to another, in the phone's time zone (rounded: a DST day has 23 or 25 hours). */
    public static int daysBetween(long from, long to) {
        return (int) Math.round((startOfDay(to) - startOfDay(from)) / 86_400_000.0);
    }

    /** Index of today in a forecast's days, received at that moment (days[0] is the day it came). */
    public static int dayShift(long received, long now) {
        return Math.max(0, daysBetween(received, now));
    }

    private static long startOfDay(long t) {
        java.util.Calendar d = java.util.Calendar.getInstance();
        d.setTimeInMillis(t);
        d.set(java.util.Calendar.HOUR_OF_DAY, 0);
        d.set(java.util.Calendar.MINUTE, 0);
        d.set(java.util.Calendar.SECOND, 0);
        d.set(java.util.Calendar.MILLISECOND, 0);
        return d.getTimeInMillis();
    }

    /** Index in the forecast days of the event day `off` days from today, or -1 when it is past or beyond the forecast. */
    public static int dayIndex(int off, int shift, int len) {
        int at = off + shift;
        return off >= 0 && at < len ? at : -1;
    }

    private Wx() {}
}
