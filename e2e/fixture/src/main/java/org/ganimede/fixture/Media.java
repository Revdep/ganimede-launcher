package org.ganimede.fixture;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;

/**
 * A playing music session that can seek (issue 234), so the home's media player has something to show. `am broadcast -n
 * org.ganimede.fixture/.Media`; `--ez book true`: an audiobook instead (issue 252, the user's of img/252-1.png), its own
 * rewind and fastForward (no seekTo, as Audiobookshelf), 38 s into 100 s, so the ring shows its arc.
 */
public final class Media extends BroadcastReceiver {
    private static MediaSession session; // held: a released session disappears from the list

    @Override public void onReceive(Context c, Intent i) {
        if (session == null) session = new MediaSession(c.getApplicationContext(), "e2e");
        String title = i.getStringExtra("title");
        MediaMetadata.Builder m = new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title == null ? "Brano e2e" : title);
        String artist = i.getStringExtra("artist");
        if (artist != null) m.putString(MediaMetadata.METADATA_KEY_ARTIST, artist);
        if (i.getBooleanExtra("art", false)) m.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art());
        boolean book = i.getBooleanExtra("book", false);
        if (book) m.putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000);
        session.setMetadata(m.build());
        long jumps = book ? PlaybackState.ACTION_REWIND | PlaybackState.ACTION_FAST_FORWARD : PlaybackState.ACTION_SEEK_TO;
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE | jumps)
                .setState(PlaybackState.STATE_PLAYING, book ? 38_000 : 0, 1f).build());
        session.setActive(true);
    }

    /** A square cover with a diagonal gradient, so the player's artwork (shape, size, gap) shows in screenshots. */
    private static android.graphics.Bitmap art() {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Paint p = new android.graphics.Paint();
        p.setShader(new android.graphics.LinearGradient(0, 0, 256, 256, 0xFFE0A030, 0xFF7030A0, android.graphics.Shader.TileMode.CLAMP));
        new android.graphics.Canvas(b).drawRect(0, 0, 256, 256, p);
        return b;
    }
}
