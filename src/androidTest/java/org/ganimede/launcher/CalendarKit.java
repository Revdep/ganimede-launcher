package org.ganimede.launcher;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.CalendarContract;
import android.view.View;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;

import java.util.regex.Pattern;

import static org.junit.Assert.assertTrue;

/**
 * Real calendar events for the flows (issue 111), in a LOCAL calendar of the device's own provider, deleted on close
 * (clearPackageData does not clear the provider). No test APK permission: the process adopts the shell's identity
 * (the shell holds WRITE_CALENDAR) only while it writes. The app's READ_CALENDAR is granted with `pm grant`, which does
 * not restart it. Titles are invented here ("Test event n").
 */
final class CalendarKit implements AutoCloseable {
    private static final String ACCOUNT = "ganimede-test";
    private static final long MINUTE = 60_000L;
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final ContentResolver resolver = app.getContentResolver();
    private long calendar;

    /**
     * Contract for the dev (no AndroidX in the app): once Outlook (or the Settings preview, on preview_event) has applied a
     * read of the CALENDAR thread to the section, the section's tag is the Integer number of events read (0 included) and
     * the section is laid out again (requestLayout). Null until the first read ends. Waits for that read and its layout
     * (Fit runs after every layout, before this wait wakes: its listener was added first).
     */
    static void awaitRead(View section) {
        ViewConditionIdlingResource.await("the calendar read applied to the section and laid out", section,
                v -> v.getTag() instanceof Integer && !v.getRootView().isLayoutRequested());
    }

    /** The app may read the calendar: what a person grants from Settings. */
    static void grantRead() {
        Shell.run("pm grant " + GanimedeRule.PKG + " android.permission.READ_CALENDAR");
    }

    CalendarKit() {
        asShell(() -> {
            ContentValues v = new ContentValues();
            v.put(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT);
            v.put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL);
            v.put(CalendarContract.Calendars.NAME, ACCOUNT);
            v.put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "Test calendar");
            v.put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF3F8EF7);
            v.put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER);
            v.put(CalendarContract.Calendars.OWNER_ACCOUNT, ACCOUNT);
            v.put(CalendarContract.Calendars.VISIBLE, 1);
            v.put(CalendarContract.Calendars.SYNC_EVENTS, 1);
            Uri made = resolver.insert(local(CalendarContract.Calendars.CONTENT_URI), v);
            assertTrue("the calendar provider refused the test calendar", made != null);
            calendar = ContentUris.parseId(made);
        });
    }

    /** An event starting {@code fromNow} minutes from now (negative: already started) and lasting {@code minutes}: its id. */
    long event(String title, long fromNow, long minutes) {
        long start = System.currentTimeMillis() + fromNow * MINUTE;
        long[] id = new long[1];
        asShell(() -> {
            ContentValues v = new ContentValues();
            v.put(CalendarContract.Events.CALENDAR_ID, calendar);
            v.put(CalendarContract.Events.TITLE, title);
            v.put(CalendarContract.Events.DTSTART, start);
            v.put(CalendarContract.Events.DTEND, start + minutes * MINUTE);
            v.put(CalendarContract.Events.EVENT_TIMEZONE, "UTC");
            Uri made = resolver.insert(CalendarContract.Events.CONTENT_URI, v);
            assertTrue("the calendar provider refused " + title, made != null);
            id[0] = ContentUris.parseId(made);
        });
        return id[0];
    }

    /** n events an hour apart from an hour from now, 30 minutes each, titled "Test event 1".."Test event n": their ids. */
    long[] events(int n) {
        long[] ids = new long[n];
        for (int i = 1; i <= n; i++) ids[i - 1] = event("Test event " + i, 60L * i, 30);
        return ids;
    }

    /**
     * The system's Calendar permission request (the permission controller, another app: UI Automator) is on screen;
     * Back answers it with a refusal, so the next test of the class starts with no dialog over the app.
     */
    static void awaitPermissionRequestAndRefuse() {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        assertTrue("no system permission request opened, the screen was:\n" + Picker.screen(),
                device.wait(Until.hasObject(By.pkg(Pattern.compile(".*permissioncontroller"))), 10_000));
        device.pressBack();
        assertTrue("the permission request did not close", device.wait(Until.gone(By.pkg(Pattern.compile(".*permissioncontroller"))), 10_000));
    }

    @Override public void close() {
        asShell(() -> resolver.delete(local(CalendarContract.Calendars.CONTENT_URI),
                CalendarContract.Calendars.ACCOUNT_NAME + "=?", new String[]{ACCOUNT}));
    }

    private static Uri local(Uri base) {
        return base.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT)
                .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build();
    }

    private static void asShell(Runnable work) {
        android.app.UiAutomation ui = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        ui.adoptShellPermissionIdentity("android.permission.WRITE_CALENDAR", "android.permission.READ_CALENDAR");
        try {
            work.run();
        } finally {
            ui.dropShellPermissionIdentity();
        }
    }
}
