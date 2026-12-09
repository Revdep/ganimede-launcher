package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;
import java.util.Map;

/** Issue 196: the new fab_size is an integer in the backup; absent in an old file means the existing 60 dp. */
public class ButtonSizeBackupTest {
    public static void testSizeRoundTripWithTheUsersButtonSettings() {
        Map<String, Object> p = Map.of("fab", true, "fab_left", false, "fab_y", .9f,
                "fab_tap", "popup", "fab_icon", "default", "fab_size", 76);
        for (var entry : p.entrySet()) {
            String key = entry.getKey();
            yes(Backup.travels(key) && Backup.restorable(key), key + " is backed up and restored");
            String tag = Backup.tag(entry.getValue());
            eq(tag, Backup.typeOf(key), key + " has its stored type");
            Object restored = Backup.untag(tag, entry.getValue());
            yes(Backup.fits(key, restored), key + " is accepted on restore");
            eq(entry.getValue(), restored, key + " round trip");
        }
        for (int size : new int[]{40, 60, 80}) yes(Backup.fits("fab_size", size), "inclusive size boundary " + size);
        for (Object bad : new Object[]{36, 84, "60", 60f, true})
            yes(!Backup.fits("fab_size", bad), "wrong type or out of range size rejected: " + bad);
    }

    public static void testUndoTracksEveryButtonSettingIncludingAbsentPosition() {
        for (String key : new String[]{"fab", "fab_left", "fab_y", "fab_size", "fab_icon",
                "fab_tap", "fab_double", "fab_triple", "fab_long"})
            yes(Preferences.UNDO_KEYS.contains(key), "Undo must track " + key + ", including removal of initially absent keys");
    }
}
