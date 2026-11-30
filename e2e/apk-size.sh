#!/usr/bin/env bash
# Build check, run by CI after assembleRelease (no emulator): the built-in icon set and the release APK stay small.
HERE="$(cd "$(dirname "$0")/.." && pwd)"
APK="${1:-$HERE/Ganimede-Launcher-debug.apk}"; REL="${2:-$HERE/Ganimede-Launcher-release.apk}"
bad=0
bin=$(unzip -lv "$APK" | awk '$NF == "assets/icons.bin" {print $3}') # its compressed size: what it adds to the APK
if [ -n "$bin" ] && [ "$bin" -lt 3000000 ]; then echo "ok: assets/icons.bin takes $bin bytes in the APK (< 3 MB)"
else echo "FAIL: assets/icons.bin takes '${bin}' bytes in the APK, expected < 3 MB"; bad=1; fi
rel=$(stat -c %s "$REL") || exit 1
if [ "$rel" -lt 4000000 ]; then echo "ok: release APK is $rel bytes (< 4 MB)"
else echo "FAIL: release APK is $rel bytes, expected < 4 MB"; bad=1; fi
exit $bad
