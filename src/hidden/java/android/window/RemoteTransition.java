// Compile-time stub of a hidden Android class (issue 207): only the members IconOpen uses, signatures as in AOSP
// android15-release to android17-release. Never packaged (compileOnly); the device has the real one.
package android.window;

import android.os.Parcel;
import android.os.Parcelable;

public final class RemoteTransition implements Parcelable {
    public RemoteTransition(IRemoteTransition remoteTransition, String debugName) { throw new RuntimeException("Stub!"); }
    @Override public int describeContents() { throw new RuntimeException("Stub!"); }
    @Override public void writeToParcel(Parcel dest, int flags) { throw new RuntimeException("Stub!"); }
}
