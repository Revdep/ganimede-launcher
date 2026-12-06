package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.lang.reflect.InvocationTargetException;

/** Issue 196 round 2. Contracts for the Android arithmetic to extract in GREEN.
 * Reflection keeps every existing test runnable while the new core entry points are absent;
 * the Android checks also verify that the real views use these rules.
 */
public class ButtonGeometryTest {
    public static void testHomeTargetIsAtLeastFortyEightWithoutChangingTheDrawnSize() {
        for (int size = 40; size <= 80; size += 4) {
            int target = Bricks.target(size);
            eq(size < 48 ? 48 : size, target, "touch target for a " + size + " dp button");
            eq(size, ButtonSize.read(java.util.Map.of("fab_size", size)), "the drawn diameter stays independently selectable");
        }
    }

    public static void testHandleTargetStaysWholeAtEveryPreviewEdgeAndScale() {
        // All coordinates are virtual Home dp. The returned rect is {left, top, right, bottom}.
        for (float scale : new float[]{1, .5f, .625f}) {
            float side = 48 / scale, half = side / 2;
            float[][] cases = {{10, -6, 0, 0}, {390, -6, 400 - side, 0},
                    {10, 806, 0, 800 - side}, {406, 806, 400 - side, 800 - side},
                    {200, 400, 200 - half, 400 - half}};
            for (float[] c : cases) {
                float[] r = (float[]) rule(ButtonPlace.class, "handle",
                        new Class<?>[]{float.class, float.class, float.class, float.class, float.class},
                        c[0], c[1], 400f, 800f, scale);
                eq(4, r.length, "a rectangle has four edges");
                close(c[2], r[0], "left edge clamps the whole target");
                close(c[3], r[1], "top edge clamps the whole target");
                close(c[2] + side, r[2], "right edge");
                close(c[3] + side, r[3], "bottom edge");
                close(48, (r[2] - r[0]) * scale, "48 dp wide on screen");
                close(48, (r[3] - r[1]) * scale, "48 dp high on screen");
                yes(r[0] >= 0 && r[1] >= 0 && r[2] <= 400 && r[3] <= 800, "no clipping at any edge");
            }
        }
    }

    public static void testPullingTheDotResizesInFourDpStepsAndClampsBothWays() {
        // dy is the finger's vertical displacement in unscaled Home dp: up grows, down shrinks.
        float[] dy = {0, -1.9f, -2.1f, -4, -12, -100, 1.9f, 2.1f, 4, 12, 100};
        int[] sizes = {60, 60, 64, 64, 72, 80, 60, 56, 56, 48, 40};
        for (int i = 0; i < dy.length; i++) eq(sizes[i], pull(60, dy[i]), "pull of " + dy[i] + " dp");
        eq(80, pull(80, -100), "upper limit");
        eq(40, pull(40, 100), "lower limit");
        eq(44, pull(40, -4), "can grow away from the lower limit");
        eq(76, pull(80, 4), "can shrink away from the upper limit");
    }

    private static int pull(int size, float dy) {
        return (Integer) rule(ButtonSize.class, "pull", new Class<?>[]{int.class, float.class}, size, dy);
    }

    private static Object rule(Class<?> owner, String name, Class<?>[] signature, Object... args) {
        try {
            return owner.getMethod(name, signature).invoke(null, args);
        } catch (InvocationTargetException e) {
            throw new AssertionError(owner.getSimpleName() + "." + name + " failed", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Missing core rule: " + owner.getSimpleName() + "." + name, e);
        }
    }

    private static void close(float want, float got, String what) {
        yes(Math.abs(want - got) < .001f, what + ": expected " + want + ", got " + got);
    }
}
