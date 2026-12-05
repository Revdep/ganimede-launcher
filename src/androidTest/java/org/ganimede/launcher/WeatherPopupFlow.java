package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Backup;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 202: the weather pop-up «a schede». The weather arrives as Breezy Weather sends it (its Gadgetbridge broadcast, the
 * same fields and units as GadgetbridgeService, an invented place), then a tap on the Home's weather opens the pop-up:
 * header «aggiornato … · Breezy Weather», main block with «Percepita», the «Prossime ore» and «Giorni» cards, the detail
 * tiles on two columns; a tile without data is not there.
 * Views: forecast_updated (header line), forecast_feels and forecast_range (main block), forecast_hours and its
 * forecast_hour cells, forecast_days and its forecast_day rows, forecast_humidity, forecast_wind, forecast_uv, forecast_sun
 * (tiles), ask_positive («Chiudi»); home_weather opens it.
 */
@RunWith(AndroidJUnit4.class)
public final class WeatherPopupFlow {
    private static final String ACTION = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER";
    private static final long HOUR = 3_600_000L;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /** Breezy's payload around now: Kelvin as whole numbers, km/h, Unix seconds; `full` false leaves out what a source may lack. */
    private static String payload(boolean full) throws Exception {
        long now = System.currentTimeMillis(), hour0 = now / HOUR * HOUR, midnight = startOfToday();
        JSONArray forecasts = new JSONArray();
        int[][] f = {{801, 289, 279, 0}, {500, 286, 280, 20}, {501, 284, 278, 60}, {502, 283, 277, 80}, {800, 287, 276, 5}, {600, 278, 271, 100}};
        for (int[] d : f)
            forecasts.put(new JSONObject().put("conditionCode", d[0]).put("maxTemp", d[1]).put("minTemp", d[2]).put("precipProbability", d[3]));
        int[] pp = full ? new int[]{0, 10, 30, 60, 80, 40, 20, 10, 0, 0, 0, 0, 0, 0} : new int[]{0, 10, 30, 40, 20, 10, 0, 0, 0, 0, 0, 0, 0, 0};
        JSONArray hourly = new JSONArray();
        for (int i = 0; i < pp.length; i++) // fourteen hours from the one we are in: the strip shows twelve
            hourly.put(new JSONObject().put("timestamp", (hour0 + i * HOUR) / 1000).put("temp", 285 - i / 3).put("conditionCode", 803)
                    .put("precipProbability", pp[i]));
        JSONObject in = new JSONObject().put("timestamp", now / 1000).put("location", "Zz Prova").put("currentTemp", 285)
                .put("currentConditionCode", 803).put("currentHumidity", 72).put("todayMaxTemp", 288).put("todayMinTemp", 280)
                .put("windSpeed", 14.4).put("precipProbability", 10).put("forecasts", forecasts).put("hourly", hourly);
        if (full) in.put("feelsLikeTemp", 283).put("uvIndex", 2.6)
                .put("sunRise", (midnight + 7 * HOUR + HOUR / 2) / 1000).put("sunSet", (midnight + 16 * HOUR + HOUR / 2) / 1000);
        return in.toString();
    }

