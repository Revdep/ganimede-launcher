package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Backup;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.function.Consumer;

/**
 * Issue 202: the weather pop-up «a schede». The weather arrives as Breezy Weather sends it (its Gadgetbridge broadcast, the
 * same fields and units as GadgetbridgeService, an invented place), then a tap on the Home's weather opens the pop-up:
 * header «aggiornato … · Breezy Weather», main block with «Percepita», the «Prossime ore» and «Giorni» cards without visible
 * titles, the detail tiles on two columns. Which tiles show without their data is WxTest's (issue 110, «Convertiti in JUnit»).
 * Views: forecast_updated (header line), forecast_condition, forecast_feels and forecast_range (main block), forecast_hours
 * with forecast_hours_strip and its forecast_hour cells (forecast_hour_name), forecast_days and its forecast_day rows
 * (forecast_day_bar, forecast_day_max), forecast_humidity, forecast_wind, forecast_uv, forecast_sun (tiles), ask_positive
 * («Chiudi»); home_weather opens it. Issue 206: each hour's rain drop forecast_hour_rain and its chance forecast_hour_rain_pct.
 * Issue 216: the pop-up's vertical scroll container forecast_scroll. Every view is read on the main thread, inside an Espresso check.
 */
@RunWith(AndroidJUnit4.class)
public final class WeatherPopupFlow {
    private static final String ACTION = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER";
    private static final long HOUR = 3_600_000L;
    /** Six forecast days: OpenWeatherMap code, max and min in Kelvin, rain chance. */
    private static final int[][] WEEK = {{801, 289, 279, 0}, {500, 286, 280, 20}, {501, 284, 278, 60}, {502, 283, 277, 80}, {800, 287, 276, 5}, {600, 278, 271, 100}};
    /** A freezing week (-24° to -11°) with rain or snow every day: the widest temperatures and rain chances a row can hold. */
    private static final int[][] COLD = {{600, 262, 250, 100}, {601, 261, 249, 100}, {602, 263, 251, 90}, {600, 262, 252, 100}, {601, 260, 249, 100}, {602, 262, 250, 100}};

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private String fontScale; // the device's, put back after the test (null: it was unset); untouched when the test keeps it

    @After public void restoreFontScale() {
        if (fontScale != null) Shell.run(fontScale.equals("null") ? "settings delete system font_scale" : "settings put system font_scale " + fontScale);
    }

    private void largestFont() {
        fontScale = Shell.run("settings get system font_scale").trim();
        Shell.run("settings put system font_scale 2.0");
    }

    /**
     * Breezy's payload: Kelvin as whole numbers, km/h, Unix seconds. `count` hours from `first` (ms): from the hour we are
     * in, fifteen of them leave twelve ahead even when the hour changes between the broadcast and the pop-up (D12).
     */
    private static String payload(long first, int count, int[][] week) throws Exception {
        long now = System.currentTimeMillis(), midnight = startOfToday();
        JSONArray forecasts = new JSONArray();
        for (int[] d : week)
            forecasts.put(new JSONObject().put("conditionCode", d[0]).put("maxTemp", d[1]).put("minTemp", d[2]).put("precipProbability", d[3]));
        int[] pp = {0, 60, 80, 70, 40, 20, 10, 0, 0, 0, 0, 0, 0, 0, 0}; // 60% at the second hour: still ahead after one change
        JSONArray hourly = new JSONArray();
        for (int i = 0; i < count; i++)
            hourly.put(new JSONObject().put("timestamp", (first + i * HOUR) / 1000).put("temp", 285 - i / 3).put("conditionCode", 803)
                    .put("precipProbability", pp[i % pp.length]));
        return new JSONObject().put("timestamp", now / 1000).put("location", "Zz Prova").put("currentTemp", 285)
                .put("currentConditionCode", 802).put("currentHumidity", 72).put("todayMaxTemp", 288).put("todayMinTemp", 280)
                .put("windSpeed", 14.4).put("precipProbability", 10).put("feelsLikeTemp", 283).put("uvIndex", 2.6)
                .put("sunRise", (midnight + 7 * HOUR + HOUR / 2) / 1000).put("sunSet", (midnight + 16 * HOUR + HOUR / 2) / 1000)
                .put("forecasts", forecasts).put("hourly", hourly).toString();
    }

    private static String payload() throws Exception {
        return payload(System.currentTimeMillis() / HOUR * HOUR, 15, WEEK);
    }

    private static long startOfToday() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static void broadcast(String json) {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        app.sendBroadcast(new Intent(ACTION).setPackage(GanimedeRule.PKG).putExtra("WeatherJson", json));
    }

