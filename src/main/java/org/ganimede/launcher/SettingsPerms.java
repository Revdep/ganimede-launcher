package org.ganimede.launcher;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import android.widget.LinearLayout;

import org.ganimede.launcher.core.Access;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** What Ganimede needs allowed: whether it is, and the way to ask for it. */
final class SettingsPerms {
    static final int REQ_PERM = 23, REQ_HOME = 24;
    private final SettingsKit kit;
    private Dialog explaining; // the open notification-access or Quick Lock explanation, what it is for in explainKind/explainKey
    private Kind explainKind;
    private String explainKey;

    /** The two accesses a switch can need explained first. */
    private enum Kind { NOTIF, LOCK }

    SettingsPerms(SettingsKit kit) {
        this.kit = kit;
    }

    boolean notifAllowed() { return Ui.notifAllowed(kit.activity()); }

    boolean lockAllowed() {
        ComponentName mine = new ComponentName(kit.activity(), LockService.class);
        for (AccessibilityServiceInfo i : kit.activity().getSystemService(AccessibilityManager.class)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK))
            if (i.getResolveInfo().serviceInfo.packageName.equals(mine.getPackageName())
                    && i.getResolveInfo().serviceInfo.name.equals(mine.getClassName())) return true;
        return false;
    }

    boolean isHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            android.app.role.RoleManager rm = kit.activity().getSystemService(android.app.role.RoleManager.class);
            if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME))
                return rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
        }
        ResolveInfo r = kit.activity().getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        return r != null && kit.activity().getPackageName().equals(r.activityInfo.packageName);
    }

    boolean granted(String perm) {
        return kit.activity().checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    static final String HOME = "Default home app", NOTIFICATIONS = "Notification access", LOCK = "Accessibility (Quick Lock and button actions)",
            CONTACTS = "Contacts", POST = "Notifications permission",
            LOCK_WHY = "Only for system actions: lock, screenshot, recent apps, power menu, notifications and quick settings. It doesn't read the screen.";

    /** Titles, as the Privacy page shows them, of the important things that are switched on but not allowed. */
    List<String> missing() {
        List<String> names = new ArrayList<>();
        if (!isHome()) names.add(kit.ui.tr(HOME));
        if (!notifAllowed()) names.add(kit.ui.tr(NOTIFICATIONS));
        if (kit.prefs().getBoolean("quick_lock", false) && !lockAllowed()) names.add(kit.ui.tr(LOCK));
        if (kit.prefs().getBoolean("contacts_search", false) && !granted(Manifest.permission.READ_CONTACTS)) names.add(kit.ui.tr(CONTACTS));
        if (Build.VERSION.SDK_INT >= 33 && !kit.prefs().getStringSet("breaker_apps", Set.of()).isEmpty()
                && !granted(Manifest.permission.POST_NOTIFICATIONS)) names.add(kit.ui.tr(POST));
        return names;
    }

    /**
     * Default home app: Android 10+ shows its own small "use Ganimede as home app?" window on top of this screen
     * (RoleManager), so the setup carries on right here. Older phones, or a refused request, open the system list.
     */
    void fixHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            android.app.role.RoleManager rm = kit.activity().getSystemService(android.app.role.RoleManager.class);
            if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)
                    && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
                try {
                    kit.save("return_to_settings", true); // MainActivity reopens this screen
                    kit.activity().startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME), REQ_HOME);
                    return;
                } catch (Exception ignored) {
                    // No role window on this phone: fall back to the system list.
                }
            }
        }
        homeList();
    }

    /** The answer to fixHome's window: Ganimede is home now, or nothing changed. */
    void homeResult(int res) {
        if (isHome()) {
            kit.ui.toast(kit.ui.tr("Ganimede is now your Home screen"));
            return;
        }
        kit.save("return_to_settings", null); // nothing changed: no need to come back
        if (res != Activity.RESULT_OK) homeList(); // the window was refused or blocked
    }

    private void homeList() { Ui.start(kit.activity(), new Intent(Settings.ACTION_HOME_SETTINGS)); }

    void fixNotif() { explain(Kind.NOTIF, null); }

    /**
     * Toggle callback for a feature that needs notification access: switching it on without access explains first;
     * if the person does not go on, the switch goes back off.
     */
    Runnable needNotif(String key, Runnable then) { return guard(key, this::notifAllowed, Kind.NOTIF, then); }

    /** Same for Accessibility (Quick Lock). */
    Runnable needLock(String key, Runnable then) { return guard(key, this::lockAllowed, Kind.LOCK, then); }

    private Runnable guard(String key, java.util.function.BooleanSupplier allowed, Kind kind, Runnable then) {
        return () -> {
            if (kit.prefs().getBoolean(key, false) && !allowed.getAsBoolean()) explain(kind, key);
            if (then != null) then.run();
        };
    }

    /** The explanation of an access; if the person does not go on, the switch key (may be null) goes back off. */
    private void explain(Kind kind, String key) {
        Runnable declined = key == null ? null : () -> {
            kit.save(key, false);
            if (!kit.activity().isDestroyed()) kit.render(); // also run from onDestroy, where the page is not built again
        };
        explaining = kind == Kind.LOCK ? Ui.explainLock(kit.activity(), declined) : Ui.explainNotif(kit.activity(), declined);
        explainKind = kind;
        explainKey = key;
    }

    /** An explanation open now, for a rebuilt screen (rotation) to show again. */
    void save(Bundle out) {
        if (explaining == null || !explaining.isShowing()) return;
        out.putString("explain", explainKind.name());
        out.putString("explain_key", explainKey);
    }

    /** Shows again what save kept. */
    void reopen(Bundle in) {
        String key = in.getString("explain_key");
        // destroyed without a rotation, the dialog's dismiss already put the switch off: nothing left to explain
        if (in.getString("explain") != null && (key == null || kit.prefs().getBoolean(key, false))) explain(Kind.valueOf(in.getString("explain")), key);
    }

    /** The media-player switch, with the notification-access row under it while the player is on without access. */
    void mediaPlayerToggle(LinearLayout c) {
        kit.toggle(c, kit.ui.tr("Media player on the home screen"), kit.ui.tr("Needs notification access"), "media_player", true,
                needNotif("media_player", kit::render));
        if (kit.prefs().getBoolean("media_player", true) && !notifAllowed()) notifRow(c, "Needed for the media player");
    }

    /** The two rows every setup page shows; why: what it is for, on that page. */
    void homeRow(LinearLayout c, String why) { kit.perm(c, isHome(), kit.ui.tr(HOME), kit.ui.tr(why), this::fixHome).setId(R.id.settings_permission_home); }
    void notifRow(LinearLayout c, String why) { kit.perm(c, notifAllowed(), kit.ui.tr(NOTIFICATIONS), kit.ui.tr(why), this::fixNotif).setId(R.id.settings_permission_notifications); }

    void fixLock() { explain(Kind.LOCK, null); }

    void ask(String perm) {
        Access.Step step = Access.next(granted(perm), kit.activity().shouldShowRequestPermissionRationale(perm), kit.prefs().getBoolean("asked:" + perm, false));
        if (step == Access.Step.GRANTED) return;
        if (step == Access.Step.APP_INFO) {
            // Android stops asking after two refusals: send the person to App info instead.
            kit.ui.toast(kit.ui.tr("Allow it in App info → Permissions"));
            Ui.appInfo(kit.activity());
            return;
        }
        kit.activity().requestPermissions(new String[]{perm}, REQ_PERM);
    }

    /**
     * The answer to a permission window. Only a real refusal counts toward "stop asking": it leaves the rationale on, whereas
     * a window closed with Back (Android 11+) is reported as denied but changes nothing, so the next tap asks again.
     * Accepted limit: a first answer that is already a permanent denial is not recorded, so one more tap asks (and is refused at once) before App info.
     */
    void result(String[] asked, int[] results) {
        for (int i = 0; i < asked.length; i++)
            if (Access.records(results[i] == PackageManager.PERMISSION_GRANTED, kit.activity().shouldShowRequestPermissionRationale(asked[i])))
                kit.save("asked:" + asked[i], true);
    }
}
