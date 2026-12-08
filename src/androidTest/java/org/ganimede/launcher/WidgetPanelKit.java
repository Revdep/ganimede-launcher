package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withTagKey;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.FrameMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.view.Window;
import android.view.WindowInsets;

import androidx.test.espresso.ViewInteraction;
import androidx.test.core.app.ActivityScenario;
import androidx.lifecycle.Lifecycle;
import androidx.test.espresso.DataInteraction;
import androidx.test.espresso.IdlingPolicies;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.UiController;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.espresso.action.Tap;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitor;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** What the widget panel flows share: real Clock Stopwatch widgets, the Home, opening the panel, view lookups. */
final class WidgetPanelKit implements AutoCloseable {
    /** A left swipe from the middle of the Home, clear of the alphabet column. */
    static final ViewAction SWIPE_LEFT_FROM_EMPTY_HOME = new GeneralSwipeAction(
            Swipe.FAST, GeneralLocation.CENTER, GeneralLocation.CENTER_LEFT, Press.FINGER);

    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final List<Integer> allocated = new ArrayList<>();
    private AppWidgetHost host;

    /** Binds {@code count} more real Stopwatch widgets of the Pixel Clock and returns all the ids bound so far. */
    List<Integer> stopwatches(int count) {
        return bind(stopwatchProvider(), count);
    }

    /** The same real host/bind lifecycle for another installed provider, including the e2e fixture. */
    List<Integer> bind(AppWidgetProviderInfo provider, int count) {
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        if (host == null) host = new AppWidgetHost(app, 1024);
        for (int i = 0; i < count; i++) {
            int id = host.allocateAppWidgetId();
            assertTrue("the real widget could not be bound: " + provider.provider,
                    manager.bindAppWidgetIdIfAllowed(id, provider.getProfile(), provider.provider, null));
            allocated.add(id);
        }
        return List.copyOf(allocated);
    }

