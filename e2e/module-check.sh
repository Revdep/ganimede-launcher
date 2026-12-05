#!/usr/bin/env bash
# Build check, no emulator (issue 207): .github/make-module.sh on a built APK gives a Magisk/KernelSU module that
#  - allowlists every android.permission.* the APK itself requests (aapt2, not the manifest text: a privileged permission
#    missing from the allowlist stops an enforcing phone from booting),
#  - ships customize.sh, which installs the bundled APK with `pm install -r` and aborts when that fails (another signing key:
#    the module must not replace the user's copy and its data),
#  - has the layout Magisk and KernelSU read.
# Usage: e2e/module-check.sh [apk]   (default: the debug APK at the app root; needs ANDROID_HOME for aapt2)
HERE="$(cd "$(dirname "$0")/.." && pwd)"
APK=$(realpath "${1:-$HERE/Ganimede-Launcher-debug.apk}")
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
pkg=org.ganimede.launcher
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
(cd "$HERE" && .github/make-module.sh "$APK" "$tmp/module.zip") >"$tmp/make.log" 2>&1 \
    || { echo "FAIL: make-module.sh stopped:"; cat "$tmp/make.log"; exit 1; }
bad=0
mkdir "$tmp/z" && unzip -q "$tmp/module.zip" -d "$tmp/z"

for f in module.prop customize.sh system/priv-app/Ganimede/Ganimede.apk "system/etc/permissions/privapp-permissions-$pkg.xml" \
         META-INF/com/google/android/update-binary META-INF/com/google/android/updater-script; do
    if [ -f "$tmp/z/$f" ]; then echo "ok: the module has $f"; else echo "FAIL: the module has no $f"; bad=1; fi
done
if cmp -s "$APK" "$tmp/z/system/priv-app/Ganimede/Ganimede.apk"; then echo "ok: the bundled APK is the given one, byte for byte"
else echo "FAIL: system/priv-app/Ganimede/Ganimede.apk differs from $APK"; bad=1; fi

aapt2=$(ls "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1)
asked=$("$aapt2" dump permissions "$APK" | sed -nE "s/^uses-permission(-sdk-23)?: name='(android\.permission\.[^']+)'.*/\2/p" | sort -u)
[ -n "$asked" ] || { echo "FAIL: aapt2 lists no android.permission.* in $APK"; exit 1; }
xml="$tmp/z/system/etc/permissions/privapp-permissions-$pkg.xml"
listed=$(grep -oE '<permission +name="[^"]+"' "$xml" 2>/dev/null | sed -E 's/.*name="([^"]+)"/\1/' | sort -u)
if [ "$asked" = "$listed" ]; then echo "ok: the allowlist is exactly the $(wc -l <<<"$asked") android.permission.* the APK requests"
else echo "FAIL: allowlist != the APK's android.permission.* (< requested by the APK, > allowlisted):"
     diff <(echo "$asked") <(echo "$listed") | grep '^[<>]'; bad=1; fi
grep -q "<privapp-permissions package=\"$pkg\">" "$xml" 2>/dev/null && echo "ok: the allowlist is for $pkg" \
    || { echo "FAIL: no <privapp-permissions package=\"$pkg\"> in the allowlist"; bad=1; }

# customize.sh as Magisk sources it (MODPATH, ui_print, abort), with pm answered here since there is no phone: stub forced.
cust() { # cust <pm exit code> -> what happened, one word per line: "pm <args>" and/or ABORT
    [ -f "$tmp/z/customize.sh" ] || return
    MODPATH="$tmp/z" RC=$1 sh -c 'ui_print() { :; }; abort() { echo ABORT; exit 1; }
        pm() { echo "pm $*"; return $RC; }; . "$MODPATH/customize.sh"' 2>&1
}
refused=$(cust 1) accepted=$(cust 0)
if grep -qE "^pm install -r .*/system/priv-app/Ganimede/Ganimede\.apk$" <<<"$refused"; then echo "ok: customize.sh runs pm install -r on the bundled APK"
else echo "FAIL: customize.sh does not run 'pm install -r \$MODPATH/system/priv-app/Ganimede/Ganimede.apk'; it did: ${refused:-nothing}"; bad=1; fi
if grep -qx ABORT <<<"$refused"; then echo "ok: customize.sh aborts when pm install fails (another signing key)"
else echo "FAIL: customize.sh goes on when pm install fails: the user's copy with another key would be replaced"; bad=1; fi
if [ -n "$accepted" ] && ! grep -qx ABORT <<<"$accepted"; then echo "ok: customize.sh goes on when pm install succeeds"
else echo "FAIL: customize.sh with a successful pm install: ${accepted:-no customize.sh}"; bad=1; fi
exit $bad
