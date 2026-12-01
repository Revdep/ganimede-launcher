package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.ganimede.launcher.WidgetPanelKit.Drawing;
import org.ganimede.launcher.WidgetPanelKit.Mark;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.WidgetPages;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** #159. Orchestrator + clearPackageData are configured in build.gradle and tools/instrument.sh. */
@RunWith(AndroidJUnit4.class)
public final class WidgetPanelBarFlow {
    private static final int ACCENT = 0xFFB36FE8, DARK_PANEL = 0xFF151221;
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private ActivityScenario<Activity> home;

    @After public void close() {
        if (home != null) home.close();
        kit.close();
    }

    private void open(int background) {
        open(background, 100, 2);
    }

    private void open(int background, int opacity, int pages) {
        List<Integer> ids = kit.bind(WidgetPanelKit.fixtureProvider("FixedWidget"), pages);
        ganimede.seed().putString("fav", "").putInt("accent", ACCENT)
                .putInt(WidgetPages.BACKGROUND_KEY, background).putInt(WidgetPages.ALPHA_KEY, opacity)
                .putString("stack", ids.stream().map(id -> id + ":112").collect(java.util.stream.Collectors.joining("|"))).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
    }

    @Test public void bottomBarIs60dpHigh() {
        open(DARK_PANEL);
        onView(shown(R.id.widget_panel_bar)).check((view, missing) -> {
            if (missing != null) throw missing;
            dp("bar height", view, 60, view.getHeight());
        });
    }

    @Test public void dotsDraw8dpCirclesAt16dpPitchStarting24dpInsideThePage() {
        open(DARK_PANEL);
        for (int i = 0; i < 2; i++) {
            int index = i;
            onView(dot(i)).check((view, missing) -> {
                if (missing != null) throw missing;
                Mark circle = Drawing.of(view).circle();
                dp("dot drawing width", view, 8, circle.bounds().width());
                dp("dot drawing height", view, 8, circle.bounds().height());
                View page = ancestor(view, R.id.widget_panel_page);
                float left = WidgetPanelKit.bounds(view).left + circle.bounds().left;
                dp("dot left at index " + index, view, 24 + 16 * index,
                        left - WidgetPanelKit.bounds(page).left);
            });
        }
    }

    @Test public void eachDotKeepsA48dpTouchTarget() {
        open(DARK_PANEL);
        for (int i = 0; i < 2; i++) onView(dot(i)).check((view, missing) -> {
            if (missing != null) throw missing;
            dp("dot touch width", view, 48, view.getWidth());
            dp("dot touch height", view, 48, view.getHeight());
            assertTrue("dot is clickable", view.isClickable());
        });
    }

    @Test public void addAndGearHave44dpFilledCirclesAnd48dpTouchTargetsAtTheMockOffsets() {
        open(DARK_PANEL);
        assertButton(R.id.widget_panel_add, 116);
        assertButton(R.id.widget_panel_settings, 64);
    }

    private void assertButton(int id, int fromRight) {
        onView(shown(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            dp("button touch width", view, 48, view.getWidth());
            dp("button touch height", view, 48, view.getHeight());
            Mark circle = Drawing.of(view).circle();
            dp("button drawing width", view, 44, circle.bounds().width());
            dp("button drawing height", view, 44, circle.bounds().height());
            View page = ancestor(view, R.id.widget_panel_page);
            float left = WidgetPanelKit.bounds(view).left + circle.bounds().left;
            // genera-widget.py uses the drawing's LEFT edge (w - 116 / w - 64), not its centre.
            dp("button drawing offset from right", view, fromRight, WidgetPanelKit.bounds(page).right - left);
            assertTrue("button is clickable", view.isClickable());
        });
    }

    @Test public void darkPanelUsesAccentCurrentDotAndPlusAndDimmedWhiteForTheOthers() {
        assertColours(DARK_PANEL, Colors.WHITE);
    }

    @Test public void lightPanelUsesAccentCurrentDotAndPlusAndDimmedInkForTheOthers() {
        assertColours(0xFFFFFFFF, Colors.INK);
    }

    @Test public void transparentDarkPanelKeepsTheButtonDiscsOpaque() {
        assertColours(DARK_PANEL, Colors.WHITE, 0);
    }

    @Test public void transparentLightPanelKeepsTheButtonDiscsOpaque() {
        assertColours(0xFFFFFFFF, Colors.INK, 0);
    }

    private void assertColours(int background, int text) {
        assertColours(background, text, 100);
    }

    private void assertColours(int background, int text, int opacity) {
        open(background, opacity, 2);
        onView(shown(R.id.widget_panel_page)).check((page, missing) -> {
            if (missing != null) throw missing;
            int actual = ((android.graphics.drawable.GradientDrawable) page.getBackground()).getColor().getDefaultColor();
            assertEquals("panel opacity", Math.round(opacity * 2.55f), actual >>> 24);
        });
        assertDotColour(0, ACCENT);
        assertDotColour(1, Colors.alpha(text, 0x44));
        int card = Colors.over(Colors.alpha(text, 0x26), background);
        assertEquals("the composite disc must be opaque", 255, card >>> 24);
        assertButtonColours(R.id.widget_panel_add, ACCENT, card);
        assertButtonColours(R.id.widget_panel_settings, Colors.alpha(text, 0xAA), card);
        onView(dot(1)).perform(click());
        awaitPage(1);
        assertDotColour(0, Colors.alpha(text, 0x44));
        assertDotColour(1, ACCENT);
    }

