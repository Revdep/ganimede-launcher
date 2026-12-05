package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Issue 208: a Settings slider's bar positions (steps from min) and the values they stand for. */
public class SliderStepsTest {
    public static void testCountIsTheStepsFromMinToMax() {
        eq(15, SliderSteps.count(20, 80, 4), "icon size 20..80 dp by 4: 15 steps");
        eq(100, SliderSteps.count(0, 100, 1), "opacity or blur 0..100 %: 100 steps");
        eq(4, SliderSteps.count(1, 5, 1), "columns 1..5: 4 steps");
        eq(33, SliderSteps.count(0, 100, 3), "a max off the step grid: the last whole step, 99");
    }

    public static void testValueIsMinPlusThatManySteps() {
        eq(20, SliderSteps.value(20, 4, 0), "icon size first step: 20");
        eq(44, SliderSteps.value(20, 4, 6), "20 + 6 x 4 = 44");
        eq(80, SliderSteps.value(20, 4, 15), "icon size last step: 80");
        eq(0, SliderSteps.value(0, 1, 0), "opacity first step: 0");
        eq(3, SliderSteps.value(1, 1, 2), "columns third step: 3");
    }

    public static void testIndexIsTheNearestStepWithinTheBar() {
        eq(6, SliderSteps.index(44, 20, 80, 4), "44 dp is step 6");
        eq(0, SliderSteps.index(21, 20, 80, 4), "21: a quarter step, nearest is step 0 (20)");
        eq(1, SliderSteps.index(22, 20, 80, 4), "22: half a step rounds up to step 1 (24)");
        eq(1, SliderSteps.index(23, 20, 80, 4), "23: nearest is step 1 (24)");
        eq(0, SliderSteps.index(12, 20, 80, 4), "under min: the first step");
        eq(15, SliderSteps.index(96, 20, 80, 4), "over max: the last step");
        eq(0, SliderSteps.index(-5, 0, 100, 1), "opacity -5: step 0");
        eq(100, SliderSteps.index(150, 0, 100, 1), "opacity 150: step 100");
        eq(2, SliderSteps.index(3, 1, 5, 1), "columns 3: step 2");
    }

    public static void testEveryStepRoundTrips() {
        for (int i = 0; i <= 15; i++) eq(i, SliderSteps.index(SliderSteps.value(20, 4, i), 20, 80, 4), "icon size step " + i);
    }
}
