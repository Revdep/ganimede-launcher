package org.ganimede.launcher.core;

/** Where a picked widget goes: a classic page ("classic:N"), the widget stack ("stack"), or a folder / the button pop-up (its id). */
public final class WidgetTarget {
    public enum Kind { CLASSIC, STACK, FOLDER }

    /** Few enough to stay light, enough to swipe through. */
    public static final int STACK_MAX = 4;

    public final Kind kind;
    public final int page;
    public final String folder;

    private WidgetTarget(Kind kind, int page, String folder) {
        this.kind = kind;
        this.page = page;
        this.folder = folder;
    }

    public static WidgetTarget parse(String target) {
        if (target.startsWith("classic:")) {
            int page;
            try { page = Integer.parseInt(target.substring(8)); } catch (NumberFormatException e) { page = 0; }
            return new WidgetTarget(Kind.CLASSIC, page, null);
        }
        if (target.equals("stack")) return new WidgetTarget(Kind.STACK, 0, null);
        return new WidgetTarget(Kind.FOLDER, 0, target);
    }

    public static boolean stackHasRoom(int widgets) {
        return widgets < STACK_MAX;
    }
}
