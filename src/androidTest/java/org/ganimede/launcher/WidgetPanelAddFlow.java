package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Process;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Was e2e/sections/15-widgets.sh: the panel's + opens the picker, a pick lands on the page and in stack, closing detaches it. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetPanelAddFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private ActivityScenario<Activity> home;

    @After
    public void closeHome() {
        if (home != null) home.close();
    }

    @Test
    public void thePlusPicksAWidgetOntoThePageAndTheStackAndClosingDetachesIt() throws Exception {
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        String stopwatch = stopwatchEntry();
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets").commit();
        home = ActivityScenario.launch(new Intent(Intent.ACTION_MAIN).setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".MainActivity"));

        onView(withId(R.id.ganimede_button)).perform(click());
        View panel = capture(R.id.widget_panel);
        ViewConditionIdlingResource.await("widget panel opening", panel, View::isAttachedToWindow);
        assertTrue("an empty panel already has a widget", hostViews(root()).isEmpty());

        onView(withId(R.id.widget_panel_add)).perform(click());
        onData(is(stopwatch)).inRoot(isDialog()).perform(click());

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

    /** The picker's entry for the Pixel Clock's Stopwatch, built as the picker builds it: "app · widget". */
    private String stopwatchEntry() throws PackageManager.NameNotFoundException {
        PackageManager pm = app.getPackageManager();
        for (AppWidgetProviderInfo info : AppWidgetManager.getInstance(app).getInstalledProvidersForProfile(Process.myUserHandle())) {
            String label = String.valueOf(info.loadLabel(pm));
            if (info.provider.getPackageName().equals("com.google.android.deskclock") && label.toLowerCase(Locale.ROOT).contains("stopwatch"))
                return pm.getApplicationLabel(pm.getApplicationInfo(info.provider.getPackageName(), 0)) + " · " + label;
        }
        throw new AssertionError("the Pixel Clock Stopwatch widget is not installed");
    }

    private static View root() {
        return capture(-1);
    }

    private static View capture(int id) {
        View[] result = new View[1];
        onView(id < 0 ? isRoot() : withId(id)).check((view, missing) -> {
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
