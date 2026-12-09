package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Magnets;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 252, the compact player (approved mock, design/genera-lettore-compatto.py): the round cover in its progress ring
 * (media_artwork, 60 dp at 15 sp) plays and pauses; ⏮ ↺ ↻ ⏭ (media_previous, media_seek_back, media_seek_forward,
 * media_next) side by side, 48 dp each, 12 dp after the ring; the group, 264 dp at 15 sp, centred on the Home with the same
 * room on both sides, never in the alphabet's strip (58 dp and its 4 dp edge); Personalizza › Lettore musicale draws it as
 * the Home. Rule 25: the user's Home of img/252-1.png without personal data: the alphabet on, the clock and the date line
 * at the top, the player saved by today's Ganimede at its old start (x 16, before the update: no m_media_centred), the
 * favourites under it; an audiobook of this process (invented title, long; an author; a cover; the app's own rewind and
 * fastForward) playing at 38 s of 100 s. Positions are read from the views' layout (MediaKit.group), never from pixels;
 * the session hears the Home's command (MediaKit.Heard).
 */
@RunWith(AndroidJUnit4.class)
public final class MediaCompactFlow {
    /** Issue 239: Audiobookshelf's own jumps, no ACTION_SEEK_TO. */
    private static final long BOOK = PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_REWIND | PlaybackState.ACTION_FAST_FORWARD;
    /** Invented, longer than the 192 dp line above the keys. */
    private static final String TITLE = "Il-sentiero-delle-acque-lontane-capitolo-tredici", AUTHOR = "Autrice Inventata";
    /** dp the group keeps from each edge at least: the alphabet's strip and its edge. */
    private static final int SIDE = Gestures.ALPHABET_ZONE_DP + Magnets.EDGE;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final MediaKit.Heard heard = new MediaKit.Heard();
    private ActivityScenario<Activity> home, settings;
    private MediaSession session;
    /** The fixture's track (D9: its app is what the cover's long press opens); null: the session of this process. */
    private MediaKit fixture;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (session != null) InstrumentationRegistry.getInstrumentation().runOnMainSync(session::release);
        if (fixture != null) fixture.close();
        Notifications.listenerOff();
    }

    /**
     * Rule 25, the first test: on the user's Home (the CI's 411 dp Pixel 9) the player saved at the old start comes back
     * centred once (the mark written), with the same room on both sides, more than the alphabet's 62 dp; its group is the
     * mock's 264 dp.
     */
    @Test public void theUsersAudiobookIsCentredClearOfTheAlphabet() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        ganimede.awaitPref(MagnetFrame.MEDIA_CENTRED, true);
        MediaKit.Group g = MediaKit.group(R.id.home_media_row);
        assertEquals("the same room on both sides (px): " + g, g.toRing(), g.toLastKey(), g.dp());
        assertTrue("62 dp or more on the ring's side: " + g, g.toRing() >= SIDE * g.dp() - 1);
        assertTrue("62 dp or more on the ⏭'s side, the alphabet's: " + g, g.toLastKey() >= SIDE * g.dp() - 1);
        assertEquals("the mock's group, 264 dp (px): " + g, 264 * g.dp(), g.width(), g.dp());
        assertEquals("the saved x, centred: (area − 264 + 1) / 2", (g.areaDp() - 264 + 1) / 2, ganimede.prefs().getInt("m_media_x", -1));
    }

    /** Point 2: playing, the cover says "Pausa" and a tap on it pauses the app; no separate play key. */
    @Test public void aTapOnThePlayingCoverPausesTheApp() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.media_artwork)).check((v, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TalkBack hears the cover as the pause key", "Pausa", String.valueOf(v.getContentDescription()));
        });
        onView(withId(R.id.media_artwork)).perform(click());
        assertEquals("the cover's tap reaches the app as onPause", "pause", heard.awaitCommand());
    }

    /** Point 2: paused, the cover says "Riproduci" and a tap on it plays. */
    @Test public void aTapOnThePausedCoverPlays() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PAUSED);
        onView(withId(R.id.media_artwork)).check((v, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TalkBack hears the cover as the play key", "Riproduci", String.valueOf(v.getContentDescription()));
        });
        onView(withId(R.id.media_artwork)).perform(click());
        assertEquals("the cover's tap reaches the app as onPlay", "play", heard.awaitCommand());
    }

    /** Point 2: without a cover the app's icon takes its place, and plays and pauses the same. */
    @Test public void withoutACoverTheAppsIconPausesToo() throws Exception {
        usersHome(false);
        homeWith(null, PlaybackState.STATE_PLAYING);
        onView(withId(R.id.media_artwork)).perform(click());
        assertEquals("the icon's tap reaches the app as onPause", "pause", heard.awaitCommand());
    }

    /**
     * Points 3, 6 and 8 at 15 sp: the ring 60 dp; ⏮ ↺ ↻ ⏭ 48 dp each, touching, from 12 dp after the ring to the group's end;
     * the title on one line above the keys, cut with "…".
     */
    @Test public void theFourKeysTouchAt48DpBesideTheRing() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            float dp = r.getResources().getDisplayMetrics().density;
            View ring = r.findViewById(R.id.media_artwork);
            assertEquals("the ring 60 dp wide (px)", 60 * dp, ring.getWidth(), dp);
            assertEquals("and 60 dp tall (px)", 60 * dp, ring.getHeight(), dp);
            View[] keys = new View[MediaKit.CONTROLS.length];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = r.findViewById(MediaKit.CONTROLS[i]);
                assertTrue(MediaKit.CONTROL_NAMES[i] + " is shown", keys[i] != null && keys[i].isShown());
                assertEquals(MediaKit.CONTROL_NAMES[i] + ": 48 dp wide (px)", 48 * dp, keys[i].getWidth(), dp);
                assertEquals(MediaKit.CONTROL_NAMES[i] + ": 48 dp tall (px)", 48 * dp, keys[i].getHeight(), dp);
            }
            assertEquals("⏮ 12 dp after the ring (px)", 12 * dp, MediaKit.left(keys[0], r) - (MediaKit.left(ring, r) + ring.getWidth()), dp);
            for (int i = 0; i + 1 < keys.length; i++)
                assertEquals(MediaKit.CONTROL_NAMES[i] + " touches " + MediaKit.CONTROL_NAMES[i + 1],
                        MediaKit.left(keys[i], r) + keys[i].getWidth(), MediaKit.left(keys[i + 1], r));
            TextView title = r.findViewById(R.id.media_title);
            assertEquals("the title starts above ⏮ (px)", MediaKit.left(keys[0], r), MediaKit.left(title, r), dp);
            assertTrue("the title above the keys", MediaKit.top(title, r) + title.getHeight() <= MediaKit.top(keys[0], r) + dp);
            assertEquals("the title on one line", 1, title.getLineCount());
            assertTrue("the long title cut with …", title.getLayout().getEllipsisCount(0) > 0);
        });
    }

    /**
     * Issue 255 (in place of 252 point 9's "RTL mirrored"), the left hand: the player is the right hand's, from the left the
     * cover, ⏮ ↺ ↻ ⏭ touching, the title above ⏮; the group centred the same, clear of the alphabet.
     */
    @Test public void withTheLeftHandTheKeysKeepTheirOrder() throws Exception {
        usersHome(true);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            assertEquals("fixture: the left hand lays the Home out right to left", View.LAYOUT_DIRECTION_RTL, r.getLayoutDirection());
            MediaKit.assertLeftToRight(r, MediaKit.CONTROLS);
        });
        MediaKit.Group g = MediaKit.group(R.id.home_media_row);
        assertEquals("the left edge → the cover = ⏭ → the right edge (px): " + g, g.toRing(), g.toLastKey(), g.dp());
        assertTrue("62 dp or more on both sides: " + g, Math.min(g.toRing(), g.toLastKey()) >= SIDE * g.dp() - 1);
    }

    /**
     * Issue 255 in Personalizza › Lettore musicale with the left hand: the preview's player in the same order as the Home's,
     * each key at the same fraction of its frame as on the Home, within 1 dp of the Home.
     */
    @Test public void previewWithTheLeftHandKeepsTheKeysOrder() throws Exception {
        usersHome(true);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        float[] onHome = keysInFrame(R.id.home_media_row);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        MediaBrickFlow.selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        onView(withId(R.id.preview_media)).check((r, missing) -> {
            if (missing != null) throw missing;
            MediaKit.assertLeftToRight(r, MediaKit.CONTROLS);
        });
        float[] inPreview = keysInFrame(R.id.preview_media);
        for (int i = 0; i < onHome.length - 1; i++)
            assertEquals((i == 0 ? "the cover" : MediaKit.CONTROL_NAMES[i - 1]) + "'s left, a fraction of the frame (Home vs preview)",
                    onHome[i], inPreview[i], onHome[onHome.length - 1]);
    }

    /**
     * 252 D1 (points 10-11): Personalizza's + on a centred player keeps it centred at each step; on the user's 411 dp Home it
     * grows to 17 sp, the first size whose group fills the 287 dp room, at (area − 287 + 1) / 2. Today the 16 sp box keeps
     * the x of 15 sp, 74, and passes the alphabet's band: the + is refused at the edge.
     */
    @Test public void aPlusInCustomizeKeepsTheCentredPlayerCentred() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        ganimede.awaitPref(MagnetFrame.MEDIA_CENTRED, true);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        MediaBrickFlow.selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        SharedPreferences p = ganimede.prefs();
        for (int size = 16; size <= 17; size++) {
            onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.tap()); // + repeats while held: one timed stream, not click()
            assertEquals("one + from a centred player is one sp more, up to 17 on 411 dp", size, p.getInt("media_size", -1));
        }
        MediaKit.awaitPreviewRow(preview);
        MediaKit.Group g = MediaKit.group(R.id.preview_media);
        assertEquals("still centred: edge → ring = ⏭ → edge (px): " + g, g.toRing(), g.toLastKey(), g.dp());
        assertEquals("the saved x centres the 287 dp group: (area − 287 + 1) / 2", (g.areaDp() - 287 + 1) / 2, p.getInt("m_media_x", -1));
    }

    /**
     * 252 D9 (the user's decision): a long press on the cover opens the playing app, here the fixture's. The Home starts it
     * from its own process (Ui.open, Activity.startActivity), so the platform's ActivityMonitor sees the start; it answers
     * it with a stub result, so nothing opens (the fixture's launcher activity is NoDisplay and closes at once anyway).
     */
    @Test public void aLongPressOnTheCoverOpensThePlayingApp() {
        usersHome(false);
        fixture = new MediaKit();
        home = WidgetPanelKit.launchHome();
        MediaKit.awaitHomeRow(WidgetPanelKit.capture(R.id.home_media_row));
        List<String> started = new ArrayList<>();
        Instrumentation.ActivityMonitor opens = new Instrumentation.ActivityMonitor() {
            @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                String pkg = intent.getComponent() != null ? intent.getComponent().getPackageName() : intent.getPackage();
                started.add(pkg + " " + intent);
                return Notifications.FIXTURE.equals(pkg) ? new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null) : null;
            }
        };
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.addMonitor(opens);
        try {
            onView(withId(R.id.media_artwork)).perform(longClick());
            assertEquals("the long press started the playing app (" + Notifications.FIXTURE + ") once; started: " + started, 1, opens.getHits());
        } finally {
            instrumentation.removeMonitor(opens);
        }
    }

    /** 252 D9: the title no longer opens the app; the cover's long press does. */
    @Test public void theTitleTakesNoTap() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.media_title)).check((v, missing) -> {
            if (missing != null) throw missing;
            assertFalse("the title takes no tap: clickable " + v.isClickable() + ", listener " + v.hasOnClickListeners(),
                    v.isClickable() || v.hasOnClickListeners());
        });
    }

    /** 252 D9: TalkBack reaches the same from the cover: an action «Apri …» on its node, beside play and pause. */
    @Test public void talkBackOpensThePlayingAppFromTheCover() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.media_artwork)).check((v, missing) -> {
            if (missing != null) throw missing;
            List<String> labels = new ArrayList<>();
            for (AccessibilityNodeInfo.AccessibilityAction a : v.createAccessibilityNodeInfo().getActionList())
                labels.add(String.valueOf(a.getLabel()));
            assertTrue("an action «Apri …» on the cover's node: " + labels, labels.stream().anyMatch(l -> l.startsWith("Apri")));
        });
    }

    /**
     * 252 D12: the ring's glow (3 dp of the mock at 15 sp, round the ring's square) is not cut at the piece's edge: every
     * parent between the ring and the MagnetFrame that clips its children holds the glow inside the child it clips. Read
     * from the views' layout and their clipChildren, never from pixels.
     */
    @Test public void theRingsGlowIsNotCutAtThePiecesEdge() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            View ring = r.findViewById(R.id.media_artwork), frame = (View) PlaceholderKit.box(r).getParent();
            float glow = 3 * ring.getWidth() / 60f;
            RectF lit = new RectF(MediaKit.left(ring, frame) - glow, MediaKit.top(ring, frame) - glow,
                    MediaKit.left(ring, frame) + ring.getWidth() + glow, MediaKit.top(ring, frame) + ring.getHeight() + glow);
            for (View v = ring; v != frame; v = (View) v.getParent()) {
                ViewGroup parent = (ViewGroup) v.getParent();
                if (!parent.getClipChildren()) continue;
                RectF kept = new RectF(MediaKit.left(v, frame), MediaKit.top(v, frame),
                        MediaKit.left(v, frame) + v.getWidth(), MediaKit.top(v, frame) + v.getHeight());
                assertTrue(parent.getClass().getSimpleName() + " clips " + v.getClass().getSimpleName() + " to " + kept
                        + ", which cuts the ring's glow " + lit + " (px in the frame)", kept.contains(lit));
            }
        });
    }

    /** 252 D4: at the largest font (200 %) the title's line is measured from its font, so it lies whole inside the player, above the keys. */
    @Test public void atTheLargestFontTheTitleStaysInsideThePlayer() throws Exception {
        ganimede.fontScale(2f);
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            TextView title = r.findViewById(R.id.media_title);
            View previous = r.findViewById(R.id.media_previous);
            int top = MediaKit.top(title, r);
            assertTrue("the title's top inside the player at 200 %: " + top + " px from the row's top", top >= 0);
            assertTrue("its line whole in its height: " + title.getLayout().getHeight() + " px of text in " + title.getHeight(),
                    title.getLayout().getHeight() <= title.getHeight() - title.getTotalPaddingTop() - title.getTotalPaddingBottom());
            assertTrue("above ⏮", top + title.getHeight() <= MediaKit.top(previous, r));
        });
    }

    /** The cover's and each key's left in {@code rowId}'s MagnetFrame, as fractions of its width; the last value: 1 dp as a fraction. */
    private static float[] keysInFrame(int rowId) {
        float[] at = new float[MediaKit.CONTROLS.length + 2];
        onView(withId(rowId)).check((r, missing) -> {
            if (missing != null) throw missing;
            View frame = (View) PlaceholderKit.box(r).getParent();
            float w = frame.getWidth();
            at[0] = MediaKit.left(r.findViewById(R.id.media_artwork), frame) / w;
            for (int i = 0; i < MediaKit.CONTROLS.length; i++) at[i + 1] = MediaKit.left(r.findViewById(MediaKit.CONTROLS[i]), frame) / w;
            at[at.length - 1] = r.getResources().getDisplayMetrics().density / w;
        });
        return at;
    }

    /**
     * Point 9: Personalizza › Lettore musicale draws the player as the Home: the same group at the same place in its frame,
     * centred the same, clear of the alphabet.
     */
    @Test public void customizeDrawsThePlayerAsTheHome() throws Exception {
        usersHome(false);
        homeWith(cover(), PlaybackState.STATE_PLAYING);
        ganimede.awaitPref(MagnetFrame.MEDIA_CENTRED, true);
        MediaKit.Group onHome = MediaKit.group(R.id.home_media_row);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        MediaBrickFlow.selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        MediaKit.Group inPreview = MediaKit.group(R.id.preview_media);
        float tolerance = onHome.dp() / onHome.frame(); // 1 dp of the Home, as a fraction of its width
        assertEquals("edge → ring as on the Home, a fraction of the frame: " + inPreview + " / " + onHome,
                onHome.toRing() / onHome.frame(), inPreview.toRing() / inPreview.frame(), tolerance);
        assertEquals("⏭ → edge as on the Home, a fraction of the frame: " + inPreview + " / " + onHome,
                onHome.toLastKey() / onHome.frame(), inPreview.toLastKey() / inPreview.frame(), tolerance);
        assertEquals("the group as wide as on the Home, a fraction of the frame", (float) onHome.width() / onHome.frame(),
                (float) inPreview.width() / inPreview.frame(), tolerance);
        assertTrue("clear of the alphabet in the preview too: " + inPreview,
                Math.min(inPreview.toRing(), inPreview.toLastKey()) >= SIDE * inPreview.dp() - 1);
    }

    /**
     * The user's Home (rule 25), the right or the left hand: the alphabet on, the clock and the date line at the top, the
     * player at today's start (16, 152) saved before the update (no m_media_centred), the favourites under it.
     */
    private void usersHome(boolean leftHanded) {
        SharedPreferences.Editor seed = ganimede.seed().putBoolean("alpha_home", true).putBoolean("left_handed", leftHanded)
                .putBoolean("event_preview", false).putBoolean("music_on_headset", false).putInt("media_size", 15);
        PlaceholderKit.place(seed, "clock", 16, 16);
        PlaceholderKit.place(seed, "line", 176, 16);
        PlaceholderKit.place(seed, "media", 16, 152);
        PlaceholderKit.place(seed, "apps", 60, 320).remove(MagnetFrame.MEDIA_CENTRED).commit();
    }

    /** A square cover with two colours, so its round shape shows in the photos. */
    private static Bitmap cover() {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        b.eraseColor(0xFFE9B949);
        android.graphics.Paint lake = new android.graphics.Paint();
        lake.setColor(0xFF2C3E6B);
        new android.graphics.Canvas(b).drawRect(0, 48, 96, 96, lake);
        return b;
    }

    /** The audiobook of this process ({@code art} null: no cover) in {@code state} at 38 s of 100 s; the Home's player row once drawn. */
    private View homeWith(Bitmap art, int state) {
        Notifications.listenerOn();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            session = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "audiobook-e2e");
            session.setCallback(heard);
            MediaMetadata.Builder m = new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, TITLE)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, AUTHOR).putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000);
            if (art != null) m.putBitmap(MediaMetadata.METADATA_KEY_ART, art);
            session.setMetadata(m.build());
            session.setPlaybackState(new PlaybackState.Builder().setActions(BOOK).setState(state, 38_000, 1f).build());
            session.setActive(true);
        });
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        return row;
    }
}