    /** Breezy's broadcast received and stored, the Home launched, its weather tapped: the pop-up open and focused. Returns the Home's weather, captured before the tap (D14). */
    private View open(SharedPreferences.Editor seed, String json) throws Exception {
        assertTrue(seed.commit());
        broadcast(json);
        ganimede.awaitPref(Backup.WEATHER, "the weather from Zz Prova", v -> v != null && v.toString().contains("Zz Prova"));
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        View home = WidgetPanelKit.capture(R.id.home_weather);
        onView(withId(R.id.home_weather)).perform(click());
        WidgetPanelKit.inFocusedDialog(R.id.forecast_updated);
        return home;
    }

    private View open() throws Exception {
        return open(ganimede.seed(), payload());
    }

    private static ViewInteraction popup(int id) {
        return onView(withId(id)).inRoot(WidgetPanelKit.dialogWith(R.id.forecast_updated));
    }

    /** Runs the body on the pop-up's root view, on the main thread (Espresso runs checks there). */
    private static void inPopup(Consumer<View> body) {
        popup(R.id.forecast_updated).check((v, missing) -> {
            if (missing != null) throw missing;
            body.accept(v.getRootView());
        });
    }

    private static <T extends View> List<T> all(View root, int id) {
        return WidgetPanelKit.descendantsWithId(root, id);
    }

    private static <T extends View> T one(View root, int id) {
        List<T> found = all(root, id);
        assertFalse("no view " + root.getResources().getResourceEntryName(id) + " in the pop-up", found.isEmpty());
        return found.get(0);
    }

    /** Every text inside the view, in order: a tile or a row is a group of labels. */
    private static String text(View v) {
        if (v instanceof TextView t) return t.getText().toString();
        StringBuilder all = new StringBuilder();
        if (v instanceof ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) all.append(text(g.getChildAt(i))).append(' ');
        return all.toString();
    }

    private static int dp(View v, float dp) {
        return Math.round(dp * v.getResources().getDisplayMetrics().density);
    }

    /** The text is shown whole: no ellipsis, and every line but the last ends at a space (no word broken in two). */
    private static void wholeWords(String what, TextView t) {
        Layout l = t.getLayout();
        assertNotNull(what + ": laid out", l);
        CharSequence s = t.getText();
        for (int i = 0; i < l.getLineCount(); i++) {
            assertEquals(what + ": «" + s + "» ellipsized on line " + i, 0, l.getEllipsisCount(i));
            int end = l.getLineEnd(i);
            if (i < l.getLineCount() - 1)
                assertTrue(what + ": «" + s + "» broken in the middle of a word after «" + s.subSequence(0, end) + "»",
                        Character.isWhitespace(s.charAt(end - 1)));
        }
    }

    @Test
    public void headerAndMainBlock() throws Exception {
        open();
        inPopup(root -> {
            String updated = text(one(root, R.id.forecast_updated));
            assertTrue("header: «aggiornato HH:MM · Breezy Weather», got " + updated, updated.contains("aggiornato") && updated.contains("· Breezy Weather"));
            String feels = text(one(root, R.id.forecast_feels));
            assertTrue("283 K feels like 10°, got " + feels, feels.contains("Percepita 10°"));
            String range = text(one(root, R.id.forecast_range));
            assertTrue("↑ 15° ↓ 7° and the first hour at 60%, got " + range, range.contains("↑") && range.contains("15°")
                    && range.contains("↓") && range.contains("7°") && range.contains("pioggia alle"));
        });
    }

    @Test
    public void nextHoursCard() throws Exception {
        open();
        inPopup(root -> {
            List<View> hours = all(root, R.id.forecast_hour);
            assertEquals("fifteen hours sent, at most twelve shown", 12, hours.size());
            String first = text(one(hours.get(0), R.id.forecast_hour_name));
            assertEquals("the first hour is the one we are in: «Ora»", "Ora", first);
            HorizontalScrollView strip = one(root, R.id.forecast_hours_strip);
            assertTrue("twelve hours do not fit a phone's width: the strip scrolls sideways", strip.canScrollHorizontally(1));
        });
    }

