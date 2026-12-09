package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

import java.util.Arrays;
import java.util.List;

/** Issue 189: the music apps' row, one row off and two rows on, even with no chosen apps; issue 252: the compact player. */
public class MediaLayoutTest {
    /*
     * Issue 252, the compact player (approved mock, design/genera-lettore-compatto.py, screens 2 and 3): no plate; the round
     * cover in its progress ring, then the title's line over the keys ⏮ ↺ ↻ ⏭, side by side. At 15 sp: ring 60, cover 52,
     * 12 dp from the ring to the keys, four 48 dp keys: 264 × 66 dp (the title's 18 dp line over the keys). The group is
     * centred in the room the alphabet leaves on both sides: the Home less 2 × (58 + 4) dp (point 10; 287 on 411 dp, 236 on
     * 360). It scales with the size (point 9, issue 223); the keys never go under 48 dp (point 6). Too wide for the room on
     * a narrow Home (point 10): first the 12 dp gap goes, then the rest shrinks in proportion, the keys staying 48. Larger
     * than the default (point 11): it grows in proportion until it fills the room, and no further.
     */

    /** Rule 25, the user's audiobook on 411 dp (img/252-1.png, no personal data) at 15 sp: the mock's group as drawn. */
    public static void testTheUsersPlayerAt15SpIsTheMocksGroup() {
        MediaLayout.Group g = MediaLayout.group(15, 287); // 411 − 2 × (58 + 4)
        near(264, g.width(), "60 + 12 + 4 × 48");
        near(66, g.height(18), "the title's line, 18 dp at 15 sp in the default font (D4: the shell measures it), over the 48 dp keys");
        near(60, g.ring(), "the progress ring round the cover");
        near(52, g.cover(), "the round cover inside it");
        near(12, g.gap(), "from the ring to the keys");
        near(48, g.key(), "each key's target");
    }

    /** Rule 25: the audiobook declares its own rewind and fastForward (issue 239): all four keys, in the mock's order. */
    public static void testTheUsersAudiobookHasTheFourKeysInOrder() {
        long rewindAndForward = 8 | 64 | 512; // ACTION_REWIND | ACTION_FAST_FORWARD | ACTION_PLAY_PAUSE
        eq(List.of("previous", "seekBack", "seekForward", "next"), MediaLayout.keys(MediaSeek.supported(rewindAndForward)),
                "⏮ ↺ ↻ ⏭, no play key: the cover plays and pauses");
    }

