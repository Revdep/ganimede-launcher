package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issues 168 and 172: what Customize's preview draws is what the Home draws, same order, same places (as a fraction of
 * the screen's height), with the same settings. Ids: home_media_row (MediaRows.media), preview_media (the row in the
 * preview), settings_preview_button (the button in the preview), ganimede_button (the Home's).
 */
@RunWith(AndroidJUnit4.class)
public final class PreviewParityFlow {
    /** 1.5 % of the screen's height (the miniature rounds its dp). */
    private static final float TOLERANCE = 0.015f;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home, settings;
    private CalendarKit calendar;
    private MediaKit media;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
        if (media != null) media.close();
    }

    private void openCustomize() {
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
    }

    /**
     * Three events and a playing session: on the Home the weather line, the media row, the events and the apps are
     * read top to bottom; the preview draws the same blocks at the same fractions of its own frame.
     */
    @Test public void mediaAndEventsInTheSameOrderAsHome() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(3);
        media = new MediaKit();
        ganimede.seed().putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        View weather = WidgetPanelKit.capture(R.id.home_weather), row = WidgetPanelKit.capture(R.id.home_media_row);
        View events = WidgetPanelKit.capture(R.id.home_event_list), apps = WidgetPanelKit.capture(R.id.home_favourites_panel);
        CalendarKit.awaitRead(events);
        MediaKit.awaitHomeRow(row);
        float w = PreviewFrame.onHome(weather)[1], m = PreviewFrame.onHome(row)[1], e = PreviewFrame.onHome(events)[1], a = PreviewFrame.onHome(apps)[1];
        assertTrue("the Home stacks weather, media, events, apps from the top: " + w + " " + m + " " + e + " " + a, w < m && m < e && e < a);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View pm = WidgetPanelKit.capture(R.id.preview_media), pe = WidgetPanelKit.capture(R.id.preview_event);
        View pa = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        CalendarKit.awaitRead(pe);
        MediaKit.awaitPreviewRow(pm);
        float[] shown = {PreviewFrame.inPreview(preview, pm)[1], PreviewFrame.inPreview(preview, pe)[1], PreviewFrame.inPreview(preview, pa)[1]};
        assertTrue("the preview stacks media, events, apps in the Home's order", shown[0] < shown[1] && shown[1] < shown[2]);
        assertEquals("media row top, as a fraction of the screen", m, shown[0], TOLERANCE);
        assertEquals("events top, as a fraction of the screen", e, shown[1], TOLERANCE);
        assertEquals("apps top, as a fraction of the screen", a, shown[2], TOLERANCE);
    }

    /** Issue 168 D / 172: the button is drawn where the Home has it, from fab_left and fab_y. */
    @Test public void buttonWhereTheHomeHasIt() {
        ganimede.seed().putBoolean("fab", true).putBoolean("fab_left", true).putFloat("fab_y", 0.5f).commit();
        home = WidgetPanelKit.launchHome();
        View button = WidgetPanelKit.capture(R.id.ganimede_button);
        float edge = 16 * FavouriteBounds.density(button);
        ViewConditionIdlingResource.await("the home's button anchored on the left", button,
                v -> v.isShown() && Math.abs(v.getX() - edge) < 1 && !v.getRootView().isLayoutRequested());
        float[] onHome = PreviewFrame.onHome(button);
        assertTrue("fixture: the Home's button is in the left half", onHome[2] < 0.5f);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View mine = WidgetPanelKit.capture(R.id.settings_preview_button);
        ViewConditionIdlingResource.await("the preview's button is drawn", mine, v -> v.isShown() && v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        float[] inPreview = PreviewFrame.inPreview(preview, mine);
        assertTrue("the preview's button is in the left half of the miniature: " + inPreview[2], inPreview[2] < 0.5f);
        assertEquals("the preview's button is halfway down", 0.5f, inPreview[3], 0.03f);
        assertEquals("same height as the Home's", onHome[3], inPreview[3], 0.03f);
        assertEquals("same side as the Home's", onHome[2], inPreview[2], 0.03f);
    }
}
