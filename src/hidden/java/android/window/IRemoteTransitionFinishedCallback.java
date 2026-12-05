// Compile-time stub of a hidden Android class (issue 207): only the members IconOpen uses, signatures as in AOSP
// android15-release to android17-release. Never packaged (compileOnly); the device has the real one.
package android.window;

import android.os.IInterface;
import android.os.RemoteException;
import android.view.SurfaceControl;

public interface IRemoteTransitionFinishedCallback extends IInterface {
    void onTransitionFinished(WindowContainerTransaction wct, SurfaceControl.Transaction sct) throws RemoteException;
}