    @Test public void hoveringEachOfThreeOverlappingDotsTargetsAndOpensItsOwnPage() {
        open(DARK_PANEL, 100, 3);
        for (int i = 0; i < 3; i++) {
            onView(dot(i)).perform(hoverCircle());
            for (int j = 0; j < 3; j++) {
                boolean expected = i == j;
                onView(dot(j)).check((view, missing) -> {
                    if (missing != null) throw missing;
                    assertEquals("only the closest dot receives hover", expected, view.isHovered());
                });
            }
            String name = "Pagina " + (i + 1) + " di 3";
            onView(dot(i)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("hovered TalkBack target", name,
                        String.valueOf(view.createAccessibilityNodeInfo().getContentDescription()));
            }).perform(WidgetPanelKit.accessibility(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));
            awaitPage(i);
        }
    }

    private static ViewAction hoverCircle() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return allOf(withId(R.id.widget_panel_dot), isDisplayed()); }
            @Override public String getDescription() { return "hover over the real circle through its parent's native dispatch"; }
            @Override public void perform(UiController ui, View view) {
                Mark circle = Drawing.of(view).circle();
                long now = SystemClock.uptimeMillis();
                MotionEvent event = MotionEvent.obtain(now, now, MotionEvent.ACTION_HOVER_MOVE,
                        view.getLeft() + circle.bounds().centerX(), view.getTop() + circle.bounds().centerY(), 0);
                event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                try { assertTrue("hover was dispatched", ((View) view.getParent()).dispatchGenericMotionEvent(event)); }
                finally { event.recycle(); }
                ui.loopMainThreadUntilIdle();
            }
        };
    }

    private static void assertDotColour(int index, int color) {
        onView(dot(index)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("dot colour including opacity", color, Drawing.of(view).circle().paint().getColor());
        });
    }

    private static void assertButtonColours(int id, int glyphColor, int cardColor) {
        onView(shown(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            WidgetPanelKit.assertBarButtonColours(view, glyphColor, cardColor);
        });
    }

    @Test @SdkSuppress(minSdkVersion = 29) // Public Paint shadow getters start at API 29.
    public void bottomControlsHaveNoHaloOrElevationShadow() {
        open(DARK_PANEL);
        for (int id : new int[]{R.id.widget_panel_add, R.id.widget_panel_settings})
            onView(shown(id)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("no elevation shadow", 0f, view.getZ(), 0f);
                Drawing drawing = Drawing.of(view);
                assertFalse("control draws vectors", drawing.marks.isEmpty());
                for (Mark mark : drawing.marks) assertEquals("no Paint shadow/halo", 0f, mark.paint().getShadowLayerRadius(), 0f);
            });
        for (int i = 0; i < 2; i++) onView(dot(i)).check((view, missing) -> {
            if (missing != null) throw missing;
            if (view instanceof TextView text) assertEquals("no text shadow", 0f, text.getShadowRadius(), 0f);
            for (Mark mark : Drawing.of(view).marks) assertEquals("no dot halo", 0f, mark.paint().getShadowLayerRadius(), 0f);
        });
    }

    @Test public void talkBackNamesAndDotNavigationStayAvailable() {
        open(DARK_PANEL);
        for (int i = 0; i < 2; i++) {
            String name = "Pagina " + (i + 1) + " di 2";
            onView(dot(i)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals(name, String.valueOf(view.createAccessibilityNodeInfo().getContentDescription()));
                assertTrue("TalkBack can click the dot", view.createAccessibilityNodeInfo().isClickable());
            });
        }
        assertName(R.id.widget_panel_add, "Aggiungi widget");
        assertName(R.id.widget_panel_settings, "Impostazioni");
        onView(dot(1)).perform(click());
        awaitPage(1);
        onView(dot(0)).perform(click());
        awaitPage(0);
    }

    private static void assertName(int id, String expected) {
        onView(shown(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TalkBack name", expected, String.valueOf(view.createAccessibilityNodeInfo().getContentDescription()));
            assertTrue("TalkBack can click the button", view.createAccessibilityNodeInfo().isClickable());
        });
    }

    private static void awaitPage(int index) {
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        ViewConditionIdlingResource.await("bar destination page " + index, carousel, v -> {
            View page = WidgetPanelKit.pages(v).get(index);
            return WidgetPanelKit.bounds(page).right == v.getRootView().getWidth();
        });
        onView(dot(index)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("current page dot is selected", view.isSelected());
        });
    }

    private static Matcher<View> shown(int id) { return allOf(withId(id), isDisplayed()); }

    private static Matcher<View> dot(int index) {
        return allOf(shown(R.id.widget_panel_dot), new BoundedMatcher<View, View>(View.class) {
            @Override protected boolean matchesSafely(View view) {
                return view.getParent() instanceof ViewGroup group && group.indexOfChild(view) == index;
            }
            @Override public void describeTo(Description d) { d.appendText("dot index " + index); }
        });
    }

    private static View ancestor(View view, int id) {
        while (view.getId() != id && view.getParent() instanceof View parent) view = parent;
        assertEquals("owning page", id, view.getId());
        return view;
    }

    private static void dp(String message, View view, float expected, float px) {
        assertEquals(message + " (dp)", expected, px / view.getResources().getDisplayMetrics().density,
                1f / view.getResources().getDisplayMetrics().density); // one physical pixel for rounding
    }
}
