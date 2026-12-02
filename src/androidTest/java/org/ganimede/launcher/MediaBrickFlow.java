package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 168, Customize: the media player is a part with its pill (settings_brick_media), selected by a tap on its mark
 * (preview_media_mark), moved by the arrows (media_offset, list_media_y), sized by the shared slider (settings_media_size,
 * media_size); the switches of the player and of the music apps are on its page and not on Date and weather's.
 * R8 strips an id no view has: a NoSuchFieldError on one of the new ids is the red of a dev who has not assigned it yet.
 */
@RunWith(AndroidJUnit4.class)
public final class MediaBrickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private MediaKit media;
    private CalendarKit calendar;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (media != null) media.close();
        if (calendar != null) calendar.close();
    }

    private void selectPill() {
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
    }

    @Test public void pillSelectsTheMediaPart() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        onView(withId(R.id.settings_brick_media)).check(SettingsPress.checked(true));
        onView(withId(R.id.settings_position_value)).check(matches(isDisplayed()));
    }

    /** Real media stays selectable from its mark even while another pill is selected. */
    @Test public void tapOnThePreviewSelectsIt() {
        media = new MediaKit();
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        MediaKit.awaitPreviewRow(WidgetPanelKit.capture(R.id.preview_media));
        onView(withId(R.id.preview_media_mark)).perform(click());
        onView(withId(R.id.settings_brick_media)).check(SettingsPress.checked(true));
    }

    @Test public void emptyMediaIsAnOverlayOnlyWhileItsPillIsSelected() {
        emptyMediaOverlay(true, false);
    }

    @Test public void disconnectedMusicAppsAreAnOverlayOnlyWhileTheMediaPillIsSelected() {
        emptyMediaOverlay(false, true);
    }

    @Test public void emptyMediaAndMusicShareTheOffsetWithoutMovingOtherParts() {
        emptyMediaOverlay(true, true);
    }

    private void emptyMediaOverlay(boolean player, boolean music) {
        Notifications.listenerOff();
        ganimede.seed().putBoolean("media_player", player).putBoolean("music_on_headset", true)
                .putStringSet("music_apps", music ? java.util.Set.of("com.google.android.deskclock/com.android.deskclock.DeskClock") : java.util.Set.of())
                .putInt("media_offset", 52).putInt("list_media_y", -24).putInt("list_line_y", -80).commit();
        settings = SettingsPress.openCustomize();
        android.graphics.Rect[] before = PlaceholderKit.parts();
        PlaceholderKit.hidden(R.id.preview_media_mark);
        PlaceholderKit.hidden(R.id.preview_music_mark);
        selectPill();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        float dp = FavouriteBounds.density(preview) * PreviewFrame.miniatureScale(preview);
        int id = player ? R.id.preview_media_mark : R.id.preview_music_mark;
        View mark = PlaceholderKit.shown(id);
        android.graphics.Rect m = PreviewFrame.bounds(mark);
        float height = m.height();
        if (player && music) {
            android.graphics.Rect apps = PreviewFrame.bounds(PlaceholderKit.shown(R.id.preview_music_mark));
            assertEquals("music follows the media with the shared offset applied once", m.bottom, apps.top, 1f);
            height += apps.height();
        }
        if (!player) PlaceholderKit.hidden(R.id.preview_media_mark);
        if (!music) PlaceholderKit.hidden(R.id.preview_music_mark);
        float panelTop = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.settings_preview_favourite_rows)).top;
        assertEquals("natural insertion before the favourites' 12 dp margin, with the stored vertical offset",
                panelTop - 12 * dp - height - 24 * dp, m.top, 2f);
        float frameLeft = PreviewFrame.frame(preview)[0];
        assertEquals("stored horizontal offset", frameLeft + 52 * dp, m.left, 1f);
        PlaceholderKit.unchanged(before);
        android.graphics.Rect musicBefore = music ? PreviewFrame.bounds(PlaceholderKit.shown(R.id.preview_music_mark)) : null;
        PlaceholderKit.move(ganimede, id, "media_offset", "list_media_y");
        if (player && music) {
            android.graphics.Rect after = PreviewFrame.bounds(PlaceholderKit.shown(R.id.preview_music_mark));
            assertEquals("music moves right with its media part", 4 * dp, after.left - musicBefore.left, 1f);
            assertEquals("music moves down with its media part", 4 * dp, after.top - musicBefore.top, 1f);
        }
        PlaceholderKit.unchanged(before);
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        PlaceholderKit.hidden(R.id.preview_media_mark);
        PlaceholderKit.hidden(R.id.preview_music_mark);
        PlaceholderKit.unchanged(before);
        selectPill();
        android.graphics.Rect restored = PreviewFrame.bounds(PlaceholderKit.shown(id));
        assertEquals("reselect keeps the saved x", 4 * dp, restored.left - m.left, 1f);
        assertEquals("reselect keeps the saved y", 4 * dp, restored.top - m.top, 1f);
    }

    @Test public void emptyMediaMarkIsWhereTheHomeWillShowThePlayer() {
        mediaMarkPosition(false);
    }

    @Test public void emptyMediaMarkUsesTheHomesGeometryWithMovedEvents() {
        mediaMarkPosition(true);
    }

    private void mediaMarkPosition(boolean events) {
        if (events) {
            CalendarKit.grantRead();
            calendar = new CalendarKit();
            calendar.events(3);
        }
        Notifications.listenerOff();
        ganimede.seed().putBoolean("event_preview", events).putInt("media_offset", 52)
                .putInt("list_media_y", -24).putInt("list_line_y", -180).putInt("list_event_y", -60)
                .putString("last_moved", "list_media_y").commit();
        settings = SettingsPress.openCustomize();
        if (events) CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.preview_event));
        android.graphics.Rect[] before = PlaceholderKit.parts();
        selectPill();
        PlaceholderKit.unchanged(before);
        float[] placeholder = PreviewFrame.inPreview(WidgetPanelKit.capture(R.id.settings_preview),
                PlaceholderKit.shown(R.id.preview_media_mark));
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        media = new MediaKit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        float[] actual = PreviewFrame.onHome(row);
        assertEquals("same left when playback starts", actual[0], placeholder[0], 0.015f);
        assertEquals("same top when playback starts", actual[1], placeholder[1], 0.015f);
    }

    @Test public void arrowMovesTheMediaRowOnThePreviewAndOnTheHome() {
        media = new MediaKit();
        ganimede.seed().commit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        int homeBefore = WidgetPanelKit.bounds(row).top;
        float dp = FavouriteBounds.density(row);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        int before = WidgetPanelKit.bounds(preview).top;
        float scale = PreviewFrame.scaleOnScreen(preview);
        assertTrue("fixture: the preview is scaled down", scale > 0 && scale < 1);
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview's media row moved down", preview, v -> WidgetPanelKit.bounds(v).top > before);
        assertEquals("list_media_y moved +4 dp", 4, ganimede.prefs().getInt("list_media_y", 0));
        assertEquals("4 dp scaled (px)", 4 * dp * scale, WidgetPanelKit.bounds(preview).top - before, 1f);
        settings.close();
        settings = null;

        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        assertEquals("the Home's media row is 4 dp lower (px)", 4 * dp, WidgetPanelKit.bounds(row).top - homeBefore, 1f);
    }

    @Test public void textSizeUsesTheSharedSlider() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_media_size)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one sp from the 15 sp of today", 16, ganimede.prefs().getInt("media_size", -1));
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_media_size)))).perform(scrollTo())
                .check(matches(isDisplayed()));
    }

    /** The player's switch and the music apps' switch are on the media page, and Date and weather's page no longer repeats the player's. */
    @Test public void mediaPageHoldsTheSwitchesAndTheLinePageLosesThem() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        onView(SettingsPress.toggle("media_player")).check((v, missing) -> { if (missing != null) throw missing; });
        onView(SettingsPress.toggle("music_on_headset")).check((v, missing) -> { if (missing != null) throw missing; });
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        onView(SettingsPress.toggle("media_player")).check(doesNotExist());
    }
    @Test public void mediaMovedBelowEventsStaysBelowOnPreviewAndHome() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(3);
        media = new MediaKit();
        // home_bottom 120: room for the panel under the moved media row
        ganimede.seed().putBoolean("event_preview", true).putInt("list_apps_h", 20).putInt("home_bottom", 120).commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        View row = WidgetPanelKit.capture(R.id.preview_media), events = WidgetPanelKit.capture(R.id.preview_event);
        MediaKit.awaitPreviewRow(row);
        CalendarKit.awaitRead(events);
        int before = PreviewFrame.bounds(row).top;
        float screenDp = FavouriteBounds.density(row) * PreviewFrame.scaleOnScreen(row);
        int steps = (int) Math.ceil((PreviewFrame.bounds(events).bottom - before) / (4 * screenDp)) + 1;
        assertTrue("fixture: move fits the 600 dp range", steps > 0 && steps * 4 <= 600);
        for (int i = 0; i < steps; i++) onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        assertEquals("the pin keeps the requested offset", steps * 4, ganimede.prefs().getInt("list_media_y", 0));
        boolean previewBelow = PreviewFrame.bounds(row).top >= PreviewFrame.bounds(events).bottom;
        assertTrue("preview media is below the events", previewBelow);
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        events = WidgetPanelKit.capture(R.id.home_event_list);
        MediaKit.awaitHomeRow(row);
        CalendarKit.awaitRead(events);
        boolean homeBelow = WidgetPanelKit.bounds(row).top >= WidgetPanelKit.bounds(events).bottom;
        assertTrue("Home media is below the events", homeBelow);
        assertEquals("Home and preview agree on media below events", previewBelow, homeBelow);
    }

    @Test public void mediaWrapsItsContentAndArrowsMoveItsWholeWidth() {
        media = new MediaKit();
        ganimede.seed().putInt("media_offset", 40).commit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        assertWrapped(row);
        int before = row.getLeft(), width = row.getWidth();
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        selectPill();
        View miniature = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(miniature);
        assertWrapped(miniature);
        int previewLeft = PreviewFrame.bounds(miniature).left, previewWidth = miniature.getWidth();
        float dp = FavouriteBounds.density(miniature), scale = PreviewFrame.scaleOnScreen(miniature);
        onView(withId(R.id.settings_position_right)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("whole media row moved", miniature,
                v -> PreviewFrame.bounds(v).left != previewLeft && !v.getRootView().isLayoutRequested());
        assertEquals("preview moved 4 dp", 4 * dp * scale, PreviewFrame.bounds(miniature).left - previewLeft, 1f);
        assertEquals("preview width stayed", previewWidth, miniature.getWidth());
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        assertEquals("Home moved 4 dp", 4 * dp, row.getLeft() - before, 1f);
        assertEquals("Home width stayed", width, row.getWidth());
    }

    @Test public void wrappedMediaSitsBesideEventsOnPreviewAndHome() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(1);
        media = new MediaKit();
        ganimede.seed().putInt("list_apps_h", 20).putInt("media_offset", 4).putInt("media_size", 12).putInt("event_offset", 240).commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        View row = WidgetPanelKit.capture(R.id.preview_media), events = WidgetPanelKit.capture(R.id.preview_event);
        MediaKit.awaitPreviewRow(row);
        CalendarKit.awaitRead(events);
        assertTrue("wrapped media leaves a separate column for the events", PreviewFrame.bounds(row).right <= PreviewFrame.bounds(events).left);
        int eventTop = PreviewFrame.bounds(events).top;
        float dp = FavouriteBounds.density(row) * PreviewFrame.scaleOnScreen(row);
        int steps = (int) Math.ceil((eventTop - PreviewFrame.bounds(row).top) / (4 * dp));
        for (int i = 0; i < steps; i++) onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        assertEquals("the invaded vertical band in another column stays put", eventTop, PreviewFrame.bounds(events).top);
        assertBeside(row, events);
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        events = WidgetPanelKit.capture(R.id.home_event_list);
        MediaKit.awaitHomeRow(row);
        CalendarKit.awaitRead(events);
        assertBeside(row, events);
    }

    @Test public void longMediaTitleIsCappedAndEllipsizedOnPreviewAndHome() {
        media = new MediaKit("Brano-inventato-".repeat(40));
        ganimede.seed().commit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        assertCapped(row);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        row = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(row);
        assertCapped(row);
    }

    private static void assertBeside(View row, View events) {
        android.graphics.Rect r = PreviewFrame.bounds(row), e = PreviewFrame.bounds(events);
        assertTrue("media and events share a height", r.top < e.bottom && e.top < r.bottom);
        assertTrue("their horizontal bounds do not overlap", r.right <= e.left || e.right <= r.left);
    }

    private static void assertCapped(View row) {
        View parent = (View) row.getParent();
        assertTrue("a long title stays inside the column", row.getRight() <= parent.getWidth() - parent.getPaddingRight());
        android.view.ViewGroup children = (android.view.ViewGroup) row;
        for (int i = 0; i < children.getChildCount(); i++)
            assertTrue("title and transport controls fit inside the row", children.getChildAt(i).getRight() <= row.getWidth());
        android.widget.TextView title = (android.widget.TextView) children.getChildAt(0);
        assertEquals("title is one line", 1, title.getLineCount());
        assertTrue("long title is ellipsized", title.getLayout().getEllipsisCount(0) > 0);
    }

    private static void assertWrapped(View row) {
        View parent = (View) row.getParent();
        int room = parent.getWidth() - parent.getPaddingRight() - row.getLeft();
        assertTrue("short playing title leaves room beside the media row", row.getWidth() + 4 * FavouriteBounds.density(row) < room);
        assertTrue("media row is capped inside its parent", row.getRight() <= parent.getWidth() - parent.getPaddingRight());
    }

}
