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

/**
 * The device's shell (uid shell, what adb runs as) for what the app's process may not do: grant the notification listener,
 * post as another app, read the system's notification list, change a system setting for a test and put it back. Returns once
 * the command has ended.
 */
final class Shell {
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

    /** Puts {@code value} in the system settings' {@code table} under {@code key}; returns what was there ("null": none), for restoreSetting. */
    static String putSetting(String table, String key, String value) {
        String before = run("settings get " + table + " " + key).trim();
        run("settings put " + table + " " + key + " " + value);
        return before;
    }

    /** Puts back what putSetting (or "settings get") returned: that value, or no value at all if there was none. */
    static void restoreSetting(String table, String key, String before) {
        run("settings " + ("null".equals(before) ? "delete " + table + " " + key : "put " + table + " " + key + " " + before));
    }
}
