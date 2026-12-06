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
        MediaSignature now = MediaSignature.of(token, "Brano", "Artista", PLAYING);
        eq(now, MediaSignature.of(token, "Brano", "Artista", PLAYING), "the same four values: no rebuild");
        eq(now, MediaSignature.of(token, new StringBuilder("Brano"), new StringBuilder("Artista"), PLAYING),
                "the same text read again as another CharSequence: no rebuild");
        yes(!now.equals(MediaSignature.of(token, "Brano", "Artista", PAUSED)), "paused: the play button turns to pause");
        yes(!now.equals(MediaSignature.of(token, "Altro brano", "Artista", PLAYING)), "the next song: new title");
        yes(!now.equals(MediaSignature.of(token, "Brano", "Altro artista", PLAYING)), "another artist");
        yes(!now.equals(MediaSignature.of(other, "Brano", "Artista", PLAYING)), "another app's session: its taps go elsewhere");
        MediaSignature none = MediaSignature.of(null, null, null, 0);
        eq(none, MediaSignature.of(null, null, null, 0), "still no session: nothing to rebuild");
        yes(!none.equals(MediaSignature.of(token, null, null, 0)), "a session without metadata yet is not \"no session\"");
        yes(!none.equals(now), "a session appearing shows the row");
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
