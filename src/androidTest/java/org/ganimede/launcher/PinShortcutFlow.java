package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.widget.ListView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 235: "Add to home screen" from a browser (Firefox, Chrome) must show Ganimede's choice of where to put the
 * shortcut. Another app in the foreground asks, as a browser does through ShortcutManager.requestPinShortcut, and the
 * system hands the request to the home app's PinActivity.
 */
@RunWith(AndroidJUnit4.class)
public final class PinShortcutFlow {
    // tools/instrument.sh makes another launcher HOME while tests run; a pin request goes to the HOME role holder
    private static final String OTHER_HOME = "com.google.android.apps.nexuslauncher";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @After
    public void giveHomeBack() throws Exception {
        role("add-role-holder android.app.role.HOME " + OTHER_HOME);
    }

    private static void role(String args) throws Exception {
        InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand("cmd role " + args).close();
    }

    @Test
    public void aPageShortcutRequestShowsWhereToPutItAboveThePage() throws Exception {
        assertTrue(ganimede.seed().commit());
        role("add-role-holder android.app.role.HOME " + GanimedeRule.PKG);
        // the Home key, so Android puts the Home in its own HOME task, as on a phone
        Activity home = ganimede.awaitResumed(GanimedeRule.PKG + ".MainActivity", () -> UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressHome());
        WidgetPanelKit.awaitHomeFocus();
        int homeTask = home.getTaskId();
        // a browser page in front asks, as Firefox and Chrome do (the fixture's PinPage)
        Intent page = new Intent().setClassName("org.ganimede.fixture", "org.ganimede.fixture.PinPage").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        Activity pin = ganimede.awaitResumed(GanimedeRule.PKG + ".PinActivity",
                () -> InstrumentationRegistry.getInstrumentation().getTargetContext().startActivity(page));
        // The system asks with NEW_TASK | CLEAR_TASK: sharing the Home's affinity, the choice cleared the HOME task and opened
        // in it, under the page that asked: focused, yet nothing seen (Firefox, Chrome).
        assertNotEquals("the choice opened in the Home's task, under the page that asked", homeTask, pin.getTaskId());
        assertFalse("the request closed the Home (its task was cleared)", home.isDestroyed());
        onView(isAssignableFrom(ListView.class)).inRoot(isDialog()).check(matches(isDisplayed()));
    }
}