    static AppWidgetProviderInfo stopwatchProvider() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (AppWidgetProviderInfo info : AppWidgetManager.getInstance(app).getInstalledProvidersForProfile(Process.myUserHandle())) {
            String label = String.valueOf(info.loadLabel(app.getPackageManager())).toLowerCase(Locale.ROOT);
            if (info.provider.getPackageName().equals("com.google.android.deskclock") && label.contains("stopwatch")) return info;
        }
        throw new AssertionError("the Pixel Clock Stopwatch widget fixture is not installed");
    }

    static AppWidgetProviderInfo fixtureProvider(String name) {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.ComponentName component = new android.content.ComponentName(
                "org.ganimede.fixture", "org.ganimede.fixture." + name);
        for (AppWidgetProviderInfo info : AppWidgetManager.getInstance(app).getInstalledProvidersForProfile(Process.myUserHandle()))
            if (component.equals(info.provider)) return info;
        throw new AssertionError("install the e2e fixture APK containing " + name);
    }

    @Override public void close() {
        if (host != null) for (int id : allocated) host.deleteAppWidgetId(id);
    }

    /** The Home focused and rebuilt from loaded apps: a folder favourite alone can appear before loading finishes. */
    static ActivityScenario<Activity> launchHome() {
        ActivityScenario<Activity> scenario = ActivityScenario.launch(new Intent(Intent.ACTION_MAIN)
                .setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".MainActivity"));
        awaitHomeFocus();
        ViewConditionIdlingResource.await("the Home read its app list", capture(R.id.app_list), v -> {
            ListAdapter adapter = ((ListView) v).getAdapter();
            for (int i = 0; i < adapter.getCount(); i++)
                if (adapter.getItem(i) instanceof Apps.Item) return true;
            return false;
        });
        return scenario;
    }

    /** Leaves a settings category via Back, then the settings home, with Home already underneath. */
    static void backFromSettingsPage(ActivityScenario<Activity> scenario) {
        Activity[] owner = new Activity[1];
        scenario.onActivity(activity -> owner[0] = activity);
        pressBack();
        onView(withId(R.id.settings_customize)).check(matches(withEffectiveVisibility(VISIBLE)));
        pressBack();
        releaseDestroyedScenario(scenario, owner[0]);
        awaitHomeFocus();
    }

    /** Fixture teardown before a fresh launch, without ActivityScenario's temporary EmptyActivity. */
    static void destroyForRelaunch(ActivityScenario<Activity> scenario) {
        if (scenario.getState() == Lifecycle.State.DESTROYED) { scenario.close(); return; }
        Activity[] owner = new Activity[1];
        scenario.onActivity(activity -> {
            owner[0] = activity;
            activity.finish();
        });
        releaseDestroyedScenario(scenario, owner[0]);
    }

    private static void releaseDestroyedScenario(ActivityScenario<Activity> scenario, Activity owner) {
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        ViewConditionIdlingResource.await("activity destroyed and window detached", owner.getWindow().getDecorView(),
                v -> monitor.getLifecycleStageOf(owner) == Stage.DESTROYED && !v.isAttachedToWindow());
        org.junit.Assert.assertEquals("closing the handle must not finish a live activity",
                Lifecycle.State.DESTROYED, scenario.getState());
        scenario.close(); // Already DESTROYED: removes the observer without launching EmptyActivity.
    }

    /** The panel has opened: its dialog exists and its right edge is the screen's. */
    static View awaitPanel() {
        View[] shown = new View[1];
        onView(withId(R.id.widget_panel)).inRoot(allOf(isDialog(), withDecorView(hasDescendant(withId(R.id.widget_panel))))).check((view, missing) -> { // Espresso waits for the dialog's window to exist
            if (missing != null) throw missing;
            shown[0] = view;
        });
        ViewConditionIdlingResource.await("widget panel opening", shown[0], WidgetPanelKit::atRightEdge);
        onView(withId(R.id.widget_panel)).check(matches(isDisplayed()));
        return shown[0];
    }

    static View openFromEmptyHome() {
        awaitHomeFocus();
        onView(withId(R.id.home_screen)).perform(SWIPE_LEFT_FROM_EMPTY_HOME);
        return awaitPanel();
    }

    /** The Home the test launched, resumed or not yet. */
    static Activity homeActivity() {
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        Activity[] owner = new Activity[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Stage stage : List.of(Stage.RESUMED, Stage.STARTED, Stage.PAUSED, Stage.STOPPED)) {
                for (Activity activity : monitor.getActivitiesInStage(stage))
                    if (activity.getComponentName().getClassName().equals(GanimedeRule.PKG + ".MainActivity")) {
                        owner[0] = activity;
                        return;
                    }
            }
        });
        assertNotNull("Home was launched", owner[0]);
        return owner[0];
    }

    static View awaitHomeFocus() {
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        Activity home = homeActivity();
        View window = home.getWindow().getDecorView();
        ViewConditionIdlingResource.await("Home resumed with window focus", window,
                v -> v.hasWindowFocus() && monitor.getLifecycleStageOf(home) == Stage.RESUMED);
        awaitFrameOnScreen(home.getWindow());
        View[] found = new View[1];
        onView(withId(R.id.home_screen)).inRoot(withDecorView(is(window)))
                .check((view, missing) -> { if (missing != null) throw missing; found[0] = view; });
        return found[0];
    }

    /**
     * Redraws the window and waits until it reports a frame drawn after the wait began (issue 232): focus and RESUMED come
     * before the window's first frame is on screen, and a touch in between goes to Android's input sink (NO_INPUT_CHANNEL).
     */
    private static void awaitFrameOnScreen(Window window) {
        long began = System.nanoTime(); // FrameMetrics' timestamps are System.nanoTime()'s
        AtomicBoolean drawn = new AtomicBoolean();
        // Redraws every frame, not once: a single invalidate can take a vsync from before the wait or be dropped, and a still Home draws nothing else.
        Choreographer.FrameCallback redraw = new Choreographer.FrameCallback() {
            @Override public void doFrame(long vsync) {
                if (drawn.get()) return;
                window.getDecorView().invalidate();
                Choreographer.getInstance().postFrameCallback(this);
            }
        };
        GanimedeRule.change("a frame of the Home drawn after the wait began on screen", drawn::get, wake -> {
            Window.OnFrameMetricsAvailableListener shown = (w, frame, dropped) -> {
                if (frame.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) >= began) { drawn.set(true); wake.run(); }
            };
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                    () -> window.addOnFrameMetricsAvailableListener(shown, new Handler(Looper.getMainLooper())));
            return () -> InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                window.removeOnFrameMetricsAvailableListener(shown);
                Choreographer.getInstance().removeFrameCallback(redraw);
            });
        }, () -> InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> Choreographer.getInstance().postFrameCallback(redraw)));
    }

    static boolean atRightEdge(View panel) {
        Rect bounds = bounds(panel);
        return panel.isAttachedToWindow() && bounds.left < bounds.right && bounds.right == panel.getRootView().getWidth();
    }

    /** The panel's frame in the design mock (design/genera-widget.py:47-48): 64 dp from the top, at least 54 dp above the bottom. */
    static final int PANEL_TOP_DP = 64, PANEL_BOTTOM_GAP_DP = 54;

    /** The room a page gives its widgets, in dp, from the window the Home is in: the panel's frame minus header and bottom bar. */
    static int pageRoomDp() {
        int[] px = new int[1];
        float[] density = new float[1];
        onView(withId(R.id.home_screen)).check((home, missing) -> {
            if (missing != null) throw missing;
            View root = home.getRootView();
            WindowInsets insets = root.getRootWindowInsets();
            density[0] = home.getResources().getDisplayMetrics().density;
            px[0] = root.getHeight() - Math.max(Math.round(PANEL_TOP_DP * density[0]), insets.getInsets(WindowInsets.Type.statusBars()).top)
                    - Math.max(Math.round(PANEL_BOTTOM_GAP_DP * density[0]), insets.getInsets(WindowInsets.Type.navigationBars()).bottom);
        });
        return (int) (px[0] / density[0]) - WidgetPanel.HEADER_DP - WidgetPanel.BAR_DP;
    }

    /** An opaque panel colour opposite to the theme's: glyphs must follow the panel's own text colour, not the theme's. */
    static int panelColourOppositeToTheTheme() {
        int night = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES ? 0xFFFFFFFF : 0xFF000000;
    }

    /** Moves the finger from the view's centre by (dx, dy) pixels, slowly, and lifts it there (a handle pulled). */
    static ViewAction dragBy(float dx, float dy) {
        androidx.test.espresso.action.CoordinatesProvider to = view -> {
            Rect b = bounds(view);
            return new float[]{b.centerX() + dx, b.centerY() + dy};
        };
        return new GeneralSwipeAction(Swipe.SLOW, GeneralLocation.CENTER, to, Press.FINGER);
    }

    /** Down on the view's centre, moves it by dy pixels, then the system cancels the gesture (a swipe from the edge takes it). */
    static ViewAction dragThenCancel(float dy) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "drag, then cancel"; }
            @Override public void perform(UiController ui, View view) {
                float[] from = GeneralLocation.CENTER.calculateCoordinates(view);
                MotionEvent down = MotionEvents.sendDown(ui, from, Press.FINGER.describePrecision()).down;
                assertNotNull("the view received DOWN", down);
                try {
                    assertTrue("the view received MOVE", MotionEvents.sendMovement(ui, down,
                            new float[]{from[0], from[1] + dy}));
                } finally {
                    MotionEvents.sendCancel(ui, down);
                    down.recycle();
                }
            }
        };
    }

    static View capture(int id) {
        return capture(withId(id));
    }

    static View capture(Matcher<View> matcher) {
        View[] result = new View[1];
        onView(matcher).inRoot(withDecorView(hasDescendant(matcher))).check((view, missing) -> {
            if (missing != null) throw missing;
            result[0] = view;
        });
        return result[0];
    }

    /** The dialog window that holds the view with this id. */
    static Matcher<androidx.test.espresso.Root> dialogWith(int id) {
        return allOf(isDialog(), withDecorView(hasDescendant(withId(id))));
    }

    /** A bottom sheet or card in its own dialog: found by its content's id, then open, focused and at rest. */
    static View awaitSheet(int id) {
        View content = captureInDialog(id);
        ViewConditionIdlingResource.await("the dialog with view " + id + " open", (View) content.getParent(),
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getTranslationY() == 0);
        return content;
    }

    /**
     * A view of a dialog just opened, once its window has the focus. A default root while the dialog opens is still the window
     * below it, which lost the focus: Espresso waits for it 10 s (RootViewWithoutFocusException).
     */
    static ViewInteraction inFocusedDialog(int id) {
        ViewConditionIdlingResource.await("the dialog with view " + id + " never took the focus", captureInDialog(id), View::hasWindowFocus);
        return onView(withId(id)).inRoot(dialogWith(id));
    }

    /** Taps a row of a sheet or dialog just opened. */
    static void tapInSheet(int id) {
        inFocusedDialog(id).perform(androidx.test.espresso.action.ViewActions.click());
    }

    /** The Home's menu: a long press on an empty part of the Home, then the sheet open and at rest. */
    static View openHomeMenu() {
        awaitHomeFocus();
        onView(withId(R.id.home_screen)).perform(LONG_PRESS_EMPTY_HOME);
        return awaitSheet(R.id.menu_sheet);
    }

    /**
     * The Home's own empty strip: between the bottom of the favourites panel and the bottom of the Home, in its middle, read from
     * the views' bounds. The panel above fills the Home's centre and keeps its touches (long-clickable), so the Home's own
     * long press and double tap are only reachable here.
     */
    static float[] emptyHomePoint(View home) {
        View panel = home.findViewById(R.id.home_favourites_panel);
        assertNotNull("the Home has no favourites panel", panel);
        Rect homeBounds = bounds(home), panelBounds = bounds(panel);
        float dp = home.getResources().getDisplayMetrics().density;
        int gap = homeBounds.bottom - panelBounds.bottom;
        assertTrue("no empty space under the favourites to touch: " + gap + " px, the favourites end at "
                + panelBounds.bottom + " and the Home at " + homeBounds.bottom, gap >= 24 * dp);
        return new float[]{homeBounds.centerX(), panelBounds.bottom + gap / 2f};
    }

    /** A double tap on the Home's own empty strip (Quick Lock). */
    static final ViewAction DOUBLE_TAP_EMPTY_HOME = new GeneralClickAction(Tap.DOUBLE, WidgetPanelKit::emptyHomePoint, Press.FINGER);

    private static final ViewAction LONG_PRESS_EMPTY_HOME = new ViewAction() {
        @Override public Matcher<View> getConstraints() { return isDisplayed(); }
        @Override public String getDescription() { return "long press on the empty strip under the Home's favourites"; }
        @Override public void perform(UiController ui, View home) {
            float[] point = emptyHomePoint(home);
            MotionEvent down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
            ui.loopMainThreadForAtLeast(ViewConfiguration.getLongPressTimeout() + 100);
            assertTrue("Espresso injected the long press's UP", MotionEvents.sendUp(ui, down, point));
            down.recycle();
        }
    };

    /** A tap on the screen point (x, y), through the Home. */
    static ViewAction clickAt(float x, float y) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "tap the point " + x + "," + y; }
            @Override public void perform(UiController ui, View view) {
                float[] point = {x, y};
                MotionEvent down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
                assertTrue("Espresso injected the tap", MotionEvents.sendUp(ui, down, point));
                down.recycle();
            }
        };
    }

    /** The entry (a row or a cell) of the app, folder or shortcut with this key; with an id (View.NO_ID: any) it must be that kind of entry. */
    static Matcher<View> entry(int id, String key) {
        Matcher<View> keyed = withTagKey(R.id.entry_key, is((Object) key));
        return id == View.NO_ID ? keyed : allOf(withId(id), keyed);
    }

    /** The same under {@code root}, or null. */
    static View entryIn(View root, int id, String key) {
        View[] found = new View[1];
        visit(root, view -> {
            if (found[0] == null && (id == View.NO_ID || view.getId() == id) && key.equals(view.getTag(R.id.entry_key))) found[0] = view;
        });
        return found[0];
    }

    /** The {@code index}-th view with this id inside the view with id {@code scope}, in tree order. */
    static Matcher<View> nth(int id, int scope, int index) {
        return allOf(withId(id), new TypeSafeMatcher<View>() {
            @Override protected boolean matchesSafely(View view) {
                View root = view;
                while (root.getId() != scope && root.getParent() instanceof View parent) root = parent;
                if (root.getId() != scope) return false;
                List<View> peers = descendantsWithId(root, id);
                return peers.size() > index && peers.get(index) == view;
            }
            @Override public void describeTo(Description description) { description.appendText("view " + id + " number " + index + " in " + scope); }
        });
    }

    static View captureInDialog(int id) {
        View[] result = new View[1];
        onView(withId(id)).inRoot(allOf(isDialog(), withDecorView(hasDescendant(withId(id))))).check((view, missing) -> {
            if (missing != null) throw missing;
            result[0] = view;
        });
        return result[0];
    }

    /** Clicks the real confirmation button, then waits for removal and the underlying window's focus. */
    static void answerConfirmation(int buttonId, int contentId, View returnTo) {
        View[] button = new View[1];
        onView(withId(buttonId)).inRoot(withDecorView(hasDescendant(withId(contentId))))
                .check((view, missing) -> { if (missing != null) throw missing; button[0] = view; })
                .perform(androidx.test.espresso.action.ViewActions.click());
        awaitDialogClosed(button[0], returnTo);
    }

    static void backFromDialog(int contentId, View returnTo) {
        View dialog = captureInDialog(contentId);
        pressBack();
        awaitDialogClosed(dialog, returnTo);
    }

    private static void awaitDialogClosed(View dialog, View returnTo) {
        ViewConditionIdlingResource.await("dialog closed", dialog, v -> !v.isAttachedToWindow());
        ViewConditionIdlingResource.await("underlying window regained focus", returnTo, View::hasWindowFocus);
    }

    /** A row in the widget picker, restricted to the dialog that owns the picker's real list. */
    static DataInteraction pickerRow(Matcher<Object> row) {
        return onData(row)
                .inRoot(allOf(isDialog(), withDecorView(hasDescendant(withId(R.id.widget_picker_list)))))
                .inAdapterView(withId(R.id.widget_picker_list));
    }

    /** The adapter's own provider, independent of the row's translated label and preview. */
    static Matcher<Object> provider(AppWidgetProviderInfo wanted) {
        return new TypeSafeMatcher<>() {
            @Override protected boolean matchesSafely(Object item) {
                return item instanceof AppWidgetProviderInfo info && info.provider.equals(wanted.provider);
            }
            @Override public void describeTo(Description d) { d.appendText("a picker row for " + wanted.provider.flattenToShortString()); }
        };
    }

    /** A tap on a sheet's real backdrop (menu_sheet_scrim), between the system bars and the top of the {@code sheet} panel. */
    static ViewAction tapAboveSheet(View sheet) {
        return new GeneralClickAction(Tap.SINGLE, view -> {
            Rect area = bounds(view), panel = bounds(sheet);
            android.graphics.Insets insets = view.getRootWindowInsets().getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Rect window = bounds(view.getRootView());
            int top = Math.max(area.top + view.getPaddingTop(), window.top + insets.top);
            int bottom = Math.min(panel.top, window.bottom - insets.bottom);
            assertTrue("there is tappable backdrop above the panel within the insets", bottom > top);
            return new float[]{(Math.max(area.left, window.left + insets.left)
                    + Math.min(area.right, window.right - insets.right)) / 2f, (top + bottom) / 2f};
        }, Press.FINGER);
    }

    static Rect bounds(View view) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + view.getWidth(), xy[1] + view.getHeight());
    }

    /** Taps the Ganimede button {@code button} once laid out; its pop-up, open and at rest. */
    static View openButtonPopUp(View button) {
        ViewConditionIdlingResource.await("button laid out", button, v -> v.isLaidOut() && v.getWidth() > 0);
        onView(withId(R.id.ganimede_button)).perform(androidx.test.espresso.action.ViewActions.click());
        View popup = captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("button pop-up open", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getAlpha() == 1);
        return popup;
    }

    /** The TalkBack action ids the view {@code view} offers. */
    static List<Integer> actions(Matcher<View> view) {
        List<Integer> out = new ArrayList<>();
        for (android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction a : capture(view).createAccessibilityNodeInfo().getActionList())
            out.add(a.getId());
        return out;
    }

    static List<View> pages(View carousel) {
        return descendantsWithId(carousel, R.id.widget_panel_page);
    }

    @SuppressWarnings("unchecked")
    static <T extends View> List<T> descendantsWithId(View root, int id) {
        List<T> result = new ArrayList<>();
        visit(root, view -> { if (view.getId() == id) result.add((T) view); });
        return result;
    }

    static <T extends View> List<T> descendants(View root, Class<T> type) {
        List<T> result = new ArrayList<>();
        visit(root, view -> { if (type.isInstance(view)) result.add(type.cast(view)); });
        return result;
    }

    private static void visit(View view, Consumer<View> visitor) {
        visitor.accept(view);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) visit(group.getChildAt(i), visitor);
    }

    /** The panel's pages with the host views in each. */
    static List<List<AppWidgetHostView>> widgetsByPage(View carousel) {
        List<List<AppWidgetHostView>> result = new ArrayList<>();
        for (View page : pages(carousel)) result.add(descendants(page, AppWidgetHostView.class));
        return result;
    }

    /** Every host view of the panel is inside its page's content, whole. */
    static void assertWidgetsAreWhole(View carousel, int expected) {
        int found = 0;
        for (View page : pages(carousel)) {
            ViewGroup content = page.findViewById(R.id.widget_panel_content);
            assertNotNull("page content", content);
            for (AppWidgetHostView widget : descendants(page, AppWidgetHostView.class)) {
                found++;
                Rect r = new Rect();
                widget.getDrawingRect(r);
                content.offsetDescendantRectToMyCoords(widget, r);
                assertTrue("widget " + widget.getAppWidgetId() + " has no size", r.width() > 0 && r.height() > 0);
                View bar = page.findViewById(R.id.widget_panel_bar);
                assertTrue("widget " + widget.getAppWidgetId() + " pushes the page's bottom bar off the window: widget "
                        + bounds(widget) + " bar " + bounds(bar) + " window height " + page.getRootView().getHeight(),
                        bounds(widget).bottom <= bounds(bar).top && bounds(bar).bottom <= page.getRootView().getHeight());
                assertTrue("widget " + widget.getAppWidgetId() + " is cut by its page (content " + content.getWidth() + "x"
                        + content.getHeight() + "): " + r,
                        r.left >= 0 && r.top >= 0 && r.right <= content.getWidth() && r.bottom <= content.getHeight());
            }
        }
        org.junit.Assert.assertEquals("widgets in the panel", expected, found);
    }

    /** The widget's host view in the panel. */
    static Matcher<View> widget(int appWidgetId) {
        return allOf(withId(R.id.widget_panel_widget), new BoundedMatcher<View, AppWidgetHostView>(AppWidgetHostView.class) {
            @Override protected boolean matchesSafely(AppWidgetHostView view) { return view.getAppWidgetId() == appWidgetId; }
            @Override public void describeTo(Description d) { d.appendText("app widget " + appWidgetId); }
        });
    }

    /** The cell that holds that widget. */
    static Matcher<View> cell(int appWidgetId) {
        return allOf(withId(R.id.widget_panel_cell), hasDescendant(widget(appWidgetId)));
    }

    /** What the panel shows for {@code state}, or an AssertionError naming {@code got} when it does not within 8 s. */
    static void awaitOrFail(String what, View view, Predicate<View> state, Function<View, String> got) {
        IdlingPolicies.setIdlingResourceTimeout(8, TimeUnit.SECONDS);
        try {
            ViewConditionIdlingResource.await(what, view, state);
        } catch (RuntimeException timeout) {
            throw new AssertionError(what + ": " + got.apply(view));
        }
    }

    /** Idle once the long-press time has passed since now: a long-press that was going to fire has fired. */
    static void awaitLongPressTimeout() {
        long deadline = SystemClock.uptimeMillis() + ViewConfiguration.getLongPressTimeout() + 100;
        IdlingResource passed = new IdlingResource() {
            private ResourceCallback callback;
            @Override public String getName() { return "long-press time passed"; }
            @Override public boolean isIdleNow() { return SystemClock.uptimeMillis() >= deadline; }
            @Override public void registerIdleTransitionCallback(ResourceCallback c) {
                callback = c;
                new Handler(Looper.getMainLooper()).postAtTime(() -> callback.onTransitionToIdle(), deadline);
            }
        };
        IdlingRegistry.getInstance().register(passed);
        try {
            onView(isRoot()).check((root, missing) -> { }); // Espresso waits for the resource first
        } finally {
            IdlingRegistry.getInstance().unregister(passed);
        }
    }

    /** The Glyph drawn by a view, however it is wrapped (image, background, foreground, inset, layers), or null. */
    static Glyph glyphOf(View view) {
        List<Drawable> found = new ArrayList<>();
        if (view instanceof ImageView image) found.add(image.getDrawable());
        found.add(view.getBackground());
        found.add(view.getForeground());
        for (Drawable d : found) {
            Glyph g = unwrap(d);
            if (g != null) return g;
        }
        return null;
    }

    private static Glyph unwrap(Drawable d) {
        if (d instanceof Glyph g) return g;
        if (d instanceof InsetDrawable inset) return unwrap(inset.getDrawable());
        if (d instanceof LayerDrawable layers)
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                Glyph g = unwrap(layers.getDrawable(i));
                if (g != null) return g;
            }
        return null;
    }

    /** The colour a glyph is stroked in: the first fully opaque pixel of it drawn alone, without alpha. */
    static int glyphColor(Glyph glyph) {
        Bitmap bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Rect keep = glyph.copyBounds();
        glyph.setBounds(0, 0, 96, 96);
        glyph.draw(new Canvas(bitmap));
        glyph.setBounds(keep);
        for (int y = 0; y < 96; y++) for (int x = 0; x < 96; x++)
            if (Color.alpha(bitmap.getPixel(x, y)) == 255) return bitmap.getPixel(x, y) & 0xFFFFFF;
        throw new AssertionError("the glyph draws no opaque pixel");
    }

    /** Takes an accessibility action of the view, as TalkBack does. */
    static ViewAction accessibility(int action) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "accessibility action " + action; }
            @Override public void perform(UiController ui, View view) {
                assertTrue("the view did not take the accessibility action", view.performAccessibilityAction(action, null));
            }
        };
    }

    /** The id the app registered for a resource name its code may not use yet (R8 drops unused R fields), 0 when none. */
    static int idNamed(String name) {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getResources()
                .getIdentifier(name, "id", GanimedeRule.PKG);
    }

    /** What the view looks like at the colour it is drawn in: a glyph's stroke, a text's colour, else its middle pixel. */
    static int mainColour(View view) {
        Glyph glyph = glyphOf(view);
        if (glyph != null) return 0xFF000000 | glyphColor(glyph);
        if (view instanceof android.widget.TextView text) return 0xFF000000 | text.getCurrentTextColor();
        return 0xFF000000 | render(view).getPixel(view.getWidth() / 2 + RENDER_PAD, view.getHeight() / 2 + RENDER_PAD);
    }

    /**
     * The view drawn alone on a transparent bitmap contains a halo: pixels at least 12% opaque whose brightness is 64 or more
     * levels away from {@code main}'s. That is what keeps a glyph readable on a panel at opacity 0, on any wallpaper.
     */
    static boolean hasHalo(View view, int main) {
        Bitmap bitmap = render(view);
        for (int y = 0; y < bitmap.getHeight(); y++) for (int x = 0; x < bitmap.getWidth(); x++) {
            int pixel = bitmap.getPixel(x, y);
            if (Color.alpha(pixel) >= 32 && Math.abs(luma(pixel) - luma(main)) >= 64) return true;
        }
        return false;
    }

    private static final int RENDER_PAD = 16;

    private static int luma(int c) {
        return (299 * Color.red(c) + 587 * Color.green(c) + 114 * Color.blue(c)) / 1000;
    }

    private static Bitmap render(View view) {
        int pad = RENDER_PAD;
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth() + 2 * pad, view.getHeight() + 2 * pad, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(pad, pad);
        view.draw(canvas);
        return bitmap;
    }

    record Mark(RectF bounds, Paint paint, boolean circle) {}

    static void assertBarButtonColours(View view, int glyphColor, int cardColor) {
        org.junit.Assert.assertEquals("filled card colour including opacity", cardColor, Drawing.of(view).circle().paint().getColor());
        Glyph glyph = glyphOf(view);
        assertNotNull("button uses a vector Glyph", glyph);
        org.junit.Assert.assertFalse("the button also has text", view instanceof android.widget.TextView t && t.getText().length() > 0);
        Drawing drawing = new Drawing();
        glyph.draw(drawing);
        org.junit.Assert.assertFalse("glyph has drawing commands", drawing.marks.isEmpty());
        for (Mark mark : drawing.marks)
            org.junit.Assert.assertEquals("glyph colour including opacity", glyphColor, mark.paint().getColor());
    }

    /** Reads vector commands and their Paint, including transforms; no screenshot, bitmap or pixel sampling. */
    static final class Drawing extends Canvas {
        final List<Mark> marks = new ArrayList<>();

        static Drawing of(View view) {
            Drawing drawing = new Drawing();
            view.draw(drawing);
            return drawing;
        }

        Mark circle() {
            for (Mark mark : marks) if (mark.circle && mark.paint.getStyle() == Paint.Style.FILL) return mark;
            throw new AssertionError("the real view draws no filled circle: " + marks);
        }

        @SuppressWarnings("deprecation")
        private void add(RectF rect, Paint paint, boolean circle) {
            Matrix matrix = new Matrix();
            getMatrix(matrix);
            matrix.mapRect(rect);
            marks.add(new Mark(rect, new Paint(paint), circle));
        }

        @Override public void drawCircle(float x, float y, float radius, Paint paint) {
            add(new RectF(x - radius, y - radius, x + radius, y + radius), paint, true);
        }
        @Override public void drawOval(float l, float t, float r, float b, Paint paint) {
            add(new RectF(l, t, r, b), paint, Math.abs((r - l) - (b - t)) < 1);
        }
        @Override public void drawOval(RectF rect, Paint paint) { drawOval(rect.left, rect.top, rect.right, rect.bottom, paint); }
        @Override public void drawRoundRect(float l, float t, float r, float b, float rx, float ry, Paint paint) {
            add(new RectF(l, t, r, b), paint, Math.abs((r - l) - (b - t)) < 1 && rx >= (r - l) / 2 && ry >= (b - t) / 2);
        }
        @Override public void drawRoundRect(RectF rect, float rx, float ry, Paint paint) {
            drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, paint);
        }
        @Override public void drawRect(float l, float t, float r, float b, Paint paint) {
            add(new RectF(l, t, r, b), paint, false);
        }
        @Override public void drawLine(float x1, float y1, float x2, float y2, Paint paint) {
            add(new RectF(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2)), paint, false);
        }
        @Override public void drawPath(Path path, Paint paint) {
            RectF rect = new RectF();
            path.computeBounds(rect, true);
            add(rect, paint, false);
        }
    }
}
