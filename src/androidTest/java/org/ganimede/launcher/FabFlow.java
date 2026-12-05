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

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * F29, the Ganimede button on the home (was e2e/sections/14-pages.sh "Ganimede button: tap opens its pop-up, drag to the left
 * edge saves fab_left"). Here only the real tap; the drag to the left edge is core's
 * ButtonPlaceTest.testADropAtTheLeftEdgeSavesFabLeftAndAnchorsSixteenDpFromIt and GesturesTest.testTheButtonSnapsToTheNearerEdge
 * (rule 27: the slow drag tripped the button's long press).
 * <pre>
 * tap opens the button's pop-up                            folder_title displayed in a dialog, with the current name
 * an old pop-up shows no old name                          no old name among the pop-up's TextViews
 * back closes it                                           folder_popup detached and gone
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public final class FabFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void tapOpensItsPopUpWithTodaysName() {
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
                assertFalse("the pop-up still shows its old name", hasOldName(view));
            });
            pressBack();
            ViewConditionIdlingResource.await("button pop-up closed", popup, v -> !v.isAttachedToWindow());
            onView(withId(R.id.folder_popup)).check(doesNotExist());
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

    private static boolean hasOldName(View view) {
        if (view instanceof TextView text && "Pulsante rapido".contentEquals(text.getText())) return true;
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++)
                if (hasOldName(group.getChildAt(i))) return true;
        return false;
    }
}
