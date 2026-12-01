package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeLeft;
import static androidx.test.espresso.action.ViewActions.swipeRight;
import static androidx.test.espresso.action.ViewActions.scrollTo;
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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.appwidget.AppWidgetHostView;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Tap;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Colors;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** Step 3: the fixed-page widget panel, its two entry points, exclusions and display-only spill. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetPanelFlow {
    private static final String FIXTURE = "org.ganimede.fixture";
    private static final String LISTENER = GanimedeRule.PKG + "/" + GanimedeRule.PKG + ".NotifService";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private ActivityScenario<Activity> home;

    @After
    public void restoreDeviceAndWidgets() throws Exception {
        if (home != null) home.close();
        Shell.run("am broadcast -n " + FIXTURE + "/.Post --ei id 71 --ez cancel true");
        Shell.run("cmd notification disallow_listener " + LISTENER);
        device.setOrientationNatural();
        device.unfreezeRotation();
        kit.close();
    }

    @Test
    public void emptyHomeSwipeOpensACompletePanelAndTheHomeHasNoWidgetStrip() throws Exception {
        List<Integer> ids = kit.stopwatches(1);
        ganimede.seed().putString("fav", "").putString("stack", saved(ids)).commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.home_screen)).check((home, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the old widget strip is still attached to the Home", WidgetPanelKit.descendants(home, AppWidgetHostView.class).isEmpty());
        });

        WidgetPanelKit.openFromEmptyHome();
        checkPanelGeometry();
        checkEveryPageHasFixedChrome();
        checkWidgetsAreWhole(ids.size());
    }

    @Test
    public void alphabetColumnDoesNotOpenThePanel() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.home_alphabet)).perform(swipeLeftInAlphabetColumn());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    @Test
    public void aLeftSwipeOverTheNotificationRowOpensThePanelRightHanded() throws Exception {
        swipeOverTheNotificationRow(false);
    }

    @Test
    public void aLeftSwipeOverTheNotificationRowOpensThePanelLeftHanded() throws Exception {
        swipeOverTheNotificationRow(true);
    }

    @Test
    public void aShortSlowLeftSwipeOpensThePanel() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.home_screen)).perform(new GeneralSwipeAction(Swipe.SLOW, GeneralLocation.CENTER,
                view -> new float[]{WidgetPanelKit.bounds(view).centerX() - 60 * view.getResources().getDisplayMetrics().density,
                        WidgetPanelKit.bounds(view).centerY()}, Press.FINGER));
        WidgetPanelKit.awaitPanel();
    }

    @Test
    public void widgetsActionOnTheGanimedeButtonOpensThePanel() throws Exception {
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.ganimede_button)).perform(click());
        WidgetPanelKit.awaitPanel();
        checkPanelGeometry();
    }

    @Test
    public void secondPageIsFullWidthAndARightSwipeOnTheFirstPageCloses() throws Exception {
        List<Integer> ids = kit.stopwatches(2);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + "|" + ids.get(1)).commit();
        home = WidgetPanelKit.launchHome();

        View panel = WidgetPanelKit.openFromEmptyHome();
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
        panel = WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_carousel)).perform(swipeRight());
        awaitDetached(panel);
    }

    @Test
    public void rotationWithThePanelOpenRebuildsItForTheNewScreenAndBackAgain() throws Exception {
        List<Integer> ids = kit.stopwatches(3);
        String stack = ids.get(0) + ":200," + ids.get(1) + ":200," + ids.get(2) + ":200";
        ganimede.seed().putString("fav", "").putString("stack", stack).putBoolean("rotate", true).commit(); // the Home stays portrait unless the user allows rotation
        home = WidgetPanelKit.launchHome();

        View panel = WidgetPanelKit.openFromEmptyHome();
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        checkWidgetsAreWhole(3);
        assertEquals("3 x 200 dp fit the portrait page: one page", 1, WidgetPanelKit.pages(carousel).size());

        device.setOrientationLeft(); // the panel stays open
        WidgetPanelKit.awaitOrFail("landscape page count", carousel, c -> WidgetPanelKit.pages(c).size() == 3,
                c -> "pages " + WidgetPanelKit.pages(c).size() + " of 3 (one 200 dp widget fits each landscape page)");
        checkWidgetsAreWhole(3);
        assertTrue("the transparent first page is not one screen wide after rotating",
                WidgetPanelKit.descendantsWithId(carousel, R.id.widget_panel_dismiss_page).get(0).getWidth()
                        == carousel.getRootView().getWidth());
        assertEquals("rotation rewrote stack", stack, ganimede.prefs().getString("stack", null));

        device.setOrientationNatural();
        WidgetPanelKit.awaitOrFail("portrait page count", carousel, c -> WidgetPanelKit.pages(c).size() == 1,
                c -> "pages " + WidgetPanelKit.pages(c).size() + " of 1");
        checkWidgetsAreWhole(3);
        assertEquals("returning to portrait rewrote stack", stack, ganimede.prefs().getString("stack", null));
    }

    @Test
    public void pagesFillToTheRealPageHeightNotTheScreenHeight() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome(); // no panel yet: the room is read from the window the Home is in
        int room = WidgetPanelKit.pageRoomDp();
        WidgetPanelKit.destroyForRelaunch(home);
        List<Integer> ids = kit.stopwatches(2);
        String stack = ids.get(0) + ":" + (room - 100) + "," + ids.get(1) + ":110"; // 10 dp over the page
        ganimede.seed().putString("fav", "").putString("stack", stack).commit();
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        assertEquals("two widgets 10 dp over the page room (" + room + " dp) need two pages", 2, WidgetPanelKit.pages(carousel).size());
        checkWidgetsAreWhole(2);
        assertEquals("opening rewrote stack", stack, ganimede.prefs().getString("stack", null));
    }

    @Test
    public void widgetsThatExactlyFillThePageStayTogether() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        int room = WidgetPanelKit.pageRoomDp(), each = room / 3 - 2;
        WidgetPanelKit.destroyForRelaunch(home);
        List<Integer> ids = kit.stopwatches(3);
        ganimede.seed().putString("fav", "").putString("stack",
                ids.get(0) + ":" + each + "," + ids.get(1) + ":" + each + "," + ids.get(2) + ":" + each).commit();
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        assertEquals("3 x " + each + " dp fit the " + room + " dp page: no spill", 1,
                WidgetPanelKit.pages(WidgetPanelKit.capture(R.id.widget_panel_carousel)).size());
        checkWidgetsAreWhole(3);
    }

    @Test
    public void aWidgetTallerThanThePageIsDrawnWithinItAndStaysSavedAsChosen() throws Exception {
        List<Integer> ids = kit.stopwatches(1);
        String stack = ids.get(0) + ":900";
        ganimede.seed().putString("fav", "").putString("stack", stack).commit();
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        checkWidgetsAreWhole(1);
        assertEquals("drawing it smaller rewrote stack", stack, ganimede.prefs().getString("stack", null));
    }

    @Test
    public void aWidgetWithoutItsProviderLeavesNoEmptyPage() throws Exception {
        List<Integer> ids = kit.stopwatches(1);
        ganimede.seed().putString("fav", "").putString("stack", "999999|" + ids.get(0)).commit(); // 999999: its app was uninstalled
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        assertEquals("the page of the gone widget is not shown", 1, WidgetPanelKit.pages(carousel).size());
        checkWidgetsAreWhole(1);
    }

    @Test
    public void aPageChangeThatRebuildsThePanelKeepsThePageShown() throws Exception {
        List<Integer> ids = kit.stopwatches(3);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + "|" + ids.get(1) + "|" + ids.get(2)).commit();
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_carousel)).perform(swipeLeft());
        View second = page(1, 3);
        ViewConditionIdlingResource.await("second widget page snap", second, WidgetPanelFlow::fillsScreenWidth);

        onView(WidgetPanelKit.cell(ids.get(1))).perform(WidgetPanelKit.accessibility(R.id.action_move_later)); // rebuilds the pages
        assertTrue("the rebuild went back to page 1", fillsScreenWidth(page(1, 2)));
    }

    @Test
    public void tappingTheVisibleDismissPageClosesThePanel() {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        View panel = WidgetPanelKit.openFromEmptyHome();
        int[] events = {0};
        onView(withId(R.id.widget_panel_dismiss_page)).perform(new ViewAction() {
            @Override public org.hamcrest.Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "tap the visible part of the dismiss page"; }
            @Override public void perform(androidx.test.espresso.UiController ui, View view) {
                //noinspection ClickableViewAccessibility: passive probe; the app's click listener still closes the panel
                view.setOnTouchListener((target, event) -> {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) events[0] |= 1;
                    if (event.getActionMasked() == MotionEvent.ACTION_UP) events[0] |= 2;
                    if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) events[0] |= 4;
                    return false;
                });
                try {
                    new GeneralClickAction(Tap.SINGLE, target -> {
                        Rect visible = new Rect();
                        assertTrue("the dismiss page has a visible part", target.getLocalVisibleRect(visible));
                        Rect screen = WidgetPanelKit.bounds(target);
                        float[] point = {screen.left + visible.exactCenterX(), screen.top + visible.exactCenterY()};
                        assertTrue("the tap is inside the window", WidgetPanelKit.bounds(target.getRootView())
                                .contains(Math.round(point[0]), Math.round(point[1])));
                        return point;
                    }, Press.FINGER, InputDevice.SOURCE_UNKNOWN, MotionEvent.BUTTON_PRIMARY).perform(ui, view);
                } finally {
                    view.setOnTouchListener(null);
                }
            }
        });
        assertEquals("the real dismiss page received DOWN and UP without CANCEL", 3, events[0]);
        ViewConditionIdlingResource.await("dismiss page tap closed the panel", panel, v -> !v.isAttachedToWindow());
    }

    @Test
    public void reopeningWhileTheOldPanelCloseKeepsTheNewPanelWhole() throws Exception {
        List<Integer> ids = kit.stopwatches(1);
        ganimede.seed().putString("fav", "").putString("stack", String.valueOf(ids.get(0))).commit();
        home = WidgetPanelKit.launchHome();
        View old = WidgetPanelKit.openFromEmptyHome();
        View oldWindow = old.getRootView();

        onView(withId(R.id.widget_panel_dismiss_page)).perform(new ViewAction() {
            @Override public org.hamcrest.Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "close and immediately reopen the panel in one UI turn"; }
            @Override public void perform(androidx.test.espresso.UiController ui, View view) {
                // The semantic click is synchronous: reopening must precede the close animation's end.
                WidgetPanelKit.accessibility(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK).perform(ui, view);
                assertTrue("the old panel detached before the reopen", old.isAttachedToWindow());
                android.view.WindowManager.LayoutParams window = (android.view.WindowManager.LayoutParams) oldWindow.getLayoutParams();
                assertTrue("the click did not start closing the old panel",
                        (window.flags & android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
                ((MainActivity) view.getContext()).showWidgets();
            }
        });
        ViewConditionIdlingResource.await("the old panel closing", old, v -> !v.isAttachedToWindow());
        View carousel = WidgetPanelKit.captureInDialog(R.id.widget_panel_carousel);
        assertTrue("reopening reused the closing panel", carousel.getRootView() != oldWindow);
        assertEquals("the new panel was emptied when the old one finished closing", 1,
                WidgetPanelKit.descendants(carousel, AppWidgetHostView.class).size());
        WidgetPanelKit.assertWidgetsAreWhole(carousel, 1);
    }

    @Test
    public void draggingTheGanimedeButtonLeftMovesItAndDoesNotOpenThePanel() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();

        onView(withId(R.id.ganimede_button)).perform(new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER,
                view -> new float[]{view.getRootView().getWidth() * 0.1f, WidgetPanelKit.bounds(view).centerY()}, Press.FINGER));
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        assertTrue("the button was not dragged to the left edge", ganimede.prefs().getBoolean("fab_left", false));
    }

    @Test
    public void aLeftSwipeFromTheEdgeGapOppositeTheAlphabetOpensThePanelLeftHanded() throws Exception {
        ganimede.seed().putString("fav", "").putBoolean("left_handed", true).commit();
        home = WidgetPanelKit.launchHome();

        float zone = Gestures.ALPHABET_ZONE_DP;
        onView(withId(R.id.home_screen)).perform(new GeneralSwipeAction(Swipe.FAST,
                view -> new float[]{view.getWidth() - zone / 2 * view.getResources().getDisplayMetrics().density,
                        WidgetPanelKit.bounds(view).centerY()},
                GeneralLocation.CENTER_LEFT, Press.FINGER));
        WidgetPanelKit.awaitPanel();
    }

    @Test
    public void theHomeOffersTheWidgetsActionToTalkBackAndItOpensThePanel() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        int action = WidgetPanelKit.idNamed("action_widgets");
        assertTrue("the Home has no 'widgets' accessibility action id", action != 0);

        onView(withId(R.id.home_screen)).check((view, missing) -> {
            if (missing != null) throw missing;
            List<Integer> actions = new ArrayList<>();
            for (android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction a : view.createAccessibilityNodeInfo().getActionList())
                actions.add(a.getId());
            assertTrue("the Home does not offer the widgets action to TalkBack", actions.contains(action));
        });
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(action));
        WidgetPanelKit.awaitPanel();
    }

    // ---- D29: the dots

    @Test
    public void tappingADotShowsItsPage() throws Exception {
        List<Integer> ids = kit.stopwatches(3);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + "|" + ids.get(1) + "|" + ids.get(2)).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();

        onView(dot(0, 2)).perform(click());
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        WidgetPanelKit.awaitOrFail("the third page after tapping its dot", carousel,
                c -> fillsScreenWidth(WidgetPanelKit.pages(c).get(2)),
                c -> "page 3 at " + WidgetPanelKit.bounds(WidgetPanelKit.pages(c).get(2)));
    }

    @Test
    public void eachDotHasA48DpTouchArea() throws Exception {
        List<Integer> ids = kit.stopwatches(2);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + "|" + ids.get(1)).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();

        for (int i = 0; i < 2; i++) onView(dot(0, i)).check((dot, missing) -> {
            if (missing != null) throw missing;
            float density = dot.getResources().getDisplayMetrics().density;
            assertTrue("a dot is smaller than 48 dp: " + dot.getWidth() / density + " x " + dot.getHeight() / density,
                    dot.getWidth() >= 48 * density - 1 && dot.getHeight() >= 48 * density - 1);
        });
    }

    @Test
    public void eachDotIsNamedItsPageForTalkBack() throws Exception {
        List<Integer> ids = kit.stopwatches(3);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + "|" + ids.get(1) + "|" + ids.get(2)).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();

        for (int i = 0; i < 3; i++) {
            int page = i + 1;
            onView(dot(1, i)).check((dot, missing) -> {
                if (missing != null) throw missing;
                assertEquals("the dot of page " + page, "Pagina " + page + " di 3", String.valueOf(dot.getContentDescription()));
            });
        }
    }

    /** The {@code index}-th dot of the {@code pageIndex}-th widget page's bar. */
    private static org.hamcrest.Matcher<View> dot(int pageIndex, int index) {
        return allOf(withId(R.id.widget_panel_dot), withParentIndex(index),
                isDescendantOfA(allOf(withId(R.id.widget_panel_page), withParentIndex(pageIndex + 1)))); // child 0 is the closing page
    }

    // ---- #159 supersedes D32 for the bar: filled discs, no halo, even at opacity 0.

    @Test
    public void barControlsKeepFilledDiscsWithoutHaloAtOpacityZeroOnADarkPanel() {
        assertTransparentPanelControls(0xFF000000);
    }

    @Test
    public void barControlsKeepFilledDiscsWithoutHaloAtOpacityZeroOnALightPanel() {
        assertTransparentPanelControls(0xFFFFFFFF);
    }

    private void assertTransparentPanelControls(int panelColour) {
        ganimede.seed().putString("fav", "").putInt("panel_bg", panelColour).putInt("panel_alpha", 0).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_page)).check((page, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the panel is transparent", 0,
                    ((GradientDrawable) page.getBackground()).getColor().getDefaultColor() >>> 24);
        });
        onView(withId(R.id.widget_panel_title)).check((title, missing) -> {
            if (missing != null) throw missing;
            TextView text = (TextView) title;
            assertEquals("title retains its 3 dp shadow", Math.round(3 * title.getResources().getDisplayMetrics().density),
                    text.getShadowRadius(), 0f);
            assertEquals("title shadow contrasts with its text", Colors.on(text.getCurrentTextColor()), text.getShadowColor());
            assertEquals("title shadow x", 0f, text.getShadowDx(), 0f);
            assertEquals("title shadow y", 0f, text.getShadowDy(), 0f);
        });
        int text = Colors.on(panelColour);
        int card = Colors.over(Colors.alpha(text, 0x26), panelColour);
        for (int id : new int[]{R.id.widget_panel_add, R.id.widget_panel_settings})
            onView(withId(id)).check((view, missing) -> {
                if (missing != null) throw missing;
                WidgetPanelKit.assertBarButtonColours(view, id == R.id.widget_panel_add
                        ? Ui.accent(ganimede.prefs()) : Colors.alpha(text, 0xAA), card);
                for (WidgetPanelKit.Mark mark : WidgetPanelKit.Drawing.of(view).marks)
                    assertEquals("bar controls have no halo", 0f, mark.paint().getShadowLayerRadius(), 0f);
            });
        onView(dot(0, 0)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("current dot stays in accent at opacity zero", Ui.accent(ganimede.prefs()),
                    WidgetPanelKit.Drawing.of(view).circle().paint().getColor());
            for (WidgetPanelKit.Mark mark : WidgetPanelKit.Drawing.of(view).marks)
                assertEquals("dot has no halo", 0f, mark.paint().getShadowLayerRadius(), 0f);
        });
    }

    // ---- D36: the Ganimede button and the bar

    @Test
    public void theGanimedeButtonDoesNotCoverTheGearOfTheBar() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();

        View gear = WidgetPanelKit.capture(R.id.widget_panel_settings);
        // The button lives in the Home's window, which has no focus while the panel is open: Espresso cannot pick that root
        home.onActivity(activity -> {
            View fab = activity.findViewById(R.id.ganimede_button);
            assertNotNull("the Home has no Ganimede button", fab);
            assertTrue("the Ganimede button is drawn over the gear: button " + WidgetPanelKit.bounds(fab) + " gear " + WidgetPanelKit.bounds(gear),
                    !fab.isShown() || !Rect.intersects(WidgetPanelKit.bounds(fab), WidgetPanelKit.bounds(gear)));
        });
    }

    @Test
    public void theTransparentClosingPageIsHiddenFromTalkBack() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_dismiss_page)).check((dismiss, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TalkBack would read the closing page as an unlabelled button",
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO, dismiss.getImportantForAccessibility());
        });
    }

    @Test
    public void plusIsAnAccentGlyphOnAFilledDisc() {
        assertButtonIsAGlyphInTheMockColour(R.id.widget_panel_add);
    }

    @Test
    public void gearIsASecondaryTextGlyphOnAFilledDisc() {
        assertButtonIsAGlyphInTheMockColour(R.id.widget_panel_settings);
    }

    private void assertButtonIsAGlyphInTheMockColour(int id) {
        ganimede.seed().putString("fav", "").putInt("panel_bg", WidgetPanelKit.panelColourOppositeToTheTheme())
                .putInt("panel_alpha", 100).putInt("accent", 0xFFB36FE8).commit();
        home = WidgetPanelKit.launchHome();

        WidgetPanelKit.openFromEmptyHome();
        int text = Colors.on(WidgetPanelKit.panelColourOppositeToTheTheme());
        int card = Colors.over(Colors.alpha(text, 0x26), WidgetPanelKit.panelColourOppositeToTheTheme());
        onView(withId(id)).check((button, missing) -> {
            if (missing != null) throw missing;
            WidgetPanelKit.assertBarButtonColours(button, id == R.id.widget_panel_add
                    ? Ui.accent(ganimede.prefs()) : Colors.alpha(text, 0xAA), card);
        });
    }

    @Test
    public void gearOpensLookWithoutColumnsAndColourAndOpacityRestyleThePanelAndAreSaved() throws Exception {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel); // the pop-up is its own window: Espresso's default root moves to it

        onView(withId(R.id.widget_panel_settings)).perform(click());
        onView(withId(R.id.widget_panel_look)).check((look, missing) -> {
            if (missing != null) throw missing;
            assertEquals("only the opacity slider: no columns", 1, WidgetPanelKit.descendantsWithId(look, R.id.settings_slider).size());
        });
        onView(withId(R.id.folder_background_automatic)).check((first, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the first tile (Automatic) is not the chosen one", lastLabel(first).startsWith("\u2713"));
        });
        int before = pageBackground(carousel);

        onView(withId(R.id.folder_background_sky)).perform(scrollTo(), click());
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

    private static String lastLabel(View tile) {
        ViewGroup group = (ViewGroup) tile;
        return ((TextView) group.getChildAt(group.getChildCount() - 1)).getText().toString();
    }

    private static int pageBackground(View carousel) {
        int[] color = new int[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                color[0] = ((GradientDrawable) WidgetPanelKit.pages(carousel).get(0).getBackground()).getColor().getDefaultColor());
        return color[0];
    }

    private void swipeOverTheNotificationRow(boolean leftHanded) throws Exception {
        String favourite = FIXTURE + "/" + FIXTURE + ".Open";
        ganimede.seed().putString("fav", favourite).putBoolean("notif_preview", true)
                .putBoolean("left_handed", leftHanded).commit();
        Shell.run("cmd notification allow_listener " + LISTENER);
        Shell.run("am broadcast -n " + FIXTURE + "/.Post --ei id 71 --es shape s");
        home = WidgetPanelKit.launchHome();

        View home = WidgetPanelKit.capture(R.id.home_screen);
        ViewConditionIdlingResource.await("fixture notification row", home,
                view -> view.findViewById(R.id.home_notice_row) != null);
        onView(withId(R.id.home_notice_row)).perform(swipeLeftOnTheRowText());
        WidgetPanelKit.awaitPanel();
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

    private static void awaitDetached(View panel) {
        ViewConditionIdlingResource.await("widget panel closing", panel, view -> !view.isAttachedToWindow());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    private static void checkWidgetsAreWhole(int expected) {
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            WidgetPanelKit.assertWidgetsAreWhole(carousel, expected);
        });
    }

    /** The panel is the mock's card: 64 dp from the top, at least 54 dp above the bottom, flush with the right edge. */
    private static void checkPanelGeometry() {
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            Rect card = WidgetPanelKit.bounds(WidgetPanelKit.pages(carousel).get(0));
            View root = carousel.getRootView();
            WindowInsets insets = root.getRootWindowInsets();
            float density = root.getResources().getDisplayMetrics().density;
            assertEquals("panel right edge", root.getWidth(), card.right);
            assertEquals("panel top", Math.max(Math.round(WidgetPanelKit.PANEL_TOP_DP * density), insets.getInsets(WindowInsets.Type.statusBars()).top), card.top);
            assertEquals("panel bottom gap", Math.max(Math.round(WidgetPanelKit.PANEL_BOTTOM_GAP_DP * density),
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom), root.getHeight() - card.bottom);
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
        List<View> pages = WidgetPanelKit.pages(carousel);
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
            Rect pageBounds = WidgetPanelKit.bounds(root), headerBounds = WidgetPanelKit.bounds(header), contentBounds = WidgetPanelKit.bounds(content), barBounds = WidgetPanelKit.bounds(bar);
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

    private static View page(int index, int expectedPages) {
        View[] result = new View[1];
        onView(withId(R.id.widget_panel_carousel)).check((carousel, missing) -> {
            if (missing != null) throw missing;
            List<View> pages = WidgetPanelKit.pages(carousel);
            assertEquals("saved pages", expectedPages, pages.size());
            result[0] = pages.get(index);
        });
        return result[0];
    }

    private static String saved(List<Integer> ids) {
        List<String> stored = new ArrayList<>();
        for (int id : ids) stored.add(String.valueOf(id));
        return String.join(",", stored);
    }

    private static boolean fillsScreenWidth(View page) {
        Rect bounds = WidgetPanelKit.bounds(page);
        return page.isAttachedToWindow() && bounds.left == 0 && bounds.right == page.getRootView().getWidth();
    }
}
