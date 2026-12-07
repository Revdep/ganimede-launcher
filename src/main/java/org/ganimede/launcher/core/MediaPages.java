package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The Home player's pages (issue 240): which media sessions it can show, one per page, in what order, and which one it
 * shows. Plain values, as MediaSeek: each session's key (its MediaSession.Token), PlaybackState state and whether it
 * has a track.
 */
public final class MediaPages {
    /** PlaybackState.STATE_PAUSED and STATE_PLAYING. */
    private static final int PAUSED = 2, PLAYING = 3;

    /** One active session as MediaSessionManager.getActiveSessions lists it: key, state, whether its metadata is set. */
    public record Session<K>(K key, int state, boolean track) {}

    /**
     * The sessions the player can show, in the system's order, with no limit (spec 2, 3): playing, even before its
     * metadata, or paused or passing through a load or a skip (spec 15) on a track.
     */
    public static <K> List<K> pages(List<Session<K>> sessions) {
        List<K> pages = new ArrayList<>();
        for (Session<K> s : sessions) if (page(s)) pages.add(s.key());
        return pages;
    }

    /**
     * The page shown now, the sessions having gone from {@code before} to {@code now} and {@code shown} being the page
     * shown until now (null: none chosen, as back on Home, spec 4). An app that starts playing takes the player (spec 5);
     * the page shown stays while it is one; when it goes, the page after it in the order before, round the end (spec 6,
     * 14); else the first that plays, or the first page. Null: no page.
     */
    public static <K> K shown(List<Session<K>> before, List<Session<K>> now, K shown) {
        List<K> pages = pages(now);
        if (pages.isEmpty()) return null;
        if (shown != null) {
            for (Session<K> s : now)
                if (page(s) && moving(s.state()) && !s.key().equals(shown) && !movingIn(before, s.key())) return s.key();
            if (pages.contains(shown)) return shown;
            int at = indexOf(before, shown);
            for (int i = 1; i <= before.size(); i++) {
                K next = before.get(Math.floorMod(at + i, before.size())).key();
                if (pages.contains(next)) return next;
            }
        }
        for (Session<K> s : now) if (s.state() == PLAYING) return s.key();
        return pages.get(0);
    }

    /** The page one swipe away from {@code shown}: the next one forward, the previous one back, round both ends (spec 9). */
    public static <K> K step(List<K> pages, K shown, boolean forward) {
        return pages.get(Math.floorMod(pages.indexOf(shown) + (forward ? 1 : -1), pages.size()));
    }

    /**
     * Where a release settles (spec 8): 1 the next page, -1 the previous one, 0 the page shown. {@code offset}: how far
     * the page shown moved, px, negative toward the next page; {@code vx}: the finger's speed at the lift, px/s, positive
     * to the right (0: no fling). Past half the width it turns; a flick turns toward its side, but never across to the
     * page on the other side of the one shown (U§4).
     */
    public static int turn(float offset, int width, float vx, float minVelocity, int pages) {
        if (pages < 2 || width <= 0) return 0;
        if (Math.abs(vx) > minVelocity) {
            int side = vx < 0 ? 1 : -1;
            return offset * side > 0 ? 0 : side; // offset is negative toward the next page
        }
        return Math.abs(offset) > width / 2f ? (offset < 0 ? 1 : -1) : 0;
    }

    /**
     * The way an automatic turn from {@code from} to {@code to} slides (spec 5, 6, 8): 1 as a swipe to the next page
     * (the page moves left), -1 as one to the previous; round the ends as the swipe (spec 9). A page shown that closed
     * gives its place to the next one (spec 6): forward.
     */
    public static <K> int towards(List<K> pages, K from, K to) {
        if (!pages.contains(from) || to.equals(step(pages, from, true))) return 1;
        if (to.equals(step(pages, from, false))) return -1;
        return pages.indexOf(to) > pages.indexOf(from) ? 1 : -1;
    }

    /**
     * The page drawn beside the one shown while it is moved {@code x} px (negative: toward the next page): {@code target}
     * during an automatic turn, while it is a page, even the only one; else the next or previous page. Null: none.
     */
    public static <K> K beside(List<K> pages, K drawn, float x, K target) {
        if (x == 0) return null;
        if (target != null) return pages.contains(target) ? target : null;
        return pages.size() < 2 ? null : step(pages, drawn, x < 0);
    }

    /**
     * The page shown once a swipe begun on {@code drawn} settles {@code turn} pages away (1, -1 or 0), the pages having
     * gone from {@code from}, when it began, to {@code now}, and the updates meanwhile having chosen {@code shown}: an app
     * that started playing keeps the player (spec 5); else the first page still there from {@code drawn} along the turn,
     * in the order when the swipe began (spec 6, 9). Null: no page.
     */
    public static <K> K settled(List<K> from, List<K> now, K drawn, K shown, int turn) {
        if (now.isEmpty()) return null;
        if (turn == 0 || now.contains(drawn) && !drawn.equals(shown)) return shown;
        int at = from.indexOf(drawn);
        for (int i = 1; i <= from.size(); i++) {
            K next = from.get(Math.floorMod(at + i * turn, from.size()));
            if (now.contains(next)) return next;
        }
        return shown;
    }

    private static boolean page(Session<?> s) {
        return s.state() == PLAYING || s.track() && (s.state() == PAUSED || passing(s.state()));
    }

    /** Playing, or passing through on the way (spec 15): such an app coming back to playing has not started its music. */
    private static boolean moving(int state) {
        return state == PLAYING || passing(state);
    }

    /** PlaybackState.STATE_BUFFERING (6), STATE_CONNECTING (8) and STATE_SKIPPING_TO_PREVIOUS, _NEXT, _QUEUE_ITEM (9-11). */
    private static boolean passing(int state) {
        return state == 6 || state >= 8 && state <= 11;
    }

    /** Absent counts as neither playing nor passing. */
    private static <K> boolean movingIn(List<Session<K>> sessions, K key) {
        int i = indexOf(sessions, key);
        return i >= 0 && moving(sessions.get(i).state());
    }

    private static <K> int indexOf(List<Session<K>> sessions, K key) {
        for (int i = 0; i < sessions.size(); i++) if (sessions.get(i).key().equals(key)) return i;
        return -1;
    }

    private MediaPages() {}
}
