// Compile-time stub of a hidden Android class (issue 207): only the members IconOpen uses, signatures as in AOSP
// android15-release to android17-release. Never packaged (compileOnly); the device has the real one.
package android.window;

import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;
import android.view.SurfaceControl;

public interface IRemoteTransition extends IInterface {
    void startAnimation(IBinder token, TransitionInfo info, SurfaceControl.Transaction t,
            IRemoteTransitionFinishedCallback finishCallback) throws RemoteException;

    void mergeAnimation(IBinder transition, TransitionInfo info, SurfaceControl.Transaction t, IBinder mergeTarget,
            IRemoteTransitionFinishedCallback finishCallback) throws RemoteException;

    void takeOverAnimation(IBinder transition, TransitionInfo info, SurfaceControl.Transaction t,
            IRemoteTransitionFinishedCallback finishCallback, WindowAnimationState[] states) throws RemoteException;

    void onTransitionConsumed(IBinder transition, boolean aborted) throws RemoteException;

    abstract class Stub extends android.os.Binder implements IRemoteTransition {
        public Stub() { throw new RuntimeException("Stub!"); }
        @Override public IBinder asBinder() { throw new RuntimeException("Stub!"); }
    }
}
