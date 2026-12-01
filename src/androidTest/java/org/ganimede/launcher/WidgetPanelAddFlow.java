package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withParentIndex;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertNotNull;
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
    public void everyRowOfThePickerShowsThePreviewOfItsWidget() throws Exception {
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").commit();
        home = WidgetPanelKit.launchHome();
        int preview = WidgetPanelKit.idNamed("widget_picker_preview");
        assertTrue("the app has no widget_picker_preview view id", preview != 0);

        onView(withId(R.id.ganimede_button)).perform(click());
        WidgetPanelKit.awaitPanel();
        onView(withId(R.id.widget_panel_add)).perform(click());
        onData(provider(WidgetPanelKit.stopwatchProvider())).inRoot(isDialog()).onChildView(withId(preview)).check((image, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the preview is not an image", image instanceof android.widget.ImageView);
            assertNotNull("the row shows no preview or app icon", ((android.widget.ImageView) image).getDrawable());
            assertTrue("the preview is not drawn", image.getWidth() > 0 && image.getHeight() > 0);
        });
    }

    @Test
    public void aWidgetAddedFromTheSecondPageStaysOnTheSecondPage() throws Exception {
        List<Integer> ids = kit.stopwatches(2);
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").putString("stack", ids.get(0) + "|" + ids.get(1)).commit();
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.ganimede_button)).perform(click());
        View carousel = WidgetPanelKit.awaitPanel().findViewById(R.id.widget_panel_carousel);
        onView(withId(R.id.widget_panel_carousel)).perform(androidx.test.espresso.action.ViewActions.swipeLeft());
        ViewConditionIdlingResource.await("the second page in view", carousel, c -> fillsScreenWidth(WidgetPanelKit.pages(c).get(1)));

        onView(allOf(withId(R.id.widget_panel_add), isDescendantOfA(allOf(withId(R.id.widget_panel_page), withParentIndex(2))))).perform(click());
        onData(provider(WidgetPanelKit.stopwatchProvider())).inRoot(isDialog()).perform(click());

        ViewConditionIdlingResource.await("the added widget in the panel", WidgetPanelKit.capture(R.id.widget_panel_carousel),
                c -> WidgetPanelKit.descendants(c, AppWidgetHostView.class).size() == 3);
        onView(withId(R.id.widget_panel_carousel)).check((c, missing) -> { // Espresso has let the rebuild's posted scroll run
            if (missing != null) throw missing;
            List<View> pages = WidgetPanelKit.pages(c);
            assertEquals("the widget joined the second page", 2, pages.size());
            assertTrue("the panel went back from the second page to " + WidgetPanelKit.bounds(pages.get(1)), fillsScreenWidth(pages.get(1)));
        });
    }

    private static boolean fillsScreenWidth(View page) {
        android.graphics.Rect bounds = WidgetPanelKit.bounds(page);
        return page.isAttachedToWindow() && bounds.left == 0 && bounds.right == page.getRootView().getWidth();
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
