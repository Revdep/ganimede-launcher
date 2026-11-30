package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The notification pop-up of List (the home menu's “Notifiche”), its cards, and the voice-note players in them. Black box: the
 * pop-up's title, its cards' texts and the players' descriptions, as TalkBack reads them; the kept notes as files in the app's
 * no-backup storage.
 */
final class NoticePopup {
    static final String CLEAR = "Cancella tutte", PLAY = "Riproduci il messaggio vocale", PAUSE = "Pausa";
    private final Finger finger;
    private final Home home;
    private View window; // the pop-up open now

    NoticePopup(Finger finger) {
        this.finger = finger;
        home = new Home(finger);
    }

    /**
     * The List home with these prefs, Ganimede's listener bound, and no notification left from an earlier test: the pop-up's
     * Clear all, the Clock app's timers, and every kept note gone (a chat held for the summary keeps its notes until the hold
     * ends: access taken away and given back deletes them, the app's own way).
     */
    void start(GanimedeRule ganimede, android.content.SharedPreferences.Editor prefs) throws InterruptedException {
        assertTrue(prefs.commit());
        ganimede.launchHome();
        Notifications.listenerOn();
        wipe();
        if (kept() > 0) {
            Notifications.listenerOff();
            awaitKept("access off", 0);
            Notifications.listenerOn();
        }
        awaitKept("before the test", 0);
    }

    /** Opens the pop-up from the home menu and waits until it has the focus. */
    View open() throws InterruptedException {
        home.menu("Notifiche");
        Windows.until(() -> "the pop-up did not open", () -> {
            window = Windows.popupWhere(v -> v instanceof TextView && (((TextView) v).getText().toString().startsWith("Notifiche  ·")
                    || "Nessuna notifica".contentEquals(((TextView) v).getText())));
            return window != null && window.hasWindowFocus();
        });
        return window;
    }

    /**
     * The pop-up is a snapshot taken when it opens, and Android can list a post before the listener's throttled read has
     * reached Ganimede: opened again until it shows the text (10 s), and left open.
     */
    void expect(String text) throws InterruptedException {
        long end = SystemClock.uptimeMillis() + 10_000;
        while (true) {
            open();
            if (Windows.onMain(() -> Windows.hasPrefix(window, text))) return;
            if (SystemClock.uptimeMillis() > end) fail("the pop-up doesn't show “" + text + "”");
            close();
        }
    }

    View window() { return window; }

    /** Back, once the pop-up has the focus; waits until it is gone. */
    void close() throws InterruptedException {
        View w = window;
        Windows.until(() -> "the pop-up never got the focus", w::hasWindowFocus);
        finger.back();
        Windows.until(() -> "Back did not close the pop-up", () -> !w.isAttachedToWindow());
    }

    /** Taps the text in the pop-up. */
    void tap(String text) throws InterruptedException {
        View w = window;
        float[] c = Windows.centreAtRest(() -> Windows.texts(w, text).get(0));
        finger.tap(c[0], c[1]);
    }

    /** Every clearable notification away, through the pop-up's own button; the Clock app's timers too. */
    void wipe() throws InterruptedException {
        open();
        if (Windows.onMain(() -> Windows.hasPrefix(window, CLEAR))) {
            View w = window;
            tap(CLEAR);
            Windows.until(() -> "Cancella tutte did not close the pop-up", () -> !w.isAttachedToWindow());
        } else close();
        Notifications.noClock();
        // the system cancels them a moment later: a post right after would find the old one still listed (a stale pop-up)
        Shell.until(() -> "the fixture's notifications are still listed after Clear all", () -> !Notifications.active(Notifications.FIXTURE, -1));
    }

    /** Main thread: each player's label under root, in order: “Messaggio vocale”, or its time (“0:03 / 0:30”) once loaded. */
    static List<String> players(View root) {
        List<String> out = new ArrayList<>();
        for (View v : Windows.all(root, x -> x instanceof TextView
                && ((TextView) x).getText().toString().matches("Messaggio vocale|Caricamento…|[0-9]+:[0-9]{2} / [0-9]+:[0-9]{2}")))
            out.add(String.valueOf(((TextView) v).getText()));
        return out;
    }

    /** Main thread: each player's play/pause button under root, in order. */
    static List<View> buttons(View root) {
        return Windows.all(root, v -> PLAY.contentEquals(String.valueOf(v.getContentDescription())) || PAUSE.contentEquals(String.valueOf(v.getContentDescription())));
    }

    /** Main thread: the length (“0:30”) of the note playing under root, its button on Pause; null when none plays. */
    static String playing(View root) {
        for (View b : buttons(root)) {
            if (!PAUSE.contentEquals(String.valueOf(b.getContentDescription()))) continue;
            for (View t : Windows.all((View) b.getParent(), x -> x instanceof TextView)) {
                String s = String.valueOf(((TextView) t).getText());
                if (s.contains(" / ")) return s.substring(s.indexOf(" / ") + 3);
            }
        }
        return null;
    }

    /** Taps the i-th player's button (0-based) under the window, as found now. */
    void tapPlayer(Supplier<View> root, int i) throws InterruptedException {
        float[] c = Windows.centreAtRest(() -> {
            List<View> b = buttons(root.get());
            assertTrue("no player " + (i + 1) + ": players " + players(root.get()), b.size() > i);
            return b.get(i);
        });
        finger.tap(c[0], c[1]);
    }

    /** Taps the i-th player and waits until its note (that long) plays; then taps again and waits until nothing plays. */
    void playAndPause(String where, Supplier<View> root, int i, String length) throws InterruptedException {
        tapPlayer(root, i);
        Windows.until(() -> where + ": note " + (i + 1) + " does not play, playing " + playing(root.get()), () -> length.equals(playing(root.get())));
        tapPlayer(root, i);
        Windows.until(() -> where + ": note " + (i + 1) + " did not pause", () -> playing(root.get()) == null);
    }

    /** Long-press on the card with this text until the message opens on its own; returns that window. */
    View longPress(String text) throws InterruptedException {
        View list = window;
        float[] c = Windows.centreAtRest(() -> Windows.texts(list, text).get(0));
        finger.down(c[0], c[1]);
        View[] one = {null};
        Windows.until(() -> "the long-press on “" + text + "” did not open the message", () -> {
            one[0] = Windows.popupWith("Apri");
            return one[0] != null && one[0] != list;
        });
        finger.still();
        finger.up();
        Windows.until(() -> "the message never got the focus", one[0]::hasWindowFocus);
        return one[0];
    }

    /** Back from the message on its own to the pop-up, then Back closes the pop-up. */
    void closeBoth(View one) throws InterruptedException {
        finger.back();
        Windows.until(() -> "Back did not close the message", () -> !one.isAttachedToWindow());
        close();
    }

    /** The voice notes the app keeps (no_backup/voice), halves included. */
    static int kept() {
        File[] f = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getNoBackupFilesDir(), "voice").listFiles();
        return f == null ? 0 : f.length;
    }

    static void awaitKept(String what, int n) {
        awaitKept(what, n, 10_000);
    }

    static void awaitKept(String what, int n, long ms) {
        Shell.until(ms, () -> what + ": kept notes " + kept() + ", not " + n, () -> kept() == n);
    }
}
