package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/** Undo in the home-screen editor: one step per gesture, however many small changes the gesture made. */
public class HistoryTest {
    public static void testNothingToUndoAtFirst() {
        yes(!new History<>("a", 10, 700).canUndo(), "a fresh history has no steps");
    }

    public static void testChangesCloseTogetherAreOneStep() {
        History<String> h = new History<>("a", 10, 700);
        h.changed("b", 1000);
        h.changed("c", 1060); // the same drag, a moment later
        h.changed("d", 1500);
        eq("a", h.undo(2000), "one undo takes the whole drag back");
        yes(!h.canUndo(), "and nothing is left");
    }

    public static void testAPauseStartsANewStep() {
        History<String> h = new History<>("a", 10, 700);
        h.changed("b", 1000);
        h.changed("c", 3000);
        eq("b", h.undo(4000), "the second gesture first");
        eq("a", h.undo(4100), "then the first");
    }

    public static void testTheSameStateIsNotAStep() {
        History<String> h = new History<>("a", 10, 700);
        h.changed("a", 1000);
        yes(!h.canUndo(), "nothing changed");
    }

    public static void testWhatFollowsAnUndoBelongsToIt() {
        History<String> h = new History<>("a", 10, 700);
        h.changed("b", 1000);
        eq("a", h.undo(5000), "back to the start");
        h.changed("a2", 5010); // the screen re-fitting the restored values
        yes(!h.canUndo(), "re-fitting right after an undo is not a new step");
    }

    public static void testOnlyTheLatestStepsAreKept() {
        History<Integer> h = new History<>(0, 2, 700);
        for (int i = 1; i <= 3; i++) h.changed(i, i * 1000);
        eq(2, h.undo(9000), "newest step");
        eq(1, h.undo(9100), "the one before");
        yes(!h.canUndo(), "the oldest was dropped");
    }

    /** Issue 184: Reset right after a drag is still a step of its own. */
    public static void testACutMakesTheNextChangeAStepOfItsOwn() {
        History<String> h = new History<>("a", 30, 700);
        h.changed("b", 1000);
        h.cut();
        h.changed("c", 1100);
        org.ganimede.launcher.Expect.eq("b", h.undo(1200), "only the change after the cut goes back");
        org.ganimede.launcher.Expect.eq("a", h.undo(1300), "then the one before");
    }

    /**
     * Lot-perf4, defect 4 (SettingsBricks.changed): while a finger holds a control (a slider's bar, a dragged or pulled
     * part) a change of a Customize setting is no undo step yet; the step is taken when the finger lifts.
     */
    public static void testAHeldControlsChangeWaitsForTheLift() {
        yes(!Preferences.undoStep("label_scale", true), "the size of names changing under a held slider: no step yet");
        yes(Preferences.undoStep("label_scale", false), "the size of names changed by a tap on + : a step now");
        yes(!Preferences.undoStep("wx", false), "the weather is not a Customize setting: never an undo step");
    }

    /**
     * Lot-perf4, defect 4: a slow slide (the finger resting longer than the 700 ms pause between moves) is still one undo
     * step: its moves are not reported while it is held, and the lift reports where it ended.
     */
    public static void testASlowSlideIsOneUndoStep() {
        History<Integer> h = new History<>(100, 30, 700);
        int[] slide = {105, 110, 115, 120};
        for (int i = 0; i < slide.length; i++) // a move each second, the bar held throughout
            if (Preferences.undoStep("label_scale", true)) h.changed(slide[i], 1000 + 1000L * i);
        if (Preferences.undoStep("label_scale", false)) h.changed(120, 4200); // the lift
        eq(100, h.undo(5000), "one undo takes the whole slide back to 100 %");
        yes(!h.canUndo(), "and nothing is left: the slide was one step, not four");
    }

    /**
     * Issue 062, defect 11 (CI 47659469851, MagnetPreviewFlow and ButtonFaderLayoutFlow): Customize opened before the
     * Home saved the start arrangement saves it at its first layout. That save is not the user's: it becomes the state
     * Undo goes back to, not a step, so after a pull one Undo leaves nothing to undo.
     */
    public static void testAStateTheEditorSavedOnItsOwnIsNoStep() {
        History<String> h = new History<>("start never saved", 30, 700);
        h.base("start saved by the first layout");
        yes(!h.canUndo(), "nothing to undo once the layout saved the start");
        h.changed("clock pulled smaller", 3000);
        eq("start saved by the first layout", h.undo(4000), "one Undo takes the pull back to the saved start, not before it");
        yes(!h.canUndo(), "and the pull was the only step");
    }
}
