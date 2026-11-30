package org.ganimede.launcher;

import static org.junit.Assert.fail;

import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import androidx.test.platform.app.InstrumentationRegistry;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The device's shell (uid shell, what adb runs as) for what the app's process may not do: grant the notification listener,
 * post as another app, read the system's notification list. Returns once the command has ended.
 */
final class Shell {
    private static final long WAIT_MS = 15_000, POLL_MS = 100;

    private Shell() {}

    /** Runs the command and returns what it printed. */
    static String run(String command) {
        ParcelFileDescriptor out = InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);
        try (InputStream in = new FileInputStream(out.getFileDescriptor())) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(command, e);
        } finally {
            try {
                out.close();
            } catch (IOException ignored) { // the output was read whole, or the exception above says why not
            }
        }
    }

    /**
     * Checks state that tells no event to the test (the system's lists, the files a background thread writes, the screen's
     * pixels), off the main thread, until it holds; after 15 s fails with `failure`, read then.
     */
    static void until(Supplier<String> failure, BooleanSupplier holds) {
        until(WAIT_MS, failure, holds);
    }

    /** The same, for a state reached in a known longer time (a copy given up after its time limit). */
    static void until(long ms, Supplier<String> failure, BooleanSupplier holds) {
        long end = SystemClock.uptimeMillis() + ms;
        while (!holds.getAsBoolean()) {
            if (SystemClock.uptimeMillis() > end) fail(failure.get() + " (waited " + ms / 1000 + " s)");
            SystemClock.sleep(POLL_MS);
        }
    }
}
