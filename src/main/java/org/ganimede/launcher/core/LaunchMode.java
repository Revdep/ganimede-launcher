package org.ganimede.launcher.core;

/** How an app opens from its icon, from what this install holds (issue 207). */
public enum LaunchMode {
    /** Ganimede draws the folder animation itself (a RemoteTransition in the options, Android 15+). */
    REMOTE,
    /** The system scale-up from the icon, kept on Android 16+ by "android:activity.overrideTaskTransition". */
    OVERRIDE,
    /** Today's options, nothing privileged in them: a normal install. */
    PLAIN;

    /** The fallback when REMOTE fails is of(sdk, false, startTasksGranted, animationsOn). */
    public static LaunchMode of(int sdk, boolean controlRemoteGranted, boolean startTasksGranted, boolean animationsOn) {
        if (!animationsOn) return PLAIN;
        if (controlRemoteGranted && sdk >= 35) return REMOTE;
        return startTasksGranted ? OVERRIDE : PLAIN; // without START_TASKS_FROM_RECENTS the override key throws
    }

    /** Installed as a privileged system app (the Magisk/KernelSU module): either permission granted, whatever it opens with. */
    public static boolean privileged(boolean controlRemoteGranted, boolean startTasksGranted) {
        return controlRemoteGranted || startTasksGranted;
    }
}