    /** D2: with fewer hours than the card can hold, the cells widen to its far edge (fillViewport), as in the mock. */
    @Test
    public void fewHoursFillTheCard() throws Exception {
        open(ganimede.seed(), payload((System.currentTimeMillis() / HOUR + 1) * HOUR, 3, WEEK)); // three hours, all ahead
        inPopup(root -> {
            Rect card = WidgetPanelKit.bounds(one(root, R.id.forecast_hours));
            List<View> hours = all(root, R.id.forecast_hour);
            assertEquals("three hours sent, three shown", 3, hours.size());
            Rect first = WidgetPanelKit.bounds(hours.get(0)), last = WidgetPanelKit.bounds(hours.get(2));
            int startGap = first.left - card.left, endGap = card.right - last.right;
            assertTrue("the strip spans the whole card: the gap after the last hour (" + endGap + " px) equals the one before the first ("
                    + startGap + " px)", Math.abs(endGap - startGap) <= 2);
            for (View h : hours)
                assertTrue("the cells share the card's width equally: " + h.getWidth() + " px against " + hours.get(0).getWidth(),
                        Math.abs(h.getWidth() - hours.get(0).getWidth()) <= 1);
            HorizontalScrollView strip = one(root, R.id.forecast_hours_strip);
            assertFalse("three hours fit: nothing to scroll", strip.canScrollHorizontally(1));
        });
    }

    /** D7: the first hour starts inside the card, as the Days rows do (14 dp), and the strip fades at the edge it scrolls past. */
    @Test
    public void stripStartsInsideTheCardAndFadesAtItsEdges() throws Exception {
        open();
        inPopup(root -> {
            Rect card = WidgetPanelKit.bounds(one(root, R.id.forecast_hours));
            Rect first = WidgetPanelKit.bounds(all(root, R.id.forecast_hour).get(0));
            assertTrue("the first hour " + (first.left - card.left) + " px from the card's edge, at least 14 dp (" + dp(root, 14) + " px)",
                    first.left - card.left >= dp(root, 14) - 1);
            HorizontalScrollView strip = one(root, R.id.forecast_hours_strip);
            assertTrue("a horizontal fading edge tells the strip scrolls", strip.isHorizontalFadingEdgeEnabled() && strip.getHorizontalFadingEdgeLength() > 0);
        });
    }

    /** D8, decision f: no visible «Prossime ore» / «Giorni» on the cards; the name is still there for TalkBack. */
    @Test
    public void cardsShowNoTitleButTalkBackHasIt() throws Exception {
        open();
        inPopup(root -> {
            for (Object[] card : new Object[][]{{R.id.forecast_hours, "Prossime ore"}, {R.id.forecast_days, "Giorni"}}) {
                View c = one(root, (Integer) card[0]);
                String title = (String) card[1];
                boolean spoken = false;
                for (View v : WidgetPanelKit.descendants(c, View.class)) {
                    if (v instanceof TextView t && v.isShown())
                        assertFalse("decision f: the card shows its title «" + title + "»", title.contentEquals(t.getText()));
                    spoken |= v.getContentDescription() != null && v.getContentDescription().toString().contains(title);
                }
                assertTrue("TalkBack still names the card «" + title + "»", spoken);
            }
        });
    }

    /** Issue 206: three hours, all ahead, with Breezy's rain chance 20%, 0% and none (the field left out). */
    private void openRainHours() throws Exception {
        JSONObject w = new JSONObject(payload((System.currentTimeMillis() / HOUR + 1) * HOUR, 3, WEEK));
        JSONArray hourly = w.getJSONArray("hourly");
        hourly.getJSONObject(0).put("precipProbability", 20);
        hourly.getJSONObject(1).put("precipProbability", 0);
        hourly.getJSONObject(2).remove("precipProbability");
        open(ganimede.seed(), w.toString());
    }

    /** The drop's fill: the ClipDrawable in the drop view's drawable (an ImageView's image, else its background). */
    private static ClipDrawable fill(View drop) {
        ClipDrawable c = clip(drop instanceof ImageView i ? i.getDrawable() : drop.getBackground());
        assertNotNull("issue 206: the drop is filled by a ClipDrawable, alone or a layer of a LayerDrawable", c);
        return c;
    }

    private static ClipDrawable clip(Drawable d) {
        if (d instanceof ClipDrawable c) return c;
        if (d instanceof LayerDrawable l)
            for (int i = 0; i < l.getNumberOfLayers(); i++) {
                ClipDrawable c = clip(l.getDrawable(i));
                if (c != null) return c;
            }
        return null;
    }

