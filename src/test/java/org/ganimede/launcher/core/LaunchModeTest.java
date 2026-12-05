package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/**
 * Issue 207: how an app opens from its icon. Expected API, pure: {@code enum LaunchMode { REMOTE, OVERRIDE, PLAIN }} with
 * {@code static LaunchMode of(int sdk, boolean controlRemoteGranted, boolean startTasksGranted, boolean animationsOn)}.
 * REMOTE: Ganimede draws the folder animation (RemoteTransition, Android 15+ with CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS).
 * OVERRIDE: the system scale-up from the icon kept by "android:activity.overrideTaskTransition" (needs START_TASKS_FROM_RECENTS).
 * PLAIN: today's options, nothing privileged in the Bundle (a normal install).
 * Spec point 6, the fallback when Ganimede's own animation fails, is of(sdk, false, startTasks, animationsOn): the key goes in
 * the Bundle only when that is OVERRIDE (testStartTasksAlone..., testANormalInstall...), since without start-tasks it throws.
 */
public class LaunchModeTest {
    private static final int A14 = 34, A15 = 35, A16 = 36;

    public static void testControlRemoteOnAndroid15DrawsTheFolderAnimation() {
        eq(LaunchMode.REMOTE, LaunchMode.of(A15, true, false, true), "Android 15, control-remote granted: REMOTE (it needs no other permission)");
        eq(LaunchMode.REMOTE, LaunchMode.of(A16, true, false, true), "Android 16, control-remote granted: REMOTE");
    }

    public static void testRemoteWinsWhenBothPermissionsAreGranted() {
        eq(LaunchMode.REMOTE, LaunchMode.of(A15, true, true, true), "both granted on Android 15: REMOTE, not the system scale-up");
    }

    public static void testControlRemoteBelowAndroid15IsPlain() {
        eq(LaunchMode.PLAIN, LaunchMode.of(A14, true, false, true), "Android 14 has no remote transition in the options: PLAIN");
    }

    public static void testBothGrantedBelowAndroid15FallBackToTheSystemScaleUp() {
        eq(LaunchMode.OVERRIDE, LaunchMode.of(A14, true, true, true), "Android 14, both granted: OVERRIDE");
    }

    public static void testStartTasksAloneKeepsTheSystemScaleUp() {
        eq(LaunchMode.OVERRIDE, LaunchMode.of(A15, false, true, true), "Android 15, only start-tasks granted: OVERRIDE");
        eq(LaunchMode.OVERRIDE, LaunchMode.of(A14, false, true, true), "Android 14, only start-tasks granted: OVERRIDE");
    }

    public static void testANormalInstallIsPlain() {
        eq(LaunchMode.PLAIN, LaunchMode.of(A15, false, false, true), "nothing granted on Android 15: PLAIN, the Bundle of today");
        eq(LaunchMode.PLAIN, LaunchMode.of(A16, false, false, true), "nothing granted on Android 16: PLAIN");
    }

    public static void testAnimationsOffIsAlwaysPlain() {
        eq(LaunchMode.PLAIN, LaunchMode.of(A15, true, true, false), "animations off, both granted: PLAIN");
        eq(LaunchMode.PLAIN, LaunchMode.of(A15, true, false, false), "animations off, control-remote granted: PLAIN");
        eq(LaunchMode.PLAIN, LaunchMode.of(A15, false, true, false), "animations off, start-tasks granted: PLAIN");
    }

    // Spec point 3 (revised): the green dot in Permissions shows the install, not the mode. Expected API, pure:
    // static boolean privileged(boolean controlRemoteGranted, boolean startTasksGranted), true when either is granted,
    // whatever the sdk or the animations (no such parameter): today the row shows only in REMOTE, so start-tasks alone hides it.
    public static void testEitherPermissionMakesAPrivilegedInstall() {
        eq(true, LaunchMode.privileged(true, false), "control-remote alone: privileged install, the dot shows");
        eq(true, LaunchMode.privileged(false, true), "start-tasks alone: privileged install, the dot shows");
        eq(true, LaunchMode.privileged(true, true), "both granted: privileged install, the dot shows");
    }

    public static void testANormalInstallIsNotPrivileged() {
        eq(false, LaunchMode.privileged(false, false), "neither granted: normal install, no dot");
    }

}
