package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 201, Specifica approvata 8: holding a − / + of the app (SettingsKit.repeating). KeyRepeat.at(n, timeout, delay) is
 * when, in ms after the finger went down, the n-th repeated step falls (n from 1): the first at Android's key-repeat timeout
 * (ViewConfiguration.getKeyRepeatTimeout()), then one every key-repeat delay (getKeyRepeatDelay(), 50 ms) up to 1 s of
 * holding, then one every 25 ms; always one step each. A tap released before the timeout makes no repeat: its one step is
 * the click's. Expected values by hand from the rule.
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

    /** Accessibility's "Touch & hold delay" (medium 1000 ms, long 1500 ms) moves the timeout past 1 s: from there 25 ms. */
    public static void testATimeoutPastOneSecondGoesStraightToTheFastPace() {
        eq(1000L, KeyRepeat.at(1, 1000, 50), "medium touch & hold delay: the first repeat at 1000");
        eq(1025L, KeyRepeat.at(2, 1000, 50), "already 1 s held: the next 25 ms later");
        eq(1500L, KeyRepeat.at(1, 1500, 50), "long touch & hold delay: the first repeat at 1500");
        eq(1525L, KeyRepeat.at(2, 1500, 50), "then every 25 ms");
    }

    public static void testEveryRepeatComesAfterTheLastAndNeverSlower() {
        long before = KeyRepeat.at(1, 400, 50);
        for (int n = 2; n <= 60; n++) {
            long at = KeyRepeat.at(n, 400, 50);
            yes(at > before, "repeat " + n + " (" + at + " ms) comes after repeat " + (n - 1) + " (" + before + " ms)");
            yes(at - before <= 50, "repeat " + n + " is at most one key-repeat delay after the last, got " + (at - before) + " ms");
            if (before >= 1000) eq(25L, at - before, "past 1 s held, repeat " + n + " comes 25 ms after the last");
            before = at;
        }
    }
}
