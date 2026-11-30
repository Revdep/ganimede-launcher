package org.ganimede.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * F29, the Ganimede button on the home (was e2e/sections/14-pages.sh "Ganimede button: tap opens its pop-up, drag to the left
 * edge saves fab_left"); which edge it snaps to is core's GesturesTest.TheButtonSnapsToTheNearerEdge, here the real touches.
 * Each check of the shell step, and the assertion that replaced it:
 * <pre>
 * tap opens the button's pop-up                            until “Pulsante Ganimede” is shown in a window over the home
 * an old pop-up shows no old name                          no “Pulsante rapido” in that pop-up
 * starts anchored on the right (fab_left unset)            fab_left absent from the prefs
 * drag to the left edge: fab_left = true                   awaitPref(fab_left, true)
 * the button now sits on the left (x=…)                    until the button's centre is left of the screen's middle
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class FabFlow {
    private static final String BUTTON = "Pulsante Ganimede", STAR = "✳";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();

    @Test
    public void tapOpensItsPopUpAndADragToTheLeftEdgeSavesFabLeft() throws Exception {
        // a pop-up saved by an older build kept its default name: it must read as today's single name
        ganimede.seed().putString("folder:button", "{\"name\":\"Pulsante rapido\",\"apps\":[]}").commit();
        ganimede.launchHome();
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        float[] b = Windows.centreOf(STAR);
        finger.tap(b[0], b[1]);
        View[] popup = new View[1];
        Windows.until(() -> "the tap did not open the button's pop-up", () -> {
            View title = Windows.text(BUTTON);
            popup[0] = title == null ? null : title.getRootView();
            return popup[0] != null && popup[0] != Windows.activityWindow();
        });
        assertTrue("the pop-up still shows its old name “Pulsante rapido”",
                Windows.onMain(() -> Windows.all(popup[0], v -> v instanceof android.widget.TextView
                        && "Pulsante rapido".contentEquals(((android.widget.TextView) v).getText())).isEmpty()));
        Windows.until(() -> "the pop-up never got the focus", popup[0]::hasWindowFocus);
        finger.back();
        Windows.until(() -> "Back did not close the pop-up", () -> !popup[0].isAttachedToWindow());

        assertFalse("fab_left is set already", ganimede.prefs().contains("fab_left"));
        Windows.until(() -> "the home did not get the focus back", Windows::activityFocused);
        finger.swipe(b[0], b[1], 60, b[1], 800);
        ganimede.awaitPref("fab_left", true);
        float half = Windows.onMain(() -> Windows.activityWindow().getWidth() / 2f);
        Windows.until(() -> "the button is not on the left (x=" + Windows.centre(Windows.text(STAR))[0] + ")",
                () -> Windows.text(STAR) != null && Windows.centre(Windows.text(STAR))[0] < half);
    }
}
