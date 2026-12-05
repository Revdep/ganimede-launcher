# Framework only, no libraries: manifest components are kept automatically.
# Report of what R8 removes (used to find dead code in the sources).
-printusage build/outputs/r8-unused.txt
# The former second icon row is absent; instrumentation can still refer to its id.
-keepclassmembers class org.ganimede.launcher.R$id {
    public static int settings_button_icons_2;
}
# Instrumentation reads the blur radius last set on a window (Window has no getter of it).
-keepclassmembers class org.ganimede.launcher.WindowBlur {
    static int radius(android.view.Window);
}
