package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Set;

/**
 * F25, the notification summary holding posts back (was e2e/sections/13-popup.sh, its two summary steps). Each check of the
 * shell steps, and the assertion that replaced it:
 * <pre>
 * Summary on: a non-urgent post of a chosen app is held back, other apps are not      holdsAChosenAppsPostNotOthers
 *   the post was snoozed for the summary (counter +1)                                awaitPref(summary_count, c0 + 1)
 *   it left the active list                                                          until the system no longer lists it
 *   sees “CLOCK” (Clock is not in summary_apps: shown at once)                       expect(CLOCK)
 *   the held post is absent from the pop-up                                          no TitoloRiep in that pop-up
 *   the held key is stored in the prefs                                              awaitPref(summary_held, holds "|tag|")
 * Summary holds a chat with voice notes: they are kept before it is snoozed           holdsAChatAfterKeepingItsNotes
 *   the chat was held for the summary                                                awaitPref(summary_count, c0 + 1)
 *   both its notes were kept before it was snoozed                                   until 2 notes kept (15 s)
 * </pre>
 * Not here, as before: a re-post of a held key (Android keeps a snoozed key silent; `cmd notification unsnooze` is denied to
 * the shell: core's SummaryTest.testNotificationNotSnoozedTwice), an alarm-category post (the shell can't set a category), the
 * chat app cancelling a held chat (Android lists it as snoozed until the hold ends).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class SummaryFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final NoticePopup popup = new NoticePopup(new Finger());

    @Test
    public void holdsAChosenAppsPostNotOthers() throws Exception {
        popup.start(ganimede, ganimede.seed().putBoolean("summary", true).putStringSet("summary_apps", Set.of("com.android.shell")));
        int c0 = ganimede.prefs().getInt("summary_count", 0);
        String tag = "sum" + System.currentTimeMillis(); // fresh: Android keeps an earlier snoozed key silent for hours
        Shell.run("cmd notification post -t TitoloRiep " + tag + " uno"); // not Notifications.post: it waits for it listed
        ganimede.awaitPref("summary_count", c0 + 1);
        Shell.until(() -> "still in the active list", () -> !Notifications.listed(tag));
        Notifications.timer(); // Clock is not in summary_apps: shown at once
        popup.expect("CLOCK");
        View w = popup.window();
        assertTrue("the held post is shown", Windows.onMain(() -> !Windows.hasPrefix(w, "TitoloRiep")));
        popup.close();
        // the held key is stored in the prefs file (not only in memory), so a re-post after a restart is recognised
        ganimede.awaitPref("summary_held", "a held key with |" + tag + "|", v -> v != null && v.toString().contains("|" + tag + "|"));
        Notifications.noClock();
    }

    @Test
    public void holdsAChatAfterKeepingItsNotes() throws Exception {
        popup.start(ganimede, ganimede.seed().putBoolean("summary", true).putBoolean("summary_skip_chats", false)
                .putStringSet("summary_apps", Set.of(Notifications.FIXTURE)));
        int c0 = ganimede.prefs().getInt("summary_count", 0);
        // a fresh id: Android keeps a snoozed key silent for hours; snoozing takes the chat app's grant away (issue 083)
        Notifications.fixture("--es shape s --ei id " + (System.currentTimeMillis() / 1000 % 1_000_000));
        ganimede.awaitPref("summary_count", c0 + 1);
        NoticePopup.awaitKept("the held chat", 2, 15_000);
    }
}