    private static long startOfToday() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Breezy's broadcast received and stored, the Home launched, its weather tapped: the pop-up open and focused. */
    private void open(boolean full) throws Exception {
        assertTrue(ganimede.seed().commit());
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        app.sendBroadcast(new Intent(ACTION).setPackage(GanimedeRule.PKG).putExtra("WeatherJson", payload(full)));
        ganimede.awaitPref(Backup.WEATHER, "the weather from Zz Prova", v -> v != null && v.toString().contains("Zz Prova"));
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_weather)).perform(click());
        WidgetPanelKit.inFocusedDialog(R.id.forecast_updated);
    }

    private static ViewInteraction popup(int id) {
        return onView(withId(id)).inRoot(WidgetPanelKit.dialogWith(R.id.forecast_updated));
    }

    private static View view(int id) {
        View[] hit = new View[1];
        popup(id).check((v, missing) -> {
            if (missing != null) throw missing;
            hit[0] = v;
        });
        return hit[0];
    }

    /** Every text inside the view, in order: a tile or a row is a group of labels. */
    private static String text(View v) {
        if (v instanceof TextView t) return t.getText().toString();
        StringBuilder all = new StringBuilder();
        if (v instanceof ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) all.append(text(g.getChildAt(i))).append(' ');
        return all.toString();
    }

    private static List<View> all(int id) {
        return WidgetPanelKit.descendantsWithId(view(R.id.forecast_updated).getRootView(), id);
    }

    @Test
    public void headerAndMainBlock() throws Exception {
        open(true);
        String updated = text(view(R.id.forecast_updated));
        assertTrue("header: «aggiornato HH:MM · Breezy Weather», got " + updated, updated.contains("aggiornato") && updated.contains("· Breezy Weather"));
        String feels = text(view(R.id.forecast_feels));
        assertTrue("283 K feels like 10°, got " + feels, feels.contains("Percepita 10°"));
        String range = text(view(R.id.forecast_range));
        assertTrue("↑ 15° ↓ 7° and the first hour at 60%, got " + range, range.contains("↑") && range.contains("15°")
                && range.contains("↓") && range.contains("7°") && range.contains("pioggia alle"));
    }

    @Test
    public void nextHoursCard() throws Exception {
        open(true);
        assertTrue("the card's title", text(view(R.id.forecast_hours)).contains("Prossime ore"));
        List<View> hours = all(R.id.forecast_hour);
        assertEquals("fourteen hours sent, at most twelve shown", 12, hours.size());
        assertTrue("the first hour is the one we are in: «Ora», got " + text(hours.get(0)), text(hours.get(0)).contains("Ora"));
        View strip = hours.get(0);
        while (strip != null && !(strip instanceof HorizontalScrollView)) strip = (View) strip.getParent();
        assertTrue("twelve hours do not fit a phone's width: the strip scrolls sideways", strip != null && strip.canScrollHorizontally(1));
    }

    @Test
    public void daysCard() throws Exception {
        open(true);
        popup(R.id.forecast_days).perform(scrollTo()).check(matches(isDisplayed()));
        assertTrue("the card's title", text(view(R.id.forecast_days)).contains("Giorni"));
        List<View> days = all(R.id.forecast_day);
        assertEquals("today and the six forecast days", 7, days.size());
        assertTrue("the first row is today, got " + text(days.get(0)), text(days.get(0)).contains("Oggi"));
        assertTrue("a rainy day shows its chance, got " + text(days.get(3)), text(days.get(3)).contains("60%"));
    }

    @Test
    public void tilesInTwoColumns() throws Exception {
        open(true);
        popup(R.id.forecast_sun).perform(scrollTo()).check(matches(isDisplayed()));
        assertTrue("humidity tile: " + text(view(R.id.forecast_humidity)), text(view(R.id.forecast_humidity)).contains("72%"));
        assertTrue("wind tile: " + text(view(R.id.forecast_wind)), text(view(R.id.forecast_wind)).contains("14 km/h"));
        assertTrue("UV 2.6 is shown as «3 · moderato»: " + text(view(R.id.forecast_uv)), text(view(R.id.forecast_uv)).contains("3 · moderato"));
        Rect hum = WidgetPanelKit.bounds(view(R.id.forecast_humidity)), wind = WidgetPanelKit.bounds(view(R.id.forecast_wind)),
                uv = WidgetPanelKit.bounds(view(R.id.forecast_uv)), sun = WidgetPanelKit.bounds(view(R.id.forecast_sun));
        assertTrue("humidity and wind side by side: " + hum + " " + wind, hum.top == wind.top && hum.right <= wind.left);
        assertTrue("UV and sunrise side by side: " + uv + " " + sun, uv.top == sun.top && uv.right <= sun.left);
        assertTrue("the second row below the first, same columns: " + hum + " " + uv, uv.top >= hum.bottom && uv.left == hum.left);
    }

    @Test
    public void tileWithoutDataIsAbsent() throws Exception {
        open(false);
        popup(R.id.forecast_humidity).check(matches(isDisplayed()));
        popup(R.id.forecast_uv).check(doesNotExist());
        popup(R.id.forecast_sun).check(doesNotExist());
        popup(R.id.forecast_feels).check(doesNotExist());
        String range = text(view(R.id.forecast_range));
        assertFalse("no hour at 50% or more: no «pioggia alle», got " + range, range.contains("pioggia"));
    }

    @Test
    public void closeShutsThePopup() throws Exception {
        open(true);
        View home = WidgetPanelKit.capture(R.id.home_weather);
        WidgetPanelKit.answerConfirmation(R.id.ask_positive, R.id.forecast_updated, home);
    }
}
