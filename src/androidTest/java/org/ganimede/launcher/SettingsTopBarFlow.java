package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

import android.view.View;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * The top bar of the settings pages (back, title, "Annulla"/"Reset" pills): the title stays on one line, so the bar keeps its
 * height and the preview under it keeps its place when "Annulla" appears at the first change (user, 9/12). Italian and French
 * have the longest words. Orchestrator + GanimedeRule: clean data per test; views by id, Espresso sync.
 */
@RunWith(AndroidJUnit4.class)
public final class SettingsTopBarFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test public void italianBarDoesNotGrowWhenUndoAppears() throws Exception { barKeepsItsHeight("it"); }

    @Test public void frenchBarDoesNotGrowWhenUndoAppears() throws Exception { barKeepsItsHeight("fr"); }

    private void barKeepsItsHeight(String lang) throws Exception {
        ButtonEditorKit.seed(ganimede);
        ganimede.prefs().edit().putString("lang", lang).commit();
        ButtonEditorKit.open(ganimede);
        View bar = WidgetPanelKit.capture(R.id.settings_top_bar), preview = WidgetPanelKit.capture(R.id.settings_preview);
        onView(withId(R.id.settings_undo)).check(matches(not(isDisplayed())));
        int barHeight = bar.getHeight(), previewTop = WidgetPanelKit.bounds(preview).top;
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.tap());
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed()));
        View rail = WidgetPanelKit.capture(R.id.button_rail);
        ViewConditionIdlingResource.await("layout finished after the first change", rail,
                v -> v.isLaidOut() && !v.getRootView().isLayoutRequested());
        assertEquals(lang + ": the bar keeps its height when Undo appears", barHeight, bar.getHeight());
        assertEquals(lang + ": the preview keeps its top", previewTop, WidgetPanelKit.bounds(preview).top);
        assertEquals(lang + ": the title is on one line", 1, ((TextView) WidgetPanelKit.capture(R.id.settings_title)).getLineCount());
    }
}
