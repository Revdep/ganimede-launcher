package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;

import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Issue 113, all three steps of e2e/sections/11-gestures.sh, with the same checks. */
@RunWith(AndroidJUnit4.class)
public final class HomeGesturesFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    @Test public void aSwipeDownOnHomeShowsTheShadeAndBackClosesIt() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();

        onView(withId(R.id.home_screen)).perform(swipeDown());
        try {
            boolean opened = device.wait(d -> focus().matches("(?s).*mCurrentFocus[^\\n]*NotificationShade.*"), 5_000);
            assertTrue("swipeDown on home_screen did not focus Android's NotificationShade within 5 s; " + focus(),
                    opened);
        } finally {
            device.pressBack(); // the shade belongs to Android, including its Back
        }
        boolean closed = device.wait(d -> focus().matches(
                "(?s).*mCurrentFocus[^\\n]*org\\.ganimede\\.launcher/[^\\n]*MainActivity.*"), 5_000);
        assertTrue("Back did not return focus to Ganimede within 5 s; " + focus(), closed);
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_screen)).check(matches(isDisplayed()));
    }

    @Test public void aShortSlowPullSpringsBackAndPastAQuarterClosesTheAppMenu() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(WidgetPanelKit.entry(R.id.favourite_row,
                "com.google.android.calendar/com.android.calendar.AllInOneActivity")).perform(longClick());
        View sheet = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        WidgetPanelKit.inFocusedDialog(R.id.menu_rename).check(matches(isDisplayed()));
        View card = (View) sheet.getParent();
        Rect before = WidgetPanelKit.bounds(sheet);

        onView(withId(R.id.menu_sheet_grip)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(pull(.1f));
        ViewConditionIdlingResource.await("a tenth-height slow pull springs back to the original bounds", card,
                v -> v.isAttachedToWindow() && v.hasWindowFocus() && v.getScaleX() == 1 && v.getTranslationY() == 0
                        && before.equals(WidgetPanelKit.bounds(sheet)));
        WidgetPanelKit.inFocusedDialog(R.id.menu_rename).check(matches(isDisplayed()));
        assertEquals("the short pull moved the sheet from its original bounds", before, WidgetPanelKit.bounds(sheet));

        onView(withId(R.id.menu_sheet_grip)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(pull(.4f));
        ViewConditionIdlingResource.await("a slow pull past a quarter closes the sheet", sheet, v -> !v.isAttachedToWindow());
        onView(withId(R.id.menu_rename)).check(doesNotExist());
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        WidgetPanelKit.awaitHomeFocus();
    }

    @Test public void theFirstButtonTapReachesTheTorchAndTheSecondTurnsItOffIfOn() throws Exception {
        assertTrue(ganimede.seed().putString("fab_tap", "torch").commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        Shell.run("logcat -b main -c");
        onView(withId(R.id.ganimede_button)).perform(click());
        String first = torchResult();
        if (first.equals("torch on=true")) {
            Shell.run("logcat -b main -c"); // the next result must come from the second tap
            onView(withId(R.id.ganimede_button)).perform(click());
            assertEquals("the second tap left the torch on", "torch on=false", torchResult());
        }
    }

    /** Slow, as in the shell's 1500 ms pulls: distances come from the real sheet viewport, starting on its grip. */
    private static ViewAction pull(float fraction) {
        return new GeneralSwipeAction(Swipe.SLOW, GeneralLocation.CENTER, grip -> {
            View card = (View) grip.getParent().getParent();
            float[] to = GeneralLocation.CENTER.calculateCoordinates(grip);
            to[1] += card.getHeight() * fraction;
            Rect room = WidgetPanelKit.bounds(card.getRootView());
            assertTrue("the sheet's pull ends outside its window: " + room, room.contains((int) to[0], (int) to[1]));
            return to;
        }, Press.FINGER);
    }

    private static String focus() {
        return Shell.run("dumpsys window").lines().filter(line -> line.contains("mCurrentFocus"))
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    /** No view shows the torch's result: a bounded log read, as in FolderPopupFlow (issue 113, Da decidere). */
    private static String torchResult() {
        String regex = "torch (on=(true|false)|unavailable.*)";
        String log = Shell.run("timeout 10 logcat -b main -m 1 -e '" + regex + "' -s Ganimede:I");
        Matcher result = Pattern.compile(regex).matcher(log);
        assertTrue("the tap left no torch on=true|false or torch unavailable line within 10 s: " + log, result.find());
        return result.group();
    }
}
