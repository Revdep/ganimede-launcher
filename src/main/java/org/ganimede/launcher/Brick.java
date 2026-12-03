package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;


/**
 * A part of the home screen as Customize sees it: picked in the preview, moved and sized (issue 184).
 * Each names the settings that hold its place and its size; the home screen reads those same settings.
 */
final class Brick {
    /** Picked when no brick is: the controls for the screen as a whole. */
    static final String SCREEN = Bricks.SCREEN;
    final Bricks.Spec spec;
    final String id, title, kx, ky, ksize, unit;
    final int sstep;

    private Brick(Bricks.Spec s) {
        spec = s;
        id = s.id();
        title = s.title();
        kx = s.kx();
        ky = s.ky();
        ksize = s.ksize();
        unit = s.unit();
        sstep = s.sstep();
    }

    /** The bricks, top to bottom. */
    static Brick[] of() {
        return java.util.Arrays.stream(Bricks.of()).map(Brick::new).toArray(Brick[]::new);
    }

    static Brick find(Brick[] all, String id) {
        for (Brick b : all) if (b.id.equals(id)) return b;
        return null;
    }
}
