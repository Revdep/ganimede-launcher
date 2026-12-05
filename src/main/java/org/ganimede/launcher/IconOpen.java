package org.ganimede.launcher;

import org.ganimede.launcher.core.Morph;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.SurfaceControl;
import android.view.View;
import android.window.IRemoteTransition;
import android.window.IRemoteTransitionFinishedCallback;
import android.window.RemoteTransition;
import android.window.TransitionInfo;
import android.window.WindowAnimationState;

/**
 * A privileged install only (LaunchMode.REMOTE, issue 207): the app opening from an icon grows out of it as a folder pop-up
 * does (Morph's geometry, Anim's curve) while the home behind it dims. Android hands this runner the app's task surface
 * through a RemoteTransition in the launch options. Every hidden Android class is used here only, loaded in REMOTE alone.
 */
@TargetApi(35) @SuppressLint("UseRequiresApi") // LaunchMode.REMOTE starts at Android 15; RequiresApi is AndroidX, kept out
final class IconOpen extends IRemoteTransition.Stub {
    // shortcut: duplicates Motion.DIM until Morph.Pop (after i200 merge), issue 210
    private static final int DIM = 0x99;
    /** WindowManager's hidden TransitionMode values of a window coming in. */
    private static final int TRANSIT_OPEN = 1, TRANSIT_TO_FRONT = 3;

    private final Activity a;
    private final Rect origin = new Rect();
    private final ColorDrawable dim = new ColorDrawable(Color.BLACK);
    private SurfaceControl.Transaction frame;
    private TransitionInfo info;
    private IRemoteTransitionFinishedCallback done;
    private SurfaceControl leash;
    private float start, pivotX, pivotY, x, y;
    private ValueAnimator run;
    private boolean finished;

    /** opts with this runner in them, for an app started from icon. */
    static Bundle options(Bundle opts, Activity a, View icon) {
        opts.putParcelable("android:activity.remoteTransition", new RemoteTransition(new IconOpen(a, icon), "ganimede-icon-open"));
        return opts;
    }

    private IconOpen(Activity a, View icon) {
        this.a = a;
        int[] xy = new int[2];
        icon.getLocationOnScreen(xy);
        origin.set(xy[0], xy[1], xy[0] + icon.getWidth(), xy[1] + icon.getHeight());
    }

    @Override
    public void startAnimation(IBinder token, TransitionInfo info, SurfaceControl.Transaction t, IRemoteTransitionFinishedCallback done) {
        a.runOnUiThread(() -> play(info, t, done));
    }

    /** Another transition comes: this one lands at once so that one plays now. */
    @Override
    public void mergeAnimation(IBinder transition, TransitionInfo info, SurfaceControl.Transaction t, IBinder mergeTarget,
            IRemoteTransitionFinishedCallback done) {
        t.close(); // not merged: Android plays it with its own copies
        info.releaseAllSurfaces();
        a.runOnUiThread(this::finish);
    }

    /** Nothing to carry on from: it lands at once, apart from any opening this runner is playing. */
    @Override
    public void takeOverAnimation(IBinder transition, TransitionInfo info, SurfaceControl.Transaction t,
            IRemoteTransitionFinishedCallback done, WindowAnimationState[] states) {
        try {
            t.apply();
        } finally {
            t.close();
            tell(info, done);
        }
    }

    @Override
    public void onTransitionConsumed(IBinder transition, boolean aborted) {} // never started here: nothing to end

    private void play(TransitionInfo info, SurfaceControl.Transaction t, IRemoteTransitionFinishedCallback done) {
        this.info = info;
        this.done = done;
        frame = new SurfaceControl.Transaction();
        try {
            TransitionInfo.Change app = opening(info);
            if (app != null) {
                leash = app.getLeash();
                Rect end = app.getEndAbsBounds();
                Point offset = app.getEndRelOffset();
                start = Morph.startScale(origin.width(), origin.height(), end.width(), end.height());
                pivotX = Morph.pivot(end.left, end.width(), origin.exactCenterX(), start);
                pivotY = Morph.pivot(end.top, end.height(), origin.exactCenterY(), start);
                x = offset.x;
                y = offset.y;
                View decor = a.getWindow().getDecorView();
                dim.setBounds(0, 0, decor.getWidth(), decor.getHeight());
                decor.getOverlay().add(dim); // on the home's own window, under the app: the home dims as under a folder
                at(t, 0); // folded onto the icon in the very frame it appears
            }
            t.apply();
            if (app == null) { finish(); return; }
            run = Anim.run(0, 1, Morph.OPEN_MS, Anim.EASE, p -> at(frame, p).apply(), this::finish);
            run.start();
        } catch (Throwable e) {
            android.util.Log.w("Ganimede", "icon opening not drawn: " + e.getClass().getSimpleName());
            try {
                t.apply(); // the app shows at its full size; applied twice it does nothing more
            } finally {
                finish();
            }
        }
    }

    private static TransitionInfo.Change opening(TransitionInfo info) {
        for (TransitionInfo.Change c : info.getChanges())
            if (c.getTaskInfo() != null && (c.getMode() == TRANSIT_OPEN || c.getMode() == TRANSIT_TO_FRONT)) return c;
        return null;
    }

    /** The app's task p of the way out of the icon, the scaled card of Motion.at on a surface: scaled from its corner, so moved by the pivot. */
    private SurfaceControl.Transaction at(SurfaceControl.Transaction t, float p) {
        float s = Morph.scale(start, p);
        dim.setAlpha(Math.round(DIM * p));
        return t.setScale(leash, s, s).setPosition(leash, x + pivotX * (1 - s), y + pivotY * (1 - s)).setAlpha(leash, Morph.alpha(p));
    }

    /** Exactly once, however it ends: Android holds every later transition until it hears this. */
    private void finish() {
        if (finished) return;
        finished = true;
        if (run != null) run.cancel(); // no frame after this one: the surfaces go back to Android below
        try {
            if (leash != null) at(frame, 1).apply(); // open and in place, whatever stopped it
        } catch (Throwable ignored) {
            // the surface went with its task: nothing left to put back
        } finally {
            a.getWindow().getDecorView().getOverlay().remove(dim);
            frame.close();
            tell(info, done);
        }
    }

    /** Hands a transition back to Android: its surfaces released, and the word that it is over. */
    private static void tell(TransitionInfo info, IRemoteTransitionFinishedCallback done) {
        try {
            done.onTransitionFinished(null, null);
        } catch (RemoteException ignored) {
            // SystemUI is gone and the transition with it
        } finally {
            info.releaseAllSurfaces();
        }
    }
}
