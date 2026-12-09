package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.ButtonPlace;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Magnets;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issues 250 and 252 (one lot): the player's group (from the ring, media_artwork, to the last key, media_next) is centred on
 * the Home, the same room from the left edge to the ring as from the ⏭ to the right edge, for either hand (issue 255: the
 * player is never mirrored inside),
 * whether the alphabet shows or not, and never in the alphabet's strip (58 dp and its 4 dp edge: 252 point 8, in place of
 * 250's "centred only with the alphabet off"). Rule 25 of issue 250: the configuration of the screenshot that asked for it
 * (ButtonEditorKit.seed, SEED194 with the user's button moved to the middle, no saved places: the player above the
 * favourites), and for the update the user's Home of issue 223 (the player at x 4, MediaGeometryFlow.usersHome). The
 * fixture's session plays, so the row has its cover and its keys. Read from the views' layout (MediaKit.group), within 1 dp.
 */
@RunWith(AndroidJUnit4.class)
public final class MediaCentredFlow {
    /** The player's place in the user's Home of issue 223: at the 4 dp edge. */
    private static final int USERS_X = 4;
    /** dp the group keeps from each edge at least: the alphabet's strip and its edge. */
    private static final int SIDE = Gestures.ALPHABET_ZONE_DP + Magnets.EDGE;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private MediaKit media;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (media != null) media.close();
    }

    /** The alphabet off, on the Home: the ring as far from the left edge as the ⏭ from the right edge. */
    @Test public void withTheAlphabetOffTheHomesPlayerIsCentred() {
        usersHome(false, false);
        home = WidgetPanelKit.launchHome();
        centred(group(R.id.home_media_row));
    }

    /** The left hand, in Personalizza › Lettore musicale: the same player (issue 255), the left edge → ring = ⏭ → the right edge. */
    @Test public void leftHandedWithTheAlphabetOffThePlayerIsCentred() {
        usersHome(false, true);
        customize();
        centred(group(R.id.preview_media));
    }

    /** 252 point 8: the alphabet on, in Personalizza › Lettore musicale: centred too, both sides clear of the alphabet's strip. */
    @Test public void withTheAlphabetOnThePlayerIsCentredClearOfTheLetters() {
        usersHome(true, false);
        customize();
        MediaKit.Group g = group(R.id.preview_media);
        centred(g);
        assertTrue("62 dp or more from both edges: " + g, Math.min(g.toRing(), g.toLastKey()) >= SIDE * g.dp() - 1);
    }

    /**
     * 250 point D, with 252: the alphabet turned off by its switch (Personalizza › Alfabeto › Mostra alfabeto) leaves the player
     * where it is, centred, in the preview and then on the Home: the centred start is the same with the letters or without.
     */
    @Test public void switchingTheAlphabetOffInCustomizeKeepsThePlayerCentred() throws Exception {
        usersHome(true, false);
        customize(); // the preview's first layout saves the start, the letters on
        MediaKit.Group before = group(R.id.preview_media);
        int x = (before.areaDp() - Magnets.mediaWidth(new Magnets.Area(before.areaDp(), 0), 15) + 1) / 2;
        ganimede.awaitPref("m_media_x", x); // fixture: the player saved at the centred start, the letters on
        SettingsPress.pickTab(R.id.settings_brick_alpha);
        SettingsPress.openMore();
        ganimede.changes("alpha_home", false, () -> onView(SettingsPress.toggle("alpha_home")).perform(scrollTo(), click()));
        SettingsPress.closeMore();
        MediaBrickFlow.selectPill();
        centred(group(R.id.preview_media));
        assertEquals("the saved x stays", x, ganimede.prefs().getInt("m_media_x", -1));
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        home = WidgetPanelKit.launchHome();
        centred(group(R.id.home_media_row));
    }

    /**
     * 250 point 4, the update: the user's Home of issue 223 (the player at the 4 dp edge, 12 sp, the alphabet on) saved before
     * it, no mark: the player comes back centred, and the mark is written so this happens once.
     */
    @Test public void anUpdateCentresThePlayerAtTheEdgeAndMarksIt() throws Exception {
        media = new MediaKit();
        MediaGeometryFlow.usersHome(ganimede, 12).remove(MagnetFrame.MEDIA_CENTRED).commit();
        home = WidgetPanelKit.launchHome();
        ganimede.awaitPref(MagnetFrame.MEDIA_CENTRED, true);
        centred(group(R.id.home_media_row));
    }

    /** 250 point 4: the update done (the mark saved), a player at the 4 dp edge is the user's choice and stays there. */
    @Test public void afterTheUpdateAPlayerAtTheEdgeStays() {
        media = new MediaKit();
        MediaGeometryFlow.usersHome(ganimede, 12).commit(); // PlaceholderKit.place saves the mark
        home = WidgetPanelKit.launchHome();
        MediaKit.Group g = group(R.id.home_media_row);
        assertEquals("the player's place, saved", USERS_X, ganimede.prefs().getInt("m_media_x", -1));
        assertEquals("drawn at the 4 dp edge (px): " + g, USERS_X * g.dp(), g.toRing(), g.dp());
    }

    /** The user's configuration, the letters on or off, for the right or the left hand, the fixture's track playing. */
    private void usersHome(boolean letters, boolean leftHanded) {
        media = new MediaKit();
        ButtonEditorKit.seed(ganimede);
        android.util.DisplayMetrics screen = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics();
        int areaDp = (int) (screen.widthPixels / screen.density), size = ButtonSize.read(ganimede.prefs().getAll());
        ganimede.prefs().edit().putBoolean("alpha_home", letters).putBoolean("left_handed", leftHanded)
                .putInt(ButtonPlace.X, (areaDp - size) / 2).commit(); // the button in the middle, at the user's 0.9 of the height
    }

    /** Personalizza › Lettore musicale. */
    private void customize() {
        settings = SettingsPress.openCustomize();
        MediaBrickFlow.selectPill();
    }

    /** The player's group in the row {@code rowId} (the Home's or the preview's) once drawn. */
    private static MediaKit.Group group(int rowId) {
        View row = WidgetPanelKit.capture(rowId);
        if (rowId == R.id.home_media_row) MediaKit.awaitHomeRow(row);
        else MediaKit.awaitPreviewRow(row);
        return MediaKit.group(rowId);
    }

    private static void centred(MediaKit.Group g) {
        assertEquals("edge → ring = ⏭ → edge (px): " + g, g.toRing(), g.toLastKey(), g.dp());
    }
}
