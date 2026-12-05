#!/usr/bin/env bash
# Usage: make-module.sh <apk> <zip> — the Magisk/KernelSU module that installs the APK as a privileged system app, so
# apps open growing out of their icon (issue 207). The allowlist is made from the manifest: a privileged permission the
# APK asks for without being allowlisted stops the phone from booting.
set -euo pipefail
apk=$(realpath "$1") zip=$(realpath -m "$2")
pkg=org.ganimede.launcher
name=$(sed -n "s/^ *versionName '\(.*\)'$/\1/p" build.gradle)
code=$(sed -n "s/^ *versionCode \([0-9]*\)$/\1/p" build.gradle)
[ -n "$name" ] && [ -n "$code" ] || { echo "versionName or versionCode not found in build.gradle"; exit 1; }
# The privileged ones: lint refuses any of them without tools:ignore="ProtectedPermissions" (lintDebug in ci.yml).
perms=$(sed -n 's/.*<uses-permission android:name="\([^"]*\)".*tools:ignore="ProtectedPermissions".*/\1/p' src/main/AndroidManifest.xml)
[ -n "$perms" ] || { echo "no privileged permission in the manifest"; exit 1; }
aapt2=$(ls "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1)
asked=$("$aapt2" dump permissions "$apk")
for p in $perms; do
    grep -qF "name='$p'" <<<"$asked" || { echo "$apk does not ask for $p: not the APK of this manifest"; exit 1; }
done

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
rm -f "$zip"
(cd "$dir" && python3 -I -m zipfile -c "$zip" META-INF system module.prop)
echo "$zip: $(echo $perms)"
