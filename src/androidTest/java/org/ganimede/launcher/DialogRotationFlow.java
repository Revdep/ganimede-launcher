package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 108: a dialog left open across a rotation takes the new screen's measures. MainActivity handles the rotation itself,
 * so the Rename dialog stays open; its card must then be as wide as one opened in landscape: 24 dp clear of each side of
 * the room the pop-up gives it, at most 420 dp. The card is the Rename field's parent (Ask.setView), read from the real view.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class DialogRotationFlow {
    private static final String APPS = "\"com.google.android.calendar/com.android.calendar.AllInOneActivity\"";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    @After
    public void restoreRotation() throws Exception {
        device.setOrientationNatural();
        device.unfreezeRotation();
    }

    @Test
    public void renameCardTakesTheLandscapeWidthAfterARotationAndStillCloses() throws Exception {
        assertTrue(ganimede.seed().putString("fav", "f:look").putBoolean("rotate", true) // the Home turns only when the user allows it
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(WidgetPanelKit.nth(R.id.folder_row, R.id.home_screen, 0)).perform(click());
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder pop-up open", popup, v -> v.hasWindowFocus() && v.getScaleX() == 1);
        onView(withId(R.id.folder_edit)).perform(click());
        WidgetPanelKit.tapInSheet(R.id.menu_rename);
        View card = (View) WidgetPanelKit.captureInDialog(R.id.ask_input).getParent();
        ViewConditionIdlingResource.await("the Rename dialog is shown", card, v -> v.hasWindowFocus() && v.getScaleX() == 1);
        ViewConditionIdlingResource.await("the portrait card is laid out", card, v -> room(v) < ((View) v.getParent()).getHeight() && !v.isLayoutRequested());
        assertEquals("portrait: the Rename card is not 24 dp clear of each side, at most 420 dp", expected(card), card.getWidth());

        device.setOrientationLeft(); // the dialog stays open: MainActivity handles the rotation itself
        ViewConditionIdlingResource.await("the screen did not turn landscape with the Rename dialog open", card,
                v -> v.isAttachedToWindow() && room(v) > ((View) v.getParent()).getHeight() && !v.isLayoutRequested() && v.getScaleX() == 1);
        int margin = dp(card, 24);
        assertEquals("landscape: the Rename card kept the portrait width instead of a landscape card's (room " + room(card) + " px)",
                expected(card), card.getWidth());
        View root = (View) card.getParent();
        assertTrue("landscape: the Rename card is not 24 dp inside the room (left " + card.getLeft() + ", right " + card.getRight()
                        + ", room " + root.getPaddingLeft() + ".." + (root.getWidth() - root.getPaddingRight()) + ")",
                card.getLeft() - root.getPaddingLeft() >= margin - 1 && root.getWidth() - root.getPaddingRight() - card.getRight() >= margin - 1);

        onView(withId(R.id.ask_negative)).inRoot(WidgetPanelKit.dialogWith(R.id.ask_input)).perform(click());
        ViewConditionIdlingResource.await("Annulla did not close the Rename dialog after the rotation", card, v -> !v.isAttachedToWindow());
        onView(withId(R.id.ask_input)).check(doesNotExist());
        assertEquals("Annulla changed the folder's name", "Tre",
                new JSONObject(ganimede.prefs().getString("folder:look", "{}")).optString("name"));
    }

    /** The width the pop-up gives its card: its frame less the system bars' padding. */
    private static int room(View card) {
        View root = (View) card.getParent();
        return root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
    }

    /** A card in that room, worked out by hand: 24 dp clear of each side, at most 420 dp. */
    private static int expected(View card) {
        return Math.min(room(card) - dp(card, 48), dp(card, 420));
    }

    private static int dp(View v, float dp) {
        return Math.round(dp * v.getResources().getDisplayMetrics().density);
    }
}
