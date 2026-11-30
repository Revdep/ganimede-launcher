package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

public class ChoicesTest {
    private static final String[] VALUES = {"a", "b", "c"}, NAMES = {"Alpha", "Beta", "Gamma"};

    public static void testAStoredValueMarksItsChoice() {
        eq(1, Choices.index(VALUES, "b"), "second string");
        eq(2, Choices.index(new int[]{0, 30, 60}, 60), "third number");
    }

    public static void testAValueNoChoiceMatchesMarksNone() {
        eq(-1, Choices.index(VALUES, "z"), "unknown string, not the first choice");
        eq(-1, Choices.index(new int[]{0, 60, 80}, 50), "dim 50: no tile");
        eq(-1, Choices.index(new int[]{-16744320 + 1}, -16744320), "teal accent: no named colour");
    }

    public static void testTheSummaryNamesTheChoiceOrShowsTheStoredValue() {
        eq("Beta", Choices.label(NAMES, VALUES, "b"), "a known value has its name");
        eq("z", Choices.label(NAMES, VALUES, "z"), "an unknown value shows itself, not the first name");
    }
}
