package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.Condition;
import androidx.test.uiautomator.UiDevice;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Notifications as the system has them, through the shell: Ganimede's listener access, posts by the shell (package
 * com.android.shell, label "Shell"), the Clock app's timer and the fixture app (e2e/fixture, installed by tools/instrument.sh).
 */
final class Notifications {
    static final String FIXTURE = "org.ganimede.fixture";
    static final String LISTENER = GanimedeRule.PKG + "/" + GanimedeRule.PKG + ".NotifService";

    private Notifications() {}

    /**
     * Access granted and Android bound to the listener: the setting alone is not enough (e2e/lib.sh notif_on, run
     * 46130905709: granted, never bound). Android binds again on a fresh grant: a grant left unbound is taken back and made
     * again, once.
     */
    static void listenerOn() {
        Shell.run("cmd notification allow_listener " + LISTENER);
        if (waitForSystem(Notifications::bound)) return;
        Shell.run("cmd notification disallow_listener " + LISTENER);
        Shell.run("cmd notification allow_listener " + LISTENER);
        awaitSystem(() -> "the notification listener was not bound after two grants", Notifications::bound);
    }

    static void listenerOff() {
        Shell.run("cmd notification disallow_listener " + LISTENER);
        awaitSystem(() -> "the notification listener is still bound after access went off", () -> !bound());
    }

    /** UiAutomator owns waits for state outside the app (the system notification service). */
    static void awaitSystem(Supplier<String> failure, BooleanSupplier ready) {
        assertTrue(failure.get(), waitForSystem(ready));
    }

    private static boolean waitForSystem(BooleanSupplier ready) {
        Condition<UiDevice, Boolean> condition = device -> ready.getAsBoolean();
        return UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).wait(condition, 15_000);
    }

    /** Android lists Ganimede's listener among the live ones (bound, not only allowed). */
    static boolean bound() {
        String d = Shell.run("dumpsys notification");
        int from = d.indexOf("Live notification listeners"), to = d.indexOf("Snoozed notification listeners", Math.max(from, 0));
        return from >= 0 && d.substring(from, to < 0 ? d.length() : to).contains("NotifService");
    }

    /** A notification of the shell with this title, tag and one word of text (the shell sends one word). */
    static void post(String title, String tag, String word) {
        Shell.run("cmd notification post -t " + title + " " + tag + " " + word);
        awaitSystem(() -> "the shell's notification " + tag + " is not listed", () -> listed(tag));
    }

    /** The system still lists a notification with this tag. */
    static boolean listed(String tag) {
        return Shell.run("dumpsys notification").contains("tag=" + tag + " ");
    }

    /** A 15-minute Clock timer, waited until Android lists its notification; noClock takes it away. */
    static void timer() {
        Shell.run("am start -a android.intent.action.SET_TIMER --ei android.intent.extra.alarm.LENGTH 900 --ez android.intent.extra.alarm.SKIP_UI true");
        awaitSystem(() -> "the Clock timer's notification is not listed", Notifications::timerUp);
    }

    static boolean timerUp() {
        for (String line : Shell.run("dumpsys notification").split("\n"))
            if (line.matches(".*pkg=com\\.google\\.android\\.deskclock.*Timers.*")) return true;
        return false;
    }

    /**
     * The Clock app stopped with its timers deleted. A force-stop is not enough: the next timer intent starts the app again and
     * it re-arms the timers it saved, so an earlier test's timer rings mid-test (e2e/lib.sh noclock).
     */
    static void noClock() {
        Shell.run("pm clear com.google.android.deskclock");
    }

    /** The fixture's Post receiver (one chat notification), with its extras: "--ei id 1", "--es shape s", "--ez cancel true". */
    static void fixture(String extras) {
        Shell.run("am broadcast -n " + FIXTURE + "/.Post " + extras);
    }

    /** The system's active list (not the snoozed or the archived ones) holds a notification of this package, any id (-1) or that one. */
    static boolean active(String pkg, int id) {
        boolean in = false;
        String want = ".*pkg=" + pkg.replace(".", "\\.") + " user=\\S* id=" + (id < 0 ? "\\S*" : String.valueOf(id)) + " .*";
        for (String line : Shell.run("dumpsys notification").split("\n")) {
            if (line.startsWith("  Notification List:")) { in = true; continue; }
            if (in && line.matches("  \\S.*")) return false; // the next section
            if (in && line.matches(want)) return true;
        }
        return false;
    }

    /** The fixture's chat notification posted (its extras as above), waited until the system lists one of the fixture's. */
    static void voice(String extras) {
        fixture(extras);
        awaitSystem(() -> "the fixture's notification is not listed", () -> Shell.run("dumpsys notification").contains("pkg=" + FIXTURE));
    }
}
