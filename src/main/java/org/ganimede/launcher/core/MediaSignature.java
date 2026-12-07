package org.ganimede.launcher.core;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** What the player row or the music row draws (issue 220): the same signature again needs no rebuild. */
public final class MediaSignature {
    private final List<Object> parts;

    private MediaSignature(Object... parts) {
        this.parts = Arrays.asList(parts);
    }

    /**
     * The player: its session (null: none), title, artist (read as text, whatever CharSequence holds them), playback state
     * and whether it can seek (the −10 s / +10 s keys, issue 234).
     */
    public static MediaSignature of(Object session, CharSequence title, CharSequence artist, int state, boolean seek) {
        return new MediaSignature(session, text(title), text(artist), state, seek);
    }

    /** The player with its pages (issue 240): each page's {@link #of} in order and the index shown; no page is no session. */
    public static MediaSignature pages(List<MediaSignature> pages, int shown) {
        return pages.isEmpty() ? of(null, null, null, 0, false) : new MediaSignature(List.copyOf(pages), shown);
    }

    /** The music row: headphones connected, "music_on_headset", and the chosen apps in any order. */
    public static MediaSignature music(boolean headphones, boolean musicOn, Set<String> apps) {
        return new MediaSignature(headphones, musicOn, Set.copyOf(apps));
    }

    private static String text(CharSequence s) {
        return s == null ? null : s.toString();
    }

    @Override public boolean equals(Object o) {
        return o instanceof MediaSignature m && parts.equals(m.parts);
    }

    @Override public int hashCode() {
        return parts.hashCode();
    }
}
