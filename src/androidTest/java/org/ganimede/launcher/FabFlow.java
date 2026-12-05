package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * F29, the Ganimede button on the home (was e2e/sections/14-pages.sh "Ganimede button: tap opens its pop-up, drag to the left
 * edge saves fab_left"); which edge it snaps to is core's GesturesTest.TheButtonSnapsToTheNearerEdge, here the real touches.
 * Each check of the shell step, and the assertion that replaced it:
 * <pre>
 * tap opens the button's pop-up                            folder_title displayed in a dialog, with the current name
 * an old pop-up shows no old name                          no old name among the pop-up's TextViews
 * starts anchored on the right (fab_left unset)            fab_left absent from the prefs
 * drag to the left edge: fab_left = true                   the stored preference is true
 * the button now sits on the left                         bounds read from the button after it snaps to the edge
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public final class FabFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void tapOpensItsPopUpAndADragToTheLeftEdgeSavesFabLeft() {
        // A pop-up saved by an older build kept its default name: it must read as today's single name.
        ganimede.seed().putString("folder:button", "{\"name\":\"Pulsante rapido\",\"apps\":[]}").commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View button = WidgetPanelKit.capture(R.id.ganimede_button);
            View popup = openPopUp(button);
            onView(withId(R.id.folder_title)).check(matches(isDisplayed())).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("Pulsante Ganimede", ((TextView) view).getText().toString());
            });
            onView(withId(R.id.folder_popup)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertFalse("the pop-up still shows its old name", WidgetPanelKit.descendants(view, TextView.class).stream()
                        .anyMatch(text -> "Pulsante rapido".contentEquals(text.getText())));
            });
            pressBack();
            ViewConditionIdlingResource.await("button pop-up closed", popup, v -> !v.isAttachedToWindow());
            onView(withId(R.id.folder_popup)).check(doesNotExist());

            assertFalse("fab_left is set already", ganimede.prefs().contains("fab_left"));
            WidgetPanelKit.awaitHomeFocus();
            onView(withId(R.id.ganimede_button)).perform(dragToLeftEdge());
            ViewConditionIdlingResource.await("button snapped to the left", button, v -> {
                float margin = 16 * v.getResources().getDisplayMetrics().density;
                return ganimede.prefs().getBoolean("fab_left", false) && Math.abs(v.getX() - margin) <= 1;
            });
            onView(withId(R.id.ganimede_button)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertTrue("fab_left was not saved", ganimede.prefs().getBoolean("fab_left", false));
                int[] xy = new int[2];
                view.getLocationOnScreen(xy);
                assertTrue("the button is not on the left", xy[0] + view.getWidth() / 2f < view.getRootView().getWidth() / 2f);
            });
        }
    }

    /** Issue 199 guard: the folders now grow out of their icon; the button's pop-up still grows out of the button itself. */
    @Test
    public void popUpGrowsOutOfTheButton() {
        ganimede.seed().commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View button = WidgetPanelKit.capture(R.id.ganimede_button);
            View popup = openPopUp(button);
            FolderLookFlow.assertGrowsOutOf(WidgetPanelKit.bounds(button), "the Ganimede button");
            pressBack();
            ViewConditionIdlingResource.await("button pop-up closed", popup, v -> !v.isAttachedToWindow());
        }
    }

    /** Taps the button once it is laid out; the pop-up, once open at full size. */
    private static View openPopUp(View button) {
        ViewConditionIdlingResource.await("button laid out", button, v -> v.isLaidOut() && v.getWidth() > 0);
        onView(withId(R.id.ganimede_button)).perform(click());
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("button pop-up open", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getAlpha() == 1);
        return popup;
    }

    private static ViewAction dragToLeftEdge() {
        return new GeneralSwipeAction(Swipe.SLOW, GeneralLocation.CENTER, view -> {
            float[] from = GeneralLocation.CENTER.calculateCoordinates(view);
            View parent = (View) view.getParent();
            int[] xy = new int[2];
            parent.getLocationOnScreen(xy);
            return new float[]{xy[0] + view.getWidth() / 2f, from[1]};
        }, Press.FINGER);
    }
}
