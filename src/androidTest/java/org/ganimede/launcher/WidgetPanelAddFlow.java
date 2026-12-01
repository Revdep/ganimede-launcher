package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** Was e2e/sections/15-widgets.sh: the panel's + opens the picker, a pick lands on the page and in stack, closing detaches it. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetPanelAddFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private ActivityScenario<Activity> home;

    @After
    public void closeHome() {
        if (home != null) home.close();
        kit.close();
    }

    @Test
    public void thePlusPicksAWidgetOntoThePageAndTheStackAndClosingDetachesIt() throws Exception {
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.ganimede_button)).perform(click());
        View panel = WidgetPanelKit.capture(R.id.widget_panel);
        ViewConditionIdlingResource.await("widget panel opening", panel, View::isAttachedToWindow);
        assertTrue("an empty panel already has a widget", hostViews(root()).isEmpty());

        onView(withId(R.id.widget_panel_add)).perform(click());
        onData(provider(WidgetPanelKit.stopwatchProvider())).inRoot(isDialog()).perform(click());

        View root = root();
        ViewConditionIdlingResource.await("the picked widget on the panel page", root, v -> !hostViews(v).isEmpty());
        List<AppWidgetHostView> shown = hostViews(root());
        assertEquals("one widget on the panel", 1, shown.size());
        assertEquals("it is the panel's widget view", R.id.widget_panel_widget, shown.get(0).getId());
        String stack = ganimede.prefs().getString("stack", "");
        assertEquals("stack holds exactly that widget", String.valueOf(shown.get(0).getAppWidgetId()), stack.replaceFirst(":\\d+$", ""));

        pressBack();
        ViewConditionIdlingResource.await("widget panel closing", panel, v -> !v.isAttachedToWindow());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        assertTrue("a widget host view stays on the Home after the panel closed", hostViews(root()).isEmpty());
        assertFalse("closing the panel emptied stack", ganimede.prefs().getString("stack", "").isEmpty());
    }

    /** The picker's row for that provider: the adapter's own item, not the text it is drawn with. */
    private static Matcher<Object> provider(AppWidgetProviderInfo wanted) {
        return new TypeSafeMatcher<>() {
            @Override protected boolean matchesSafely(Object item) {
                return item instanceof AppWidgetProviderInfo info && info.provider.equals(wanted.provider);
            }
            @Override public void describeTo(Description d) { d.appendText("a picker row for " + wanted.provider.flattenToShortString()); }
        };
    }

    @Test
    public void aWidgetThatDoesNotFitTheRealPageGoesToANewSavedPage() throws Exception {
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").commit();
        home = WidgetPanelKit.launchHome();
        int room = WidgetPanelKit.pageRoomDp();
        home.close();
        int first = kit.stopwatches(1).get(0);
        String stack = first + ":" + (room - 100); // 100 dp left on the page: the 110 dp Stopwatch does not fit
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").putString("stack", stack).commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.ganimede_button)).perform(click());
        WidgetPanelKit.awaitPanel();
        onView(withId(R.id.widget_panel_add)).perform(click());
        onData(provider(WidgetPanelKit.stopwatchProvider())).inRoot(isDialog()).perform(click());

        ViewConditionIdlingResource.await("the picked widget saved", WidgetPanelKit.capture(R.id.widget_panel_carousel),
                v -> ganimede.prefs().getString("stack", "").contains("|"));
        String saved = ganimede.prefs().getString("stack", "");
        assertTrue("the new widget must start a page of its own, got " + saved, saved.matches(first + ":" + (room - 100) + "\\|\\d+"));
    }

    private static View root() {
        View[] result = new View[1];
        onView(isRoot()).check((view, missing) -> {
            if (missing != null) throw missing;
            result[0] = view;
        });
        return result[0];
    }

    private static List<AppWidgetHostView> hostViews(View root) {
        List<AppWidgetHostView> out = new ArrayList<>();
        if (root instanceof AppWidgetHostView w) out.add(w);
        if (root instanceof ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) out.addAll(hostViews(g.getChildAt(i)));
        return out;
    }
}
