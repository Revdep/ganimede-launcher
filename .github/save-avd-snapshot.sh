#!/usr/bin/env bash
# The emulator runs with -no-snapshot-save; save the settled state before the action's emu kill.
set -euo pipefail

fail() {
    echo "::error::$*"
    # timeout only stops the adb client; kill a stuck qemu before the action tries emu kill.
    pkill -KILL -f '[/]emulator/qemu/.*qemu-system-' || true
    exit 1
}

echo 'Saving AVD snapshot default_boot (120-second deadline).'
timeout --kill-after=10s 120s adb emu avd snapshot save default_boot || fail 'AVD snapshot default_boot save failed or exceeded 120 seconds; stopping qemu.'
snapshots=$(timeout --kill-after=10s 30s adb emu avd snapshot list) || fail 'AVD snapshot list failed or exceeded 30 seconds; stopping qemu.'
printf '%s\n' "$snapshots"
grep -Eq '(^|[[:space:]])default_boot([[:space:]]|$)' <<< "$snapshots" || fail 'AVD snapshot default_boot is missing from snapshot list; stopping qemu.'