    /** Spec 1-3: under every hour a drop, filled from the bottom by the rain chance (level = % × 100), empty at 0% and without data. */
    @Test
    public void hourRainIsADropFilledByTheChance() throws Exception {
        openRainHours();
        inPopup(root -> {
            List<View> hours = all(root, R.id.forecast_hour);
            assertEquals("three hours sent, three shown", 3, hours.size());
            int[] level = {2000, 0, 0};
            String[] what = {"20%", "0%", "no rain chance"};
            for (int i = 0; i < 3; i++) {
                View drop = one(hours.get(i), R.id.forecast_hour_rain);
                assertTrue("hour " + i + " (" + what[i] + "): the drop is there even when empty", drop.isShown() && drop.getWidth() > 0 && drop.getHeight() > 0);
                assertEquals("hour " + i + " (" + what[i] + "): the drop's fill level is the chance × 100", level[i], fill(drop).getLevel());
            }
        });
    }

    /** Spec 2-3: the chance under the drop always, «0%» too; nothing under it when Breezy did not send it. */
    @Test
    public void hourRainChanceUnderTheDropAlsoAtZero() throws Exception {
        openRainHours();
        inPopup(root -> {
            List<View> hours = all(root, R.id.forecast_hour);
            assertEquals("three hours sent, three shown", 3, hours.size());
            assertEquals("20% under the first hour's drop", "20%", text(one(hours.get(0), R.id.forecast_hour_rain_pct)));
            assertEquals("spec 2: 0% is written under the empty drop", "0%", text(one(hours.get(1), R.id.forecast_hour_rain_pct)));
            List<View> none = all(hours.get(2), R.id.forecast_hour_rain_pct);
            assertTrue("spec 3: no number under the drop of an hour without rain chance, got «" + (none.isEmpty() ? "" : text(none.get(0))) + "»",
                    none.isEmpty() || text(none.get(0)).isEmpty());
        });
    }

    /** Spec 6: TalkBack says «pioggia 20%», «pioggia 0%», and nothing about rain for an hour without the chance. */
    @Test
    public void hourRainTalkBackSaysZeroButNotMissing() throws Exception {
        openRainHours();
        inPopup(root -> {
            List<View> hours = all(root, R.id.forecast_hour);
            assertEquals("three hours sent, three shown", 3, hours.size());
            String[] said = new String[3];
            for (int i = 0; i < 3; i++) said[i] = String.valueOf(hours.get(i).getContentDescription());
            assertTrue("the 20% hour says «pioggia 20%», got «" + said[0] + "»", said[0].contains("pioggia 20%"));
            assertTrue("spec 6: the 0% hour says «pioggia 0%», got «" + said[1] + "»", said[1].contains("pioggia 0%"));
            assertFalse("spec 6: an hour without the chance says nothing about rain, got «" + said[2] + "»", said[2].contains("pioggia"));
        });
    }

    @Test
    public void daysCard() throws Exception {
        open();
        popup(R.id.forecast_days).perform(scrollTo()).check(matches(isDisplayed()));
        inPopup(root -> {
            List<View> days = all(root, R.id.forecast_day);
            assertEquals("today and the six forecast days", 7, days.size());
            assertTrue("the first row is today, got " + text(days.get(0)), text(days.get(0)).contains("Oggi"));
            assertTrue("a rainy day shows its chance, got " + text(days.get(3)), text(days.get(3)).contains("60%"));
        });
    }

    @Test
    public void tilesInTwoColumns() throws Exception {
        open();
        popup(R.id.forecast_sun).perform(scrollTo()).check(matches(isDisplayed()));
        inPopup(root -> {
            assertTrue("humidity tile: " + text(one(root, R.id.forecast_humidity)), text(one(root, R.id.forecast_humidity)).contains("72%"));
            assertTrue("wind tile: " + text(one(root, R.id.forecast_wind)), text(one(root, R.id.forecast_wind)).contains("14 km/h"));
            assertTrue("UV 2.6 is shown as «3 · moderato»: " + text(one(root, R.id.forecast_uv)), text(one(root, R.id.forecast_uv)).contains("3 · moderato"));
            Rect hum = WidgetPanelKit.bounds(one(root, R.id.forecast_humidity)), wind = WidgetPanelKit.bounds(one(root, R.id.forecast_wind)),
                    uv = WidgetPanelKit.bounds(one(root, R.id.forecast_uv)), sun = WidgetPanelKit.bounds(one(root, R.id.forecast_sun));
            assertTrue("humidity and wind side by side: " + hum + " " + wind, hum.top == wind.top && hum.right <= wind.left);
            assertTrue("UV and sunrise side by side: " + uv + " " + sun, uv.top == sun.top && uv.right <= sun.left);
            assertTrue("the second row below the first, same columns: " + hum + " " + uv, uv.top >= hum.bottom && uv.left == hum.left);
        });
    }

