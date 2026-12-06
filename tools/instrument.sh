#!/usr/bin/env bash
# tools/instrument.sh SERIAL [am instrument -e args...]: installs the debug app, its test APK and Android Test Orchestrator
# (gradle assembleDebug assembleDebugAndroidTest) on that device and runs src/androidTest, animations off and app data
# cleared before every test.
# No Gradle on the device's machine, as in CI. Example: tools/instrument.sh emulator-5554 -e class org.ganimede.launcher.FabIconFlow
# am instrument exits 0 on a failed test too: the exit status here is the result line's.
# REPEAT=n runs them n times in a row and stops at the first failure (proof of determinism: same device, no retries).
set -euo pipefail
cd "$(dirname "$0")/.."
S=$1; shift
# adb shell parses the arguments again on the device: each -e class value (the workflow's input) is validated, its
# characters leave the device shell nothing to expand. The other arguments reach it raw: only local callers pass them
args=("$@")
for ((i = 2; i < ${#args[@]}; i++)); do
  [ "${args[i-2]}" = -e ] && [ "${args[i-1]}" = class ] || continue
  [ -n "${args[i]}" ] || { echo "instrument.sh: empty -e class value (omit -e class to run all)" >&2; exit 1; }
  bash tools/class-filter.sh "${args[i]}"
done
A() { adb -s "$S" "$@"; }
A install -r -t -d Ganimede-Launcher-debug.apk >/dev/null # the copy assembleDebug leaves here, as run.sh installs
A install -r -t -d build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
UTIL_DIR=build/outputs/androidTestUtil
ORCHESTRATOR_APK=$(find "$UTIL_DIR" -maxdepth 1 -type f -name 'orchestrator-*.apk' -print -quit)
TEST_SERVICES_APK=$(find "$UTIL_DIR" -maxdepth 1 -type f -name 'test-services-*.apk' -print -quit)
[ -n "$ORCHESTRATOR_APK" ] && [ -n "$TEST_SERVICES_APK" ] \
  || { echo "no Orchestrator APKs in $UTIL_DIR: build assembleDebugAndroidTest" >&2; exit 1; }
# 1.5+ changed signing key; a snapshot may still hold an older, non-upgradable copy.
A uninstall androidx.test.services >/dev/null 2>&1 || true
A uninstall androidx.test.orchestrator >/dev/null 2>&1 || true
A install --force-queryable -g -r -t "$TEST_SERVICES_APK" >/dev/null
A install --force-queryable -r -t "$ORCHESTRATOR_APK" >/dev/null
# Non-Gradle execution must grant TestStorage the shared output directory access that AGP normally grants.
if [ "$(A shell getprop ro.build.version.sdk | tr -d '\r')" -ge 30 ]; then
  A shell appops set androidx.test.services MANAGE_EXTERNAL_STORAGE allow
fi
# The fixture app (e2e/fixture: an old-style icon and an icon pack, chat notifications, a media session), built by CI's build
# job or by ./gradlew -Pe2e :fixture:assembleDebug; the notification flows need it. Gone again at the end
FIXTURE_APK=e2e/fixture/build/outputs/apk/debug/fixture-debug.apk
[ -f "$FIXTURE_APK" ] || { echo "no $FIXTURE_APK: build it with ./gradlew -Pe2e :fixture:assembleDebug" >&2; exit 1; }
A install -r "$FIXTURE_APK" >/dev/null
A shell pm grant org.ganimede.fixture android.permission.POST_NOTIFICATIONS
# Another launcher is HOME while the tests run: Android never restarts Ganimede behind them (the shell sections take the role back)
A shell cmd role add-role-holder android.app.role.HOME com.google.android.apps.nexuslauncher >/dev/null 2>&1 || true
A shell pm clear org.ganimede.launcher >/dev/null # the first test is clean too; Orchestrator clears between the following ones
scales=$(for k in window_animation_scale transition_animation_scale animator_duration_scale; do A shell settings get global $k | tr -d '\r'; done | xargs)
restore() {
  local k v; set -- $scales
  [ ! -f "$FIXTURE_APK" ] || A uninstall org.ganimede.fixture >/dev/null 2>&1 || true
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do
    v=$1; shift; if [ "$v" = null ]; then A shell settings delete global $k >/dev/null; else A shell settings put global $k "$v"; fi
  done
}
trap restore EXIT
trap 'exit 1' INT TERM # a stopped run puts the animations back too
for k in window_animation_scale transition_animation_scale animator_duration_scale; do A shell settings put global $k 0; done
# a class filter leaves the shards without its tests at OK (0 tests); the whole suite must give every shard some
# the same "OK (N tests)" format is summed by e2e/instrumented-total.sh (the CI total): change both together
ok='^OK \([1-9][0-9]* tests?\)'; case " $* " in *" -e class "*) ok='^OK \([0-9]+ tests?\)' ;; esac
for i in $(seq "${REPEAT:-1}"); do
  A logcat -c
  services_path=$(A shell pm path androidx.test.services | tr -d '\r' | sed -n 's/^package://p')
  [ -n "$services_path" ] || { echo "androidx.test.services is not installed" >&2; exit 1; }
  echo "run $i/${REPEAT:-1}:"
  # tee: the progress shows while it runs, so a run stopped by the job's timeout still says which test hung
  # timeout_msec: a hung test fails by name and the shard goes on; 3 min, the longest in CI being 63 s (one test), 150 s (a class)
  log=$(mktemp)
  A shell CLASSPATH="$services_path" app_process / androidx.test.services.shellexecutor.ShellMain \
    am instrument -w --no-window-animation -e timeout_msec 180000 "${args[@]}" \
    -e targetInstrumentation org.ganimede.launcher.test/androidx.test.runner.AndroidJUnitRunner \
    -e clearPackageData true -e useTestStorageService true androidx.test.orchestrator/.AndroidTestOrchestrator | tr -d '\r' | tee "$log"
  out=$(<"$log"); rm -f "$log"
  grep -qE "$ok" <<<"$out" || break
done
grep -qE "$ok" <<<"$out" && exit 0
# what a crash or a failed wait leaves: the stack traces, and the runner's own lines
A logcat -d -b crash
A logcat -d -s TestRunner:* AndroidRuntime:* | tail -200
A logcat -d -s ActivityTaskManager:I | tail -60 # which activities started, and when
A logcat -d '*:W' | grep -v TestRunner | tail -150 # the app's and Espresso's warnings (a tap taken as a long press)
exit 1
