package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

public class WidgetTargetTest {
    public static void testStackAndFolderTargets() {
        yes(WidgetTarget.parse("stack").kind == WidgetTarget.Kind.STACK, "the stack");
        WidgetTarget f = WidgetTarget.parse("f3");
        yes(f.kind == WidgetTarget.Kind.FOLDER, "anything else is a folder id");
        eq("f3", f.folder, "kept as is");
        yes(WidgetTarget.parse("button").kind == WidgetTarget.Kind.FOLDER, "the button's pop-up is a folder too");
    }

    public static void testTheStackTakesFourWidgetsAndRefusesTheFifth() {
        yes(WidgetTarget.stackHasRoom(3), "three widgets: room for one more");
        yes(!WidgetTarget.stackHasRoom(4), "four widgets: the fifth is refused");
    }
}