    /** D6: in English the strip's first hour is «Now», short as the hours' names, not «This hour». */
    @Test
    public void englishFirstHourIsNow() throws Exception {
        open(ganimede.seed().putString("lang", "en"), payload());
        inPopup(root -> assertEquals("the English name of the hour we are in", "Now",
                text(one(all(root, R.id.forecast_hour).get(0), R.id.forecast_hour_name))));
    }

    /** D4: at the largest text, with freezing temperatures and rain every day, each row keeps a readable bar and its whole max. */
    @Test
    public void largestTextDaysKeepTheBarAndTheWholeMax() throws Exception {
        largestFont();
        open(ganimede.seed(), payload(System.currentTimeMillis() / HOUR * HOUR, 15, COLD));
        popup(R.id.forecast_days).perform(scrollTo());
        inPopup(root -> {
            List<View> days = all(root, R.id.forecast_day);
            assertEquals("today and the six forecast days", 7, days.size());
            for (int i = 0; i < days.size(); i++) {
                View row = days.get(i);
                Rect r = WidgetPanelKit.bounds(row);
                View bar = one(row, R.id.forecast_day_bar);
                assertTrue("row " + i + ": the week's bar " + bar.getWidth() + " px, at least 45 dp (half the mock's 90 dp): " + dp(root, 45) + " px",
                        bar.getWidth() >= dp(root, 45));
                TextView max = one(row, R.id.forecast_day_max);
                Rect m = WidgetPanelKit.bounds(max);
                assertTrue("row " + i + ": the max «" + max.getText() + "» " + m + " inside its row " + r, m.left >= r.left && m.right <= r.right);
                wholeWords("row " + i + ": the max", max);
                float room = max.getWidth() - max.getTotalPaddingLeft() - max.getTotalPaddingRight();
                assertTrue("row " + i + ": the max «" + max.getText() + "» needs " + max.getPaint().measureText(max.getText().toString())
                        + " px, has " + room, max.getPaint().measureText(max.getText().toString()) <= room + 0.5f);
                for (TextView t : WidgetPanelKit.descendants(row, TextView.class)) {
                    if (!t.getText().toString().endsWith("%")) continue;
                    Rect p = WidgetPanelKit.bounds(t);
                    assertTrue("row " + i + ": the rain chance «" + t.getText() + "» " + p + " inside its row " + r, p.left >= r.left && p.right <= r.right);
                    wholeWords("row " + i + ": the rain chance", t);
                }
            }
        });
    }

    /** D5: at the largest text the condition and the feels-like never break a word: they go under the temperature. */
    @Test
    public void largestTextMainBlockNeverBreaksAWord() throws Exception {
        largestFont();
        open();
        inPopup(root -> {
            TextView cond = one(root, R.id.forecast_condition);
            assertEquals("802 is partly cloudy", "Parzialmente nuvoloso", cond.getText().toString());
            wholeWords("the condition", cond);
            wholeWords("the feels-like", one(root, R.id.forecast_feels));
        });
    }

    /** D1: a number org.json cannot write (1e999 reads as Infinity) is a missing value; the weather is saved, never erased. */
    @Test
    public void aNumberTooBigNeverErasesTheWeather() throws Exception {
        assertTrue(ganimede.seed().commit());
        String json = payload();
        broadcast(json);
        ganimede.awaitPref(Backup.WEATHER, "the weather from Zz Prova", v -> v != null && v.toString().contains("Zz Prova"));
        String broken = json.replace("\"windSpeed\":14.4", "\"windSpeed\":1e999").replace("\"uvIndex\":2.6", "\"uvIndex\":1e999")
                .replace("Zz Prova", "Zz Rotto");
        assertTrue("the payload carries the two numbers to break", broken.contains("\"windSpeed\":1e999") && broken.contains("\"uvIndex\":1e999"));
        broadcast(broken);
        ganimede.awaitPref(Backup.WEATHER, "the weather from Zz Rotto, without wind and UV", v -> v != null && v.toString().contains("Zz Rotto"));
    }

    /** Issue 216, spec 1: the pop-up's vertical scroll has no scroll bar at all, so none flashes when it opens. */
    @Test
    public void popupScrollHasNoVerticalScrollBar() throws Exception {
        open();
        popup(R.id.forecast_scroll).check(matches(isDisplayed())).check((v, missing) -> {
            if (missing != null) throw missing;
            assertFalse("issue 216: the weather pop-up's scroll shows no vertical scroll bar", v.isVerticalScrollBarEnabled());
        });
    }

    @Test
    public void closeShutsThePopup() throws Exception {
        View home = open();
        WidgetPanelKit.answerConfirmation(R.id.ask_positive, R.id.forecast_updated, home);
    }
}
