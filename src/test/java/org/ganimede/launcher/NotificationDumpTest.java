package org.ganimede.launcher;

/** A successful cleanup may remove the system's last active notification, so its list section disappears. */
public final class NotificationDumpTest {
    private static final String HEADER = "Current Notification Manager state:\n";
    private static final String NOTE = "    NotificationRecord(pkg=com.android.shell user=UserHandle{0} id=1 tag=voice-after )\n";

    public static void testNoActiveNotificationsNeedsNoListSection() {
        assert !NotificationDump.active(HEADER + "  Notification listeners:\n", line -> true);
    }

    public static void testSurvivingShellNoteStillFailsCleanup() {
        for (String tag : new String[]{"voice-after", "voice-survivor"})
            assert NotificationDump.active(HEADER + "  Notification List:\n" + NOTE.replace("voice-after", tag),
                    line -> line.contains("pkg=com.android.shell") && line.contains("tag=" + tag + " "));
    }

    public static void testUnrelatedShellTagsAndOtherPackagesAreNotCleanupTargets() {
        assert !NotificationDump.active(HEADER + "  Notification List:\n"
                + NOTE.replace("voice-after", "voice-after-other")
                + NOTE.replace("com.android.shell", "another.app"),
                line -> line.contains("pkg=com.android.shell")
                        && (line.contains("tag=voice-after ") || line.contains("tag=voice-survivor ")));
    }

    public static void testArchivedNoteIsNotActive() {
        assert !NotificationDump.active(HEADER + "  Archive:\n" + NOTE, line -> line.contains("voice-after"));
    }

    public static void testActiveListEndsBeforeOtherSections() {
        for (String next : new String[]{"Archive", "Snoozed notifications", "Enqueued Notification List"})
            assert !NotificationDump.active(HEADER + "  Notification List:\n"
                    + "    NotificationRecord(pkg=other tag=other )\n  \n  " + next + ":\n" + NOTE,
                    line -> line.contains("voice-after"));
    }

    public static void testFailedDumpsysIsNotAnEmptyList() {
        for (String dump : new String[]{"", "Can't find service: notification\n", "Permission Denial\n"}) {
            try {
                NotificationDump.active(dump, line -> true);
            } catch (AssertionError expected) {
                continue;
            }
            throw new AssertionError("invalid dump accepted: " + dump);
        }
    }
}