    /**
     * Rule 25, point 8: on the user's 411 dp phone (the alphabet on) the player is centred clear of the alphabet. Saved by
     * today's Ganimede at its old start (16 dp in), the update brings it to (411 − 264) / 2 = 73.5: 74 from the start edge,
     * the odd dp to the start side (the area is 411.43 dp), 73 from the end; both more than the 58 dp band and its 4 dp edge.
     */
    public static void testTheUsersPlayerOn411DpIsCentredClearOfTheAlphabet() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        int x = Magnets.upgradeMediaX(16, phone, 15), w = Magnets.mediaWidth(phone, 15);
        eq(264, w, "the player's box is the group");
        eq(74, x, "from its old start, 16, to the centre, 74 from the start edge");
        eq(73, 411 - x - w, "and 73 from the end edge");
        yes(x >= 62 && 411 - x - w >= 62, "both sides clear of the alphabet's 58 dp band and its 4 dp edge: " + x + " | " + (411 - x - w));
    }

    /** Point 9, RTL mirrored: with the left hand (x counted from the right edge, the alphabet on the left) the same group, mirrored. */
    public static void testWithTheLeftHandThePlayerIsCentredMirrored() {
        Magnets.Area left = new Magnets.Area(411, 860, true, true);
        int x = Magnets.mediaX(left, 15), w = Magnets.mediaWidth(left, 15);
        eq(264, w, "the same group");
        eq(74, x, "74 from the right edge, where the left hand's row starts");
        eq(73, 411 - x - w, "73 from the left edge, the alphabet's side");
    }

    /** Point 9: at 12 sp (the user's size of issue 223) everything scales by 12 / 15, but the keys stay 48 dp (point 6). */
    public static void testAt12SpTheGroupScalesAndItsKeysStay48Dp() {
        MediaLayout.Group g = MediaLayout.group(12, 287);
        near(48, g.ring(), "60 × 0.8");
        near(41.6f, g.cover(), "52 × 0.8");
        near(9.6f, g.gap(), "12 × 0.8");
        near(48, g.key(), "48 × 0.8 = 38.4, never under 48");
        near(249.6f, g.width(), "48 + 9.6 + 4 × 48");
        near(62.4f, g.height(14.4f), "the title's line, 18 × 0.8 = 14.4 dp, over the 48 dp keys");
    }

    /**
     * Point 11: at 24 sp the group would be 72 × 1.6 + 4 × 76.8 = 422.4 dp; it grows in proportion only until it fills the
     * room: 287 / 264 = 1.0871 of the mock, every part alike.
     */
    public static void testAt24SpTheGroupFillsTheRoomAndNoMore() {
        MediaLayout.Group g = MediaLayout.group(24, 287);
        near(287, g.width(), "the whole room on 411 dp");
        near(65.227f, g.ring(), "60 × 287 / 264");
        near(56.530f, g.cover(), "52 × 287 / 264");
        near(13.045f, g.gap(), "12 × 287 / 264");
        near(52.182f, g.key(), "48 × 287 / 264");
        near(71.75f, g.height(18 * 287 / 264f), "the title's line, 18 × 287 / 264, over the 52.18 dp keys: 66 × 287 / 264");
        near(287, MediaLayout.group(20, 287).width(), "20 sp would be 352 dp: no larger than 24 sp's, the room");
    }

    /**
     * Point 10 on a 360 dp Home (room 236): the mock's 264 does not fit, nor does it without the 12 dp gap (252). The gap
     * goes, then the group shrinks in proportion with the keys held at 48 dp: the ring takes what the four keys leave,
     * 236 − 192 = 44 dp (44 / 60 of the mock), its cover 52 × 44 / 60.
     */
    public static void testOn360DpTheGapGoesThenTheRingShrinksAndTheKeysStay48Dp() {
        MediaLayout.Group g = MediaLayout.group(15, 236);
        near(0, g.gap(), "the gap goes first");
        near(48, g.key(), "the keys never under 48 dp");
        near(44, g.ring(), "236 − 4 × 48");
        near(38.133f, g.cover(), "52 × 44 / 60");
        near(236, g.width(), "the whole room, no more");
    }

    /** Point 10 at the other sizes on 360 dp: 12 sp needs 48 + 9.6 + 192 = 249.6 dp, 24 sp more; both are the 15 sp group. */
    public static void testOn360DpEverySizeIsTheSameGroup() {
        for (int size : new int[]{12, 24}) {
            MediaLayout.Group g = MediaLayout.group(size, 236);
            near(236, g.width(), size + " sp: the whole room");
            near(44, g.ring(), size + " sp: the ring 44 dp");
            near(48, g.key(), size + " sp: the keys 48 dp");
            near(0, g.gap(), size + " sp: no gap");
        }
    }

    /** Point 10, only as much as needed: a 380 dp Home leaves 256 dp; without 8 of its 12 dp gap the mock's group fits as it is. */
    public static void testOn380DpOnlyTheGapGivesWay() {
        MediaLayout.Group g = MediaLayout.group(15, 256);
        near(4, g.gap(), "256 − 60 − 4 × 48");
        near(60, g.ring(), "the ring as in the mock");
        near(52, g.cover(), "the cover as in the mock");
        near(48, g.key(), "the keys as in the mock");
        near(256, g.width(), "the whole room");
    }

    /**
     * 252 D10, point 10 on a 360 dp Home: only the ring and the cover give way; the title, the author and the glyphs keep
     * their size's scale, min(size / 15, 1): the mock's 15 sp text at 15 and 24 sp while the ring is 44 / 60 of the mock's.
     */
    public static void testOnANarrowHomeTheTextAndTheGlyphsKeepTheirSize() {
        near(1, MediaLayout.group(15, 236).text(), "360 dp, 15 sp: the mock's text");
        near(1, MediaLayout.group(24, 236).text(), "360 dp, 24 sp: no larger than the mock's, the group does not grow here");
        near(.8f, MediaLayout.group(12, 236).text(), "360 dp, 12 sp: 12 / 15");
        near(1, MediaLayout.group(15, 256).text(), "380 dp: the gap gives way, the text stays");
    }

    /** 252 D10 and point 11: where the group is its size's or fills a wide room, the text and the glyphs scale with it. */
    public static void testWhereTheGroupScalesItsTextScalesWithIt() {
        near(1, MediaLayout.group(15, 287).text(), "411 dp, 15 sp: the mock's");
        near(.8f, MediaLayout.group(12, 287).text(), "12 sp: 12 / 15, as the ring");
        near(287 / 264f, MediaLayout.group(24, 287).text(), "24 sp: as the whole group, 287 / 264");
    }

    /**
     * Under 360 dp «si stringe tutto» (the user, 9/12), the ring's minimum 24 dp (the user, 9/12): the four keys stay 48 dp
     * and the ring takes what they leave, down to 24 dp at a room of 24 + 4 × 48 = 216 (340 dp with the alphabet on).
     */
    public static void testDownToARoomOf216DpOnlyTheRingGivesWay() {
        MediaLayout.Group g = MediaLayout.group(15, 220); // 344 − 2 × (58 + 4)
        near(28, g.ring(), "220 − 4 × 48");
        near(0, g.gap(), "no gap");
        near(48, g.key(), "the keys stay 48 dp");
        near(220, g.width(), "the whole room, no more");
        near(24, MediaLayout.group(15, 216).ring(), "340 dp, a room of 216: the ring at its least, 24 dp");
        near(48, MediaLayout.group(15, 216).key(), "and the keys still 48 dp");
    }

    /**
     * Under a room of 216 dp (a Home under 340 dp) the ring stays 24 dp (its minimum, the user, 9/12) and the four keys
     * share the rest, (room − 24) / 4, touching, no gap: the group fills the room the alphabet leaves, centred and off the
     * letters. On a 320 dp Home (room 196): keys of 43 dp. Today the ring takes what 48 dp keys leave (4 dp at 320 dp)
     * and under 316 dp the group passes the room.
     */
    public static void testUnderARoomOf216DpTheRingStays24AndTheKeysShrink() {
        MediaLayout.Group g = MediaLayout.group(15, 196); // 320 − 2 × (58 + 4)
        near(24, g.ring(), "320 dp: the ring at its least");
        near(43, g.key(), "320 dp: (196 − 24) / 4");
        near(196, g.width(), "320 dp: the whole room");
        for (int w = 339; w >= 280; w--) for (int size : new int[]{12, 15, 24}) {
            int room = w - 2 * (Gestures.ALPHABET_ZONE_DP + Magnets.EDGE);
            MediaLayout.Group at = MediaLayout.group(size, room);
            String where = w + " dp (room " + room + "), " + size + " sp";
            near(24, at.ring(), where + ": the ring stays 24 dp");
            near(0, at.gap(), where + ": no gap");
            near((room - 24) / 4f, at.key(), where + ": the keys share the rest");
            near(room, at.width(), where + ": the whole room, no more");
        }
    }

    /** Point 6: the keys touch, ⏮ ↺ ↻ ⏭ from the ring's side, 48 dp or more, the last ending at the group's end; never wider than the room. */
    public static void testTheFourKeysTouchAndEndTheGroupAtEverySize() {
        for (int room : new int[]{236, 256, 287, 356}) for (int size = 12; size <= 24; size++) {
            MediaLayout.Group g = MediaLayout.group(size, room);
            String at = size + " sp in " + room + " dp";
            near(g.ring() + g.gap(), g.keyStart(0), at + ": ⏮ starts after the ring and its gap");
            for (int i = 0; i < 3; i++) near(g.keyStart(i) + g.key(), g.keyStart(i + 1), at + ": key " + i + " touches key " + (i + 1));
            near(g.width(), g.keyStart(3) + g.key(), at + ": ⏭ ends the group");
            yes(g.key() >= 48 - .01f, at + ": a key's target is 48 dp or more: " + g.key());
            yes(g.gap() >= 0 && g.width() <= room + .01f, at + ": inside its room: " + g.width());
        }
    }

    /** Issues 234/239 still decide the ±10 s keys: without the app's rewind / fastForward nor seekTo, ⏮ and ⏭ alone, side by side. */
    public static void testWithoutAWayToJumpOnlyPreviousAndNextTouch() {
        eq(List.of("previous", "next"), MediaLayout.keys(MediaSeek.supported(512)), "play/pause only: no ±10 s keys");
        MediaLayout.Group g = MediaLayout.group(15, 287);
        near(72, g.keyStart(0), "⏮ where it is with the four keys");
        near(120, g.keyStart(1), "⏭ right after it, no room left between");
        near(264, g.width(), "the group keeps its width (point 8): the title above keeps the line");
    }

    /** Points 8, 10, 11: whatever the size, the hand and the alphabet, the player starts centred and never closer than 62 dp to an edge. */
    public static void testTheCentredPlayerNeverEntersTheAlphabetsSixtyTwoDp() {
        for (int w : new int[]{360, 411}) for (boolean band : new boolean[]{true, false}) for (boolean left : new boolean[]{false, true}) {
            Magnets.Area a = new Magnets.Area(w, 860, band, left);
            for (int size = 12; size <= 24; size++) {
                int x = Magnets.mediaX(a, size), width = Magnets.mediaWidth(a, size), end = w - x - width;
                String at = w + " dp, " + size + " sp, letters " + (band ? "on" : "off") + (left ? ", left hand" : "") + ": " + x + " | " + end;
                yes(x >= 62 && end >= 62, at + ": 62 dp or more from both edges");
                yes(Math.abs(x - end) <= 1, at + ": centred");
            }
        }
    }

    /** Not laid out yet (no width, or less than the two bands): no room to fit, the group as its size draws it. */
    public static void testAnUnmeasuredHomeDrawsTheGroupAtItsSize() {
        near(264, MediaLayout.group(15, 0).width(), "0 dp of room: the mock's 264");
        near(264, MediaLayout.group(15, -124).width(), "an area of 0 less the two bands: the same");
        near(422.4f, MediaLayout.group(24, 0).width(), "24 sp, unmeasured: 72 × 1.6 + 4 × 76.8");
    }

    /** An old or invalid saved size is drawn as the nearest one allowed (12–24 sp). */
    public static void testAnOutOfRangeSizeDrawsTheNearestAllowed() {
        near(MediaLayout.group(12, 287).width(), MediaLayout.group(0, 287).width(), "0 sp as 12");
        near(MediaLayout.group(24, 287).width(), MediaLayout.group(100, 287).width(), "100 sp as 24");
    }

    /**
     * Point 11 in Personalizza, 252 D5 (the size's + stops where the group stops growing, issue 234's limit): the first size
     * whose group is the next size's, and never under the start size, 15 sp (the user, 9/12: a − from the start can always
     * be undone). 411 dp (room 287): 16 sp is 281.6 dp, 17 sp fills the room and 18 sp draws the same; 360 dp (236): 12 sp
     * already draws 13 sp's group (the ring 44, no gap), the + still reaches 15; 380 dp (256): 15 sp is the mock's ring with
     * 4 dp of gap, 16 sp the same (the ring never grows past 60 on a narrow Home), so 15, not 14 (a 56 dp ring).
     */
    public static void testThePlusStopsAtTheFirstSizeThatDrawsTheNextOnesGroup() {
        eq(17, MediaLayout.maxSize(287), "411 dp");
        eq(15, MediaLayout.maxSize(236), "360 dp: every size draws the same group, the + reaches the start size");
        eq(15, MediaLayout.maxSize(256), "380 dp: the default 15 sp is drawn as 15, the gap giving way first");
        eq(24, MediaLayout.maxSize(500), "a room 24 sp never fills (422.4 dp): no limit");
        eq(24, MediaLayout.maxSize(0), "not laid out: no limit");
        eq(24, MediaLayout.maxSize(-124), "an area of 0 less the two bands: no limit");
    }

    /**
     * 252 D5: the limit never changes what a size draws: on any Home from 361 to 424 dp, a size above the limit draws the
     * limit's group, and every size under it from the start size, 15, draws a group of its own (the + is never stopped
     * early; up to 15 it always goes). Today 361-383 dp draw the default 15 sp as 14.
     */
    public static void testTheLimitNeverChangesWhatASizeDraws() {
        for (int w = 360; w <= 424; w++) {
            int room = w - 2 * (Gestures.ALPHABET_ZONE_DP + Magnets.EDGE), max = MediaLayout.maxSize(room);
            yes(max >= 15, w + " dp: the + reaches the start size, 15: " + max);
            for (int size = 12; size <= 24; size++)
                eq(MediaLayout.group(size, room), MediaLayout.group(Math.min(size, max), room),
                        w + " dp, " + size + " sp under the limit " + max + ": the group the size draws");
            for (int size = 15; size < max; size++)
                yes(!MediaLayout.group(size, room).equals(MediaLayout.group(size + 1, room)),
                        w + " dp: " + size + " sp is under the limit " + max + " only if " + (size + 1) + " sp draws more");
        }
    }

    public static void testAWiderRoomNeverLowersTheLimit() {
        for (int room = 236; room < 520; room++)
            yes(MediaLayout.maxSize(room) <= MediaLayout.maxSize(room + 1), "a wider room never lowers the limit: " + room);
    }

    /*
     * Issue 252 point 7, the ±10 s keys' arrows on Glyph's 24-unit grid. ↺ (back): the circle open in its top-left quarter,
     * the head at the top, pointing left; ↻ (forward): its mirror. Today they are the other way round. The arc's angles are
     * Canvas.drawArc's: degrees from three o'clock, clockwise (y grows down); the head is a wing, the tip, the other wing.
     */

    public static void testTheBackArrowIsOpenTopLeftWithItsHeadAtTheTopPointingLeft() {
        MediaLayout.Arrow back = MediaLayout.seekArrow(false);
        yes(!covers(back, 225), "↺: the gap in the top-left quarter (225°)");
        for (int deg : new int[]{0, 90, 135, 315}) yes(covers(back, deg), "↺: the circle drawn at " + deg + "°");
        arcEndAndTipAtTheTop(back, "↺");
        float tip = back.head()[2];
        yes(back.head()[0] > tip + 1 && back.head()[4] > tip + 1, "↺: both wings right of the tip, so it points left: " + Arrays.toString(back.head()));
        yes((back.head()[1] - back.head()[3]) * (back.head()[5] - back.head()[3]) < 0, "↺: one wing above the tip, one below");
    }

    public static void testTheForwardArrowIsOpenTopRightWithItsHeadAtTheTopPointingRight() {
        MediaLayout.Arrow forward = MediaLayout.seekArrow(true);
        yes(!covers(forward, 315), "↻: the gap in the top-right quarter (315°)");
        for (int deg : new int[]{180, 90, 45, 225}) yes(covers(forward, deg), "↻: the circle drawn at " + deg + "°");
        arcEndAndTipAtTheTop(forward, "↻");
        float tip = forward.head()[2];
        yes(forward.head()[0] < tip - 1 && forward.head()[4] < tip - 1, "↻: both wings left of the tip, so it points right: " + Arrays.toString(forward.head()));
    }

    /** ↻ is ↺ mirrored across the glyph's middle (x = 12): the circle, its gap and the head. */
    public static void testTheForwardArrowMirrorsTheBackArrow() {
        MediaLayout.Arrow back = MediaLayout.seekArrow(false), forward = MediaLayout.seekArrow(true);
        near(24 - back.cx(), forward.cx(), "the centre mirrored");
        near(back.cy(), forward.cy(), "at the same height");
        near(back.r(), forward.r(), "the same radius");
        for (int i = 0; i < 6; i += 2) {
            near(24 - back.head()[i], forward.head()[i], "head point " + i / 2 + ": x mirrored");
            near(back.head()[i + 1], forward.head()[i + 1], "head point " + i / 2 + ": y kept");
        }
        for (float deg = 7.5f; deg < 360; deg += 15)
            eq(covers(back, 180 - deg), covers(forward, deg), "the arc at " + deg + "° mirrors ↺'s at " + (180 - deg) + "°");
    }

    public static void testTheArrowsStayInsideTheirGlyph() {
        for (boolean forward : new boolean[]{false, true}) {
            MediaLayout.Arrow a = MediaLayout.seekArrow(forward);
            String which = forward ? "↻" : "↺";
            yes(a.r() > 0 && a.cx() - a.r() >= 0 && a.cx() + a.r() <= 24 && a.cy() - a.r() >= 0 && a.cy() + a.r() <= 24,
                    which + ": the circle inside 24 × 24");
            for (float v : a.head()) yes(v >= 0 && v <= 24, which + ": the head inside 24 × 24: " + Arrays.toString(a.head()));
        }
    }

    /** Whether the arc passes through the angle {@code deg}. */
    private static boolean covers(MediaLayout.Arrow a, float deg) {
        float from = a.sweep() >= 0 ? a.start() : a.start() + a.sweep(), d = ((deg - from) % 360 + 360) % 360;
        return d <= Math.abs(a.sweep());
    }

    /** One end of the arc and the head's tip at the top of the circle ("la punta in alto"), within one unit of the grid. */
    private static void arcEndAndTipAtTheTop(MediaLayout.Arrow a, String which) {
        double topX = a.cx(), topY = a.cy() - a.r();
        double[] ends = new double[2];
        for (int i = 0; i < 2; i++) {
            double t = Math.toRadians(a.start() + i * a.sweep());
            ends[i] = Math.hypot(a.cx() + a.r() * Math.cos(t) - topX, a.cy() + a.r() * Math.sin(t) - topY);
        }
        yes(Math.min(ends[0], ends[1]) <= 1, which + ": the arc ends at the top of its circle: " + Arrays.toString(ends));
        yes(Math.hypot(a.head()[2] - topX, a.head()[3] - topY) <= 1, which + ": the tip at the top of the circle: " + Arrays.toString(a.head()));
    }

    public static void testSavedSizesAreClampedAndMusicTargetsNeverOverlap() {
        eq(MediaLayout.at(12), MediaLayout.at(0), "old or invalid small size clamps to minimum");
        eq(MediaLayout.at(24), MediaLayout.at(100), "old or invalid large size clamps to maximum");
        for (int size = 12; size <= 24; size++) {
            MediaLayout.Geometry g = MediaLayout.at(size);
            eq(true, g.row() >= g.iconTarget(), "the music apps' targets fit their row");
            eq(true, g.scaled(MediaLayout.PITCH) >= g.iconTarget(), "adjacent music targets never overlap");
        }
    }

    public static void testContentStartsAtThePiecesOwnMargin() {
        for (int size : new int[]{12, 15, 24}) for (int x : new int[]{4, 8, 32, 80}) {
            MediaLayout.Geometry g = MediaLayout.at(size);
            eq(x + 4, x + g.margin(), "artwork and music apps start at the piece's own standard inner margin");
        }
    }

    /** 252 D6: the music apps' row on the real piece, the group's width less its two 4 dp margins (242, 256 and 279 dp on 411). */
    public static void testMusicAppsPackIntoTheRealPieceAtEverySize() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        for (int size : new int[]{12, 15, 24}) for (int count = 1; count <= 8; count++) {
            MediaLayout.Geometry g = MediaLayout.at(size);
            float available = Magnets.mediaWidth(phone, size) - 2 * g.margin();
            MediaLayout.Music apps = g.music(available, count);
            float pitch = Math.max(48, Math.min(60 * size / 15f, available / count));
            near(pitch, apps.pitch(), size + ": pitch uses the available width for " + count + " apps");
            near(Math.min(48 * size / 15f, pitch * .8f), apps.icon(), "icons shrink with the pitch");
            eq(true, apps.target() >= 48 && apps.target() <= apps.pitch(), "targets stay accessible and never overlap");
            yes(apps.pitch() * count <= available + .01f || apps.pitch() == 48, size + " sp, " + count + " apps: only the 48 dp minimum may overflow");
        }
        near(55.8f, MediaLayout.at(24).music(279, 5).pitch(), "five apps fit the 287 dp piece at 24 sp: 279 / 5");
        near(38.4f, MediaLayout.at(15).music(256, 6).icon(), "six at 15 sp: 48 dp targets, icons 48 × 0.8");
        near(48, MediaLayout.at(24).music(279, 8).pitch(), "overflow never shrinks the 48 dp minimum");
    }

    /**
     * 252 D6: the row is as wide as the real piece, 256 dp at 15 sp on 411 dp and 228 on 360 (264 and 236 less 2 × 4). Its
     * targets never go under 48 dp, so from the sixth app (the fifth on 360 dp) the row is wider than the piece: it scrolls
     * sideways and no app is lost; up to there it fits and does not scroll.
     */
    public static void testTheMusicRowScrollsOnceTheRealPieceIsFull() {
        MediaLayout.Geometry g = MediaLayout.at(15);
        float on411 = Magnets.mediaWidth(new Magnets.Area(411, 860), 15) - 2 * g.margin(),
                on360 = Magnets.mediaWidth(new Magnets.Area(360, 732), 15) - 2 * g.margin();
        near(256, on411, "411 dp: 264 − 2 × 4");
        near(228, on360, "360 dp: 236 − 2 × 4");
        yes(!g.musicScrolls(on411, 5), "411 dp: five apps at 51.2 dp fill the 256 dp");
        yes(g.musicScrolls(on411, 6), "411 dp: six at the 48 dp minimum need 288: the row scrolls");
        yes(!g.musicScrolls(on360, 4), "360 dp: four at 57 dp fill the 228 dp");
        yes(g.musicScrolls(on360, 5), "360 dp: five at 48 dp need 240: the row scrolls");
    }

    /*
     * 252 D16 (approved 9/12, «Va bene così»): the player's look, on the Agenda's and the badge's controls: a background and
     * its opacity (see-through by default, as today), a text colour (Automatic or a colour) and an outline (none by default,
     * else 1 dp of that colour), 12 dp corners.
     */

    /** D16b: the names Settings, Home and Backup share, beside the Agenda's event_bg and event_alpha. */
    public static void testThePlayersLookNames() {
        eq("media_bg", MediaLayout.BACKGROUND_KEY, "background colour");
        eq("media_alpha", MediaLayout.ALPHA_KEY, "background opacity (%)");
        eq("media_text", MediaLayout.TEXT_KEY, "text colour");
        eq("media_outline", MediaLayout.OUTLINE_KEY, "outline colour");
    }

    /** D16a and D16d: by default no background (opacity 0), and the outline's first tile, «Nessuno». */
    public static void testThePlayerStartsSeeThroughWithoutAnOutline() {
        eq(0, MediaLayout.DEFAULT_ALPHA, "opacity 0: no background, as today");
        eq(0, MediaLayout.NO_OUTLINE, "«Nessuno», the first tile, the default");
        yes(FolderLook.automatic(MediaLayout.NO_OUTLINE), "«Nessuno» stands where the colour rows have «Automatico»");
    }

    /**
     * D16b, emulator run of the green (MediaBrickFlow.pickingTheLookChangesThePreviewsPlayer, NoMatchingViewException on
     * preview_media under the «Altro» sheet's window; its plate check moved here by rule 27): the player's plate is the
     * Agenda's colour rule (FolderLook.resolve, as EventSection.back reads it): white at 1 % is #03FFFFFF (1 × 2.55 = 2.55,
     * 3), at 100 % opaque white; the default 0 % leaves it see-through.
     */
    public static void testThePlayersPlateIsTheChosenColourAtItsOpacity() {
        eq(0x03FFFFFF, FolderLook.resolve(Colors.WHITE, 1, null, FolderLook.DEFAULT_BACKGROUND, MediaLayout.DEFAULT_ALPHA,
                FolderLook.DEFAULT_COLUMNS, false).color(), "white at 1 %");
        eq(Colors.WHITE, FolderLook.resolve(Colors.WHITE, 100, null, FolderLook.DEFAULT_BACKGROUND, MediaLayout.DEFAULT_ALPHA,
                FolderLook.DEFAULT_COLUMNS, false).color(), "white at 100 %");
        eq(0, FolderLook.resolve(null, null, null, FolderLook.DEFAULT_BACKGROUND, MediaLayout.DEFAULT_ALPHA,
                FolderLook.DEFAULT_COLUMNS, false).color() >>> 24, "nothing chosen: opacity 0, no plate to see");
    }

    /** D16c: Automatic text is the Agenda's (EventList.textColor): the Home's under 50 % opacity, the background's readable colour from 50 %. */
    public static void testAutomaticTextFollowsTheBackgroundAsTheAgendasDoes() {
        eq(Colors.WHITE, MediaLayout.textColor(0, 0, Colors.WHITE, Colors.INK), "see-through: the Home's text colour");
        eq(Colors.WHITE, MediaLayout.textColor(0, 49, Colors.WHITE, Colors.INK), "49 %: still the Home's");
        eq(Colors.INK, MediaLayout.textColor(0, 50, Colors.WHITE, Colors.INK), "50 %: the colour readable on the background");
    }

    /** D16c: a colour chosen for the text is the title's, the author's and the glyphs', whatever the background. */
    public static void testAChosenTextColourWinsOverTheBackground() {
        eq(0xFF8AB4F8, MediaLayout.textColor(0xFF8AB4F8, 0, Colors.WHITE, Colors.INK), "sky over the wallpaper");
        eq(0xFF8AB4F8, MediaLayout.textColor(0xFF8AB4F8, 100, Colors.WHITE, Colors.INK), "sky on an opaque background too");
    }

    public static void testProgressFractionAndUnknownDuration() {
        eq(.38f, MediaLayout.progress(38000, 100000), "38 percent of the track");
        eq(.62f, MediaLayout.progress(62000, 100000), "paused ring stays at 62 percent");
        eq(0f, MediaLayout.progress(20, 0), "unknown duration");
        eq(0f, MediaLayout.progress(20, -1), "invalid duration");
        eq(0f, MediaLayout.progress(-10, 100), "invalid position");
        eq(1f, MediaLayout.progress(120, 100), "past the end");
        eq(.5f, MediaLayout.progress(Long.MAX_VALUE / 2, Long.MAX_VALUE), "long tracks do not overflow");
    }
}
