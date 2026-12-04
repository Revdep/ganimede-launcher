package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;

import android.app.Activity;
import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.text.Layout;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * #178, in the terms of issue 194 (Fader A): the real column of the favourites (its label, the size's value, − and +, the
 * place and the four arrows) on a 360 dp phone window, including Android's 200% font setting.
 */
@RunWith(AndroidJUnit4.class)
public final class PositionRowFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;
    private String previousFontScale;

    @Before public void saveFontScale() {
        previousFontScale = Shell.run("settings get system font_scale").trim();
    }

    @After public void restore() {
        try {
            if (settings != null) settings.close();
        } finally {
            if (previousFontScale != null) fontScale(previousFontScale);
        }
    }

    @Test public void italianAtDefaultFont() { position("it", 1.0f); }
    @Test public void italianAtLargestFont() { position("it", 2.0f); }
    @Test public void englishAtDefaultFont() { position("en", 1.0f); }
    @Test public void englishAtLargestFont() { position("en", 2.0f); }

    @Test public void italianButtonMoreKeepsTitleAndSummaryWholeAtLargestFont() {
        fontScale("2.0");
        assertTrue(ganimede.seed().commit());
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        settings.onActivity(activity -> activity.getWindow().setLayout(
                Math.min(activity.getWindow().getDecorView().getWidth(),
                        Math.round(360 * activity.getResources().getDisplayMetrics().density)), -1));
        onView(withId(R.id.settings_button)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.button_more));
        onView(withId(R.id.button_more)).perform(scrollTo()).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("real Android font scale", 2f, view.getResources().getConfiguration().fontScale, .001f);
            assertTrue("real phone window at most 360 dp", view.getRootView().getWidth()
                    <= Math.round(360 * view.getResources().getDisplayMetrics().density) + 1);
            List<TextView> texts = WidgetPanelKit.descendants(view, TextView.class);
            assertEquals("title, summary and chevron", 3, texts.size());
            TextView title = texts.get(0), summary = texts.get(1);
            assertEquals("Altro per Pulsante Ganimede", title.getText().toString());
            assertEquals("Icona · Gesti", summary.getText().toString());
            assertTextFits(title, Locale.ITALIAN);
            assertTextFits(summary, Locale.ITALIAN);
            assertTrue("at 360 dp / 200% font the summary gets its own line",
                    WidgetPanelKit.bounds(summary).top >= WidgetPanelKit.bounds(title).bottom);
        });
    }

    private void position(String language, float scale) {
        fontScale(Float.toString(scale));
        assertTrue(ganimede.seed().putString("lang", language).commit());
        settings = SettingsPress.openCustomize();
        // Resize the actual window, so a wide CI device cannot mask the phone regression.
        settings.onActivity(activity -> activity.getWindow().setLayout(
                Math.min(activity.getWindow().getDecorView().getWidth(),
                        Math.round(360 * activity.getResources().getDisplayMetrics().density)), -1));
        onView(withId(R.id.settings_brick_apps)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_value));
        onView(withId(R.id.settings_position_value)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("regression runs at phone width", view.getRootView().getWidth()
                    <= Math.round(360 * view.getResources().getDisplayMetrics().density) + 1);
        });

        onView(withId(R.id.magnet_title)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the requested font scale reached the real view", scale,
                    view.getResources().getConfiguration().fontScale, 0.001f);
            assertEquals("the requested language is in use", language.equals("it") ? "Icone" : "Icons",
                    ((TextView) view).getText().toString());
            assertTextFits((TextView) view, Locale.forLanguageTag(language));
        });
        onView(withId(R.id.magnet_size_value)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the size has its own readable width", 1, ((TextView) view).getLineCount());
            assertTextFits((TextView) view, Locale.forLanguageTag(language));
        });
        // The 96 dp column scrolls at the largest font: each control is scrolled to, then checked whole; the overlap is
        // checked in the column's own (unscrolled) coordinates.
        List<Rect> targets = new ArrayList<>();
        int[] buttons = {R.id.magnet_size_minus, R.id.magnet_size_plus, R.id.settings_position_left, R.id.settings_position_up,
                R.id.settings_position_down, R.id.settings_position_right};
        for (int id : buttons) onView(withId(id)).perform(scrollTo()).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            int minimum = Math.round(48 * view.getResources().getDisplayMetrics().density);
            assertTrue("48 dp wide touch target", view.getWidth() >= minimum);
            assertTrue("48 dp high touch target", view.getHeight() >= minimum);
            assertTrue("the button is actionable", view.isClickable() && view.isEnabled());
            Rect bounds = assertFullyVisible(view);
            for (View up = view; up.getParent() instanceof View parent; up = parent)
                if (parent instanceof ScrollView scroll) bounds.offset(0, scroll.getScrollY());
            for (Rect other : targets) assertFalse("touch targets do not overlap", Rect.intersects(bounds, other));
            targets.add(bounds);
        });
        onView(withId(R.id.settings_position_value)).perform(scrollTo()).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTextFits((TextView) view, Locale.forLanguageTag(language)); // it may wrap in the narrow column, between words
        });
    }

    private static void assertTextFits(TextView view, Locale locale) {
        Layout layout = view.getLayout();
        assertNotNull("text has a layout", layout);
        assertTrue("text is not empty", view.length() > 0);
        assertTrue("at least one line", layout.getLineCount() > 0);
        assertEquals("every character is laid out", view.length(), layout.getLineEnd(layout.getLineCount() - 1));
        BreakIterator words = BreakIterator.getWordInstance(locale);
        words.setText(view.getText().toString());
        int width = view.getWidth() - view.getTotalPaddingLeft() - view.getTotalPaddingRight();
        for (int line = 0; line < layout.getLineCount(); line++) {
            assertEquals("no hidden text", 0, layout.getEllipsisCount(line));
            assertTrue("line fits horizontally", layout.getLineWidth(line) <= width + 1);
            if (line + 1 < layout.getLineCount()) assertTrue("line " + line + " ends inside a word: " + view.getText(),
                    words.isBoundary(layout.getLineEnd(line)));
        }
        assertTrue("all lines fit vertically", layout.getHeight()
                <= view.getHeight() - view.getTotalPaddingTop() - view.getTotalPaddingBottom());
        assertFullyVisible(view);
    }

    private static Rect assertFullyVisible(View view) {
        Rect bounds = WidgetPanelKit.bounds(view), visible = new Rect();
        assertTrue("view has visible bounds", view.getLocalVisibleRect(visible));
        assertEquals("the whole view is visible", new Rect(0, 0, view.getWidth(), view.getHeight()), visible);
        assertTrue("inside the real window", WidgetPanelKit.bounds(view.getRootView()).contains(bounds));
        return bounds;
    }

    private void fontScale(String value) {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        FontScaleIdle idle = new FontScaleIdle(app, value.equals("null") ? 1f : Float.parseFloat(value));
        app.registerComponentCallbacks(idle);
        IdlingRegistry.getInstance().register(idle);
        try {
            Shell.run(value.equals("null") ? "settings delete system font_scale" : "settings put system font_scale " + value);
            onIdle();
        } finally {
            IdlingRegistry.getInstance().unregister(idle);
            app.unregisterComponentCallbacks(idle);
        }
    }

    /** Wait for Android's configuration event, without polling or sleeps. */
    private static final class FontScaleIdle implements IdlingResource, ComponentCallbacks {
        private final Context app;
        private final float scale;
        private ResourceCallback callback;
        FontScaleIdle(Context app, float scale) { this.app = app; this.scale = scale; }
        @Override public String getName() { return "font scale " + scale; }
        @Override public boolean isIdleNow() {
            return Math.abs(app.getResources().getConfiguration().fontScale - scale) < 0.001f;
        }
        @Override public void registerIdleTransitionCallback(ResourceCallback callback) { this.callback = callback; }
        @Override public void onConfigurationChanged(Configuration config) {
            if (callback != null && isIdleNow()) callback.onTransitionToIdle();
        }
        @Override public void onLowMemory() {}
    }
}
