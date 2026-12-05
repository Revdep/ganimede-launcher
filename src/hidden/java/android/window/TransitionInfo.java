// Compile-time stub of a hidden Android class (issue 207): only the members IconOpen uses, signatures as in AOSP
// android15-release to android17-release. Never packaged (compileOnly); the device has the real one.
package android.window;

import android.app.ActivityManager;
import android.graphics.Point;
import android.graphics.Rect;
import android.view.SurfaceControl;

import java.util.List;

public final class TransitionInfo {
    public List<Change> getChanges() { throw new RuntimeException("Stub!"); }
    public void releaseAllSurfaces() { throw new RuntimeException("Stub!"); }

    public static final class Change {
        public int getMode() { throw new RuntimeException("Stub!"); }
        public Rect getEndAbsBounds() { throw new RuntimeException("Stub!"); }
        public Point getEndRelOffset() { throw new RuntimeException("Stub!"); }
        public SurfaceControl getLeash() { throw new RuntimeException("Stub!"); }
        public ActivityManager.RunningTaskInfo getTaskInfo() { throw new RuntimeException("Stub!"); }
    }
}
