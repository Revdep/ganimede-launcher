package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.VectorDrawable;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/**
 * Issue 245, point a: the break reminder ("È ora di una pausa?") puts Ganimede's flat silhouette in the status bar, the 24 dp
 * vector ic_stat_ganimede, no longer the app icon's themed layer (108 dp, toned: a smudge at 24 dp). The real BreakReceiver
 * posts it; the system's list of the app's own notifications gives it back. Its colours are core IdentityIconsTest.
 */
@RunWith(AndroidJUnit4.class)
public final class BreakReminderFlow {
    private static final int REMINDER = 7; // BreakReceiver's notification id

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void reminderUsesTheFlatSilhouette() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        if (Build.VERSION.SDK_INT >= 33) Shell.run("pm grant " + GanimedeRule.PKG + " android.permission.POST_NOTIFICATIONS");
        NotificationManager notifications = app.getSystemService(NotificationManager.class);
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> new BreakReceiver().onReceive(app,
                    new Intent(app, BreakReceiver.class).putExtra("label", "Chrome").putExtra("min", 15)));
            Notifications.awaitSystem(() -> "the break reminder was not posted", () -> reminder(notifications) != null);
            int icon = reminder(notifications).getNotification().getSmallIcon().getResId();
            assertEquals("the reminder's status-bar icon", "ic_stat_ganimede", app.getResources().getResourceEntryName(icon));
            Drawable drawn = app.getDrawable(icon);
            assertTrue("the status-bar icon is a vector: " + drawn, drawn instanceof VectorDrawable);
            float dp = app.getResources().getDisplayMetrics().density;
            assertEquals("the status-bar icon is 24 dp wide", 24 * dp, drawn.getIntrinsicWidth(), 1);
            assertEquals("the status-bar icon is 24 dp high", 24 * dp, drawn.getIntrinsicHeight(), 1);
        } finally {
            notifications.cancel(REMINDER);
        }
    }

    private static StatusBarNotification reminder(NotificationManager notifications) {
        return Arrays.stream(notifications.getActiveNotifications()).filter(n -> n.getId() == REMINDER).findFirst().orElse(null);
    }
}
