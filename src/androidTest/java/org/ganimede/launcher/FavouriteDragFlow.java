package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Reordering the Home's favourites by dragging one (was the step "List mode: drag a favourite to reorder" of
 * e2e/sections/07-list.sh). Each check, and the assertion that replaced it:
 * <pre>
 * the last favourite (Contacts) dragged onto Calendar        aFavouriteDroppedOnTheFirstTakesItsPlace: long-press, move, drop
 *   Contacts dragged above Calendar                            fav stored with Contacts first; its row's top above Calendar's
 *   (a ko) not enough favourites to reorder                    both rows found on the Home before the drag
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public final class FavouriteDragFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void aFavouriteDroppedOnTheFirstTakesItsPlace() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        View home = WidgetPanelKit.awaitHomeFocus();
        View favourites = WidgetPanelKit.capture(R.id.home_favourites);
        Rect calendar = WidgetPanelKit.bounds(WidgetPanelKit.capture(row(CALENDAR)));
        float dp = home.getResources().getDisplayMetrics().density;

        onView(row(CONTACTS)).perform(Hand.gesture("drag Contacts onto Calendar's row", hand -> {
            hand.press();
            hand.awaitMenu(home, R.id.menu_favourite);
            float[] at = hand.at();
            hand.moveTo(at[0], at[1] - 16 * dp, 0); // past the touch slop: the menu closes, the drag starts
            hand.await("the menu closed for the drag", hand.menu(), v -> !v.isAttachedToWindow());
            hand.moveTo(calendar.centerX(), calendar.centerY(), 1_500);
            hand.release();
        }));

        ganimede.awaitPref("fav", "Contacts first", v -> String.valueOf(v).startsWith(CONTACTS + "\n"));
        ViewConditionIdlingResource.await("Contacts' row drawn above Calendar's", favourites, v -> {
            View contacts = WidgetPanelKit.entryIn(v, R.id.favourite_row, CONTACTS), first = WidgetPanelKit.entryIn(v, R.id.favourite_row, CALENDAR);
            return contacts != null && first != null && !v.isLayoutRequested()
                    && WidgetPanelKit.bounds(contacts).top < WidgetPanelKit.bounds(first).top;
        });
    }

    private static org.hamcrest.Matcher<View> row(String key) {
        return WidgetPanelKit.entry(R.id.favourite_row, key);
    }
}
