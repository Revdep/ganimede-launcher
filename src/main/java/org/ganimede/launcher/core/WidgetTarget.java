package org.ganimede.launcher.core;

/** Where a picked widget goes: the widget stack ("stack"), or a folder / the button pop-up (its id). */
public final class WidgetTarget {
    public enum Kind { STACK, FOLDER }

    /** Few enough to stay light, enough to swipe through. */
    public static final int STACK_MAX = 4;

    public final Kind kind;
    public final String folder;

    private WidgetTarget(Kind kind, String folder) {
        this.kind = kind;
        this.folder = folder;
    }

    public static WidgetTarget parse(String target) {
        if (target.equals("stack")) return new WidgetTarget(Kind.STACK, null);
        return new WidgetTarget(Kind.FOLDER, target);
    }

    public static boolean stackHasRoom(int widgets) {
        return widgets < STACK_MAX;
    }
}
