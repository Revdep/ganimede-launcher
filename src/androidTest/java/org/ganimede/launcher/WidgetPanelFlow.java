package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeLeft;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParentIndex;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Process;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.ganimede.launcher.core.Gestures;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Step 3: the fixed-page widget panel, its two entry points, exclusions and display-only spill. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetPanelFlow {
    private static final String FIXTURE = "org.ganimede.fixture";
    private static final String LISTENER = GanimedeRule.PKG + "/" + GanimedeRule.PKG + ".NotifService";
    // Espresso's swipeLeft starts at 90%, inside the alphabet column this flow must deliberately avoid.
    private static final ViewAction SWIPE_LEFT_FROM_EMPTY_HOME = new GeneralSwipeAction(
            Swipe.FAST, GeneralLocation.CENTER, GeneralLocation.CENTER_LEFT, Press.FINGER);

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    private final List<Integer> allocated = new ArrayList<>();
    private AppWidgetHost widgetHost;
    private ActivityScenario<Activity> home;

    @After
    public void restoreDeviceAndWidgets() throws Exception {
        if (home != null) home.close();
        Shell.run("am broadcast -n " + FIXTURE + "/.Post --ei id 71 --ez cancel true");
        Shell.run("cmd notification disallow_listener " + LISTENER);
        Shell.run("settings put system font_scale 1.0");
        device.setOrientationNatural();
        device.unfreezeRotation();
        if (widgetHost != null) for (int id : allocated) widgetHost.deleteAppWidgetId(id);
    }

    @Test
    public void emptyHomeSwipeOpensACompletePanelAndTheHomeHasNoWidgetStrip() throws Exception {
        List<Integer> ids = realStopwatchWidgets(1);
        ganimede.seed().putString("fav", "").putString("stack", saved(ids)).commit();
        launchHome();

        onView(withId(R.id.home_screen)).check((home, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the old widget strip is still attached to the Home", descendants(home, AppWidgetHostView.class).isEmpty());
        });

        openFromEmptyHome();
        checkPanelGeometry();
        checkEveryPageHasFixedChrome();
        checkWidgetsAreWhole(ids.size());
    }

    @Test
    public void alphabetColumnDoesNotOpenThePanel() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        launchHome();

        onView(withId(R.id.home_alphabet)).perform(swipeLeftInAlphabetColumn());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    @Test
    public void notificationRowDoesNotOpenThePanelRightHanded() throws Exception {
        notificationRowDoesNotOpenPanel(false);
    }

    @Test
    public void notificationRowDoesNotOpenThePanelLeftHanded() throws Exception {
        notificationRowDoesNotOpenPanel(true);
    }

    @Test
    public void widgetsActionOnTheGanimedeButtonOpensThePanel() throws Exception {
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").commit();
        launchHome();

        onView(withId(R.id.ganimede_button)).perform(click());
        awaitPanel();
        checkPanelGeometry();
    }

    @Test
    public void secondPageIsFullWidthAndARightSwipeOnTheFirstPageCloses() throws Exception {
        List<Integer> ids = realStopwatchWidgets(2);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + "|" + ids.get(1)).commit();
        launchHome();

        View panel = openFromEmptyHome();
        checkEveryPageHasFixedChrome();
        View second = page(1, 2);
        onView(withId(R.id.widget_panel_carousel)).perform(swipeLeft());
        ViewConditionIdlingResource.await("second widget page snap", second, WidgetPanelFlow::fillsScreenWidth);
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            assertTrue("page 2 is not full-width at the left edge", fillsScreenWidth(second));
        });

        pressBack();
        awaitDetached(panel);
        panel = openFromEmptyHome();
        onView(withId(R.id.widget_panel_carousel)).perform(swipeRight());
        awaitDetached(panel);
    }

    @Test
    public void rotationAndLargerFontSpillWholeWidgetsWithoutChangingTheSavedStack() throws Exception {
        List<Integer> ids = realStopwatchWidgets(8);
        String stack = saved(ids);
        ganimede.seed().putString("fav", "").putString("stack", stack).putBoolean("rotate", true).commit(); // the Home stays portrait unless the user allows rotation
        launchHome();

        View panel = openFromEmptyHome();
        checkWidgetsAreWhole(ids.size());
        Map<Integer, Integer> portraitPages = widgetPages();
        assertEquals("the stored stack changed while first shown", stack, ganimede.prefs().getString("stack", null));
        pressBack();
        awaitDetached(panel);

        Shell.run("settings put system font_scale 1.3");
        device.setOrientationLeft();
        panel = openFromEmptyHome();
        checkWidgetsAreWhole(ids.size());
        assertNotEquals("the smaller display did not spill any widget to a later display page",
                portraitPages, widgetPages());
        assertEquals("rotation or font scale rewrote stack", stack, ganimede.prefs().getString("stack", null));
        pressBack();
        awaitDetached(panel);

        Shell.run("settings put system font_scale 1.0");
        device.setOrientationNatural();
        panel = openFromEmptyHome();
        checkWidgetsAreWhole(ids.size());
        assertEquals("widgets did not return to their original display pages", portraitPages, widgetPages());
        assertEquals("returning to the original configuration rewrote stack", stack, ganimede.prefs().getString("stack", null));
    }

    @Test
    public void gearOpensLookWithoutColumnsAndColourAndOpacityRestyleThePanelAndAreSaved() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        launchHome();
        openFromEmptyHome();
        View carousel = capture(R.id.widget_panel_carousel); // the pop-up is its own window: Espresso's default root moves to it

        onView(withId(R.id.widget_panel_settings)).perform(click());
        onView(withId(R.id.widget_panel_look)).check((look, missing) -> {
            if (missing != null) throw missing;
            assertEquals("only the opacity slider: no columns", 1, descendantsWithId(look, R.id.settings_slider).size());
        });
        onView(tile(0)).check((first, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the first tile (Automatic) is not the chosen one", lastLabel(first).startsWith("\u2713"));
        });
        int before = pageBackground(carousel);

        onView(tile(1)).perform(click());
        int picked = ganimede.prefs().getInt("panel_bg", 0);
        assertNotEquals("the colour was not saved", 0, picked >>> 24);
        assertEquals("the panel did not take the colour", picked & 0xFFFFFF, pageBackground(carousel) & 0xFFFFFF);
        assertNotEquals(before & 0xFFFFFF, pageBackground(carousel) & 0xFFFFFF);

        onView(allOf(withId(R.id.settings_slider), isDescendantOfA(withId(R.id.widget_panel_look))))
                .perform(new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER_RIGHT, GeneralLocation.CENTER_LEFT, Press.FINGER));
        int alpha = ganimede.prefs().getInt("panel_alpha", -1);
        assertTrue("the opacity was not saved lower: " + alpha, alpha >= 0 && alpha < 90);
        assertEquals("the panel did not take the opacity", Math.round(alpha * 2.55f), pageBackground(carousel) >>> 24);
    }

    private static org.hamcrest.Matcher<View> tile(int index) {
        return allOf(withId(R.id.settings_tile), withParentIndex(index), isDescendantOfA(withId(R.id.widget_panel_look)));
    }

    private static String lastLabel(View tile) {
        ViewGroup group = (ViewGroup) tile;
        return ((TextView) group.getChildAt(group.getChildCount() - 1)).getText().toString();
    }

    private static int pageBackground(View carousel) {
        int[] color = new int[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                color[0] = ((GradientDrawable) pages(carousel).get(0).getBackground()).getColor().getDefaultColor());
        return color[0];
    }

    private void notificationRowDoesNotOpenPanel(boolean leftHanded) throws Exception {
        String favourite = FIXTURE + "/" + FIXTURE + ".Open";
        ganimede.seed().putString("fav", favourite).putBoolean("notif_preview", true)
                .putBoolean("left_handed", leftHanded).commit();
        Shell.run("cmd notification allow_listener " + LISTENER);
        Shell.run("am broadcast -n " + FIXTURE + "/.Post --ei id 71 --es shape s");
        launchHome();

        View home = capture(R.id.home_screen);
        ViewConditionIdlingResource.await("fixture notification row", home,
                view -> view.findViewById(R.id.home_notice_row) != null);
        onView(withId(R.id.home_notice_row)).perform(swipeLeftOnTheRowText());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    /** The alphabet view spans the screen; its letters sit in the zone the app computes from Gestures.ALPHABET_ZONE_DP (right-handed here). */
    private static ViewAction swipeLeftInAlphabetColumn() {
        float zone = Gestures.ALPHABET_ZONE_DP;
        return new GeneralSwipeAction(Swipe.FAST,
                view -> { int[] at = new int[2]; view.getLocationOnScreen(at);
                    return new float[]{at[0] + view.getWidth() - zone / 2 * view.getResources().getDisplayMetrics().density, at[1] + view.getHeight() / 2f}; },
                view -> { int[] at = new int[2]; view.getLocationOnScreen(at);
                    return new float[]{at[0] + view.getWidth() / 2f, at[1] + view.getHeight() / 2f}; },
                Press.FINGER);
    }

    /** Along the upper part of the row, above its voice/reply controls, which take their own touches. */
    private static ViewAction swipeLeftOnTheRowText() {
        return new GeneralSwipeAction(Swipe.FAST,
                view -> { int[] at = new int[2]; view.getLocationOnScreen(at);
                    return new float[]{at[0] + view.getWidth() * 0.9f, at[1] + view.getHeight() * 0.2f}; },
                view -> { int[] at = new int[2]; view.getLocationOnScreen(at);
                    return new float[]{at[0] + view.getWidth() * 0.1f, at[1] + view.getHeight() * 0.2f}; },
                Press.FINGER);
    }

    private View openFromEmptyHome() {
        onView(withId(R.id.home_screen)).perform(SWIPE_LEFT_FROM_EMPTY_HOME);
        return awaitPanel();
    }

    private void launchHome() {
        Intent intent = new Intent(Intent.ACTION_MAIN).setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".MainActivity");
        home = ActivityScenario.launch(intent);
    }

    private static View awaitPanel() {
        View[] shown = new View[1];
        onView(withId(R.id.widget_panel)).inRoot(isDialog()).check((view, missing) -> { // Espresso waits for the dialog's window to exist
            if (missing != null) throw missing;
            shown[0] = view;
        });
        View panel = shown[0];
        ViewConditionIdlingResource.await("widget panel opening", panel, WidgetPanelFlow::atRightEdge);
        onView(withId(R.id.widget_panel)).check(matches(isDisplayed()));
        return panel;
    }

    private static void awaitDetached(View panel) {
        ViewConditionIdlingResource.await("widget panel closing", panel, view -> !view.isAttachedToWindow());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    private static void checkPanelGeometry() {
        onView(withId(R.id.widget_panel)).check((panel, missing) -> {
            if (missing != null) throw missing;
            Rect bounds = bounds(panel);
            View root = panel.getRootView();
            WindowInsets insets = root.getRootWindowInsets();
            assertEquals("panel right edge", root.getWidth(), bounds.right);
            assertEquals("panel below status bar", insets.getInsets(WindowInsets.Type.statusBars()).top, bounds.top);
            assertEquals("panel above navigation bar",
                    root.getHeight() - insets.getInsets(WindowInsets.Type.navigationBars()).bottom, bounds.bottom);
        });
    }

    private static void checkEveryPageHasFixedChrome() {
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            assertEveryPageHasFixedChrome(carousel);
        });
    }

    private static void assertEveryPageHasFixedChrome(View carousel) {
        assertTrue("the carousel is not horizontal", carousel instanceof HorizontalScrollView);
        View dismissPage = carousel.findViewById(R.id.widget_panel_dismiss_page);
        assertNotNull("the transparent page 0", dismissPage);
        assertTrue("page 0 draws an opaque background",
                dismissPage.getBackground() == null || dismissPage.getBackground().getAlpha() == 0);
        assertEquals("page 0 is one screen wide", carousel.getRootView().getWidth(), dismissPage.getWidth());
        List<View> pages = pages(carousel);
        assertFalse("the panel has no widget page", pages.isEmpty());
        for (int page = 0; page < pages.size(); page++) {
            View root = pages.get(page);
            View header = root.findViewById(R.id.widget_panel_header);
            View content = root.findViewById(R.id.widget_panel_content);
            View bar = root.findViewById(R.id.widget_panel_bar);
            ViewGroup dots = root.findViewById(R.id.widget_panel_dots);
            View add = root.findViewById(R.id.widget_panel_add);
            View settings = root.findViewById(R.id.widget_panel_settings);
            assertNotNull("page " + (page + 1) + " header", header);
            assertNotNull("page " + (page + 1) + " fixed content", content);
            assertNotNull("page " + (page + 1) + " bar", bar);
            assertNotNull("page " + (page + 1) + " dots", dots);
            assertNotNull("page " + (page + 1) + " plus", add);
            assertNotNull("page " + (page + 1) + " settings", settings);
            assertTrue("page " + (page + 1) + " plus is not a button", add.isClickable());
            assertTrue("page " + (page + 1) + " settings is not a button", settings.isClickable());
            assertFalse("page " + (page + 1) + " scrolls vertically", content.canScrollVertically(-1) || content.canScrollVertically(1));
            Rect pageBounds = bounds(root), headerBounds = bounds(header), contentBounds = bounds(content), barBounds = bounds(bar);
            assertEquals("page " + (page + 1) + " header is not at the top", pageBounds.top, headerBounds.top);
            assertEquals("page " + (page + 1) + " bar is not at the bottom", pageBounds.bottom, barBounds.bottom);
            assertTrue("page " + (page + 1) + " content overlaps its fixed chrome",
                    headerBounds.bottom <= contentBounds.top && contentBounds.bottom <= barBounds.top);
            assertEquals("one dot per page", pages.size(), dots.getChildCount());
            int selected = 0;
            for (int i = 0; i < dots.getChildCount(); i++) {
                assertEquals("dot id", R.id.widget_panel_dot, dots.getChildAt(i).getId());
                if (dots.getChildAt(i).isSelected()) selected++;
            }
            assertEquals("one active dot on page " + (page + 1), 1, selected);
        }
        TextView title = pages.get(0).findViewById(R.id.widget_panel_title);
        assertNotNull("page 1 title", title);
        assertEquals("page 1 title", "Widget", title.getText().toString());
    }

    private static void checkWidgetsAreWhole(int expected) {
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            assertWidgetsAreWhole(carousel, expected);
        });
    }

    private static void assertWidgetsAreWhole(View carousel, int expected) {
        int found = 0;
        for (View page : pages(carousel)) {
            ViewGroup content = page.findViewById(R.id.widget_panel_content);
            assertNotNull("page content", content);
            for (AppWidgetHostView widget : descendants(page, AppWidgetHostView.class)) {
                found++;
                assertEquals("widget view id", R.id.widget_panel_widget, widget.getId());
                Rect r = new Rect();
                widget.getDrawingRect(r);
                content.offsetDescendantRectToMyCoords(widget, r);
                assertTrue("widget " + widget.getAppWidgetId() + " has no size", r.width() > 0 && r.height() > 0);
                assertTrue("widget " + widget.getAppWidgetId() + " is cut by its page: " + r,
                        r.left >= 0 && r.top >= 0 && r.right <= content.getWidth() && r.bottom <= content.getHeight());
            }
        }
        assertEquals("widgets in the panel", expected, found);
    }

    private static Map<Integer, Integer> widgetPages() {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            List<View> pages = pages(carousel);
            for (int page = 0; page < pages.size(); page++)
                for (AppWidgetHostView widget : descendants(pages.get(page), AppWidgetHostView.class))
                    result.put(widget.getAppWidgetId(), page);
        });
        return result;
    }

    private static View page(int index, int expectedPages) {
        View[] result = new View[1];
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            List<View> pages = pages(carousel);
            assertEquals("saved pages", expectedPages, pages.size());
            result[0] = pages.get(index);
        });
        return result[0];
    }

    private List<Integer> realStopwatchWidgets(int count) {
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        AppWidgetProviderInfo stopwatch = null;
        for (AppWidgetProviderInfo info : manager.getInstalledProvidersForProfile(Process.myUserHandle())) {
            String label = String.valueOf(info.loadLabel(app.getPackageManager())).toLowerCase(Locale.ROOT);
            if (info.provider.getPackageName().equals("com.google.android.deskclock") && label.contains("stopwatch")) {
                stopwatch = info;
                break;
            }
        }
        assertNotNull("the Pixel Clock Stopwatch widget fixture is not installed", stopwatch);
        widgetHost = new AppWidgetHost(app, 1024);
        for (int i = 0; i < count; i++) {
            int id = widgetHost.allocateAppWidgetId();
            assertTrue("the real Stopwatch widget could not be bound",
                    manager.bindAppWidgetIdIfAllowed(id, stopwatch.getProfile(), stopwatch.provider, null));
            allocated.add(id);
        }
        return List.copyOf(allocated);
    }

    private static String saved(List<Integer> ids) {
        List<String> stored = new ArrayList<>();
        for (int id : ids) stored.add(String.valueOf(id));
        return String.join(",", stored);
    }

    private static View capture(int id) {
        View[] result = new View[1];
        onView(withId(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            result[0] = view;
        });
        return result[0];
    }

    private static List<View> pages(View carousel) {
        return descendantsWithId(carousel, R.id.widget_panel_page);
    }

    private static List<View> descendantsWithId(View root, int id) {
        List<View> result = new ArrayList<>();
        visit(root, view -> { if (view.getId() == id) result.add(view); });
        return result;
    }

    private static <T extends View> List<T> descendants(View root, Class<T> type) {
        List<T> result = new ArrayList<>();
        visit(root, view -> { if (type.isInstance(view)) result.add(type.cast(view)); });
        return result;
    }

    private static void visit(View view, java.util.function.Consumer<View> visitor) {
        visitor.accept(view);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) visit(group.getChildAt(i), visitor);
    }

    private static boolean atRightEdge(View panel) {
        Rect bounds = bounds(panel);
        return panel.isAttachedToWindow() && bounds.left < bounds.right && bounds.right == panel.getRootView().getWidth();
    }

    private static boolean fillsScreenWidth(View page) {
        Rect bounds = bounds(page);
        return page.isAttachedToWindow() && bounds.left == 0 && bounds.right == page.getRootView().getWidth();
    }

    private static Rect bounds(View view) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + view.getWidth(), xy[1] + view.getHeight());
    }
}
