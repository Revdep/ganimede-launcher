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
 * Issue 169: any two parts that do not touch in x may share a height, in the preview and on the Home alike. The calendar
 * section is put at the far right (event_offset 240) and the date line at the far left (line_offset 4, no weather), then the
 * section is aimed at the line's centre, last moved: it must rise beside the line, which must not be pushed up. Ids: preview_line (the
 * preview's date and weather line), preview_event, home_event_list, home_weather (its parent is the Home's line).
 */
@RunWith(AndroidJUnit4.class)
public final class SideBySideFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private CalendarKit calendar;
    private float previewDp;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
    }

    private void seed(int eventY) {
        android.content.SharedPreferences.Editor e = ganimede.seed().putBoolean("event_preview", true).putBoolean("show_weather", false)
                .putBoolean("media_player", false).putBoolean("music_on_headset", false).putInt("line_offset", 4).putInt("event_offset", 240).putInt("list_event_y", eventY);
        if (eventY != 0) e.putString("last_moved", "list_event_y");
        e.commit();
    }

    private Rect[] preview() {
        settings = SettingsPress.openCustomize();
        View line = WidgetPanelKit.capture(R.id.preview_line), event = WidgetPanelKit.capture(R.id.preview_event);
        CalendarKit.awaitRead(event);
        previewDp = FavouriteBounds.density(line) * PreviewFrame.scaleOnScreen(line);
        Rect[] r = {PreviewFrame.bounds(line), PreviewFrame.bounds(event)};
        settings.close();
        settings = null;
        return r;
    }

    @Test public void eventsBesideTheWeather() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(1);
        seed(0);
        Rect[] rest = preview();
        assertTrue("fixture: the section is right of the line (" + rest[1].left + " >= " + rest[0].right + ")", rest[1].left >= rest[0].right);
        assertTrue("fixture: at rest the section is under the line", rest[1].top >= rest[0].bottom - 1);
        // Aim at the line's centre using the real bounds, rather than assuming a 40 dp gap.
        int offset = Math.round((rest[0].exactCenterY() - rest[1].top) / previewDp);
        seed(offset);
        Rect[] moved = preview();
        assertEquals("the requested vertical move is applied", offset * previewDp, moved[1].top - rest[1].top, 1f);
        assertTrue("the section rose beside the line: its top " + moved[1].top + " <= the line's bottom " + moved[0].bottom, moved[1].top < moved[0].bottom);
        assertEquals("the line did not move (px)", rest[0].top, moved[0].top, 1f);

        home = WidgetPanelKit.launchHome();
        View events = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(events);
        Rect line = WidgetPanelKit.bounds((View) WidgetPanelKit.capture(R.id.home_weather).getParent()), list = WidgetPanelKit.bounds(events);
        assertTrue("on the Home the two overlap in height: line " + line + ", events " + list, list.top < line.bottom && line.top < list.bottom);
        assertTrue("and not in width: line " + line + ", events " + list, list.left >= line.right || line.left >= list.right);
    }
}
