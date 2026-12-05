package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 201, Specifica approvata 8: holding a − / + of the app (SettingsKit.repeating). KeyRepeat.at(n, timeout, delay) is
 * when, in ms after the finger went down, the n-th repeated step falls (n from 1): the first at Android's key-repeat timeout
 * (ViewConfiguration.getKeyRepeatTimeout()), then one every key-repeat delay (getKeyRepeatDelay(), 50 ms) up to
 * max(1 s, timeout + 0.6 s) of holding, then one every 25 ms; always one step each (spec 8 as updated on 2026-12-05: a long
 * Accessibility "Touch & hold delay" still gets 0.6 s of slow steps before the fast ones). A tap released before the timeout
 * makes no repeat: its one step is the click's. Expected values by hand from the rule.
 */
public class KeyRepeatTest {
    public static void testHoldTimings() {
        eq(400L, KeyRepeat.at(1, 400, 50), "the first repeat falls at the key-repeat timeout, 400 ms: a press released before it is the tap's one step");
        eq(450L, KeyRepeat.at(2, 400, 50), "then one every key-repeat delay: 450");
        eq(500L, KeyRepeat.at(3, 400, 50), "500");
        eq(1000L, KeyRepeat.at(13, 400, 50), "400, 450, ..., 1000: the 13th repeat at 1 s");
        eq(1025L, KeyRepeat.at(14, 400, 50), "after 1 s of holding, one every 25 ms: 1025");
        eq(1050L, KeyRepeat.at(15, 400, 50), "1050");
        eq(1500L, KeyRepeat.at(33, 400, 50), "1000 + 20 x 25: the 33rd repeat at 1.5 s");
    }

    /**
     * Accessibility's "Touch & hold delay" (medium 1000 ms, long 1500 ms) moves the timeout past 1 s: 0.6 s of slow steps
     * still come first, 50 ms apart, then the 25 ms ones.
     */
    public static void testALongTouchAndHoldDelayStillGivesSixHundredMsOfSlowSteps() {
        eq(1000L, KeyRepeat.at(1, 1000, 50), "medium touch & hold delay: the first repeat at 1000");
        eq(1050L, KeyRepeat.at(2, 1000, 50), "then one every 50 ms, not 25: the fast pace waits for 1000 + 600 ms");
        eq(1600L, KeyRepeat.at(13, 1000, 50), "1000, 1050, ..., 1600: twelve slow steps, 0.6 s at 20 steps a second");
        eq(1625L, KeyRepeat.at(14, 1000, 50), "from 1600 ms held, one every 25 ms: 1625");
        eq(1500L, KeyRepeat.at(1, 1500, 50), "long touch & hold delay: the first repeat at 1500");
        eq(1550L, KeyRepeat.at(2, 1500, 50), "then 50 ms later");
        eq(2100L, KeyRepeat.at(13, 1500, 50), "1500 + 12 x 50: the slow phase ends at 2100");
        eq(2125L, KeyRepeat.at(14, 1500, 50), "then every 25 ms");
    }

    /** max(1 s, timeout + 0.6 s): a timeout of 450 ms puts the fast pace at 1050 ms, not 1000. */
    public static void testATimeoutOverFourHundredMovesTheFastPaceLaterToo() {
        eq(1000L, KeyRepeat.at(12, 450, 50), "450 + 11 x 50 = 1000: still a slow step");
        eq(1050L, KeyRepeat.at(13, 450, 50), "at 1000 ms only 550 ms of slow steps: the next is 50 ms later, 1050");
        eq(1075L, KeyRepeat.at(14, 450, 50), "from 1050 = 450 + 600 ms, one every 25 ms");
    }

    public static void testEveryRepeatComesAfterTheLastAndNeverSlower() {
        for (int timeout : new int[]{400, 450, 1000, 1500}) {
            long fastFrom = Math.max(1000, timeout + 600), before = KeyRepeat.at(1, timeout, 50);
            for (int n = 2; n <= 60; n++) {
                long at = KeyRepeat.at(n, timeout, 50);
                String what = "timeout " + timeout + ", repeat " + n + " (" + at + " ms) after repeat " + (n - 1) + " (" + before + " ms)";
                yes(at > before, what + ": later");
                eq(before >= fastFrom ? 25L : 50L, at - before, what + ": 50 ms apart before " + fastFrom + " ms held, 25 from there");
                before = at;
            }
        }
    }
}
