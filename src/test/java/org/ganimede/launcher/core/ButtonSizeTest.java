package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import java.util.Map;

/** Issue 196, approved variant 1b. Expected API: ButtonSize.read(Map), ButtonSize.step(int, int direction). */
public class ButtonSizeTest {
    public static void testStartsAtSixtyAndKeepsExistingInstalls() {
        eq(60, ButtonSize.read(Map.of()), "without fab_size an existing install keeps its 60 dp button");
        eq(60, ButtonSize.read(Map.of("fab", true, "fab_icon", "colour")), "other button keys do not change the default");
        eq(76, ButtonSize.read(Map.of("fab_size", 76)), "saved size is read");
    }

    public static void testStepsFourWithinFortyAndEighty() {
        // 60+4=64, 60-4=56; ten increments from 40 reach 80 and further increments stop there.
        eq(64, ButtonSize.step(60, 1), "plus");
        eq(56, ButtonSize.step(60, -1), "minus");
        int size = 40;
        for (int i = 1; i <= 10; i++) {
            size = ButtonSize.step(size, 1);
            eq(40 + i * 4, size, "each held-plus tick is four dp");
        }
        eq(80, ButtonSize.step(80, 1), "plus clamps at 80");
        eq(40, ButtonSize.step(40, -1), "minus clamps at 40");
        for (int i = 1; i <= 10; i++) {
            size = ButtonSize.step(size, -1);
            eq(80 - i * 4, size, "each held-minus tick is four dp");
        }
        eq(40, ButtonSize.read(Map.of("fab_size", 20)), "reading clamps below 40");
        eq(80, ButtonSize.read(Map.of("fab_size", 100)), "reading clamps above 80");
    }
}
