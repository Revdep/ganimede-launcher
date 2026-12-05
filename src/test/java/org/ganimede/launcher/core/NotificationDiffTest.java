package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.Map;
import java.util.Set;

/** Issue 220: a notification change rebuilds only the badges and bubbles of the rows whose count or newest message changed. */
public class NotificationDiffTest {
    private static NotificationDiff.Row row(int count, String latest) { return new NotificationDiff.Row(count, latest); }

    private static final Map<String, NotificationDiff.Row> PREV = Map.of(
            "com.a/com.a.Main", row(2, "ciao"), "com.b/com.b.Main", row(0, null), "f:work", row(1, "x"));

    public static void testOnlyChangedRowsRebuild() {
        Map<String, NotificationDiff.Row> now = Map.of(
                "com.a/com.a.Main", row(2, "ciao"), "com.b/com.b.Main", row(1, "nuovo"), "f:work", row(1, "x"));
        eq(Set.of("com.b/com.b.Main"), NotificationDiff.changed(PREV, now), "only com.b got a message");
        eq(Set.of(), NotificationDiff.changed(PREV, Map.copyOf(PREV)), "nothing changed: no row touched");
    }

    public static void testANewerMessageWithTheSameCountChangesTheRow() {
        Map<String, NotificationDiff.Row> now = Map.of(
                "com.a/com.a.Main", row(2, "a dopo"), "com.b/com.b.Main", row(0, null), "f:work", row(1, "x"));
        eq(Set.of("com.a/com.a.Main"), NotificationDiff.changed(PREV, now), "one read, one arrived: same count, new bubble");
    }

    public static void testARowNotSeenBeforeIsDrawn() {
        Map<String, NotificationDiff.Row> now = Map.of(
                "com.a/com.a.Main", row(2, "ciao"), "com.b/com.b.Main", row(0, null), "f:work", row(1, "x"), "s:com.e|nota|Nota", row(0, null));
        eq(Set.of("s:com.e|nota|Nota"), NotificationDiff.changed(PREV, now), "a row built since the last pass gets its badge");
    }
}
