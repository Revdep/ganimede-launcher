package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 220: a notification change rebuilds only the badges and bubbles of the rows whose count or newest message changed.
 * Lot-perf1, defect 7: each row is compared with what that row drew (kept with the row's view), not with the last pass:
 * a row built in between (refreshAll) drew the notifications of its own moment. The rule does not change (a row is redrawn
 * when what it shows moved, and only then); what changes is what it is compared with, so NotificationDiff.changed over the
 * last pass's map gives way to the per-row NotificationDiff.redraws(drawn, now).
 */
public class NotificationDiffTest {
    private static NotificationDiff.Row row(int count, String latest) { return new NotificationDiff.Row(count, latest); }

    public static void testOnlyChangedRowsRebuild() {
        yes(!NotificationDiff.redraws(row(2, "ciao"), row(2, "ciao")), "com.a: same count, same message: not touched");
        yes(NotificationDiff.redraws(row(0, null), row(1, "nuovo")), "com.b got a message: redrawn");
        yes(!NotificationDiff.redraws(row(1, "x"), row(1, "x")), "the work folder unchanged: not touched");
    }

    public static void testANewerMessageWithTheSameCountChangesTheRow() {
        yes(NotificationDiff.redraws(row(2, "ciao"), row(2, "a dopo")), "one read, one arrived: same count, new bubble");
    }

    public static void testARowThatDrewNothingYetIsDrawn() {
        yes(NotificationDiff.redraws(null, row(0, null)), "a row whose view holds no drawn state: drawn at the next pass");
    }

    /**
     * The defect, step by step on one favourite (com.a): the last pass saw no notification; a message arrives and refreshAll
     * builds a new row, which draws badge "1"; the message is read before the next pass. The last pass's map says nothing
     * moved, but the row shows "1" over a count of 0.
     */
    public static void testARowBuiltBetweenTwoPassesIsComparedWithWhatItDrew() {
        NotificationDiff.Row lastPass = row(0, null), drawnByTheNewRow = row(1, "ciao"), now = row(0, null);
        yes(!NotificationDiff.redraws(lastPass, now), "against the last pass nothing moved: what today's pass compares, and misses");
        yes(NotificationDiff.redraws(drawnByTheNewRow, now), "against what the row drew, \"1\" over a count of 0: its badge goes");
    }
}
