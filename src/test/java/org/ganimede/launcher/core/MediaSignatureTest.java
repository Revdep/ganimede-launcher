package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.LinkedHashSet;
import java.util.List;

/** Issue 220: the player and music rows are rebuilt only when what they draw changed (MediaRows.updateMedia, showMusic). */
public class MediaSignatureTest {
    /** PlaybackState.STATE_PLAYING and STATE_PAUSED. */
    private static final int PLAYING = 3, PAUSED = 2;

    public static void testSignatureEqualityDecidesRebuild() {
        Object token = new Object(), other = new Object(); // two MediaSession.Tokens
        MediaSignature now = MediaSignature.of(token, "Brano", "Artista", PLAYING, false);
        eq(now, MediaSignature.of(token, "Brano", "Artista", PLAYING, false), "the same five values: no rebuild");
        eq(now, MediaSignature.of(token, new StringBuilder("Brano"), new StringBuilder("Artista"), PLAYING, false),
                "the same text read again as another CharSequence: no rebuild");
        yes(!now.equals(MediaSignature.of(token, "Brano", "Artista", PAUSED, false)), "paused: the play button turns to pause");
        yes(!now.equals(MediaSignature.of(token, "Altro brano", "Artista", PLAYING, false)), "the next song: new title");
        yes(!now.equals(MediaSignature.of(token, "Brano", "Altro artista", PLAYING, false)), "another artist");
        yes(!now.equals(MediaSignature.of(other, "Brano", "Artista", PLAYING, false)), "another app's session: its taps go elsewhere");
        MediaSignature none = MediaSignature.of(null, null, null, 0, false);
        eq(none, MediaSignature.of(null, null, null, 0, false), "still no session: nothing to rebuild");
        yes(!none.equals(MediaSignature.of(token, null, null, 0, false)), "a session without metadata yet is not \"no session\"");
        yes(!none.equals(now), "a session appearing shows the row");
    }

    /** Issue 234, spec 3: the −10 s / +10 s keys show only while the session declares ACTION_SEEK_TO. */
    public static void testSeekSupportChangeIsADifferentSignature() {
        Object token = new Object();
        yes(!MediaSignature.of(token, "Brano", "Artista", PAUSED, false).equals(MediaSignature.of(token, "Brano", "Artista", PAUSED, true)),
                "the same track starts declaring ACTION_SEEK_TO: the row is rebuilt with the seek keys");
    }

    /** Issue 240: the player draws every page (the next ones follow the finger) and offers next / previous player with 2+. */
    public static void testEveryPageAndThePageShownAreInThePlayersSignature() {
        Object a = new Object(), b = new Object(); // two apps' MediaSession.Tokens
        MediaSignature first = MediaSignature.of(a, "Brano", "Artista", PLAYING, false);
        MediaSignature second = MediaSignature.of(b, "Altro brano", "Altro artista", PAUSED, false);
        MediaSignature both = MediaSignature.pages(List.of(first, second), 0);
        eq(both, MediaSignature.pages(List.of(MediaSignature.of(a, "Brano", "Artista", PLAYING, false),
                MediaSignature.of(b, "Altro brano", "Altro artista", PAUSED, false)), 0), "the same two pages, the first shown: no rebuild");
        yes(!both.equals(MediaSignature.pages(List.of(first), 0)), "a second app appears beside the one shown: the row can swipe to it");
        yes(!both.equals(MediaSignature.pages(List.of(first, second), 1)), "the page shown turns to the other app");
        yes(!both.equals(MediaSignature.pages(List.of(first, MediaSignature.of(b, "Brano nuovo", "Altro artista", PAUSED, false)), 0)),
                "the app not shown moves to another track: the page next to the shown one is drawn again");
        yes(!both.equals(MediaSignature.pages(List.of(second, first), 1)), "the system swaps the two pages (spec 3), the same app shown");
        eq(MediaSignature.of(null, null, null, 0, false), MediaSignature.pages(List.of(), -1), "no page: the same as no session");
    }

    public static void testMusicSignatureIgnoresTheSetOrder() {
        MediaSignature apps = MediaSignature.music(true, true, new LinkedHashSet<>(List.of("com.m/com.m.Main", "com.n/com.n.Main")));
        eq(apps, MediaSignature.music(true, true, new LinkedHashSet<>(List.of("com.n/com.n.Main", "com.m/com.m.Main"))),
                "the same music_apps read back in another order: no rebuild");
        yes(!apps.equals(MediaSignature.music(false, true, new LinkedHashSet<>(List.of("com.m/com.m.Main", "com.n/com.n.Main")))),
                "headphones unplugged: the music row goes");
        yes(!apps.equals(MediaSignature.music(true, false, new LinkedHashSet<>(List.of("com.m/com.m.Main", "com.n/com.n.Main")))),
                "music_on_headset switched off");
        yes(!apps.equals(MediaSignature.music(true, true, new LinkedHashSet<>(List.of("com.m/com.m.Main")))), "an app taken out of the row");
    }
}
