package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

import android.graphics.Rect;
import android.view.View;

/** Bounds of real preview parts: selecting or moving an empty part must leave all of them alone. */
final class PlaceholderKit {
    private static final int[] PARTS = {R.id.preview_clock_mark, R.id.preview_line,
            R.id.settings_preview_favourites, R.id.settings_preview_favourite_rows,
            R.id.preview_button_mark, R.id.preview_media, R.id.preview_event};

    static void hidden(int id) { onView(withId(id)).check(matches(not(isDisplayed()))); }

    static View shown(int id) {
        onView(withId(id)).check(matches(isDisplayed()));
        View mark = WidgetPanelKit.capture(id);
        ViewConditionIdlingResource.await("placeholder mark laid out", mark,
                v -> v.isShown() && v.getWidth() > 0 && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
        return mark;
    }

    static Rect[] parts() {
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        ViewConditionIdlingResource.await("preview laid out", preview,
                v -> v.isLaidOut() && !v.getRootView().isLayoutRequested());
        Rect[] bounds = new Rect[PARTS.length];
        for (int i = 0; i < PARTS.length; i++) {
            View part = WidgetPanelKit.capture(PARTS[i]);
            bounds[i] = part.isShown() ? PreviewFrame.bounds(part) : null;
        }
        return bounds;
    }

    static void unchanged(Rect[] before) {
        Rect[] after = parts();
        for (int i = 0; i < PARTS.length; i++) assertEquals("part " + PARTS[i] + " stays put", before[i], after[i]);
    }

    /** Each arrow changes both the mark's bounds and its saved offset by four dp. */
    static void move(GanimedeRule ganimede, int id, String xKey, String yKey) {
        View mark = shown(id), preview = WidgetPanelKit.capture(R.id.settings_preview);
        float step = 4 * FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(preview);
        Rect before = PreviewFrame.bounds(mark);
        int x = ganimede.prefs().getInt(xKey, 40), y = ganimede.prefs().getInt(yKey, 0);
        onView(withId(R.id.settings_position_right)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("placeholder moved right", mark,
                v -> PreviewFrame.bounds(v).left > before.left && !v.getRootView().isLayoutRequested());
        assertEquals("right: four dp on screen", step, PreviewFrame.bounds(mark).left - before.left, 1f);
        assertEquals("right: saved offset", x + 4, ganimede.prefs().getInt(xKey, -1));
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("placeholder moved down", mark,
                v -> PreviewFrame.bounds(v).top > before.top && !v.getRootView().isLayoutRequested());
        assertEquals("down: four dp on screen", step, PreviewFrame.bounds(mark).top - before.top, 1f);
        assertEquals("down: saved offset", y + 4, ganimede.prefs().getInt(yKey, -1));
    }

    private PlaceholderKit() {}
}
