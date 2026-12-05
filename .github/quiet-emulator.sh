#!/usr/bin/env bash
# Issue 113: nothing of the system's comes over the app under test during a run. Run on the emulator started from the
# snapshot, before the tests (shard and instrumented jobs).
# - no crash or ANR dialog of a system app takes the screen or the focus;
# - no Play Store update: it updated Google Play services mid-run (am_kill ... com.google.android.gms due to
#   installPackageLI, run 46534937040), whose "keeps stopping" dialog then covered the Home. The Play Store keeps its icon
#   and its place in the app list (FavouritePanelFlow has it among its favourites): it only loses the network, for this
#   run's emulator, which is thrown away after it.
set -euo pipefail
adb shell settings put global hide_error_dialogs 1
adb shell cmd connectivity set-chain3-enabled true
adb shell cmd connectivity set-package-networking-enabled false com.android.vending
adb shell am force-stop com.android.vending # an update it had already started stops with it
net=$(adb shell cmd connectivity get-package-networking-enabled com.android.vending | tr -d '\r')
echo "Play Store networking: $net"
[ "$net" = com.android.vending:deny ] || { echo "::error::Play Store still has the network ($net): it may update apps during the run"; exit 1; }
