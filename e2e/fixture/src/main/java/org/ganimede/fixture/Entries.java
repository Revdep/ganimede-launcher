package org.ganimede.fixture;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/**
 * Shows or hides the launcher entries Slow and Small (issue 261), so only the flow that needs them finds them in the app list:
 * `am broadcast -n org.ganimede.fixture/.Entries --ez on true` (false: back to the manifest's, disabled). The shell may not
 * change another app's components; the app may change its own.
 */
public final class Entries extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int state = i.getBooleanExtra("on", false) ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        for (Class<?> entry : new Class<?>[]{Slow.class, Small.class})
            c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, entry), state, PackageManager.DONT_KILL_APP);
    }
}
