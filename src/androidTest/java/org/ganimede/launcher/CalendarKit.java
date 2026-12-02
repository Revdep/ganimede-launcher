package org.ganimede.launcher;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.CalendarContract;

import androidx.test.platform.app.InstrumentationRegistry;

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

    /** An event starting {@code fromNow} minutes from now (negative: already started) and lasting {@code minutes}. */
    void event(String title, long fromNow, long minutes) {
        long start = System.currentTimeMillis() + fromNow * MINUTE;
        asShell(() -> {
            ContentValues v = new ContentValues();
            v.put(CalendarContract.Events.CALENDAR_ID, calendar);
            v.put(CalendarContract.Events.TITLE, title);
            v.put(CalendarContract.Events.DTSTART, start);
            v.put(CalendarContract.Events.DTEND, start + minutes * MINUTE);
            v.put(CalendarContract.Events.EVENT_TIMEZONE, "UTC");
            assertTrue("the calendar provider refused " + title, resolver.insert(CalendarContract.Events.CONTENT_URI, v) != null);
        });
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
