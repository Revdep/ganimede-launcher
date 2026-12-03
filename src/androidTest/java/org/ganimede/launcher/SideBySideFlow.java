package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 169, in the terms of issue 184 (Magneti): any two parts that do not touch in x may share a height, in the preview
 * and on the Home alike. The date line is saved at the far left (4 dp, no weather) and the calendar section to its right
 * (200 dp), its top level with the line's middle: it stays beside the line, and neither is pushed away. Ids: preview_line
 * (the preview's date and weather line), preview_event, home_event_list, home_weather (its parent is the Home's line).
 */
@RunWith(AndroidJUnit4.class)
public final class SideBySideFlow {
    private static final int LINE_Y = 200, EVENT_Y = 208;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private CalendarKit calendar;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
    }

    @Test public void eventsBesideTheWeather() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(1);
        PlaceholderKit.place(PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", true).putBoolean("show_weather", false)
                .putBoolean("media_player", false).putBoolean("music_on_headset", false), "line", 4, LINE_Y), "event", 200, EVENT_Y).commit();

        settings = SettingsPress.openCustomize();
        View previewLine = WidgetPanelKit.capture(R.id.preview_line), previewEvent = WidgetPanelKit.capture(R.id.preview_event);
        CalendarKit.awaitRead(previewEvent);
        Rect line = PreviewFrame.bounds(previewLine), event = PreviewFrame.bounds(previewEvent);
        assertTrue("in the preview the section is right of the line (" + event.left + " >= " + line.right + ")", event.left >= line.right);
        assertTrue("and beside it: line " + line + ", events " + event, event.top < line.bottom && line.top < event.bottom);
        settings.close();
        settings = null;
        unmoved();

        home = WidgetPanelKit.launchHome();
        View events = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(events);
        Rect homeLine = WidgetPanelKit.bounds((View) WidgetPanelKit.capture(R.id.home_weather).getParent()), list = WidgetPanelKit.bounds(events);
        assertTrue("on the Home the two overlap in height: line " + homeLine + ", events " + list, list.top < homeLine.bottom && homeLine.top < list.bottom);
        assertTrue("and not in width: line " + homeLine + ", events " + list, list.left >= homeLine.right || homeLine.left >= list.right);
        unmoved();
    }

    /** Neither part was pushed: their saved places are the ones given. */
    private void unmoved() {
        assertEquals("the line stays at its x", 4, ganimede.prefs().getInt("m_line_x", -1));
        assertEquals("the line stays at its y", LINE_Y, ganimede.prefs().getInt("m_line_y", -1));
        assertEquals("the section stays at its x", 200, ganimede.prefs().getInt("m_event_x", -1));
        assertEquals("the section stays at its y", EVENT_Y, ganimede.prefs().getInt("m_event_y", -1));
    }
}
