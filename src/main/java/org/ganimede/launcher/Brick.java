package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;

import android.content.SharedPreferences;
import android.graphics.RectF;

/**
 * A brick of the home screen as Settings sees it: one part that can be picked in the preview, moved and sized.
 * Each names the settings that hold its position and its size; the home screen reads those same settings.
 */
final class Brick {
    /** Picked when no brick is: the controls for the screen as a whole. */
    static final String SCREEN = Bricks.SCREEN;
    final Bricks.Spec spec;
    final String id, title, kx, ky, ksize, unit;
    final int xdef, smin, smax, sdef, sstep;
    /** Which edge its size knob sits on and pulls: -1 the top (the brick grows upward), 1 the bottom, 0 no knob. */
    final int grow;
    /** Where the preview drew it last (in the preview's full-size pixels), and whether it shows at all. */
    final RectF at = new RectF();
    boolean shown;

    private Brick(Bricks.Spec s) {
        spec = s;
        id = s.id();
        title = s.title();
        kx = s.kx();
        ky = s.ky();
        ksize = s.ksize();
        unit = s.unit();
        xdef = s.xdef();
        smin = s.smin();
        smax = s.smax();
        sdef = s.sdef();
        sstep = s.sstep();
        grow = s.grow();
    }

    /** The bricks of a mode, top to bottom. */
    static Brick[] of(boolean classic) {
        return java.util.Arrays.stream(Bricks.of(classic)).map(Brick::new).toArray(Brick[]::new);
    }

    static Brick find(Brick[] all, String id) {
        for (Brick b : all) if (b.id.equals(id)) return b;
        return null;
    }

    int right(SharedPreferences p) { return Bricks.right(spec, p.getBoolean("left_handed", false)); }

    int x(SharedPreferences p) { return Bricks.effective(spec, p.getInt(kx, xdef)); }
    int y(SharedPreferences p) { return p.getInt(ky, 0); }
    int size(SharedPreferences p) { return p.getInt(ksize, sdef); }
}
