package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Morph;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 221, Atteso 2: a pop-up's dim is a view of the pop-up's own window (popup_dim), not a drawable on the Home's, so the
 * Home draws nothing while it fades. Open, it has the alpha Morph.dim gives an open pop-up; Back takes it away with the pop-up.
 * The test configuration of rule 25: a folder of three apps on the favourites, "Sfocatura" on at 50, dim 40, blur_home 30,
 * dim_home 20. That the Home window gets no draw per frame is not something Espresso sees: dumpsys gfxinfo, on the phone.
 */
@RunWith(AndroidJUnit4.class)
public final class PopupVeilFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    private static final String WORK = "{\"name\":\"work\",\"where\":\"fav\",\"apps\":[\"" + CALENDAR + "\",\"" + CLOCK + "\",\"" + CONTACTS + "\"]}";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void theDimIsAViewOfThePopUpsWindowAndGoesWithIt() throws Exception {
        assertTrue(ganimede.seed().putString("folder:work", WORK).putString("fav", "f:work\n" + CALENDAR)
                .putBoolean("blur_on", true).putInt("blur", 50).putInt("dim", 40).putInt("blur_home", 30).putInt("dim_home", 20)
                .commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.folder_row)).perform(click());

        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        View dim = WidgetPanelKit.captureInDialog(R.id.popup_dim);
        float open = Morph.dim(1) / 255f;
        ViewConditionIdlingResource.await("the folder pop-up open, its dim all there", dim,
                v -> popup.hasWindowFocus() && v.getAlpha() == open);
        assertEquals("the dim is not in the pop-up's window", popup.getRootView(), dim.getRootView());
        onView(withId(R.id.popup_dim)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).check(matches(isDisplayed()))
                .check((v, missing) -> {
                    if (missing != null) throw missing;
                    assertEquals("the open pop-up's dim alpha", open, v.getAlpha(), 0f);
                });

        pressBack();
        ViewConditionIdlingResource.await("Back closed the pop-up and its dim", dim, v -> !v.isAttachedToWindow());
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.popup_dim)).check(doesNotExist());
    }
}
