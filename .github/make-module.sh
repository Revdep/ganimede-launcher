#!/usr/bin/env bash
# Usage: make-module.sh <apk> <zip> — the Magisk/KernelSU module that installs the APK as a privileged system app, so
# apps open growing out of their icon (issue 207). The allowlist is every android.permission.* the APK itself requests
# (aapt2): a privileged permission asked for without being allowlisted stops an enforcing phone from booting, and Android
# ignores the entries that are not privileged. Checked by e2e/module-check.sh.
set -euo pipefail
apk=$(realpath "$1") zip=$(realpath -m "$2")
pkg=org.ganimede.launcher
name=$(sed -n "s/^ *versionName '\(.*\)'$/\1/p" build.gradle)
code=$(sed -n "s/^ *versionCode \([0-9]*\)$/\1/p" build.gradle)
[ -n "$name" ] && [ -n "$code" ] || { echo "versionName or versionCode not found in build.gradle"; exit 1; }
aapt2=$(ls "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1)
perms=$("$aapt2" dump permissions "$apk" | sed -nE "s/^uses-permission(-sdk-23)?: name='(android\.permission\.[^']+)'.*/\2/p" | sort -u)
grep -qx android.permission.START_TASKS_FROM_RECENTS <<<"$perms" || { echo "$apk does not ask for START_TASKS_FROM_RECENTS"; exit 1; }

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
mkdir -p "$dir/system/priv-app/Ganimede" "$dir/system/etc/permissions" "$dir/META-INF/com/google/android"
cp "$apk" "$dir/system/priv-app/Ganimede/Ganimede.apk"
cat > "$dir/module.prop" <<EOF
id=ganimede
name=Ganimede Launcher (system app)
version=$name
versionCode=$code
author=Ganimede
description=Installs Ganimede as a privileged system app: on Android 15+ apps open growing out of their icon. Same signing key as the installed Ganimede only.
EOF
{
    echo '<?xml version="1.0" encoding="utf-8"?>'
    echo '<permissions>'
    echo "    <privapp-permissions package=\"$pkg\">"
    for p in $perms; do echo "        <permission name=\"$p\" />"; done
    echo '    </privapp-permissions>'
    echo '</permissions>'
} > "$dir/system/etc/permissions/privapp-permissions-$pkg.xml"
# Magisk's own installer does the work (util_functions.sh on the phone); KernelSU reads module.prop and system/ itself.
cat > "$dir/META-INF/com/google/android/update-binary" <<'EOF'
#!/sbin/sh
umask 022
ui_print() { echo "$1"; }
OUTFD=$2
ZIPFILE=$3
mount /data 2>/dev/null
[ -f /data/adb/magisk/util_functions.sh ] || { ui_print "Install this module from the Magisk or KernelSU app"; exit 1; }
. /data/adb/magisk/util_functions.sh
install_module
exit 0
EOF
echo '#MAGISK' > "$dir/META-INF/com/google/android/updater-script"
# Sourced by Magisk/KernelSU before system/ is mounted: pm refuses an APK signed with another key than the installed copy,
# so the module stops there instead of hiding that copy and its data behind a system app.
cat > "$dir/customize.sh" <<'EOF'
ui_print "- Installing Ganimede / Installazione di Ganimede"
pm install -r "$MODPATH/system/priv-app/Ganimede/Ganimede.apk" \
    || abort "! Ganimede is installed with another signing key: uninstall it first / Ganimede installato con un'altra firma: disinstallalo prima"
EOF
rm -f "$zip"
(cd "$dir" && python3 -I -m zipfile -c "$zip" META-INF system module.prop customize.sh)
echo "$zip: $(echo $perms)"
