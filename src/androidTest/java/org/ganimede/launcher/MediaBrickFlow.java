package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Magnets;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 168, Customize, in the terms of issue 184 (Magneti): the media player is a part with its pill
 * (settings_brick_media), selected by a tap on its mark (preview_media_mark), moved by the arrows (m_media_x, m_media_y),
 * sized by the sheet's Size −/+ (magnet_size_plus, magnet_size_value; media_size); the switches of the player and of the
 * music apps are on its page and not on Date and weather's. The player is placed at a known spot (m_placed, m_media_x/y),
 * the other parts take their start places, far below.
 */
@RunWith(AndroidJUnit4.class)
public final class MediaBrickFlow {
    /** Where the player is placed: the start column's edge, near the top. */
    private static final int X = 8, Y = 40;
    /** A place clear of the start's top group, where the clock now starts 16 dp from the top (spec 187; CI 47546924467). */
    private static final int FREE_Y = 300;
    private static final String DESKCLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";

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

    /** Personalizza › Lettore musicale: the player's pill picked, its sheet ready. */
    static void selectPill() {
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
    }

    @Test public void pillSelectsTheMediaPart() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        onView(withId(R.id.settings_brick_media)).check(SettingsPress.selected(true));
        onView(withId(R.id.settings_position_value)).check(matches(isDisplayed()));
    }

    /** Real media stays selectable from its mark even while another pill is selected. */
    @Test public void tapOnThePreviewSelectsIt() {
        media = new MediaKit();
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        MediaKit.awaitPreviewRow(WidgetPanelKit.capture(R.id.preview_media));
        onView(withId(R.id.preview_media_mark)).perform(click());
        onView(withId(R.id.settings_brick_media)).check(SettingsPress.selected(true));
    }

    @Test public void emptyPlayerIsAFaintBoxWhateverPillIsPicked() {
        emptyMedia(true, false);
    }

    @Test public void disconnectedMusicAppsAreAFaintBoxWhateverPillIsPicked() {
        emptyMedia(false, true);
    }

    @Test public void emptyPlayerAndMusicAppsAreOneFaintBoxThatMovesAlone() {
        emptyMedia(true, true);
    }

    /**
     * Spec 8: the player switched on (or music apps chosen) with nothing playing and no headphones is one faint box at its
     * place in the preview, whatever pill is picked; there is no separate box for the music apps. The arrows move it by four
     * dp, on screen and in its saved place, and nothing else moves; the Home's player shows up where the box was.
     */
    private void emptyMedia(boolean player, boolean music) {
        Notifications.listenerOff();
        PlaceholderKit.place(ganimede.seed().putBoolean("media_player", player).putBoolean("music_on_headset", true)
                .putStringSet("music_apps", music ? java.util.Set.of(DESKCLOCK) : java.util.Set.of()), "media", X, FREE_Y).commit();
        settings = SettingsPress.openCustomize();
        android.graphics.Rect[] before = PlaceholderKit.parts();
        View mark = PlaceholderKit.shown(R.id.preview_media_mark);
        PlaceholderKit.hidden(R.id.preview_music_mark);
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        float dp = FavouriteBounds.density(preview) * PreviewFrame.miniatureScale(preview);
        android.graphics.Rect m = PreviewFrame.bounds(mark);
        assertEquals("at its saved x", PreviewFrame.frame(preview)[0] + X * dp, m.left, 1f);
        float[] at = PreviewFrame.inPreview(preview, mark);
        selectPill();
        PlaceholderKit.unchanged(before);
        PlaceholderKit.move(ganimede, R.id.preview_media_mark, "media");
        PlaceholderKit.hidden(R.id.preview_music_mark);
        PlaceholderKit.unchanged(before);
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        PlaceholderKit.shown(R.id.preview_media_mark);
        PlaceholderKit.unchanged(before);
        selectPill();
        android.graphics.Rect restored = PreviewFrame.bounds(PlaceholderKit.shown(R.id.preview_media_mark));
        assertEquals("reselect keeps the saved x", 4 * dp, restored.left - m.left, 1f);
        assertEquals("reselect keeps the saved y", 4 * dp, restored.top - m.top, 1f);
        if (player) assertMediaMarkAtHomePosition(at, X, FREE_Y, 4); // the music apps alone draw no player on the Home
    }

    @Test public void emptyMediaMarkIsWhereTheHomeWillShowThePlayer() {
        mediaMarkPosition(false);
    }

    /** Real events read in the preview, in their box just above the player: they never push it. */
    @Test public void emptyMediaMarkStaysUnderReadEventsWhereTheHomeShowsThePlayer() {
        mediaMarkPosition(true);
    }

    private void mediaMarkPosition(boolean events) {
        if (events) {
            CalendarKit.grantRead();
            calendar = new CalendarKit();
            calendar.events(3);
        }
        Notifications.listenerOff();
        android.content.SharedPreferences.Editor seed = PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", events), "media", X, 160);
        if (events) PlaceholderKit.place(seed, "event", X, Y);
        seed.commit();
        settings = SettingsPress.openCustomize();
        if (events) CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.preview_event));
        android.graphics.Rect[] before = PlaceholderKit.parts();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        float[] at = PreviewFrame.inPreview(preview, PlaceholderKit.shown(R.id.preview_media_mark));
        selectPill();
        PlaceholderKit.unchanged(before);
        assertMediaMarkAtHomePosition(at, X, 160, 0);
    }

    /**
     * The faint box (at, its fractions of the preview's frame, drawn at x, y) is where the Home's player shows once playback
     * starts; moved: the dp the arrows moved it right and down, which its saved place keeps.
     */
    private void assertMediaMarkAtHomePosition(float[] at, int x, int y, int moved) {
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        assertEquals("the saved place keeps the arrows' moves", x + moved, ganimede.prefs().getInt("m_media_x", -1));
        assertEquals(y + moved, ganimede.prefs().getInt("m_media_y", -1));
        PlaceholderKit.place(ganimede.prefs().edit(), "media", x, y).commit(); // the arrows' moves undone: the box as first drawn
        media = new MediaKit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        float[] actual = PreviewFrame.onHome(row);
        assertEquals("same left when playback starts", actual[0], at[0], 0.015f);
        assertEquals("same top when playback starts", actual[1], at[1], 0.015f);
    }

    @Test public void arrowMovesTheMediaRowOnThePreviewAndOnTheHome() {
        media = new MediaKit();
        PlaceholderKit.place(ganimede.seed(), "media", X, Y).commit();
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
        assertEquals("m_media_y moved +4 dp", Y + 4, ganimede.prefs().getInt("m_media_y", 0));
        assertEquals("4 dp scaled (px)", 4 * dp * scale, WidgetPanelKit.bounds(preview).top - before, 1f);
        settings.close();
        settings = null;

        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        assertEquals("the Home's media row is 4 dp lower (px)", 4 * dp, WidgetPanelKit.bounds(row).top - homeBefore, 1f);
    }

    /**
     * Issue 224, the user's decision of 6/12 ("Il lettore resta"): access granted but the listener not recognised (its reads
     * refused, so the link is not connected) takes the badges away, not the player: getActiveSessions asks for access, not
     * for the binding. That state needs an app update and quick force-stops, which the emulator cannot give: the link is put
     * where a refused read leaves it, the access and the session stay real.
     */
    @Test public void playerStaysWhileAccessIsOnAndTheListenerIsNotRecognised() {
        media = new MediaKit();
        PlaceholderKit.place(ganimede.seed(), "media", X, Y).commit();
        home = WidgetPanelKit.launchHome();
        MediaKit.awaitHomeRow(WidgetPanelKit.capture(R.id.home_media_row)); // shown, so the listener's own connect() has run
        WidgetPanelKit.destroyForRelaunch(home);
        NotifService.link.disconnect(); // what a refused read leaves: not connected, access still on
        home = WidgetPanelKit.launchHome();
        MediaKit.awaitHomeRow(WidgetPanelKit.capture(R.id.home_media_row));
    }

    /** The player's switch and the music apps' switch are on the media page, and Date and weather's page no longer repeats the player's. */
    @Test public void mediaPageHoldsTheSwitchesAndTheLinePageLosesThem() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        SettingsPress.openMore();
        onView(SettingsPress.toggle("media_player")).check((v, missing) -> { if (missing != null) throw missing; });
        onView(withId(R.id.settings_music_apps_enabled)).check((v, missing) -> { if (missing != null) throw missing; });
        SettingsPress.closeMore();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        SettingsPress.openMore();
        onView(SettingsPress.toggle("media_player")).check(doesNotExist());
    }

    /**
     * Issue 252 D16 (approved 9/12): Personalizza › Lettore musicale › Altro has the player's look on the Agenda's and the
     * badge's controls: the background colours (FolderControls' tiles, folder_background_*), its opacity
     * (settings_media_alpha, the shared slider), the text colour (settings_media_text: Automatico, tag 0, then the palette)
     * and the outline colour (settings_media_outline: «Nessuno», tag 0, first).
     */
    @Test public void thePlayersPageHasItsBackgroundOpacityTextAndOutlineRows() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        SettingsPress.openMore();
        onView(withId(R.id.folder_background_white)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_media_alpha)))).perform(scrollTo())
                .check(matches(isDisplayed()));
        onView(allOf(withId(R.id.settings_media_text), withTagValue(is((Object) 0)))).perform(scrollTo()).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.settings_media_outline), withTagValue(is((Object) 0)))).perform(scrollTo()).check(matches(isDisplayed()));
    }

    /**
     * Issue 252 D16: the preview's player starts with no background (D16a, read from its drawable, never from pixels); a
     * background colour, one step of opacity and an outline colour picked in «Altro» are saved (D16b, D16d).
     */
    @Test public void theLookStartsSeeThroughAndItsPicksAreSaved() {
        media = new MediaKit();
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        onView(withId(R.id.preview_media)).check((v, missing) -> {
            if (missing != null) throw missing;
            Drawable d = v.getBackground();
            assertTrue("no background by default: " + d, d == null
                    || d instanceof GradientDrawable g && g.getColor() != null && Color.alpha(g.getColor().getDefaultColor()) == 0);
        });
        selectPill();
        SettingsPress.openMore();
        onView(withId(R.id.folder_background_white)).perform(scrollTo(), click());
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_media_alpha)))).perform(scrollTo(), SettingsPress.tap());
        assertEquals("one tap on + is one percent of opacity", 1, ganimede.prefs().getInt("media_alpha", -1));
        int sky = 0xFF8AB4F8;
        onView(allOf(withId(R.id.settings_media_outline), withTagValue(is((Object) sky)))).perform(scrollTo(), click());
        assertEquals("the outline's colour saved", sky, ganimede.prefs().getInt("media_outline", 0));
        // The plate drawn from these (rule 27, the drawable's check under the sheet's own window): MediaLayoutTest.testThePlayersPlateIsTheChosenColourAtItsOpacity
    }

    /** Issue 189, with issue 252: the player's box is fixed (the group, 264 dp at 15 sp) whatever it plays; the arrows move all of it. */
    @Test public void mediaKeepsItsBoxAndArrowsMoveItsWholeWidth() {
        media = new MediaKit();
        PlaceholderKit.place(ganimede.seed(), "media", X, Y).commit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        float dp = FavouriteBounds.density(row);
        int area = (int) (((View) PlaceholderKit.box(row).getParent()).getWidth() / dp);
        assertEquals("a short title still takes the whole box (px)", Magnets.mediaWidth(new Magnets.Area(area, 0), 15) * dp, row.getWidth(), dp);
        int before = PreviewFrame.bounds(row).left, width = row.getWidth(); // the box moves, not the row inside it
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        selectPill();
        View miniature = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(miniature);
        assertEquals("the preview's row is the same box (px, before the miniature's scale)", width, miniature.getWidth());
        int previewLeft = PreviewFrame.bounds(miniature).left, previewWidth = miniature.getWidth();
        float scale = PreviewFrame.scaleOnScreen(miniature);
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
        assertEquals("Home moved 4 dp", 4 * dp, PreviewFrame.bounds(row).left - before, 1f);
        assertEquals("Home width stayed", width, row.getWidth());
    }

    /** The new fixed targets need a full row; even at 12 sp, the events stay above it on both surfaces. */
    @Test public void playerStaysBelowEventsOnPreviewAndHome() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(1);
        media = new MediaKit();
        PlaceholderKit.place(PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", true).putInt("media_size", 12)
                .putInt("event_size", 12), "media", X, 160), "event", X, Y).commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        View row = WidgetPanelKit.capture(R.id.preview_media), events = WidgetPanelKit.capture(R.id.preview_event);
        MediaKit.awaitPreviewRow(row);
        CalendarKit.awaitRead(events);
        int eventTop = PreviewFrame.bounds(events).top;
        assertTrue("player is below events", PreviewFrame.bounds(row).top >= PreviewFrame.bounds(events).bottom);
        for (int i = 0; i < 5; i++) onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        assertEquals("five steps down", 180, ganimede.prefs().getInt("m_media_y", -1));
        assertEquals("events stay put", eventTop, PreviewFrame.bounds(events).top);
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        events = WidgetPanelKit.capture(R.id.home_event_list);
        MediaKit.awaitHomeRow(row);
        CalendarKit.awaitRead(events);
        assertTrue("Home also has the player below events", PreviewFrame.bounds(row).top >= PreviewFrame.bounds(events).bottom);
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

    private static void assertCapped(View row) {
        float dp = FavouriteBounds.density(row);
        assertEquals("the mock's group height (issue 252)", 66 * dp, row.getHeight(), dp);
        int[] targets = new int[MediaKit.CONTROLS.length + 1]; // the fixture's session can seek (issue 234): four keys
        targets[0] = R.id.media_artwork;
        System.arraycopy(MediaKit.CONTROLS, 0, targets, 1, MediaKit.CONTROLS.length);
        for (int id : targets) {
            View target = row.findViewById(id);
            String name = row.getResources().getResourceEntryName(id);
            assertTrue(name + " is shown", target != null && target.isShown());
            // At 15 sp (issue 252): the ring round the cover 60 dp, each key 48.
            int side = id == R.id.media_artwork ? 60 : 48;
            assertEquals(name + ": " + side + " dp wide", side * dp, target.getWidth(), dp);
            assertEquals(name + ": " + side + " dp tall", side * dp, target.getHeight(), dp);
        }
        View parent = (View) row.getParent();
        assertTrue("a long title stays inside the column", row.getRight() <= parent.getWidth() - parent.getPaddingRight());
        android.view.ViewGroup children = (android.view.ViewGroup) row;
        for (int i = 0; i < children.getChildCount(); i++)
            assertTrue("title and transport controls fit inside the row", children.getChildAt(i).getRight() <= row.getWidth());
        android.widget.TextView title = row.findViewById(R.id.media_title);
        assertEquals("title is one line", 1, title.getLineCount());
        assertTrue("long title is ellipsized", title.getLayout().getEllipsisCount(0) > 0);
    }
}
