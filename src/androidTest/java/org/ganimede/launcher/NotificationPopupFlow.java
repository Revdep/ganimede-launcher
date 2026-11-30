package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * F24, the notification pop-up's cards (was e2e/sections/13-popup.sh, its first three steps). The order and the groups are
 * core's InboxTest; here the drawing and the touches. Posts come from the shell (package com.android.shell, label "Shell").
 * Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * Two posts from one app are grouped under one header                    twoPostsOfOneAppUnderOneHeader
 *   sees “TitoloDue”; both messages listed                               expect(TitoloDue); TitoloUno in the same pop-up
 *   one SHELL header for two posts                                       “SHELL” once in the pop-up
 * Swiping a card away removes the notification                           swipingACardAwayRemovesIt
 *   sees “TitoloSwipe”                                                   expect(TitoloSwipe)
 *   gone from dumpsys notification                                       until the system no longer lists sw1
 *   card gone from the pop-up                                            until no TitoloSwipe in the pop-up
 * Clear all empties the pop-up and the system list                       clearAllEmptiesThePopUpAndTheSystemList
 *   sees “TitoloY”; both gone from dumpsys notification                  expect(TitoloY); Cancella tutte; until cl1 and cl2 unlisted
 *   the pop-up closed                                                    until the pop-up is gone
 *   sees “Nessuna notifica”                                              expect(Nessuna notifica)
 * </pre>
 * A secret notification can't be posted by the shell (no visibility flag): core's Safe.notice tests cover it, as before.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class NotificationPopupFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final NoticePopup popup = new NoticePopup(finger);

    @Test
    public void twoPostsOfOneAppUnderOneHeader() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.post("TitoloUno", "g1", "uno");
        Notifications.post("TitoloDue", "g2", "due");
        popup.expect("TitoloDue");
        View w = popup.window();
        assertTrue("TitoloUno missing", Windows.onMain(() -> Windows.hasPrefix(w, "TitoloUno")));
        assertEquals("SHELL headers for two posts", 1, (int) Windows.onMain(() -> Windows.texts(w, "SHELL").size()));
        popup.close();
    }

    @Test
    public void swipingACardAwayRemovesIt() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.post("TitoloSwipe", "sw1", "uno");
        popup.expect("TitoloSwipe");
        View w = popup.window();
        float y = Windows.centreAtRest(() -> Windows.texts(w, "TitoloSwipe").get(0))[1];
        // a drag, not a flick: the card moves only on the finger's moves and judges the throw on the last one
        finger.swipe(150, y, 1000, y, 600);
        Shell.until(() -> "still in the system's list after the swipe", () -> !Notifications.listed("sw1"));
        Windows.until(() -> "card still shown", () -> !Windows.hasPrefix(w, "TitoloSwipe"));
        popup.close();
    }

    @Test
    public void clearAllEmptiesThePopUpAndTheSystemList() throws Exception {
        popup.start(ganimede, ganimede.seed());
        Notifications.post("TitoloX", "cl1", "uno");
        Notifications.post("TitoloY", "cl2", "due");
        popup.expect("TitoloY");
        View w = popup.window();
        popup.tap(NoticePopup.CLEAR);
        Shell.until(() -> "notifications left after Clear all", () -> !Notifications.listed("cl1") && !Notifications.listed("cl2"));
        Windows.until(() -> "pop-up still open", () -> !w.isAttachedToWindow());
        popup.expect("Nessuna notifica");
        popup.close();
    }
}
